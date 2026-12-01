package com.android.launcher66;

/**
 * Rules of the widget bar that are about its apps list and its texts, not about the elements' widths (those are the
 * user's: {@link BarShares}, set with the sliders of BarOrderFragment). Kept free of views so that the arithmetic can
 * be tested; {@link WidgetBarLayout} applies it.
 *
 * <p>The apps list fitted to its icons (the owner, 2026-11-21, "Fit the apps to their icons"): the list is as
 * wide as the tiles it shows, each tile as wide as it is with the most icons the list has room for, so the icons
 * keep the margins they have at the maximum ({@link #appsShare}). The room it gives up goes to the music widget
 * (WidgetBarLayout.barShares), as long as that is shown. An element whose height comes from its own width (the
 * portrait list and weather) keeps the height of its width as the user set it ({@link #keptRatio}).
 */
public final class WidgetBarPlan {

    /** Height per width of the portrait list and weather (their "H," ratios in layout-port). */
    static final float APPS_RATIO_PORT = BarCapacity.RECYCLER_H_WIDGET_PORTRAIT;
    static final float WEATHER_RATIO_PORT = 0.95f;

    /** 'Large text': the text rows of the weather widget get this much more of its height. */
    static final float WEATHER_ROW_GROWTH = 0.15f;
    /** The icon above the weather texts keeps at least this share of its usual height. */
    static final float WEATHER_ICON_MIN_SHARE = 0.6f;

    /** With the buttons beside the text in two rows of two, they take this share of the room right of the cover. */
    static final float BESIDE_BUTTONS_TWO_ROWS = 0.35f;
    /** In one row of four ('Buttons in one line'), in landscape. */
    static final float BESIDE_BUTTONS_ONE_ROW_LAND = 0.40f;
    /** In one row of four, in portrait, where the bar is narrow and four buttons need the room. */
    static final float BESIDE_BUTTONS_ONE_ROW_PORT = 0.50f;

    private WidgetBarPlan() {
    }

    /**
     * The height shares of the weather widget's text rows and of its icon with 'Large text' on,
     * computed from the shares of the layout file. They must never be computed from the shares the
     * views have now: the bar is attached again after every wake, and a result that feeds back
     * into its input would grow the rows (and shrink the icon) a little more every time.
     *
     * @return {row share, icon share}
     */
    static float[] largeWeatherShares(float usualRow, float usualIcon) {
        float largeRow = usualRow * (1f + WEATHER_ROW_GROWTH);
        // Two rows of text sit under the icon (the city and the temperature share the second one)
        float largeIcon = Math.max(usualIcon * WEATHER_ICON_MIN_SHARE,
                usualIcon - 2f * (largeRow - usualRow));
        return new float[] {largeRow, largeIcon};
    }

    /** Whether the bar shows no apps list: "Hide the apps", in the user layout only. */
    public static boolean appsHidden(boolean userLayout, boolean noApps) {
        return userLayout && noApps;
    }

    /**
     * The apps list's share: nothing when it is hidden; {@code usual}, the width the user gave it; or, fitted, the share of the {@code shown}
     * tiles at the width a tile has with {@code room} of them (the most the list has room for). Fitted only when it
     * shows fewer than it has room for.
     */
    public static float appsShare(float usual, boolean hidden, boolean fit, int shown, int room) {
        if (hidden) {
            return 0f;
        }
        if (fit && room > 0 && shown > 0 && shown < room) {
            return usual * shown / room;
        }
        return usual;
    }

    /**
     * The "H," ratio (height per width) that keeps the height an element has at its usual width when it gets
     * another width: the portrait list and weather are as high as their own width says.
     */
    static float keptRatio(float ratio, float usualShare, float share) {
        return share > 0f ? ratio * usualShare / share : ratio;
    }

    /**
     * The share of R (what is left of the widget right of the cover and its gap) the block of
     * buttons takes beside the text; the text keeps the rest, rounding included.
     */
    static float besideButtonsShare(boolean portrait, boolean oneRow) {
        if (!oneRow) {
            return BESIDE_BUTTONS_TWO_ROWS;
        }
        return portrait ? BESIDE_BUTTONS_ONE_ROW_PORT : BESIDE_BUTTONS_ONE_ROW_LAND;
    }
}
