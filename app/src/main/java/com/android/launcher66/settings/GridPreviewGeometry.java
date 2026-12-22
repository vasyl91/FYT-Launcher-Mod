package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.graphics.Point;
import android.text.TextPaint;
import android.util.TypedValue;

import com.android.launcher66.*;

/** One snapshot for the preview and the size slider, even while the preview is off screen. */
final class GridPreviewGeometry {
    final int[] bars, edges;
    final int top, bottom, side, stripHeight;
    final int columns, rows, iconSize, limit;
    final float cellWidth, cellHeight, label;
    final DrawerTopGeometry header;
    final DrawerTabs tabs;
    final boolean search, tabsAbove;

    /** The size of the names' text, 0 while they are hidden (IconLabels). */
    static float labelSize(Resources res, SharedPreferences prefs, boolean drawer) {
        if (!IconLabels.shown(prefs, drawer)) return 0;
        int size = drawer ? 18 : 28;
        try {
            String key = drawer ? Keys.ALL_APPS_TEXT_SIZE : Keys.WORKSPACE_TEXT_SIZE;
            size = Integer.parseInt(prefs.getString(key, Integer.toString(size)));
        } catch (NumberFormatException ignored) {}
        return drawer ? TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                size * ScreenScale.textFactor(res), res.getDisplayMetrics()) : size;
    }

    GridPreviewGeometry(Context context, SharedPreferences prefs, Point screen, boolean drawer,
                        int marginX, int marginY, int requested) {
        Resources res = context.getApplicationContext().getResources();
        int width = screen.x;
        int height = screen.y;
        float density = res.getDisplayMetrics().density;
        int nominal = IconTextureSize.or(Utilities.sIconTextureWidth, IconTextureSize.fallbackPx(width, height));
        label = labelSize(res, prefs, drawer);
        header = DrawerTopGeometry.of(width, height, density);
        search = drawer && prefs.getBoolean(Keys.ALL_APPS_SEARCH, false);
        tabs = drawer ? DrawerTabsStore.load(prefs, null) : null;
        tabsAbove = !"bottom".equals(prefs.getString(Keys.DRAWER_TAB_BAR_POSITION, "top"));
        boolean strip = drawer && tabs.hasStrip();
        stripHeight = header.strip() + Math.max(1, Math.round(density));
        top = drawer ? header.gap() + (search ? header.box() + header.gap() : 0)
                + (strip && tabsAbove ? stripHeight + header.gap() : 0) : 0;
        bottom = strip && !tabsAbove ? stripHeight + 2 * header.gap() : 0;
        side = drawer ? ScrollerSize.drawerBand(width, height, density) : 0;

        int fitWidth, fitHeight, labelRoom;
        if (drawer) {
            bars = new int[4];
            edges = GridMargins.edges(width - 2 * side, height - top - bottom, bars, marginX, marginY);
            edges[0] += side;
            edges[2] += side;
            int[] counts = LayoutSettings.counts(context, true);
            columns = counts[1];
            cellWidth = (width - edges[0] - edges[2]) / (float) columns;
            fitWidth = Math.max(1, (int) cellWidth);
            TextPaint paint = new TextPaint();
            paint.setTextSize(label);
            android.graphics.Paint.FontMetricsInt metrics = paint.getFontMetricsInt();
            labelRoom = label > 0 ? metrics.bottom - metrics.top + header.labelGap() + header.gap() : header.gap();
            int room = Math.max(1, height - top - bottom - edges[1] - edges[3]);
            int scaled = Math.round(nominal * requested / 100f);
            if ("horizontal".equals(prefs.getString(Keys.ALL_APPS_SCROLL, "vertical"))) {
                rows = DrawerRows.pageRows(room, counts[0], scaled + labelRoom);
                cellHeight = room / (float) rows;
                fitHeight = room;
            } else {
                int content = Math.min(scaled, fitWidth) + labelRoom - header.gap();
                cellHeight = DrawerRows.height(room, counts[0], content, header.gap());
                rows = (int) Math.ceil(room / cellHeight);
                fitHeight = fitWidth + labelRoom;
            }
            iconSize = GridMargins.iconSize(nominal, fitWidth, fitHeight, labelRoom, requested);
        } else {
            boolean portrait = height > width;
            int barHeight = HorizontalBarDimensions.computeBarHeight(prefs, portrait, width, height,
                    portrait ? 0 : HorizontalBarDimensions.pageStatusBarHeight(prefs, res));
            float share = prefs.getFloat(VerticalBarDimensions.widthKey(portrait),
                    VerticalBarDimensions.defaultShare(portrait));
            int barWidth = VerticalBarDimensions.width(portrait, Math.max(width, height),
                    prefs.getBoolean(Keys.RESIZABLE_VERTICAL_BAR, false), share);
            // Show a regular page. Only the common icon size depends on the first page too.
            bars = WorkspaceGrids.insets(prefs, !portrait, false, barHeight, barWidth);
            edges = GridMargins.edges(width, height, bars, marginX, marginY);
            WorkspaceGrid.Cells cells = WorkspaceGrids.cells(prefs, !portrait, false);
            columns = cells.countX;
            rows = cells.countY;
            cellWidth = (width - edges[0] - edges[2]) / (float) columns;
            cellHeight = (height - edges[1] - edges[3]) / (float) rows;
            WorkspaceGrid.Cells first = WorkspaceGrids.cells(prefs, !portrait, true);
            int[] firstBars = WorkspaceGrids.insets(prefs, !portrait, true, barHeight, barWidth);
            int[] firstEdges = GridMargins.edges(width, height, firstBars, marginX, marginY);
            fitWidth = Math.min((int) cellWidth, WorkspaceGrid.cellSize(width, firstEdges[0], firstEdges[2], first.countX));
            fitHeight = Math.min((int) cellHeight, WorkspaceGrid.cellSize(height, firstEdges[1], firstEdges[3], first.countY));
            labelRoom = CellLayout.iconLabelHeight(prefs);
            boolean defaultGrid = WorkspaceGrids.longCells(prefs) == WorkspaceGrid.DEFAULT_LONG
                    && WorkspaceGrids.shortCells(prefs) == WorkspaceGrid.DEFAULT_SHORT;
            iconSize = GridMargins.homeIconSize(nominal, fitWidth, fitHeight, labelRoom, requested,
                    marginX == 0 && marginY == 0, defaultGrid);
        }
        // Round to the same pixel as iconSize(): a request that fits exactly must not show a warning.
        int available = Math.max(0, Math.min(fitWidth, fitHeight - labelRoom));
        limit = Math.min(150, (available * 100 + 49) / nominal);
    }
}
