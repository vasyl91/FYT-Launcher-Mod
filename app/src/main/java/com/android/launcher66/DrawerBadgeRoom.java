package com.android.launcher66;

/**
 * The room the app drawer's vertical list leaves above its first row for the notification badges. Pure Java, so that it
 * has a test.
 *
 * <p>The rule (the owner, 2026-12-10, D-135): the list's top padding grows by the farthest a badge stands above its
 * icon ({@link BadgeGeometry#maxOutside} at the share chosen now) and 1 dp for its outline, the room the settings'
 * preview leaves round its icon (BadgePreview.marginPx). The badges of the first row were cut at the list's top. The
 * room is the same with the search bar or the tabs above the list and without them, and none with the badges off.
 * The horizontal drawer keeps its pages as they are.
 */
final class DrawerBadgeRoom {

    private DrawerBadgeRoom() {
    }

    /**
     * @param iconPx       the height of a drawer's icon, in px
     * @param outsideShare the share of its height a badge stands past the icon (BadgeStyle.outsideShare)
     * @param badgesOn     whether the badges are on
     * @param density      the screen's density (dp to px)
     * @return the extra top padding of the list, in px
     */
    static int topPx(int iconPx, float outsideShare, boolean badgesOn, float density) {
        if (!badgesOn || iconPx <= 0) {
            return 0;
        }
        return (int) Math.ceil(BadgeGeometry.maxOutside(iconPx, outsideShare) + density);
    }
}
