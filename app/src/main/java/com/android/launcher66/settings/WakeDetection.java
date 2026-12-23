package com.android.launcher66.settings;

import com.android.launcher66.HomePrefs;
import com.android.launcher66.SysCalls;
import android.app.ActivityManager;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;

import com.android.launcher66.ColdStart;
import com.android.launcher66.DefaultDisplayTask;
import com.android.launcher66.HomeFrontGuard;
import com.android.launcher66.Launcher;
import com.android.launcher66.LauncherApplication;
import com.android.launcher66.ServiceIntentGate;
import com.android.launcher66.StartNotices;
import com.android.launcher66.perf.BaselineProfileCompiler;
import com.android.recycler.AppListDialogFragment;
import com.syu.util.HostAwait;
import com.syu.util.WindowHost;
import com.syu.util.WindowHostVdClient;
import com.syu.util.WindowUtil;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the launcher does when the device goes to sleep and when it wakes up, for the whole
 * process. When either happens is decided by WakeSignals.
 *
 * <p>This was WakeDetectionService, and it lived only as long as that service, which was not long
 * enough. Launcher.onDestroy() stopped it on every recreation of the activity (a change of the
 * night mode or of the language is one) and nothing started it again until the process was
 * restarted. Without system privileges (the standard build, also used on FYT units that refuse the
 * system build) Android stops a background service about a minute after the app has left the
 * screen, and refuses to start one from the background. Either way the next wakes went by with
 * nothing handled: no logcat capture, no home screen in front, no panes. Now it is created with
 * the process (LauncherApplication.onCreate()) and lives as long as the process; the service only
 * helps to keep the process up, see WakeDetectionService.
 */
public final class WakeDetection implements WakeSignals.Listener {

    private static WakeDetection sInstance;   // main thread

    private final Context app;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final WakeSignals signals;
    private SharedPreferences mPrefs;

    private static final Object sServiceRunningCacheLock = new Object();
    private static final Map<String, Boolean> sServiceRunningCache = new HashMap<>();
    private static final Map<String, Long> sServiceRunningCacheTime = new HashMap<>();
    private static final long SERVICE_RUNNING_CACHE_MS = 15000L;
    private static final String TAG = "WakeDetection";
    private static final long DISPLAY_ON_DEBOUNCE_MS = 2500L;
    public static final String ACTION_WAKE_REFRESH = "com.android.launcher66.action.WAKE_REFRESH";
    private long lastDisplayOnHandledMs = 0L;
    /** elapsedRealtime of the last sleep signal, 0 before the first one; see skipPipWork(). */
    private static volatile long sSleepElapsedMs;
    private static volatile long sSkipLoggedForSleep;
    /** PiP work is left alone this long after the sleep signal; see skipPipForSleep(). */
    private static final long PIP_SKIP_AFTER_SLEEP_MS = 30_000L;

    /**
     * Whether the PiP work started now is for a device that is going to sleep. After ACC off the
     * ROM sends CloseSystemDialogs, which moves the launcher to its default screen and so through
     * Workspace.onPageBeginMoving()/onPageEndMoving(): removePinnedPip(), then openPinnedPip(),
     * and a startMapPip from the pause (capture 26-10-2026 19:43:28-35: nothing in those paths
     * asked whether the device was asleep, the panes went up and down for a screen that was off).
     * Limited to PIP_SKIP_AFTER_SLEEP_MS, so a wake that was missed cannot keep PiP away for good.
     */
    static boolean skipPipForSleep(boolean asleep, long sinceSleepMs) {
        return asleep && sinceSleepMs < PIP_SKIP_AFTER_SLEEP_MS;
    }

    /** For WindowUtil: true when the PiP work should be skipped (one line in the log per sleep). */
    public static boolean skipPipWork(String what) {
        long at = sSleepElapsedMs;
        long since = at > 0L ? SystemClock.elapsedRealtime() - at : Long.MAX_VALUE;
        if (!skipPipForSleep(sAsleep, since)) return false;
        if (sSkipLoggedForSleep != at) {
            sSkipLoggedForSleep = at;
            Log.i(TAG, "PiP work skipped, " + since / 1000L + " s after the sleep signal (" + what + ")");
        }
        return true;
    }

    /** elapsedRealtime of the last wake that was handled, 0 before the first one; see msSinceWake(). */
    private static volatile long sWakeElapsedMs;

    /** Milliseconds since the last wake was handled, -1 when there has been none in this process. */
    public static long msSinceWake() {
        long at = sWakeElapsedMs;
        return at > 0L ? SystemClock.elapsedRealtime() - at : -1L;
    }

    /** Within 16 s of a wake the 7870 went through the home intent six times (log 26-10-2026 19:45:55). */
    private static final long OWN_HOME_AFTER_WAKE_MS = 20_000L;

    /**
     * Whether Home may have been pressed by the FYT unit itself: com.syu.ms does it about a second after the sleep signal,
     * the 7870 again after a wake. Of a unit asleep for longer only a touch says that a wake was missed.
     */
    static boolean ownHomePress(boolean asleep, long sinceSleepMs, boolean touchedSinceSleep, long sinceWakeMs) {
        return skipPipForSleep(asleep, sinceSleepMs) || asleep && !touchedSinceSleep
                || sinceWakeMs >= 0L && sinceWakeMs < OWN_HOME_AFTER_WAKE_MS;
    }

    /** The same now, for HomeButton. */
    public static boolean ownHomePress() {
        long at = sSleepElapsedMs;
        return ownHomePress(sAsleep, SystemClock.elapsedRealtime() - at, HomeFrontGuard.userActedSince(at), msSinceWake());
    }

