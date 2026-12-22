package com.android.launcher66;

import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;

import com.syu.util.WindowHostVdClient;

import java.util.function.BooleanSupplier;

/** One activity, main looper only. Keep the two optional window starts out of cold shortcut batches. */
final class StartupShortcuts {
    // Measured from the first affected request, not the beginning of a potentially slow bind.
    static final long BACKSTOP_MS = 2500;
    static final long SPLASH_BACKSTOP_MS = 4000;
    private final Handler main;
    private final BooleanSupplier startStats;
    private final Runnable backstop = () -> pending(false);
    private final WindowHostVdClient.Listener listener = available -> {
        if (available) releasePanes();
    };
    private boolean binding;
    private boolean statsWaiting;
    private boolean statsScheduled;
    private boolean backupScheduled;
    private boolean stopped;
    private Runnable panes;
    private Runnable splash;
    private final Runnable splashDue = this::releaseSplash;
    private long blockedAt = -1;

    StartupShortcuts(Handler main, BooleanSupplier startStats) {
        this.main = main;
        this.startStats = startStats;
    }

    // The intent lookup is already running. Loading the packages' drawables
    // can block an unrelated AssetManager configuration change on main.
    void scheduleSplash(Runnable work) {
        if (stopped || work == null) return;
        splash = work;
        main.removeCallbacks(splashDue);
        main.postDelayed(splashDue, SPLASH_BACKSTOP_MS);
    }

    void releaseSplash() {
        if (stopped || splash == null) return;
        main.removeCallbacks(splashDue);
        Runnable start = splash;
        splash = null;
        // Only submits work to the existing PiP worker.
        try {
            start.run();
            if (BuildConfig.DEBUG) Log.d("Launcher", "PiP splash preload released (uptime "
                    + SystemClock.uptimeMillis() + ")");
        } catch (RuntimeException e) {
            Log.w("Launcher", "PiP splash will load when the pane opens", e);
        }
    }

    void pending(boolean value) {
        if (stopped || binding == value) return;
        binding = value;
        if (value) return;
        main.removeCallbacks(backstop);
        if (blockedAt >= 0) {
            Log.d("Launcher", "Startup windows yielded to shortcuts for "
                    + (SystemClock.uptimeMillis() - blockedAt) + " ms");
            blockedAt = -1;
        }
        releaseSplash();
        releasePanes();
        if (statsWaiting) {
            statsWaiting = false;
            main.post(statsDue);
        }
    }

    boolean binding() {
        return binding && !stopped;
    }

    private void armBackstop() {
        if (blockedAt >= 0) return;
        blockedAt = SystemClock.uptimeMillis();
        main.postDelayed(backstop, BACKSTOP_MS);
    }

    /** The normal page request and the delayed resume fallback share one start. */
    void scheduleStats(boolean backup) {
        if (stopped) return;
        if (backup) {
            if (backupScheduled) return;
            backupScheduled = true;
            main.postDelayed(backupDue, 8100); // Old resume delay plus the service's one second.
        } else if (!statsScheduled) {
            statsScheduled = true;
            main.postDelayed(statsDue, 1000);
        }
    }

    private final Runnable backupDue = this::onBackup;
    private final Runnable statsDue = this::onStats;

    private void onBackup() {
        backupScheduled = false;
        if (!statsScheduled) onStats();
    }

    private void onStats() {
        if (stopped) return;
        statsScheduled = true;
        if (binding) {
            statsWaiting = true;
            armBackstop();
            return;
        }
        statsScheduled = false;
        if (startStats.getAsBoolean()) {
            main.removeCallbacks(backupDue);
            backupScheduled = false;
        }
    }

    boolean deferPanes(Runnable start) {
        if (stopped || !binding || !WindowHostVdClient.panesAwaitHost()) return false;
        // A newer rebuild supersedes a queued one. The caller checks the drawer and
        // pane generations again on delivery. The host can arrive before the last item.
        panes = start;
        WindowHostVdClient.addListener(listener);
        if (!WindowHostVdClient.panesAwaitHost()) releasePanes();
        else armBackstop();
        return true;
    }

    private void releasePanes() {
        if (panes == null) return;
        releaseSplash();
        WindowHostVdClient.removeListener(listener);
        Runnable start = panes;
        panes = null;
        main.post(() -> {
            if (!stopped) start.run();
        });
    }

    void stop() {
        stopped = true;
        main.removeCallbacks(splashDue);
        splash = null;
        main.removeCallbacks(backstop);
        main.removeCallbacks(statsDue);
        main.removeCallbacks(backupDue);
        if (panes != null) WindowHostVdClient.removeListener(listener);
        panes = null;
    }
}
