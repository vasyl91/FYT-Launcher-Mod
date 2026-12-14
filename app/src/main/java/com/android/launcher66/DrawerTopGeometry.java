package com.android.launcher66;

/**
 * One measure for the top of the app drawer and of the widget list: the search bar, the strip of tabs, the gaps between
 * them and the apps, and their texts.
 *
 * <p>The rules (the owner, 2026-12-02: on the 7862 the strip of tabs was too tall, the search bar too low and the gaps
 * missing; the top is to look on every screen and in both orientations as it does on the A55 in portrait. The owner,
 * 2026-12-03: on the 7862 the search bar and the tabs were then about 25 % too large):
 * <ul>
 *   <li>Every size is a number of units. A unit is the screen's longer side over {@link #REFERENCE_LONG_SIDE_DP}: the
 *       A55's longer side in dp (2340 px at 2.8125 px per dp) over {@link #SHARE}, so the top takes four fifths of the
 *       A55's share of a large screen ("25 % too large": the size was 125 % of the right one). The longer side is the
 *       same in both orientations of a device, so the top is too.</li>
 *   <li>A unit is never smaller than the screen's dp: the A55 (2.25 px a unit by its side, 2.8125 by its dp) keeps its
 *       dp, and a screen smaller than the A55's in dp does not get a top smaller than its dp (a field to touch).</li>
 *   <li>The search box {@link #BOX} units high with rounded ends, the text a third of it ({@link #TEXT}, times the
 *       user's font scale, as sp were), the magnifying glass half of it.</li>
 *   <li>The strip of tabs {@link #STRIP} units high: 14% of the A55's shorter side, its height there before.</li>
 *   <li>One gap of {@link #GAP} units between each two of them and above the first ({@link DrawerSpacing}).</li>
 * </ul>
 * On the A55 (1080 x 2340, 2.8125) every size is the pixels it had before; on the 7862 (2000 x 1200, 1.5 [assumed]) the
 * box is 92 px, the strip 103 px and the gap 15 px (115, 129 and 19 with the A55's whole share). Pure Java, so that it
 * has a test.
 */
public final class DrawerTopGeometry {

    /** The part of the A55's share of the screen the top takes (the owner, 2026-12-03: 25 % too large on the 7862). */
    static final float SHARE = 0.8f;

    /** The longer side in dp a unit is a dp on: the A55's (2340 px at 2.8125 px per dp) over {@link #SHARE}. */
    static final float REFERENCE_LONG_SIDE_DP = 2340f / 2.8125f / SHARE;

    /** The search box's height, in units. */
    static final float BOX = 48f;
    /** The texts of the search box and of the tabs, in units (before the font scale). */
    static final float TEXT = BOX / 3f;
    /** The strip of tabs' height, in units: 14% of the A55's shorter side (1080 px) in its dp. */
    static final float STRIP = 0.14f * 1080f / 2.8125f;
    /** The gap between the search bar, the strip and the apps, in units. */
    static final float GAP = 8f;

    /** Pixels per unit. */
    final float unit;

    private DrawerTopGeometry(float unit) {
        this.unit = unit;
    }

    /**
     * The measure of a screen.
     *
     * @param screenWidth  the screen's real width in pixels (with the screen's height 0 when unknown: a unit is a dp)
     * @param density      pixels per dp
     */
    public static DrawerTopGeometry of(int screenWidth, int screenHeight, float density) {
        float d = density > 0f ? density : 1f;
        int longSide = Math.max(screenWidth, screenHeight);
        float unit = longSide > 0 ? longSide / REFERENCE_LONG_SIDE_DP : d;
        return new DrawerTopGeometry(Math.max(d, unit));
    }

    /** A number of units in pixels, at least one for something that is not nothing. */
    int px(float units) {
        return units <= 0f ? 0 : Math.max(1, Math.round(units * unit));
    }

    public int box() {
        return px(BOX);
    }

    public int strip() {
        return px(STRIP);
    }

    public int gap() {
        return px(GAP);
    }

    /** The original four pixels between icon and label on the 450 dpi reference phone. */
    public int labelGap() {
        return px(4f / 2.8125f);
    }

    /** The text in pixels with the user's font scale (1 when unknown). */
    public float textPx(float fontScale) {
        return TEXT * unit * (fontScale > 0f ? fontScale : 1f);
    }
}
