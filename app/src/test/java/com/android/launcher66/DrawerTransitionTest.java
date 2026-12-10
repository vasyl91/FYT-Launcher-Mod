package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The rules of the app drawer's way in and out (DrawerTransition). */
class DrawerTransitionTest {

    @Test
    void theSwipeCloseIsEndedByForceHalfASecondAfterItsSlide() {
        assertEquals(100L + 260L + DrawerTransition.CLOSE_MARGIN_MS, DrawerTransition.closeDeadlineMs(100L, 260L));
        assertEquals(260L + DrawerTransition.CLOSE_MARGIN_MS, DrawerTransition.closeDeadlineMs(0L, 260L));
    }

    @Test
    void aNegativeTimeCountsAsNone() {
        assertEquals(DrawerTransition.CLOSE_MARGIN_MS, DrawerTransition.closeDeadlineMs(-5L, -1L));
    }
}
