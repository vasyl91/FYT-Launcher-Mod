package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BadgeGeometryTest {

    @Test
    void theHeightIsTheSlidersShareOfTheSeenIconsHeight() {
        assertEquals(20f, BadgeGeometry.height(BadgeGeometry.MIN_PERCENT, 100f), 0.001f);
        assertEquals(25f, BadgeGeometry.height(25, 100f), 0.001f);
        assertEquals(40f, BadgeGeometry.height(BadgeGeometry.MAX_PERCENT, 100f), 0.001f);
        assertEquals(12.5f, BadgeGeometry.height(25, 50f), 0.001f);
    }

    @Test
    void theSliderIsHeldToItsRangeAndTheDefaultIsInsideIt() {
        assertEquals(BadgeGeometry.MIN_PERCENT, BadgeGeometry.percent(3));
        assertEquals(BadgeGeometry.MAX_PERCENT, BadgeGeometry.percent(80));
        assertEquals(22, BadgeGeometry.percent(22));
        assertEquals(BadgeGeometry.DEFAULT_PERCENT, BadgeGeometry.percent(BadgeGeometry.DEFAULT_PERCENT));
        assertEquals(BadgeGeometry.MIN_PERCENT * 1f, BadgeGeometry.height(0, 100f), 0.001f);
    }

    @Test
    void theNumberIsEightyPerCentOfTheBadge() {
        assertEquals(0.80f, BadgeGeometry.TEXT_SHARE, 0f);
    }

    @Test
    void thePositionComesFromItsStoredValueAndDefaultsToTopRight() {
        assertEquals(BadgeGeometry.Position.TOP_LEFT, BadgeGeometry.Position.parse("top_left"));
        assertEquals(BadgeGeometry.Position.BOTTOM_LEFT, BadgeGeometry.Position.parse("bottom_left"));
        assertEquals(BadgeGeometry.Position.BOTTOM_RIGHT, BadgeGeometry.Position.parse("bottom_right"));
        assertEquals(BadgeGeometry.Position.TOP_RIGHT, BadgeGeometry.Position.parse("anything"));
    }

    @Test
    void aWiderBadgeGrowsFromItsCornerTowardsTheMiddle() {
        float[] narrow = BadgeGeometry.place(BadgeGeometry.Position.TOP_RIGHT, 0f, 0f, 100f, 100f, 25f, 25f);
        float[] wide = BadgeGeometry.place(BadgeGeometry.Position.TOP_RIGHT, 0f, 0f, 100f, 100f, 45f, 25f);
        assertEquals(narrow[2], wide[2], 0.001f);
        assertEquals(61.25f, wide[0], 0.001f);
        float[] left = BadgeGeometry.place(BadgeGeometry.Position.BOTTOM_LEFT, 0f, 0f, 100f, 100f, 45f, 25f);
        assertArrayEquals(new float[] {-6.25f, 81.25f, 38.75f, 106.25f}, left, 0.001f);
    }

    @Test
    void theWidthIsTheHeightOrTheTextAndItsPaddingWhenThatIsMore() {
        assertEquals(25f, BadgeGeometry.width(25f, 10f, 4f), 0.001f);
        assertEquals(42f, BadgeGeometry.width(25f, 34f, 4f), 0.001f);
    }

    @Test
    void theRadiusFollowsTheSliderFromASquareToACircle() {
        assertEquals(0f, BadgeGeometry.radius(0, 24f), 0.001f);
        assertEquals(6f, BadgeGeometry.radius(50, 24f), 0.001f);
        assertEquals(12f, BadgeGeometry.radius(100, 24f), 0.001f);
        assertEquals(12f, BadgeGeometry.radius(250, 24f), 0.001f);
        assertEquals(0f, BadgeGeometry.radius(-4, 24f), 0.001f);
    }

    @Test
    void theBadgeStandsAQuarterOfItsHeightPastTheChosenCornersEdgesByDefault() {
        // a badge 25 high: 6.25 past each edge of the corner
        assertArrayEquals(new float[] {81.25f, 3.75f, 106.25f, 28.75f},
                BadgeGeometry.place(BadgeGeometry.Position.TOP_RIGHT, 0f, 10f, 100f, 110f, 25f, 25f), 0.001f);
        assertArrayEquals(new float[] {-6.25f, 3.75f, 18.75f, 28.75f},
                BadgeGeometry.place(BadgeGeometry.Position.TOP_LEFT, 0f, 10f, 100f, 110f, 25f, 25f), 0.001f);
        assertArrayEquals(new float[] {-6.25f, 91.25f, 18.75f, 116.25f},
                BadgeGeometry.place(BadgeGeometry.Position.BOTTOM_LEFT, 0f, 10f, 100f, 110f, 25f, 25f), 0.001f);
        assertArrayEquals(new float[] {64.25f, 91.25f, 106.25f, 116.25f},
                BadgeGeometry.place(BadgeGeometry.Position.BOTTOM_RIGHT, 0f, 10f, 100f, 110f, 42f, 25f), 0.001f);
    }

    @Test
    void theChosenShareIsUsedAndHeldToItsRange() {
        // a half of 25: 12.5 past the corner
        assertArrayEquals(new float[] {87.5f, -2.5f, 112.5f, 22.5f},
                BadgeGeometry.place(BadgeGeometry.Position.TOP_RIGHT, 0f, 10f, 100f, 110f, 25f, 25f, 0.5f), 0.001f);
        assertEquals(BadgeGeometry.MAX_OUTSIDE_SHARE, BadgeGeometry.outsideShare(0.9f), 0f);
        assertEquals(BadgeGeometry.MIN_OUTSIDE_SHARE, BadgeGeometry.outsideShare(0f), 0f);
        assertEquals(0.3f, BadgeGeometry.outsideShare(0.3f), 0f);
    }

    @Test
    void aBadgeLargerThanTheIconIsCutToIt() {
        // cut to 20 x 20 first, then 5 (a quarter of its height) past the corner
        assertArrayEquals(new float[] {-5f, -5f, 15f, 15f},
                BadgeGeometry.place(BadgeGeometry.Position.TOP_LEFT, 0f, 0f, 20f, 20f, 50f, 40f), 0.001f);
    }

    @Test
    void aBadgeWithRoomKeepsItsPlacePastTheIconsEdges() {
        float[] badge = BadgeGeometry.place(BadgeGeometry.Position.TOP_RIGHT, 0f, 10f, 100f, 110f, 25f, 25f);
        assertArrayEquals(badge, BadgeGeometry.within(badge, -20f, -20f, 120f, 130f), 0.001f);
    }

    @Test
    void aBadgeWithoutRoomMovesInsideAsLittleAsItTakes() {
        // the icon fills its view: the 6.25 past the top and the right would be cut off
        float[] badge = BadgeGeometry.place(BadgeGeometry.Position.TOP_RIGHT, 0f, 0f, 100f, 100f, 25f, 25f);
        assertArrayEquals(new float[] {75f, 0f, 100f, 25f}, BadgeGeometry.within(badge, 0f, 0f, 100f, 100f), 0.001f);
        // room past one edge only: it stays past that one
        assertArrayEquals(new float[] {81.25f, 0f, 106.25f, 25f},
                BadgeGeometry.within(badge, 0f, 0f, 110f, 100f), 0.001f);
        float[] bottomLeft = BadgeGeometry.place(BadgeGeometry.Position.BOTTOM_LEFT, 0f, 0f, 100f, 100f, 25f, 25f);
        assertArrayEquals(new float[] {0f, 75f, 25f, 100f},
                BadgeGeometry.within(bottomLeft, 0f, 0f, 100f, 100f), 0.001f);
    }

    @Test
    void aBadgeLargerThanItsRoomStartsAtTheRoomsEdges() {
        assertArrayEquals(new float[] {0f, 0f, 30f, 30f},
                BadgeGeometry.within(new float[] {5f, -3f, 35f, 27f}, 0f, 0f, 20f, 20f), 0.001f);
    }

    @Test
    void theFarthestABadgeStandsPastAnIconIsTheShareOfTheLargestBadge() {
        assertEquals(BadgeGeometry.MAX_PERCENT / 100f * 100f * BadgeGeometry.OUTSIDE_SHARE,
                BadgeGeometry.maxOutside(100f), 0.001f);
        assertEquals(10f, BadgeGeometry.maxOutside(100f), 0.001f);
        assertEquals(20f, BadgeGeometry.maxOutside(100f, 0.5f), 0.001f);
    }

    @Test
    void thePreviewsMarginHoldsTheLargestBadge() {
        float icon = 168f;
        float margin = BadgeGeometry.maxOutside(icon);
        float h = BadgeGeometry.height(BadgeGeometry.MAX_PERCENT, icon);
        float[] badge = BadgeGeometry.place(BadgeGeometry.Position.TOP_LEFT, margin, margin, margin + icon,
                margin + icon, h, h);
        assertArrayEquals(badge, BadgeGeometry.within(badge, 0f, 0f, icon + 2 * margin, icon + 2 * margin), 0.001f);
        assertEquals(0f, badge[0], 0.001f);
        assertEquals(0f, badge[1], 0.001f);
    }

    @Test
    void anIconsRoomAtTheChosenOffsetKeepsTheBadgesPlace() {
        float icon = 100f;
        float h = BadgeGeometry.height(BadgeGeometry.MAX_PERCENT, icon);
        float share = BadgeGeometry.MAX_OUTSIDE_SHARE;
        float[] badge = BadgeGeometry.place(BadgeGeometry.Position.TOP_RIGHT, 0f, 0f, icon, icon, h, h, share);
        // room above the icon as far as the chosen offset: the badge keeps its place (round 36)
        float room = BadgeGeometry.maxOutside(icon, share);
        assertArrayEquals(badge, BadgeGeometry.within(badge, -room, -room, icon + room, icon), 0.001f);
        // room only for the default offset, as before: the badge was moved down to it
        float old = BadgeGeometry.maxOutside(icon);
        float[] cut = BadgeGeometry.within(badge, -room, -old, icon + room, icon);
        assertEquals(-old, cut[1], 0.001f);
    }

    @Test
    void thePreviewsMarginHoldsTheLargestBadgeAtTheLargestOffset() {
        float icon = 168f;
        float margin = BadgeGeometry.maxOutside(icon, BadgeGeometry.MAX_OUTSIDE_SHARE);
        float h = BadgeGeometry.height(BadgeGeometry.MAX_PERCENT, icon);
        float[] badge = BadgeGeometry.place(BadgeGeometry.Position.TOP_LEFT, margin, margin, margin + icon,
                margin + icon, h, h, BadgeGeometry.MAX_OUTSIDE_SHARE);
        assertArrayEquals(badge, BadgeGeometry.within(badge, 0f, 0f, icon + 2 * margin, icon + 2 * margin), 0.001f);
        assertEquals(0f, badge[0], 0.001f);
        assertEquals(0f, badge[1], 0.001f);
    }
}
