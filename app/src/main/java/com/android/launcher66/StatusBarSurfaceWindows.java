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
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * A transparent edge and, while shown, strips over the rest of each pane's gesture area. An active
 * system monitor owns its whole area, so touches there go directly to the underlying windows.
 * A strip retires only at the end of the stream, even after it has cancelled the original target.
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

    interface Pager {
        Workspace available();
    }

    private final Pager mPager;
    private final Activity mActivity;
    private final WindowManager mWindowManager;
    private final TouchHandOn.Finder mFinder;
    private final Panes mPanes;
    private final OnGesture mOnGesture;
    private Runnable mOnEdgeDown;
    private final Handler mMain = new Handler(Looper.getMainLooper());

    private Strip mEdge;
    private final List<Strip> mStrips = new ArrayList<>();
    /** Windows taken off the surface whose handed-on gesture has not ended yet (EdgeHandlePass). */
    private final List<Strip> mGoing = new ArrayList<>();
    /** The rectangles the windows lie over, as last laid; for the log and to leave them be when nothing moved. */
    private final List<int[]> mLaid = new ArrayList<>();
    private boolean mAddFailedLogged;
    private boolean mHidden, mPassive, mMonitorFailed;
    /** The user has touched the bound home: from now on a monitor owns the hidden edge, where one may run. */
    private boolean mTouched;
    private int mBottom, mRevealZone;
    private int mGeneration;
    private EdgeStream mMonitorStream;
    private EdgeSwipeMonitor mMonitor;
    private Workspace mPaging;

    StatusBarSurfaceWindows(Activity activity, TouchHandOn.Finder finder, Panes panes, OnGesture onGesture,
                            Pager pager) {
        mPager = pager;
        mActivity = activity;
        // The launcher's own window manager: a sub-window is added to the launcher's window (BarWindows)
        mWindowManager = activity.getWindowManager();
        mFinder = finder;
        mPanes = panes;
        mOnGesture = onGesture;
    }

    private int width() {
        int w = mActivity.getWindow().getDecorView().getWidth();
        return w > 0 ? w : mActivity.getResources().getDisplayMetrics().widthPixels;
    }

    void setOnEdgeDown(Runnable listener) {
        mOnEdgeDown = listener;
    }

    /**
     * The user has touched the bound home: the edge goes from a window that takes the touches to a monitor
     * ({@link EdgeHandleInput#hiddenBarMonitor}). A gesture on the old window ends there first (EdgeHandlePass).
     */
    void onHomeTouched() {
        if (mTouched) return;
        mTouched = true;
        if (mHidden) hiddenEdge(mBottom, mRevealZone, "first touch");
    }

    /** Whether the monitor decides about a touch that goes down at {@code y}: nothing else may take it as a swipe. */
    boolean monitorOwns(float y) {
        return mHidden && mPassive && y < mRevealZone;
    }

    @Override
    public void hiddenEdge(int height, int revealZone, String why) {
        mRevealZone = height > 0 ? revealZone : 0;
        boolean possible = height > 0 && !mMonitorFailed
                && EdgeHandleInput.monitorPossible(Build.VERSION.SDK_INT, LauncherApplication.hasSystemPrivileges());
        boolean pinned = possible && PinnedPipFocus.pinnedPaneSet();
        boolean monitored = EdgeHandleInput.hiddenBarMonitor(Build.VERSION.SDK_INT, possible, pinned, mTouched);
        if (monitored) {
            if (mMonitor == null) {
                mMonitorStream = new EdgeStream();
                mMonitor = EdgeSwipeMonitor.start("launcher66-hidden-bar", mMonitorStream::monitor);
                mMonitorFailed = mMonitor == null;
                if (mMonitorFailed) mMonitorStream = null;
            }
            if (mMonitorStream != null) {
                // Capture UI eligibility on the main thread. The receiver never reads a View.
                mMonitorStream.canPage = mPager.available() != null;
                mMonitorStream.pageHeight = height;
                // A window goes behind the next app by itself, a monitor does not: nothing is taken from an app or a
                // dialog in front of the paused launcher. A pinned PiP pauses it while its home is still in use.
                mMonitorStream.height = pinned || homeInFront() ? revealZone : 0;
            }
        } else {
            stopMonitor(false);
        }
        boolean passive = mMonitor != null && monitored;
        int w = width();
        if (mEdge != null && (height <= 0 || mEdge.mWidth != w || mEdge.mHeight != revealZone
                || mPassive != passive)) {
            removeEdge();
        }
        if (height > 0 && mEdge == null) {
            Strip edge = new Strip(0, 0, w, revealZone, true);
            if (edge.add(passive)) mEdge = edge;
        }
        lay(Collections.emptyList(), height, true, passive, why);
    }

    @Override
    public void cover(int surfaceBottom, String why) {
        stopMonitor(false);
        // Keep the same input window through a peek. Replacing it on hide leaves a gap
        // before WindowManager can route a fast second DOWN away from the PiP pane.
        int bar = surfaceBottom / (1 + TopEdgeSwipe.SURFACE_BARS);
        int w = width();
        if (mEdge != null && (surfaceBottom == 0 || mPassive || mEdge.mWidth != w
                || mEdge.mHeight < bar || Build.VERSION.SDK_INT < Build.VERSION_CODES.R)) {
            removeEdge();
        }
        List<int[]> panes = new ArrayList<>();
        if (surfaceBottom > 0 && mPanes != null) {
            int top = mEdge == null ? bar : mEdge.mHeight;
            for (Rect r : mPanes.shown()) {
                if (r.left < w && r.right > 0) {
                    panes.add(new int[]{Math.max(0, r.left), Math.max(top, r.top), Math.min(w, r.right), r.bottom});
                }
            }
        }
        lay(SurfaceStrips.over(panes, surfaceBottom), surfaceBottom, false, false, why);
    }

    private boolean homeInFront() {
        return !(mActivity instanceof Launcher launcher) || launcher.homeInFront();
    }

    private void removeEdge() {
        mEdge.remove();
        mEdge = null;
    }

    private void stopMonitor(boolean force) {
        if (mMonitorStream == null) return;
        // A peeking bar can be reported while this monitor still owns the initial drag.
        mMonitorStream.height = 0;
        if (!force && mMonitorStream.taken) return;
        mMonitor.dispose();
        mMonitor = null;
        mMonitorStream = null;
    }

    private void lay(List<int[]> wanted, int surfaceBottom, boolean hidden, boolean passive, String why) {
        if (mHidden == hidden && mPassive == passive && mBottom == surfaceBottom
                && same(wanted, mLaid) && allAttached()) return;
        mHidden = hidden;
        mPassive = passive;
        mBottom = surfaceBottom;
        for (Strip strip : new ArrayList<>(mStrips)) {
            strip.remove();
        }
        mLaid.clear();
        for (int[] r : wanted) {
            Strip strip = new Strip(r[0], r[1], r[2] - r[0], r[3] - r[1], false);
            if (strip.add(false)) {
                mStrips.add(strip);
                mLaid.add(r);
            }
        }
        Log.d(TAG, (hidden ? "Hidden edge 1x" : "Shown surface 2x") + " bottom=" + surfaceBottom
                + " monitor=" + passive + " edge=" + (mEdge == null ? 0 : mEdge.mHeight)
                + " panes=" + describe(mLaid) + " (" + why + ")");
    }

    @Override
    public boolean covering() {
        return mHidden && (mPassive || (mEdge != null && mEdge.isAttachedToWindow() && mEdge.isLaidOut()));
    }

    // Another bar in the same window layer can be above the edge. A DOWN delivered
    // directly to that bar still needs its own detector. Only skip a forwarded copy
    // (the edge starts its gesture before handOn.forward) or a monitored touch.
    boolean ownsDown() {
        return covering() && (mPassive || mEdge.inGesture);
    }

    /**
     * InputDispatcher can pick a pane directly even after the edge's first draw. Observe
     * that stream before the embedded display receives it. A DOWN handed on by the edge
     * must never arm a second detector. Keep the decision until UP even if the bar moves.
     */
    FrameLayout newPaneRoot() {
        return new FrameLayout(mActivity) {
            private EdgeStream direct;

            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) direct = paneDown(event);
                EdgeStream stream = direct;
                if (stream == null) return super.dispatchTouchEvent(event);
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) direct = null;
                boolean taken = stream.taken;
                Runnable take = stream.window(event, mRevealZone);
                if (take != null) {
                    MotionEvent cancel = MotionEvent.obtainNoHistory(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    try {
                        super.dispatchTouchEvent(cancel);
                    } finally {
                        cancel.recycle();
                    }
                    mMain.post(take);
                } else if (!taken) {
                    super.dispatchTouchEvent(event);
                }
                return true;
            }
        };
    }

    private EdgeStream paneDown(MotionEvent event) {
        float y = event.getRawY();
        if (!mHidden || ownsDown() || y < 0) return null;
        if (y < Math.max(mRevealZone, TopEdgeSwipe.surface(mBottom))) {
            Log.d(TAG, "Pane DOWN t=" + event.getDownTime() + " y=" + Math.round(y) + " edge=" + mRevealZone);
        }
        return y < mRevealZone ? new EdgeStream() : null;
    }

    /** Takes every window away at once: the launcher goes. */
    @Override
    public void release() {
        ++mGeneration;
        stopMonitor(true);
        mHidden = mPassive = false;
        if (mPaging != null) {
            Workspace paging = mPaging;
            mPaging = null;
            paging.endExternalSwipe("hidden bar released");
        }
        List<Strip> all = new ArrayList<>(mStrips);
        if (mEdge != null) {
            all.add(mEdge);
            mEdge = null;
        }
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
        if (mStrips.size() != mLaid.size()) return false;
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

    /** One stream per touch source. Only monitor() and classify() run on the FYT input thread. */
    private final class EdgeStream {
        final HiddenStatusEdge gate = new HiddenStatusEdge(ViewConfiguration.get(mActivity).getScaledTouchSlop(),
                ViewConfiguration.getLongPressTimeout());
        final int generation = mGeneration;
        volatile int height, pageHeight;
        volatile boolean canPage, taken;

        Runnable monitor(MotionEvent event) {
            int h = height;
            if (h == 0 && !taken) return null;
            return classify(event, h, canPage && event.getRawY() < pageHeight);
        }

        Runnable window(MotionEvent event, int h) {
            boolean page = event.getActionMasked() == MotionEvent.ACTION_DOWN && event.getRawY() < mBottom
                    && mPager.available() != null;
            return classify(event, h, page);
        }

        Runnable classify(MotionEvent e, int h, boolean pages) {
            int action = e.getActionMasked();
            float x = e.getRawX(), y = e.getRawY();
            if (action == MotionEvent.ACTION_DOWN && y < h) {
                mMain.post(() -> {
                    if (generation == mGeneration && mHidden && mOnEdgeDown != null) mOnEdgeDown.run();
                });
            }
            long time = e.getEventTime();
            boolean first = gate.current() == HiddenStatusEdge.Route.PASS;
            HiddenStatusEdge.Route route = gate.event(action, x, y, time, e.getPointerCount(), h, pages);
            boolean end = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
            if ((first && route != HiddenStatusEdge.Route.PASS) || (end && gate.startY >= 0 && gate.startY < h)) {
                Log.d(TAG, "Edge " + route + " t=" + e.getDownTime() + " " + MotionEvent.actionToString(action)
                        + " y=" + Math.round(y));
            }
            if (route == HiddenStatusEdge.Route.PASS) return null;
            taken = !end;
            float x0 = gate.startX, y0 = gate.startY;
            long down = gate.startTime;
            Runnable deliver = () -> {
                if (generation != mGeneration) return;
                if (route == HiddenStatusEdge.Route.PAGE) {
                    if (first) {
                        mPaging = mPager.available();
                        if (mPaging != null) {
                            mPaging.hideAutoHideBarIfShown("horizontal swipe on hidden status bar");
                            page(down, down, MotionEvent.ACTION_DOWN, x0, y0);
                        }
                    }
                    if (mPaging != null) page(down, time, action, x, y);
                    if (end) mPaging = null;
                } else {
                    mOnGesture.onTopGesture(first ? TopEdgeSwipe.Verdict.CANCEL : TopEdgeSwipe.Verdict.SWALLOW,
                            TopEdgeSwipe.Action.NONE, action, y, time);
                }
                // Not after a pause, which only stops the taking of new gestures (hiddenEdge).
                if (end && this == mMonitorStream && height == 0 && !(mHidden && mPassive)) stopMonitor(false);
            };
            // Only the first move pilfers pointers (or sends CANCEL in the window).
            if (first) return deliver;
            mMain.post(deliver);
            return null;
        }

        void page(long down, long time, int action, float x, float y) {
            MotionEvent event = MotionEvent.obtain(down, time, action, x, y, 0);
            try {
                mPaging.handleExternalSwipe(event);
            } finally {
                event.recycle();
            }
        }
    }

    /** One full-width edge or one pane's part of the shown surface. */
    @SuppressLint("ViewConstructor")
    private final class Strip extends View {

        private final int mX;
        private final int mY;
        private final int mWidth;
        private final int mHeight;
        private final TopEdgeSwipe mGate;
        private final EdgeStream edge;
        private boolean inGesture, hiddenAtDown;
        final TouchHandOn handOn = new TouchHandOn(TAG, "Status bar surface");
        private final EdgeHandlePass mPass = new EdgeHandlePass();
        private WindowManager.LayoutParams mParams;
        boolean attached;

        Strip(int x, int y, int width, int height, boolean fullWidthEdge) {
            super(mActivity);
            edge = fullWidthEdge ? new EdgeStream() : null;
            mX = x;
            mY = y;
            mWidth = width;
            mHeight = height;
            mGate = new TopEdgeSwipe(ViewConfiguration.get(mActivity).getScaledTouchSlop(),
                    ViewConfiguration.getLongPressTimeout());
        }

        boolean add(boolean passive) {
            if (mWindowManager == null || mWidth <= 0 || mHeight <= 0) {
                return false;
            }
            if (!BarWindows.parentReady(mActivity)) {
                // The launcher's window is not there yet (its onStart and onResume come before it): adding a sub-window
                // fails with every type, six binder calls each time on the start's main thread (the A55, 2026-12-19
                // 21:20). The next showing of the bar adds it, as after a failure.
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
            if (passive) mParams.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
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

        @Override protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (!attached) return; // Normal removal already retired this strip.
            attached = false;
            if (mEdge == this) mEdge = null;
            if (mStrips.remove(this)) mLaid.clear();
            mGoing.remove(this);
            mPass.release();
            if (handOn.active()) handOn.cancel(this, null);
        }

        /** Takes the window away, once the gesture it hands on has ended. */
        void remove() {
            mStrips.remove(this);
            if (!mPass.requestHide(inGesture)) {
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
            inGesture = false;
            handOn.end();
            if (mPass.passEnded()) {
                // Leave dispatchTouchEvent before tearing down its ViewRoot.
                mMain.post(this::removeNow);
            }
        }

        @SuppressLint("ClickableViewAccessibility") // nothing here is clicked: the touches go on or are the surface's
        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            boolean down = action == MotionEvent.ACTION_DOWN;
            if (down) {
                // A reveal can switch the surface to shown before this finger lifts.
                hiddenAtDown = edge != null && mHidden;
                inGesture = true;
                handOn.end();
                handOn.begin(mFinder, event.getRawX(), event.getRawY());
                if (edge != null) Log.d(TAG, "Edge DOWN t=" + event.getDownTime() + " y=" + Math.round(event.getRawY())
                        + " height=" + mHeight + " hidden=" + hiddenAtDown);
            }
            if (hiddenAtDown) {
                boolean wasTaken = edge.taken;
                Runnable take = edge.window(event, mHeight);
                if (take != null) {
                    handOn.cancel(this, event);
                    mMain.post(take);
                } else if (!wasTaken && handOn.active()) {
                    handOn.forward(this, event);
                }
            } else {
                TopEdgeSwipe.Verdict verdict = mGate.onTouch(action, event.getRawX(), event.getRawY(),
                        event.getEventTime(), 0, mBottom);
                if (verdict == TopEdgeSwipe.Verdict.PASS) {
                    if (handOn.active()) handOn.forward(this, event);
                } else {
                    if (verdict == TopEdgeSwipe.Verdict.CANCEL) handOn.cancel(this, event);
                    TopEdgeSwipe.Action fired = mGate.firedAction();
                    float rawY = event.getRawY();
                    long time = event.getEventTime();
                    int generation = mGeneration;
                    mMain.post(() -> {
                        if (generation == mGeneration) mOnGesture.onTopGesture(verdict, fired, action, rawY, time);
                    });
                }
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                gestureEnded();
            }
            return true;
        }
    }
}
