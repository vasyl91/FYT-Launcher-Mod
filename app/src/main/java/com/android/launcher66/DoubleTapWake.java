package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.util.Log;

import com.android.launcher66.DoubleTapWakePlan.Action;
import com.android.launcher66.DoubleTapWakePlan.Route;
import com.android.launcher66.settings.Keys;
import com.syu.util.WindowHostVdClient;
import com.syu.vdhost.SecureSettingsPolicy;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * "Double tap to wake" ("Screen lock method"): brings Settings.Secure double_tap_to_wake to the launcher's switch,
 * following {@link DoubleTapWakePlan}, which says why this setting and what is written when.
 *
 * <p>Asked at the start, when a host (the FYT VDHost daemon or Shizuku) attaches, when the switch changes and after the
 * permission was granted. The reads and writes of the setting, the host calls and su all run on this class's own
 * thread: none of them may run on the main thread (StrictMode, CLAUDE.md). Every change is logged with its route and
 * the value before and after, so that the owner's logs show what happened on a unit.
 */
public final class DoubleTapWake {

    private static final String TAG = "DoubleTapWake";

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "DoubleTapWake");
        t.setDaemon(true);
        return t;
    });

    private static final android.os.Handler MAIN = new android.os.Handler(android.os.Looper.getMainLooper());

    private static volatile boolean sListening;
    private static volatile boolean sLoggedUnsupported;

    private DoubleTapWake() {
    }

    /** Whether the framework wakes the screen on a double tap at all (config_supportDoubleTapWake). */
    public static boolean supported(Context context) {
        try {
            int id = context.getResources().getIdentifier("config_supportDoubleTapWake", "bool", "android");
            return id != 0 && context.getResources().getBoolean(id);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** The switch: the user's choice, or {@link DoubleTapWakePlan#defaultOn} until there is one. */
    public static boolean wanted(SharedPreferences prefs) {
        return prefs.getBoolean(Keys.DOUBLE_TAP_WAKE, DoubleTapWakePlan.defaultOn(LauncherApplication.isFytDevice()));
    }

    /** The launcher holds WRITE_SECURE_SETTINGS: as the system's uid, or granted for good. */
    public static boolean granted(Context context) {
        return context.checkSelfPermission(SecureSettingsPolicy.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** How the setting can be written now. WindowHostVdClient.hasRoot() is cached by the start (StartupWarmUp). */
    public static Route route(Context context) {
        return DoubleTapWakePlan.route(granted(context), WindowHostVdClient.hasRoot(),
                "shizuku".equals(WindowHostVdClient.hostSourceName()));
    }

    /** Brings the setting to the switch on this class's thread. @param reason for the log */
    public static void sync(Context context, String reason) {
        final Context app = context.getApplicationContext();
        if (!sListening) {
            sListening = true;
            // A host attached later (Shizuku started, the daemon restarted) may be the first way to write it
            WindowHostVdClient.addListener(available -> {
                if (available) sync(app, "host attached");
            });
        }
        try {
            WORKER.execute(() -> syncNow(app, reason));
        } catch (RuntimeException e) {
            Log.w(TAG, "sync rejected: " + e);
        }
    }

    /**
     * Grants the launcher WRITE_SECURE_SETTINGS for good, through Shizuku (shizuku true) or root, on this class's
     * thread, then syncs. done gets whether it is granted now, on the main thread.
     */
    public static void grant(Context context, boolean shizuku, java.util.function.Consumer<Boolean> done) {
        final Context app = context.getApplicationContext();
        WORKER.execute(() -> {
            String result = null;
            try {
                result = WindowHostVdClient.grantSecureSettings(app.getPackageName());
            } catch (Throwable t) {
                Log.w(TAG, "grant through the host failed: " + t);
            }
            if (!shizuku && (result == null || !result.startsWith("OK"))) {
                // An old daemon does not know the call; with root su does the same
                String line = SecureSettingsPolicy.shellLine(SecureSettingsPolicy.grantCommand(app.getPackageName()));
                result = su(line) ? "OK (su)" : result;
            }
            boolean ok = granted(app);
            Log.i(TAG, "grant " + (shizuku ? "with Shizuku" : "with root") + " (host " + WindowHostVdClient.hostSourceName()
                    + "): " + result + ", granted " + ok);
            if (ok) syncNow(app, "granted");
            MAIN.post(() -> done.accept(ok));
        });
    }

    private static void syncNow(Context app, String reason) {
        try {
            if (!supported(app)) {
                if (!sLoggedUnsupported) {
                    sLoggedUnsupported = true;
                    Log.i(TAG, reason + ": config_supportDoubleTapWake is " + configState(app) + ", the framework does"
                            + " not wake on a double tap; nothing is written. The maker's own switch: Settings.System "
                            + SAMSUNG_DOUBLE_TAP + " = " + readSystem(app, SAMSUNG_DOUBLE_TAP));
                }
                return;
            }
            SharedPreferences prefs = HomePrefs.of(app);
            boolean wanted = wanted(prefs);
            boolean written = prefs.getBoolean(Keys.DOUBLE_TAP_WAKE_WRITTEN, false);
            String current = Settings.Secure.getString(app.getContentResolver(), SecureSettingsPolicy.DOUBLE_TAP_TO_WAKE);
            boolean fyt = LauncherApplication.isFytDevice();
            Action action = DoubleTapWakePlan.action(wanted, written, current, fyt);
            if (action == Action.NOTHING) {
                return;
            }
            if (action == Action.FORGET || action == Action.DISOWN) {
                SharedPreferences.Editor e = prefs.edit().remove(Keys.DOUBLE_TAP_WAKE_WRITTEN)
                        .remove(Keys.DOUBLE_TAP_WAKE_ORIGINAL);
                if (action == Action.DISOWN) e.putBoolean(Keys.DOUBLE_TAP_WAKE, false);
                e.commit();
                Log.i(TAG, reason + ": " + action + ", the setting is " + current
                        + " after the launcher's 1: changed by someone else, left alone");
                return;
            }
            Route route = route(app);
            if (route == Route.UNAVAILABLE) {
                Log.i(TAG, reason + ": " + action + " waits: no permission, root or Shizuku; the setting stays "
                        + current);
                return;
            }
            if (action == Action.ENABLE) {
                if (!written) {
                    SharedPreferences.Editor e = prefs.edit().putBoolean(Keys.DOUBLE_TAP_WAKE_WRITTEN, true);
                    if (current == null) e.remove(Keys.DOUBLE_TAP_WAKE_ORIGINAL);
                    else e.putString(Keys.DOUBLE_TAP_WAKE_ORIGINAL, current);
                    e.commit();
                }
                String result = write(app, route, DoubleTapWakePlan.ON);
                if (result == null && !written) {
                    // Not written: the launcher did not change it, so there is nothing to put back
                    prefs.edit().remove(Keys.DOUBLE_TAP_WAKE_WRITTEN).remove(Keys.DOUBLE_TAP_WAKE_ORIGINAL).commit();
                }
                Log.i(TAG, reason + ": ENABLE by " + route + ", " + current + " -> " + read(app)
                        + (written ? ", written again (FYT unit)" : ", the value before kept") + ", result " + result);
            } else {   // RESTORE
                String original = prefs.getString(Keys.DOUBLE_TAP_WAKE_ORIGINAL, null);
                String result = write(app, route, original);
                if (result != null) {
                    prefs.edit().remove(Keys.DOUBLE_TAP_WAKE_WRITTEN).remove(Keys.DOUBLE_TAP_WAKE_ORIGINAL).commit();
                }
                Log.i(TAG, reason + ": RESTORE by " + route + ", " + current + " -> " + read(app)
                        + " (the value before was " + (original == null ? "not set" : original) + "), result " + result);
            }
        } catch (Throwable t) {
            Log.w(TAG, reason + ": sync failed", t);
        }
    }

    /**
     * Samsung's own "Double tap to turn on screen" switch, which its framework reads in place of AOSP's
     * double_tap_to_wake [A: the key as Samsung's One UI names it]. Only logged, so that a phone's log says whether
     * the maker wakes on a double tap where the framework's config says it does not; the launcher never writes it.
     */
    private static final String SAMSUNG_DOUBLE_TAP = "double_tab_to_wake_up";

    /** Whether the framework has config_supportDoubleTapWake at all: "absent", "false" or "true". */
    private static String configState(Context app) {
        try {
            int id = app.getResources().getIdentifier("config_supportDoubleTapWake", "bool", "android");
            return id == 0 ? "absent" : String.valueOf(app.getResources().getBoolean(id));
        } catch (RuntimeException e) {
            return "unreadable (" + e + ")";
        }
    }

    /** A Settings.System value for the log: null when not set, the error when the system does not let it be read. */
    private static String readSystem(Context app, String key) {
        try {
            return Settings.System.getString(app.getContentResolver(), key);
        } catch (Throwable t) {
            return "unreadable (" + t.getClass().getSimpleName() + ")";
        }
    }

    private static String read(Context app) {
        try {
            return Settings.Secure.getString(app.getContentResolver(), SecureSettingsPolicy.DOUBLE_TAP_TO_WAKE);
        } catch (Throwable t) {
            return "(unreadable)";
        }
    }

    /** value null: not set. @return a report, null when nothing could write it */
    private static String write(Context app, Route route, String value) {
        if (route == Route.SYSTEM) {
            try {
                Settings.Secure.putString(app.getContentResolver(), SecureSettingsPolicy.DOUBLE_TAP_TO_WAKE, value);
                return "OK (direct)";
            } catch (Throwable t) {
                Log.w(TAG, "direct write failed: " + t);
                return null;
            }
        }
        // Root and Shizuku: the host first (the daemon or Shizuku's), then su for root: an old daemon does not know it
        try {
            String r = WindowHostVdClient.setDoubleTapWake(app.getPackageName(), value);
            if (r != null && r.startsWith("OK")) return r;
            if (r != null) Log.w(TAG, "host write: " + r);
        } catch (Throwable t) {
            Log.w(TAG, "host write failed: " + t);
        }
        if (route == Route.ROOT) {
            String line = SecureSettingsPolicy.shellLine(SecureSettingsPolicy.doubleTapWakeCommand(value));
            return su(line) ? "OK (su)" : null;
        }
        return null;
    }

    /** Runs one command as root with a timeout. true when it exited 0. */
    private static boolean su(String command) {
        java.lang.Process p = null;
        try {
            p = new ProcessBuilder("su", "-c", command).redirectErrorStream(true).start();
            p.getOutputStream().close();
            final java.io.InputStream in = p.getInputStream();
            byte[] buf = new byte[512];
            while (in.available() > 0 && in.read(buf) > 0) { /* drained */ }
            if (!p.waitFor(5, TimeUnit.SECONDS)) {
                Log.w(TAG, "su timed out: " + command);
                return false;
            }
            return p.exitValue() == 0;
        } catch (Exception e) {
            Log.w(TAG, "su failed: " + e);
            return false;
        } finally {
            if (p != null) p.destroy();
        }
    }
}
