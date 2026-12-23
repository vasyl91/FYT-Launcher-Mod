package com.android.launcher66;

/**
 * Whether the app drawer can be reached without a gesture, and which inputs are a way to it.
 *
 * <p>The rule: the drawer must always have a way to be opened. Its button is on the horizontal bar; when that bar
 * is not displayed or has no drawer button, a gesture or the Home button is the way ({@link #swipeUpRequired}). With none
 * of them set to open it, "Swipe up" opens it whatever is chosen for it (GestureSettings.swipeUpIsTheOnlyWay); the stored
 * choice is kept. Pure Java, so that it has a test.
 */
public final class DrawerAccess {

    private DrawerAccess() {
    }

    /** The drawer has no button: no horizontal bar, or the bar without it. */
    public static boolean swipeUpRequired(boolean displayHorizontalBar, boolean drawerButtonHidden) {
        return !displayHorizontalBar || drawerButtonHidden;
    }

    /**
     * Whether the input is a way to the drawer in place of the swipe up. A swipe to the side is none: it works while the
     * home screen has a single page, and a page added later would close the way.
     */
    static boolean isWayIn(GestureInput input) {
        return input != GestureInput.SWIPE_UP && input != GestureInput.SWIPE_LEFT && input != GestureInput.SWIPE_RIGHT;
    }
}
