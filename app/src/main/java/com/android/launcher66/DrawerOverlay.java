package com.android.launcher66;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Picture;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;

import java.util.function.Consumer;

/**
 * The app drawer above the PiP panes while it slides in or out after a swipe or under the finger (the owner, 2026-12-15,
 * D-146: "the drawer's animation should come over the home screen smoothly, over the PiPs too; the home screen may go
 * with the end of the animation", and "if overlay windows can be made, then the drawer above the PiP too: the only
 * acceptable way"). The drawer itself lies in the launcher's window, under the panes, which are windows above it
 * ({@link WindowLayers}); so while it moves its picture moves in a window of the top layer, above the panes, the bars
 * and the statistics ({@link WindowLayers.Window#DRAWER_OVERLAY}).
 *
 * <p>The rules:
 * <ul>
 *   <li>The window takes no touch and no focus: the finger's touches go on to the launcher's window, where the drawer
 *       (not drawn meanwhile, AppsCustomizeTabHost.setDrawnElsewhere) and the home screen take them as before.</li>
 *   <li>It shows a shade over the whole screen and the drawer's picture, recorded once ({@link Picture}, the drawer's
 *       own drawing, after its layout), where the drawer lies on the screen. A step of the move changes only the
 *       picture's place and alpha and the shade's alpha ({@link #follow}): nothing is drawn again.</li>
 *   <li>The drawer stops drawing in its own window only once the overlay's first frame is on the screen
 *       ({@code onShown}, a frame after the overlay's picture was drawn), and the overlay goes only two frames after it
 *       is let go ({@link #release}), by when the launcher's window has drawn the drawer again: no frame is without
 *       it. A {@link #show} before then keeps the window.</li>
 *   <li>Where it cannot (no window, a picture that cannot be recorded, no frame within {@link #SHOWN_DEADLINE_MS} of the
 *       window's adding) it
 *       says so ({@code onFailed}) and goes: the drawer moves in its own window, under the panes, as before.</li>
 * </ul>
 * Main thread only.
 */
final class DrawerOverlay {

    private static final String TAG = "DrawerOverlay";

    /**
     * How long the overlay may take to be on the screen, from its picture's recording, before the drawer moves in its own
     * window instead, ms.
     */
    static final long SHOWN_DEADLINE_MS = 250L;

    private final Context mContext;
    private final WindowManager mWindowManager;
    private final Handler mMain = new Handler(Looper.getMainLooper());

    private Frame mFrame;
    private boolean mAttached;
    /** The picture of the drawer was drawn by the overlay and is on the screen. */
    private boolean mOnScreen;
    private Runnable mOnShown;
    private Runnable mOnFailed;
    /** A show waits for the drawer's layout to record its picture. */
    private ViewTreeObserver.OnPreDrawListener mWaitingForLayout;
    private View mWaitingDrawer;
    private int mGeneration;

    private final Runnable mDeadline = this::missedDeadline;

    DrawerOverlay(Activity activity) {
        // The launcher's own window manager: a sub-window is added to the launcher's window (BarWindows)
        this(activity, activity.getWindowManager());
    }

    /** With the window manager given: the tests'. */
    DrawerOverlay(Context context, WindowManager windowManager) {
        mContext = context;
        mWindowManager = windowManager;
    }

    /** Runs {@code action} at the start of the frame after the next one: the frames of every window of the app. */
    private static void afterTwoFrames(Runnable action) {
        Choreographer choreographer = Choreographer.getInstance();
        choreographer.postFrameCallback(first -> choreographer.postFrameCallback(second -> action.run()));
    }

    /** Whether the overlay is in use: shown, being shown, or going within two frames. */
    boolean active() {
        return mAttached || mWaitingForLayout != null;
    }

    /** Whether the drawer's picture is on the screen in the overlay now. */
    boolean onScreen() {
        return mAttached && mOnScreen;
    }

