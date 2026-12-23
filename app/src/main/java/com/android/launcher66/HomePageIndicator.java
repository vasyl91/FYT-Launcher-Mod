package com.android.launcher66;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.inspector.WindowInspector;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.view.OneShotPreDrawListener;
import androidx.lifecycle.Lifecycle;

import com.android.launcher66.settings.CanbusService;
import com.android.launcher66.settings.CrashLoopGuard;
import com.android.launcher66.settings.Keys;
import com.syu.util.WindowUtil;

import java.util.List;
import java.util.Set;

/**
 * "Page indicator" on the home screen (the owner, 2026-12-23): how many pages there are and which one is in front, by the
 * rules of {@link PageIndicatorGeometry} and with the look of {@link PageIndicatorLook}.
 *
 * <p><b>The start of the launcher knows nothing of this</b> (claude/STARTUP_PROTECTION.md). Off, which is the default,
 * nothing is made. On, it is made in the work LauncherApplication puts off until the start and the boot's stall are over,
 * or by the switch in the settings, and follows the activities from there by itself. Its window comes only once the home
 * is bound and its panes are up, and when the main thread has nothing else to do; so it is with a new activity as well.
 * No view of the launcher is made, measured or bound for it.
 *
 * <p>The window's rules:
 * <ul>
 *   <li>It is a strip of the container's height over the whole width, a sub-window of the launcher in the top layer
 *       (WindowLayers): above the pages, the panes and the bars. It takes neither touch nor focus, so every gesture reaches
 *       what is under it. It goes and comes with the launcher's window, so nothing of it is seen over another app.</li>
 *   <li>The drawer's picture is added at each slide and so passes above it; with the drawer in, the indicator is hidden
 *       ({@link PageIndicatorWindowRule#shown}).</li>
 *   <li>The statistics are above it as well: their window lies lower, under the bars, so the indicator leaves out their
 *       place while it draws.</li>
 *   <li>A bar that is added later covers it, and it is added again above that one: the new window first and the old one
 *       away after the new one's first frame, so that it does not flicker, and never during a slide of the drawer.</li>
 * </ul>
 *
 * <p>It moves in the same frame as the pages: while they move it is worked out in the animation phase of each frame, from
 * the scroll the pages will have in that frame's draw (PagedView.scrollXForThisFrame), as the panes are. Otherwise the
 * launcher's own draws tell it that something changed. Main thread only.
 */
public final class HomePageIndicator implements Application.ActivityLifecycleCallbacks {

    private static final String TAG = "HomePageIndicator";

    /** The home screen stays in front this long before the window is added. */
    private static final long SETTLE_MS = 500L;
    /** After a start of the launcher or of its activity: between its home being bound and up, and the window. */
    private static final long AFTER_START_MS = 2_000L;
    /** The home is not ready: asked again after this. */
    private static final long BUSY_MS = 1_000L;
    /** What came above the indicator is looked for at most this often. */
    private static final long LOOK_MS = 500L;
    /** And after the home screen came back or a bar was shown: their windows can come a little later. */
    private static final long[] LOOK_AGAIN_MS = {100L, 600L, 2_000L};

    /** The titles of the two windows of the layer that belong above it: the drawer's picture and the keyboard's anchor. */
    private static final Set<String> MAY_LIE_ABOVE = Set.of("DrawerOverlay", "ImeAnchor");

    private static HomePageIndicator sInstance;

    private final Application mApp;
    private final SharedPreferences mPrefs;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mAttach = this::attachWhenReady;
    private final Runnable mReturned = this::returned;
    private final Runnable mRaise = this::raise;
    private final Runnable mLookAgain = () -> {
        mLookedAt = 0L;
        refresh();
    };
    private final ViewTreeObserver.OnPreDrawListener mLauncherDraws = () -> {
        refresh();
        return true;
    };
    private final Choreographer.FrameCallback mFrame = time -> {
        mFollowing = false;
        refresh();
    };

    /** The launcher while it is resumed. */
    private Launcher mFront;
    /** A start is going on: of the process, or of a new activity. */
    private boolean mStarting;
    private long mReadySince;

    /** The launcher whose window the strip belongs to; null without a strip. */
    private Launcher mHost;
    private View mDecor;
    private Strip mStrip;
    /** The strip before the last raise, until the new one has drawn. */
    private Strip mRetiring;
    private WindowManager.LayoutParams mParams;
    private PageIndicatorLook mLook;
    private Point mScreen;
    private int mDecorWidth;
    private int mDecorHeight;
    private boolean mFollowing;
    private long mLookedAt;
    private final Rect mStats = new Rect();
    private final Rect mNoStats = new Rect();

