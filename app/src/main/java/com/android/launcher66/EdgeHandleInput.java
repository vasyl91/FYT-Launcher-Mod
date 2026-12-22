package com.android.launcher66;

/**
 * How the edge handle gets the touches of its area: through an input monitor or through its own window.
 * Free of android.* so that the rule has a test.
 *
 * <p>With an input monitor the handle's window takes no touch at all (like the stats window): the input
 * dispatcher gives every touch to the window below, an app in a pane included, with no help from the
 * launcher, and the monitor only watches for the swipe that opens the bar (EdgeSwipeMonitor). A monitor
 * needs a system permission and Android 10; without one the handle's window takes the touches and hands
 * them on itself (EdgeHandlePass), which does not reach an app in a pane on the FYT head units with
 * Android 10.
 */
final class EdgeHandleInput {

    /** Who watches the touches of the handle's area. */
    enum Mode { MONITOR, WINDOW }

    private static final int FIRST_SDK_WITH_MONITOR = 29;

    private EdgeHandleInput() {
    }

    /**
     * @param sdk              Build.VERSION.SDK_INT
     * @param systemPrivileges the launcher is a system app and may monitor input
     * @param monitorStarted   the monitor was started (or is running)
     */
    static Mode mode(int sdk, boolean systemPrivileges, boolean monitorStarted) {
        return sdk >= FIRST_SDK_WITH_MONITOR && systemPrivileges && monitorStarted ? Mode.MONITOR : Mode.WINDOW;
    }

    /** Whether it is worth starting a monitor at all. */
    static boolean monitorPossible(int sdk, boolean systemPrivileges) {
        return sdk >= FIRST_SDK_WITH_MONITOR && systemPrivileges;
    }

    /**
     * Whether an input monitor owns the hidden status bar's edge instead of a window that takes the touches
     * (StatusBarSurfaceWindows). A window has to hand a tap or a long press on by itself, which does not reach an app
     * in a pane on Android 10 (the owner on the 7862, 2026-12-22: what lay under the hidden bar got no taps). With
     * FYT's pinned PiP set the monitor is there from the start, as the window would need the focus. Otherwise it comes
     * once the user has touched the launcher's bound home: the launcher's start stays as it is
     * (claude/STARTUP_PROTECTION.md).
     *
     * @param pinnedPane a pane is set to FYT's pinned PiP
     * @param touched    the user has touched this launcher's home (Launcher.onUserTouchEnded)
     */
    static boolean hiddenBarMonitor(int sdk, boolean systemPrivileges, boolean pinnedPane, boolean touched) {
        return monitorPossible(sdk, systemPrivileges) && (pinnedPane || touched);
    }

    /** The reason for the mode, for the log. */
    static String reason(int sdk, boolean systemPrivileges, boolean monitorStarted) {
        if (sdk < FIRST_SDK_WITH_MONITOR) {
            return "Android " + sdk + " has no input monitor";
        }
        if (!systemPrivileges) {
            return "no system privileges";
        }
        return monitorStarted ? "input monitor started" : "input monitor not available";
    }
}
