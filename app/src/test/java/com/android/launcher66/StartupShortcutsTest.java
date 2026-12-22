package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.os.Handler;
import android.os.Looper;

import com.syu.util.WindowHostVdClient;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class,
        shadows = {LauncherStrictMode.Screens.class, StartupShortcutsTest.Host.class})
public class StartupShortcutsTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Implements(value = WindowHostVdClient.class, isInAndroidSdk = false)
    public static class Host {
        static boolean waiting;
        static WindowHostVdClient.Listener listener;
        @Implementation protected static boolean panesAwaitHost() { return waiting; }
        @Implementation protected static void addListener(WindowHostVdClient.Listener l) { listener = l; }
        @Implementation protected static void removeListener(WindowHostVdClient.Listener l) {
            if (listener == l) listener = null;
        }
    }

    private final List<String> events = new ArrayList<>();
    private boolean success = true;
    private final StartupShortcuts gate = new StartupShortcuts(new Handler(Looper.getMainLooper()), () -> {
        events.add("stats");
        return success;
    });

    private static void advance(long ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    @Test public void splashWaitsForShortcutsButHostCanReleaseItEarlyAndOnlyOnce() {
        gate.scheduleSplash(() -> events.add("normal"));
        gate.pending(true);
        advance(1000);
        assertTrue(events.isEmpty());
        gate.pending(false);
        assertEquals(List.of("normal"), events);
        gate.pending(true);
        gate.scheduleSplash(() -> events.add("early"));
        gate.releaseSplash();
        assertEquals(List.of("normal", "early"), events);
        gate.pending(false);
        advance(StartupShortcuts.SPLASH_BACKSTOP_MS);
        assertEquals(2, events.size());
    }

    @Test public void splashHasADeadlineAndDoesNotOutliveTheLauncher() {
        gate.scheduleSplash(() -> events.add("deadline"));
        advance(StartupShortcuts.SPLASH_BACKSTOP_MS + 1);
        assertEquals(List.of("deadline"), events);
        gate.scheduleSplash(() -> fail("stopped"));
        gate.stop();
        gate.releaseSplash();
        advance(StartupShortcuts.SPLASH_BACKSTOP_MS + 1);
    }

    @Test public void delayedHostAndStatsWaitOnlyUntilLastShortcutWithNoDuplicateFallback() {
        Host.waiting = true;
        assertFalse(gate.deferPanes(() -> fail("no batches")));
        gate.scheduleStats(true);
        gate.pending(true);
        gate.scheduleStats(false);
        gate.scheduleStats(false);
        assertTrue(gate.deferPanes(() -> events.add("old")));
        assertTrue(gate.deferPanes(() -> events.add("panes")));
        advance(1200);
        assertTrue(events.isEmpty());
        gate.pending(false);
        assertTrue(events.isEmpty());
        advance(0);
        assertEquals(List.of("panes", "stats"), events);
        assertNull(Host.listener);
        advance(8500);
        assertEquals(2, events.size());
    }

    @Test public void hostAttachmentUnblocksPanesBeforeShortcutsButStatsStillWait() {
        Host.waiting = true;
        gate.pending(true);
        gate.scheduleStats(false);
        assertTrue(gate.deferPanes(() -> events.add("panes")));
        advance(1010);
        Host.waiting = false;
        Host.listener.onHostChanged(true);
        advance(0);
        assertNull(Host.listener);
        assertEquals(List.of("panes"), events);
        assertFalse(gate.deferPanes(() -> fail("host available")));
        gate.pending(false);
        advance(0);
        assertEquals(List.of("panes", "stats"), events);
    }

    @Test public void abandonedBindHasATimeLimitAndDestroyedActivityCannotStartWindows() {
        Host.waiting = true;
        gate.pending(true);
        gate.scheduleStats(false);
        assertTrue(gate.deferPanes(() -> events.add("panes")));
        advance(StartupShortcuts.BACKSTOP_MS + 1);
        assertEquals(List.of("panes", "stats"), events);
        gate.pending(true);
        gate.scheduleStats(false);
        gate.scheduleStats(true);
        assertTrue(gate.deferPanes(() -> events.add("destroyed")));
        gate.stop();
        assertNull(Host.listener);
        advance(9000);
        assertEquals(2, events.size());
    }

    @Test public void destructionAfterReleaseStillCancelsPostedWork() {
        Host.waiting = true;
        gate.pending(true);
        assertTrue(gate.deferPanes(() -> events.add("panes")));
        gate.scheduleStats(false);
        advance(1200);
        gate.pending(false);
        gate.stop();
        advance(3000);
        assertTrue(events.isEmpty());
    }

    @Test public void failedPageStartLeavesOneFallbackAndNoBatchAddsNoDelay() {
        success = false;
        gate.scheduleStats(true);
        gate.scheduleStats(true);
        gate.scheduleStats(false);
        advance(999);
        assertTrue(events.isEmpty());
        advance(1);
        assertEquals(List.of("stats"), events);
        success = true;
        advance(8100);
        assertEquals(List.of("stats", "stats"), events);
    }
}