    private HomePageIndicator(Application app, boolean starting) {
        mApp = app;
        mPrefs = HomePrefs.of(app);
        mStarting = starting;
    }

    // ---------------------------------------------------------------- made and dropped

    /** From the work put off after the start of the process (LauncherApplication.runDeferredStartupWork). */
    static void start(Application app) {
        if (CrashLoopGuard.isSafeMode()) return;
        // As it is stored: with "Stock layout" nothing is shown, and it is there once the user's layout is back
        if (Boolean.TRUE.equals(HomePrefs.of(app).getAll().get(Keys.PAGE_INDICATOR))) make(app, true);
    }

    /** The switch in the settings was turned; its value is stored right after this. */
    public static void turned(Context context, boolean on) {
        if (!on) {
            drop();
            return;
        }
        Launcher launcher = Launcher.getLauncher();
        make((Application) context.getApplicationContext(), launcher == null || !Launcher.homeBound());
    }

    private static void make(Application app, boolean starting) {
        if (sInstance != null) return;
        HomePageIndicator indicator = new HomePageIndicator(app, starting);
        sInstance = indicator;
        app.registerActivityLifecycleCallbacks(indicator);
        Launcher launcher = Launcher.getLauncher();
        if (launcher != null && launcher.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
            indicator.front(launcher);
        }
    }

    private static void drop() {
        HomePageIndicator indicator = sInstance;
        if (indicator == null) return;
        sInstance = null;
        indicator.mApp.unregisterActivityLifecycleCallbacks(indicator);
        indicator.mHandler.removeCallbacksAndMessages(null);
        indicator.detach();
    }

    /** The user showed or hid the auto-hide bar by its button or handle: a revealed bar comes above everything. */
    static void barToggled() {
        if (sInstance != null) sInstance.lookAgain();
    }

    // ---------------------------------------------------------------- the launcher comes and goes

