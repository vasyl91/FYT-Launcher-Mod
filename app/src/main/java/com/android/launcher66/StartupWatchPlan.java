package com.android.launcher66;

/**
 * The rules of the start's watch (StartupWatch): when the main thread counts as stalled, when that is reported,
 * when the whole process counts as paused and when the watch ends.
 *
 * <p>Why it exists: on the A55 (log of 2026-12-18) the main thread did not run for about 12 s right after the
 * user's first unlock ("Skipped 1395 frames"), so the wallpaper-only home could not draw and the screen stayed
 * black. Nothing in that log said where the thread was. LogcatWorker's own watcher runs only during a capture,
 * which starts with the full start, after that stall.
 *
 * <p>The rules:
 * <ul>
 *   <li>The watch ticks every {@link #TICK_MS}. A new ping is posted to the main thread only once the last one has
 *       run, so a thread that is only busy is not reported as stuck.</li>
 *   <li>The main thread is stalled once the ping has waited {@link #STALL_REPORT_MS}. The first report of a stall
 *       carries the whole stack; while it lasts it is reported again every {@link #STALL_REPEAT_MS} with the places
 *       seen; its end is reported once, with its length. A repeated report and the report of the end carry the
 *       latest sample's frames above the main looper ({@link #framesAboveLooper}): after the A55's unlock of
 *       2026-12-18 the places alone ("canonicalize0; transactNative") could not say which of several system calls
 *       the 13.7 s stall was in, nor where it ended.</li>
 *   <li>The whole process was paused (frozen by the system, or starved) when the watch's own sleep of
 *       {@link #TICK_MS} took {@link #PAUSE_MS} longer. The main thread did not run either then, so a stall the pause
 *       explains is not reported as one: its count starts again. A pause in which the uptime clock stood still
 *       too was the device asleep (the screen off at the lock screen): its count starts again too, but it is not
 *       reported, so that the nights before an unlock do not use up the lines.</li>
 *   <li>At most {@link #MAX_REPORTS} lines are written in a process's life.</li>
 *   <li>The watch ends {@link #END_AFTER_HOME_DRAWN_MS} after the full home screen's first frame, and at the latest
 *       {@link #MAX_WATCH_MS} after the start was unlocked: after the process started when the user had unlocked
 *       the device by then, otherwise after the user's first unlock. While the user's storage is locked it does
 *       not end, because the stall it is for comes right after the unlock, however long the lock screen waited.
 *       It is for the start, not for the life of the process.</li>
 * </ul>
 * Pure Java, so that it has a test. Not thread-safe: the watch's thread alone uses an instance.
 */
final class StartupWatchPlan {

    static final long TICK_MS = 250L;
    static final long STALL_REPORT_MS = 1000L;
    static final long STALL_REPEAT_MS = 3000L;
    static final long PAUSE_MS = 1000L;
    static final int MAX_REPORTS = 12;
    static final long END_AFTER_HOME_DRAWN_MS = 10_000L;
    static final long MAX_WATCH_MS = 120_000L;
    /** The most frames a repeated report and the report of a stall's end show. */
    static final int SHORT_STACK_FRAMES = 25;

    /** What one tick found out about the main thread. */
    enum Stall { NONE, FIRST_REPORT, REPEAT_REPORT, RECOVERED }

    /** When the main thread last ran a ping before the stall now going on; -1 without one. */
    private long stallSince = -1L;
    /** Whether the stall now going on has been reported (its end is reported only then). */
    private boolean stallReported;
    private long lastReportAt;
    private int reports;
    /** How long the stall that ended last lasted; -1 before one has ended. */
    private long endedStallMs = -1L;

    /**
     * One tick.
     *
     * @param now      the uptime clock now
     * @param lastPong the uptime clock when the main thread last ran a ping
     */
    Stall onTick(long now, long lastPong) {
        long waited = now - lastPong;
        if (waited >= STALL_REPORT_MS) {
            if (stallSince < 0L) {
                stallSince = lastPong;
                stallReported = false;
            }
            if (reports >= MAX_REPORTS) {
                return Stall.NONE;
            }
            if (!stallReported) {
                stallReported = true;
                reports++;
                lastReportAt = now;
                return Stall.FIRST_REPORT;
            }
            if (now - lastReportAt >= STALL_REPEAT_MS) {
                reports++;
                lastReportAt = now;
                return Stall.REPEAT_REPORT;
            }
            return Stall.NONE;
        }
        if (stallSince >= 0L) {
            boolean reported = stallReported;
            endedStallMs = lastPong - stallSince;
            stallSince = -1L;
            stallReported = false;
            if (reported && reports < MAX_REPORTS) {
                reports++;
                return Stall.RECOVERED;
            }
        }
        return Stall.NONE;
    }

    /**
     * How many of a stalled main thread's top frames a repeated report and the report of a stall's end show: those
     * above the main looper's frames, which are the code the stalled message runs, at most
     * {@link #SHORT_STACK_FRAMES}. The looper's frames and those under them are the same in every report. Without a
     * looper's frame, the top {@link #SHORT_STACK_FRAMES}.
     */
    static int framesAboveLooper(StackTraceElement[] stack) {
        if (stack == null) {
            return 0;
        }
        int shown = Math.min(stack.length, SHORT_STACK_FRAMES);
        for (int i = 0; i < shown; i++) {
            if ("android.os.Looper".equals(stack[i].getClassName())) {
                return i;
            }
        }
        return shown;
    }

    /** Whether the main thread's stack is worth a sample now: the ping is late, a stall may be starting. */
    static boolean sampleStack(long now, long lastPong) {
        return now - lastPong >= 2 * TICK_MS;
    }

    /** When the stall now going on began (the uptime clock); -1 without one. */
    long stallSince() {
        return stallSince;
    }

    /** How long the stall that ended last lasted (from its last ping to the one that ran); -1 before one ended. */
    long endedStallMs() {
        return endedStallMs;
    }

    /** Whether the watch's own sleep of TICK_MS, which took sleptMs, shows that the whole process did not run. */
    static boolean processPaused(long sleptMs) {
        return sleptMs - TICK_MS >= PAUSE_MS;
    }

    /** Whether a pause was the device asleep: the uptime clock, which stops in deep sleep, stood still too. */
    static boolean deviceAsleep(long elapsedSleptMs, long uptimeSleptMs) {
        return elapsedSleptMs - uptimeSleptMs >= PAUSE_MS;
    }

    /**
     * A pause of the whole process was found: the stall count starts again (the main thread could not run either).
     * Returns whether to report it: a frozen or starved process is, if lines are left; the device asleep is not.
     */
    boolean onProcessPaused(boolean deviceAsleep) {
        stallSince = -1L;
        stallReported = false;
        if (deviceAsleep || reports >= MAX_REPORTS) {
            return false;
        }
        reports++;
        return true;
    }

    /** Whether no more lines may be written. */
    boolean limitReached() {
        return reports >= MAX_REPORTS;
    }

    /**
     * Whether the watch ends.
     *
     * @param locked           whether the user's storage is still locked (before the first unlock)
     * @param sinceUnlockedMs  time since the start was unlocked: since the process started, or since the first
     *                         unlock when the process started before it; not used while locked
     * @param sinceHomeDrawnMs time since the full home screen's first frame; negative before it
     */
    static boolean ends(boolean locked, long sinceUnlockedMs, long sinceHomeDrawnMs) {
        if (sinceHomeDrawnMs >= END_AFTER_HOME_DRAWN_MS) {
            return true;
        }
        return !locked && sinceUnlockedMs >= MAX_WATCH_MS;
    }
}
