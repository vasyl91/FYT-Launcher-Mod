package com.android.launcher66;

import android.os.SystemClock;
import android.os.Trace;
import android.util.Log;

/** All sections are synchronous. Log only coarse steps in a debug build. */
final class StartupTiming {
    private StartupTiming() {}

    // One instance per cold home in debug. Count requests in the operation that
    // triggered them. Never inspect a stack or emit a log for every child.
    static final class Layout {
        static final int OTHER = 0, SHORTCUT = 1, FOLDER = 2, WIDGET = 3, CONFIG = 4;
        int source;
        final int[] requests = new int[5];
        int grouped, absorbed, horizontal, vertical, measures, layouts;
        long measureMs, layoutMs;
        long toDraw, toDrawCpu, firstMeasureMs, firstLayoutMs;
        int firstMeasures, firstLayouts;
        long beforeDraw, beforeCpu, workspaceInflated, drawerInflated;

        void frame() {
            toDraw = SystemClock.uptimeMillis() - beforeDraw;
            toDrawCpu = cpuMillis() - beforeCpu;
            firstMeasureMs = measureMs;
            firstLayoutMs = layoutMs;
            firstMeasures = measures;
            firstLayouts = layouts;
        }

        void reportFrame() {
            Log.d("Launcher.Startup", "Home.preDraw elapsed=" + toDraw
                    + " cpuMs=" + toDrawCpu + " measureMs=" + firstMeasureMs
                    + " layoutMs=" + firstLayoutMs + " passes=" + firstMeasures + "/" + firstLayouts);
        }

        void finish() {
            Log.d("Launcher.Startup", "Home.layoutRequests shortcuts=" + requests[SHORTCUT]
                    + " folders=" + requests[FOLDER] + " widgets=" + requests[WIDGET]
                    + " configuration=" + requests[CONFIG] + " other=" + requests[OTHER]
                    + " horizontalBarRefresh=" + horizontal + " verticalBarRefresh=" + vertical
                    + " grouped=" + grouped + " absorbed=" + absorbed + " passes=" + measures + "/" + layouts
                    + " measureMs=" + measureMs + " layoutMs=" + layoutMs);
        }
    }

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
