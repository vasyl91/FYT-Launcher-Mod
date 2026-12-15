package com.android.launcher66;

/**
 * Which layer each of the launcher's own sub-windows lies in, and the order inside the top one.
 *
 * <p>Sub-windows of the launcher's window stack by type (PANEL, then SUB_PANEL, then the layer above sub-panels), and
 * inside one type the window added later lies higher. From the bottom: the panes of the PiPs (panels, added again at
 * every start of a PiP), the statistics window on the home screen (a sub-panel), and the top layer, above sub-panels,
 * with the bars on every page (the vertical bar's window, the horizontal bar on every page), the auto-hide bar and its
 * edge handle (BarWindows.addEveryPageBar; on Android 10 and older ImeAnchor is put above them all, D-100).
 *
 * <p>The rule (the owner on the A55, 2026-12-03): <b>the auto-hide bar, its edge handle and the handle's wider touch area
 * are above everything of the launcher, wherever they are.</b> Until round 33 the two were panels: the revealed bar lay
 * under the vertical bar's window, and the handle under the PiP panes, which took its touches. Now they are in the top
 * layer, and inside it the handle is added again after the bars on every page are added ({@link #handleRaisedAfter}),
 * while the auto-hide bar is added at each reveal, so it is always the highest. The surface under a shown status bar
 * lies over the PiP panes in the same way (the owner on the A55, 2026-12-15: a swipe over a pane did nothing, the
 * surface lay under it), added at each showing of the bar (StatusBarSurfaceWindows). So does the app drawer while it
 * slides in or out after a swipe or under the finger (the owner, 2026-12-15, D-146: "the only acceptable way"): its
 * picture moves in an overlay of the top layer, added at the start of the move, which takes no touch (DrawerOverlay).
 * Nothing of the launcher can lie over FYT's own pinned PiP of the 7862, a task of its own above the launcher. Pure
 * Java, so that it has a test.
 */
final class WindowLayers {

    /** WindowManager.LayoutParams.TYPE_APPLICATION_PANEL (FIRST_SUB_WINDOW). */
    static final int PANEL = 1000;
    /** WindowManager.LayoutParams.TYPE_APPLICATION_SUB_PANEL (FIRST_SUB_WINDOW + 2). */
    static final int SUB_PANEL = 1002;
    /** WindowManager.LayoutParams.TYPE_APPLICATION_ABOVE_SUB_PANEL (FIRST_SUB_WINDOW + 5, hidden in the SDK). */
    static final int ABOVE_SUB_PANEL = 1005;

    /** The launcher's sub-windows. */
    enum Window {
        PANE, HOME_STATS, VERTICAL_BAR, BAR_ON_EVERY_PAGE, AUTO_HIDE_BAR, EDGE_HANDLE, STATUS_BAR_SURFACE, DRAWER_OVERLAY
    }

    private WindowLayers() {
    }

    /** The window type each window is added with first (BarWindows.addEveryPageBar tries lower ones if refused). */
    static int type(Window window) {
        switch (window) {
            case PANE:
                return PANEL;
            case HOME_STATS:
                return SUB_PANEL;
            default:
                return ABOVE_SUB_PANEL;
        }
    }

    /**
     * Whether the edge handle is added again after this window was added, so that it stays above it in their layer:
     * after the bars on every page, not after the auto-hide bar (which is above the handle while it is revealed) and not
     * after a window of a lower layer.
     */
    static boolean handleRaisedAfter(Window added) {
        return type(added) == type(Window.EDGE_HANDLE)
                && (added == Window.VERTICAL_BAR || added == Window.BAR_ON_EVERY_PAGE);
    }
}