    /**
     * With LAUNCHER_HOME_WAKE on, the app com.syu.ms opens again at the wake (see
     * restoreCandidates) is sent back behind the launcher if it comes up within this, and nothing
     * says the user opened it (HomeFrontGuard). In the captures it came 0.5-1 s after ACC on;
     * anything later, or anything else, is taken for the user's -- a button on the steering wheel
     * opens apps without a touch, through com.syu.ms.
     */
    private static final long WAKE_RESTORE_MS = 3000L;
    /**
     * At once: the launcher is in front at the wake (the ROM and the sleep's home press put it
     * there), and the guard has to see it before anything comes up -- see
     * HomeFrontGuard.pullBackTarget().
     */
    private static final long WAKE_FRONT_FIRST_CHECK_MS = 0L;
    /**
     * With LAUNCHER_HOME_WAKE on, the launcher is moved to the front after a sleep, so that it is
     * the app com.syu.ms takes for the top one when the MCU goes off and opens again at the wake.
     * Twice: the later one alone was lost whenever the SoC suspended within its delay.
     *
     * <p>The first one before the MCU goes off, 0.8-1 s after ACC off in the captures: com.syu.ms
     * notes its top app right then (12-10-2026 21:11:31.884 ACC off, 21:11:32.894 "MCU OFF
     * sTopAppWhenMcuOff: com.google.android.apps.maps"), from getRunningTasks(1), the panes'
     * tasks included. With the home screen in front that was always the pane app resumed last,
     * which it then opened full screen at the wake, out of its pane. Moving the launcher's task
     * to the front makes it the top one there (21:13:22.228, and com.syu.ms's "newPackage =
     * com.android.launcher66" 0.2 s later), but at 1.5 s that came after the MCU had gone off.
     */
    private static final long SLEEP_HOME_EARLY_MS = 300L;
    private static final long SLEEP_HOME_MS = 5000L;
    /**
     * Delays between successive "is PiP actually up?" checks after a wake, in ms.
     * Total budget here is ~13 s, which comfortably covers a slow cold resume.
     */
    private static final long[] PIP_ENSURE_DELAYS_MS = { 2500L, 1500L, 2000L, 3000L, 4000L };
    /**
     * Cheap re-checks while the launcher is in no state to open PiP.
     *
     * After a long sleep the launcher may still be starting, or get pushed straight back to onStop
     * by whatever the ROM brings up on wake. openPip() then returns without doing anything -- it
     * never even reaches its own log line -- so every one of the five attempts above was spent on a
     * launcher that could not act on them. In one capture all five burned between 15.1 s and 25.7 s,
     * "gave up after 5 attempts" followed, and the panes only came back at 32.6 s when
     * onWorkspaceShown() happened to fire. Those 21 seconds are exactly the window in which another
     * app can end up fullscreen with nothing to put it back into a pane.
     */
    private static final int MAX_PIP_ENSURE_LAUNCHER_WAITS = 20;
    private static final long PIP_ENSURE_LAUNCHER_WAIT_MS = 700L;
    private int pipEnsureLauncherWaits = 0;
    /** Same idea for a rebuild that is under way; bounded so a dead rebuild cannot stall us. */
    private static final int MAX_PIP_ENSURE_REBUILD_WAITS = 12;
    private int pipEnsureRebuildWaits = 0;

    /**
     * Bumped whenever a new wake starts an ensure loop, or the screen goes off. Any attempt from
     * an older generation aborts -- this is what stops a queued openPip() from firing after the
     * device has already gone back to sleep.
     */
    private int pipEnsureGeneration = 0;

    /**
     * The wait of the ensure loop for a VD host that is on its way, one per generation; see
     * hostWait(). Waiting does not use up an attempt: before this, all five went on a launcher
     * whose panes had no host to run them (openPip() returns without a word then), and "gave up
     * after 5 attempts" followed on the 7870, where Shizuku comes minutes after a boot.
     */
    private HostAwait.Handle pipHostWait;
    private int pipHostWaitGeneration = -1;
    private int pipNoHostLoggedGeneration = -1;

    /** What the ensure loop does about the VD host of the panes. */
    enum HostWait {
        /** Not about the host: panes that are not VD ones, or a host that is there. */
        NONE,
        /** The panes await a host that is on its way: wait for it, without using an attempt. */
        WAIT,
        /** The panes await a host and none is expected (no Shizuku, no module): nothing to do. */
        NO_HOST
    }

    static HostWait hostWait(boolean vdPanesConfigured, boolean panesAwaitHost, boolean hostExpected) {
        if (!vdPanesConfigured || !panesAwaitHost) return HostWait.NONE;
        return hostExpected ? HostWait.WAIT : HostWait.NO_HOST;
    }

    /**
     * Whether the settings have a pane that is a VD view (and so needs the host): the dual, first
     * and second ones, and the third and fourth ones unless they are pinned (a pinned one is a
     * system window, see isPipUp()).
     */
    static boolean vdPanesConfigured(boolean dual, boolean first, boolean second,
                                     boolean third, boolean thirdPinned,
                                     boolean fourth, boolean fourthPinned) {
        return dual || first || second || (third && !thirdPinned) || (fourth && !fourthPinned);
    }

    private void cancelPipHostWait() {
        if (pipHostWait != null) {
            pipHostWait.cancel();
            pipHostWait = null;
        }
    }

    /** At most one repair pass per wake -- a repair loop would be worse than the symptom. */
    private boolean repairUsed = false;

    /**
     * At most one cold reset per wake as well. restartPip() starts a fresh ensure loop after the
     * reset while repairUsed stays set, so without this a pane that stays unhealthy was
     * cold-reset again every few seconds until the next sleep.
     */
    private boolean coldResetUsed = false;

    /**
     * Bumped on every handled wake and on every sleep. Delayed widget bar work checks it, so
     * nothing queued by one wake runs after the device has gone back to sleep. Kept separate
     * from pipEnsureGeneration, which restartPip() bumps again within the same wake.
     */
    private volatile int wakeGeneration = 0;
    private static final long WIDGET_BAR_WAKE_FIRST_MS = 2000L;
    /** A long sleep ends in a cold PiP reset, and the layout settles well after the first pass. */
    private static final long WIDGET_BAR_WAKE_SECOND_MS = 6000L;

    /**
     * The app in front when the device went to sleep ("" = the home screen), null if unknown. With
     * LAUNCHER_HOME_WAKE off it is put back after the wake, see ColdStart.bringBackLastApp().
     */
    private String appBeforeSleep;
    /**
     * What com.syu.ms will open again at the wake, noted when the device went to sleep and again
     * when the MCU goes off (onMcuOff()): the app it takes for the top one when the MCU goes off,
     * from getRunningTasks(1) with the panes' tasks
     * (capture 09-10-2026: sTopAppWhenMcuOff Maps, a pane, with the home screen in front), and
     * the app in front on the main display. Empty: the launcher, nothing to expect. Null: not known
     * (no system privileges, or the sleep was not seen).
     */
    private Set<String> restoreCandidates;
    /**
     * What was in front on the main display when the device went to sleep: its package, "" for
     * the home screen, null if not known. With LAUNCHER_HOME_WAKE off that is what the wake is to
     * show again, whoever opens it.
     */
    private String frontAtSleep;
    /** elapsedRealtime() of the last sleep. */
    private long sleepElapsed;
    /** From the sleep to the wake handling; see isAsleep(). */
    private static volatile boolean sAsleep;

