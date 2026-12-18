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
 * One transparent edge when hidden, individual strips over the panes when shown. An active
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
    private final Handler mMain = new Handler(Looper.getMainLooper());

    private final List<Strip> mStrips = new ArrayList<>();
    /** Windows taken off the surface whose handed-on gesture has not ended yet (EdgeHandlePass). */
    private final List<Strip> mGoing = new ArrayList<>();
    /** The rectangles the windows lie over, as last laid; for the log and to leave them be when nothing moved. */
    private final List<int[]> mLaid = new ArrayList<>();
    private boolean mAddFailedLogged;
    private boolean mHidden, mPassive, mMonitorFailed;
    private int mBottom;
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

    @Override
    public void hiddenEdge(int height, String why) {
        boolean pinned = height > 0 && !mMonitorFailed
                && EdgeHandleInput.monitorPossible(Build.VERSION.SDK_INT, LauncherApplication.hasSystemPrivileges())
                && PinnedPipFocus.pinnedPaneSet();
        if (pinned) {
            if (mMonitor == null) {
                mMonitorStream = new EdgeStream();
                mMonitor = EdgeSwipeMonitor.start("launcher66-hidden-bar", mMonitorStream::monitor);
                mMonitorFailed = mMonitor == null;
                if (mMonitorFailed) mMonitorStream = null;
            }
            if (mMonitorStream != null) {
                // Capture UI eligibility on the main thread. The receiver never reads a View.
                mMonitorStream.canPage = mPager.available() != null;
                mMonitorStream.height = height;
            }
        } else {
            stopMonitor(false);
        }
        List<int[]> wanted = new ArrayList<>();
        if (height > 0) wanted.add(new int[]{0, 0, width(), height});
        lay(wanted, height, true, mMonitor != null && pinned, why);
    }

    @Override
    public void cover(int surfaceBottom, String why) {
        stopMonitor(false);
        List<int[]> panes = new ArrayList<>();
        if (surfaceBottom > 0 && mPanes != null) {
            int w = width();
            int bar = surfaceBottom / (1 + TopEdgeSwipe.SURFACE_BARS);
            for (Rect r : mPanes.shown()) {
                if (r.left < w && r.right > 0) {
                    panes.add(new int[]{Math.max(0, r.left), Math.max(bar, r.top), Math.min(w, r.right), r.bottom});
                }
            }
        }
        lay(SurfaceStrips.over(panes, surfaceBottom), surfaceBottom, false, false, why);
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
            Strip strip = new Strip(r[0], r[1], r[2] - r[0], r[3] - r[1], surfaceBottom, hidden);
            if (strip.add()) {
                mStrips.add(strip);
                mLaid.add(r);
            }
        }
        Log.d(TAG, (hidden ? "Hidden edge 1x" : "Shown surface 2x") + " bottom=" + surfaceBottom
                + " monitor=" + passive + " windows=" + describe(mLaid) + " (" + why + ")");
    }

    @Override
    public boolean covering() {
        return mHidden && (mPassive || !mStrips.isEmpty());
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

    /** One stream per touch source. Only monitor() and classify() run on the FYT input thread. */
    private final class EdgeStream {
        final HiddenStatusEdge gate = new HiddenStatusEdge(ViewConfiguration.get(mActivity).getScaledTouchSlop(),
                ViewConfiguration.getLongPressTimeout());
        final int generation = mGeneration;
        volatile int height;
        volatile boolean canPage, taken;

        Runnable monitor(MotionEvent event) {
            int h = height;
            if (h == 0 && !taken) return null;
            return classify(event, h, canPage);
        }

        Runnable classify(MotionEvent e, int h, boolean pages) {
            int action = e.getActionMasked();
            float x = e.getRawX(), y = e.getRawY();
            long time = e.getEventTime();
            boolean first = gate.current() == HiddenStatusEdge.Route.PASS;
            HiddenStatusEdge.Route route = gate.event(action, x, y, time, e.getPointerCount(), h, pages);
            if (route == HiddenStatusEdge.Route.PASS) return null;
            boolean end = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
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
                if (end && this == mMonitorStream && height == 0) stopMonitor(false);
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
        private final int mSurfaceBottom;
        private final TopEdgeSwipe mGate;
        private final EdgeStream edge;
        private boolean inGesture;
        final TouchHandOn handOn = new TouchHandOn(TAG, "Status bar surface");
        private final EdgeHandlePass mPass = new EdgeHandlePass();
        private WindowManager.LayoutParams mParams;
        boolean attached;

        Strip(int x, int y, int width, int height, int surfaceBottom, boolean hidden) {
            super(mActivity);
            edge = hidden ? new EdgeStream() : null;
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
            if (mPassive) mParams.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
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
                inGesture = true;
                handOn.end();
                handOn.begin(mFinder, event.getRawX(), event.getRawY());
            }
            if (edge != null) {
                boolean wasTaken = edge.taken;
                Runnable take = edge.classify(event, mHeight, down && mPager.available() != null);
                if (take != null) {
                    handOn.cancel(this, event);
                    mMain.post(take);
                } else if (!wasTaken && handOn.active()) {
                    handOn.forward(this, event);
                }
            } else {
                TopEdgeSwipe.Verdict verdict = mGate.onTouch(action, event.getRawX(), event.getRawY(),
                        event.getEventTime(), 0, mSurfaceBottom);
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
