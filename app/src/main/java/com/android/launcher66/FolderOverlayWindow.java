package com.android.launcher66;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowManager;

/**
 * Shows the open folder over every window on the screen, the windows of other apps and of the panes
 * (ActivityView and the like) included, which a view inside the launcher's own window can never be.
 *
 * <p>The folder itself does not move: it stays in the DragLayer, where it is, with all its logic (drag and
 * drop, closing on a touch outside, Back, the keyboard). This window only
 * <ul>
 *   <li>draws what the DragLayer draws of it: the folder, as it is (position, size, scale and alpha of its
 *       animation) and the icon that is being dragged, and</li>
 *   <li>hands the touches that come to it to the DragLayer, as if they had been made on it.</li>
 * </ul>
 * The window has the size and the place of the DragLayer, so the coordinates of both are the same. It takes no
 * focus: the keyboard and the keys stay with the launcher.
 *
 * <p>Without the permission to draw over other apps nothing is shown ({@link #show} returns false) and the folder
 * is what it was.
 */
final class FolderOverlayWindow {
    private static final String TAG = "Launcher.FolderOverlay";

    /** Asked while the overlay gives way to a window of the launcher's own. */
    interface Condition {
        boolean holds();
    }

    private final Launcher mLauncher;
    private final Folder mFolder;
    private Mirror mMirror;
    private DragLayer mDragLayer;
    private ViewTreeObserver mObserver;

    FolderOverlayWindow(Launcher launcher, Folder folder) {
        mLauncher = launcher;
        mFolder = folder;
    }

    private final ViewTreeObserver.OnDrawListener mDrawListener = new ViewTreeObserver.OnDrawListener() {
        @Override
        public void onDraw() {
            // Something of the launcher is drawn (the folder animates, the cursor blinks, an icon is dragged)
            Mirror mirror = mMirror;
            if (mirror != null) {
                mirror.postInvalidateOnAnimation();
            }
        }
    };

