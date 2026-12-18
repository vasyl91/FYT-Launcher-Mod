package com.android.launcher66;

import android.os.Build;
import android.os.SystemClock;
import android.util.Log;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;

/**
 * Hands the touches a window of the launcher does not keep on to the window under the finger, one gesture at a time:
 * one of the launcher's own windows (a PiP pane, or the launcher's window), so that no permission or injected input is
 * needed, except for the framework's ActivityView from Android 10, whose touches go to its display and are injected
 * there ({@link EdgePassRoute}, {@link EdgeInject}).
 *
 * <p>Two users: the edge handle of the auto-hide bar ({@link HorizontalBarEdgeHandle}), which holds the first events of
 * a gesture until it knows it is not its own and then replays them, and the surface under a shown status bar
 * ({@link StatusBarSurfaceWindows}), which hands every event on as it comes and cancels the target once a swipe is its
 * own. The route is chosen once, when the gesture begins, for the whole of it. Main thread only.
 */
final class TouchHandOn {

    /** The window a touch is handed to, and a name for the log. */
    static final class Target {
        final View view;
        final String name;
        final EdgePassRoute.TargetKind kind;
        /** The framework's ActivityView under the finger and its display; only for ACTIVITY_VIEW. */
        final View activityView;
        final int displayId;

        Target(View view, String name) {
            this(view, name, EdgePassRoute.TargetKind.LAUNCHER, null, -1);
        }

        Target(View view, String name, EdgePassRoute.TargetKind kind, View activityView, int displayId) {
            this.view = view;
            this.name = name;
            this.kind = kind;
            this.activityView = activityView;
            this.displayId = displayId;
        }
    }

    static Target hit(View root, int x, int y) {
        if (root == null || !root.isAttachedToWindow() || !root.isShown() || root.getAlpha() <= 0f) return null;
        if (root.getLayoutParams() instanceof android.view.WindowManager.LayoutParams) {
            android.view.WindowManager.LayoutParams params = (android.view.WindowManager.LayoutParams) root.getLayoutParams();
            if ((params.flags & android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0
                    || params.alpha <= 0f) return null;
        }
        int[] at = new int[2];
        root.getLocationOnScreen(at);
        return x >= at[0] && y >= at[1] && x < at[0] + root.getWidth() && y < at[1] + root.getHeight()
                ? new Target(root, "bar") : null;
    }

    /** Finds what lies under a point (screen coordinates) among the launcher's own windows. */
    interface Finder {
        Target find(int rawX, int rawY);
    }

    private final String mTag;
    /** Who hands the touches on, for the log: "Edge handle", "Status bar surface". */
    private final String mWho;
    private Target mTarget;
    private EdgePassRoute.Route mRoute = EdgePassRoute.Route.VIEW_TREE;
    private final int[] mFromAt = new int[2];
    private final int[] mTargetAt = new int[2];

    TouchHandOn(String tag, String who) {
        mTag = tag;
        mWho = who;
    }

    /**
     * Chooses the window under the point for the gesture that begins there, and the way its events go.
     *
     * @return whether there is one; the gesture is not handed on otherwise
     */
    boolean begin(Finder finder, float rawX, float rawY) {
        mTarget = null;
        Target target = finder == null ? null : finder.find(Math.round(rawX), Math.round(rawY));
        if (target == null || target.view == null || !target.view.isAttachedToWindow()) {
            Log.d(mTag, mWho + ": pass (nothing under the finger)");
            return false;
        }
        mRoute = EdgePassRoute.of(Build.VERSION.SDK_INT, target.kind);
        if (mRoute == EdgePassRoute.Route.DISPLAY_INJECT && (target.activityView == null || target.displayId < 0)) {
            mRoute = EdgePassRoute.Route.VIEW_TREE;
        }
        Log.i(mTag, mWho + ": pass to " + target.name + " via "
                + (mRoute == EdgePassRoute.Route.DISPLAY_INJECT ? "inject" : "view"));
        mTarget = target;
        return true;
    }

    /** Whether a gesture is being handed on. */
    boolean active() {
        return mTarget != null;
    }

    /** The window the gesture is handed to, null when none is. */
    Target target() {
        return mTarget;
    }

    /** The gesture is over for the target (its UP or CANCEL went to it, or nothing more is to go). */
    void end() {
        mTarget = null;
    }

    /**
     * Sends the target an ACTION_CANCEL in place of the rest of the gesture, and ends it.
     *
     * @param like an event of the gesture whose place and times the cancel takes; null for one at the window's corner now
     */
    void cancel(View from, MotionEvent like) {
        if (mTarget == null) {
            return;
        }
        MotionEvent cancel;
        if (like != null) {
            cancel = MotionEvent.obtain(like);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
        } else {
            long now = SystemClock.uptimeMillis();
            cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0);
        }
        try {
            forward(from, cancel);
        } finally {
            cancel.recycle();
        }
        end();
    }

    /** The event, moved from the coordinates of {@code from}'s window to the target window's. */
    void forward(View from, MotionEvent event) {
        Target target = mTarget;
        if (target == null || !target.view.isAttachedToWindow()) {
            return;
        }
        from.getLocationOnScreen(mFromAt);
        if (mRoute == EdgePassRoute.Route.DISPLAY_INJECT) {
            if (injectOnDisplay(target, event)) {
                return;
            }
            mRoute = EdgePassRoute.Route.VIEW_TREE;   // said once; the rest of the gesture goes the old way
        }
        target.view.getLocationOnScreen(mTargetAt);
        MotionEvent copy = MotionEvent.obtain(event);
        copy.offsetLocation(mFromAt[0] - mTargetAt[0], mFromAt[1] - mTargetAt[1]);
        try {
            target.view.dispatchTouchEvent(copy);
        } finally {
            copy.recycle();
        }
    }

    /**
     * The event, rebuilt in the coordinates of the ActivityView's display and injected there: from Android 10 the input
     * dispatcher sends a touch on that display to its window by itself, and dispatching it to the view reaches no one.
     * Rebuilt, not copied: before Android 12 the dispatcher ignores the offset of a copy. Needs INJECT_EVENTS (the system
     * uid has it).
     *
     * @return false when it could not be injected; the caller then uses the view tree
     */
    private boolean injectOnDisplay(Target target, MotionEvent event) {
        View av = target.activityView;
        if (av == null || !av.isAttachedToWindow()) {
            return false;
        }
        av.getLocationOnScreen(mTargetAt);
        final float dx = mFromAt[0] - mTargetAt[0];
        final float dy = mFromAt[1] - mTargetAt[1];
        final int count = event.getPointerCount();
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[count];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[count];
        for (int p = 0; p < count; p++) {
            props[p] = new MotionEvent.PointerProperties();
            event.getPointerProperties(p, props[p]);
            coords[p] = new MotionEvent.PointerCoords();
            event.getPointerCoords(p, coords[p]);
            coords[p].x += dx;
            coords[p].y += dy;
        }
        // The times are the ones the events came with: they come from uptimeMillis() and grow
        long downTime = event.getDownTime();
        long eventTime = Math.max(event.getEventTime(), downTime);
        MotionEvent out = MotionEvent.obtain(downTime, eventTime, event.getAction(), count, props, coords,
                event.getMetaState(), event.getButtonState(), event.getXPrecision(), event.getYPrecision(),
                event.getDeviceId(), event.getEdgeFlags(), InputDevice.SOURCE_TOUCHSCREEN, event.getFlags());
        try {
            return EdgeInject.inject(out, target.displayId);
        } finally {
            out.recycle();
        }
    }
}
