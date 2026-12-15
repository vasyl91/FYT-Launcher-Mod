package com.android.launcher66;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The surface under the status bar shown for a while (StatusBarPeek, D-144) where the launcher's own window cannot watch
 * it: over the PiP panes, which are windows above the launcher's (the owner on the A55, 2026-12-15: a swipe up or down
 * under the bar worked beside a PiP and did nothing over it). It does what the edge handle of the auto-hide bar does
 * ({@link HorizontalBarEdgeHandle}), in its way:
 * <ul>
 *   <li>Each pane's part in the surface has a window of its own ({@link SurfaceStrips}) in the top layer of the
 *       launcher's sub-windows ({@link WindowLayers.Window#STATUS_BAR_SURFACE}), above the panes, added when the bar is
 *       shown and taken away when it goes ({@link #cover}). Only over the panes: elsewhere the launcher's window and the
 *       bars' windows watch the surface themselves (TopEdgeSwipe), and a window over them would have to hand their
 *       taps on.</li>
 *   <li>A swipe up or down there is the surface's ({@link TopEdgeSwipe}): the bar goes, or the notifications come. Every
 *       other touch goes on to the window under the finger, the pane or the launcher's, as it comes ({@link TouchHandOn}):
 *       a tap and a long press reach the app in the pane at once, and it gets ACTION_CANCEL once a swipe is the
 *       surface's. Unlike the handle, nothing is held back: the handle's own gesture is a sideways swipe, which must not
 *       start a page's scroll first, while a vertical swipe over a pane may begin as the pane's.</li>
 *   <li>Where an input monitor watches the surface (system privileges, Android 10 and later: the FYT units) there are no
 *       such windows (SystemBarRules.surfaceWindowsBottom): the monitor sees the touches over every window. Nothing of
 *       the launcher lies over FYT's own pinned PiP, a task above the launcher; only the monitor works there.</li>
 *   <li>A window whose gesture is being handed on is taken away only once that gesture ends (EdgeHandlePass), so that
 *       the pane does not lose a tap in the middle.</li>
 * </ul>
 * Main thread only.
 */
final class StatusBarSurfaceWindows implements StatusBarPeek.SurfaceWindows {

    private static final String TAG = "StatusBarSurface";

    /** The panes on the screen now, their rectangles in screen coordinates. */
    interface Panes {
        List<Rect> shown();
    }

    /**
     * A swipe over the surface: its start (TopEdgeSwipe.Verdict.CANCEL, {@code fired} says what it asks for) and the rest
     * of it (SWALLOW), which the status bar follows (StatusBarPeek.onTopGesture); on the main thread, in order.
     */
    interface OnGesture {
        void onTopGesture(TopEdgeSwipe.Verdict verdict, TopEdgeSwipe.Action fired, int action, float rawY, long time);
    }

    private final Activity mActivity;
    private final WindowManager mWindowManager;
    private final TouchHandOn.Finder mFinder;
    private final Panes mPanes;
    private final OnGesture mOnGesture;
    private final Handler mMain = new Handler(Looper.getMainLooper());

    private final List<Strip> mStrips = new ArrayList<>();
    /** Windows taken off the surface whose handed-on gesture has not ended yet (EdgeHandlePass). */
    private final List<Strip> mGoing = new ArrayList<>();
    /** The rectangles the windows lie over, as last laid; for the log and to leave them be when nothing moved. */
    private final List<int[]> mLaid = new ArrayList<>();
    private boolean mAddFailedLogged;

    StatusBarSurfaceWindows(Activity activity, TouchHandOn.Finder finder, Panes panes, OnGesture onGesture) {
        mActivity = activity;
        // The launcher's own window manager: a sub-window is added to the launcher's window (BarWindows)
        mWindowManager = activity.getWindowManager();
        mFinder = finder;
        mPanes = panes;
        mOnGesture = onGesture;
    }

    @Override
    public void cover(int surfaceBottom, String why) {
        List<int[]> panes = new ArrayList<>();
        if (surfaceBottom > 0 && mPanes != null) {
            for (Rect r : mPanes.shown()) {
                panes.add(new int[] {r.left, r.top, r.right, r.bottom});
            }
        }
        List<int[]> wanted = SurfaceStrips.over(panes, surfaceBottom);
        if (same(wanted, mLaid) && allAttached()) {
            return;
        }
        for (Strip strip : new ArrayList<>(mStrips)) {
            strip.remove();
        }
        mLaid.clear();
        for (int[] r : wanted) {
            Strip strip = new Strip(r[0], r[1], r[2] - r[0], r[3] - r[1], surfaceBottom);
            if (strip.add()) {
                mStrips.add(strip);
                mLaid.add(r);
            }
        }
        if (!wanted.isEmpty() || why != null) {
            Log.d(TAG, (mStrips.isEmpty() ? "No window over the panes" : mStrips.size() + " window(s) of the surface over "
                    + "the panes " + describe(mLaid)) + " (" + why + ")");
        }
    }

    @Override
    public boolean covering() {
        return !mStrips.isEmpty();
    }

    /** Takes every window away at once: the launcher goes. */
    void release() {
        List<Strip> all = new ArrayList<>(mStrips);
        all.addAll(mGoing);
        for (Strip strip : all) {
            if (strip.handOn.active()) {
                strip.handOn.cancel(strip, null);
            }
            strip.removeNow();
        }
        mStrips.clear();
        mGoing.clear();
        mLaid.clear();
    }

    private boolean allAttached() {
        for (Strip strip : mStrips) {
            if (!strip.attached) {
                return false;
            }
        }
        return true;
    }

    private static boolean same(List<int[]> a, List<int[]> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!Arrays.equals(a.get(i), b.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static String describe(List<int[]> rects) {
        StringBuilder sb = new StringBuilder();
        for (int[] r : rects) {
            sb.append(sb.length() == 0 ? "" : ", ").append(Arrays.toString(r));
        }
        return sb.toString();
    }

    /** One window over one pane's part in the surface. */
    @SuppressLint("ViewConstructor")
    private final class Strip extends View {

        private final int mX;
        private final int mY;
        private final int mWidth;
        private final int mHeight;
        private final int mSurfaceBottom;
        private final TopEdgeSwipe mGate;
        final TouchHandOn handOn = new TouchHandOn(TAG, "Status bar surface");
        private final EdgeHandlePass mPass = new EdgeHandlePass();
        private WindowManager.LayoutParams mParams;
        boolean attached;

        Strip(int x, int y, int width, int height, int surfaceBottom) {
            super(mActivity);
            mX = x;
            mY = y;
            mWidth = width;
            mHeight = height;
            mSurfaceBottom = surfaceBottom;
            mGate = new TopEdgeSwipe(ViewConfiguration.get(mActivity).getScaledTouchSlop(),
                    ViewConfiguration.getLongPressTimeout());
        }

        boolean add() {
            if (mWindowManager == null || mWidth <= 0 || mHeight <= 0) {
                return false;
            }
            mParams = new WindowManager.LayoutParams(mWidth, mHeight,
                    WindowLayers.type(WindowLayers.Window.STATUS_BAR_SURFACE),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // The place is the pane's on the screen, wherever the bar and a cutout are
                mParams.setFitInsetsTypes(0);
                mParams.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                mParams.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            }
            mParams.gravity = Gravity.TOP | Gravity.LEFT;
            mParams.x = mX;
            mParams.y = mY;
            mParams.windowAnimations = 0;
            mParams.setTitle(TAG);
            try {
                BarWindows.addEveryPageBar(mWindowManager, this, mParams, "Status bar surface");
                attached = true;
            } catch (RuntimeException e) {
                // The launcher's window is not there yet, or is going; the next showing of the bar tries again
                if (!mAddFailedLogged) {
                    mAddFailedLogged = true;
                    Log.e(TAG, "Adding a window of the surface failed", e);
                } else {
                    Log.w(TAG, "Adding a window of the surface failed again: " + e);
                }
            }
            return attached;
        }

        /** Takes the window away, once the gesture it hands on has ended. */
        void remove() {
            mStrips.remove(this);
            if (!mPass.requestHide(handOn.active())) {
                mGoing.add(this);
                return; // passEnded() takes it away
            }
            mGate.onTouch(TopEdgeSwipe.ACTION_CANCEL, 0f, 0f, 0L, 0);
            removeNow();
        }

        void removeNow() {
            mGoing.remove(this);
            mPass.release();
            if (!attached) {
                return;
            }
            attached = false;
            try {
                mWindowManager.removeViewImmediate(this);
            } catch (RuntimeException e) {
                Log.w(TAG, "Removing a window of the surface failed: " + e);
            }
        }

        private void gestureEnded() {
            handOn.end();
            if (mPass.passEnded()) {
                removeNow();
            }
        }

        @SuppressLint("ClickableViewAccessibility") // nothing here is clicked: the touches go on or are the surface's
        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                handOn.end();
                mGate.onTouch(TopEdgeSwipe.ACTION_DOWN, event.getRawX(), event.getRawY(), event.getEventTime(), 0,
                        mSurfaceBottom);
                if (handOn.begin(mFinder, event.getRawX(), event.getRawY())) {
                    handOn.forward(this, event);
                }
                return true;
            }
            TopEdgeSwipe.Verdict verdict = mGate.onTouch(action, event.getRawX(), event.getRawY(),
                    event.getEventTime(), 0);
            if (verdict == TopEdgeSwipe.Verdict.CANCEL) {
                TopEdgeSwipe.Action fired = mGate.firedAction();
                Log.i(TAG, "A swipe under the shown status bar over a pane (" + fired + "): the pane does not get it");
                handOn.cancel(this, event);
                if (mPass.passEnded()) {
                    removeNow();
                }
            }
            if (verdict != TopEdgeSwipe.Verdict.PASS) {
                // The swipe's start and the rest of it, which the bar follows; not from within this window's own touch,
                // as the bar's going takes the window away
                TopEdgeSwipe.Action fired = mGate.firedAction();
                float rawY = event.getRawY();
                long time = event.getEventTime();
                mMain.post(() -> mOnGesture.onTopGesture(verdict, fired, action, rawY, time));
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    gestureEnded();
                }
                return true;
            }
            if (handOn.active()) {
                handOn.forward(this, event);
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                gestureEnded();
            }
            return true;
        }
    }
}