    /**
     * Whether the device is asleep. The ROM brings the home screen up by itself after ACC off
     * (capture 09-10-2026 00:53:11, 1 s after it), which is not the user's last app.
     */
    public static boolean isAsleep() {
        return sAsleep;
    }

    /**
     * Main thread, once per process: from LauncherApplication.onCreate(), and from
     * WakeDetectionService, which does nothing if it is already running.
     */
    public static void start(Context context) {
        if (sInstance != null) {
            return;
        }
        sInstance = new WakeDetection(context.getApplicationContext());
        sInstance.signals.start();
    }

    private WakeDetection(Context app) {
        this.app = app;
        // Set before any signal can arrive: the very first one can be a sleep.
        mPrefs = HomePrefs.of(app);
        signals = new WakeSignals(app, this);
    }

    /** Never returns null; see the constructor. */
    private SharedPreferences getPrefs() {
        SharedPreferences prefs = mPrefs;
        if (prefs == null) {
            prefs = HomePrefs.of(LauncherApplication.sApp);
            mPrefs = prefs;
        }
        return prefs;
    }

    @Override
    public void onWake(String source) {
        Helpers helpers = new Helpers();
        final SharedPreferences prefs = getPrefs();
        helpers.setDisplayStateBoolean(true);
        // elapsedRealtime, not uptimeMillis: the latter stops while the SoC is suspended,
        // so after a real sleep "now" was still within DISPLAY_ON_DEBOUNCE_MS of the
        // previous wake and this returned before doing anything at all -- no cold reset, no
        // PiP ensure, and no "Device awakened from sleep" in the log, because the logcat
        // capture is started further down in this same block.
        long now = SystemClock.elapsedRealtime();
        if (lastDisplayOnHandledMs > 0L
                && now - lastDisplayOnHandledMs < DISPLAY_ON_DEBOUNCE_MS) {
            Log.i(TAG, "Ignoring duplicate display-on event after " + (now - lastDisplayOnHandledMs) + " ms");
            return;
        }
        boolean logcatBoolean = prefs.getBoolean(Keys.LOGCAT_SERVICE_WAKE,
                LogcatDefaults.on(LauncherApplication.sApp));
        if (logcatBoolean) {
            LogcatWorker.get().startForWake(LauncherApplication.sApp);
        }
        // The car may have lost the request its fuel screen needs
        CanbusService.resendRequestAfterWake();
        lastDisplayOnHandledMs = now;
        sWakeElapsedMs = now;
        sAsleep = false;
        repairUsed = false;
        coldResetUsed = false;
        final int wakeGen = ++wakeGeneration;
        Log.i(TAG, "Device awakened from sleep (" + source + ")");
        // Baseline Profile: a wake is a usage session (ACTION_SCREEN_ON is not delivered
        // on FYT, so BaselineProfileCompiler cannot detect it on its own).
        BaselineProfileCompiler.onDeviceWake(LauncherApplication.sApp);

        // The panes from before the suspend are still in the view hierarchy and report
        // themselves as visible, but their VirtualDisplays did not survive. Without this
        // the debounce sees "same layout, panes on screen" and skips the rebuild entirely,
        // which is why PiP came back after a short sleep but not after a long one.
        WindowUtil.invalidateOpenPipDebounce();

        boolean homeOnWake = prefs.getBoolean(Keys.LAUNCHER_HOME_WAKE, true);
        if (WakeSignals.RESTART.equals(source) && !signals.restartAtTheWake()) {
            // The process was started during the sleep, and the display was on already: that wake
            // may have been long ago, and the user busy with an app since -- nothing here says.
            Log.i(TAG, "Started after the wake, nothing brought to the front");
        } else {
            if (!homeOnWake && appBeforeSleep != null) {
                // As with the stock launcher, the app that was in front before the sleep.
                final String before = appBeforeSleep;
                postForGeneration(wakeGen, () -> ColdStart.bringBackLastApp(app, before, 0L), 0);
            }
            if (LauncherApplication.isFytDevice()) watchForRestore(homeOnWake);
        }
        // Everything delayed here belongs to this wake only; see postForGeneration().
        postForGeneration(wakeGen, this::dismissAppListDialog, 500);
        postForGeneration(wakeGen, () -> sendWakeRefresh("early"), 900);
        postForGeneration(wakeGen, () -> sendWakeRefresh("late"), 1800);
        long lastSleepTimestamp = prefs.getLong("sleep_timestamp", -1L);

        if (lastSleepTimestamp > 0) {
            long currentTime = System.currentTimeMillis();
            long diff = currentTime - lastSleepTimestamp;

            // The wall clock is corrected shortly after a wake
            if (diff < 0) {
                Log.w(TAG, "Sleep duration negative (" + diff + " ms), clock stepped; treating as long sleep");
                diff = Long.MAX_VALUE;
            }

            // 10 minutes = 10 * 60 * 1000 ms
            if (diff > 10 * 60 * 1000) {
                Log.i(TAG, "Sleep duration exceeded 10 minutes: " + diff + " ms");
                SessionPrefs.get().edit().clear().apply();
            }
        }
        if (prefs.getBoolean(Keys.NIGHT_MODE, false)) {
            // Right away, from the stored times: the full refresh below comes ~14 s later.
            DayNightBrightness.applyForSavedTimes(LauncherApplication.sApp, "wake");
            // A sleep within these 10 s has already stopped the service and cancelled its
            // SunTask; it must not be started again behind that sleep's back.
            postForGeneration(wakeGen, () -> {
                Intent nightModeServiceIntent = new Intent(LauncherApplication.sApp, NightModeService.class);
                ServiceIntentGate.startIfAvailable(LauncherApplication.sApp, nightModeServiceIntent, "wake night mode");
            }, 10000);
        }

        // The creator's PiPs: none with the stock layout, whatever "Display PiP" says there (D-85, D-131)
        boolean userMap = HomePrefs.wrap(prefs).creatorOn() && prefs.getBoolean(Keys.DISPLAY_PIP, true);
        if (userMap) {
            restartPip();
        } else {
            // PiP disabled in settings -- make sure nothing from an earlier wake reopens it.
            pipEnsureGeneration++;
            cancelPipHostWait();
        }

        // "Start on wake": its apps once the wake's own work is done; a sleep in between stops them (WakeAutostartPlan)
        if (WakeAutostartPlan.runs(WakeSignals.RESTART.equals(source))) {
            final String frontBefore = frontAtSleep != null ? frontAtSleep : appBeforeSleep;
            postForGeneration(wakeGen, () -> ColdStart.startForWake(LauncherApplication.sApp, homeOnWake,
                    frontBefore, () -> wakeGen == wakeGeneration), WakeAutostartPlan.FIRST_MS);
        }

        boolean widgetBar = prefs.getBoolean(Keys.USER_LAYOUT, false);
        // The weather is asked for only when the bar shows it (LauncherWeather checks the same
        // rule again, and creates no manager otherwise)
        boolean weatherShown = !prefs.getBoolean(Keys.WIDGET_BAR_NO_WEATHER, false);
        if (widgetBar) {
            // Called directly, not only through ACTION_WAKE_REFRESH: the launcher's
            // receiver is unregistered while it is stopped, so the broadcast can be lost.
            handler.postDelayed(() -> {
                if (wakeGen != wakeGeneration) return;   // device went back to sleep
                Launcher launcher = Launcher.getLauncher();
                if (launcher != null) {
                    if (weatherShown) {
                        launcher.updateWeather();
                    }
                    launcher.onDeviceWake("wakeService+" + WIDGET_BAR_WAKE_FIRST_MS);
                }
            }, WIDGET_BAR_WAKE_FIRST_MS);
            handler.postDelayed(() -> {
                if (wakeGen != wakeGeneration) return;
                Launcher launcher = Launcher.getLauncher();
                if (launcher != null) {
                    launcher.onDeviceWake("wakeService+" + WIDGET_BAR_WAKE_SECOND_MS);
                }
            }, WIDGET_BAR_WAKE_SECOND_MS);
        }
        // A process started during the sleep counts this wake itself once its start is over (StartNotices.start)
        if (!WakeSignals.RESTART.equals(source)) StartNotices.onWake();
    }

