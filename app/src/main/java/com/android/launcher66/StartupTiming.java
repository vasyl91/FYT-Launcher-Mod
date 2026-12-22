package com.android.launcher66;

import android.os.SystemClock;
import android.os.Trace;
import android.util.Log;

/** All sections are synchronous. Log only coarse steps in a debug build. */
final class StartupTiming {
    private StartupTiming() {}

    static long duringShortcuts(Launcher launcher) {
        return BuildConfig.DEBUG && launcher != null && launcher.bindingStartupShortcuts()
                ? SystemClock.uptimeMillis() : -1;
    }

    static void reportDuringShortcuts(String step, long start) {
        reportDuringShortcuts(step, start, 0);
    }

    static void reportDuringShortcuts(String step, long start, int reused) {
        if (!BuildConfig.DEBUG || start < 0) return;
        long now = SystemClock.uptimeMillis();
        if (now > start || reused > 0) Log.d("Launcher.Startup", step + " " + (now - start)
                + " ms (uptime " + now + ")" + (reused == 0 ? "" : " reusedPages=" + reused));
    }

    static long begin(String name) {
        if (!BuildConfig.DEBUG) return 0;
        Trace.beginSection(name);
        return SystemClock.uptimeMillis();
    }

    static void end(String name, long start) {
        end(name, start, -1);
    }

    static long cpuMillis() {
        return BuildConfig.DEBUG ? SystemClock.currentThreadTimeMillis() : -1;
    }

    static void end(String name, long start, long cpuStart) {
        if (!BuildConfig.DEBUG) return;
        long now = SystemClock.uptimeMillis();
        long cpu = cpuStart < 0 ? -1 : cpuMillis() - cpuStart;
        Trace.endSection();
        Log.d("Launcher.Startup", name + " " + (now - start) + " ms (uptime " + now + ")"
                + (cpu < 0 ? "" : " cpuMs=" + cpu));
    }
}
