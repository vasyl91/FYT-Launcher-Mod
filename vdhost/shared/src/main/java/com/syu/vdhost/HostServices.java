package com.syu.vdhost;

import android.app.ActivityManager;
import android.app.TaskStackListener;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Binder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import android.os.Process;
import android.os.RemoteException;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructStat;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * What the host does besides the panes, for a launcher that is not a system app: the few things
 * the launcher does itself as android.uid.system (see VdHostProtocol.Proxy). Each one is narrow
 * on purpose: the host runs as system or shell, and the launcher must not get a general way to
 * act as either.
 */
final class HostServices {
    private static final String TAG = "FytVdHost";
    private static final int SHELL_UID = 2000;
    private static final Pattern PACKAGE_NAME = Pattern.compile("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+");
    /** Intent.FLAG_INCLUDE_STOPPED_PACKAGES | Intent.FLAG_RECEIVER_FOREGROUND */
    private static final int BOOT_BROADCAST_FLAGS = 0x00000020 | 0x10000000;
    /** UserHandle.USER_CURRENT, AppOpsManager.OP_NONE, ActivityManager.BROADCAST_SUCCESS (hidden). */
    private static final int USER_CURRENT = -2;
    private static final int OP_NONE = -1;
    private static final int BROADCAST_SUCCESS = 0;
    /** Several task changes arrive together (a launch moves, creates and focuses): one look. */
    private static final long FOREGROUND_DEBOUNCE_MS = 150;

    // ---------------------------------------------------------------------------------------
    // Commands
    // ---------------------------------------------------------------------------------------

    /**
     * Runs a command whose output goes into out; see VdHostProtocol.Proxy.exec(). Only reading
     * the logs (logcat without the options that clear them or write files) and sizing logd's
     * buffers (logcat -G now, setprop persist.logd.size* for the next boot) are allowed.
     */
    IBinder exec(String[] argv, ParcelFileDescriptor out, IBinder client) {
        if (!isAllowedCommand(argv)) {
            closeQuietly(out);
            throw new SecurityException("command not allowed: " + Arrays.toString(argv));
        }
        if (out == null || client == null) {
            closeQuietly(out);
            throw new IllegalArgumentException("output and client token are required");
        }
        String[] command = argv.clone();
        command[0] = "/system/bin/" + argv[0];   // not whatever PATH the host process has
        java.lang.Process proc;
        try {
            proc = new ProcessBuilder(command).redirectErrorStream(true).start();
        } catch (IOException e) {
            closeQuietly(out);
            throw new IllegalStateException(String.valueOf(e));
        }
        ExecHandle handle = new ExecHandle(proc, out, client);
        handle.start();
        return handle;
    }

    static boolean isAllowedCommand(String[] argv) {
        if (argv == null || argv.length == 0) return false;
        if ("setprop".equals(argv[0])) {
            return argv.length == 3 && argv[1] != null && argv[1].startsWith("persist.logd.size");
        }
        if (!"logcat".equals(argv[0])) return false;
        for (int i = 1; i < argv.length; i++) {
            String a = argv[i];
            if (a == null) return false;
            if (a.equals("-b") || a.equals("-v") || a.equals("-T") || a.equals("-G")) {
                i++;                                    // its value
                if (i >= argv.length || argv[i] == null) return false;
            } else if (!a.equals("-g") && !a.equals("-d") && !a.startsWith("--pid=")) {
                return false;
            }
        }
        return true;
    }

    /** A running command: pumps its output to the client, which waits for it or stops it. */
    private static final class ExecHandle extends Binder {
        private final java.lang.Process mProc;
        private final ParcelFileDescriptor mOut;
        private final IBinder mClient;
        private final IBinder.DeathRecipient mDeath = this::destroy;

        ExecHandle(java.lang.Process proc, ParcelFileDescriptor out, IBinder client) {
            mProc = proc;
            mOut = out;
            mClient = client;
        }

