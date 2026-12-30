package com.android.launcher66;

import android.os.SystemClock;
import android.os.Trace;
import android.util.Log;

import com.android.launcher66.settings.LogcatWorker;

/** All sections are synchronous. Log only coarse steps in a debug build. */
final class StartupTiming {
    private StartupTiming() {}

    // Main thread only. The cold capture normally starts in the next Home,
    // so the wallpaper activity cannot yet enqueue its uptime in LogcatWorker.
    private static long handOffAt, unlockSeenAt, presentSeenAt, lastShownAt;
    private static String handOffReason;

    static void rememberHandOff(long at, long unlock, long present, long shown, String reason) {
        handOffAt = at;
        unlockSeenAt = unlock;
        presentSeenAt = present;
        lastShownAt = shown;
        handOffReason = reason;
    }

    static void reportHandOff() {
        if (handOffAt == 0) return;
        LogcatWorker.noteStartup("Workspace handoff", "at=" + handOffAt
                + " unlockSeenAt=" + unlockSeenAt + " presentSeenAt=" + presentSeenAt
                + " lastShownAt=" + lastShownAt + " reason=[" + handOffReason + "]");
        handOffAt = unlockSeenAt = presentSeenAt = lastShownAt = 0;
        handOffReason = null;
    }

    // One instance per cold home in debug. Count requests in the operation that
    // triggered them. Never inspect a stack or emit a log for every child.
    static final class Layout {
        static final int OTHER = 0, SHORTCUT = 1, FOLDER = 2, WIDGET = 3, CONFIG = 4;
        static final int BOTTOM_BAR = 5, LEFT_BAR = 6, FALLBACK = 7, FINAL_BATCH = 8;
        int source;
        static final int DRAWER = 9;
        final int[] requests = new int[DRAWER + 1];
        int grouped, absorbed, horizontal, vertical, measures, layouts;
        long providerReadMs, providerReadCpuMs;
        long firstExpiry = -1, expiryToMeasureMs = -1;
        long measureMs, layoutMs, traversalCpu;
        long toDraw, toDrawCpu, firstMeasureMs, firstLayoutMs;
        int firstMeasures, firstLayouts;
        long beforeDraw, beforeCpu, workspaceInflated, drawerInflated;
        // Cumulative offsets within setContentView, through the end of each
        // constructor. Includes XML and sibling views, unlike the ctor timers.
        long inflateAt, inflateCpu, throughWorkspace, throughWorkspaceCpu, throughDrawer, throughDrawerCpu;

        // Record only synchronous request sources. A traversal from a parent can
        // reach us without any Workspace.requestLayout() during the gap.
        static final class Batch {
            final int start;
            int shortcuts, folders;
            long shortcutsMs, shortcutsCpu, foldersMs, foldersCpu;
            boolean waiting, complete, alreadyRequested;
            int measures, layouts;
            long layoutMs, traversalCpu, gapCpu;
            final int[] requests = new int[DRAWER + 1];

            Batch(int start) { this.start = start; }
        }

        private final java.util.ArrayList<Batch> batches = new java.util.ArrayList<>();
        private Batch batch;
        private long viewStart, viewCpu, inflatedCpu, iconCpu, createdCpu;
        private long shortcutInflateCpu, shortcutIconCpu, folderInflateCpu, previewCpu;
        private long shortcutPlaceCpu, folderPlaceCpu;
        private int previews, previewIcons, shortcutsPlaced, foldersPlaced;

        void startBatch(int start) {
            if (batch != null && batch.waiting && start > 0) {
                batch.complete = true;
                batch.measures = measures - batch.measures;
                batch.layouts = layouts - batch.layouts;
                batch.layoutMs = measureMs + layoutMs - batch.layoutMs;
                batch.traversalCpu = traversalCpu - batch.traversalCpu;
                batch.gapCpu = cpuMillis() - batch.gapCpu;
            }
            batch = new Batch(start);
            batches.add(batch);
        }

        void startView() {
            viewStart = SystemClock.uptimeMillis();
            viewCpu = cpuMillis();
            inflatedCpu = iconCpu = 0;
        }

        // The inflate and closed-preview costs are subsets of view creation.
        // No per-child logging, new trace sections or timing of async icon delivery.
        void viewInflated() {
            inflatedCpu = cpuMillis() - viewCpu;
        }

        void iconApplied() {
            iconCpu = cpuMillis() - viewCpu - inflatedCpu;
        }