    @Override
    public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle state) {
        if (!(activity instanceof Launcher)) return;
        mStarting = true;
        mReadySince = 0L;
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
        if (activity instanceof Launcher launcher) front(launcher);
    }

    private void front(Launcher launcher) {
        mFront = launcher;
        // Neither here: the launcher is in the middle of its onResume()
        if (mHost == launcher) mHandler.post(mReturned);
        else attachIn(SETTLE_MS);
    }

    /** Back in front, maybe from the settings: what is stored may be another look. */
    private void returned() {
        if (mHost == null) return;
        if (!mPrefs.getBoolean(Keys.PAGE_INDICATOR, false)) {
            detach();
            return;
        }
        place();
        lookAgain();
    }

    @Override
    public void onActivityPaused(@NonNull Activity activity) {
        if (mFront != activity) return;
        mFront = null;
        mHandler.removeCallbacksAndMessages(null);
    }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
        if (mHost == activity) detach();
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
    }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle state) {
    }

    // ---------------------------------------------------------------- the window

    private void attachIn(long delayMs) {
        mHandler.removeCallbacks(mAttach);
        mHandler.postDelayed(mAttach, delayMs);
    }

    private void attachWhenReady() {
        Launcher launcher = mFront;
        if (launcher == null || mHost == launcher || !mPrefs.getBoolean(Keys.PAGE_INDICATOR, false)) return;
        if (!Launcher.homeBound() || launcher.getDragController().isDragging() || launcher.drawerSliding()
                || !BarWindows.parentReady(launcher) || (mStarting && WindowUtil.isPipRebuildInProgress())) {
            mReadySince = 0L;
            attachIn(BUSY_MS);
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (mReadySince == 0L) mReadySince = now;
        long left = mStarting ? AFTER_START_MS - (now - mReadySince) : 0L;
        if (left > 0L) {
            attachIn(Math.min(left, BUSY_MS));
            return;
        }
        Looper.myQueue().addIdleHandler(() -> {
            // Anything may have happened since: another app in front, the switch turned off
            if (sInstance == this && mFront == launcher && mHost != launcher && BarWindows.parentReady(launcher)) {
                attach(launcher);
            }
            return false;
        });
    }

    private void attach(Launcher launcher) {
        detach();
        mStarting = false;
        mHost = launcher;
        mDecor = launcher.getWindow().getDecorView();
        readLook();
        mStrip = new Strip(launcher);
        mParams = params();
        if (!add(mStrip, mParams)) {
            mHost = null;
            mDecor = null;
            mStrip = null;
            return;
        }
        mDecor.getViewTreeObserver().addOnPreDrawListener(mLauncherDraws);
        Log.i(TAG, "The indicator is added: " + mLook.style.id + " at " + mParams.y + ", " + mParams.height + " px high");
        lookAgain();
        refresh();
    }

    private void detach() {
        if (mHost == null) return;
        Choreographer.getInstance().removeFrameCallback(mFrame);
        mFollowing = false;
        ViewTreeObserver observer = mDecor.getViewTreeObserver();
        if (observer.isAlive()) observer.removeOnPreDrawListener(mLauncherDraws);
        retire(mRetiring);
        remove(mHost.getWindowManager(), mStrip);
        mHost = null;
        mDecor = null;
        mStrip = null;
        mParams = null;
    }

    private void readLook() {
        mDecorWidth = mDecor.getWidth();
        mDecorHeight = mDecor.getHeight();
        mScreen = LauncherApplication.getRealScreenSize();
        mLook = PageIndicatorLook.of(mHost, mPrefs);
    }

    /** The look or the screen may have changed. */
    private void place() {
        readLook();
        int top = mLook.top(mHost, mPrefs, mScreen);
        int height = mLook.containerHeight(mScreen);
        if (mParams.y != top || mParams.height != height) {
            mParams.y = top;
            mParams.height = height;
            try {
                mHost.getWindowManager().updateViewLayout(mStrip, mParams);
            } catch (RuntimeException e) {
                Log.w(TAG, "The strip could not be moved", e);
            }
        }
        mStrip.changed();
        refresh();
    }

    private WindowManager.LayoutParams params() {
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, mLook.containerHeight(mScreen),
                WindowLayers.type(WindowLayers.Window.PAGE_INDICATOR),
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        // The screen's own coordinates, under a cutout and the system bars too, as the drawer's picture has them
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.setFitInsetsTypes(0);
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.windowAnimations = 0;
        params.y = mLook.top(mHost, mPrefs, mScreen);
        params.setTitle(TAG);
        return params;
    }

    /** Not by BarWindows.addEveryPageBar: that puts the status bar's strip above what it adds. */
    private boolean add(Strip strip, WindowManager.LayoutParams params) {
        WindowManager windows = mHost.getWindowManager();
        try {
            BarWindows.addAbovePanes(windows, strip, params, "Page indicator");
        } catch (RuntimeException e) {
            Log.w(TAG, "The indicator could not be added (" + e + ")");
            return false;
        }
        ImeAnchor.raise(windows, mHost, params.token);
        return true;
    }

    private static void remove(WindowManager windows, View strip) {
        try {
            windows.removeViewImmediate(strip);
        } catch (RuntimeException e) {
            // The launcher's window may have taken it with it
            Log.d(TAG, "The strip was gone already: " + e);
        }
    }

    // ---------------------------------------------------------------- what it shows

    private void refresh() {
        Launcher launcher = mHost;
        Workspace pages = launcher == null ? null : launcher.getWorkspace();
        if (pages == null) return;
        if (mDecor.getWidth() != mDecorWidth || mDecor.getHeight() != mDecorHeight) {
            // Another size of the screen. After this draw: a window is not laid out from within another one's
            mDecorWidth = mDecor.getWidth();
            mDecorHeight = mDecor.getHeight();
            mHandler.post(() -> {
                if (mHost == launcher) place();
            });
        }
        boolean sliding = launcher.drawerSliding();
        boolean shown = PageIndicatorWindowRule.shown(
                launcher.mState == Launcher.State.WORKSPACE, launcher.homeUnderDrawer() && launcher.drawerPictureAbove(),
                PageBox.atRest(!pages.isSmall(), pages.isSwitchingState(), pages.getScaleX(), pages.getScaleY()),
                pages.getVisibility() == View.VISIBLE, BarWindows.imeShown());
        // The window's root: unseen it takes no part in the input or in the picture
        int visibility = shown ? View.VISIBLE : View.INVISIBLE;
        if (mStrip.getVisibility() != visibility) mStrip.setVisibility(visibility);
        if (shown) {
            int count = pages.getPageCount();
            boolean ring = pages.circularEnabled();
            float position = PageIndicatorGeometry.position(pages.scrollXForThisFrame(), pages.getViewportWidth(), count,
                    ring);
            mStrip.show(count, position, ring, CanbusService.homeStatsUnderBars(mStats) ? mStats : mNoStats);
        }
        if (pages.isPageMoving() || sliding) {
            if (!mFollowing) {
                mFollowing = true;
                Choreographer.getInstance().postFrameCallback(mFrame);
            }
        } else if (shown) {
            raiseIfCovered();
        }
    }

    private void lookAgain() {
        mHandler.removeCallbacks(mLookAgain);
        for (long delay : LOOK_AGAIN_MS) mHandler.postDelayed(mLookAgain, delay);
    }

    private void raiseIfCovered() {
        long now = SystemClock.uptimeMillis();
        if (now - mLookedAt < LOOK_MS || !mStrip.isLaidOut()) return;
        // Before Android 10 there is no public list of the windows to look at: once after each occasion on which a bar
        // may have come above it
        boolean occasion = mLookedAt == 0L;
        mLookedAt = now;
        // After this draw, as in refresh()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ? occasion : covered()) mHandler.post(mRaise);
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private boolean covered() {
        int[] own = new int[4];
        place(mStrip, own);
        if (!mLook.style.isLine()) {
            int margin = PageIndicatorLook.standardBar(mScreen);
            own[0] += margin;
            own[2] -= margin;
        }
        // In the order they were added
        List<View> windows = WindowInspector.getGlobalWindowViews();
        int at = windows.indexOf(mStrip);
        int[] place = new int[4];
        for (int i = at + 1; at >= 0 && i < windows.size(); i++) {
            View window = windows.get(i);
            if (!(window.getLayoutParams() instanceof WindowManager.LayoutParams params)) continue;
            place(window, place);
            if (PageIndicatorWindowRule.covers(true, params.type == mParams.type && params.token == mParams.token,
                    window instanceof Strip || MAY_LIE_ABOVE.contains(String.valueOf(params.getTitle())),
                    window.isShown() && window.getAlpha() > 0f, place, own)) {
                Log.d(TAG, "Above it came " + params.getTitle() + ": it is added again");
                return true;
            }
        }
        return false;
    }

    private static void place(View window, int[] out) {
        window.getLocationOnScreen(out);
        out[2] = out[0] + window.getWidth();
        out[3] = out[1] + window.getHeight();
    }

    /** The strip once more above the others, and the one there was away when the new one has drawn. */
    private void raise() {
        if (mHost == null || mFront != mHost || mHost.drawerSliding() || mHost.drawerPictureAbove()
                || !BarWindows.parentReady(mHost)) {
            return;
        }
        retire(mRetiring);
        Strip old = mStrip;
        Strip strip = new Strip(mHost);
        strip.like(old);
        WindowManager.LayoutParams params = params();
        if (!add(strip, params)) return;
        mStrip = strip;
        mParams = params;
        mRetiring = old;
        OneShotPreDrawListener.add(strip, () -> strip.postOnAnimation(() -> retire(old)));
        // A strip that is hidden meanwhile does not draw
        strip.postDelayed(() -> retire(old), StatusBarStyle.RAISED_OLD_STRIP_MAX_MS);
        refresh();
    }

    /** Once for each strip, by whatever comes first: the new one's frame, the time, another raise or the end. */
    private void retire(Strip old) {
        if (old == null || old != mRetiring) return;
        mRetiring = null;
        remove(mHost.getWindowManager(), old);
    }

    /** The container: as wide as the screen, nothing of it drawn but the elements. */
    @SuppressLint("ViewConstructor")
    private final class Strip extends View {
        private final PageIndicatorPainter painter;
        private final Rect stats = new Rect();
        private PageIndicatorGeometry geometry;
        private int pages;
        private float position;
        private boolean ring;

        Strip(Context context) {
            super(context);
            painter = new PageIndicatorPainter(context);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void like(Strip other) {
            geometry = other.geometry;
            pages = other.pages;
            position = other.position;
            ring = other.ring;
            stats.set(other.stats);
        }

        void changed() {
            geometry = null;
            invalidate();
        }

        void show(int pages, float position, boolean ring, Rect stats) {
            if (geometry != null && this.pages == pages && this.position == position && this.ring == ring
                    && this.stats.equals(stats)) {
                return;
            }
            if (geometry == null || this.pages != pages) geometry = mLook.geometry(mScreen, pages);
            this.pages = pages;
            this.position = position;
            this.ring = ring;
            this.stats.set(stats);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (geometry == null) return;
            if (!stats.isEmpty()) {
                canvas.clipOutRect(stats.left - mParams.x, stats.top - mParams.y,
                        stats.right - mParams.x, stats.bottom - mParams.y);
            }
            painter.draw(canvas, mLook, geometry, position, ring, getHeight(), mLook.align);
        }
    }
}
