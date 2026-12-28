package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.jupiter.api.Test;

class OnePendingTest {

    @Test
    void coldTimerYieldsToPicturesAndTheLastChangeButNeverExtendsItsDeadline() {
        OnePending pending = new OnePending();
        assertEquals(0, pending.scheduledDelay(10, true));
        pending.coldStart(30_000);
        assertEquals(1000, pending.scheduledDelay(5000, true));
        pending.changedAt(5400);
        pending.changedAt(6600);
        assertEquals(1600, pending.scheduledDelay(7000, false));
        assertEquals(0, pending.scheduledDelay(8600, false));
        pending.changedAt(29_900);
        assertEquals(100, pending.scheduledDelay(29_900, true));
        assertEquals(0, pending.scheduledDelay(30_000, true));
    }

    @Test
    void openingThePickerBypassesColdDelayAndRetainsChangesDuringItsQuery() {
        OnePending pending = new OnePending();
        pending.coldStart(30_000);
        assertTrue(pending.scheduledDelay(5000, true) > 0);
        assertTrue(pending.start());
        pending.changedAt(5100);
        assertFalse(pending.request());
        assertEquals(0, pending.scheduledDelay(5200, true));
        assertTrue(pending.finish(true));
        assertEquals(1800, pending.scheduledDelay(5300, false));
        assertTrue(pending.start());
        assertFalse(pending.finish(true));
        assertEquals(0, pending.scheduledDelay(5500, true));
    }

    @Test
    void startupCoversThePackageAndProviderBurstUntilTheTimerOrPickerStartsIt() {
        OnePending pending = new OnePending();
        for (int i = 0; i < 17; i++) assertFalse(pending.request());
        assertTrue(pending.start());
        assertFalse(pending.start(), "an early picker and its timer share a query");
        assertFalse(pending.finish(true));
        assertFalse(pending.start(), "the backstop does not repeat a completed query");
        assertTrue(pending.request(), "the next change schedules a refresh");
        assertFalse(pending.request(), "the timer already covers this change");
        assertTrue(pending.start());
    }

    @Test
    void aRequestAfterTheRunHasStartedGetsARunOfItsOwn() {
        OnePending pending = new OnePending();
        assertFalse(pending.request(), "the initial timer is already waiting");
        assertTrue(pending.start());
        assertFalse(pending.request());
        assertFalse(pending.request());
        assertFalse(pending.start(), "no concurrent sorts");
        assertTrue(pending.finish(true), "one follow-up is needed");
        assertFalse(pending.request());
        assertTrue(pending.start());
        assertFalse(pending.finish(true));
    }

    @Test
    void anUnavailableWidgetServiceCanBeRetriedWithoutAnAutomaticLoop() {
        OnePending pending = new OnePending();
        assertTrue(pending.start());
        assertFalse(pending.finish(false));
        assertTrue(pending.start(), "the picker can retry");
        assertFalse(pending.finish(true));
        assertFalse(pending.start());
    }

    /**
     * The A55's restart log of 2026-12-19 19:37: the main thread waited 2.4 s in getInstalledProviders(), called from
     * onProvidersChanged(). All three triggers now share the picker's background query.
     */
    @Test
    void theWidgetListAfterAProvidersChangeIsNotMadeOnTheMainThread() throws Exception {
        Path file = Paths.get("src/main/java/com/android/launcher66/LauncherAppWidgetHost.java");
        // The checkout uses CRLF on Windows and LF on CI.
        String source = Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n");
        int start = source.indexOf("protected void onProvidersChanged()");
        assertTrue(start >= 0);
        int end = source.indexOf("\n    }\n", start);
        assertTrue(end > start, "Could not locate the end of onProvidersChanged()");
        String body = source.substring(start, end);
        assertTrue(body.contains("mLauncher.onWidgetListChanged()"), body);
        assertFalse(body.contains("getSortedWidgetsAndShortcuts("), body);
        String model = Files.readString(file.resolveSibling("LauncherModel.java"));
        assertTrue(model.contains("callbacks.onWidgetListChanged()"));
        assertFalse(model.contains("getSortedWidgetsAndShortcuts(context)"));
        String launcher = Files.readString(file.resolveSibling("Launcher.java"));
        int worker = launcher.indexOf("Thread widgetSort = new Thread(");
        int sort = launcher.indexOf("LauncherModel.getSortedWidgetsAndShortcuts(");
        assertTrue(worker >= 0 && sort > worker && sort < launcher.indexOf("widgetSort.start()", worker));
        assertTrue(launcher.contains("mWidgetList.request()"));
        assertTrue(launcher.contains("mWidgetList.start()"));
    }
}
