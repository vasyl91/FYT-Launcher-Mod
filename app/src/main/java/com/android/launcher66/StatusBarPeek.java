package com.android.launcher66;

import android.content.res.Resources;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.DisplayCutout;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;

import com.android.launcher66.settings.Keys;

/**
 * The status bar of one of the launcher's windows, the home screen's or the settings', while "Show notification bar" is
 * off: hidden, shown for a while ("peek"), hidden again. {@link SystemBarRules} has the rules that need no window.
 *
 * <p>The rules (the owner, 2026-12-14, D-144); with the bar shown, the default, none of this does anything:
 * <ul>
 *   <li>The first swipe down shows the bar only. From the top edge the system shows it; elsewhere on the home screen the
 *       gesture "Swipe down for notifications" does ({@link #peek}). The notifications come with the second swipe down,
 *       while the bar is shown ({@link SystemBarRules#downSwipe}).</li>
 *   <li>A bar shown for a while is the window's own. Up to Android 10 the swipe showed it for good and this hides it
 *       again. From Android 11 the window shows it itself as soon as it sees the swipe down from the top edge
 *       ({@link #onEdgeSwipe}), whatever "Transparent status bar" says, so that it stays as long as the user said and
 *       not as long as the system's transient bars do, and so that the surface under it works. The window cannot hear
 *       a transient bar come: it keeps a fake control of the status bar while one is shown.</li>
 *   <li>It goes after the seconds of the slider under "Show notification bar" ({@link SystemBarRules#hideDelayMs}),
 *       counted from when it came and from when the window got the focus back (the notifications were closed over it),
 *       and at once with {@link #hidePeek}. It is not hidden while another window has the focus that this one had
 *       while the bar was shown; a window that had none (a FYT unit's pinned PiP keeps it) has none to wait for
 *       ({@link SystemBarRules#rehide}). Its time is its own: the launcher applies the settings again at every resume
 *       and rebuilds its views, which may come while the bar is shown (a FYT unit resumes the launcher by itself), and
 *       a bar still within its time stays ({@link #setHidden}, {@link #attach}).</li>
 *   <li>The page does not move while the bar is shown: the window keeps no room for a bar the user hides (DragLayer on
 *       the home screen, the settings' own content).</li>
 *   <li>Under the shown bar lies a surface two bars high ({@link TopEdgeSwipe#surface}): a swipe up there hides the
 *       bar, a swipe down opens the notifications, and every other touch goes on to what is under it. The bar's height
 *       is the one it really has in the window ({@link #barHeight}), which a camera cutout can make taller than the
 *       status_bar_height dimension. The windows of the launcher watch the surface themselves
 *       ({@link #watchedSurfaceBottom}, TopEdgeSwipe), and over the PiP panes, windows above them, the window's
 *       {@link SurfaceWindows} do (the home screen's StatusBarSurfaceWindows; the owner on the A55, 2026-12-15: a swipe
 *       over a pane did nothing). Where the launcher may monitor input (system privileges, Android 10 and later: the FYT
 *       units), an input monitor watches it instead, the bar itself with it, so that a swipe up over the bar hides it
 *       too ({@link StatusBarMonitorTracker}); it runs only while the bar is shown and the window is on the screen,
 *       focused or not, as a FYT unit's pinned PiP keeps the focus (SystemBarRules.monitorWatches).</li>
 *   <li>Back on the screen from another app, the window hides the bar at once (the owner, 2026-12-15: back from an app
 *       that shows the bar, the bar stayed): the bar shown for a while before it was left ends, and the window asks
 *       for the hidden bar again at its first focus or control of the bar ({@link #setOnScreen}). Not after a stop as
 *       brief as a FYT unit's own at a wake (SystemBarRules.hideOnReturn).</li>
 *   <li>From Android 11 the bar follows the finger ({@link StatusBarDrag}) on a home swipe down and a swipe up
 *       under the bar. SystemUI animates the initial top-edge reveal. Reversing any of these gestures moves the
 *       bar back in the same gesture, and it settles
 *       shown or hidden when the finger is lifted. A swipe up that a move back down undid leaves the bar shown, never
 *       the notifications: they come only with a swipe down over the surface. Where the window may not move the bar
 *       (no control of it, or it lost it on the way) the bar comes or goes at once, as before.</li>
 * </ul>
 * Main thread only: it changes the window and its views.
 */
public final class StatusBarPeek {

    /** Told when the bar starts and stops being shown for a while. */
    public interface Listener {
        void onPeekChanged(boolean peeking);
    }

    /**
     * Windows of the surface under the bar above the window's own, where its views cannot watch it: the home screen's
     * PiP panes (StatusBarSurfaceWindows).
     */
    public interface SurfaceWindows {
        /** Lays the windows over what lies in the surface down to {@code surfaceBottom} px; none for 0. */
        void cover(int surfaceBottom, String why);

        void hiddenEdge(int height, int revealZone, String why);
        void release();

        /** Whether the hidden edge has an owner, so other windows can skip their fallback. */
        boolean covering();
    }

    /** What a window does with a touch event, as {@link #filterTouch} says. */
    public enum Touch {
        /** Its views get it, as always. */
        PASS,
        /** Its views get ACTION_CANCEL instead, and the gesture is over for them. */
        CANCEL,
        /** Nobody gets it: the rest of a gesture its views were cancelled for. */
        SWALLOW
    }

    private static final String TAG = "StatusBarPeek";

    private final Window mWindow;
    /** Which window, for the log: "home" or "settings". */
    private final String mName;
    private final Runnable mRehide = this::rehide;
    private final Runnable mCheckTransient = this::checkTransient;

    /** The view the legacy flags are on (up to Android 10 the flag that hides the bar is one of them). */
    private View mView;
    /** The flags the view always has, whatever the bar does. */
    private int mBaseFlags;

    /** The user wants the bar hidden ("Show notification bar" off). */
    private boolean mHidden;
    /** From Android 11: the bar was hidden through the insets controller, and is shown through it again. */
    private boolean mHiddenThroughController;
    /** From Android 11: the bar shown for a while is the window's own (taken over from the system, or peeked). */
    private boolean mOwnBar;
    /** From Android 11: whether the window has the control of the status bar; null before the first report. */
    private Boolean mControl;
    private ControlWatch mControlWatch;
    private long mHideAfterMs = SystemBarRules.hideDelayMs(Keys.STATUS_BAR_HIDE_TIMEOUT_DEFAULT);

