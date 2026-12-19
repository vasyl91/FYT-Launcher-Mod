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
    void everyWidgetShownIsAskedOnce() {
        int[] shown = {85, 86, 67, 68, 83};
        assertArrayEquals(shown, WidgetBootRefresh.idsToAsk(shown, new int[] {83, 67, 68, 85, 86}));
        assertArrayEquals(new int[] {85, 86}, WidgetBootRefresh.idsToAsk(new int[] {85, 86, 85}, new int[] {85, 86}));
    }

    @Test
    void idsThatAreNotValidAreLeftOut() {
        assertArrayEquals(new int[] {7}, WidgetBootRefresh.idsToAsk(new int[] {0, -1, 7}, new int[] {7}));
        assertArrayEquals(new int[0], WidgetBootRefresh.idsToAsk(null, new int[] {7}));
        assertArrayEquals(new int[0], WidgetBootRefresh.notOwned(null, new int[] {7}));
    }

    @Test
    void aWidgetAnotherHostOwnsIsNotAskedButNamed() {
        // The A55 on 2026-12-19: the host's own list was empty while the launcher showed five widgets
        int[] shown = {85, 86, 67, 68, 83};
        assertArrayEquals(new int[0], WidgetBootRefresh.idsToAsk(shown, new int[0]));
        assertArrayEquals(shown, WidgetBootRefresh.notOwned(shown, new int[0]));

        assertArrayEquals(new int[] {85, 83}, WidgetBootRefresh.idsToAsk(shown, new int[] {83, 85, 90}));
        assertArrayEquals(new int[] {86, 67, 68}, WidgetBootRefresh.notOwned(shown, new int[] {83, 85, 90}));
    }

    @Test
    void withoutTheHostsListEveryWidgetShownIsAsked() {
        int[] shown = {85, 86};
        assertArrayEquals(shown, WidgetBootRefresh.idsToAsk(shown, null));
        assertArrayEquals(new int[0], WidgetBootRefresh.notOwned(shown, null), "nothing is named without the list");
    }

    @Test
    void theAppsHaveTimeToStartFirst() {
        assertTrue(WidgetBootRefresh.DELAY_MS >= 10_000L);
    }
}
