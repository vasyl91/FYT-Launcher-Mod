package com.android.launcher66;

public final class GridMargins {
    private GridMargins() {}

    public static int pixels(int extent, int percent) {
        return Math.round(Math.max(0, extent) * Math.max(0, Math.min(8, percent)) / 100f);
    }

    public static int[] edges(int width, int height, int[] bars, int horizontal, int vertical) {
        int x = pixels(width - bars[0] - bars[2], horizontal);
        int y = pixels(height - bars[1] - bars[3], vertical);
        return new int[] {bars[0] > 0 ? bars[0] : x, bars[1] > 0 ? bars[1] : y,
                bars[2] > 0 ? bars[2] : x, bars[3] > 0 ? bars[3] : y};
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
