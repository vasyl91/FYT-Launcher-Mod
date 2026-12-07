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
     * that app. It is shown again when the launcher is.
     */
    private final Application.ActivityLifecycleCallbacks mLifecycle = new Application.ActivityLifecycleCallbacks() {
        @Override public void onActivityStopped(Activity activity) {
            if (activity == mLauncher) detach();
        }
        @Override public void onActivityStarted(Activity activity) {
            if (activity == mLauncher && mWanted) attach();
        }
        @Override public void onActivityDestroyed(Activity activity) {
            if (activity == mLauncher) hide();
        }
        @Override public void onActivityCreated(Activity activity, Bundle savedInstanceState) { }
        @Override public void onActivityResumed(Activity activity) { }
        @Override public void onActivityPaused(Activity activity) { }
        @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) { }
    };

    private boolean mWanted;

    /** @return whether the window is there; false where the permission to draw over other apps is missing. */
    boolean show(DragLayer dragLayer) {
        mDragLayer = dragLayer;
        mWanted = true;
        mLauncher.getApplication().registerActivityLifecycleCallbacks(mLifecycle);
        return attach();
    }

    boolean isShowing() {
        return mMirror != null;
    }

    /** The window goes for a while (a dialog of the launcher is shown over the folder); {@link #resume} brings it back. */
    void suspend() {
        detach();
    }

    void resume() {
        if (mWanted) {
            attach();
        }
    }

    void hide() {
        mWanted = false;
        mLauncher.getApplication().unregisterActivityLifecycleCallbacks(mLifecycle);
        detach();
    }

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
                dragLayer.getWidth(), dragLayer.getHeight(), type,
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

        Mirror mirror = new Mirror(mLauncher, dragLayer, mFolder);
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
    private static final class Mirror extends View {
        private final Launcher mLauncher;
        private final DragLayer mDragLayer;
        private final Folder mFolder;
        /** The touch that went down closed the menu of an icon of the folder: it does nothing else. */
        private boolean mSwallow;

        Mirror(Launcher launcher, DragLayer dragLayer, Folder folder) {
            super(launcher);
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
            if (action == MotionEvent.ACTION_DOWN) {
                // A touch outside the menu of an icon of the folder closes the menu and nothing else: the folder stays
                mSwallow = mLauncher.closeItemMenuForTouch(event.getDownTime());
            }
            if (mSwallow) {
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    mSwallow = false;
                }
                return true;
            }
            // The window and the DragLayer have the same origin: the event is as the DragLayer would get it
            MotionEvent copy = MotionEvent.obtain(event);
            try {
                mDragLayer.dispatchTouchEvent(copy);
            } finally {
                copy.recycle();
            }
            return true;
        }
    }
}