    private Listener mListener;
    private StatusBarStyle mStyle;

    public void setStyle(StatusBarStyle style) {
        mStyle = style;
        refreshStyle();
    }

    private void refreshStyle() {
        if (mStyle != null && mView != null) {
            mStyle.progress(!mHidden || peeking() ? 1f : 0f, styleHeight(), mHidden);
        }
    }

    // The edge target can be taller than the actual bar, especially in landscape.
    // Never let that extra touch area pull the first row of content into the fill.
    @SuppressWarnings("deprecation")
    private int styleHeight() {
        WindowInsets insets = mView.getRootWindowInsets();
        if (insets != null) {
            int top = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
                    : insets.getStableInsetTop();
            if (top > 0) return top;
        }
        return barHeight();
    }

    /** End a transient reveal, including a pending controller callback, on a change of content. */
    public void onContentChanged(String why) {
        if (mStyle != null) mStyle.contentChanged();
        if (mView == null || !mHidden) return;
        mView.removeCallbacks(mCheckTransient);
        if (!peeking() && (mDrag == null || !mDrag.active())) return;
        Log.d(TAG, mName + ": ending status bar peek (" + why + ")");
        hideNow();
    }
    private boolean mReportedPeeking;

    /** When the bar shown for a while goes, SystemClock.uptimeMillis(); 0 while no time runs. */
    private long mRehideAt;
    /** The window had the focus at some time while the bar was shown: then it waits for it to hide the bar. */
    private boolean mHadFocusWhileShown;

    /** The input monitor of the bar and the surface under it, while one runs. */
    private EdgeSwipeMonitor mMonitor;
    /** Whether the window has the focus, as last told; the monitor runs only then. */
    private boolean mHasFocus = true;
    /** The touches of a window with no hooks of its own at the top ({@link #filterTouch}); made at the first need. */
    private TopEdgeSwipe mGate;
    /** The monitor could not be made (no permission, a framework without it): the windows watch the surface. */
    private boolean mMonitorUnavailable;
    /** The window is on the screen (between its onStart and onStop), as last told; false until it is told. */
    private boolean mOnScreen;
    /** The windows of the surface over what the window's views cannot watch; null for a window with none. */
    private SurfaceWindows mSurfaceWindows;
    /** When the window went off the screen, SystemClock.uptimeMillis(); 0 while it is on it, or was never off it. */
    private long mOffScreenSince;
    /** Back from another app: the window asks for the hidden bar again at its first focus or control of the bar. */
    private boolean mHideOnReturnPending;
    /** How often the window asked for the hidden bar again on a return; for the tests. */
    private int mReturnHides;
    private static final long RETURN_CHECK_MS = 500L;
    private final Runnable mVerifyHidden = this::verifyHidden;
    /** The bar moved by the finger, from Android 11; made at the first need. */
    private StatusBarDrag mDrag;
    /** What moves the bar in the tests; null for the window's insets controller. */
    private StatusBarDrag.Mover mMoverForTest;
    /** The input monitor's moves of a swipe it took reach the main thread through this. */
    private final Handler mMain = new Handler(Looper.getMainLooper());
    private final StatusBarDrag.Host mDragHost = new StatusBarDrag.Host() {
        @Override
        public void onSettled(boolean shown, boolean fromShown) {
            onDragSettled(shown, fromShown);
        }

        @Override
        public void onFallback(boolean shown) {
            if (mView == null || !mHidden) return;
            mView.removeCallbacks(mCheckTransient);
            if (SystemBarRules.transientBars(Build.VERSION.SDK_INT)) {
                WindowInsetsController c = controller();
                if (c != null) setBarShown(c, shown);
                mOwnBar = shown;
            } else {
                mView.setSystemUiVisibility(shown ? baseFlags() : legacyFlags());
            }
            report();
        }

        @Override public void onProgress(float shown) {
            if (mStyle != null) mStyle.progress(shown, styleHeight(), mHidden);
        }
    };

