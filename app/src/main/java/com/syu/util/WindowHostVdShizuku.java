package com.syu.util;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import com.android.launcher66.BuildConfig;
import com.android.launcher66.Launcher;
import com.syu.vdhost.VdHostProtocol;

import rikka.shizuku.Shizuku;

/**
 * The lowest-priority VD host: WindowHostVdShizukuService, run by Shizuku as shell (no root).
 *
 * Bound only when no better host is there: never when the launcher is system (in-process host),
 * and, when the Magisk module is installed, only after its daemon has had DAEMON_GRACE_MS to
 * attach -- at boot the daemon starts later than the launcher. If the daemon shows up after all,
 * WindowHostVdClient switches to it and unbinds this one.
 *
 * Bind decisions are serialized off main. ServiceConnection and UI stay on main.
 */
final class WindowHostVdShizuku {
    private static final String TAG = "WindowHostVdShizuku";

    private static final long DAEMON_GRACE_MS = 20_000L;
    private static final int PERMISSION_REQUEST_CODE = 0x7d;

    private static final Handler sMain = new Handler(Looper.getMainLooper());
    private static volatile long sListenerUptime;
    private static volatile long sReceivedUptime;
    private static volatile long sWorkerUptime;
    private static volatile long sRequestUptime;
    private static volatile long sBindUptime;
    private static volatile long sBindReturned;
    private static Context sApp;
    private static volatile boolean sInitialized;
    private static volatile boolean sPermissionAsked;
    private static volatile boolean sBound;
    private static final VdBindQueue sRequests = new VdBindQueue(WindowHostVdShizuku::bindOffMain);
    private static volatile long sGraceStart;
    /** When the host was last asked for (elapsedRealtime), for the time its process takes to start; 0 before. */
    private static volatile long sBindAt;
    private static Shizuku.UserServiceArgs sArgs;

