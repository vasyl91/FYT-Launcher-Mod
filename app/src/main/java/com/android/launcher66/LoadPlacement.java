package com.android.launcher66;

/**
 * Whether an item of the home screen holds its cells where the cells are counted: when the items are loaded
 * (LauncherModel.checkItemPlacement) and when a creator element takes its area on a page (CellLayout).
 *
 * <p>The rule (the owner on the A55, 2026-11-28, with a log: after the settings a widget was on the next page and icons
 * under it were gone): with "Allow widgets to overlap" an app widget holds no cells there either, as on the page
 * ({@code CellLayout.takesCells}). It is not refused for cells an icon holds, nor moved to free cells or to another page,
 * and an icon under it is loaded; a creator element does not move it away (only a drop keeps it off a PiP, D-96).
 * Without the setting every item holds its cells, as before.
 *
 * <p>The drag of such a widget follows the same rule (Workspace.startDrag): it outlines no cells on the grid, from the
 * first moment on, since it holds none where it lands. Pure Java, so that it has a test.
 */
final class LoadPlacement {

    private LoadPlacement() {
    }

    static boolean takesCells(boolean appWidget, boolean overlapOn) {
        return !(appWidget && overlapOn);
    }
}