    public StatusBarPeek(Window window, String name) {
        mWindow = window;
        mName = name;
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    /** The windows of the surface over what the window's views cannot watch (the home screen's PiP panes). */
    public void setSurfaceWindows(SurfaceWindows windows) {
        mSurfaceWindows = windows;
        updateSurfaceWindows("windows set");
    }

    /**
     * Whether the window is on the screen (its onStart and onStop). The input monitor of the shown bar runs while it is,
     * focused or not (SystemBarRules.monitorWatches). Back on it from another app, the bar the user hides goes at once
     * ({@link #onReturn}).
     */
    public void setOnScreen(boolean onScreen) {
        if (mOnScreen == onScreen) {
            return;
        }
        mOnScreen = onScreen;
        if (mStyle != null) mStyle.setOnScreen(onScreen);
        if (!onScreen && mDrag != null && mDrag.active()) onContentChanged("window stopped");
        long now = SystemClock.uptimeMillis();
        if (!onScreen) {
            mMain.removeCallbacks(mVerifyHidden);
            if (mView != null) mView.removeCallbacks(mCheckTransient);
            mHideOnReturnPending = false;
            mOffScreenSince = now;
        } else if (mOffScreenSince > 0L) {
            long away = now - mOffScreenSince;
            mOffScreenSince = 0L;
            onReturn(away);
            scheduleVisibilityCheck();
        }
        updateMonitor();
        updateSurfaceWindows(onScreen ? "on the screen" : "off the screen");
    }

    /** What lies under the surface may have moved or gone (the pages, the drawer, a pane): the windows follow it. */
    public void refreshSurface(String why) {
        if (mDrag == null || !mDrag.active()) refreshStyle();
        if (mStyle != null) mStyle.contentChanged();
        updateSurfaceWindows(why);
    }

    /** The seconds of the slider under "Show notification bar"; kept within its range. */
    public void setHideAfterSeconds(int seconds) {
        mHideAfterMs = SystemBarRules.hideDelayMs(seconds);
    }

    /** Reassert the cached policy even on a quick HOME return with no settings rebuild. */
    void onResume() {
        if (!mOnScreen || !mHidden || mView == null || peekInTime() || (mDrag != null && mDrag.active())) return;
        if (mStyle != null) mStyle.applyIcons();
        showOrHide();
        scheduleVisibilityCheck();
    }

    /**
     * Whether the user wants the bar hidden. Ends a peek, the bar is as the user wants it; but not a peek within its time
     * when nothing changed: the launcher applies the settings at every resume, which a FYT unit makes by itself while the
     * bar is shown, and the bar went before the user's time.
     */
    public void setHidden(boolean hidden) {
        if (!hidden) {
            mHideOnReturnPending = false;
            mMain.removeCallbacks(mVerifyHidden);
        }
        boolean keep = hidden == mHidden && peekInTime();
        mHidden = hidden;
        if (keep) {
            refreshStyle();
            Log.d(TAG, mName + ": the status bar stays for the rest of its time (" + timeLeft() + " ms)");
            return;
        }
        showOrHide();
    }

    /** A bar shown for a while whose time has not run out yet. */
    private boolean peekInTime() {
        return mView != null && peeking() && mRehideAt > SystemClock.uptimeMillis();
    }

    private long timeLeft() {
        return Math.max(0L, mRehideAt - SystemClock.uptimeMillis());
    }

    /** Whether the user wants the bar hidden: a swipe down from the top edge is the system's then (TopEdgeSwipe). */
    public boolean hidden() {
        return mHidden;
    }

    /**
     * The view the window's legacy flags are on, and the flags it always has. Up to Android 10 the flag that hides the bar
     * is added to them; from Android 11 the window hears when a transient bar takes the control of the status bar.
     */
    public void attach(View view, int baseFlags) {
        if (view == mView && baseFlags == mBaseFlags && peekInTime()) {
            // The launcher's views are rebuilt at a resume (recreateView); the bar keeps its time, and up to Android 10
            // the flags put back now would hide it
            Log.d(TAG, mName + ": the views again; the status bar stays for the rest of its time (" + timeLeft() + " ms)");
            return;
        }
        if (mView != null && mView != view) {
            mView.removeCallbacks(mRehide);
            mView.removeCallbacks(mCheckTransient);
            mView.setOnSystemUiVisibilityChangeListener(null);
        }
        mView = view;
        mBaseFlags = baseFlags;
        // Told by onWindowFocusChanged() from now on; a window that never gets the focus must not keep an input monitor
        mHasFocus = view.hasWindowFocus();
        if (!SystemBarRules.transientBars(Build.VERSION.SDK_INT)) {
            view.setOnSystemUiVisibilityChangeListener(this::onLegacyVisibilityChanged);
        } else {
            if (mControlWatch == null) mControlWatch = new ControlWatch(mWindow.getDecorView());
        }
        view.setSystemUiVisibility(legacyFlags());
        showOrHide();
        if (mStyle != null) mStyle.applyIcons();
    }

    /** Whether the bar the user hides is shown for a while now. */
    public boolean peeking() {
        if (!mHidden || mView == null) {
            return false;
        }
        return SystemBarRules.transientBars(Build.VERSION.SDK_INT) ? mOwnBar : legacyBarShown();
    }

    /** Shows the bar the user hides for a while: the first swipe down on the home screen. */
    public void peek(String why) {
        if (!mHidden || mView == null || peeking()) {
            return;
        }
        if (SystemBarRules.transientBars(Build.VERSION.SDK_INT)) {
            WindowInsetsController controller = controller();
            if (controller == null) {
                return;
            }
            mOwnBar = true;
            setBarShown(controller, true);
        } else {
            mView.setSystemUiVisibility(baseFlags());
        }
        Log.i(TAG, mName + ": the status bar is shown for " + mHideAfterMs + " ms (" + why + ")");
        scheduleRehide();
        report();
    }

    /** Hides the bar shown for a while at once: a swipe up over it or under it. */
    public void hidePeek(String why) {
        if (!peeking()) {
            return;
        }
        Log.i(TAG, mName + ": the status bar is hidden again (" + why + ")");
        hideNow();
    }

    /**
     * The window got or lost the focus. A bar shown for a while goes again the user's time after the window has the focus
     * back (the notifications were closed over it).
     */
    public void onWindowFocusChanged(boolean hasFocus) {
        mHasFocus = hasFocus;
        // A loss of control across a focus change was another window, not a swipe.
        if (mView != null) mView.removeCallbacks(mCheckTransient);
        if (!hasFocus && following()) onContentChanged("lost focus during swipe");
        if (hasFocus && mStyle != null) {
            if (mDrag == null || !mDrag.active()) refreshStyle();
            mStyle.applyIcons();
        }
        if (hasFocus && mHideOnReturnPending) {
            hideOnReturn("the focus");
        }
        scheduleVisibilityCheck();
        if (hasFocus && peeking()) {
            mHadFocusWhileShown = true;
            scheduleRehide();
        }
        updateMonitor();
        updateSurfaceWindows(hasFocus ? "focus" : "no focus");
    }

    /** The system's status_bar_height dimension, px, at the screen's real density. */
    private static int dimensionHeight() {
        Resources system = Resources.getSystem();
        int id = system.getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? system.getDimensionPixelSize(id) : 0;
    }

    /**
     * The status bar's height, px: the room it takes at the top of this window when shown, from Android 11 as the
     * window's insets say it whether the bar is shown or not; the status_bar_height dimension where that is more, and
     * up to Android 10. With a camera cutout at the top the bar is made taller to clear it, and the dimension alone
     * left the surface under it short of two bars (the A55, 2026-12-15: a swipe up under the bar did nothing).
     */
    public int barHeight() {
        int shownTop = 0;
        if (mView != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsets insets = mView.getRootWindowInsets();
            if (insets != null) {
                shownTop = insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top;
            }
        }
        if (mView != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowInsets insets = mView.getRootWindowInsets();
            if (insets != null && insets.getDisplayCutout() != null) {
                shownTop = Math.max(shownTop, insets.getDisplayCutout().getSafeInsetTop());
            }
        }
        return TopEdgeSwipe.barHeight(dimensionHeight(), shownTop);
    }

    /**
     * The bottom of the surface under the bar while it is shown for a while, px from the top of the screen; 0 while it is
     * not shown. A touch that goes down above it belongs to the surface (HomeGestures does not take it).
     */
    public int surfaceBottom() {
        return peeking() ? TopEdgeSwipe.surface(barHeight()) : 0;
    }

    /**
     * For the log: a touch went down while the bar is shown for a while, on the surface under it or below it. Says
     * nothing otherwise, so that it costs nothing while the bar is hidden or shown for good.
     */
    public void noteTouchDown(float rawY) {
        if (!peeking()) {
            noteEdgeTouchDown(rawY);
            return;
        }
        int surface = surfaceBottom();
        Log.d(TAG, mName + ": a touch at y=" + Math.round(rawY) + " px while the status bar is shown, "
                + (rawY < surface ? "on the surface under it" : "below the surface under it") + " (which reaches "
                + surface + " px; the bar " + barHeight() + " px" + (mMonitor != null ? ", an input monitor watches it)"
                : ")"));
    }

    /**
     * For the log, while the bar is hidden: a touch went down in the top edge, where a swipe down brings the bar. Without
     * this line before a swipe that brought the bar, the system kept the touch from the window (the A55, 2026-12-15:
     * after a swipe from the edge nothing under the bar reacted and the user's time did not count, as if the window had
     * never seen the swipe). Says nothing for a touch lower down.
     */
    private void noteEdgeTouchDown(float rawY) {
        int zone = edgeZone();
        if (zone > 0 && rawY < zone) {
            if (mStyle != null) mStyle.sampler.prepareReveal();
            Log.d(TAG, mName + ": a touch at y=" + Math.round(rawY) + " px in the top edge (" + zone
                    + " px), the status bar hidden: a swipe down from here brings it");
        }
    }

    /**
     * {@link #surfaceBottom} for the windows that watch the surface themselves (TopEdgeSwipe); 0 while an input monitor
     * watches it, so that no swipe acts twice.
     */
    public int watchedSurfaceBottom() {
        return mMonitor != null || homeHiding() ? 0 : surfaceBottom();
    }

    // On home the next DOWN can otherwise go straight to a pane while finish(false)
    // is still waiting for its callback. Keep the visual fraction until the drag settles.
    private boolean homeHiding() {
        return mSurfaceWindows != null && mMonitor == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                && mDrag != null && mDrag.settlingHidden();
    }

    /**
     * The window's cutout mode while the user hides the bar, for a window that is not the home screen's (the settings):
     * the default mode becomes the short edges, as for the home screen (SystemBarRules.cutoutMode).
     */
    public static int cutoutMode(int original, boolean statusBarHidden) {
        return SystemBarRules.cutoutMode(original, statusBarHidden);
    }

    /**
     * The height of the top edge from which the system takes a swipe down for the hidden bar, px (TopEdgeSwipe.zone); 0
     * while the bar is shown, for good or for a while: the top is the bar's then, and under it lies the surface.
     */
    public int edgeZone() {
        if (!mHidden || mView == null || (peeking() && !homeHiding())) {
            return 0;
        }
        int cutoutTop = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowInsets insets = mView.getRootWindowInsets();
            DisplayCutout cutout = insets == null ? null : insets.getDisplayCutout();
            if (cutout != null) {
                cutoutTop = cutout.getSafeInsetTop();
            }
        }
        return TopEdgeSwipe.zone(barHeight(), cutoutTop, Resources.getSystem().getDisplayMetrics().density);
    }

