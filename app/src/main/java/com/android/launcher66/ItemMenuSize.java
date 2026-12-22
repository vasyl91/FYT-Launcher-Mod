package com.android.launcher66;

/**
 * The sizes of the menu of a long press on a home-screen item ({@code ItemMenu}) and of the dialog with an app's
 * notifications ({@code NotificationsDialog}).
 *
 * <p>The rules (the owner, 2026-12-03, round 35):
 * <ul>
 *   <li>The menu is half the screen's real width in portrait ({@link #PORTRAIT_WIDTH}) and a quarter in landscape
 *       ({@link #LANDSCAPE_WIDTH}); a screen at least as tall as it is wide is portrait.</li>
 *   <li>The menu's body is as tall as its rows, at most half the safe area's height ({@link #MAX_HEIGHT}); beyond that its
 *       content scrolls.</li>
 *   <li>The texts are bold and sized on the label of a grid icon: the actions 130 % of it ({@link #ACTION_TEXT}), the
 *       notifications 115 % ({@link #NOTIFICATION_TEXT}), each times the user's font scale. The label itself does not
 *       follow the font scale, so at 100 % they are exactly those shares of it.</li>
 *   <li>The panel looks like the search field of the app drawer and of the widget list, with squarer corners: its corner
 *       radius, the arrow's length and the arrow's base are units of {@link DrawerTopGeometry} ({@link #RADIUS},
 *       {@link #ARROW_LENGTH}, {@link #ARROW_BASE}; the search field's ends are a radius of 24).</li>
 *   <li>These are the menu's lengths at its standard size; the user's own size multiplies them ({@link PopupMenuSize}).</li>
 *   <li>The dialog is 90 % of the screen's width with 5 % on each side ({@link #DIALOG_MARGIN}), both kept in the safe
 *       area. Its top is the safe area's top (under the status bar) plus 5 % of the screen's shorter side
 *       ({@link #DIALOG_GAP}). Its height is its content's, at least half and at most 70 % of the safe area's height
 *       ({@link #DIALOG_MIN}, {@link #DIALOG_MAX}), and never past the safe area's bottom.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class ItemMenuSize {

    static final float PORTRAIT_WIDTH = 0.5f;
    static final float LANDSCAPE_WIDTH = 0.25f;
    static final float MAX_HEIGHT = 0.5f;

    static final float ACTION_TEXT = 1.30f;
    static final float NOTIFICATION_TEXT = 1.15f;

    /** The panel's corner radius, in {@link DrawerTopGeometry} units. */
    static final float RADIUS = 8f;
    /** How far the arrow stands out of the panel, in {@link DrawerTopGeometry} units. */
    static final float ARROW_LENGTH = 10f;
    /** The arrow's width where it meets the panel, in {@link DrawerTopGeometry} units. */
    static final float ARROW_BASE = 20f;

    static final float DIALOG_MARGIN = 0.05f;
    static final float DIALOG_GAP = 0.05f;
    static final float DIALOG_MIN = 0.5f;
    static final float DIALOG_MAX = 0.7f;

    private ItemMenuSize() {
    }

    /** The menu's width on a screen of this real size, at a size of {@code factor} ({@link PopupMenuSize#factor}). */
    static int menuWidth(int screenWidth, int screenHeight, float factor) {
        boolean portrait = screenHeight >= screenWidth;
        return Math.max(1, Math.round(screenWidth * (portrait ? PORTRAIT_WIDTH : LANDSCAPE_WIDTH) * factor));
    }

    /** The tallest the menu's body may be in a safe area of this height. */
    static int maxBodyHeight(int safeHeight) {
        return Math.max(1, (int) (safeHeight * MAX_HEIGHT));
    }

    /** The menu body's height for content of this height. */
    static int bodyHeight(int contentHeight, int safeHeight) {
        return Math.max(1, Math.min(contentHeight, maxBodyHeight(safeHeight)));
    }

    /** The smallest label the texts are shares of, in dp: a broken setting must not hide the menu's texts. */
    static final float MIN_LABEL_DP = 12f;

    /**
     * The grid icon label's size in pixels that the texts are shares of: the setting times {@code share} (the screen's
     * shorter side over the reference phone's away from FYT units, 1 on them: they keep their own density and draw the
     * label at the setting), never below {@link #MIN_LABEL_DP} dp of {@code pxPerDp}.
     */
    static float labelPx(float configuredPx, float share, float pxPerDp) {
        return Math.max(MIN_LABEL_DP * pxPerDp, configuredPx * share);
    }

    /** The size of a row's title in the settings ({@code textAppearanceListItem}), in sp. */
    static final float SETTINGS_TITLE_SP = 16f;

    /**
     * The largest label the texts may be shares of on a FYT unit: there the actions are never larger than a row's title
     * in the settings ({@link #SETTINGS_TITLE_SP}, so the notifications at most about 14 sp, a row's summary). At 130 %
     * of the grid's label they were half again as large on the 7862 (the owner, 2026-12-14). Away from FYT units the
     * label is not held (the A55 looks right as it is).
     */
    static float fytLabelCap(float pxPerDp) {
        return SETTINGS_TITLE_SP * pxPerDp / ACTION_TEXT;
    }

    /** How much larger the texts are on a screen of {@link #LARGE_TEXT_LONG_SIDE} x {@link #LARGE_TEXT_SHORT_SIDE}. */
    static final float LARGE_TEXT_SCALE = 1.30f;
    static final int LARGE_TEXT_LONG_SIDE = 2000;
    static final int LARGE_TEXT_SHORT_SIDE = 1200;

    /**
     * What the label the texts are shares of is multiplied by on a screen of this real size: {@link #LARGE_TEXT_SCALE}
     * on a 2000 x 1200 screen in either orientation, 1 on any other. There the menu's texts held to the settings' own
     * size ({@link #fytLabelCap}) were too small, and the owner asked for them 30 % larger than that (2026-12-15).
     */
    static float screenTextScale(int screenWidth, int screenHeight) {
        int longSide = Math.max(screenWidth, screenHeight);
        int shortSide = Math.min(screenWidth, screenHeight);
        return longSide == LARGE_TEXT_LONG_SIDE && shortSide == LARGE_TEXT_SHORT_SIDE ? LARGE_TEXT_SCALE : 1f;
    }

    /** A text's size in pixels: a share of the icon label's size times the font scale (1 when unknown). */
    static float textPx(float labelPx, float share, float fontScale) {
        return labelPx * share * (fontScale > 0f ? fontScale : 1f);
    }

    /** Where the dialog lies and how tall it may be. */
    static final class Dialog {
        final int x;
        final int y;
        final int width;
        final int minHeight;
        final int maxHeight;

        Dialog(int x, int y, int width, int minHeight, int maxHeight) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.minHeight = minHeight;
            this.maxHeight = maxHeight;
        }

        /** The dialog's height for content of this height. */
        int height(int contentHeight) {
            return Math.max(minHeight, Math.min(maxHeight, contentHeight));
        }
    }

    /**
     * The dialog on a screen of this real size with this safe area (left, top, right, bottom in screen pixels).
     */
    static Dialog dialog(int screenWidth, int screenHeight, int safeLeft, int safeTop, int safeRight, int safeBottom) {
        int margin = Math.round(screenWidth * DIALOG_MARGIN);
        int left = Math.max(safeLeft, margin);
        int right = Math.min(safeRight, screenWidth - margin);
        int top = safeTop + Math.round(Math.min(screenWidth, screenHeight) * DIALOG_GAP);
        int safeHeight = Math.max(0, safeBottom - safeTop);
        int room = Math.max(1, safeBottom - top);
        int max = Math.max(1, Math.min(room, Math.round(safeHeight * DIALOG_MAX)));
        int min = Math.min(max, Math.round(safeHeight * DIALOG_MIN));
        return new Dialog(left, top, Math.max(1, right - left), min, max);
    }
}
