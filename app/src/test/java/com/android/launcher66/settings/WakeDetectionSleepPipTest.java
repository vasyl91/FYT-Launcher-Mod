package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WakeDetectionSleepPipTest {

    @Test
    void pipWorkIsSkippedInTheFirstSecondsAfterTheSleepSignal() {
        assertTrue(WakeDetection.skipPipForSleep(true, 0L));
        assertTrue(WakeDetection.skipPipForSleep(true, 7_800L));      // onPause came 7.8 s after ACC off
        assertTrue(WakeDetection.skipPipForSleep(true, 29_999L));
    }

    @Test
    void aMissedWakeCannotKeepPipAwayForGood() {
        assertFalse(WakeDetection.skipPipForSleep(true, 30_000L));
        assertFalse(WakeDetection.skipPipForSleep(true, 10L * 60_000L));
    }

    @Test
    void awakeNothingIsSkipped() {
        assertFalse(WakeDetection.skipPipForSleep(false, 0L));
        assertFalse(WakeDetection.skipPipForSleep(false, 5_000L));
    }

    @Test
    void homeMayBeTheUnitsAroundItsSleep() {
        assertTrue(WakeDetection.ownHomePress(true, 1_000L, true, 500_000L), "com.syu.ms after the sleep signal");
        assertTrue(WakeDetection.ownHomePress(true, 3_600_000L, false, -1L), "asleep, and nobody touched it");
        assertFalse(WakeDetection.ownHomePress(true, 3_600_000L, true, -1L), "a wake was missed, the user is there");
        assertTrue(WakeDetection.ownHomePress(false, 0L, true, 0L));
        assertTrue(WakeDetection.ownHomePress(false, 0L, true, 16_000L), "the last pause of the 7870's wake");
        assertFalse(WakeDetection.ownHomePress(false, 0L, false, 20_000L));
        assertFalse(WakeDetection.ownHomePress(false, 0L, false, -1L), "never asleep in this process");
    }
}