    /**
     * For a window whose touches pass here first and that has no hooks of its own at the top (the settings; the home
     * screen and its bars have theirs): what the window does with the event (TopEdgeSwipe). The system's swipe from the top
     * edge while the bar is hidden, and a swipe up or down over the surface under the bar shown for a while, are not the
     * window's views': they get ACTION_CANCEL ({@link Touch#CANCEL}) and none of the rest ({@link Touch#SWALLOW}). A
     * swipe over the surface then does what it asks for, once the views have their cancel.
     */
    public Touch filterTouch(MotionEvent event) {
        int action = event.getActionMasked();
        boolean down = action == MotionEvent.ACTION_DOWN;
        if (mGate == null) {
            if (!down || !mHidden) {
                return Touch.PASS; // nothing to watch before the user hides the bar
            }
            ViewConfiguration configuration = ViewConfiguration.get(mWindow.getContext());
            mGate = new TopEdgeSwipe(configuration.getScaledTouchSlop(), ViewConfiguration.getLongPressTimeout());
        }
        if (down) {
            noteTouchDown(event.getRawY());
        }
        TopEdgeSwipe.Verdict verdict = mGate.onTouch(action, event.getRawX(), event.getRawY(), event.getEventTime(),
                down ? edgeZone() : 0, down ? watchedSurfaceBottom() : 0);
        if (verdict == TopEdgeSwipe.Verdict.CANCEL) {
            TopEdgeSwipe.Action fired = mGate.firedAction();
            Log.i(TAG, mName + (fired == TopEdgeSwipe.Action.NONE
                    ? ": a swipe down from the top edge brings the status bar: the window's views do not get it"
                    : ": a swipe under the shown status bar (" + fired + "): the window's views do not get it"));
        }
        if (verdict != TopEdgeSwipe.Verdict.PASS && mView != null) {
            // Once the views have their cancel
            float rawY = event.getRawY();
            long time = event.getEventTime();
            TopEdgeSwipe.Action fired = mGate.firedAction();
            mView.post(() -> onTopGesture(verdict, fired, action, rawY, time));
        }
        if (verdict == TopEdgeSwipe.Verdict.CANCEL) {
            return Touch.CANCEL;
        }
        return verdict == TopEdgeSwipe.Verdict.SWALLOW ? Touch.SWALLOW : Touch.PASS;
    }

