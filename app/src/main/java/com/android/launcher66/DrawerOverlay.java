package com.android.launcher66;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.view.WindowManager;

import java.util.function.Consumer;

/**
 * Draws the drawer above the pane windows. Only the original view receives input (D-147).
 * With an always visible theme strip the mirror leaves its entire band clear, including the shade
 * and wallpaper. A close starts with the drawer at the top, so even its first frame must respect the strip.
 */
final class DrawerOverlay {
    private static final String TAG = "DrawerOverlay";
    // On a cold layout the first frame alone took over 400 ms on the A55.
    // These are failure guards. A successful frame always hands off immediately.
    static final long SHOWN_DEADLINE_MS = 1000L;

    private final Context mContext;
    private final WindowManager mWindowManager;
    private final Handler mMain = new Handler(Looper.getMainLooper());
    private Frame mFrame;
    private boolean mAttached;
    private boolean mOnScreen;
    private int mGeneration;
    private View mDrawer;
    private androidx.core.view.OneShotPreDrawListener mLayout;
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
        // A close just after the opening committed already has a full, submitted cover.
        boolean reuse = onScreen() && mDrawer == drawer && mOnFailed == null;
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
        if (reuse) {
            shown(generation);
            return true;
        }
        // Arm before waiting for layout. A detached or never measured drawer must also time out.
        mMain.postDelayed(mDeadline, SHOWN_DEADLINE_MS);
        if (drawer.isLayoutRequested() || drawer.getWidth() == 0 || drawer.getHeight() == 0) {
            mLayout = androidx.core.view.OneShotPreDrawListener.add(drawer, () -> {
                if (generation == mGeneration) {
                    mLayout = null;
                    prepare(generation);
                }
            });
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
        // Keep the cost of the launcher layout out of the new window's first frame budget.
        mMain.removeCallbacks(mDeadline);
        mMain.postDelayed(mDeadline, SHOWN_DEADLINE_MS);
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
            int fixed = StatusBarStyle.fixedFillHeight(mWindowManager);
            if (fixed > 0) {
                // Both windows are in the same layer. Replacing the strip would let the drawer's first
                // frame cover the original while the replacement was still waiting for its own first frame.
                BarWindows.addAbovePanes(mWindowManager, mFrame, params, "Drawer overlay");
                ImeAnchor.raise(mWindowManager, mContext, params.token);
            } else {
                BarWindows.addEveryPageBar(mWindowManager, mFrame, params, "Drawer overlay");
            }
            mAttached = true;
            Log.d(TAG, "The overlay is added above the panes. Fixed status bar height is " + fixed + " px.");
        } catch (RuntimeException e) {
            Log.w(TAG, "The overlay could not be added: the drawer moves in its own window (" + e + ")");
        }
        return mAttached;
    }

    void follow(float translationY, float alpha, float shade) {
        if (mFrame == null) return;
        mFrame.sheet.setTranslationY(translationY);
        mFrame.sheet.setAlpha(alpha);
        mFrame.sheet.invalidateOutline();
        mFrame.sheet.invalidate();
        mFrame.shade = shade;
        mFrame.invalidate();
    }

    /** Something in the drawer looks different now. Its views tell their own window only, which leaves the drawing to this one. */
    void refresh() {
        if (mFrame != null) mFrame.content.invalidate();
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

    /** A second gesture took the opening before the last cover frame was submitted. */
    void cancelCover() {
        stopWaiting();
    }

    /** Keep the same crop behind the live icons. Only a temporary fallback needs to fade. */
    void releaseAfter(View drawer) {
        if (!onScreen() || drawer.getWindowToken() == null) {
            releaseNow();
            return;
        }
        stopWaiting();
        mOnFailed = null;
        mOnShown = null;
        ++mGeneration;
        if (drawer instanceof AppsCustomizeTabHost host) host.holdBackdrop(mFrame.wallpaper);
        mFence = new Fence(drawer, mReleaseDeadline);
        mMain.postDelayed(mReleaseDeadline, SHOWN_DEADLINE_MS);
    }

    private final Runnable mReleaseDeadline = () -> {
        View live = mDrawer;
        releaseNow();
        if (live instanceof AppsCustomizeTabHost host) host.fadeBackdrop();
    };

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
            mLayout.removeListener();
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
            mFrame.drawDrawer = null;
            mFrame.wallpaper = null;
        }
    }

    void releaseNow() {
        reset();
        removeNow();
    }

    private void removeNow() {
        // Also drop a frame whose layout or window registration was interrupted.
        Frame frame = mFrame;
        mFrame = null;
        if (!mAttached) return;
        mAttached = false;
        try {
            mWindowManager.removeViewImmediate(frame);
        } catch (RuntimeException e) {
            Log.w(TAG, "Removing overlay failed", e);
        }
    }

    /** One-shot callback tied to a specific window and generation. */
    private final class Fence implements ViewTreeObserver.OnPreDrawListener, ViewTreeObserver.OnDrawListener {
        final View view;
        final int generation = mGeneration;
        final Runnable action;
        final int previousDraw;
        ViewTreeObserver registered;
        final Runnable submit = () -> {
            if (Looper.myLooper() == mMain.getLooper()) deliver();
            else mMain.post(this::deliver);
        };
        boolean waitingForDraw;

        Fence(View view, Runnable action) {
            this.view = view;
            this.action = action;
            previousDraw = view instanceof AppsCustomizeTabHost host ? host.drawCount() : -1;
            registered = view.getViewTreeObserver();
            registered.addOnPreDrawListener(this);
            view.invalidate();
        }

        @Override public boolean onPreDraw() {
            ViewTreeObserver observer = registered = view.getViewTreeObserver();
            observer.removeOnPreDrawListener(this);
            if (generation != mGeneration || mFence != this) return true;
            if (mOnFailed != null) {
                mMain.removeCallbacks(mDeadline);
                mMain.postDelayed(mDeadline, SHOWN_DEADLINE_MS);
            }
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
            ViewTreeObserver observer = registered.isAlive() ? registered : view.getViewTreeObserver();
            if (!observer.isAlive()) return;
            observer.removeOnPreDrawListener(this);
            observer.removeOnDrawListener(this);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) observer.unregisterFrameCommitCallback(submit);
        }
    }

    @SuppressLint("ViewConstructor")
    private final class Frame extends ViewGroup {
        final View content;
        final ViewGroup sheet;
        final int[] origin = new int[2];
        Consumer<Canvas> drawDrawer;
        DrawerWallpaper.Backdrop wallpaper;
        int x, y;
        float shade;

        @Override protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            // The window manager may dismiss a panel independently of releaseNow().
            if (mFrame != this) return;
            mAttached = false;
            Runnable fallback = mOnFailed;
            reset();
            mFrame = null;
            if (fallback != null) {
                int generation = mGeneration;
                mMain.post(() -> {
                    if (generation == mGeneration) fallback.run();
                });
            }
        }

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
            // Isolate alpha and clipping on one hardware layer. The icon display list can be
            // reused while the fixed wallpaper is drawn in screen coordinates below it.
            sheet = new ViewGroup(mContext) {
                @Override protected void onMeasure(int widthSpec, int heightSpec) {
                    setMeasuredDimension(MeasureSpec.getSize(widthSpec), MeasureSpec.getSize(heightSpec));
                    if (mDrawer == null) return;
                    content.measure(MeasureSpec.makeMeasureSpec(mDrawer.getWidth(), MeasureSpec.EXACTLY),
                            MeasureSpec.makeMeasureSpec(mDrawer.getHeight(), MeasureSpec.EXACTLY));
                }

                @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
                    Frame.this.getLocationOnScreen(origin);
                    int left = x - origin[0], top = y - origin[1];
                    content.layout(left, top, left + content.getMeasuredWidth(), top + content.getMeasuredHeight());
                }


                @Override protected void onDraw(Canvas canvas) {
                    if (wallpaper == null) return;
                    int saved = canvas.save();
                    canvas.translate(0f, -getTranslationY());
                    wallpaper.draw(canvas, getWidth(), getHeight(), getTranslationY());
                    canvas.restoreToCount(saved);
                }
            };
            sheet.setWillNotDraw(false);
            sheet.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    float radius = DrawerOverlayRule.topRadius(view.getTranslationY(),
                            getResources().getDisplayMetrics().density, view.getWidth());
                    // Extend the lower corners beyond the view. Only the leading edge is rounded.
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight() + (int) Math.ceil(radius), radius);
                }
            });
            sheet.setClipToOutline(true);
            sheet.addView(content);
            addView(sheet);
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            setMeasuredDimension(MeasureSpec.getSize(widthSpec), MeasureSpec.getSize(heightSpec));
            sheet.measure(MeasureSpec.makeMeasureSpec(getMeasuredWidth(), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY));
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            sheet.layout(0, 0, getWidth(), getHeight());
        }

        @Override public void draw(Canvas canvas) {
            int fixed = StatusBarStyle.fixedFillHeight(mWindowManager);
            if (fixed == 0) {
                super.draw(canvas);
                return;
            }
            int save = canvas.save();
            getLocationOnScreen(origin);
            canvas.clipRect(0, Math.max(0, fixed - origin[1]), getWidth(), getHeight());
            super.draw(canvas);
            canvas.restoreToCount(save);
        }

        @Override protected void onDraw(Canvas canvas) {
            canvas.drawColor(Color.argb(Math.round(255f * shade), 0, 0, 0));
        }
    }

    void frameDrawnForTest() {
        Fence fence = mFence;
        if (fence != null) mMain.post(fence::deliver);
    }

    View rootForTest() { return mFrame; }
    View pictureForTest() { return mFrame == null ? null : mFrame.sheet; }
}
