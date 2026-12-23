package com.android.launcher66;

import static com.android.launcher66.HomeReturnRule.Step.MOVE;
import static com.android.launcher66.HomeReturnRule.Step.OVER;
import static com.android.launcher66.HomeReturnRule.Step.WAIT;

import org.junit.jupiter.api.Test;

/** Home from the settings: every build of the pages is moved once, and then the pages are the user's again. */
class HomeReturnRuleTest {

    private final HomeReturnRule rule = new HomeReturnRule(1_000L);
    private final Object before = new Object();
    private final Object rebuilt = new Object();

    @Test void nothingChangedInTheSettings() {
        assertEquals(MOVE, rule.next(before, false, false, 1_200));
        assertEquals(WAIT, rule.next(before, false, false, 1_216));
        assertEquals(OVER, rule.next(before, false, false, 1_200 + HomeReturnRule.SETTLE_MS + 1));
    }

    @Test void theRebuiltPagesAreMovedAsWell() {
        assertEquals(MOVE, rule.next(before, true, false, 1_200));
        assertEquals("no pages while they are built", WAIT, rule.next(null, true, false, 1_400));
        assertEquals(MOVE, rule.next(rebuilt, true, false, 1_500));
        assertEquals(WAIT, rule.next(rebuilt, true, false, 5_000));
        assertEquals("the last items are bound", WAIT, rule.next(rebuilt, false, false, 5_100));
        assertEquals(OVER, rule.next(rebuilt, false, false, 5_000 + HomeReturnRule.SETTLE_MS + 1));
    }

    @Test void aTouchLeavesThePagesToTheUser() {
        assertEquals(MOVE, rule.next(before, true, false, 1_200));
        assertEquals(OVER, rule.next(before, true, true, 1_300));
    }

    @Test void thePageOfADeletedScreenIsNotWaitedForLong() {
        assertEquals(WAIT, rule.next(null, false, false, 1_200));
        assertEquals(OVER, rule.next(null, false, false, 1_200 + HomeReturnRule.SETTLE_MS + 1));
    }

    @Test void itEndsInAnyCase() {
        assertEquals(MOVE, rule.next(before, true, false, 1_200));
        assertEquals(OVER, rule.next(rebuilt, true, false, 1_001 + HomeReturnRule.LONGEST_MS));
    }

    private static void assertEquals(HomeReturnRule.Step expected, HomeReturnRule.Step is) {
        org.junit.jupiter.api.Assertions.assertEquals(expected, is);
    }

    private static void assertEquals(String what, HomeReturnRule.Step expected, HomeReturnRule.Step is) {
        org.junit.jupiter.api.Assertions.assertEquals(expected, is, what);
    }
}