    /**
     * A gesture at the top that a window's TopEdgeSwipe took from its views: its start ({@link TopEdgeSwipe.Verdict#CANCEL},
     * {@code fired} says what it asks for) and the rest of it ({@link TopEdgeSwipe.Verdict#SWALLOW}).
     * A swipe down from the top edge brings the hidden bar in, a swipe up over the
     * surface moves the shown bar out, and a move back undoes either (D-145). A swipe down over the surface opens the
     * notifications. Where the bar cannot follow, it comes or goes at once ({@link #onTopSwipe}).
     *
     * @param action the event's masked action
     */
    public void onTopGesture(TopEdgeSwipe.Verdict verdict, TopEdgeSwipe.Action fired, int action, float rawY,
                             long time) {
        if (verdict == TopEdgeSwipe.Verdict.CANCEL) {
            if (fired == TopEdgeSwipe.Action.NONE && homeHiding()) {
                // Invalidate the old finish callback before a new reveal, including a fast UP.
                cancelDrag();
                mOwnBar = false;
                mRehideAt = 0L;
                mView.removeCallbacks(mRehide);
                if (mStyle != null) mStyle.applyIcons();
            }
            // If UP was the first sample past the threshold, starting a drag here would
            // settle at zero and leave SystemUI's transient bar without our style or timer.
            if (action == MotionEvent.ACTION_UP) {
                onTopSwipe(fired);
                return;
            }
            boolean follows = false;
            if (fired == TopEdgeSwipe.Action.NONE && mHidden && !peeking()) {
                follows = beginDrag(StatusBarDrag.Origin.TOP_EDGE, rawY, time);
            } else if (fired == TopEdgeSwipe.Action.HIDE_BAR && peeking()) {
                follows = beginDrag(StatusBarDrag.Origin.SHOWN, rawY, time);
            }
            if (!follows) {
                onTopSwipe(fired);
            }
            return;
        }
        followTouch(action, rawY, time);
    }

    /**
     * The home screen's swipe down while the bar is hidden, from the move that made it a swipe: the bar follows the
     * finger from {@code rawY} on ({@link #followTouch}). When fractional control is unavailable the
     * same touch can still switch between visible and hidden.
     */
    public boolean followDown(float rawY, long time) {
        return mHidden && !peeking() && beginDrag(StatusBarDrag.Origin.HOME, rawY, time);
    }

    /** A move ({@code action} ACTION_MOVE) or the end (ACTION_UP, ACTION_CANCEL) of a gesture the bar follows. */
    public void followTouch(int action, float rawY, long time) {
        if (mDrag == null || !mDrag.following()) {
            return;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            mDrag.move(rawY, time);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            mDrag.end(rawY, time, action == MotionEvent.ACTION_UP);
            if (peeking() && homeHiding()) updateSurfaceWindows("settling hidden");
        }
    }

    /** Whether the finger moves the bar now. */
    public boolean following() {
        return mDrag != null && mDrag.following();
    }

    /** Start tracking one touch in both directions. */
    private boolean beginDrag(StatusBarDrag.Origin origin, float rawY, long time) {
        if (mView == null || !mHidden) {
            return false;
        }
        int height = barHeight();
        if (!drag().begin(origin, rawY, time, height)) return false;
        Log.i(TAG, mName + ": tracking status bar gesture (" + origin + ", " + height + " px)");
        return true;
    }

    private StatusBarDrag drag() {
        if (mDrag == null) {
            StatusBarDrag.Mover mover = mMoverForTest;
            if (mover == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                mover = new StatusBarDrag.InsetsMover(mWindow);
            }
            float density = mWindow.getContext().getResources().getDisplayMetrics().density;
            int slop = ViewConfiguration.get(mWindow.getContext()).getScaledTouchSlop();
            mDrag = new StatusBarDrag(mDragHost, mover, SwipeFollow.DIRECTION_DP_PER_S * density, slop, mMain::post);
        }
        return mDrag;
    }

    /** What moves the bar, in the tests. Package-private for them. */
    void setMoverForTest(StatusBarDrag.Mover mover) {
        cancelDrag();
        mMoverForTest = mover;
        mDrag = null;
    }

    /** The bar is wanted shown or hidden by other means than the finger: the finger lets it go where it is. */
    private void cancelDrag() {
        if (mDrag != null) mDrag.cancel();
    }

    /** The bar the finger moved settled; from Android 11 the window asks for it so already (StatusBarDrag). */
    private void onDragSettled(boolean shown, boolean fromShown) {
        if (mView == null) {
            return;
        }
        if (shown) {
            mOwnBar = true;
            Log.i(TAG, mName + ": the status bar " + (fromShown ? "stays" : "is shown") + " for " + mHideAfterMs
                    + " ms (the finger)");
            scheduleRehide();
        } else {
            mOwnBar = false;
            mRehideAt = 0L;
            mView.removeCallbacks(mRehide);
            Log.i(TAG, mName + ": the status bar " + (fromShown ? "is hidden again" : "stays hidden") + " (the finger)");
        }
        report();
    }

    /**
     * A swipe down from the top edge while the bar is hidden, as the window saw it (TopEdgeSwipe: the views got
     * ACTION_CANCEL): the system brings the bar for it. From Android 11 the window shows the bar itself at once, so that
     * the bar is its own: it stays the user's time and the surface under it works. Asking for the bar ends a transient
     * bar the system showed first (InsetsPolicy.checkAbortTransient), and the system shows none once the bar is visible
     * (InsetsPolicy.showTransient). Waiting for the transient bar did not work: the window keeps a fake control of the
     * status bar while one is shown (Android 16's InsetsSourceProvider.getControl), so its controllable types do not
     * change and {@link #onStatusBarControl} never heard it (the A55, 2026-12-15: no surface, swipes up and down under
     * the bar did nothing). Up to Android 10 clear the fullscreen flag if the system hasn't already.
     */
    void onEdgeSwipe() {
        peek("swipe down from the top edge");
    }

    /**
     * What a swipe the window cancelled its views for asks for (TopEdgeSwipe.firedAction): {@link TopEdgeSwipe.Action#NONE}
     * for the swipe down from the top edge ({@link #onEdgeSwipe}), the bar hidden or the notifications for a swipe over
     * the surface under the shown bar.
     */
    void onTopSwipe(TopEdgeSwipe.Action action) {
        if (action == TopEdgeSwipe.Action.NONE) {
            onEdgeSwipe();
        } else {
            onSurfaceSwipe(action);
        }
    }

