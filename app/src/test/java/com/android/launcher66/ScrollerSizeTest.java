package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ScrollerSizeTest {

    @Test
    void theA55KeepsItsSizes() {
        assertEquals(2.8125f, ScrollerSize.unit(1080, 2.8125f), 0.001f);
    }

    @Test
    void the7862GetsItAsThickAgainstItsScreenAsTheA55() {
        float unit = ScrollerSize.unit(1200, 1.5f);
        assertEquals(3.125f, unit, 0.001f);
        // the handle, 6 dp: the same share of the shorter side as on the A55
        assertEquals(6f * 2.8125f / 1080f, 6f * unit / 1200f, 0.0001f);
    }

    /**
     * The owner, 2026-12-03 (A55 and 7862): the scroller lay on the names of the icons. A list keeps its band free on both
     * sides: the handle's reach from the edge (11 dp of the scroller) and a gap of 4.
     */
    @Test
    void aListKeepsTheScrollersBandFreeOnBothSides() {
        assertEquals(15f, ScrollerSize.BAND, 0f);
        assertEquals(ScrollerSize.TRACK_INSET + ScrollerSize.HANDLE_WIDTH - ScrollerSize.TRACK / 2f,
                ScrollerSize.BAND - ScrollerSize.GAP, 0f);
        int a55 = ScrollerSize.bandPx(ScrollerSize.unit(1080, 2.8125f));
        assertEquals(42, a55);
        int car = ScrollerSize.bandPx(ScrollerSize.unit(1200, 1.5f));
        assertEquals(47, car);
        assertEquals(a55, ScrollerSize.sidePadding(0, 0, a55), "the band where the list had none");
        assertEquals(60, ScrollerSize.sidePadding(60, 10, a55), "a wider side of its own stays, on both sides");
        assertEquals(0, ScrollerSize.sidePadding(0, 0, -5));
    }

    @Test
    void neverThinnerThanItsDp() {
        assertEquals(3f, ScrollerSize.unit(1080, 3f), 0f);
        assertEquals(2f, ScrollerSize.unit(0, 2f), 0f);
        assertTrue(ScrollerSize.unit(1600, 2f) > 2f);
    }
}
