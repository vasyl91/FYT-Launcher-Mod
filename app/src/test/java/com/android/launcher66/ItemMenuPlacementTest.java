package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ItemMenuPlacementTest {

    // The A55 in portrait: 1080 x 2340, status bar 80, navigation bar 50; five columns without gaps
    private static final ItemMenuPlacement.Area PORTRAIT = new ItemMenuPlacement.Area(0, 80, 1080, 2290);
    private static final int[] PORTRAIT_LINES = {0, 216, 432, 648, 864, 1080};
    // The A55 in landscape: 2340 x 1080, status bar 60, navigation bar 130 on the right; six columns
    private static final ItemMenuPlacement.Area LANDSCAPE = new ItemMenuPlacement.Area(0, 60, 2210, 1080);
    private static final int[] LANDSCAPE_LINES = {0, 368, 736, 1104, 1472, 1840, 2208};

    private static final int ARROW = 22;
    private static final int BASE = 45;
    private static final int RADIUS = 18;
    private static final int MARGIN = RADIUS + BASE / 2;

    private static ItemMenuPlacement.Area box(int l, int t, int r, int b) {
        return new ItemMenuPlacement.Area(l, t, r, b);
    }

    private static ItemMenuPlacement portrait(ItemMenuPlacement.Area item, int height) {
        return ItemMenuPlacement.place(item, PORTRAIT_LINES, PORTRAIT, 540, height, 120, ARROW, BASE, RADIUS);
    }

    private static ItemMenuPlacement landscape(ItemMenuPlacement.Area item, int height) {
        return ItemMenuPlacement.place(item, LANDSCAPE_LINES, LANDSCAPE, 585, height, 120, ARROW, BASE, RADIUS);
    }

    private static void assertInside(ItemMenuPlacement p, ItemMenuPlacement.Area safe) {
        assertTrue(p.windowX >= safe.left && p.windowX + p.windowWidth <= safe.right, p + " across in " + safe);
        assertTrue(p.windowY >= safe.top && p.windowY + p.windowHeight <= safe.bottom, p + " down in " + safe);
        int along = p.side.onTopOrBottom() ? p.bodyWidth : p.bodyHeight;
        assertTrue(p.arrowAt - (p.side.onTopOrBottom() ? p.bodyX : p.bodyY) >= Math.min(MARGIN, along / 2), p.toString());
        assertTrue((p.side.onTopOrBottom() ? p.bodyX : p.bodyY) + along - p.arrowAt >= Math.min(MARGIN, along / 2),
                p.toString());
    }

    @Test
    void anIconInTheMiddleGetsTheMenuAboveWithItsLeftEdgeOnTheIconsLine() {
        ItemMenuPlacement p = portrait(box(432, 1000, 648, 1250), 400);
        assertEquals(ItemMenuPlacement.Side.ABOVE, p.side);
        assertEquals(432, p.body().left);
        assertEquals(1000 - ARROW, p.body().bottom);
        assertEquals(400, p.bodyHeight);
        assertEquals(400 + ARROW, p.windowHeight);
        assertEquals(540, p.tip()[0]);
        assertEquals(1000, p.tip()[1]);
        assertInside(p, PORTRAIT);
    }

    @Test
    void anIconUnderTheStatusBarGetsTheMenuBelow() {
        ItemMenuPlacement p = portrait(box(0, 100, 216, 350), 400);
        assertEquals(ItemMenuPlacement.Side.BELOW, p.side);
        assertEquals(0, p.body().left);
        assertEquals(350 + ARROW, p.body().top);
        assertEquals(350, p.tip()[1]);
        assertEquals(108, p.tip()[0]);
        assertInside(p, PORTRAIT);
    }

    @Test
    void anIconInTheLastColumnHasTheRightEdgeOnTheScreensLastLine() {
        ItemMenuPlacement p = portrait(box(864, 1000, 1080, 1250), 400);
        assertEquals(ItemMenuPlacement.Side.ABOVE, p.side);
        assertEquals(1080, p.body().right);
        assertEquals(972, p.tip()[0]);
        assertInside(p, PORTRAIT);
    }

    @Test
    void aWidgetAsTallAsThePageGetsTheMenuBesideItOnTheNextLine() {
        ItemMenuPlacement right = landscape(box(0, 60, 736, 1080), 400);
        assertEquals(ItemMenuPlacement.Side.RIGHT, right.side);
        assertEquals(736, right.body().left);
        assertEquals(736 - ARROW, right.tip()[0]);
        assertEquals(570, right.tip()[1]);
        assertEquals(570 - 200, right.body().top);
        assertInside(right, LANDSCAPE);

        ItemMenuPlacement left = landscape(box(1472, 60, 2208, 1080), 400);
        assertEquals(ItemMenuPlacement.Side.LEFT, left.side);
        assertEquals(1472, left.body().right);
        assertEquals(1472 + ARROW, left.tip()[0]);
        assertInside(left, LANDSCAPE);
    }

    @Test
    void aWidgetAsLargeAsTheScreenGetsTheMenuPointingAtItsMiddle() {
        ItemMenuPlacement p = landscape(box(0, 60, 2210, 1080), 400);
        assertEquals(ItemMenuPlacement.Side.ABOVE, p.side);
        assertEquals(570, p.tip()[1]);
        assertEquals(1105, p.tip()[0]);
        assertEquals(736, p.body().left);
        assertInside(p, LANDSCAPE);
    }

    @Test
    void aMenuTallerThanAnySideGetsTheSideWithTheMostRoomAndScrolls() {
        ItemMenuPlacement p = portrait(box(432, 1000, 648, 1250), 1105);
        assertEquals(ItemMenuPlacement.Side.BELOW, p.side);
        assertEquals(2290 - 1250 - ARROW, p.bodyHeight);
        assertEquals(2290, p.body().bottom);
        assertInside(p, PORTRAIT);
    }

    @Test
    void theCutOutIsKeptClearOf() {
        ItemMenuPlacement.Area safe = box(100, 0, 2340, 1030);
        int[] lines = {100, 468, 836, 1204, 1572, 1940, 2308};
        ItemMenuPlacement p = ItemMenuPlacement.place(box(100, 300, 468, 600), lines, safe, 585, 400, 120, ARROW, BASE,
                RADIUS);
        assertEquals(ItemMenuPlacement.Side.BELOW, p.side);
        assertEquals(100, p.body().left);
        assertInside(p, safe);
    }

    @Test
    void withoutGridLinesTheMenuIsCentredOnTheItemAndPushedIn() {
        ItemMenuPlacement p = ItemMenuPlacement.place(box(1000, 1000, 1080, 1100), new int[0], PORTRAIT, 540, 400, 120,
                ARROW, BASE, RADIUS);
        assertEquals(ItemMenuPlacement.Side.ABOVE, p.side);
        assertEquals(1080, p.body().right);
        assertEquals(1040, p.tip()[0]);
        assertInside(p, PORTRAIT);
    }

    @Test
    void theArrowNeverLeavesTheBody() {
        // A corner item: the arrow's middle is pushed onto the body, past its rounded corner
        ItemMenuPlacement p = ItemMenuPlacement.place(box(0, 1000, 40, 1100), new int[0], PORTRAIT, 540, 400, 120,
                ARROW, BASE, RADIUS);
        assertEquals(MARGIN, p.arrowAt);
        // A body shorter than the arrow and two corners: the arrow in its middle
        assertEquals(50, ItemMenuPlacement.arrowOn(0, 100, 0, BASE, RADIUS + 20));
    }

    @Test
    void everyCellOfBothGridsGivesAMenuInTheSafeArea() {
        for (int col = 0; col < 5; col++) {
            for (int row = 0; row < 7; row++) {
                for (int span = 1; span <= 2 && col + span <= 5; span++) {
                    ItemMenuPlacement.Area item = box(col * 216, 80 + row * 300, (col + span) * 216,
                            80 + Math.min(2210, (row + span) * 300));
                    for (int height : new int[] {150, 400, 1105}) {
                        assertInside(portrait(item, height), PORTRAIT);
                    }
                }
            }
        }
        for (int col = 0; col < 6; col++) {
            for (int row = 0; row < 4; row++) {
                ItemMenuPlacement.Area item = box(col * 368, 60 + row * 255, (col + 1) * 368, 60 + (row + 1) * 255);
                for (int height : new int[] {150, 400, 510}) {
                    ItemMenuPlacement p = landscape(item, height);
                    assertInside(p, LANDSCAPE);
                    if (p.side.onTopOrBottom() && height <= 400) {
                        boolean onLine = false;
                        for (int line : LANDSCAPE_LINES) {
                            onLine |= p.body().left == line || p.body().right == line;
                        }
                        assertTrue(onLine, item + " " + p);
                    }
                }
            }
        }
    }
}
