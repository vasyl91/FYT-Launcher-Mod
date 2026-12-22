package com.android.launcher66;

import android.content.SharedPreferences;

/**
 * "Icon position": where an icon stands in its cell, one of three by three places, for the home screen and for the app
 * drawer separately (the owner, 2026-12-22).
 *
 * <p>The rules:
 * <ul>
 *   <li>Until a place is chosen, and with "Stock layout", an icon stands where it always did, in the middle of the top
 *       edge, and is measured the way it always was ({@link #NONE}). The settings show that as {@link #TOP}.</li>
 *   <li>With a place chosen the view of the icon is made as small as the icon with its name ({@link #box}) and moved in
 *       the cell. The icon stays in the middle of the top of its own view, so the badge, the drag, the item menu and an
 *       opening folder need not know of the place.</li>
 *   <li>The view is wide enough for a name of {@link #NAME_EMS}, or as wide as the icon where that is more. So all icons
 *       of a page line up, whatever their names are. Without names ({@link IconLabels}) it is the icon alone and reaches
 *       the corner of the cell.</li>
 *   <li>A cell with no room to spare leaves the icon where it is. A view is never larger than its cell.</li>
 *   <li>Folders on the home screen stand as the icons do. The items in an open folder and the icons on the bars do not
 *       follow the setting: their cells are made to fit them.</li>
 * </ul>
 * Pure Java apart from the preferences it reads, so that it has a test.
 */
public final class IconPlace {

    public static final String HOME = "home_icon_place";
    public static final String DRAWER = "drawer_icon_place";

    /** No place chosen: the icon stands as it always did. */
    static final int NONE = -1;
    /** The middle of the top edge; the places are numbered row by row from the top left corner. */
    public static final int TOP = 1;
    /** Three columns and three rows. */
    static final int SIDE = 3;

    /** The room for a name, in its text size: about a dozen letters of the condensed face. */
    static final int NAME_EMS = 6;
    /** The height of a name in its text size, with room for scripts taller than Latin. */
    static final float NAME_LINE = 1.5f;

    /** An area in pixels. */
    record Box(int x, int y, int width, int height) {
    }

    private IconPlace() {
    }

    /** The chosen place, or {@link #NONE}. */
    static int chosen(SharedPreferences prefs, boolean drawer) {
        int place = CreatorPrefs.of(prefs).getInt(drawer ? DRAWER : HOME, NONE);
        return place >= 0 && place < SIDE * SIDE ? place : NONE;
    }

    /** The place the settings show: the chosen one, or the one the icons have without a choice. */
    public static int shown(SharedPreferences prefs, boolean drawer) {
        int place = chosen(prefs, drawer);
        return place == NONE ? TOP : place;
    }

    public static int column(int place) {
        return place % SIDE;
    }

    public static int row(int place) {
        return place / SIDE;
    }

    /** The place one step away, or the same one where there is no place that way. */
    public static int moved(int place, int dx, int dy) {
        int column = column(place) + dx;
        int row = row(place) + dy;
        return column < 0 || column >= SIDE || row < 0 || row >= SIDE ? place : row * SIDE + column;
    }

    /** An icon in a cell of the settings' preview: the middle of its picture from the corner of the cell, and the width of its name. */
    public static float[] preview(SharedPreferences prefs, boolean drawer, float cellWidth, float cellHeight,
                                  int icon, int gap, float textPx) {
        Box box = box(new Box(0, 0, (int) cellWidth, (int) cellHeight), icon, gap, textPx, shown(prefs, drawer));
        return new float[] {box.x + box.width / 2f, box.y + icon / 2f,
                chosen(prefs, drawer) == NONE ? cellWidth : box.width};
    }

    /**
     * The view of an icon in its cell.
     *
     * @param cell   the cell
     * @param icon   the side of the picture
     * @param gap    the space between the picture and the name
     * @param textPx the text size of the name, 0 without names
     * @param place  one of the nine places
     */
    static Box box(Box cell, int icon, int gap, float textPx, int place) {
        boolean named = textPx > 0;
        int wide = named ? Math.max(icon, Math.round(NAME_EMS * textPx)) : icon;
        int high = named ? icon + gap + (int) Math.ceil(NAME_LINE * textPx) : icon;
        int width = Math.min(cell.width, Math.max(1, wide));
        int height = Math.min(cell.height, Math.max(1, high));
        return new Box(cell.x + (cell.width - width) * column(place) / (SIDE - 1),
                cell.y + (cell.height - height) * row(place) / (SIDE - 1), width, height);
    }
}