        void start() {
            try {
                mClient.linkToDeath(mDeath, 0);
            } catch (RemoteException e) {
                destroy();
                closeQuietly(mOut);
                return;
            }
            Thread t = new Thread(this::pump, "vdhost-exec");
            t.setDaemon(true);
            t.start();
        }

        /** Until the command ends, or the client closes its end of the pipe (or dies). */
        private void pump() {
            try (InputStream in = mProc.getInputStream();
                 OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(mOut)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            } catch (IOException ignore) {
                // The client closed its end: the command is not wanted any more.
            } finally {
                destroy();
                try { mClient.unlinkToDeath(mDeath, 0); } catch (Throwable ignore) { }
            }
        }

        void destroy() {
            try { mProc.destroy(); } catch (Throwable ignore) { }
        }

        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code == VdHostProtocol.EXEC_WAIT_FOR) {
                int exit;
                try {
                    exit = mProc.waitFor();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    exit = -1;
                }
                if (reply != null) reply.writeInt(exit);
                return true;
            }
            if (code == VdHostProtocol.EXEC_DESTROY) {
                destroy();
                return true;
            }
            return super.onTransact(code, data, reply, flags);
        }
    }

    private static void closeQuietly(ParcelFileDescriptor pfd) {
        if (pfd == null) return;
        try { pfd.close(); } catch (Throwable ignore) { }
    }

    // ---------------------------------------------------------------------------------------
    // BOOT_COMPLETED
    // ---------------------------------------------------------------------------------------

    /**
     * Sends BOOT_COMPLETED to one package, the way the launcher's boot autostart wakes an app as
     * system. It is a protected broadcast: system and root may send it, shell may not.
     *
     * Straight to the activity manager, as am does it, and am only when that call is missing.
     * am from the Magisk daemon ended at once with exit 255 and no output, not even its
     * "Broadcasting:" line: system_server writes am's output into the daemon's pipe, which it
     * may not, and the command gave up before it sent anything.
     */
    String sendBootCompleted(String pkg) {
        if (pkg == null || !PACKAGE_NAME.matcher(pkg).matches()) {
            throw new IllegalArgumentException("bad package name: " + pkg);
        }
        int me = Process.myUid();
        if (me != 0 && me != Process.SYSTEM_UID) {
            return "UNSUPPORTED (only system or root may send BOOT_COMPLETED)";
        }
        String result;
        try {
            result = broadcastBootCompleted(pkg);
        } catch (Throwable t) {
            Throwable cause = t instanceof InvocationTargetException && t.getCause() != null
                    ? t.getCause() : t;
            Log.w(TAG, "BOOT_COMPLETED through the activity manager failed, trying am: " + cause);
            result = VdHostCore.runCommand(null, "/system/bin/am", "broadcast",
                    "-a", Intent.ACTION_BOOT_COMPLETED, "-p", pkg,
                    "-f", String.valueOf(BOOT_BROADCAST_FLAGS));
        }
        Log.i(TAG, "BOOT_COMPLETED to " + pkg + ": " + result);
        return result;
    }

    /**
     * IActivityManager.broadcastIntentWithFeature() (Android 11+) or broadcastIntent(), with no
     * caller, as am calls it. Their parameters differ between releases, but keep their order:
     * the intent, then ints for the result code, the app op and, last, the user.
     */
    private static String broadcastBootCompleted(String pkg) throws ReflectiveOperationException {
        return broadcast(new Intent(Intent.ACTION_BOOT_COMPLETED)
                .setPackage(pkg)
                .addFlags(BOOT_BROADCAST_FLAGS));
    }

    /** One broadcast through the activity manager with no caller, as am sends it (see above). */
    private static String broadcast(Intent intent) throws ReflectiveOperationException {
        Object am = Hidden.getService("activity", "android.app.IActivityManager");
        Method broadcast = null;
        for (String name : new String[]{ "broadcastIntentWithFeature", "broadcastIntent" }) {
            for (Method m : am.getClass().getMethods()) {
                if (!m.getName().equals(name)
                        || !Arrays.asList(m.getParameterTypes()).contains(Intent.class)) continue;
                if (broadcast == null
                        || m.getParameterTypes().length > broadcast.getParameterTypes().length) {
                    broadcast = m;
                }
            }
            if (broadcast != null) break;
        }
        if (broadcast == null) throw new NoSuchMethodException("IActivityManager.broadcastIntent");

        Class<?>[] types = broadcast.getParameterTypes();
        int ints = 0;
        for (Class<?> type : types) if (type == int.class) ints++;
        Object[] args = new Object[types.length];
        int intIndex = 0;
        for (int i = 0; i < types.length; i++) {
            if (types[i] == Intent.class) {
                args[i] = intent;
            } else if (types[i] == int.class) {
                // resultCode 0, appOp OP_NONE, the current user (UserHandle.USER_CURRENT)
                args[i] = intIndex == 0 ? 0 : intIndex == ints - 1 ? USER_CURRENT : OP_NONE;
                intIndex++;
            } else if (types[i] == boolean.class) {
                args[i] = false;    // neither ordered nor sticky
            }
        }
        Object result = broadcast.invoke(am, args);
        return Integer.valueOf(BROADCAST_SUCCESS).equals(result)
                ? "OK (binder)" : "FAILED (binder, result " + result + ")";
    }

    /**
     * Tells one widget's app to draw it again: APPWIDGET_UPDATE with the widget's id, to the app's widget
     * receiver, as the system sends it at the widget's update time. The launcher asks for it when a widget's
     * content could not be shown (an image the app had not let the launcher read since its new install), so
     * that the app sends it again, with the grant. A protected broadcast: system and root may send it, shell
     * may not. Not part of a protocol version: a host from before it answers nothing.
     */
    String sendWidgetUpdate(String provider, int appWidgetId) {
        android.content.ComponentName component = provider == null ? null
                : android.content.ComponentName.unflattenFromString(provider);
        if (component == null || !PACKAGE_NAME.matcher(component.getPackageName()).matches() || appWidgetId <= 0) {
            throw new IllegalArgumentException("bad widget: " + provider + " " + appWidgetId);
        }
        int me = Process.myUid();
        if (me != 0 && me != Process.SYSTEM_UID) {
            return "UNSUPPORTED (only system or root may send APPWIDGET_UPDATE)";
        }
        String result;
        try {
            result = broadcast(new Intent("android.appwidget.action.APPWIDGET_UPDATE")
                    .setComponent(component)
                    .putExtra("appWidgetIds", new int[] {appWidgetId})
                    .addFlags(BOOT_BROADCAST_FLAGS));
        } catch (Throwable t) {
            Throwable cause = t instanceof InvocationTargetException && t.getCause() != null
                    ? t.getCause() : t;
            Log.w(TAG, "APPWIDGET_UPDATE through the activity manager failed, trying am: " + cause);
            result = VdHostCore.runCommand(null, "/system/bin/am", "broadcast",
                    "-a", "android.appwidget.action.APPWIDGET_UPDATE", "-n", component.flattenToShortString(),
                    "--eia", "appWidgetIds", String.valueOf(appWidgetId),
                    "-f", String.valueOf(BOOT_BROADCAST_FLAGS));
        }
        Log.i(TAG, "APPWIDGET_UPDATE to " + component.flattenToShortString() + " for widget " + appWidgetId
                + ": " + result);
        return result;
    }

    // ---------------------------------------------------------------------------------------
    // WRITE_SETTINGS
    // ---------------------------------------------------------------------------------------

    /** Allows the caller's package to write the system settings, as the user can in Settings. */
    String allowWriteSettings(int callerUid, String pkg) {
        if (pkg == null || !VdHostCore.isPackageOfUid(pkg, callerUid)) {
            throw new SecurityException(pkg + " is not a package of uid " + callerUid);
        }
        String result = VdHostCore.runCommand(null,
                "/system/bin/cmd", "appops", "set", pkg, "WRITE_SETTINGS", "allow");
        Log.i(TAG, "WRITE_SETTINGS for " + pkg + ": " + result);
        return result;
    }

    // ---------------------------------------------------------------------------------------
    // Version 3: files, app ops, notification listeners
    // ---------------------------------------------------------------------------------------

    /**
     * The app ops allowAppOp() sets: the ones a user app gets from its own screens in Settings. Access to all
     * files is one since 2026-11-15: from Android 13 the system gives the picture of the wallpaper only to an
     * app that has it, and the owner wants the launcher to ask for it (D-60).
     */
    private static final List<String> ALLOWED_APP_OPS = Arrays.asList(
            "SYSTEM_ALERT_WINDOW", "REQUEST_INSTALL_PACKAGES", "WRITE_SETTINGS", "MANAGE_EXTERNAL_STORAGE");

    /**
     * A read-only descriptor of one of the files of HostFilePolicy, for the uids the host serves. null when the
     * path is not one of them (a link, not a regular file, longer than its limit, not the path asked for).
     *
     * <p>The check is on the descriptor that is handed out, not on the path before it is opened: the
     * radio logos are in a folder every app with access to the storage can write to, and between a
     * check of the path and the open the file can be swapped for a link, which the host (root, shell or
     * system) would then open at its target. So: open with O_NOFOLLOW, look at what was opened (fstat,
     * and where /proc/self/fd/N leads), and only then hand out a duplicate.
     */
    ParcelFileDescriptor readHomeWallpaper(int callerUid) {
        for (String path : HostFilePolicy.homeWallpaperPaths(HostFilePolicy.userOfUid(callerUid))) {
            ParcelFileDescriptor file = openHomeWallpaper(path);
            if (file != null) {
                return file;
            }
        }
        // As shell (Shizuku) the files are the system's and cannot be opened: the wallpaper service is asked
        // for the picture instead, and says itself whether shell may have it (WallpaperServiceCall)
        if (Process.myUid() == SHELL_UID) {
            return WallpaperServiceCall.read("com.android.shell", HostFilePolicy.userOfUid(callerUid));
        }
        return null;
    }

    /** One of the two files of HostFilePolicy.homeWallpaperPaths(), opened as readFile() opens its files. */
    private ParcelFileDescriptor openHomeWallpaper(String path) {
        java.io.FileDescriptor fd = null;
        ParcelFileDescriptor dup = null;
        try {
            fd = Os.open(path, OsConstants.O_RDONLY | OsConstants.O_NOFOLLOW | OsConstants.O_CLOEXEC, 0);
            dup = ParcelFileDescriptor.dup(fd);
            StructStat stat = Os.fstat(dup.getFileDescriptor());
            String opened = Os.readlink("/proc/self/fd/" + dup.getFd());
            if (!HostFilePolicy.homeWallpaperAllowed(path, opened, OsConstants.S_ISREG(stat.st_mode), stat.st_size)) {
                Log.i(TAG, "readHomeWallpaper: not used: " + path + " (opened " + opened + ", size="
                        + stat.st_size + ")");
                dup.close();
                return null;
            }
            ParcelFileDescriptor result = dup;
            dup = null;
            return result;
        } catch (ErrnoException e) {
            // ENOENT: no picture is set (a live or the built-in wallpaper). EACCES: the host is shell.
            Log.i(TAG, "readHomeWallpaper: cannot open " + path + ": " + e);
            return null;
        } catch (IOException e) {
            Log.w(TAG, "readHomeWallpaper failed: " + path + ": " + e);
            return null;
        } finally {
            if (fd != null) {
                try {
                    Os.close(fd);
                } catch (ErrnoException ignored) {
                    // closing the original: nothing to do
                }
            }
            if (dup != null) {
                try {
                    dup.close();
                } catch (IOException ignored) {
                    // already refused
                }
            }
        }
    }

    ParcelFileDescriptor readFile(int callerUid, String path) {
        // The caller is one of the uids the host serves (VdHostStub's CallerPolicy): the launcher.
        // The first sieve: the path alone, before anything is opened.
        if (path == null || !HostFilePolicy.pathAllowed(path)) {
            Log.i(TAG, "readFile refused: " + path);
            return null;
        }
        java.io.FileDescriptor fd = null;
        ParcelFileDescriptor dup = null;
        try {
            fd = Os.open(path, OsConstants.O_RDONLY | OsConstants.O_NOFOLLOW | OsConstants.O_CLOEXEC, 0);
            // The duplicate is what is handed out if the checks pass, and its number is the one
            // /proc/self/fd names (the original is closed at once below, so the descriptor is
            // not held twice).
            dup = ParcelFileDescriptor.dup(fd);
            StructStat stat = Os.fstat(dup.getFileDescriptor());
            String opened = Os.readlink("/proc/self/fd/" + dup.getFd());
            boolean regular = OsConstants.S_ISREG(stat.st_mode);
            if (!HostFilePolicy.allowedOpened(path, opened, regular, stat.st_size)) {
                // Where the descriptor leads is what tells an alias of the storage (another mount
                // namespace) from a swapped file, so it goes into the log.
                Log.i(TAG, "readFile refused: " + path + " (opened " + opened + ", regular=" + regular
                        + ", size=" + stat.st_size + ")");
                dup.close();
                return null;
            }
            ParcelFileDescriptor result = dup;
            dup = null;
            return result;
        } catch (ErrnoException e) {
            Log.w(TAG, "readFile failed: " + path + ": " + e);
            return null;
        } catch (IOException e) {
            Log.w(TAG, "readFile failed: " + path + ": " + e);
            return null;
        } finally {
            if (fd != null) {
                try {
                    Os.close(fd);
                } catch (ErrnoException ignored) {
                    // nothing left to do
                }
            }
            if (dup != null) {
                try {
                    dup.close();
                } catch (IOException ignored) {
                    // nothing left to do
                }
            }
        }
    }

    /** Allows the caller's package one of ALLOWED_APP_OPS, as the user can in Settings. */
    String allowAppOp(int callerUid, String pkg, String op) {
        if (pkg == null || !VdHostCore.isPackageOfUid(pkg, callerUid)) {
            throw new SecurityException(pkg + " is not a package of uid " + callerUid);
        }
        if (op == null || !ALLOWED_APP_OPS.contains(op)) {
            throw new IllegalArgumentException("op not allowed: " + op);
        }
        String result = VdHostCore.runCommand(null, "/system/bin/cmd", "appops", "set", pkg, op, "allow");
        Log.i(TAG, op + " for " + pkg + ": " + result);
        return result;
    }

    /** Lets a notification listener of the caller's package read the notifications. */
    String allowNotificationListener(int callerUid, String component) {
        ComponentName name = component == null ? null : ComponentName.unflattenFromString(component);
        if (name == null || !VdHostCore.isPackageOfUid(name.getPackageName(), callerUid)) {
            throw new SecurityException(component + " is not a component of a package of uid " + callerUid);
        }
        String result = VdHostCore.runCommand(null, "/system/bin/cmd", "notification", "allow_listener",
                name.flattenToString());
        Log.i(TAG, "notification listener " + name.flattenToString() + ": " + result);
        return result;
    }

    // ---------------------------------------------------------------------------------------
    // Obscuring opacity limit
    // ---------------------------------------------------------------------------------------

    private static final String OBSCURING_KEY = "maximum_obscuring_opacity_for_touch";

    /**
     * Sets Settings.Global maximum_obscuring_opacity_for_touch (the alpha above which the system
     * caps a not-touchable overlay window) to value, 0 to 1, or deletes it for null. Only that key.
     */
    String setObscuringOpacityLimit(int callerUid, String pkg, String value) {
        if (pkg == null || !VdHostCore.isPackageOfUid(pkg, callerUid)) {
            throw new SecurityException(pkg + " is not a package of uid " + callerUid);
        }
        String result;
        if (value == null) {
            result = VdHostCore.runCommand(null, "/system/bin/settings", "delete", "global", OBSCURING_KEY);
        } else {
            float f;
            try {
                f = Float.parseFloat(value);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("not a number: " + value);
            }
            if (!(f >= 0f && f <= 1f)) {
                throw new IllegalArgumentException("out of [0, 1]: " + value);
            }
            result = VdHostCore.runCommand(null, "/system/bin/settings", "put", "global", OBSCURING_KEY, value);
        }
        Log.i(TAG, OBSCURING_KEY + " = " + value + " for " + pkg + ": " + result);
        return result;
    }

    // ---------------------------------------------------------------------------------------
    // Double tap to wake, and the launcher's own WRITE_SECURE_SETTINGS (SecureSettingsPolicy)
    // ---------------------------------------------------------------------------------------

    /** Sets Settings.Secure double_tap_to_wake to "1" or "0", or deletes it for null. Only that key. */
    String setDoubleTapWake(int callerUid, String pkg, String value) {
        if (pkg == null || !VdHostCore.isPackageOfUid(pkg, callerUid)) {
            throw new SecurityException(pkg + " is not a package of uid " + callerUid);
        }
        String result = VdHostCore.runCommand(null, SecureSettingsPolicy.doubleTapWakeCommand(value));
        Log.i(TAG, SecureSettingsPolicy.DOUBLE_TAP_TO_WAKE + " = " + value + " for " + pkg + ": " + result);
        return result;
    }

    /**
     * Grants the caller's own package WRITE_SECURE_SETTINGS, so that it writes double_tap_to_wake
     * itself while no host runs. Only that permission, only for a package of the caller's uid.
     */
    String grantSecureSettings(int callerUid, String pkg) {
        if (pkg == null || !VdHostCore.isPackageOfUid(pkg, callerUid)) {
            throw new SecurityException(pkg + " is not a package of uid " + callerUid);
        }
        String result = VdHostCore.runCommand(null, SecureSettingsPolicy.grantCommand(pkg));
        Log.i(TAG, SecureSettingsPolicy.WRITE_SECURE_SETTINGS + " for " + pkg + ": " + result);
        return result;
    }

    // ---------------------------------------------------------------------------------------
    // Foreground app
    // ---------------------------------------------------------------------------------------

    private final Object mForegroundLock = new Object();
    private final List<IBinder> mForegroundWatchers = new ArrayList<>();
    private Handler mForegroundHandler;
    private Object mTaskService;
    private Method mUnregisterListener;
    private Listener mListener;
    private String mLastForeground;

    /**
     * Tells callback the app in front on the main display whenever it changes, from the system's
     * task stack: what the launcher's ForegroundAppTracker gets itself as system. Registering a
     * task stack listener and reading other apps' tasks need MANAGE_ACTIVITY_TASKS (STACKS before
     * Android 12) and REAL_GET_TASKS, which system and shell have.
     *
     * callback gets VdHostProtocol.FOREGROUND_CHANGED (one-way, the package as a String).
     */
    void watchForeground(IBinder callback) {
        if (callback == null) throw new IllegalArgumentException("callback is null");
        synchronized (mForegroundLock) {
            if (mForegroundWatchers.contains(callback)) return;
            if (mListener == null) registerListener();
            try {
                callback.linkToDeath(() -> removeWatcher(callback), 0);
            } catch (RemoteException e) {
                return;
            }
            mForegroundWatchers.add(callback);
            mLastForeground = null;     // the new watcher gets the current app at once
        }
        scheduleForegroundCheck();
    }

    /** Caller holds mForegroundLock. */
    private void registerListener() {
        try {
            HandlerThread t = new HandlerThread("vdhost-foreground");
            t.start();
            mForegroundHandler = new Handler(t.getLooper());
            Object service = VdHostCore.activityTasks();
            Class<?> listenerInterface = Class.forName("android.app.ITaskStackListener");
            Listener listener = new Listener();
            service.getClass().getMethod("registerTaskStackListener", listenerInterface)
                    .invoke(service, listener);
            mUnregisterListener = service.getClass()
                    .getMethod("unregisterTaskStackListener", listenerInterface);
            mTaskService = service;
            mListener = listener;
            Log.i(TAG, "task stack listener registered for the launcher's foreground app");
        } catch (Throwable t) {
            Throwable cause = t.getCause() != null ? t.getCause() : t;
            throw new IllegalStateException("task stack listener refused: " + cause);
        }
    }

    private void removeWatcher(IBinder callback) {
        synchronized (mForegroundLock) {
            mForegroundWatchers.remove(callback);
            if (!mForegroundWatchers.isEmpty() || mListener == null) return;
            try {
                mUnregisterListener.invoke(mTaskService, mListener);
            } catch (Throwable t) {
                Log.w(TAG, "unregisterTaskStackListener failed: " + t);
            }
            mListener = null;
            mForegroundHandler.getLooper().quitSafely();
            mForegroundHandler = null;
        }
    }

    private void scheduleForegroundCheck() {
        Handler h;
        synchronized (mForegroundLock) {
            h = mForegroundHandler;
        }
        if (h == null) return;
        h.removeCallbacks(mForegroundCheck);
        h.postDelayed(mForegroundCheck, FOREGROUND_DEBOUNCE_MS);
    }

    private final Runnable mForegroundCheck = this::reportForeground;

    private void reportForeground() {
        String pkg = topPackageOnMainDisplay();
        if (pkg == null) return;
        IBinder[] watchers;
        synchronized (mForegroundLock) {
            if (pkg.equals(mLastForeground)) return;
            mLastForeground = pkg;
            watchers = mForegroundWatchers.toArray(new IBinder[0]);
        }
        for (IBinder w : watchers) {
            Parcel data = Parcel.obtain();
            try {
                data.writeString(pkg);
                w.transact(VdHostProtocol.FOREGROUND_CHANGED, data, null, IBinder.FLAG_ONEWAY);
            } catch (Throwable t) {
                Log.w(TAG, "foreground report failed: " + t);
            } finally {
                data.recycle();
            }
        }
    }

    /** The package of the top task on the main display: the panes' tasks are on their own. */
    private static String topPackageOnMainDisplay() {
        try {
            List<Object> stacks = VdHostCore.stacksOn(VdHostCore.activityTasks(), 0);
            if (stacks == null) return null;
            for (Object info : stacks) {
                if (info == null || Boolean.FALSE.equals(visibleOf(info))) continue;
                Object top = Hidden.readField(info, "topActivity");
                if (top instanceof ComponentName) return ((ComponentName) top).getPackageName();
            }
        } catch (Throwable t) {
            Log.w(TAG, "reading the top task failed: " + t);
        }
        return null;
    }

    /** RootTaskInfo (Android 12+) has isVisible, StackInfo visible; null when neither. */
    private static Boolean visibleOf(Object info) {
        Object v = Hidden.readField(info, "isVisible");
        if (v == null) v = Hidden.readField(info, "visible");
        return v instanceof Boolean ? (Boolean) v : null;
    }

    /** Called on binder threads. */
    private final class Listener extends TaskStackListener {
        @Override
        public void onTaskStackChanged() {
            scheduleForegroundCheck();
        }

        @Override
        public void onTaskMovedToFront(ActivityManager.RunningTaskInfo taskInfo) {
            scheduleForegroundCheck();
        }

        /** Android 8-9 pass the task id only. */
        public void onTaskMovedToFront(int taskId) {
            scheduleForegroundCheck();
        }
    }
}