        void closedPreview(int icons, long cpu) {
            previews++;
            previewIcons += icons;
            previewCpu += cpu;
        }

        void endView(boolean folder) {
            long elapsed = SystemClock.uptimeMillis() - viewStart;
            createdCpu = cpuMillis();
            long cpu = createdCpu - viewCpu;
            if (folder) {
                batch.folders++;
                batch.foldersMs += elapsed;
                batch.foldersCpu += cpu;
                folderInflateCpu += inflatedCpu;
            } else {
                batch.shortcuts++;
                batch.shortcutsMs += elapsed;
                batch.shortcutsCpu += cpu;
                shortcutInflateCpu += inflatedCpu;
                shortcutIconCpu += iconCpu;
            }
        }

        // Validation and insertion after creation. An occupied cell or failed
        // insertion must not be attributed to the next successfully placed item.
        void placed(boolean folder) {
            long cpu = cpuMillis() - createdCpu;
            if (folder) {
                foldersPlaced++;
                folderPlaceCpu += cpu;
            } else {
                shortcutsPlaced++;
                shortcutPlaceCpu += cpu;
            }
        }

        void hiddenBatchFinished(boolean alreadyRequested) {
            batch.waiting = true;
            batch.alreadyRequested = alreadyRequested;
            batch.measures = measures;
            batch.layouts = layouts;
            batch.layoutMs = measureMs + layoutMs;
            batch.traversalCpu = traversalCpu;
            batch.gapCpu = cpuMillis();
        }

        // The slowest wait from the end of shortcuts or a widget to the next
        // widget. Count only Workspace work inside that gap, never binding itself.
        private int widgets, slowestBefore;
        private long waitStart = -1, waitCpu, waitTraversalMs, waitTraversalCpu;
        private long maxWait, maxWaitCpu, maxTraversalMs, maxTraversalCpu;

        void awaitWidget() {
            waitStart = SystemClock.uptimeMillis();
            waitCpu = cpuMillis();
            waitTraversalMs = measureMs + layoutMs;
            waitTraversalCpu = traversalCpu;
        }

        void startWidget() {
            widgets++;
            if (waitStart < 0) return;
            long gap = SystemClock.uptimeMillis() - waitStart;
            if (slowestBefore == 0 || gap > maxWait) {
                slowestBefore = widgets;
                maxWait = gap;
                maxWaitCpu = cpuMillis() - waitCpu;
                maxTraversalMs = measureMs + layoutMs - waitTraversalMs;
                maxTraversalCpu = traversalCpu - waitTraversalCpu;
            }
            waitStart = -1;
        }

        void request(boolean hidden) {
            requests[source]++;
            if (hidden) grouped++;
            else if (batch != null && batch.waiting) batch.requests[source]++;
        }

