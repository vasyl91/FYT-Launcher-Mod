package com.android.launcher66;

/**
 * Which badges the app drawer's badge layer (DrawerBadgeLayer) draws, and where it lets them go. Pure Java, so that it
 * has a test.
 *
 * <p>The rules (the owner, 2026-12-10, D-135: the badges above everything in the drawer):
 * <ul>
 *   <li>An icon shows its badge only while the top of its picture is in the drawer's content (the apps' area, below
 *       the search bar and the tabs): a row that scrolls up under the search bar or the tabs, and is cut there, leaves
 *       no badge above them.</li>
 *   <li>A badge may stand above the content, over the search bar, the tabs or the names of the row above: the layer
 *       lets it go up to its own top. Sideways and downwards it is cut at the content's edges, so that the badges of a
 *       page that slides in or out go with its icons.</li>
 *   <li>Icons wholly outside the content's width (the pages beside the one shown) are not looked at.</li>
 * </ul>
 */
final class DrawerBadgeRules {

    /** How far the top of a picture may be above the content's top and still count as in it, in px (rounding). */
    static final float TOP_TOLERANCE_PX = 1f;

    private DrawerBadgeRules() {
    }

    /**
     * Whether an icon whose picture's top is at {@code pictureTop} shows its badge, the content's top being at
     * {@code contentTop}.
     */
    static boolean shows(float pictureTop, float contentTop) {
        return pictureTop >= contentTop - TOP_TOLERANCE_PX;
    }

    /** Whether an icon from {@code left} to {@code right} is seen at all within the content's width. */
    static boolean inWidth(float left, float right, float contentLeft, float contentRight) {
        return right > contentLeft && left < contentRight;
    }
}
