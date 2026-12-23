package com.android.launcher66;

import android.content.SharedPreferences;

/**
 * The margins around the grids of the home screen and of the app drawer, in per cent of the room the bars leave.
 *
 * <p>The rules:
 * <ul>
 *   <li>There is one margin for the two sides and one for the top and the bottom, or with "Split margins" one for each
 *       edge ({@link Sides}).</li>
 *   <li>A fixed bar at an edge takes the place of the margin there. The vertical bar and the horizontal one have a switch
 *       each (the owner, 2026-12-23): with it off, the margin lies between that bar and the grid. The drawer has no bars
 *       beside it.</li>
 *   <li>The pages are measured during the start of the launcher (claude/STARTUP_PROTECTION.md). With no margin set, which
 *       is the default, one stored switch is read more than before and {@link Sides#NONE} is used.</li>
 * </ul>
 */
public final class GridMargins {
    private GridMargins() {}

    /** The largest margin, per cent. */
    public static final int MAX = 8;

    /**
     * Where the margins of one grid are stored; {@code verticalBar} and {@code horizontalBar} are null where no bar can lie
     * beside the grid.
     */
    public record Keys(String x, String y, String split, String left, String top, String right, String bottom,
                       String verticalBar, String horizontalBar) {
        public boolean owns(String key) {
            return x.equals(key) || y.equals(key) || split.equals(key) || left.equals(key) || top.equals(key)
                    || right.equals(key) || bottom.equals(key)
                    || key != null && (key.equals(verticalBar) || key.equals(horizontalBar));
        }
    }

    /** "home_margin_bars" was the one switch of both bars for a day; it stays the vertical bar's. */
    public static final Keys HOME = new Keys("home_margin_x", "home_margin_y", "home_margin_split",
            "home_margin_left", "home_margin_top", "home_margin_right", "home_margin_bottom",
            "home_margin_bars", "home_margin_horizontal_bar");
    public static final Keys DRAWER = new Keys("drawer_margin_x", "drawer_margin_y", "drawer_margin_split",
            "drawer_margin_left", "drawer_margin_top", "drawer_margin_right", "drawer_margin_bottom", null, null);

    /**
     * The margins of the four edges, per cent.
     *
     * @param besideVertical   whether they count at the edge of the vertical bar too
     * @param besideHorizontal whether they count at the edge of the horizontal bar too
     */
    public record Sides(int left, int top, int right, int bottom, boolean besideVertical, boolean besideHorizontal) {
        public static final Sides NONE = new Sides(0, 0, 0, 0, false, false);

        public boolean none() {
            return left == 0 && top == 0 && right == 0 && bottom == 0;
        }
    }

    public static Sides sides(SharedPreferences prefs, Keys keys) {
        return sides(prefs, keys, null, 0);
    }

    /** The margins with {@code value} in place of what is stored under {@code changing}, while its slider is moved. */
    public static Sides sides(SharedPreferences prefs, Keys keys, String changing, int value) {
        boolean split = prefs.getBoolean(keys.split, false);
        int left = value(prefs, split ? keys.left : keys.x, changing, value);
        int top = value(prefs, split ? keys.top : keys.y, changing, value);
        int right = split ? value(prefs, keys.right, changing, value) : left;
        int bottom = split ? value(prefs, keys.bottom, changing, value) : top;
        if (left == 0 && top == 0 && right == 0 && bottom == 0) return Sides.NONE;
        return new Sides(left, top, right, bottom, keptBeside(prefs, keys.verticalBar),
                keptBeside(prefs, keys.horizontalBar));
    }

    private static boolean keptBeside(SharedPreferences prefs, String bar) {
        return bar != null && !prefs.getBoolean(bar, true);
    }

    private static int value(SharedPreferences prefs, String key, String changing, int value) {
        return key.equals(changing) ? value : prefs.getInt(key, 0);
    }

    public static int pixels(int extent, int percent) {
        return Math.round(Math.max(0, extent) * Math.max(0, Math.min(MAX, percent)) / 100f);
    }

    /** What the grid leaves free at the four edges, px: left, top, right, bottom. */
    public static int[] edges(int width, int height, int[] bars, Sides margins) {
        int across = width - bars[0] - bars[2];
        int down = height - bars[1] - bars[3];
        return new int[] {edge(bars[0], pixels(across, margins.left), margins.besideVertical),
                edge(bars[1], pixels(down, margins.top), margins.besideHorizontal),
                edge(bars[2], pixels(across, margins.right), margins.besideVertical),
                edge(bars[3], pixels(down, margins.bottom), margins.besideHorizontal)};
    }

    private static int edge(int bar, int margin, boolean beside) {
        return bar <= 0 ? margin : beside ? bar + margin : bar;
    }

    public static int homeIconSize(int nominal, int width, int height, int labelHeight,
                                   int percent, boolean noMargins, boolean defaultGrid) {
        return noMargins && percent == 100
                ? IconFit.iconPx(nominal, width, height, labelHeight, defaultGrid)
                : iconSize(nominal, width, height, labelHeight, percent);
    }

    public static int iconSize(int nominal, int width, int height, int labelHeight, int percent) {
        return Math.max(1, Math.min(Math.round(nominal * percent / 100f),
                Math.min(width, height - labelHeight)));
    }
}
