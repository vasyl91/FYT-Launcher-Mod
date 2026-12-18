package com.android.launcher66;

import static com.android.launcher66.BarDate.Part.DATE;
import static com.android.launcher66.BarDate.Part.TIME;
import static com.android.launcher66.BarDate.Part.WEEKDAY;
import static org.junit.jupiter.api.Assertions.*;

import com.android.launcher66.BarDate.Part;
import com.android.launcher66.HomeWidgetLayout.Box;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

class HomeDateLayoutTest {
    private final HomeDateLayout layout = HomeDateLayout.decode(null);

    @Test void defaultsTouchAndOnlyActualIntersectionsTurnRed() {
        assertTrue(layout.valid(0, 0, 0));
        assertFalse(layout.valid(1, 1, 0));
        assertFalse(layout.valid(0, 0, 1));
        assertFalse(layout.overlaps(TIME));
        layout.place(DATE, new Box(6999, 0, 9000, 5000));
        assertTrue(layout.overlaps(TIME));
        assertTrue(layout.overlaps(DATE));
        assertFalse(layout.overlaps(WEEKDAY));
        assertFalse(layout.valid(0, 0, 0));
        layout.show(DATE, false);
        assertTrue(layout.valid(0, 0, 0));
        layout.show(WEEKDAY, false);
        layout.show(TIME, false);
        assertTrue(layout.shown(TIME));
        assertTrue(layout.gaps(8).isEmpty());
        layout.fit(8, 8, 8);
        assertEquals(new Box(800, 800, 9200, 9200), layout.box(TIME));
        assertEquals(layout.encode(), HomeDateLayout.decode(layout.encode()).encode());
    }

    @Test void onlyFacingSidesGetAMarginAndAnInterveningItemCutsItShort() {
        layout.place(TIME, new Box(0, 0, 2000, 9000));
        layout.place(DATE, new Box(7000, 1000, 10000, 10000));
        layout.place(WEEKDAY, new Box(3000, 3000, 5000, 6000));
        List<Box> gaps = layout.gaps(4);
        assertEquals(4, gaps.size());
        assertTrue(gaps.contains(new Box(4300, 1000, 4700, 3000)));
        assertTrue(gaps.contains(new Box(4300, 6000, 4700, 9000)));
        assertTrue(gaps.contains(new Box(2300, 3000, 2700, 6000)));
        assertTrue(gaps.contains(new Box(5800, 3000, 6200, 6000)));
        assertTrue(layout.valid(0, 0, 8));
        layout.place(WEEKDAY, new Box(2799, 3000, 5000, 6000));
        assertFalse(layout.valid(0, 0, 8));
        assertFalse(layout.overlaps(WEEKDAY));
    }

    @Test void fittingKeepsTheOriginalSplitAndFillsTheAvailableSpace() {
        layout.fit(5, 5, 6);
        assertEquals(new Box(500, 500, 6700, 9500), layout.box(TIME));
        assertEquals(new Box(7300, 500, 9500, 4700), layout.box(DATE));
        assertEquals(new Box(7300, 5300, 9500, 9500), layout.box(WEEKDAY));
        assertTrue(layout.valid(5, 5, 6));
    }

    @Test void everySelectionFitsEvenWithIdenticalOrSeverelyOverlappingItems() {
        Random random = new Random(87);
        for (int n = 0; n < 3000; n++) {
            for (Part part : Part.values()) {
                layout.show(part, true);
                layout.place(part, n == 0 ? new Box(0, 0, 10000, 10000) : new Box(
                        random.nextInt(5000), random.nextInt(5000),
                        5001 + random.nextInt(5000), 5001 + random.nextInt(5000)));
            }
            for (Part part : Part.values()) if ((n & (1 << part.ordinal())) != 0) layout.show(part, false);
            int outer = random.nextInt(9), vertical = random.nextInt(9), inner = random.nextInt(9);
            layout.fit(outer, vertical, inner);
            assertTrue(layout.valid(outer, vertical, inner), layout::encode);
            String first = layout.encode();
            layout.fit(outer, vertical, inner);
            assertEquals(first, layout.encode());
        }
    }

    @Test void badImportsCannotMakeAnEmptyWidgetOrSupplyArbitraryPatterns() {
        for (String invalid : List.of("0", "7,3", "7,0,0,0,0,0,0,5,5,0,0,1,1")) {
            assertEquals(layout.encode(), HomeDateLayout.decode(invalid).encode());
        }
        for (Part part : Part.values()) {
            assertTrue(CreatorKeys.contains(HomeDateLayout.key(part)));
            assertNotEquals(part.formatKey, HomeDateLayout.key(part));
            assertTrue(part.patterns.contains(HomeDateLayout.pattern(part, "bad pattern")));
        }
    }
}
