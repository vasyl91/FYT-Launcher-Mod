package com.android.launcher66;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.os.SystemClock;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowLog;

/**
 * The start's watch as the application starts it. A test process has no start time from Android's zygote, so the
 * watch must not start there: its thread would post its pings into every Robolectric test's main looper. Given a
 * start time it runs, logs, and stop() ends its thread.
 */
@RunWith(RobolectricTestRunner.class)
public class StartupWatchTest {

    @Test
    public void aProcessWithoutAStartTimeHasNoWatch() {
        // What keeps the watch out of every other test that makes the application
        assertTrue(android.os.Process.getStartElapsedRealtime() <= 0L);
        StartupWatch.start(RuntimeEnvironment.getApplication());
        assertFalse(StartupWatch.isRunning());
    }

    @Test
    public void givenAStartTimeTheWatchRunsLogsAndStops() throws InterruptedException {
        ShadowLog.clear();
        StartupWatch.start(RuntimeEnvironment.getApplication(), Math.max(1L, SystemClock.elapsedRealtime() - 5_000L));
        try {
            assertTrue("the watch's thread runs", StartupWatch.isRunning());
            assertTrue("the watch says it runs", waitFor(() -> ShadowLog.getLogsForTag("StartupWatch").stream()
                    .anyMatch(log -> log.msg.startsWith("The start's watch runs from"))));
        } finally {
            StartupWatch.stop();
        }
        assertTrue("stop() ends the thread", waitFor(() -> !StartupWatch.isRunning()));
        // And no second watch starts in the process
        StartupWatch.start(RuntimeEnvironment.getApplication(), Math.max(1L, SystemClock.elapsedRealtime() - 5_000L));
        assertFalse(StartupWatch.isRunning());
    }

    private interface Condition {
        boolean holds();
    }

    private static boolean waitFor(Condition condition) throws InterruptedException {
        long deadline = System.nanoTime() + 5_000_000_000L;
        while (System.nanoTime() < deadline) {
            if (condition.holds()) {
                return true;
            }
            Thread.sleep(20);
        }
        return condition.holds();
    }
}