        void during(int operation, Runnable work) {
            int previous = source;
            source = operation;
            try {
                work.run();
            } finally {
                source = previous;
            }
        }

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
                    + " layoutMs=" + firstLayoutMs + " passes=" + firstMeasures + "/" + firstLayouts
                    + " inflateToWorkspaceMs=" + throughWorkspace + " inflateToWorkspaceCpuMs=" + throughWorkspaceCpu
                    + " inflateToDrawerMs=" + throughDrawer + " inflateToDrawerCpuMs=" + throughDrawerCpu);
        }

        void finish() {
            // Avoid formatting diagnostics in the gaps being measured.
            String firstGap = "";
            StringBuilder gaps = new StringBuilder();
            StringBuilder views = new StringBuilder();
            int shortcuts = 0, folders = 0;
            long shortcutCpu = 0, folderCpu = 0;
            long gapCpu = 0;
            for (Batch b : batches) {
                shortcuts += b.shortcuts;
                folders += b.folders;
                shortcutCpu += b.shortcutsCpu;
                folderCpu += b.foldersCpu;
                if (views.length() < 256) {
                    if (views.length() > 0) views.append(',');
                    views.append(b.start).append('/').append(b.shortcuts).append('/').append(b.shortcutsCpu)
                            .append('/').append(b.folders).append('/').append(b.foldersCpu);
                }
                if (b.complete) gapCpu += b.gapCpu;
                if (b.complete && gaps.length() < 256) {
                    if (gaps.length() > 0) gaps.append(',');
                    gaps.append(b.start).append('/').append(b.measures).append('/').append(b.layouts)
                            .append('/').append(b.layoutMs).append('/').append(b.traversalCpu);
                }
                if (b.start == 0 && b.complete && firstGap.isEmpty()) {
                    firstGap = " firstGapPasses=" + b.measures + "/" + b.layouts
                            + " firstGapLayoutMs=" + b.layoutMs + " firstGapOtherRequests=" + b.requests[OTHER];
                }
                Log.d("Launcher.Startup", "Home.shortcutViews start=" + b.start
                        + " shortcutMs=" + b.shortcutsMs + " shortcutCpuMs=" + b.shortcutsCpu
                        + " folderMs=" + b.foldersMs + " folderCpuMs=" + b.foldersCpu
                        + (b.complete ? " gapPasses=" + b.measures + "/" + b.layouts
                        + " gapLayoutMs=" + b.layoutMs + " alreadyRequested=" + b.alreadyRequested
                        + " bottom=" + b.requests[BOTTOM_BAR] + " left=" + b.requests[LEFT_BAR]
                        + " fallback=" + b.requests[FALLBACK] + " config=" + b.requests[CONFIG]
                        + " other=" + b.requests[OTHER] + " drawer=" + b.requests[DRAWER]
                        + " gapLayoutCpuMs=" + b.traversalCpu + " gapCpuMs=" + b.gapCpu : ""));
            }
            if (shortcuts + folders > 0) {
                LogcatWorker.noteStartup("Workspace views", "batches=" + batches.size()
                        + " shortcuts=" + shortcuts + " shortcutCreateCpuMs=" + shortcutCpu
                        + " shortcutInflateCpuMs=" + shortcutInflateCpu + " shortcutIconCpuMs=" + shortcutIconCpu
                        + " shortcutsPlaced=" + shortcutsPlaced + " shortcutPlaceCpuMs=" + shortcutPlaceCpu
                        + " folders=" + folders + " folderCreateCpuMs=" + folderCpu
                        + " folderInflateCpuMs=" + folderInflateCpu + " foldersPlaced=" + foldersPlaced
                        + " folderPlaceCpuMs=" + folderPlaceCpu + " previews=" + previews
                        + " previewIcons=" + previewIcons + " previewCpuMs=" + previewCpu
                        + " start/shortcuts/cpuMs/folders/cpuMs=[" + views + "]");
            }
            String details = " startupPath=base-20261228-234846 providerReadMs=" + providerReadMs
                    + " providerReadCpuMs=" + providerReadCpuMs + " gapsCpuMs=" + gapCpu;
            LogcatWorker.noteStartup("Workspace layout", "start/passes/layouts/ms/cpu=[" + gaps
                    + "] slowestBeforeWidget=" + slowestBefore
                    + " waitMs=" + maxWait + " cpuMs=" + maxWaitCpu + " layoutMs=" + maxTraversalMs
                    + " layoutCpuMs=" + maxTraversalCpu + " totalMs=" + (measureMs + layoutMs) + details);
            if (slowestBefore > 0) Log.d("Launcher.Startup", "Home.widgetGap before=" + slowestBefore
                    + " waitMs=" + maxWait + " cpuMs=" + maxWaitCpu
                    + " layoutMs=" + maxTraversalMs + " layoutCpuMs=" + maxTraversalCpu);
            Log.d("Launcher.Startup", "Home.layoutRequests shortcuts=" + requests[SHORTCUT]
                    + " folders=" + requests[FOLDER] + " widgets=" + requests[WIDGET]
                    + " configuration=" + requests[CONFIG] + " other=" + requests[OTHER]
                    + " horizontalBarRefresh=" + horizontal + " verticalBarRefresh=" + vertical
                    + " grouped=" + grouped + " absorbed=" + absorbed + " passes=" + measures + "/" + layouts
                    + " measureMs=" + measureMs + " layoutMs=" + layoutMs
                    + " bottom=" + requests[BOTTOM_BAR] + " left=" + requests[LEFT_BAR]
                    + " fallback=" + requests[FALLBACK] + " finalBatch=" + requests[FINAL_BATCH]
                    + " expiryToMeasureMs=" + expiryToMeasureMs
                    + firstGap + details);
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

    static long end(String name, long start, long cpuStart) {
        if (!BuildConfig.DEBUG) return -1;
        long now = SystemClock.uptimeMillis();
        long cpu = cpuStart < 0 ? -1 : cpuMillis() - cpuStart;
        Trace.endSection();
        Log.d("Launcher.Startup", name + " " + (now - start) + " ms (uptime " + now + ")"
                + (cpu < 0 ? "" : " cpuMs=" + cpu));
        return cpu;
    }
}
