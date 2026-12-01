package com.android.launcher66;

/**
 * The widths of the elements of the horizontal bar's window (the bar on every page, the auto-hide bar), which
 * {@code Workspace.forceOriginalSizes} sets in pixels after the layout's own shares.
 *
 * <p>The rule: the window has exactly the widths the page's bar has (WidgetBarLayout.apply), the ones the user gave
 * the elements (BarShares); an element that is not shown is 0 wide. The window set the usual widths again after the
 * layout had given a hidden drawer button no room, and the button came back there (the owner on the A55, 2026-11-27).
 * Pure Java, so that it has a test.
 */
final class BarWindowWidths {

    private BarWindowWidths() {
    }

    /** {drawer button, apps list, music widget, date, weather} in px, an element that is not shown at 0. */
    static int[] of(int screenWidth, BarShares.Result shares) {
        BarOrder.Element[] order = {BarOrder.Element.DRAWER, BarOrder.Element.APPS, BarOrder.Element.MUSIC,
                BarOrder.Element.DATE, BarOrder.Element.WEATHER};
        int[] widths = new int[order.length];
        for (int i = 0; i < order.length; i++) {
            widths[i] = shares.shown(order[i]) ? Math.round(screenWidth * shares.share(order[i])) : 0;
        }
        return widths;
    }
}
