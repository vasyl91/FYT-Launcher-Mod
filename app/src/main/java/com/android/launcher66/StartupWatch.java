package com.android.launcher66;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.UserManager;
import android.util.Log;

import com.android.launcher66.settings.MainStallPlaces;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Watches the main thread from the process's start until shortly after the full home screen's first frame, and
 * logs where it stalls, when the whole process did not run and when the user's storage was unlocked. The rules
 * are StartupWatchPlan's.
 *
 * <p>It only logs: it reads no storage (it may start before the user's first unlock, see DirectBootPlan), it
 * posts nothing to the main thread but an empty ping, one at a time, and it never throws: any failure ends the
 * watch with one line. It starts in LauncherApplication.attachBaseContext(), before Android installs the
 * process's content providers, so their time counts too.
 */
public final class StartupWatch {

    private static final String TAG = "StartupWatch";
    /** Frames of the main thread's stack in the first report of a stall. */
    private static final int STACK_FRAMES = 40;

    private static Thread sThread;
    private static volatile boolean sStopped;
    /** The elapsed-realtime clock at the full home screen's first frame; negative before it. */
    private static volatile long sHomeDrawnAt = -1L;

    private StartupWatch() {
    }

    /**
     * Starts the watch, once per process. Without the process's start time (a process Android's zygote did not
     * start, such as a test's) there is nothing to measure against, and it does not start.
     */
    static void start(Context context) {
        long processStart;
        try {
            processStart = android.os.Process.getStartElapsedRealtime();
        } catch (Throwable e) {
            return;
        }
        start(context, processStart);
    }

    /** As start(Context), with the process's start time (the elapsed-realtime clock) given: a test gives one. */
    static synchronized void start(Context context, long processStart) {
        if (sThread != null || sStopped || processStart <= 0L) {
            return;
        }
        try {
            final UserManager users = (UserManager) context.getSystemService(Context.USER_SERVICE);
            Thread thread = new Thread(() -> run(users, processStart), "StartupWatch");
            thread.setDaemon(true);
            sThread = thread;
            thread.start();
        } catch (Throwable e) {
            Log.w(TAG, "The start's watch did not start: " + e);
        }
    }

    /** The full home screen drew its first frame: the watch ends a little later (StartupWatchPlan). */
    static void onHomeDrawn() {
        if (sHomeDrawnAt < 0L) {
            sHomeDrawnAt = SystemClock.elapsedRealtime();
        }
    }

    /** Ends the watch at its next tick, and no new one starts in this process. */
    static void stop() {
        sStopped = true;
    }

    /** Whether a watch's thread is running in this process. */
    static synchronized boolean isRunning() {
        return sThread != null && sThread.isAlive();
    }

    private static void run(UserManager users, long processStart) {
        try {
            watch(users, processStart);
        } catch (Throwable e) {
            Log.w(TAG, "The start's watch ended on an error: " + e);
        }
    }

    private static void watch(UserManager users, long processStart) throws InterruptedException {
        final Thread mainThread = Looper.getMainLooper().getThread();
        final Handler main = new Handler(Looper.getMainLooper());
        final AtomicLong lastPong = new AtomicLong(SystemClock.uptimeMillis());
        final AtomicBoolean pongPending = new AtomicBoolean(false);
        final Runnable pong = () -> {
            lastPong.set(SystemClock.uptimeMillis());
            pongPending.set(false);
        };
        final StartupWatchPlan plan = new StartupWatchPlan();
        final MainStallPlaces places = new MainStallPlaces();
        boolean locked = users != null && !users.isUserUnlocked();
        // From when the start counts as unlocked (StartupWatchPlan.ends): the process start, or the first unlock
        long unlockedAt = processStart;
        StackTraceElement[] lastStack = null;
        Log.i(TAG, "The start's watch runs from " + since(processStart) + " ms after the process start"
                + (locked ? "; the user's storage is locked" : ""));
        while (!sStopped) {
            if (pongPending.compareAndSet(false, true)) {
                main.post(pong);
            }
            long elapsedBefore = SystemClock.elapsedRealtime();
            long uptimeBefore = SystemClock.uptimeMillis();
            Thread.sleep(StartupWatchPlan.TICK_MS);
            long elapsedSlept = SystemClock.elapsedRealtime() - elapsedBefore;
            long uptimeSlept = SystemClock.uptimeMillis() - uptimeBefore;
            long now = SystemClock.uptimeMillis();

            if (StartupWatchPlan.processPaused(elapsedSlept)) {
                if (plan.onProcessPaused(StartupWatchPlan.deviceAsleep(elapsedSlept, uptimeSlept))) {
                    Log.w(TAG, "The whole process did not run for " + elapsedSlept + " ms (at "
                            + since(processStart) + " ms after the process start): frozen or starved by the system,"
                            + " not stuck in its own code");
                }
                // The main thread could not run either: its count starts again
                lastPong.set(now);
                places.clear();
                lastStack = null;
            } else {
                long last = lastPong.get();
                boolean late = StartupWatchPlan.sampleStack(now, last);
                if (late) {
                    lastStack = mainThread.getStackTrace();
                    places.add(lastStack);
                }
                switch (plan.onTick(now, last)) {
                    case FIRST_REPORT:
                        Log.w(TAG, "Main thread not responding for " + (now - last) + " ms (since "
                                + since(processStart, now - last) + " ms after the process start), it is at:"
                                + format(lastStack, STACK_FRAMES));
                        break;
                    case REPEAT_REPORT:
                        Log.w(TAG, "Main thread still not responding after " + (now - last) + " ms, seen at: "
                                + places.describe() + "; now at:"
                                + format(lastStack, StartupWatchPlan.framesAboveLooper(lastStack)));
                        break;
                    case RECOVERED:
                        // The last sample: where the stall was just before it ended
                        Log.w(TAG, "Main thread responding again after " + plan.endedStallMs() + " ms, seen at: "
                                + places.describe() + "; last at:"
                                + format(lastStack, StartupWatchPlan.framesAboveLooper(lastStack)));
                        break;
                    default:
                        break;
                }
                if (!late) {
                    // Answered in time: the places of a stall that ended are reported above, then forgotten
                    places.clear();
                    lastStack = null;
                }
            }

            if (locked && users.isUserUnlocked()) {
                locked = false;
                unlockedAt = SystemClock.elapsedRealtime();
                Log.i(TAG, "The user's storage is unlocked (seen " + since(processStart)
                        + " ms after the process start)");
            }
            long homeDrawnAt = sHomeDrawnAt;
            long sinceHomeDrawn = homeDrawnAt < 0L ? -1L : SystemClock.elapsedRealtime() - homeDrawnAt;
            if (StartupWatchPlan.ends(locked, SystemClock.elapsedRealtime() - unlockedAt, sinceHomeDrawn)) {
                Log.i(TAG, "The start's watch ends " + since(processStart) + " ms after the process start"
                        + (homeDrawnAt < 0L ? ", the home screen has drawn no frame" : ""));
                return;
            }
        }
    }

    /** Milliseconds from the process start until now. */
    private static long since(long processStart) {
        return SystemClock.elapsedRealtime() - processStart;
    }

    /** Milliseconds from the process start until agoMs before now. */
    private static long since(long processStart, long agoMs) {
        return since(processStart) - agoMs;
    }

    /** The top frames of a stack, at most maxFrames, one per line. */
    private static String format(StackTraceElement[] stack, int maxFrames) {
        if (stack == null || stack.length == 0) {
            return " (no stack)";
        }
        StringBuilder sb = new StringBuilder();
        int shown = Math.min(stack.length, maxFrames);
        for (int i = 0; i < shown; i++) {
            sb.append("\n    at ").append(stack[i]);
        }
        if (stack.length > shown) {
            sb.append("\n    ... ").append(stack.length - shown).append(" more");
        }
        return sb.toString();
    }
}
