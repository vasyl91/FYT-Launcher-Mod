package com.android.launcher66;

import android.view.MotionEvent;

/** Shared release policy for the moving drawer and for touches it could not follow. */
final class DrawerSwipeDismiss {
    static final float FLING_SPEED_DP = 600f;

    private final SwipeFollow follow;
    private final boolean fromOpen;

    DrawerSwipeDismiss(boolean fromOpen, float y, long time, int height) {
        this.fromOpen = fromOpen;
        follow = new SwipeFollow(y, time, fromOpen ? 1f : 0f, height, false);
    }

    /**
     * Whether the finger, {@code dx} sideways and {@code dy} down from where it touched down, has begun a swipe down that
     * moves the drawer: past the touch slop, mostly straight.
     */
    static boolean startsFollow(float dx, float dy, float slop) {
        return dy > slop && dy >= 2f * Math.abs(dx);
    }

    static boolean settlesOpen(float position, boolean fromOpen, float speedUp, float threshold) {
        // At exactly halfway keep the original state, including a caught opening.
        return SwipeFollow.completes(position > .5f || (position == .5f && fromOpen), speedUp, threshold);
    }

    static void history(SwipeFollow follow, MotionEvent event) {
        if (event.getHistorySize() == 0) return;
        // A translated list's local Y can stay constant while its screen Y changes.
        float offset = event.getRawY() - event.getY();
        for (int i = 0; i < event.getHistorySize(); i++) {
            follow.move(event.getHistoricalY(i) + offset, event.getHistoricalEventTime(i));
        }
    }

    void track(MotionEvent event) {
        history(follow, event);
        follow.move(event.getRawY(), event.getEventTime());
    }

    boolean commits(float density) {
        return fromOpen != settlesOpen(follow.position(), fromOpen, -follow.drawerVelocityPxPerS(),
                FLING_SPEED_DP * density);
    }
}
