package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BadgeGeometryTest {

    @Test
    void theHeightIsTheSlidersShareOfTheSeenIconsHeight() {
        assertEquals(15f, BadgeGeometry.height(15, 100f), 0.001f);
        assertEquals(25f, BadgeGeometry.height(25, 100f), 0.001f);
        assertEquals(35f, BadgeGeometry.height(35, 100f), 0.001f);
        // the bars' icons are another size
        assertEquals(12.5f, BadgeGeometry.height(25, 50f), 0.001f);
    }

    @Test
    void theSliderIsHeldToFifteenToThirtyFiveAndTheDefaultIsTwentyFive() {
        assertEquals(15, BadgeGeometry.percent(3));
        assertEquals(35, BadgeGeometry.percent(80));
        assertEquals(22, BadgeGeometry.percent(22));
        assertEquals(25, BadgeGeometry.DEFAULT_PERCENT);
        assertEquals(15f, BadgeGeometry.height(0, 100f), 0.001f);
    }

    @Test
    void theNumberIsEightyFivePerCentOfTheBadge() {
        assertEquals(0.85f, BadgeGeometry.TEXT_SHARE, 0f);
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
        // the outer edges stay on the corner's: a right corner grows to the left, a left one to the right
        float[] narrow = BadgeGeometry.place(BadgeGeometry.Position.TOP_RIGHT, 0f, 0f, 100f, 100f, 25f, 25f);
        float[] wide = BadgeGeometry.place(BadgeGeometry.Position.TOP_RIGHT, 0f, 0f, 100f, 100f, 45f, 25f);
        assertEquals(narrow[2], wide[2], 0.001f);
        assertEquals(57.5f, wide[0], 0.001f);
        float[] left = BadgeGeometry.place(BadgeGeometry.Position.BOTTOM_LEFT, 0f, 0f, 100f, 100f, 45f, 25f);
        assertArrayEquals(new float[] {-2.5f, 77.5f, 42.5f, 102.5f}, left, 0.001f);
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
    void theBadgeStandsATenthOfItsHeightPastTheChosenCornersEdges() {
        // a badge 25 high: 2.5 past each edge of the corner
        assertArrayEquals(new float[] {77.5f, 7.5f, 102.5f, 32.5f},
                BadgeGeometry.place(BadgeGeometry.Position.TOP_RIGHT, 0f, 10f, 100f, 110f, 25f, 25f), 0.001f);
        assertArrayEquals(new float[] {-2.5f, 7.5f, 22.5f, 32.5f},
                BadgeGeometry.place(BadgeGeometry.Position.TOP_LEFT, 0f, 10f, 100f, 110f, 25f, 25f), 0.001f);
        assertArrayEquals(new float[] {-2.5f, 87.5f, 22.5f, 112.5f},
                BadgeGeometry.place(BadgeGeometry.Position.BOTTOM_LEFT, 0f, 10f, 100f, 110f, 25f, 25f), 0.001f);
        assertArrayEquals(new float[] {60.5f, 87.5f, 102.5f, 112.5f},
                BadgeGeometry.place(BadgeGeometry.Position.BOTTOM_RIGHT, 0f, 10f, 100f, 110f, 42f, 25f), 0.001f);
    }

    @Test
    void aBadgeLargerThanTheIconIsCutToIt() {
        assertArrayEquals(new float[] {-2f, -2f, 18f, 18f},
                BadgeGeometry.place(BadgeGeometry.Position.TOP_LEFT, 0f, 0f, 20f, 20f, 50f, 40f), 0.001f);
    }

    @Test
    void aBadgeWithRoomKeepsItsPlacePastTheIconsEdges() {
        float[] badge = BadgeGeometry.place(BadgeGeometry.Position.TOP_RIGHT, 0f, 10f, 100f, 110f, 25f, 25f);
        assertArrayEquals(badge, BadgeGeometry.within(badge, -10f, 0f, 120f, 130f), 0.001f);
    }

    @Test
    void aBadgeWithoutRoomMovesInsideAsLittleAsItTakes() {
        // the icon fills its view: the 2.5 past the top and the right would be cut off
        float[] badge = BadgeGeometry.place(BadgeGeometry.Position.TOP_RIGHT, 0f, 0f, 100f, 100f, 25f, 25f);
        assertArrayEquals(new float[] {75f, 0f, 100f, 25f}, BadgeGeometry.within(badge, 0f, 0f, 100f, 100f), 0.001f);
        // room past one edge only: it stays past that one
        assertArrayEquals(new float[] {77.5f, 0f, 102.5f, 25f},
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
    void thePreviewsMarginHoldsTheLargestBadge() {
        float icon = 168f;
        float margin = BadgeGeometry.maxOutside(icon);
        float h = BadgeGeometry.height(BadgeGeometry.MAX_PERCENT, icon);
        float[] badge = BadgeGeometry.place(BadgeGeometry.Position.TOP_LEFT, margin, margin, margin + icon,
                margin + icon, h, h);
        assertArrayEquals(badge, BadgeGeometry.within(badge, 0f, 0f, icon + 2 * margin, icon + 2 * margin), 0.001f);
        assertEquals(0f, badge[0], 0.001f);
    }
}
