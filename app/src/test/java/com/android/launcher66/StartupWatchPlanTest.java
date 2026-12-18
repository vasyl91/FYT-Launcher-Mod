package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.StartupWatchPlan.Stall;

import org.junit.jupiter.api.Test;

class StartupWatchPlanTest {

    private static final long TICK = StartupWatchPlan.TICK_MS;

    @Test
    void aThreadThatAnswersInTimeIsNeverReported() {
        StartupWatchPlan plan = new StartupWatchPlan();
        for (long now = 0; now < 60_000; now += TICK) {
            assertEquals(Stall.NONE, plan.onTick(now, now - TICK + 1));
        }
        assertEquals(-1L, plan.stallSince());
    }

    @Test
    void aStallIsReportedOnceItLastsASecondThenRepeatedThenItsEndOnce() {
        StartupWatchPlan plan = new StartupWatchPlan();
        long lastPong = 10_000;
        // Late, but not yet a stall
        assertEquals(Stall.NONE, plan.onTick(lastPong + StartupWatchPlan.STALL_REPORT_MS - 1, lastPong));
        // A stall: the first report, with the stall's start
        long first = lastPong + StartupWatchPlan.STALL_REPORT_MS;
        assertEquals(Stall.FIRST_REPORT, plan.onTick(first, lastPong));
        assertEquals(lastPong, plan.stallSince());
        // Not again before the repeat time
        assertEquals(Stall.NONE, plan.onTick(first + StartupWatchPlan.STALL_REPEAT_MS - 1, lastPong));
        assertEquals(Stall.REPEAT_REPORT, plan.onTick(first + StartupWatchPlan.STALL_REPEAT_MS, lastPong));
        // The ping ran 12 s after the stall began: its end, with its length
        long pong = lastPong + 12_000;
        assertEquals(Stall.RECOVERED, plan.onTick(pong + 1, pong));
        assertEquals(12_000L, plan.endedStallMs());
        assertEquals(-1L, plan.stallSince());
        // And the thread answering again is not reported again
        assertEquals(Stall.NONE, plan.onTick(pong + TICK, pong + TICK - 1));
    }

    @Test
    void aShortWaitIsNotAStallAndItsEndIsNotReported() {
        StartupWatchPlan plan = new StartupWatchPlan();
        assertEquals(Stall.NONE, plan.onTick(900, 0));
        assertEquals(Stall.NONE, plan.onTick(1_000, 950));
        assertEquals(-1L, plan.endedStallMs());
    }

    @Test
    void theStackIsSampledOnceThePingIsLate() {
        assertFalse(StartupWatchPlan.sampleStack(1_000, 1_000 - TICK));
        assertFalse(StartupWatchPlan.sampleStack(1_000, 1_000 - 2 * TICK + 1));
        assertTrue(StartupWatchPlan.sampleStack(1_000, 1_000 - 2 * TICK));
    }

    @Test
    void aProcessLifeWritesAtMostTheLimit() {
        StartupWatchPlan plan = new StartupWatchPlan();
        int lines = 0;
        long now = 0;
        for (int stall = 0; stall < 100; stall++) {
            long lastPong = now;
            for (long t = now; t <= lastPong + 20_000; t += TICK) {
                if (plan.onTick(t, lastPong) != Stall.NONE) {
                    lines++;
                }
                now = t;
            }
            long pong = now;
            if (plan.onTick(pong + 1, pong) != Stall.NONE) {
                lines++;
            }
            now = pong + TICK;
        }
        assertEquals(StartupWatchPlan.MAX_REPORTS, lines);
        assertTrue(plan.limitReached());
        assertFalse(plan.onProcessPaused(false), "a pause is not reported past the limit either");
    }

    @Test
    void aSleepOfTheWholeProcessIsAPause() {
        assertFalse(StartupWatchPlan.processPaused(TICK));
        assertFalse(StartupWatchPlan.processPaused(TICK + StartupWatchPlan.PAUSE_MS - 1));
        assertTrue(StartupWatchPlan.processPaused(TICK + StartupWatchPlan.PAUSE_MS));
    }

    @Test
    void aPauseWithTheUptimeClockStoppedIsTheDeviceAsleep() {
        // 13 s on both clocks: the process did not run while the device was awake
        assertFalse(StartupWatchPlan.deviceAsleep(13_000, 13_000));
        // 13 s of real time, the uptime clock stood still: deep sleep
        assertTrue(StartupWatchPlan.deviceAsleep(13_000, TICK));
    }

    @Test
    void aPauseStartsTheStallCountAgainAndOnlyAFrozenProcessIsReported() {
        StartupWatchPlan plan = new StartupWatchPlan();
        assertEquals(Stall.FIRST_REPORT, plan.onTick(5_000, 0));
        assertTrue(plan.onProcessPaused(false), "a frozen process is reported");
        assertEquals(-1L, plan.stallSince(), "the pause explains the wait: no stall goes on");
        assertFalse(plan.onProcessPaused(true), "the device asleep is not reported");
        // A new stall after the pause is a new first report
        assertEquals(Stall.FIRST_REPORT, plan.onTick(20_000, 18_000));
    }

    @Test
    void theNightsAtTheLockScreenUseUpNoLines() {
        StartupWatchPlan plan = new StartupWatchPlan();
        for (int i = 0; i < 1_000; i++) {
            assertFalse(plan.onProcessPaused(true));
        }
        assertFalse(plan.limitReached());
    }

    @Test
    void theWatchEndsAfterTheHomeDrewOrTheLimitAfterTheUnlock() {
        assertFalse(StartupWatchPlan.ends(false, 5_000, -1));
        assertFalse(StartupWatchPlan.ends(false, 5_000, StartupWatchPlan.END_AFTER_HOME_DRAWN_MS - 1));
        assertTrue(StartupWatchPlan.ends(false, 5_000, StartupWatchPlan.END_AFTER_HOME_DRAWN_MS));
        assertTrue(StartupWatchPlan.ends(false, StartupWatchPlan.MAX_WATCH_MS, -1));
    }

    @Test
    void whileTheStorageIsLockedTheWatchWaitsForTheUnlock() {
        // The stall it is for comes right after the unlock, however long the lock screen waited
        assertFalse(StartupWatchPlan.ends(true, StartupWatchPlan.MAX_WATCH_MS * 100, -1));
    }
}
