package com.android.launcher66;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;

import java.util.function.Consumer;

/** Draws the drawer above the pane windows. Only the original view receives input (D-147). */
final class DrawerOverlay {
    private static final String TAG = "DrawerOverlay";
    static final long SHOWN_DEADLINE_MS = 250L;
    private static final long FADE_MS = 90L;

    private final Context mContext;
    private final WindowManager mWindowManager;
    private final Handler mMain = new Handler(Looper.getMainLooper());
    private Frame mFrame;
    private boolean mAttached;
    private boolean mOnScreen;
    private int mGeneration;
    private View mDrawer;
    private ViewTreeObserver.OnPreDrawListener mLayout;
    private Fence mFence;
    private Runnable mOnShown;
    private Runnable mOnFailed;
    private long mStarted;

    DrawerOverlay(Activity activity) {
        this(activity, activity.getWindowManager());
    }

    DrawerOverlay(Context context, WindowManager windowManager) {
        mContext = context;
        mWindowManager = windowManager;
    }

    boolean active() {
        return mAttached || mLayout != null;
    }

    boolean onScreen() {
        return mAttached && mOnScreen;
    }

    boolean show(View drawer, Consumer<Canvas> draw, DrawerWallpaper.Backdrop backdrop,
                 Runnable onShown, Runnable onFailed) {
        reset();
        if (mWindowManager == null || drawer.getWindowToken() == null) {
            removeNow();
            return false;
        }
        mStarted = android.os.SystemClock.uptimeMillis();
        mDrawer = drawer;
        mOnShown = onShown;
        mOnFailed = onFailed;
        if (mFrame == null) mFrame = new Frame();
        mFrame.drawDrawer = draw;
        mFrame.wallpaper = backdrop;
        mFrame.content.invalidate();
        mFrame.invalidate();
        int generation = mGeneration;
        // Arm before waiting for layout. A detached or never measured drawer must also time out.
        mMain.postDelayed(mDeadline, SHOWN_DEADLINE_MS);
        if (drawer.isLayoutRequested() || drawer.getWidth() == 0 || drawer.getHeight() == 0) {
            mLayout = () -> {
                if (generation == mGeneration) {
                    removeLayoutListener();
                    prepare(generation);
                }
                return true;
            };
            drawer.getViewTreeObserver().addOnPreDrawListener(mLayout);
            drawer.invalidate();
        } else {
            prepare(generation);
        }
        return true;
    }

    private void prepare(int generation) {
        if (mDrawer.getWidth() <= 0 || mDrawer.getHeight() <= 0 || !attach()) {
            fail(generation);
            return;
        }
        int[] location = new int[2];
        mDrawer.getLocationOnScreen(location);
        mFrame.x = location[0] - Math.round(mDrawer.getTranslationX());
        mFrame.y = location[1] - Math.round(mDrawer.getTranslationY());
        mFrame.requestLayout();
        mFence = new Fence(mFrame, () -> shown(generation));
    }

    private final Runnable mDeadline = () -> fail(mGeneration);

    private void shown(int generation) {
        if (generation != mGeneration || !mAttached || mOnShown == null) return;
        stopWaiting();
        mOnScreen = true;
        Runnable action = mOnShown;
        mOnShown = null;
        Log.d(TAG, "Overlay frame ready in " + (android.os.SystemClock.uptimeMillis() - mStarted) + " ms");
        action.run();
    }

    private void fail(int generation) {
        if (generation != mGeneration || mOnFailed == null) return;
        Log.w(TAG, "Overlay unavailable, restoring the launcher drawer");
        Runnable failure = mOnFailed;
        releaseNow();
        failure.run();
    }

    private boolean attach() {
        if (mAttached) {
            return true;
        }
        if (mFrame == null) {
            mFrame = new Frame();
        }
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowLayers.type(WindowLayers.Window.DRAWER_OVERLAY),
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Use the same screen coordinates as the drawer, including cutouts.
            params.setFitInsetsTypes(0);
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.windowAnimations = 0;
        params.setTitle(TAG);
        try {
            BarWindows.addEveryPageBar(mWindowManager, mFrame, params, "Drawer overlay");
            mAttached = true;
            Log.d(TAG, "The overlay is added above the panes");
        } catch (RuntimeException e) {
            Log.w(TAG, "The overlay could not be added: the drawer moves in its own window (" + e + ")");
        }
        return mAttached;
    }

    void follow(float translationY, float alpha, float shade) {
        if (mFrame == null) return;
        mFrame.content.setTranslationY(translationY);
        mFrame.content.setAlpha(alpha);
        mFrame.shade = shade;
        mFrame.invalidate();
    }

    /** Ensure the last movement has been submitted before taking down the panes underneath. */
    void whenCovered(Runnable action) {
        if (!onScreen()) {
            action.run();
            return;
        }
        stopWaiting();
        // Include app labels and icons populated since the initial layout in the handoff.
        mFrame.content.invalidate();
        mFence = new Fence(mFrame, action);
        mMain.postDelayed(mDeadline, SHOWN_DEADLINE_MS);
    }

