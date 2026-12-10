package com.android.launcher66;

/**
 * The rules of the app drawer's way in and out over the home screen. Pure Java, so that they have a test.
 *
 * <p>The close by a swipe down (round 36):
 * <ul>
 *   <li>An {@code AnimatorSet} plays at most one {@link LauncherViewPropertyAnimator} per view. They all drive the
 *       view's one {@code ViewPropertyAnimator}, which has one listener: the one started last takes it, the one started
 *       first never hears of its end, and the set never ends. The swipe close played two on the workspace (its own
 *       zoom, a no-op from 1 to 1, and the state change's), so the drawer stayed VISIBLE (transparent, off the
 *       screen) after every swipe close, and every start of the PiPs saw the drawer as open.</li>
 *   <li>A set that has not ended {@link #CLOSE_MARGIN_MS} after its delay and its slide is ended by force, with a
 *       warning: the drawer is never left on the screen by an animation that did not finish.</li>
 * </ul>
 */
final class DrawerTransition {

    /** How long past its delay and its slide the close may run before it is ended by force. */
    static final long CLOSE_MARGIN_MS = 500L;

    private DrawerTransition() {
    }

    /** When the swipe close's set must have ended, from the moment it was asked to start. */
    static long closeDeadlineMs(long startDelayMs, long slideMs) {
        return Math.max(0L, startDelayMs) + Math.max(0L, slideMs) + CLOSE_MARGIN_MS;
    }
}
