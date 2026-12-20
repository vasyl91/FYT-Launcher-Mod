package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BarIconBatchTest {
    private final BarIconBatch batch = new BarIconBatch();
    private final BarIconBatch.Icon first = new BarIconBatch.Icon("maps", "Map");
    private final BarIconBatch.Icon other = new BarIconBatch.Icon("maps", "Route");

    @Test void bothBarsShareAnIconEvenWhileTheWorkerIsLoadingIt() {
        assertTrue(batch.request(first, true));
        assertEquals(first, batch.next());
        assertFalse(batch.request(new BarIconBatch.Icon("maps", "Map"), false));
        assertFalse(batch.request(other, false));
        assertFalse(batch.request(first, true));
        assertEquals(other, batch.next());
        assertNull(batch.next());
        assertEquals(new BarIconBatch.Refresh(true, true), batch.finish());
    }

    @Test void requestsDuringTheRowReadDelayTheRefreshWithoutRepeatingCompletedWork() {
        assertTrue(batch.request(first, true));
        assertEquals(first, batch.next());
        assertNull(batch.next());
        assertFalse(batch.request(other, true));
        assertNull(batch.finish());
        assertEquals(other, batch.next());
        assertNull(batch.next());
        assertEquals(new BarIconBatch.Refresh(false, true), batch.finish());
        assertTrue(batch.request(first, false));
        assertEquals(first, batch.next());
        assertEquals(new BarIconBatch.Refresh(true, false), batch.finish());
    }

    @Test void packageChangesRequireFreshResultsEvenForInFlightIcons() {
        assertTrue(batch.request(first, true));
        assertFalse(batch.request(other, false));
        assertEquals(first, batch.next());
        batch.invalidate();
        assertNull(batch.finish());
        assertEquals(first, batch.next());
        assertEquals(other, batch.next());
        assertNull(batch.next());
        assertEquals(new BarIconBatch.Refresh(true, true), batch.finish());
    }

    @Test void aFailedReadDoesNotBlockTheNextRequest() {
        assertTrue(batch.request(first, true));
        batch.reset();
        assertTrue(batch.request(first, false));
        assertEquals(first, batch.next());
        assertEquals(new BarIconBatch.Refresh(true, false), batch.finish());
    }
}
