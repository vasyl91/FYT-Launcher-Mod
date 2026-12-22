package com.android.launcher66;

/**
 * "Icon text size": how large the names under the icons are, for the home screen and for the app drawer separately, from
 * 70 to 150 per cent in steps of 5 (the owner, 2026-12-22). It was a number of pixels typed into a dialog before.
 *
 * <p>The rules:
 * <ul>
 *   <li>100 % is the size the launcher gives the names by itself. It is another one on the home screen ({@link #HOME_BASE})
 *       than in the drawer ({@link #DRAWER_BASE}), and both grow with the longer side of the screen
 *       ({@code Launcher.calculateAdaptiveTextSize}).</li>
 *   <li>What the launcher reads stays the size itself, whole pixels as text under {@code workspace_textSize} and
 *       {@code all_apps_textSize}: the start of the launcher reads nothing new. The chosen percentage is stored beside
 *       it, because two steps can come out as the same pixel in the drawer.</li>
 *   <li>A size typed in earlier stays what it was until the slider is moved. The slider then stands at the step nearest
 *       to it.</li>
 * </ul>
 * The steps are {@link PopupMenuSize}'s. Pure Java, so that it has a test.
 */
public final class IconTextSize {

    /** The chosen percentage of the names on the home screen, and in the drawer; an int, absent for "as before". */
    public static final String HOME_PERCENT = "workspace_text_percent";
    public static final String DRAWER_PERCENT = "all_apps_text_percent";

    /** The standard sizes on a screen whose longer side is {@link #REFERENCE_SIDE} pixels. */
    static final int HOME_BASE = 28;
    static final int DRAWER_BASE = 18;
    private static final double REFERENCE_SIDE = 2000.0;

    private IconTextSize() {
    }

    /** The size at 100 %, as Launcher works it out at every start while the user has chosen none. */
    public static int standardPx(boolean drawer, int longSide) {
        int base = drawer ? DRAWER_BASE : HOME_BASE;
        return longSide <= 0 ? base : (int) (base * Math.pow(longSide / REFERENCE_SIDE, 0.5));
    }

    /** The size at a percentage, in whole pixels. */
    public static int px(int standardPx, int percent) {
        return Math.max(1, Math.round(standardPx * PopupMenuSize.factor(percent)));
    }

    /**
     * Where the slider stands.
     *
     * @param storedPx the size in use now, 0 or less when none is stored
     * @param chosen   the stored percentage, 0 when none is stored
     */
    public static int percent(int storedPx, int standardPx, int chosen) {
        if (storedPx <= 0 || standardPx <= 0) return PopupMenuSize.DEFAULT;
        // The percentage counts only while it is what gave the stored size: the two can part when settings are restored
        if (chosen > 0 && px(standardPx, chosen) == storedPx) return PopupMenuSize.percent(chosen);
        return PopupMenuSize.percent(Math.round(storedPx * 100f / standardPx));
    }
}