    /** Wait for the original drawer to render at its final position, then blend to the real wallpaper. */
    void releaseAfter(View drawer) {
        if (!onScreen() || drawer.getWindowToken() == null) {
            releaseNow();
            return;
        }
        stopWaiting();
        mOnFailed = null;
        mOnShown = null;
        final int generation = ++mGeneration;
        mFence = new Fence(drawer, () -> {
            Log.d(TAG, "Launcher frame ready, handing off generation " + generation);
            if (!mFrame.isAttachedToWindow()) {
                releaseNow();
                return;
            }
            mFrame.animate().alpha(0f).setDuration(FADE_MS).withEndAction(() -> {
                if (generation == mGeneration) releaseNow();
            }).start();
        });
        // Backstop for a window stopped between pre-draw and submission or disabled animations.
        mMain.postDelayed(mReleaseDeadline, SHOWN_DEADLINE_MS + FADE_MS);
    }

    private final Runnable mReleaseDeadline = this::releaseNow;

    private void stopWaiting() {
        mMain.removeCallbacks(mDeadline);
        mMain.removeCallbacks(mReleaseDeadline);
        if (mFence != null) {
            mFence.cancel();
            mFence = null;
        }
    }

    private void removeLayoutListener() {
        if (mLayout != null) {
            ViewTreeObserver observer = mDrawer.getViewTreeObserver();
            if (observer.isAlive()) observer.removeOnPreDrawListener(mLayout);
            mLayout = null;
        }
    }

    private void reset() {
        mGeneration++;
        stopWaiting();
        removeLayoutListener();
        mOnScreen = false;
        mOnShown = null;
        mOnFailed = null;
        mDrawer = null;
        if (mFrame != null) {
            mFrame.animate().cancel();
            mFrame.setAlpha(1f);
            mFrame.drawDrawer = null;
            mFrame.wallpaper = null;
        }
    }

    void releaseNow() {
        reset();
        removeNow();
    }

    private void removeNow() {
        if (!mAttached) return;
        mAttached = false;
        try {
            mWindowManager.removeViewImmediate(mFrame);
        } catch (RuntimeException e) {
            Log.w(TAG, "Removing overlay failed", e);
        }
        mFrame = null;
    }

    /** One-shot callback tied to a specific window and generation. */
    private final class Fence implements ViewTreeObserver.OnPreDrawListener, ViewTreeObserver.OnDrawListener {
        final View view;
        final int generation = mGeneration;
        final Runnable action;
        final int previousDraw;
        final Runnable submit = () -> mMain.post(this::deliver);
        boolean waitingForDraw;

        Fence(View view, Runnable action) {
            this.view = view;
            this.action = action;
            previousDraw = view instanceof AppsCustomizeTabHost host ? host.drawCount() : -1;
            view.getViewTreeObserver().addOnPreDrawListener(this);
            view.invalidate();
        }

        @Override public boolean onPreDraw() {
            ViewTreeObserver observer = view.getViewTreeObserver();
            observer.removeOnPreDrawListener(this);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && view.isHardwareAccelerated()) {
                observer.registerFrameCommitCallback(submit);
            } else {
                waitingForDraw = true;
                observer.addOnDrawListener(this);
            }
            return true;
        }

        @Override public void onDraw() {
            if (!waitingForDraw) return;
            waitingForDraw = false;
            view.postOnAnimation(this::deliver);
        }

        void deliver() {
            if (generation != mGeneration || mFence != this) return;
            cancel();
            if (view instanceof AppsCustomizeTabHost host && host.drawCount() == previousDraw) {
                // A frame of the decor alone does not prove that the drawer was drawn.
                mFence = new Fence(view, action);
                return;
            }
            mFence = null;
            mMain.removeCallbacks(mDeadline);
            action.run();
        }

        void cancel() {
            ViewTreeObserver observer = view.getViewTreeObserver();
            if (!observer.isAlive()) return;
            observer.removeOnPreDrawListener(this);
            observer.removeOnDrawListener(this);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) observer.unregisterFrameCommitCallback(submit);
        }
    }

    @SuppressLint("ViewConstructor")
    private final class Frame extends ViewGroup {
        final View content;
        Consumer<Canvas> drawDrawer;
        DrawerWallpaper.Backdrop wallpaper;
        int x, y;
        float shade;

        Frame() {
            super(mContext);
            setWillNotDraw(false);
            content = new View(mContext) {
                @Override protected void onDraw(Canvas canvas) {
                    if (drawDrawer == null) return;
                    try {
                        drawDrawer.accept(canvas);
                    } catch (RuntimeException e) {
                        Log.w(TAG, "Drawer mirror failed", e);
                        int generation = mGeneration;
                        drawDrawer = null;
                        mMain.post(() -> fail(generation));
                    }
                }
            };
            addView(content);
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            setMeasuredDimension(MeasureSpec.getSize(widthSpec), MeasureSpec.getSize(heightSpec));
            if (mDrawer == null) return;
            content.measure(MeasureSpec.makeMeasureSpec(mDrawer.getWidth(), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(mDrawer.getHeight(), MeasureSpec.EXACTLY));
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int[] at = new int[2];
            getLocationOnScreen(at);
            int left = x - at[0], top = y - at[1];
            content.layout(left, top, left + content.getMeasuredWidth(), top + content.getMeasuredHeight());
        }

        @Override protected void onDraw(Canvas canvas) {
            canvas.drawColor(Color.argb(Math.round(255f * shade), 0, 0, 0));
            if (wallpaper != null) {
                wallpaper.draw(canvas, getWidth(), getHeight(), content.getTranslationY());
            }
        }
    }

    void frameDrawnForTest() {
        Fence fence = mFence;
        if (fence != null) mMain.post(fence::deliver);
    }

    View rootForTest() { return mFrame; }
    View pictureForTest() { return mFrame == null ? null : mFrame.content; }
}
