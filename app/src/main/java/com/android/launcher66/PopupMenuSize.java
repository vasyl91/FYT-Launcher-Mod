package com.android.launcher66;

/**
 * "Size" of the popup menu: how large the menu of a long press is, from 70 to 150 per cent of its standard size, in steps
 * of 5, 100 by default (the owner, 2026-12-22).
 *
 * <p>The rules:
 * <ul>
 *   <li>It is a slider right above "Corner radius" in "Popup menu", and the preview above it follows the finger.</li>
 *   <li>It multiplies the menu's width, its texts and icons, the room around them and its arrow, on the home screen, in
 *       the drawer, on the bars and in a folder's own menu. The menu still ends at the safe area and scrolls beyond half
 *       of its height ({@link ItemMenuSize}).</li>
 *   <li>Not the corner radius, which has a slider of its own, nor the hairlines, nor the dialog with an app's
 *       notifications.</li>
 *   <li>At 100 every length is what it was.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
public final class PopupMenuSize {

    /** The preference key; an int, per cent. */
    public static final String KEY = "popup_menu_size";
    public static final int MIN = 70;
    public static final int MAX = 150;
    public static final int STEP = 5;
    public static final int DEFAULT = 100;

    private PopupMenuSize() {
    }

    /** A stored or chosen value held to the range, on a step. */
    public static int percent(int value) {
        int v = Math.max(MIN, Math.min(MAX, value));
        return MIN + Math.round((v - MIN) / (float) STEP) * STEP;
    }

    /** What the menu's lengths are multiplied by. */
    public static float factor(int percent) {
        return percent(percent) / 100f;
    }

    /** The slider's place for a value, 0 at {@link #MIN}. */
    public static int progress(int percent) {
        return (percent(percent) - MIN) / STEP;
    }

    /** The value at a place of the slider. */
    public static int fromProgress(int progress) {
        return percent(MIN + progress * STEP);
    }

    /** The slider's last place. */
    public static int maxProgress() {
        return (MAX - MIN) / STEP;
    }

    /**
     * The scale the preview is drawn at: the scene's, or less where the menu of the standard size would not fit in
     * {@code room}. It does not depend on the chosen size, or the preview would shrink a larger menu back to where it was
     * on a low screen; such a menu is cut below instead.
     *
     * @param rowsHeight the height of the preview's rows at {@code percent}, px
     */
    public static float previewScale(float sceneScale, int rowsHeight, int percent, int room) {
        if (rowsHeight <= 0) return sceneScale;
        return Math.min(sceneScale, Math.max(1, room) * factor(percent) / rowsHeight);
    }

    /** The height the largest menu needs in the preview, so that the rows below stay where they are at any size, px. */
    public static int previewHeight(float sceneScale, int rowsHeight, int percent) {
        return Math.round(rowsHeight * sceneScale * factor(MAX) / factor(percent));
    }
}