    /** What a swipe over the surface under the shown bar asks for (TopEdgeSwipe.firedAction). */
    void onSurfaceSwipe(TopEdgeSwipe.Action action) {
        if (action == TopEdgeSwipe.Action.HIDE_BAR) {
            hidePeek("swipe up under the bar");
        } else if (action == TopEdgeSwipe.Action.OPEN_SHADE && peeking()) {
            Log.i(TAG, mName + ": a swipe down under the shown status bar: the notifications");
            StatusBarPanel.expand(mWindow.getContext());
        }
    }

    /** From Android 11: the window got or lost the control of the status bar. Package-private for the tests. */
    void onStatusBarControl(boolean controlled) {
        boolean lost = Boolean.TRUE.equals(mControl) && !controlled;
        boolean regained = Boolean.FALSE.equals(mControl) && controlled;
        mControl = controlled;
        if (controlled && mHideOnReturnPending) {
            hideOnReturn("the control of the bar");
        }
        if (regained) {
            if (mOnScreen && mStyle != null) mStyle.applyIcons();
            scheduleVisibilityCheck();
        }
        if (lost && mView != null && mHidden && !mOwnBar && mHasFocus && mOffScreenSince == 0L) {
            Log.d(TAG, mName + ": the window lost the control of the status bar: a transient bar, unless the focus went");
            mView.removeCallbacks(mCheckTransient);
            mView.postDelayed(mCheckTransient, SystemBarRules.TRANSIENT_CHECK_MS);
        }
    }

    /**
     * Back on the screen after {@code awayMs} off it. After another app (SystemBarRules.hideOnReturn) the bar shown for
     * a while before ends now, and the window asks for the hidden bar again once it is the one the bar answers to: at
     * its first focus or control of the bar, or now if it has the focus already. On Android 11 and later the system
     * hides the bar by itself when the window gets the control back and asks for it hidden
     * (InsetsSourceConsumer.setControl, Android 16), yet the owner's A55 kept it shown; asking again costs nothing
     * where it was hidden already.
     */
    private void onReturn(long awayMs) {
        if (mView == null || !SystemBarRules.hideOnReturn(mHidden, awayMs)) {
            return;
        }
        if (peeking()) {
            Log.i(TAG, mName + ": back after " + awayMs + " ms away: the status bar shown before goes at once");
            hideNow();
        }
        mHideOnReturnPending = true;
        if (mView.hasWindowFocus()) {
            hideOnReturn("the focus already");
        }
    }

    /**
     * Asks for the bar the user hides again, once after a return from another app ({@link #onReturn}). From Android 11
     * through the insets controller: a hide alone does nothing while the window asks for the bar hidden already
     * (InsetsController.hide), so the window asks for it shown and hidden in the same frame, which is a change the
     * system hears and which ends a bar the system shows for another reason. Up to Android 10 the system hides the bar
     * by the window's flags as soon as the window is on top, and a bar it showed with a swipe (the flag taken away) is
     * a peek, which {@link #onReturn} ended: nothing more is done there. What the window saw before is logged: the
     * cause on the A55 is not known.
     */
    private void hideOnReturn(String when) {
        mHideOnReturnPending = false;
        if (mView == null || !mHidden || peeking() || (mDrag != null && mDrag.active())) {
            return;
        }
        if (SystemBarRules.transientBars(Build.VERSION.SDK_INT)) {
            WindowInsetsController controller = controller();
            if (controller == null) {
                mHideOnReturnPending = true;
                return;
            }
            WindowInsets insets = mView.getRootWindowInsets();
            Log.i(TAG, mName + ": back from another app (" + when + "): the hidden status bar is asked for again; the"
                    + " window saw it " + (insets == null ? "unknown" : insets.isVisible(WindowInsets.Type.statusBars())
                    ? "shown" : "hidden") + ", control " + mControl + ", focus " + mView.hasWindowFocus());
            mOwnBar = false;
            mReturnHides++;
            controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            setBarShown(controller, true);
            setBarShown(controller, false);
            mHiddenThroughController = true;
            report();
        } else {
            Log.d(TAG, mName + ": back from another app (" + when + "): the window's flags hide the status bar");
        }
    }

    // Focus and control can arrive in either order, even without an onStop. Check once
    // after the transition, using the current root instead of the pre-resume view.
    private void scheduleVisibilityCheck() {
        mMain.removeCallbacks(mVerifyHidden);
        if (mOnScreen && mHasFocus && mHidden && SystemBarRules.transientBars(Build.VERSION.SDK_INT)) {
            mMain.postDelayed(mVerifyHidden, RETURN_CHECK_MS);
        }
    }

    private void verifyHidden() {
        if (!mOnScreen || !mHasFocus || !mHidden || mView == null || !mView.hasWindowFocus()
                || peeking() || (mDrag != null && mDrag.active())) return;
        WindowInsets insets = mView.getRootWindowInsets();
        if (insets != null && insets.isVisible(WindowInsets.Type.statusBars())) {
            hideOnReturn("still visible after focus or control returned");
        }
    }

    /** How often the window asked for the hidden bar again on a return. Package-private for the tests. */
    int returnHides() {
        return mReturnHides;
    }

    private WindowInsetsController controller() {
        return mWindow.getDecorView().getWindowInsetsController();
    }

