package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WidgetBootRefreshTest {

    @Test
    void onlyAProcessStartedAtABootRefreshesItsWidgets() {
        assertTrue(WidgetBootRefresh.schedule(true, false));
        assertFalse(WidgetBootRefresh.schedule(false, false), "a launcher started again later");
    }

    @Test
    void theRefreshIsScheduledOncePerProcess() {
        assertFalse(WidgetBootRefresh.schedule(true, true));
    }

    @Test
    void everyBoundWidgetIsAskedOnce() {
        assertArrayEquals(new int[] {85, 86, 67, 68, 83}, WidgetBootRefresh.idsToAsk(new int[] {85, 86, 67, 68, 83}));
        assertArrayEquals(new int[] {85, 86}, WidgetBootRefresh.idsToAsk(new int[] {85, 86, 85}));
    }

    @Test
    void idsThatAreNotValidAreLeftOut() {
        assertArrayEquals(new int[] {7}, WidgetBootRefresh.idsToAsk(new int[] {0, -1, 7}));
        assertArrayEquals(new int[0], WidgetBootRefresh.idsToAsk(null));
    }

    @Test
    void theAppsHaveTimeToStartFirst() {
        assertTrue(WidgetBootRefresh.DELAY_MS >= 10_000L);
    }
}