    /**
     * Shows the drawer in the overlay: its picture is recorded through {@code draw} (the drawer's own drawing), after its
     * next layout if one is pending, and the window is added, or kept if it was going.
     *
     * @param onShown  once the picture is on the screen (on a later turn): the drawer may stop drawing in its own window
     * @param onFailed when it cannot be shown: the drawer moves in its own window
     * @return false when it cannot be tried at all (no window): {@code onFailed} is not called then
     */
    boolean show(View drawer, Consumer<Canvas> draw, Runnable onShown, Runnable onFailed) {
        if (mWindowManager == null || drawer.getWindowToken() == null) {
            Log.w(TAG, "The drawer cannot move above the panes: the launcher's window is not there");
            return false;
        }
        cancelWaitingForLayout();
        final int generation = ++mGeneration;
        mOnShown = onShown;
        mOnFailed = onFailed;
        mMain.removeCallbacks(mDeadline);
        if (drawer.getWidth() > 0 && drawer.getHeight() > 0 && !drawer.isLayoutRequested()) {
            record(drawer, draw, generation);
            return true;
        }
        // The drawer was just made visible: its picture after its layout, before its first frame
        final ViewTreeObserver observer = drawer.getViewTreeObserver();
        mWaitingDrawer = drawer;
        mWaitingForLayout = new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                cancelWaitingForLayout();
                if (generation == mGeneration) {
                    record(drawer, draw, generation);
                }
                return true;
            }
        };
        observer.addOnPreDrawListener(mWaitingForLayout);
        return true;
    }

    private void cancelWaitingForLayout() {
        if (mWaitingForLayout != null && mWaitingDrawer != null) {
            ViewTreeObserver observer = mWaitingDrawer.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.removeOnPreDrawListener(mWaitingForLayout);
            }
        }
        mWaitingForLayout = null;
        mWaitingDrawer = null;
    }

    private void record(View drawer, Consumer<Canvas> draw, int generation) {
        int width = drawer.getWidth();
        int height = drawer.getHeight();
        Picture picture = new Picture();
        long started = android.os.SystemClock.uptimeMillis();
        try {
            Canvas canvas = picture.beginRecording(Math.max(1, width), Math.max(1, height));
            try {
                draw.accept(canvas);
            } finally {
                picture.endRecording();
            }
        } catch (RuntimeException e) {
            // A bitmap a software canvas cannot draw (a hardware one before Android 9), or anything else
            Log.w(TAG, "The drawer's picture could not be recorded: it moves in its own window (" + e + ")");
            fail(generation);
            return;
        }
        int[] onScreen = new int[2];
        drawer.getLocationOnScreen(onScreen);
        // Where the drawer lies at rest: its own move is the overlay's (follow)
        int x = onScreen[0] - Math.round(drawer.getTranslationX());
        int y = onScreen[1] - Math.round(drawer.getTranslationY());
        if (!attach()) {
            fail(generation);
            return;
        }
        mFrame.setPicture(picture, x, y, width, height);
        mOnScreen = false;
        mFrame.awaitFrame(generation);
        mMain.postDelayed(mDeadline, SHOWN_DEADLINE_MS);
        Log.d(TAG, "The drawer's picture is recorded in " + (android.os.SystemClock.uptimeMillis() - started)
                + " ms (" + width + "x" + height + " at " + x + "," + y + ")");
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
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // The whole screen, wherever the bars and a cutout are: the drawer's place on the screen is the picture's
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

    /**
     * Puts the drawer's picture where the drawer is: {@code translationY} below its place at rest, as transparent as it
     * is, over the shade's {@code shade} (0 none, 1 black).
     */
    void follow(float translationY, float alpha, float shade) {
        if (mFrame == null) {
            return;
        }
        mFrame.follow(translationY, alpha, shade);
    }

    /** The drawer is drawn in its own window again: the overlay goes two frames from now, unless shown again before. */
    void release() {
        cancelWaitingForLayout();
        mMain.removeCallbacks(mDeadline);
        mOnShown = null;
        mOnFailed = null;
        mGeneration++;
        if (!mAttached) {
            return;
        }
        // A show meanwhile changes the generation, and the overlay stays
        final int generation = mGeneration;
        afterTwoFrames(() -> {
            if (generation == mGeneration) {
                removeNow();
            }
        });
    }

    /** Takes the overlay away at once: the launcher goes. */
    void releaseNow() {
        cancelWaitingForLayout();
        mMain.removeCallbacks(mDeadline);
        mOnShown = null;
        mOnFailed = null;
        mGeneration++;
        removeNow();
    }

    private void removeNow() {
        mOnScreen = false;
        if (!mAttached) {
            return;
        }
        mAttached = false;
        if (mFrame != null) {
            mFrame.setPicture(null, 0, 0, 0, 0);
        }
        try {
            mWindowManager.removeViewImmediate(mFrame);
            Log.d(TAG, "The overlay is taken away");
        } catch (RuntimeException e) {
            Log.w(TAG, "Removing the overlay failed: " + e);
        }
    }

    private void shown(int generation) {
        if (generation != mGeneration || !mAttached) {
            return;
        }
        mMain.removeCallbacks(mDeadline);
        mOnScreen = true;
        Runnable onShown = mOnShown;
        mOnShown = null;
        mOnFailed = null;
        if (onShown != null) {
            onShown.run();
        }
    }

    private void missedDeadline() {
        if (mOnShown == null) {
            return;
        }
        Log.w(TAG, "The overlay was not on the screen within " + SHOWN_DEADLINE_MS + " ms: the drawer moves in its own"
                + " window");
        fail(mGeneration);
    }

    private void fail(int generation) {
        if (generation != mGeneration) {
            return;
        }
        Runnable onFailed = mOnFailed;
        mOnShown = null;
        mOnFailed = null;
        mGeneration++;
        mMain.removeCallbacks(mDeadline);
        removeNow();
        if (onFailed != null) {
            onFailed.run();
        }
    }

    /** For the tests: the overlay's frame was drawn, as the window's renderer would say. */
    void frameDrawnForTest() {
        if (mFrame != null) {
            mFrame.drawn();
        }
    }

    /** For the tests: the window's root. */
    View rootForTest() {
        return mFrame;
    }

    /** For the tests: the picture's view. */
    View pictureForTest() {
        return mFrame == null ? null : mFrame.mPictureView;
    }

    /** The overlay's root: the shade over the whole window and the drawer's picture at the drawer's place. */
    @SuppressLint("ViewConstructor")
    private final class Frame extends ViewGroup {

        private final View mShade;
        private final PictureView mPictureView;
        private int mDrawerX;
        private int mDrawerY;
        private int mDrawerWidth;
        private int mDrawerHeight;
        private int mAwaited = -1;

        Frame() {
            super(mContext);
            mShade = new View(mContext);
            mShade.setBackgroundColor(Color.BLACK);
            mShade.setAlpha(0f);
            mPictureView = new PictureView();
            // Its alpha and place change at each step: a layer, so that the picture is not drawn again for them
            mPictureView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
            addView(mShade);
            addView(mPictureView);
        }

        void setPicture(Picture picture, int x, int y, int width, int height) {
            mDrawerX = x;
            mDrawerY = y;
            mDrawerWidth = width;
            mDrawerHeight = height;
            mPictureView.setPicture(picture);
            requestLayout();
        }

        void awaitFrame(int generation) {
            mAwaited = generation;
            mPictureView.invalidate();
        }

        /** The picture was drawn: it is on the screen with the next frame. */
        void drawn() {
            if (mAwaited < 0) {
                return;
            }
            final int generation = mAwaited;
            mAwaited = -1;
            // On the screen with the frame after the one that drew it
            Choreographer.getInstance().postFrameCallback(frameTime -> shown(generation));
        }

        void follow(float translationY, float alpha, float shade) {
            mPictureView.setTranslationY(translationY);
            mPictureView.setAlpha(Math.max(0f, Math.min(1f, alpha)));
            mShade.setAlpha(Math.max(0f, Math.min(1f, shade)));
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = MeasureSpec.getSize(widthMeasureSpec);
            int height = MeasureSpec.getSize(heightMeasureSpec);
            setMeasuredDimension(width, height);
            mShade.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
            mPictureView.measure(MeasureSpec.makeMeasureSpec(mDrawerWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(mDrawerHeight, MeasureSpec.EXACTLY));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            mShade.layout(0, 0, r - l, b - t);
            int[] me = new int[2];
            getLocationOnScreen(me);
            int x = mDrawerX - me[0];
            int y = mDrawerY - me[1];
            mPictureView.layout(x, y, x + mDrawerWidth, y + mDrawerHeight);
        }

        /** The drawer's picture, drawn once into the view's layer. */
        private final class PictureView extends View {

            private Picture mPicture;

            PictureView() {
                super(mContext);
            }

            void setPicture(Picture picture) {
                mPicture = picture;
                invalidate();
            }

            @Override
            protected void onDraw(Canvas canvas) {
                if (mPicture != null) {
                    canvas.drawPicture(mPicture);
                    drawn();
                }
            }
        }
    }
}