    /**
     * Asks the insets controller for the bar shown or hidden. The system may be cancelling an insets animation of the
     * bar at this moment: its own show of the bar (a swipe from the screen's top edge) cancels the window's control of
     * it, and a show or hide asked then throws IllegalStateException, which took the launcher down (the owner's A55 log
     * of 2026-12-15). The drag's end comes on a later turn for that reason (StatusBarDrag); should the system still be
     * busy, the same is asked again on the next frame, once, while it is still what the window wants.
     */
    private void setBarShown(WindowInsetsController controller, boolean shown) {
        try {
            if (shown) {
                controller.show(WindowInsets.Type.statusBars());
            } else {
                controller.hide(WindowInsets.Type.statusBars());
            }
        } catch (IllegalStateException e) {
            Log.w(TAG, mName + ": the system is busy with the status bar (" + e.getMessage() + "): it is asked "
                    + (shown ? "shown" : "hidden") + " again on the next frame");
            if (mView == null) {
                return;
            }
            mView.postOnAnimation(() -> {
                if (mView == null || shown != (mOwnBar || !mHidden)) {
                    return; // the window wants something else by now, and asked for it itself
                }
                try {
                    if (shown) {
                        controller.show(WindowInsets.Type.statusBars());
                    } else {
                        controller.hide(WindowInsets.Type.statusBars());
                    }
                } catch (IllegalStateException again) {
                    Log.w(TAG, mName + ": the system is still busy with the status bar: left as it is ("
                            + again.getMessage() + ")");
                }
            });
        }
    }

    /**
     * From Android 11 the window hears when it loses the control of the status bar: a dialog, the notifications or another
     * app took it with the focus (SystemBarRules.ownBarForSwipe declines then). A transient bar does not take it on AOSP:
     * the window keeps a fake control ({@link #onEdgeSwipe}). Kept for a system whose transient bar does take it.
     */
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private final class ControlWatch implements View.OnAttachStateChangeListener,
            WindowInsetsController.OnControllableInsetsChangedListener {
        private final View decor;
        private WindowInsetsController watched;

        ControlWatch(View decor) {
            this.decor = decor;
            decor.addOnAttachStateChangeListener(this);
            // Before attachment the controller can be a temporary proxy. Register on the real root.
            if (decor.isAttachedToWindow()) onViewAttachedToWindow(decor);
        }

        @Override public void onViewAttachedToWindow(View view) {
            watched = view.getWindowInsetsController();
            if (watched != null) watched.addOnControllableInsetsChangedListener(this);
        }

        @Override public void onControllableInsetsChanged(WindowInsetsController source, int types) {
            if (source == watched) onStatusBarControl((types & WindowInsets.Type.statusBars()) != 0);
        }

        @Override public void onViewDetachedFromWindow(View view) {
            if (watched != null) watched.removeOnControllableInsetsChangedListener(this);
            watched = null;
            mControl = null;
        }

        void release() {
            decor.removeOnAttachStateChangeListener(this);
            onViewDetachedFromWindow(decor);
        }
    }

