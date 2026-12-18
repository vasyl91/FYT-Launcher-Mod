package com.android.launcher66;

import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

/** Shares a bar window's touch with workspace paging until one of them takes the gesture. */
final class BarSwipeDispatcher implements HomeGestures.Target {
    interface Host {
        boolean feed(MotionEvent event);
        boolean isPaging();
        default void onPagingStarted() {}
    }

    private final Host host;
    private final HomeGestures.Target children;
    private final BarSwipeGesture gesture = new BarSwipeGesture();
    private final long longPressMs = ViewConfiguration.getLongPressTimeout();
    private boolean childDisallowed;
    private long downTime;
    private float lastX;
    private float lastY;

    BarSwipeDispatcher(Host host, HomeGestures.Target children) {
        this.host = host;
        this.children = children;
    }

    void disallowIntercept(boolean disallow) {
        childDisallowed = disallow;
    }

    @Override
    public boolean dispatch(MotionEvent ev) {
        final int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            childDisallowed = false;
            downTime = ev.getEventTime();
        }
        lastX = ev.getX();
        lastY = ev.getY();
        final boolean feed = gesture.shouldFeed(
                action, ev.getEventTime() - downTime, longPressMs, childDisallowed);
        final boolean fed = feed && host.feed(ev);
        final int mask = gesture.afterFeed(action, fed, fed && host.isPaging(), childDisallowed);

        if ((mask & BarSwipeGesture.STOP_FEEDING) != 0) {
            cancel(ev, host::feed);
        }
        if ((mask & BarSwipeGesture.CANCEL_CHILDREN) != 0) {
            Log.d("BarSwipeDispatcher", "The pages took the gesture from the bar's views at "
                    + MotionEvent.actionToString(action) + " after " + (ev.getEventTime() - downTime) + " ms");
            cancel(ev, children);
        }
        if ((mask & BarSwipeGesture.HIDE_BAR) != 0) {
            host.onPagingStarted();
        }
        if ((mask & BarSwipeGesture.DISPATCH) != 0) {
            children.dispatch(ev);
            if (action == MotionEvent.ACTION_DOWN
                    && (gesture.afterDownDispatch(childDisallowed) & BarSwipeGesture.STOP_FEEDING) != 0) {
                cancel(ev, host::feed);
            }
        }
        // Keep receiving moves even if the finger went down on empty space.
        return true;
    }

    private static void cancel(MotionEvent ev, HomeGestures.Target target) {
        final MotionEvent cancel = MotionEvent.obtainNoHistory(ev);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        try {
            target.dispatch(cancel);
        } finally {
            cancel.recycle();
        }
    }

    /** Settle the pages if the window disappears before the finger is lifted. */
    void detach() {
        if (!gesture.isFeeding()) return;
        final MotionEvent cancel = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(),
                MotionEvent.ACTION_CANCEL, lastX, lastY, 0);
        try {
            host.feed(cancel);
        } finally {
            cancel.recycle();
        }
    }
}
