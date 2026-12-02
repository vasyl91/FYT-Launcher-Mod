package com.fyt.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TextSizeSearchTest {

    // One line of text: 1.5 px per sp, as at density 1.5 with a line height of the size itself.
    private static final TextSizeSearch.Height ONE_LINE = sp -> (int) Math.ceil(sp * 1.5f);

    @Test
    void theLargestSizeThatFitsWithinAQuarterOfASp() {
        float size = TextSizeSearch.largest(8f, 100f, 8f, 60, ONE_LINE, 8f);
        assertTrue(ONE_LINE.at(size) <= 60, "fits: " + size);
        assertTrue(size > 40f - TextSizeSearch.STEP, "and is not much smaller: " + size);
    }

    @Test
    void aTextThatWrapsInANarrowWidthStaysSmall() {
        // Wider than 30 sp the word breaks into two lines: the height doubles.
        TextSizeSearch.Height narrow = sp -> (int) Math.ceil(sp * 1.5f) * (sp > 30f ? 2 : 1);
        float wide = TextSizeSearch.largest(8f, 100f, 8f, 60, ONE_LINE, 8f);
        float inNarrow = TextSizeSearch.largest(8f, 100f, 8f, 60, narrow, 8f);
        assertTrue(inNarrow <= 30f, "within the width: " + inNarrow);
        assertTrue(inNarrow < wide);
    }

    @Test
    void theFloorHoldsWhenNothingFits() {
        assertEquals(8f, TextSizeSearch.largest(1f, 100f, 4f, 3, ONE_LINE, 8f));
    }

    @Test
    void theStartSizeStaysWhileNoTriedSizeFits() {
        // Nothing above 10 sp fits, the range starts at 10: the start (12, capped by the end reached) is kept.
        TextSizeSearch.Height tall = sp -> 1000;
        float size = TextSizeSearch.largest(10f, 20f, 12f, 60, tall, 8f);
        assertTrue(size >= 8f && size <= 10f + TextSizeSearch.STEP, "" + size);
    }
}
