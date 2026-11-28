package com.android.launcher66;

/**
 * The shortcuts of an open app in the widget list, laid out in rows (the owner on the A55, 2026-11-28: six in a row
 * in portrait too, pushed apart, and their icons did not fit their place).
 *
 * <p>The rules:
 * <ul>
 *   <li>At most {@link #PORTRAIT} in a row in portrait and {@link #LANDSCAPE} in landscape.</li>
 *   <li>Each shortcut takes the row's width divided by that number, so a full row fills the room; a row that is not
 *       full is centred (the list's {@code JustifyContent.CENTER}), not spread.</li>
 *   <li>The icon is {@link #ICON_SHARE} of that width and never larger than the app icon of the home screen, so a
 *       shortcut looks like an icon, not like a picture.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class ShortcutRows {

    static final int PORTRAIT = 3;
    static final int LANDSCAPE = 6;
    static final float ICON_SHARE = 0.6f;

    private ShortcutRows() {
    }

    /** How many shortcuts a row takes. */
    static int perRow(boolean landscape) {
        return landscape ? LANDSCAPE : PORTRAIT;
    }

    /** The width of one shortcut's place in a row of {@code room} pixels. */
    static int cellWidth(int room, boolean landscape) {
        return Math.max(1, Math.max(1, room) / perRow(landscape));
    }

    /**
     * The side of a shortcut's icon in its place.
     *
     * @param appIconSize the home screen's icon in pixels; 0 or less when it is not known
     */
    static int iconSize(int cellWidth, int appIconSize) {
        int side = Math.max(1, Math.round(Math.max(1, cellWidth) * ICON_SHARE));
        return appIconSize > 0 ? Math.min(side, appIconSize) : side;
    }

    /**
     * The box a shortcut's preview is drawn in: at least the app icon, because the loader draws the icon at the app
     * icon's size in the box's corner and a smaller box cut it off. The list then fits the seen part into the icon's
     * place.
     */
    static int previewBox(int iconSize, int appIconSize) {
        return Math.max(Math.max(1, iconSize), appIconSize);
    }
}
