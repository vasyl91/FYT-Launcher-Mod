package com.android.launcher66;

/**
 * One measure for the top of the app drawer and of the widget list: the search bar, the strip of tabs, the gaps between
 * them and the apps, and their texts.
 *
 * <p>The rules (the owner, 2026-12-02: on the 7862 the strip of tabs was too tall, the search bar too low and the gaps
 * missing; the top is to look on every screen and in both orientations as it does on the A55 in portrait):
 * <ul>
 *   <li>Every size is a number of units. A unit is the screen's longer side over the A55's longer side in dp
 *       ({@link #REFERENCE_LONG_SIDE_DP}: 2340 px at 2.8125 px per dp), so a unit is a dp on the A55 and the top takes the
 *       same share of every screen. The longer side is the same in both orientations of a device, so the top is too.
 *       A unit is never smaller than the screen's dp: a screen smaller than the A55's in dp does not get a top smaller
 *       than its dp (a field to touch).</li>
 *   <li>The search box {@link #BOX} units high with rounded ends, the text a third of it ({@link #TEXT}, times the
 *       user's font scale, as sp were), the magnifying glass half of it.</li>
 *   <li>The strip of tabs {@link #STRIP} units high: 14% of the A55's shorter side, its height there before.</li>
 *   <li>One gap of {@link #GAP} units between each two of them and above the first ({@link DrawerSpacing}).</li>
 * </ul>
 * On the A55 (1080 x 2340, 2.8125) every size is the pixels it had before; on the 7862 (2000 x 1200, 1.5) the strip is
 * 129 px instead of 168 (14% of the shorter side), the box 115 px instead of 72 and the gap 19 px instead of 12. Pure
 * Java, so that it has a test.
 */
final class DrawerTopGeometry {

    /** The A55's longer side in dp (2340 px at 2.8125 px per dp). */
    static final float REFERENCE_LONG_SIDE_DP = 2340f / 2.8125f;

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
    static DrawerTopGeometry of(int screenWidth, int screenHeight, float density) {
        float d = density > 0f ? density : 1f;
        int longSide = Math.max(screenWidth, screenHeight);
        float unit = longSide > 0 ? longSide / REFERENCE_LONG_SIDE_DP : d;
        return new DrawerTopGeometry(Math.max(d, unit));
    }

    /** A number of units in pixels, at least one for something that is not nothing. */
    int px(float units) {
        return units <= 0f ? 0 : Math.max(1, Math.round(units * unit));
    }

    int box() {
        return px(BOX);
    }

    int strip() {
        return px(STRIP);
    }

    int gap() {
        return px(GAP);
    }

    /** The text in pixels with the user's font scale (1 when unknown). */
    float textPx(float fontScale) {
        return TEXT * unit * (fontScale > 0f ? fontScale : 1f);
    }
}
