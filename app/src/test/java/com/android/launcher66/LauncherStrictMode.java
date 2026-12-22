package com.android.launcher66;

import android.os.Build;
import android.os.Looper;
import android.os.StrictMode;
import android.os.strictmode.Violation;

import org.junit.rules.TestRule;
import org.junit.runner.Description;
import org.junit.runners.model.Statement;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowLog;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Run the entire Robolectric fixture under the launcher's production checks and fail on a report. */
public final class LauncherStrictMode implements TestRule {
    /** Supply one page to the unrelated startup preloader. An Android provider normally lives
     * for the whole process, whereas a collected sandbox can finalize it in another test. */
    @org.robolectric.annotation.Implements(value = WorkspaceScreensPreload.class, isInAndroidSdk = false)
    public static class Screens {
        @org.robolectric.annotation.Implementation
        protected static WorkspaceScreensPreload.Screens query(android.content.ContentResolver resolver) {
            return new WorkspaceScreensPreload.Screens(new long[] {0L}, true);
        }
    }

    final List<Violation> reports = new CopyOnWriteArrayList<>();

    @Override public Statement apply(Statement test, Description description) {
        return new Statement() {
            @Override public void evaluate() throws Throwable {
                // Each Robolectric sandbox boots an Application on a reused main thread. Deliver
                // its queued startup reports to the policy that was active before this fixture.
                Shadows.shadowOf(Looper.getMainLooper()).idle();
                StrictMode.ThreadPolicy thread = StrictMode.getThreadPolicy();
                StrictMode.VmPolicy vm = StrictMode.getVmPolicy();
                try {
                    StrictMode.VmPolicy.Builder vmChecks = new StrictMode.VmPolicy.Builder()
                            .detectLeakedSqlLiteObjects().detectLeakedClosableObjects();
                    StrictMode.ThreadPolicy.Builder threadChecks = new StrictMode.ThreadPolicy.Builder()
                            .detectDiskReads().detectDiskWrites().detectNetwork();
                    int logged = 0;
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        vmChecks.penaltyListener(Runnable::run, reports::add);
                        threadChecks.penaltyListener(Runnable::run, reports::add);
                    } else {
                        // Android 8 has no penaltyListener. Inspect its log after the Looper turn.
                        logged = ShadowLog.getLogsForTag("StrictMode").size();
                        vmChecks.penaltyLog();
                        threadChecks.penaltyLog();
                    }
                    StrictMode.setVmPolicy(vmChecks.build());
                    StrictMode.setThreadPolicy(threadChecks.build());
                    test.evaluate();
                    // Android delivers thread violations at the end of the current Looper turn.
                    Shadows.shadowOf(Looper.getMainLooper()).idle();
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                        List<ShadowLog.LogItem> log = ShadowLog.getLogsForTag("StrictMode");
                        if (log.size() > logged) {
                            throw new AssertionError(description + " StrictMode " + log.subList(logged, log.size()));
                        }
                    }
                    if (!reports.isEmpty()) {
                        AssertionError error = new AssertionError(description + " StrictMode " + reports);
                        for (Violation report : reports) error.addSuppressed(report);
                        throw error;
                    }
                } finally {
                    StrictMode.setThreadPolicy(thread);
                    StrictMode.setVmPolicy(vm);
                }
            }
        };
    }
}