    /** Android may keep the same ViewRoot and its insets controller across activity recreation. */
    @SuppressWarnings("deprecation")
    public void release() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mControlWatch != null) {
            mControlWatch.release();
            mControlWatch = null;
        }
        setOnScreen(false);
        cancelDrag();
        mMain.removeCallbacks(mVerifyHidden);
        if (mView != null) {
            mView.removeCallbacks(mRehide);
            mView.removeCallbacks(mCheckTransient);
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) mView.setOnSystemUiVisibilityChangeListener(null);
            mView = null;
        }
        mListener = null;
        mStyle = null;
    }

    /**
     * From Android 11: a transient bar came with a swipe. Asking for the bar shown ends it, and the bar is the window's
     * own, in the window's colours, until {@link #rehide}.
     */
    private void checkTransient() {
        if (mView == null || (mDrag != null && mDrag.active())) {
            return;
        }
        if (!SystemBarRules.ownBarForSwipe(mHidden, mOwnBar, Boolean.FALSE.equals(mControl), mView.hasWindowFocus())) {
            Log.d(TAG, mName + ": the status bar stays the system's (hidden " + mHidden + ", the window's own already "
                    + mOwnBar + ", control " + mControl + ", focus " + mView.hasWindowFocus() + ")");
            return;
        }
        WindowInsetsController controller = controller();
        if (controller == null) {
            return;
        }
        mOwnBar = true;
        setBarShown(controller, true);
        Log.i(TAG, mName + ": the status bar came with a swipe: the window's own for " + mHideAfterMs + " ms");
        scheduleRehide();
        report();
    }

    private void showOrHide() {
        if (mView == null) {
            return; // attach() does it once the window has its view
        }
        cancelDrag();
        mView.removeCallbacks(mRehide);
        mRehideAt = 0L;
        if (SystemBarRules.transientBars(Build.VERSION.SDK_INT)) {
            WindowInsetsController controller = controller();
            if (controller == null) {
                refreshStyle();
                return;
            }
            // The state the user wants, whatever a swipe brought before
            mOwnBar = false;
            mView.removeCallbacks(mCheckTransient);
            if (mHidden) {
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                setBarShown(controller, false);
                mHiddenThroughController = true;
            } else if (mHiddenThroughController) {
                mHiddenThroughController = false;
                setBarShown(controller, true);
                // What the window had before: the behaviour of a window that hides no bar with the legacy flags.
                controller.setSystemBarsBehavior(defaultBehaviour());
            }
        } else {
            mView.setSystemUiVisibility(legacyFlags());
        }
        report();
    }

    @SuppressWarnings("deprecation")
    private static int defaultBehaviour() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? WindowInsetsController.BEHAVIOR_DEFAULT
                : WindowInsetsController.BEHAVIOR_SHOW_BARS_BY_SWIPE;
    }

    /** The view's flags: up to Android 10 the hidden status bar is one of them. */
    private int legacyFlags() {
        boolean hideHere = mHidden && !SystemBarRules.transientBars(Build.VERSION.SDK_INT);
        return baseFlags() | (hideHere ? View.SYSTEM_UI_FLAG_FULLSCREEN : 0);
    }

    private int baseFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R || mStyle == null || mView != mWindow.getDecorView()) {
            return mBaseFlags;
        }
        // Settings uses the decor itself. Changing fullscreen must preserve the current icon choice.
        int ink = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        return (mBaseFlags & ~ink) | (mView.getSystemUiVisibility() & ink);
    }

    /** Up to Android 10: the system took the view's fullscreen flag away, as it does when a swipe shows the bar. */
    private boolean legacyBarShown() {
        return (mView.getSystemUiVisibility() & View.SYSTEM_UI_FLAG_FULLSCREEN) == 0;
    }

    private void onLegacyVisibilityChanged(int visibility) {
        if (mHidden && (visibility & View.SYSTEM_UI_FLAG_FULLSCREEN) == 0) {
            scheduleRehide();
        }
        report();
    }

    private void scheduleRehide() {
        mView.removeCallbacks(mRehide);
        mView.postDelayed(mRehide, mHideAfterMs);
        mRehideAt = SystemClock.uptimeMillis() + mHideAfterMs;
    }

    private void rehide() {
        mRehideAt = 0L;
        if (mView == null || !peeking()) {
            return;
        }
        if (mDrag != null && mDrag.active()) {
            // The finger holds the bar: it goes when the finger lets it, or the user's time after that
            scheduleRehide();
            return;
        }
        boolean focus = mView.hasWindowFocus();
        if (!SystemBarRules.rehide(mHidden, true, focus, mHadFocusWhileShown)) {
            Log.d(TAG, mName + ": the status bar's time is over, but another window has the focus this one had while"
                    + " the bar was shown (the notifications or a dialog over it): it goes the user's time after the"
                    + " focus is back");
            return;
        }
        Log.d(TAG, mName + ": the status bar's time is over" + (focus ? ""
                : " (the window has had no focus while the bar was shown: nothing to wait for)"));
        hideNow();
    }

    private void hideNow() {
        cancelDrag();
        mRehideAt = 0L;
        mView.removeCallbacks(mRehide);
        if (SystemBarRules.transientBars(Build.VERSION.SDK_INT)) {
            WindowInsetsController controller = controller();
            if (controller != null) {
                mOwnBar = false;
                setBarShown(controller, false);
            }
        } else {
            mView.setSystemUiVisibility(legacyFlags());
        }
        report();
    }

    /** Tells the listener when the bar starts or stops being shown for a while. */
    private void report() {
        boolean peeking = peeking();
        if (peeking) {
            mHideOnReturnPending = false;
            mMain.removeCallbacks(mVerifyHidden);
        }
        refreshStyle();
        updateMonitor();
        updateSurfaceWindows(peeking ? "the bar shown" : "the bar hidden");
        if (peeking == mReportedPeeking) {
            return;
        }
        mReportedPeeking = peeking;
        if (peeking && mStyle != null) mStyle.applyIcons();
        // Whether there is a focus to wait for at the end of the bar's time (SystemBarRules.rehide)
        mHadFocusWhileShown = peeking && mView != null && mView.hasWindowFocus();
        Log.d(TAG, mName + ": " + (peeking ? "the status bar is shown for a while; the surface under it reaches "
                + surfaceBottom() + " px (the bar " + barHeight() + " px)" : "the status bar is hidden"));
        if (mListener != null) {
            mListener.onPeekChanged(peeking);
        }
    }

    /** Give the top edge to a single owner and retire it when the launcher goes off screen. */
    private void updateSurfaceWindows(String why) {
        if (mSurfaceWindows != null) {
            if (!mOnScreen) {
                mSurfaceWindows.release();
            } else if (mView != null && mHidden && (!peeking() || homeHiding())) {
                mSurfaceWindows.hiddenEdge(barHeight(), edgeZone(), why);
            } else {
                mSurfaceWindows.cover(SystemBarRules.surfaceWindowsBottom(peeking(), mMonitor != null, surfaceBottom()), why);
            }
        }
    }

    /**
     * Runs the input monitor while the bar is shown for a while and the window is on the screen or has the focus, where
     * one may run (SystemBarRules.monitorWatches).
     */
    private void updateMonitor() {
        // Only home can have a pinned pane holding focus on its behalf.
        boolean wanted = mOnScreen && SystemBarRules.monitorWatches(peeking(), mHasFocus, mSurfaceWindows != null,
                EdgeHandleInput.monitorPossible(Build.VERSION.SDK_INT, LauncherApplication.hasSystemPrivileges()),
                mMonitorUnavailable);
        // The pilfered touch cannot be transferred to the hidden strip in mid-stream.
        if (mMonitor != null && following() && mOnScreen) return;
        if (wanted && mMonitor == null) {
            ViewConfiguration configuration = ViewConfiguration.get(mWindow.getContext());
            StatusBarMonitorTracker tracker = new StatusBarMonitorTracker(configuration.getScaledTouchSlop(),
                    ViewConfiguration.getLongPressTimeout());
            int bar = barHeight();
            int surface = TopEdgeSwipe.surface(bar);
            // On the monitor's thread: whether the touch now is a swipe up it took, whose moves the bar follows
            boolean[] hiding = {false};
            mMonitor = EdgeSwipeMonitor.start("launcher66-status-bar-" + mName, event -> {
                int action = event.getActionMasked();
                float rawY = event.getRawY();
                long time = event.getEventTime();
                if (hiding[0] && action != MotionEvent.ACTION_DOWN) {
                    if (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP
                            || action == MotionEvent.ACTION_CANCEL) {
                        mMain.post(() -> followTouch(action, rawY, time));
                    }
                    hiding[0] = action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL;
                    return null;
                }
                hiding[0] = false;
                StatusBarMonitorTracker.Result result = tracker.onEvent(action, event.getRawX(), rawY, time,
                        event.getPointerCount(), bar, surface);
                if (result == StatusBarMonitorTracker.Result.PILFER_AND_HIDE) {
                    hiding[0] = true;
                    return () -> onTopGesture(TopEdgeSwipe.Verdict.CANCEL, TopEdgeSwipe.Action.HIDE_BAR, action, rawY,
                            time);
                }
                if (result == StatusBarMonitorTracker.Result.PILFER_AND_SHADE) {
                    return () -> onSurfaceSwipe(TopEdgeSwipe.Action.OPEN_SHADE);
                }
                return null;
            });
            // Not tried again for this window: it would fail the same way at every change of the bar
            mMonitorUnavailable = mMonitor == null;
            Log.d(TAG, mName + ": " + (mMonitor != null ? "an input monitor watches the shown status bar"
                    : "no input monitor: the windows watch the surface under the bar"));
        } else if (!wanted && mMonitor != null) {
            mMonitor.dispose();
            mMonitor = null;
        }
    }
}
