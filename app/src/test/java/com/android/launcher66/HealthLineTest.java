package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HealthLineTest {

    private static final long MB = 1024L * 1024L;

    @Test
    void theLineNamesEveryNumber() {
        assertEquals("Health: up 2 h 05 min, Java heap 45.5/512.0 MB, native heap 80.0 MB, threads 37,"
                        + " widget previews 3.2 MB, bar icons 24",
                HealthLine.format((2 * 60 + 5) * 60000L + 59000L, 45 * MB + MB / 2, 512 * MB, 80 * MB, 37,
                        3 * MB + MB / 5, 24));
    }

    @Test
    void withoutTheDrawerThereIsNoPreviewCache() {
        assertEquals("Health: up 12 min, Java heap 1.0/2.0 MB, native heap 0.0 MB, threads 1,"
                        + " widget previews none, bar icons 0",
                HealthLine.format(12 * 60000L, MB, 2 * MB, 0, 1, -1, 0));
    }

    @Test
    void theDurationHasHoursFromTheFirstHour() {
        assertEquals("0 min", HealthLine.duration(-5));
        assertEquals("59 min", HealthLine.duration(59 * 60000L + 59999L));
        assertEquals("1 h 00 min", HealthLine.duration(60 * 60000L));
        assertEquals("26 h 30 min", HealthLine.duration((26 * 60 + 30) * 60000L));
    }

    @Test
    void theIntervalIsHalfAnHour() {
        assertEquals(30 * 60 * 1000L, HealthLine.INTERVAL_MS);
    }
}
