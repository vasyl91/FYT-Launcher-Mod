package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * The owner, 2026-12-03: a floating button's bottom edge may lie on the screen's bottom edge, or on the top edge of a
 * visible system bar there. On the 7862 a button stopped above the bottom (no bar seen there); on the A55 it went onto the
 * visible bar.
 */
class FabBoundsTest {

    private static final int FAB = 120;

    @Test
    void withoutAVisibleBarAButtonReachesTheScreensBottomEdge() {
        // The 7862: 2000 x 1200, a status bar of 40, no navigation bar to be seen
        FabBounds area = FabBounds.of(2000, 1200, 40, 0, 0, 0);
        assertEquals(1200 - FAB, area.clampY(5000, FAB), "its bottom edge on the screen's");
        assertEquals(2000 - FAB, area.clampX(5000, FAB), "its right edge on the screen's");
        assertEquals(0, area.clampX(-50, FAB));
        assertEquals(40, area.clampY(0, FAB), "below the status bar");
        assertEquals(1160, area.height());
    }

    @Test
    void aVisibleBarAtTheBottomStopsTheButtonOnItsTopEdge() {
        // The A55 in portrait: 1080 x 2340, a navigation bar of 132 px at the bottom
        FabBounds area = FabBounds.of(1080, 2340, 110, 0, 0, 132);
        assertEquals(2340 - 132 - FAB, area.clampY(5000, FAB));
        assertEquals(1080 - FAB, area.clampX(5000, FAB));
        assertEquals(1000, area.clampY(1000, FAB), "a place inside stays");
    }

    @Test
    void aVisibleBarAtASideStopsTheButtonOnItsInnerEdge() {
        // The A55 in landscape with buttons: the bar on the right; then on the left
        FabBounds right = FabBounds.of(2340, 1080, 110, 0, 132, 0);
        assertEquals(2340 - 132 - FAB, right.clampX(5000, FAB));
        assertEquals(1080 - FAB, right.clampY(5000, FAB), "nothing at the bottom");
        FabBounds left = FabBounds.of(2340, 1080, 110, 132, 0, 0);
        assertEquals(132, left.clampX(0, FAB));
        assertEquals(2340 - FAB, left.clampX(5000, FAB));
    }

    @Test
    void aButtonLargerThanTheAreaLiesAtItsLeftAndTop() {
        FabBounds area = FabBounds.of(100, 100, 40, 10, 0, 20);
        assertEquals(10, area.clampX(500, FAB));
        assertEquals(40, area.clampY(500, FAB));
        FabBounds nothing = FabBounds.of(0, 0, 40, 0, 0, 0);
        assertEquals(0, nothing.height());
        assertEquals(0, nothing.clampY(30, FAB));
    }
}
