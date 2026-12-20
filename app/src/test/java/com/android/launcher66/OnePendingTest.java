package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.jupiter.api.Test;

class OnePendingTest {

    @Test
    void requestsWhileARunWaitsAreCoveredByIt() {
        OnePending pending = new OnePending();
        assertTrue(pending.request(), "the first request queues a run");
        assertFalse(pending.request(), "the run waiting reads the newest state");
        assertFalse(pending.request());
    }

    @Test
    void aRequestAfterTheRunHasStartedGetsARunOfItsOwn() {
        OnePending pending = new OnePending();
        assertTrue(pending.request());
        pending.starting();
        assertTrue(pending.request(), "a change during the run is not missed");
        assertFalse(pending.request());
    }

    /**
     * The A55's restart log of 2026-12-19 19:37: the main thread waited 2.4 s in getInstalledProviders(), called from
     * onProvidersChanged(). The list is made on the loader's thread, as PackageUpdatedTask makes it.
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
        int worker = body.indexOf("LauncherModel.runOnWorkerThread(");
        int sort = body.indexOf("getSortedWidgetsAndShortcuts(");
        assertTrue(worker >= 0 && sort > worker, body);
        assertTrue(body.contains("mProvidersPending.request()"), body);
        assertTrue(body.contains("mProvidersPending.starting()"), body);
    }
}
