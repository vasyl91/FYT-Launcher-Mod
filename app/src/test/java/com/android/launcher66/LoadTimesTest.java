package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LoadTimesTest {

    private long now = 1000L;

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
