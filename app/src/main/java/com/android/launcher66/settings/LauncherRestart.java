package com.android.launcher66.settings;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Process;
import android.util.Log;

import androidx.annotation.Nullable;

import com.android.launcher66.HomePrefs;
import com.android.launcher66.Launcher;

import java.util.function.Consumer;

/**
 * "Restart launcher" in "Launcher management": the launcher's process ends and the system starts it again, the way
 * it does after a crash (CrashLogger). Recreating the activity (recreate(), until 2026-12-14) kept the process, so
 * what the process set up once at its start, the PiP panes among it, did not come back (the owner, 2026-12-14).
 *
 * <p>The order: the launcher is brought to the front and the settings close; once they are destroyed the process
 * ends. The launcher is then the activity in front whose process died; it keeps no state (stateNotNeeded), so the
 * system starts its process again at once, whether or not it is the default home app.
 *
 * <p>Nothing stored may be lost: the settings' own apply() writes are on disk once they stopped (the system waits for
 * them there), and what was applied after that is written by a commit() of each preference file, off the main thread
 * (StrictMode), before the process ends.
 *
 * <p>"Restore from a backup" takes the same way out: what it replaces is replaced between the two, once the settings are
 * gone and just before the process ends, so that nothing writes the old settings over it (LauncherBackup).
 */
final class LauncherRestart {

    private static final String TAG = "LauncherRestart";

    /** Set when the user confirmed the restart; the settings' onDestroy() ends the process. Main thread only. */
    private static boolean sRequested;
    /** What is done before the process ends; it runs what it is given once it is done. Main thread only. */
    @Nullable
    private static Consumer<Runnable> sBefore;

    private LauncherRestart() {
    }

    /** The user confirmed the restart in the settings. */
    static void request(Activity settings) {
        request(settings, null);
    }

    /** The same, with something to do in between; when it does not run what it is given, the process goes on. */
    static void request(Activity settings, @Nullable Consumer<Runnable> before) {
        sRequested = true;
        sBefore = before;
        Log.i(TAG, "The user asked to restart the launcher: its process ends once the settings are closed");
        Intent home = new Intent(settings, Launcher.class).setAction(Intent.ACTION_MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            settings.startActivity(home);
        } catch (RuntimeException e) {
            // The process still ends; the system then starts the home app it has
            Log.w(TAG, "The launcher could not be brought to the front before the restart", e);
        }
        settings.finish();
    }

    /** From SettingsActivity.onDestroy(). Ends the process if a restart was asked for and the settings are closing. */
    static void onSettingsDestroyed(Activity settings) {
        if (!sRequested || !settings.isFinishing()) {
            return;
        }
        sRequested = false;
        Consumer<Runnable> before = sBefore;
        sBefore = null;
        Context app = settings.getApplicationContext();
        if (before != null) {
            before.accept(() -> end(app));
        } else {
            new Thread(() -> end(app), "LauncherRestart").start();
        }
    }

    /** Not on the main thread. */
    private static void end(Context app) {
        SharedPreferences[] files = {
                HomePrefs.of(app),
                app.getSharedPreferences("LauncherPrefs", Context.MODE_PRIVATE),
                app.getSharedPreferences("AppStatsPrefs", Context.MODE_PRIVATE)};
        for (SharedPreferences prefs : files) {
            // An empty commit() writes what earlier apply() calls left in memory, and waits for it
            prefs.edit().commit();
        }
        Log.i(TAG, "The launcher's process ends now; the system starts it again");
        Process.killProcess(Process.myPid());
    }
}