    @Override
    public void onSleep(String source) {
        Helpers helpers = new Helpers();
        // The prefs used to be read here before they were assigned, which crashed on the first
        // sleep after every (re)start of the service.
        final SharedPreferences prefs = getPrefs();
        lastDisplayOnHandledMs = 0L;
        Log.i(TAG, "Device put to sleep (" + source + ")");
        sleepElapsed = SystemClock.elapsedRealtime();
        // Nothing is pulled to the front any more until the next wake asks for it.
        HomeFrontGuard.reset("device asleep");
        // Now, before the panes go below: their tasks are what com.syu.ms may take for the top app.
        // Noted again when the MCU goes off, see onMcuOff().
        frontAtSleep = mainDisplayFront();
        restoreCandidates = LauncherApplication.isFytDevice() ? topAppsForRestore("at the sleep") : null;
        // Noted by ForegroundAppTracker, which needs system privileges.
        appBeforeSleep = ForegroundAppTracker.isActive() ? ColdStart.lastApp(app) : null;
        sSleepElapsedMs = SystemClock.elapsedRealtime();
        sAsleep = true;
        HeadlightNightMode.onSleep();
        // The automatic canbus code check stops with the drive
        CanbusService.onSleep();
        // Baseline Profile: a compilation still waiting for its delay would otherwise
        // fire right into the busy first seconds after the next wake.
        BaselineProfileCompiler.onDeviceSleep();

        // Kill any ensure loop still in flight. Without this a wake followed quickly by a
        // sleep leaves a queued openPip() that fires with the screen already off.
        pipEnsureGeneration++;
        cancelPipHostWait();
        // Same for everything else the last wake queued (widget bar, night mode, ...).
        // Bumped before anything is posted below, so that the next wake cancels it in turn.
        final int sleepGen = ++wakeGeneration;

        if (prefs.getBoolean(Keys.LAUNCHER_HOME_WAKE, true)) {
            // Move task to front to leave it as the last top app
            // FYT often runs full screen the last top app
            // Dropped if a wake comes first: if the SoC suspends within these delays, the
            // rest of them only runs out after the next wake (see postForGeneration).
            postForGeneration(sleepGen, this::pressHomeButtonAfterSleep, SLEEP_HOME_EARLY_MS);
            postForGeneration(sleepGen, this::pressHomeButtonAfterSleep, SLEEP_HOME_MS);
        } else if (LauncherApplication.isFytDevice() && "".equals(frontAtSleep)) {
            postForGeneration(sleepGen, this::keepHomeScreenTopAfterSleep, SLEEP_HOME_EARLY_MS);
        }

        WindowUtil.removePip();
        // The panes are down on purpose; a watchdog armed before the sleep signal must not bring
        // them back up (it also checks skipPipWork() itself, for one armed after it).
        Launcher sleepingLauncher = Launcher.getLauncher();
        if (sleepingLauncher != null) sleepingLauncher.cancelPipWatchdog();

        long sleepTimestamp = System.currentTimeMillis();
        prefs.edit().putLong("sleep_timestamp", sleepTimestamp).apply();

        helpers.setDisplayStateBoolean(false);

        // Always, not only when the (cached) check below says NightModeService is running:
        // the DayNightMode job starts its SunTask without the service.
        NightModeService.cancelSunTask();
        // A sunrise/sunset job left pending over the sleep fires late, right after the next
        // wake, next to the refresh NightModeService does on every wake anyway. That is how an
        // already correct wallpaper got set a second time (day -> black -> day). The wake
        // refresh schedules the next job, so nothing is lost by dropping it here.
        SunTask.cancelScheduledJob(LauncherApplication.sApp);

        if (isServiceRunning(NightModeService.class)) {
            handler.postDelayed(() -> {
                Intent nightModeIntent = new Intent(LauncherApplication.sApp, NightModeService.class);
                SysCalls.stopService(LauncherApplication.sApp, nightModeIntent);  
            }, 100);  // Small delay ensures onCancelled() completes    
        }     
    }