    /**
     * The launcher is not what the person sees (another app is in front of it): the window must not stay over
     * that app. It is shown again when the launcher is, unless it was to go (FolderOverlayState's rules).
     */
    private final Application.ActivityLifecycleCallbacks mLifecycle = new Application.ActivityLifecycleCallbacks() {
        @Override public void onActivityStopped(Activity activity) {
            if (activity != mLauncher) return;
            if (mState.onStopped() == FolderOverlayState.OnStop.HIDE) {
                hideNow();
            } else {
                detach();
            }
        }
        @Override public void onActivityStarted(Activity activity) {
            if (activity != mLauncher) return;
            mState.started();
            if (mState.attachOnStart()) attach();
        }
        @Override public void onActivityDestroyed(Activity activity) {
            if (activity == mLauncher) hideNow();
        }
        @Override public void onActivityCreated(Activity activity, Bundle savedInstanceState) { }
        @Override public void onActivityResumed(Activity activity) {
            if (activity == mLauncher && mState.attachOnResume()) attach();
        }
        @Override public void onActivityPaused(Activity activity) {
            if (activity == mLauncher) mState.paused();
        }
        @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) { }
    };

    private final FolderOverlayState mState = new FolderOverlayState();
    /** The bottom of the screen the window leaves free, for the keyboard: the keyboard's touches are its own. */
    private int mBottomInset;

    /**
     * The window, which lies over the whole screen, would take the touches meant for the keyboard (and hand them to
     * the DragLayer as touches outside the folder, which end the editing of the name). So while the keyboard is up
     * it ends over it.
     */
    void setBottomInset(int px) {
        px = Math.max(0, px);
        if (px == mBottomInset) {
            return;
        }
        mBottomInset = px;
        Mirror mirror = mMirror;
        DragLayer dragLayer = mDragLayer;
        if (mirror != null && dragLayer != null && mirror.isAttachedToWindow()) {
            WindowManager.LayoutParams lp = (WindowManager.LayoutParams) mirror.getLayoutParams();
            lp.height = Math.max(1, dragLayer.getHeight() - mBottomInset);
            try {
                windowManager().updateViewLayout(mirror, lp);
            } catch (RuntimeException e) {
                Log.w(TAG, "the overlay window could not be resized", e);
            }
        }
    }

    /** @return whether the window is there; false where the permission to draw over other apps is missing. */
    boolean show(DragLayer dragLayer) {
        mDragLayer = dragLayer;
        if (mState.show()) {
            mLauncher.getApplication().registerActivityLifecycleCallbacks(mLifecycle);
        }
        return attach();
    }

    /** The popup can be a child of the mirror while the folder itself stays in the activity. */
    View menuParent(View fallback) {
        return mMirror != null && mMirror.isAttachedToWindow() ? mMirror : fallback;
    }

    boolean isShowing() {
        return mMirror != null;
    }

    /**
     * An app was started while the folder is open: the window goes off the screen at once, so that the folder does
     * not hang over the app's opening until the launcher's stop. It comes back with the launcher (FolderOverlayState).
     */
    void yieldToApp() {
        if (mMirror == null || !mState.yieldToApp()) {
            return;
        }
        detach();
        DragLayer dragLayer = mDragLayer;
        if (dragLayer != null) {
            dragLayer.postDelayed(() -> {
                if (mState.attachAfterYield()) {
                    Log.d(TAG, "the launcher was not paused after the app's start, the folder's window is back");
                    attach();
                }
            }, YIELD_CHECK_MS);
        }
    }

    /** How long after an app's start the launcher must have been paused, or the window comes back. */
    private static final long YIELD_CHECK_MS = 1000;

    /** The window goes for a while (a dialog of the launcher is shown over the folder); {@link #resume} brings it back. */
    void suspend() {
        detach();
    }

    void resume() {
        if (mState.wanted()) {
            attach();
        }
    }

    /**
     * The folder is closed and its window goes. Not while a finger is down on it: the gesture belongs to this window,
     * and when the window is gone the system ends the gesture and what the finger drags (an icon taken out of the
     * folder, which closes as the icon leaves it) stops where it is. The window then draws and hands on what the
     * DragLayer drags, over everything, until the finger is lifted.
     */
    void hide() {
        mBottomInset = 0;
        if (mMirror != null && mMirror.gestureActive()) {
            mState.hideLater();
            return;
        }
        hideNow();
    }

    private void hideNow() {
        if (mState.hideNow()) {
            mLauncher.getApplication().unregisterActivityLifecycleCallbacks(mLifecycle);
        }
        detach();
    }

    /** The finger was lifted (or the gesture was cancelled): a window that was to go goes, after the drop's animation. */
    private void onGestureEnded() {
        final Mirror mirror = mMirror;
        if (mState.hidePending() && mirror != null) {
            mirror.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (mState.hidePending() && mMirror == mirror) {
                        hideNow();
                    }
                }
            }, DROP_ANIMATION_MS);
        }
    }

    private static final long DROP_ANIMATION_MS = 400;

    private boolean attach() {
        if (mMirror != null) return true;
        DragLayer dragLayer = mDragLayer;
        if (dragLayer == null || dragLayer.getWidth() <= 0 || dragLayer.getHeight() <= 0) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(mLauncher)) {
            Log.d(TAG, "no permission to draw over other apps, the folder stays in the launcher's window");
            return false;
        }
        int[] pos = new int[2];
        dragLayer.getLocationOnScreen(pos);

        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                dragLayer.getWidth(), Math.max(1, dragLayer.getHeight() - mBottomInset), type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.x = pos[0];
        lp.y = pos[1];
        lp.setTitle("FolderOverlay");

        Mirror mirror = new Mirror(mLauncher, dragLayer, mFolder, this);
        try {
            windowManager().addView(mirror, lp);
        } catch (RuntimeException e) {   // BadTokenException, SecurityException
            Log.w(TAG, "the overlay window could not be added", e);
            return false;
        }
        mMirror = mirror;
        mObserver = dragLayer.getViewTreeObserver();
        mObserver.addOnDrawListener(mDrawListener);
        return true;
    }

    private void detach() {
        if (mObserver != null) {
            if (!mObserver.isAlive() && mDragLayer != null) {
                mObserver = mDragLayer.getViewTreeObserver();
            }
            if (mObserver.isAlive()) {
                mObserver.removeOnDrawListener(mDrawListener);
            }
            mObserver = null;
        }
        Mirror mirror = mMirror;
        mMirror = null;
        if (mirror != null) {
            try {
                windowManager().removeViewImmediate(mirror);
            } catch (RuntimeException e) {
                Log.w(TAG, "the overlay window could not be removed", e);
            }
        }
    }

    private WindowManager windowManager() {
        return (WindowManager) mLauncher.getSystemService(Context.WINDOW_SERVICE);
    }

    /** The view of the window: draws the folder and the dragged icon, gives the touches to the DragLayer. */
    static final class Mirror extends View {
        private final Launcher mLauncher;
        private final DragLayer mDragLayer;
        private final Folder mFolder;
        private final FolderOverlayWindow mOwner;

        @Override protected void onDetachedFromWindow() {
            if (mGestureActive && mLauncher.getWorkspace() != null) {
                mLauncher.getWorkspace().homeGestures().cancel();
            }
            super.onDetachedFromWindow();
            if (mOwner.mMirror != this) return;
            mOwner.mMirror = null;
            if (mOwner.mState.hidePending()) mOwner.hideNow();
            else mOwner.detach();
        }
        /** A finger is down on the window (its touch is handed to the DragLayer). */
        private boolean mGestureActive;

        Mirror(Launcher launcher, DragLayer dragLayer, Folder folder, FolderOverlayWindow owner) {
            super(launcher);
            mOwner = owner;
            mLauncher = launcher;
            mDragLayer = dragLayer;
            mFolder = folder;
            setWillNotDraw(false);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            // In the order of the DragLayer, so that what is dragged is over the folder
            int count = mDragLayer.getChildCount();
            for (int i = 0; i < count; i++) {
                View child = mDragLayer.getChildAt(i);
                if (child == mFolder || child instanceof DragView) {
                    drawLikeDragLayer(canvas, child);
                }
            }
        }

        /** The child where, how big and how opaque the DragLayer draws it. */
        private static void drawLikeDragLayer(Canvas canvas, View child) {
            if (child.getVisibility() != VISIBLE || child.getWidth() <= 0 || child.getHeight() <= 0) return;
            int saved = canvas.save();
            canvas.translate(child.getLeft() + child.getTranslationX(),
                    child.getTop() + child.getTranslationY());
            canvas.scale(child.getScaleX(), child.getScaleY(), child.getPivotX(), child.getPivotY());
            int alpha = Math.round(child.getAlpha() * 255);
            if (alpha < 255) {
                canvas.saveLayerAlpha(0, 0, child.getWidth(), child.getHeight(), Math.max(alpha, 0));
            }
            child.draw(canvas);
            canvas.restoreToCount(saved);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            // Every touch goes to the DragLayer, the one that closed an icon's menu too: there the folder is the frame
            // of the touch, and a single tap that closed the menu or the folder does nothing else (OutsideTap)
            if (action == MotionEvent.ACTION_DOWN) {
                mGestureActive = true;
            }
            // The window and the DragLayer have the same origin: the event is as the DragLayer would get it
            MotionEvent copy = MotionEvent.obtain(event);
            try {
                // This window bypasses Launcher.dispatchTouchEvent. Observe the same sequence here
                // so a swipe beside the folder reaches the drawer or status bar above PiP too.
                mLauncher.getWorkspace().homeGestures().dispatch(copy, mDragLayer::dispatchTouchEvent);
            } finally {
                copy.recycle();
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                mGestureActive = false;
                mOwner.onGestureEnded();
            }
            return true;
        }

        boolean gestureActive() {
            return mGestureActive;
        }
    }
}
