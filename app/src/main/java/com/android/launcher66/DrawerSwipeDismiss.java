package com.android.launcher66;

/**
 * When a swipe down closes the app drawer: a finger that moves down, mostly straight, far enough or fast enough. Pure, so
 * the vertical list and the pager ask the same rule.
 */
final class DrawerSwipeDismiss {
    /** The least way down of a slow swipe, in dp. */
    static final float MIN_DISTANCE_DP = 80f;
    /** The least way down of a fast swipe (a fling), in dp, and the speed that makes it one, in dp per second. */
    static final float FLING_DISTANCE_DP = 40f;
    static final float FLING_SPEED_DP = 600f;

    private DrawerSwipeDismiss() {
    }

    /**
     * @param dx      the finger's way sideways from where it touched down, in px
     * @param dy      its way down (positive is down), in px
     * @param millis  the time from the touch down to the lift
     * @param slop    the touch slop, in px
     * @param density the screen's density (dp to px)
     */
    static boolean isDownSwipe(float dx, float dy, long millis, float slop, float density) {
        if (dy <= slop) {
            return false;
        }
        // mostly vertical: a sideways swipe (a tab, a page) is not this one
        if (dy < 2f * Math.abs(dx)) {
            return false;
        }
        if (dy >= MIN_DISTANCE_DP * density) {
            return true;
        }
        float speed = dy / Math.max(1L, millis) * 1000f;
        return dy >= FLING_DISTANCE_DP * density && speed >= FLING_SPEED_DP * density;
    }
}