    private static final ServiceConnection sConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            long connected = SystemClock.uptimeMillis();
            long bound = sBindAt;
            Log.i(TAG, "Shizuku VD host connected"
                    + (bound > 0L ? " " + (SystemClock.elapsedRealtime() - bound) + " ms after the bind" : ""));
            if (!WindowHostVdClient.onShizukuAttached(binder)) {
                unbind();
            } else if (BuildConfig.DEBUG) {
                long returned = sBindReturned;
                com.android.launcher66.settings.LogcatWorker.noteStartup("PiP provider",
                        "requestAt=" + sRequestUptime + " bindAt=" + sBindUptime
                                + " returnedAt=" + returned + " connectedAt=" + connected
                                + " attachedAt=" + SystemClock.uptimeMillis()
                                + " listenerAt=" + sListenerUptime + " receivedAt=" + sReceivedUptime
                                + " workerAt=" + sWorkerUptime + " control=" + BuildConfig.SHIZUKU_CONTROL);
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            // WindowHostVdClient sees the binder die on its own; just allow a new bind.
            sBound = false;
        }
    };

    private WindowHostVdShizuku() {}

    static void init(Context app) {
        if (sInitialized || WindowHostVdClient.isSystemUid()) return;
        sApp = app;
        sGraceStart = SystemClock.elapsedRealtime();
        sInitialized = true;
        if (!com.android.launcher66.LauncherApplication.isFytDevice()
                && !(BuildConfig.DEBUG && BuildConfig.SHIZUKU_CONTROL)) {
            // Never call getLooper() on main. A sticky delivery covers a binder
            // already present while this thread or the application was starting.
            HandlerThread thread = new HandlerThread("ShizukuVdHostBind") {
                @Override protected void onLooperPrepared() {
                    Handler worker = new Handler(Looper.myLooper());
                    register(worker, worker::post);
                }
            };
            thread.setDaemon(true);
            thread.start();
        } else {
            register(sMain, java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                Thread thread = new Thread(r, "ShizukuVdHostBind");
                thread.setDaemon(true);
                return thread;
            }));
        }
    }

    private static void register(Handler received, java.util.concurrent.Executor worker) {
        try {
            // Keep death and the next delivery ordered on the same queue.
            Shizuku.addBinderDeadListener(() -> sBound = false, received);
            Shizuku.addRequestPermissionResultListener((requestCode, result) -> {
                if (requestCode != PERMISSION_REQUEST_CODE) return;
                Log.i(TAG, "Shizuku permission " + (result == PackageManager.PERMISSION_GRANTED ? "granted" : "denied"));
                maybeBind();
            }, sMain);
            sRequests.start(worker);
            if (BuildConfig.DEBUG) sListenerUptime = SystemClock.uptimeMillis();
            Shizuku.addBinderReceivedListenerSticky(() -> {
                if (BuildConfig.DEBUG) sReceivedUptime = SystemClock.uptimeMillis();
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    maybeBind();
                } else {
                    if (BuildConfig.DEBUG) sRequestUptime = sReceivedUptime;
                    bindOffMain();
                }
            }, received);
        } catch (Throwable t) {
            // The Shizuku API is part of the APK; this only guards against a broken install.
            Log.w(TAG, "Shizuku API unavailable", t);
        }
    }

    /**
     * Shizuku is running and this launcher may use it, or may still be asked to.
     * False once the user has denied the permission for good.
     */
    static boolean isUsable() {
        if (!sInitialized) return false;
        try {
            if (!Shizuku.pingBinder() || Shizuku.isPreV11()) return false;
            return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
                    || !Shizuku.shouldShowRequestPermissionRationale();
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Shizuku runs and the user has refused this launcher for good: it will not become a host.
     * Not running is not known to be refused, so false then (HostAwait waits for it).
     */
    static boolean isDeniedForGood() {
        if (!sInitialized) return false;
        try {
            return Shizuku.pingBinder() && !Shizuku.isPreV11()
                    && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED
                    && Shizuku.shouldShowRequestPermissionRationale();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Shizuku's server is up (whether this launcher may use it or not). */
    static boolean isRunning() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    /** A better host went away (or never came): reconsider binding, after a fresh grace period. */
    static void onHostLost() {
        if (!sInitialized) return;
        sGraceStart = SystemClock.elapsedRealtime();
        maybeBind();
    }

    /** Decides whether to bind the Shizuku host, and binds it; the calls to Shizuku run off the main thread. */
    private static void maybeBind() {
        if (!sInitialized || sBound) return;
        if (BuildConfig.DEBUG) sRequestUptime = SystemClock.uptimeMillis();
        sRequests.request();
    }

    private static void bindOffMain() {
        if (BuildConfig.DEBUG) sWorkerUptime = SystemClock.uptimeMillis();
        if (sBound || WindowHostVdClient.current() != null) return;  // decided meanwhile
        try {
            if (!Shizuku.pingBinder()) return;                        // Shizuku not running
            if (Shizuku.isPreV11()) {
                Log.w(TAG, "Shizuku is too old (pre-v11); update it");
                return;
            }

            if (WindowHostVdClient.isModuleInstalled()) {
                long left = DAEMON_GRACE_MS - (SystemClock.elapsedRealtime() - sGraceStart);
                if (left > 0) {
                    sMain.postDelayed(WindowHostVdShizuku::maybeBind, left);
                    return;
                }
                Log.w(TAG, "FYT VDHost module installed but its daemon did not attach; using Shizuku");
            }

            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                if (!sPermissionAsked && !Shizuku.shouldShowRequestPermissionRationale()) {
                    sPermissionAsked = true;
                    Log.i(TAG, "requesting Shizuku permission");
                    Shizuku.requestPermission(PERMISSION_REQUEST_CODE);
                }
                return;
            }

            // The module can attach during the permission or property lookups.
            if (sBound || WindowHostVdClient.current() != null) return;
            Shizuku.UserServiceArgs service = args();
            sBindReturned = 0;
            sBindUptime = SystemClock.uptimeMillis();
            sBound = true;
            sBindAt = SystemClock.elapsedRealtime();
            Shizuku.bindUserService(service, sConnection);
            sBindReturned = SystemClock.uptimeMillis();
            Log.i(TAG, "binding the Shizuku VD host");
            // Permission and the service request succeeded. The home can now prepare its
            // panes while the service starts. Attachment remains the fallback as before.
            sMain.post(() -> {
                if (!sBound || WindowHostVdClient.current() != null) return;
                Launcher home = Launcher.getLauncher();
                if (home != null) home.onVdHostStarting();
            });
        } catch (Throwable t) {
            sBound = false;
            Log.w(TAG, "binding the Shizuku VD host failed", t);
        }
    }

    // Pure snapshot for speculative work. Never start, query or rebind a service here.
    static boolean starting(long now) {
        return sBound && now - sBindUptime < 8_000L && WindowHostVdClient.current() == null;
    }

    /** A better host took over, or this one was refused. */
    static void unbind() {
        if (!sBound || sArgs == null) return;
        sBound = false;
        try {
            Shizuku.unbindUserService(sArgs, sConnection, true);
        } catch (Throwable t) {
            Log.w(TAG, "unbinding the Shizuku VD host failed", t);
        }
    }

    private static Shizuku.UserServiceArgs args() {
        if (sArgs == null) {
            sArgs = new Shizuku.UserServiceArgs(
                    new ComponentName(sApp.getPackageName(), WindowHostVdShizukuService.class.getName()))
                    .daemon(false)                      // dies with the launcher process
                    .processNameSuffix("vdhost")
                    // Not debuggable, in debug builds too: Shizuku then starts the host's process with the debugger's
                    // options, which are thought to make it run its code without the system's compiled code [A]. In
                    // seven A55 starts of debug builds (December 2026) the host connected 10-18 s after the bind; the
                    // log line of onServiceConnected measures it now. The price: no debugger on the host's process.
                    .debuggable(false)
                    // A new launcher build must not keep talking to the old build's service.
                    .version(BuildConfig.VERSION_CODE * 100 + VdHostProtocol.VERSION);
        }
        return sArgs;
    }
}
