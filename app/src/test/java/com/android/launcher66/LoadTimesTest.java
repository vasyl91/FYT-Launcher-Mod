package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LoadTimesTest {

    private long now = 1000L;

    @Test
    void cpuTimeIsReportedSeparatelyFromElapsedTime() {
        LoadTimes times = new LoadTimes(() -> now);
        IconLookupTimes lookup = new IconLookupTimes();
        lookup.shortcutRenderCpu = 12;
        lookup.report(times, "shortcut");
        now += 45;
        times.mark("rows");
        org.junit.jupiter.api.Assertions.assertTrue(times.summary().contains("shortcutRenderCpu 12,"));
        org.junit.jupiter.api.Assertions.assertTrue(times.summary().endsWith("rows 45"));
    }

    @Test
    void lookupDetailsKeepTheTotalStepIntactAndRoundOnlyAfterSumming() {
        LoadTimes times = new LoadTimes(() -> now);
        IconLookupTimes trace = new IconLookupTimes();
        trace.disk = 3_900_000;
        trace.entryWait = 1_100_000;
        trace.decode = 750_000 + 900_000;
        trace.decoded = 2;
        trace.report(times, "icon");
        now += 10;
        times.mark("icons");
        assertEquals("iconMemoryLock 0, iconDisk 3, iconDiskLock 0, iconPngWait 1, "
                + "iconPngDecode 1, iconPngCount 2, iconReuse 0, icons 10", times.summary());
    }

    @Test
    void aStepTakesTheTimeSinceTheStepBefore() {
        LoadTimes times = new LoadTimes(() -> now);
        now += 120;
        times.mark("favorites");
        now += 40;
        times.mark("query");
        assertEquals("favorites 120, query 40", times.summary());
    }

    @Test
    void aSumAddsUpItsPartsAndMovesNoStep() {
        LoadTimes times = new LoadTimes(() -> now);
        for (int row = 0; row < 3; row++) {
            long start = times.now();
            now += 100;
            times.add("verdict", start);
            now += 10;
        }
        times.mark("rows");
        assertEquals("verdict 300, rows 330", times.summary());
    }

    @Test
    void aStepThatComesAgainAddsToItsTime() {
        LoadTimes times = new LoadTimes(() -> now);
        now += 5;
        times.mark("wait");
        now += 7;
        times.mark("query");
        now += 3;
        times.mark("wait");
        times.put("idle", 250);
        assertEquals("wait 8, query 7, idle 250", times.summary());
    }

    @Test
    void nothingMeasuredSaysNothing() {
        assertEquals("", new LoadTimes(() -> now).summary());
    }
}
