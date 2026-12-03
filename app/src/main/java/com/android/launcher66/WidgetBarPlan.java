package com.android.launcher66;

/**
 * Rules of the widget bar that are about its apps list and its texts, not about the elements' widths (those are the
 * user's: {@link BarShares}, set with the sliders of BarOrderFragment). Kept free of views so that the arithmetic can
 * be tested; {@link WidgetBarLayout} applies it.
 *
 * <p>The apps list fitted to its icons ("Fit the apps to their icons", the owner's choice of 2026-12-03, "tight to the
 * icons"): the tiles stand as close as two icons may anywhere on the bars, {@link BarCapacity#MIN_SLOT_PITCH} times the
 * icon ({@link #fittedTilePx}), and the list is as wide as its tiles ({@link #fittedAppsShare}), never wider than the
 * width the user gave it. The room it gives up goes to the music widget when that is shown, else to the date and the
 * weather in proportion to their widths ({@link #giveUpAppsRoom}); with none of them shown nothing would take it, and
 * the list is not fitted ({@link #fitHasTaker}). Until then a tile kept the width it had with the most icons the list
 * had room for, so a list that showed them all (no "App icons" chosen) did not change at all, and the room went to the
 * music even when that was hidden, where it was lost (the owner, 2026-12-03: "it does practically nothing"). An element
 * whose height comes from its own width (the portrait list and weather) keeps the height of its width as the user set
 * it ({@link #keptRatio}).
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
     * A fitted list is this many pixels wider than its tiles: the bar's percent widths round down, and a list a pixel
     * narrower than its tiles would scroll.
     */
    static final int FIT_SLACK_PX = 1;

    /**
     * The width of a tile of the apps list fitted to its icons, in px: the tightest pitch of two icons,
     * {@link BarCapacity#MIN_SLOT_PITCH} times the icon, rounded up so that the icon keeps its size in it (AppListAdapter
     * makes an icon at most {@link BarCapacity#ICON_FILL} of its tile); never wider than the width the user gave the
     * list over the tiles it shows, where even the tightest pitch is too wide for it.
     *
     * @param iconPx the bar's icon (BarCapacity.bottomIconSize)
     * @param listPx the width the user gave the list (BarCapacity.bottomRecyclerWidth); 0 if not known
     * @param shown  the icons the list shows
     * @return 0 when there is nothing to count from
     */
    static int fittedTilePx(int iconPx, int listPx, int shown) {
        if (iconPx <= 0 || shown <= 0) {
            return 0;
        }
        int pitch = (int) Math.ceil(iconPx * BarCapacity.MIN_SLOT_PITCH);
        return listPx > 0 ? Math.min(pitch, listPx / shown) : pitch;
    }

    /**
     * The share of the apps list fitted to its icons: as wide as its {@code shown} tiles of {@code tilePx} (and
     * {@link #FIT_SLACK_PX}), never wider than {@code usual}, the width the user gave it.
     *
     * @param basePx the width the shares are of (the screen's, as in BarCapacity.bottomRecyclerWidth); {@code usual}
     *               when it is not known yet
     */
    static float fittedAppsShare(float usual, int shown, int tilePx, int basePx) {
        if (shown <= 0 || tilePx <= 0 || basePx <= 0) {
            return usual;
        }
        return Math.min(usual, (shown * tilePx + FIT_SLACK_PX) / (float) basePx);
    }

    /** Whether the room a fitted list gives up has a taker: the music widget, the date or the weather is shown. */
    static boolean fitHasTaker(boolean[] hidden) {
        return !hidden[BarOrder.Element.MUSIC.ordinal()] || !hidden[BarOrder.Element.DATE.ordinal()]
                || !hidden[BarOrder.Element.WEATHER.ordinal()];
    }

    /**
     * The apps list gets its fitted share and the room it gives up is handed on, in place: all to the music widget when
     * it is shown, else to the date and the weather in proportion to their widths (half each where both have none, all
     * to the one shown). With no taker ({@link #fitHasTaker}) nothing changes. The widths still add up to what they did.
     *
     * @param widths     the elements' shares, by {@code Element.ordinal()}; 0 for a hidden one
     * @param hidden     the hidden elements, by {@code Element.ordinal()}
     * @param fittedApps {@link #fittedAppsShare}
     */
    static void giveUpAppsRoom(float[] widths, boolean[] hidden, float fittedApps) {
        int apps = BarOrder.Element.APPS.ordinal();
        float freed = widths[apps] - fittedApps;
        if (freed <= 0f || hidden[apps] || !fitHasTaker(hidden)) {
            return;
        }
        widths[apps] = fittedApps;
        int music = BarOrder.Element.MUSIC.ordinal();
        if (!hidden[music]) {
            widths[music] += freed;
            return;
        }
        int date = BarOrder.Element.DATE.ordinal();
        int weather = BarOrder.Element.WEATHER.ordinal();
        float dateWidth = hidden[date] ? 0f : widths[date];
        float weatherWidth = hidden[weather] ? 0f : widths[weather];
        float toDate;
        if (hidden[weather]) {
            toDate = freed;
        } else if (hidden[date]) {
            toDate = 0f;
        } else if (dateWidth + weatherWidth > 0f) {
            toDate = freed * dateWidth / (dateWidth + weatherWidth);
        } else {
            toDate = freed / 2f;
        }
        widths[date] += toDate;
        widths[weather] += freed - toDate;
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
