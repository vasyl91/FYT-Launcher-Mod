package com.android.launcher66;

/**
 * Whether the launcher's start of the panes (LauncherPipStarter.initPip, after its delay) starts them. Pure Java, so
 * that it has a test.
 *
 * <p>The rule: never while the app drawer is seen (DrawerPipGate, D-134), not even when the panes are forced (the
 * watchdog) or when the list of apps is open; otherwise when the home screen is ready for them, when the list of apps
 * opened from a bar is open and the panes are not up, or when they are forced. The panes the drawer kept back start
 * once it is gone, from the end of its close ({@link #START_AFTER_DRAWER}).
 */
final class PipStartRule {

    /** Where the start after the drawer's close is logged from. */
    static final String START_AFTER_DRAWER = "drawer closed";

    private PipStartRule() {
    }

    /**
     * @param homeReady    the home screen is shown and nothing is over it (no overview, drag, preference window...)
     * @param listOpenPath the list of apps is open, the panes are not up and the user did not come from recents
     * @param forceOpen    the panes are forced (the watchdog)
     * @param drawerShown  some of the app drawer is seen (DrawerPipGate.blocks)
     */
    static boolean shouldStart(boolean homeReady, boolean listOpenPath, boolean forceOpen, boolean drawerShown) {
        if (drawerShown) {
            return false;
        }
        return homeReady || listOpenPath || forceOpen;
    }

    /**
     * Whether the drawer's close starts the panes once the drawer is wholly gone ({@link #START_AFTER_DRAWER}): when
     * it went to the home screen (not to a drag of a spring-loaded workspace, not to the overview), unless a home press
     * from the drawer starts them later itself (Launcher.scheduleFastHomeDeferredPip) or the launcher is being
     * recreated (its app list starts them). Every close passes here, so a start asked while the drawer was still seen,
     * and refused for it, is made up for: always after a swipe, whose slide outlasts the start's delay.
     */
    static boolean startsAfterDrawer(boolean toHome, boolean homePressFromDrawer, boolean recreating) {
        return toHome && !homePressFromDrawer && !recreating;
    }
}