    /**
     * com.syu.ms notes the app it opens again at the wake right after this, from the same view
     * the launcher has here: noted again, so that the wake expects just that app. After the home
     * press at SLEEP_HOME_EARLY_MS it is the launcher, i.e. nothing ("MCU OFF sTopAppWhenMcuOff: "
     * empty in the captures of 12-10-2026 21:47-21:49), and an app the user opens soon after the
     * wake is no longer taken for the one com.syu.ms opens again. Not known on a device without
     * com.syu.ms, nor before the first sleep this process sees.
     */
    @Override
    public void onMcuOff() {
        if (!sAsleep || !LauncherApplication.isFytDevice()) {
            return;
        }
        Set<String> candidates = topAppsForRestore("when the MCU went off");
        if (candidates != null) {
            restoreCandidates = candidates;
        }
    }

    /** See frontAtSleep. Main thread. */
    private String mainDisplayFront() {
        if (!HomeFrontGuard.seesOtherTasks(app)) {
            return null;
        }
        try {
            ActivityManager am = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
            ComponentName top = am != null ? DefaultDisplayTask.topActivity(am) : null;
            if (top == null) {
                return null;
            }
            return top.getPackageName().equals(app.getPackageName()) ? "" : top.getPackageName();
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot read the app in front: " + e);
            return null;
        }
    }

