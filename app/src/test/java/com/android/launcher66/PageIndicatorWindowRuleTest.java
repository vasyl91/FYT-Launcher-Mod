package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PageIndicatorWindowRuleTest {

    private static final int[] INDICATOR = {90, 600, 1190, 648};

    @Test
    void itIsThereOnTheHomeScreenAtItsFullSize() {
        assertTrue(PageIndicatorWindowRule.shown(true, false, true, true, false));
        assertFalse(PageIndicatorWindowRule.shown(true, false, false, true, false), "the overview, or on the way to it");
        assertFalse(PageIndicatorWindowRule.shown(true, false, true, false, false), "the pages are hidden");
        assertFalse(PageIndicatorWindowRule.shown(true, false, true, true, true), "the keyboard is shown");
    }

    @Test
    void theDrawerIsAboveIt() {
        assertTrue(PageIndicatorWindowRule.shown(false, true, true, true, false), "its picture slides over it");
        assertFalse(PageIndicatorWindowRule.shown(false, false, true, true, false),
                "the drawer is in, or slides without the picture: it is under the indicator's window");
    }

    @Test
    void aBarThatCameLaterCoversIt() {
        int[] bar = {0, 620, 1280, 720};
        assertTrue(PageIndicatorWindowRule.covers(true, true, false, true, bar, INDICATOR));
        assertFalse(PageIndicatorWindowRule.covers(false, true, false, true, bar, INDICATOR), "it came before");
        assertFalse(PageIndicatorWindowRule.covers(true, false, false, true, bar, INDICATOR), "a pane, in a lower layer");
        assertFalse(PageIndicatorWindowRule.covers(true, true, true, true, bar, INDICATOR), "the drawer's picture");
        assertFalse(PageIndicatorWindowRule.covers(true, true, false, false, bar, INDICATOR), "a bar built in advance");
    }

    @Test
    void aWindowBesideItIsLeftAlone() {
        assertFalse(PageIndicatorWindowRule.covers(true, true, false, true, new int[] {0, 648, 1280, 720}, INDICATOR));
        assertFalse(PageIndicatorWindowRule.covers(true, true, false, true, new int[] {0, 0, 90, 720}, INDICATOR),
                "the vertical bar in the margin of the elements");
    }
}
