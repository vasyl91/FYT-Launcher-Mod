package com.android.launcher66;

import android.content.Context;
import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/**
 * Root of the auto-hide bar's window. That window is separate from the launcher's, so a horizontal
 * swipe on it never reached the workspace and the pages did not move, unlike a swipe on the
 * regular bar. Every touch is therefore shown to the workspace's paging as well (the way the
 * status bar swipe strip does it, Workspace.handleExternalSwipe()), while the bar's own views keep
 * receiving it until the pages take the gesture over. {@link BarSwipeGesture} holds the rules.
 *
 * The window stays until the finger is lifted: removing it in the middle of a gesture would cancel
 * it, and the pages would stop following the finger.
 */
final class BarSwipeFrame extends FrameLayout {

    private static final String TAG = "BarSwipeFrame";

    interface Host {
        /** The event goes through the workspace's paging; false if the workspace cannot page now. */
        boolean feed(MotionEvent e);

        /** The workspace's paging has the gesture. */
        boolean isPaging();

        /** A finger is on the window. */
        void onTouchStarted();

        /** The pages started to move under the finger. */
        void onPagingStarted();

        /** The gesture is over (or the window is gone). */
        void onTouchEnded();
    }

    private final Host host;
    private final BarSwipeGesture gesture = new BarSwipeGesture();
    /** A swipe down from the top edge that brings the hidden status bar is no tap on the bar (TopEdgeSwipe). */
    private final TopEdgeSwipe topEdge;
    private final long longPressMs;
    private boolean childDisallowed;
    private boolean touching;
    private long downTime;
    private float lastX;
    private float lastY;

    BarSwipeFrame(Context context, Host host) {
        super(context);
        this.host = host;
        this.longPressMs = ViewConfiguration.getLongPressTimeout();
        this.topEdge = new TopEdgeSwipe(ViewConfiguration.get(context).getScaledTouchSlop(), longPressMs);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        final int action = ev.getActionMasked();
        if (ev.getAction() == MotionEvent.ACTION_OUTSIDE) {
            // A touch on the launcher: it hides the bar (setupOverlayView()), the pages are not ours.
            return super.dispatchTouchEvent(ev);
        }
        if (action == MotionEvent.ACTION_DOWN) {
            childDisallowed = false;
            downTime = ev.getEventTime();
            touching = true;
            host.onTouchStarted();
        }
        lastX = ev.getX();
        lastY = ev.getY();

        final boolean down = action == MotionEvent.ACTION_DOWN;
        final TopEdgeSwipe.Verdict edge = topEdge.onTouch(action, ev.getRawX(), ev.getRawY(), ev.getEventTime(),
                down ? Launcher.topEdgeSwipeZoneNow() : 0, down ? Launcher.topSurfaceBottomNow() : 0);
        if (edge != TopEdgeSwipe.Verdict.PASS) {
            if (edge == TopEdgeSwipe.Verdict.CANCEL) {
                final TopEdgeSwipe.Action fired = topEdge.firedAction();
                Log.i(TAG, fired == TopEdgeSwipe.Action.NONE
                        ? "A swipe down from the top edge brings the status bar: the bar's views do not get it"
                        : "A swipe under the shown status bar (" + fired + "): the bar's views do not get it");
                final MotionEvent cancel = MotionEvent.obtain(ev);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                if (gesture.isFeeding()) {
                    feedCancel(ev);
                }
            }
            // Its start and the rest of it: the status bar follows the finger (StatusBarPeek.onTopGesture)
            Launcher.topGestureNow(edge, topEdge.firedAction(), action, ev.getRawY(), ev.getEventTime());
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                touching = false;
                host.onTouchEnded();
            }
            return true;
        }

        final boolean feed = gesture.shouldFeed(
                action, ev.getEventTime() - downTime, longPressMs, childDisallowed);
        final boolean fed = feed && host.feed(ev);
        final int mask = gesture.afterFeed(action, fed, fed && host.isPaging(), childDisallowed);

        if ((mask & BarSwipeGesture.STOP_FEEDING) != 0) {
            feedCancel(ev);
        }
        if ((mask & BarSwipeGesture.CANCEL_CHILDREN) != 0) {
            // Logged: a tap on a button of the bar that does nothing shows up here if the pages took it
            Log.d(TAG, "The pages took the gesture from the bar's views at "
                    + MotionEvent.actionToString(action) + " after " + (ev.getEventTime() - downTime) + " ms");
            final MotionEvent cancel = MotionEvent.obtain(ev);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
        }
        if ((mask & BarSwipeGesture.HIDE_BAR) != 0) {
            host.onPagingStarted();
        }
        if ((mask & BarSwipeGesture.DISPATCH) != 0) {
            super.dispatchTouchEvent(ev);
            if (action == MotionEvent.ACTION_DOWN
                    && (gesture.afterDownDispatch(childDisallowed) & BarSwipeGesture.STOP_FEEDING) != 0) {
                feedCancel(ev);
            }
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            touching = false;
            host.onTouchEnded();
        }
        // The window is the bar's all through: it must get the rest of the gesture.
        return true;
    }

    private void feedCancel(MotionEvent ev) {
        final MotionEvent cancel = MotionEvent.obtain(ev);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        host.feed(cancel);
        cancel.recycle();
    }

    @Override
    public void requestDisallowInterceptTouchEvent(boolean disallow) {
        childDisallowed = disallow;
        super.requestDisallowInterceptTouchEvent(disallow);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (touching) {
            // The window went in the middle of a gesture: the pages settle instead of stopping
            // half way (as StatusBarSwipeDetector.onDestroy() does).
            if (gesture.isFeeding()) {
                final long now = SystemClock.uptimeMillis();
                final MotionEvent cancel =
                        MotionEvent.obtain(downTime, now, MotionEvent.ACTION_CANCEL, lastX, lastY, 0);
                host.feed(cancel);
                cancel.recycle();
            }
            touching = false;
            host.onTouchEnded();
        }
    }
}