    /** See restoreCandidates. Main thread, at the sleep and when the MCU goes off. */
    @SuppressWarnings("deprecation")
    private Set<String> topAppsForRestore(String when) {
        if (!HomeFrontGuard.seesOtherTasks(app)) {
            return null;
        }
        try {
            ActivityManager am = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) {
                return null;
            }
            Set<String> candidates = new HashSet<>();
            List<ActivityManager.RunningTaskInfo> tasks = am.getRunningTasks(1);
            if (tasks != null && !tasks.isEmpty() && tasks.get(0).topActivity != null) {
                candidates.add(tasks.get(0).topActivity.getPackageName());
            }
            ComponentName main = DefaultDisplayTask.topActivity(am);
            if (main != null) {
                candidates.add(main.getPackageName());
            }
            candidates.remove(app.getPackageName());
            Log.i(TAG, "Expected to be opened again at the wake, " + when + ": "
                    + (candidates.isEmpty() ? "nothing (home screen)" : candidates));
            // Kept for a restart: com.syu.ms may open it again then as well, see ColdStart.
            ColdStart.noteMcuOffApps(app, candidates);
            return candidates;
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot read the top task " + when + ": " + e);
            return null;
        }
    }

    private boolean isServiceRunning(Class<? extends Service> serviceClass) {
        if (serviceClass == NightModeService.class) {
            return NightModeService.isRunning();   // see Launcher.isServiceRunning()
        }
        String serviceName = serviceClass.getName();
        long now = SystemClock.uptimeMillis();
        synchronized (sServiceRunningCacheLock) {
            Long checkedAt = sServiceRunningCacheTime.get(serviceName);
            Boolean running = sServiceRunningCache.get(serviceName);
            if (checkedAt != null && running != null && now - checkedAt < SERVICE_RUNNING_CACHE_MS) {
                return running;
            }
        }

        ActivityManager activityManager = (ActivityManager) LauncherApplication.sApp.getSystemService(Context.ACTIVITY_SERVICE);
        boolean isRunning = false;
        if (activityManager != null) {
            List<ActivityManager.RunningServiceInfo> runningServices = activityManager.getRunningServices(Integer.MAX_VALUE);
            for (ActivityManager.RunningServiceInfo service : runningServices) {
                if (serviceName.equals(service.service.getClassName())) {
                    isRunning = true;
                    break;
                }
            }
        }
        setServiceRunningCache(serviceClass, isRunning);
        return isRunning;
    }

    private static void setServiceRunningCache(Class<? extends Service> serviceClass, boolean isRunning) {
        synchronized (sServiceRunningCacheLock) {
            String serviceName = serviceClass.getName();
            sServiceRunningCache.put(serviceName, isRunning);
            sServiceRunningCacheTime.put(serviceName, SystemClock.uptimeMillis());
        }
    }

    /**
     * com.syu.ms relaunches its last top app within a second of the wake, and a PiP app restored
     * fullscreen keeps the launcher paused -- and the panes unbuilt -- until something pushes it
     * back. That app -- the one noted when the MCU went off, see restoreCandidates -- is sent back
     * behind what is to be in front, and only if the user did not open it meanwhile (see
     * HomeFrontGuard): the home screen with LAUNCHER_HOME_WAKE on, with it off the app in front at
     * the sleep, whose coming back is what the wake is for. With the home press before the MCU
     * goes off com.syu.ms usually takes the launcher, and nothing is watched for.
     *
     * <p>Nothing else is moved to the front here: the move 500 ms after the wake that did ran 2 s
     * late, after the first frame (captures 12-10-2026), and covered the car info page the user
     * had opened with a steering wheel button meanwhile. Not known (no system privileges, a
     * process started during the sleep): nothing is watched for. Never "any app": a button can
     * open any app, and nothing of it is seen.
     */
    private void watchForRestore(boolean homeOnWake) {
        Set<String> expected = restoreToWatch(restoreCandidates, homeOnWake, frontAtSleep);
        if (expected.isEmpty()) {
            Log.i(TAG, "Nothing expected to be opened again after the wake");
            return;
        }
        if (HomeFrontGuard.isAnotherHomeDefault(app)) {
            return;
        }
        HomeFrontGuard.expect(expected, WAKE_RESTORE_MS, "opened again after the wake");
        HomeFrontGuard.start(app, "Wake", WAKE_FRONT_FIRST_CHECK_MS,
                HomeFrontGuard.FAST_CHECK_INTERVAL_MS);
    }

    /**
     * See watchForRestore(): what com.syu.ms may open again and is to be sent back. candidates and
     * frontAtSleep as restoreCandidates and frontAtSleep; never null.
     */
    static Set<String> restoreToWatch(Set<String> candidates, boolean homeOnWake, String frontAtSleep) {
        Set<String> expected = new HashSet<>();
        if (candidates == null || (!homeOnWake && frontAtSleep == null)) {
            return expected;                // not known what com.syu.ms takes, or what is to be in front
        }
        expected.addAll(candidates);
        if (!homeOnWake) {
            expected.remove(frontAtSleep);  // its coming back is what the wake is for
        }
        return expected;
    }

    /**
     * LAUNCHER_HOME_WAKE off, the home screen in front at the sleep: the launcher's task is moved
     * to the front once more. Nothing changes on the screen, but the launcher becomes the top app
     * com.syu.ms notes when the MCU goes off, rather than the pane app resumed last ("MCU OFF
     * sTopAppWhenMcuOff: com.google.android.apps.maps" with the home screen in front, capture
     * 13-10-2026 00:31:21), which it may open full screen at the wake. Not when anything else is in
     * front by now, nor when the user has acted since the sleep.
     */
    private void keepHomeScreenTopAfterSleep() {
        if (HomeFrontGuard.userActedSince(sleepElapsed)) {
            Log.i(TAG, "Home screen not kept on top: the user has acted since the sleep");
            return;
        }
        Launcher launcher = Launcher.getLauncher();
        if (launcher == null || launcher.isDestroyed() || launcher.isFinishing()
                || !"".equals(mainDisplayFront())) {
            Log.i(TAG, "Home screen not kept on top: not in front any more");
            return;
        }
        try {
            ActivityManager am = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                am.moveTaskToFront(launcher.getTaskId(), 0);
                Log.i(TAG, "Home screen kept as the top app for com.syu.ms");
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "Home screen not kept on top: " + e);
        }
    }

    /**
     * pressHomeButton() for the sleep. Not when the user has touched the screen or pressed a
     * button since: with ACC off the screen of some units stays on, and they are still in use.
     */
    private void pressHomeButtonAfterSleep() {
        if (HomeFrontGuard.userActedSince(sleepElapsed)) {
            Log.i(TAG, "pressHomeButton: the user has acted since the sleep, left as it is");
            return;
        }
        pressHomeButton();
    }

    /**
     * Brings the launcher to the front.
     *
     * The HOME intent below is NOT harmless when the launcher is already running. With setClass()
     * plus FLAG_ACTIVITY_NEW_TASK the system answered START_SUCCESS and built a second
     * ActivityRecord instead of reusing the existing one -- the launcher was destroyed and
     * recreated a couple of seconds into the wake. The pane rebuild that had already started was
     * torn down with it, and everything had to be done again on the new instance, which is the
     * ~3.5 s of wasted work before the apps in the panes even began to load.
     *
     * When the launcher is alive, moving its task to the front does the same job without a relaunch.
     */
    public void pressHomeButton() {
        Launcher launcher = Launcher.getLauncher();
        if (launcher != null && !launcher.isDestroyed() && !launcher.isFinishing()) {
            try {
                ActivityManager am = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
                if (am != null) {
                    am.moveTaskToFront(launcher.getTaskId(), 0);
                    Log.i(TAG, "pressHomeButton: launcher already alive, moved its task to front");
                    return;
                }
            } catch (Throwable t) {
                Log.w(TAG, "pressHomeButton: moveTaskToFront failed, falling back to HOME intent", t);
            }
        }

        // Without the activity, this process may well outlive the launcher being the home app
        // (its services keep it up): another home app that is the default is left alone.
        if (HomeFrontGuard.isAnotherHomeDefault(app)) {
            Log.i(TAG, "pressHomeButton: another home app is the default, nothing to do");
            return;
        }
        Intent homeIntent = new Intent(Intent.ACTION_MAIN);
        homeIntent.addCategory(Intent.CATEGORY_HOME);
        // RESET_TASK_IF_NEEDED so an existing home task is reused rather than replaced.
        homeIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        homeIntent.setClass(app, Launcher.class);
        app.startActivity(homeIntent);
    }

    public void dismissAppListDialog() {
        Launcher launcher = Launcher.getLauncher();
        if (launcher == null) return;
        FragmentManager fm = launcher.getSupportFragmentManager();
        DialogFragment dialog = (DialogFragment) fm.findFragmentByTag(AppListDialogFragment.TAG);
        if (dialog != null && dialog.isAdded()) {
            dialog.dismissAllowingStateLoss();
            Log.i(TAG, "AppListDialogFragment dismissed on wake-up");
            Helpers helpers = new Helpers();
            helpers.setListOpen(false);
            Intent intentClose = new Intent(Keys.LIST_CLOSE);
            SysCalls.sendBroadcast(LauncherApplication.sApp, intentClose);
        }
    }

    private void sendWakeRefresh(String phase) {
        Intent intent = new Intent(ACTION_WAKE_REFRESH);
        intent.putExtra("phase", phase);
        SysCalls.sendBroadcast(LauncherApplication.sApp, intent);
    }

    /**
     * Runs task after delayMs, unless a wake or a sleep has happened since the generation was
     * taken (both bump wakeGeneration). The handler counts uptimeMillis(), which stops while the
     * SoC is suspended, so a task posted shortly before a suspend otherwise runs only after the
     * next wake, in the middle of that wake's own work.
     */
    private void postForGeneration(final int generation, final Runnable task, long delayMs) {
        handler.postDelayed(() -> {
            if (generation == wakeGeneration) {
                task.run();
            }
        }, delayMs);
    }

    /**
     * Makes sure PiP really comes back after a wake, instead of firing one openPip() and hoping.
     *
     * Each attempt first asks whether PiP is already healthy; only if it is not does it call
     * openPip() again. WindowUtil has its own debounce, so a redundant call while everything is
     * already on screen costs nothing.
     */
    public void restartPip() {
        final int generation = ++pipEnsureGeneration;
        cancelPipHostWait();
        pipEnsureLauncherWaits = 0;
        pipEnsureRebuildWaits = 0;
        schedulePipEnsureAttempt(generation, 0);
    }

    /** Whether openPip() would currently be able to do anything at all. */
    private boolean launcherCanOpenPip() {
        try {
            Launcher l = Launcher.getLauncher();
            return l != null && l.allowPip;
        } catch (Throwable t) {
            return false;
        }
    }

    private void schedulePipEnsureAttempt(final int generation, final int attempt) {
        schedulePipEnsureAttempt(generation, attempt, -1L);
    }

    private void schedulePipEnsureAttempt(final int generation, final int attempt, final long delayOverrideMs) {
        if (attempt >= PIP_ENSURE_DELAYS_MS.length) {
            // The last attempt was only made, not looked at: the result is read after its delay,
            // without a new openPip(), and only then is the loop said to have ended.
            handler.postDelayed(() -> {
                if (generation != pipEnsureGeneration || !isPipExpected()) return;
                if (isPipUp() && isPipContentHealthy()) {
                    Log.i(TAG, "PiP ensure: healthy after " + attempt + " retries");
                } else {
                    Log.w(TAG, "PiP ensure: gave up after " + attempt + " attempts");
                }
            }, PIP_ENSURE_DELAYS_MS[PIP_ENSURE_DELAYS_MS.length - 1]);
            return;
        }
        final long delay = delayOverrideMs >= 0 ? delayOverrideMs : PIP_ENSURE_DELAYS_MS[attempt];

        handler.postDelayed(() -> {
            if (generation != pipEnsureGeneration) return;   // superseded by a newer wake / sleep
            if (!isPipExpected()) return;

            // Do not spend an attempt on a launcher that cannot act on it.
            if (!launcherCanOpenPip() && pipEnsureLauncherWaits < MAX_PIP_ENSURE_LAUNCHER_WAITS) {
                pipEnsureLauncherWaits++;
                Log.i(TAG, "PiP ensure: launcher not ready to open PiP, waiting ("
                        + pipEnsureLauncherWaits + "/" + MAX_PIP_ENSURE_LAUNCHER_WAITS
                        + ", attempt " + attempt + " not consumed)");
                schedulePipEnsureAttempt(generation, attempt, PIP_ENSURE_LAUNCHER_WAIT_MS);
                return;
            }

            if (isPipUp()) {
                // The panes are on screen -- but "on screen" is not the same as "working". A pane
                // whose embedded task ended up on the wrong display, or whose VirtualDisplay never
                // took the new size, renders clipped/partly black and ignores touch. openPip()
                // cannot fix that (the pane is visible, so it gets debounced); only a cold reset can.
                if (!isPipContentHealthy()) {
                    if (repairUsed) {
                        if (coldResetUsed) {
                            // Another reset would only repeat what just did not help.
                            Log.w(TAG, "PiP ensure: still unhealthy after a cold reset, giving up for this wake");
                            return;
                        }
                        coldResetUsed = true;
                        // The per-pane repair did not take, so the displays themselves are the
                        // problem. This is the only place that still needs the full teardown.
                        Log.w(TAG, "PiP ensure: still unhealthy after a repair, cold-resetting the stack");
                        pipEnsureGeneration++;
                        final int coldGen = pipEnsureGeneration;
                        WindowUtil.coldResetPipStack(() -> {
                            if (coldGen != pipEnsureGeneration) return;
                            WindowUtil.startMapPip(false);
                            restartPip();
                        });
                        return;
                    }
                    repairUsed = true;

                    WindowHost host = WindowUtil.getActiveWindowHost();
                    boolean repaired = host != null && host.repairUnhealthyPanes();
                    Log.w(TAG, "PiP ensure: unhealthy pane(s) detected, repair started=" + repaired);

                    // restartPaneApp() re-attaches and relaunches on its own, so nothing else to
                    // do here; the next attempt confirms the result.
                    schedulePipEnsureAttempt(generation, attempt + 1);
                    return;
                }

                // Logged at attempt 0 as well, so that a capture shows how the loop ended.
                Log.i(TAG, attempt > 0
                        ? "PiP ensure: healthy after " + attempt + " retries"
                        : "PiP ensure: healthy");
                return;
            }

            if (WindowUtil.isPipRebuildInProgress()
                    && pipEnsureRebuildWaits < MAX_PIP_ENSURE_REBUILD_WAITS) {
                // openMultiplePips() has not finished, so "not up" means "not finished".
                // Reopening here would throw away the rebuild that is already running -- but this
                // must not spend an attempt either, or the loop exhausts itself waiting and there
                // is nothing left to recover with if that rebuild turns out to be dead.
                pipEnsureRebuildWaits++;
                Log.i(TAG, "PiP ensure: rebuild still in flight, re-checking ("
                        + pipEnsureRebuildWaits + "/" + MAX_PIP_ENSURE_REBUILD_WAITS
                        + ", attempt " + attempt + " not consumed)");
                schedulePipEnsureAttempt(generation, attempt, PIP_ENSURE_LAUNCHER_WAIT_MS);
                return;
            }

            if (waitForHost(generation, attempt)) return;

            if (Launcher.getLauncher() == null) {
                Log.i(TAG, "PiP ensure: launcher not available yet (attempt " + attempt + ")");
            } else {
                Log.i(TAG, "PiP ensure: PiP not up, calling openPip (attempt " + attempt + ")");
                // startMapPip() hands this to the worker pool. openPip() itself queries the top
                // activity and dismisses panes, which must not happen on the main thread while the
                // panes are being built.
                WindowUtil.startMapPip(false);
            }

            schedulePipEnsureAttempt(generation, attempt + 1);
        }, delay);
    }

    /**
     * The panes are VD views with no host yet: waits for it when one is on its way (an event, one
     * wait per generation, WAIT_WAKE_MS), and goes on with the same attempt when it has attached.
     * Past the limit, or with no host to expect, the loop ends with one line: the panes come up
     * by themselves when a host attaches (WindowHostVdClient re-opens them). The 7862 (system),
     * the Redmi and the A55 (host attached) never get here: panesAwaitHost() is false for them.
     *
     * @return whether the loop stops here for this round
     */
    private boolean waitForHost(final int generation, final int attempt) {
        SharedPreferences prefs = getPrefs();
        boolean configured = vdPanesConfigured(
                prefs.getBoolean(Keys.PIP_DUAL, false),
                prefs.getBoolean(Keys.PIP_FIRST, false),
                prefs.getBoolean(Keys.PIP_SECOND, false),
                prefs.getBoolean(Keys.PIP_THIRD, false), LauncherApplication.isPinnedMode(prefs, Keys.PIP_THIRD_MODE),
                prefs.getBoolean(Keys.PIP_FOURTH, false), LauncherApplication.isPinnedMode(prefs, Keys.PIP_FOURTH_MODE));
        boolean awaiting = WindowHostVdClient.panesAwaitHost();
        HostWait wait = hostWait(configured, awaiting, awaiting && HostAwait.isExpected(app));
        if (wait == HostWait.NONE) return false;
        if (wait == HostWait.NO_HOST) {
            if (pipNoHostLoggedGeneration != generation) {
                pipNoHostLoggedGeneration = generation;
                Log.i(TAG, "PiP ensure: no VD host and none expected (no Shizuku or module): the panes"
                        + " need one, nothing to try");
            }
            return true;
        }
        if (pipHostWaitGeneration == generation) return true;   // already waiting
        pipHostWaitGeneration = generation;
        cancelPipHostWait();
        pipHostWait = HostAwait.await(HostAwait.WAIT_WAKE_MS, "PiP ensure", attached -> {
            pipHostWait = null;
            if (generation != pipEnsureGeneration) return;
            if (attached) {
                // The attach has WindowHostVdClient open the missing panes first; the loop then
                // looks at how healthy they are.
                schedulePipEnsureAttempt(generation, attempt, PIP_ENSURE_AFTER_HOST_MS);
            } else {
                Log.i(TAG, "PiP ensure: no VD host within " + HostAwait.WAIT_WAKE_MS / 1000L
                        + " s; the panes come up when it attaches");
            }
        });
        return true;
    }

    /** After the host attached: lets WindowHostVdClient's own re-opening of the panes go first. */
    private static final long PIP_ENSURE_AFTER_HOST_MS = 500L;

    /** Is PiP supposed to be on screen at all? */
    private boolean isPipExpected() {
        try {
            SharedPreferences prefs = getPrefs();
            if (!prefs.getBoolean(Keys.DISPLAY_PIP, true)) return false;

            return prefs.getBoolean(Keys.PIP_DUAL, false)
                    || prefs.getBoolean(Keys.PIP_FIRST, false)
                    || prefs.getBoolean(Keys.PIP_SECOND, false)
                    || prefs.getBoolean(Keys.PIP_THIRD, false)
                    || prefs.getBoolean(Keys.PIP_FOURTH, false);
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Every enabled, non-pinned pane is on screen and none of them is still waiting for usable
     * bounds. Pinned panes are excluded on purpose: openMultiplePips() does not route those through
     * WindowHost at all, so their visibility says nothing.
     */
    private boolean isPipUp() {
        try {
            WindowHost host = WindowUtil.getActiveWindowHost();
            if (host == null) return false;

            // A pane that still has no real bounds has not launched its app yet.
            if (host.isAnyPaneAwaitingBounds()) return false;

            SharedPreferences prefs = getPrefs();
            boolean dualPip   = prefs.getBoolean(Keys.PIP_DUAL, false);
            boolean firstPip  = prefs.getBoolean(Keys.PIP_FIRST, false);
            boolean secondPip = prefs.getBoolean(Keys.PIP_SECOND, false);
            boolean thirdPip  = prefs.getBoolean(Keys.PIP_THIRD, false);
            boolean fourthPip = prefs.getBoolean(Keys.PIP_FOURTH, false);
            boolean thirdPinned  = LauncherApplication.isPinnedMode(prefs, Keys.PIP_THIRD_MODE);
            boolean fourthPinned = LauncherApplication.isPinnedMode(prefs, Keys.PIP_FOURTH_MODE);

            if (dualPip) {
                if (!host.isDualVisible()) return false;
            } else {
                if (firstPip && !host.isFirstVisible()) return false;
                if (secondPip && !host.isSecondVisible()) return false;
            }
            if (thirdPip && !thirdPinned && !host.isThirdVisible()) return false;
            if (fourthPip && !fourthPinned && !host.isFourthVisible()) return false;

            return true;
        } catch (Throwable t) {
            Log.w(TAG, "isPipUp check failed", t);
            return false;
        }
    }

    /**
     * Whether every visible pane actually shows a working app: its VirtualDisplay still hosts a
     * task, and that display has the size the pane expects. Both are needed -- a pane can be
     * perfectly visible while the app inside it renders at a stale size (clipped, partly black,
     * unresponsive), which is exactly what happens when a task is relocated between displays.
     */
    private boolean isPipContentHealthy() {
        try {
            WindowHost host = WindowUtil.getActiveWindowHost();
            if (host == null) return true;   // nothing to judge
            return host.isContentHealthy();
        } catch (Throwable t) {
            Log.w(TAG, "isPipContentHealthy check failed", t);
            return true;                     // never cold-reset on an inconclusive reading
        }
    }

    /**
     * Superseded by WindowUtil.coldResetPipStack() on the long-sleep path -- force-stopping on its
     * own leaves the task records (and therefore the stale configuration) intact. Kept because it
     * is public API of this service.
     */
    public void resetPip() {  
        SharedPreferences prefs = getPrefs();
        boolean firstPip = prefs.getBoolean(Keys.PIP_FIRST, false);
        boolean dualPip = prefs.getBoolean(Keys.PIP_DUAL, false);
        String firstPackage = prefs.getString(Keys.PIP_FIRST_PACKAGE, "");
        if ((firstPip || dualPip) && !firstPackage.isEmpty()) {
            restartPipApp(Keys.PIP_FIRST_PACKAGE);
        } 
        boolean secondPip = prefs.getBoolean(Keys.PIP_SECOND, false);
        String secondPackage = prefs.getString(Keys.PIP_SECOND_PACKAGE, "");
        if ((secondPip || dualPip) && !secondPackage.isEmpty()) {
            restartPipApp(Keys.PIP_SECOND_PACKAGE);
        }
        boolean thirdPip = prefs.getBoolean(Keys.PIP_THIRD, false);
        String thirdPackage = prefs.getString(Keys.PIP_THIRD_PACKAGE, "");
        if (thirdPip && !thirdPackage.isEmpty()) {
            restartPipApp(Keys.PIP_THIRD_PACKAGE);
        }
        boolean fourthPip = prefs.getBoolean(Keys.PIP_FOURTH, false);
        String fourthPackage = prefs.getString(Keys.PIP_FOURTH_PACKAGE, "");
        if (fourthPip && !fourthPackage.isEmpty()) { 
            restartPipApp(Keys.PIP_FOURTH_PACKAGE);  
        }
    }

    public void restartPipApp(String key) {
        String appPackageName = getPrefs().getString(key, "");
        if (!appPackageName.isEmpty()) {
            ActivityManager activityManager = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
            try {
                Method forceStopPackage = activityManager.getClass().getDeclaredMethod("forceStopPackage", String.class);
                forceStopPackage.setAccessible(true);
                forceStopPackage.invoke(activityManager, appPackageName);
            } catch (NoSuchMethodException | InvocationTargetException | IllegalAccessException e) {
                Log.e(TAG, "restartPipApp() failed: " + e);
            }
        }
    }
}
