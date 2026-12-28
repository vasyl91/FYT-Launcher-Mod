package com.android.launcher66;

import android.SystemProperties;
import android.app.ActivityManager;
import android.app.Application;
import android.app.Service;
import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Point;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.StrictMode;
import android.os.SystemClock;
import android.os.UserManager;
import android.util.Log;
import android.view.Display;
import android.view.View;
import android.view.WindowManager;
import android.widget.PopupWindow;
import android.widget.TextView;

import androidx.preference.PreferenceManager;

import com.android.launcher66.perf.BaselineProfileCompiler;
import com.android.launcher66.settings.FytRatingBridgeStarter;
import com.android.launcher66.settings.CrashLogger;
import com.android.launcher66.settings.CrashLoopGuard;
import com.android.launcher66.settings.Helpers;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.VersionChecker;
import com.android.launcher66.settings.WakeDetection;
import com.android.launcher66.settings.WakeDetectionService;
import com.fyt.car.MusicService;
import com.fyt.car.StockSources;
import com.fyt.skin.SkinManager;
import com.fyt.skin.util.FileUtil;
import com.syu.canbus.ZipCompare;
import com.syu.canbus.cfg.CfgCustom;
import com.syu.canbus.warn.DataPack;
import com.syu.car.CarStates;
import com.syu.module.MsToolkitConnection;
import com.syu.module.canbus.ConnectionCanbus;
import com.syu.module.canbus.up.ConnectionCanUp;
import com.syu.module.main.ConnectionMain;
import com.syu.module.sound.ConnectionSound;
import com.syu.util.CustomIcons;
import com.syu.util.DebugView;
import com.syu.util.FytPackage;
import com.syu.util.ObjApp;
import com.syu.util.Utils;
import com.syu.utils.W3Utils;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.litepal.LitePal;

public class LauncherApplication extends Application {
    public static String bHideUniCar;
    public static Boolean frontview_endble;
    public static Boolean justfrontView;
    public static boolean mAppWallPaper;
    public static boolean mWallPaperUpdate;
    public static LauncherApplication sApp;
    public static String sSubplatform;
    private static final String APK_NAME = "firenze.apk";
    private String apkPath;
    private TextView btn_floatView;
    private WindowManager.LayoutParams params;
    private Typeface typeface;
    private WindowManager wm;
    public static Handler handler = new Handler(Looper.getMainLooper());
    public static boolean sForeign = false;
    public static boolean isHaveDvd = false;
    public static float shadow_Large_Radius = 0.0f;
    public static float shadow_Small_Radius = 0.0f;
    private static ActivityManager sActivityManager;
    private static AssetManager sAssetManager;
    private static Handler sHandler;
    private static Resources sResources;
    private static View sRootView;
    private static WindowManager.LayoutParams sRootViewLp;
    private static WindowManager sWindowManager;
    private static int sScreenSizeId = 0;
    private static final ArrayList<PopupWindow> rootOwners = new ArrayList<>();
    private static final String TAG = "LauncherApplication";
    // The wallpaper picker runs in its own process (android:process=":wallpaper_chooser" in the
    // manifest), which creates this class too; see initWallpaperPickerProcess().
    private static final String WALLPAPER_PICKER_PROCESS_SUFFIX = ":wallpaper_chooser";

    /** The first start after a device restart; see ColdStart. Null in the wallpaper picker's process. */
    private ColdStart coldStart;

    public String getApkPath() {
        return this.apkPath;
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        // First, before Android installs the process's content providers: on the A55 the main thread stood still
        // for 12 s after the first unlock and no line said where (2026-12-18). It only logs and reads no storage.
        if (!isWallpaperPickerProcess()) {
            StartupWatch.start(base);
        }
        // LitePal only keeps the context here (Operator.initialize: no file is opened), so it is ready before
        // anything can read the bars' tables. A content provider did this until round 36, but the system installs
        // a process's providers at its start only once its own processes are ready: the launcher started earlier
        // in a boot gets them when one is first asked for. On the 7862 (2026-12-07) that left LitePal without a
        // context for the whole life of the process, and the bars' first read crashed it ("Application context
        // is null" in BarRows.left).
        LitePal.initialize(this);
        if (!isWallpaperPickerProcess() && isUserUnlocked(base)) {
            warmStartupPreferences();
        }
    }

    private boolean mPreferencesRequested;

    /**
     * Main thread, only after unlock. Android loads these files asynchronously. Request them
     * while providers start or the wallpaper is still showing. Reading a value here would
     * wait for the file, as DeviceIdentity did for 262 ms on a boot with a saved result.
     */
    private void warmStartupPreferences() {
        if (mPreferencesRequested) return;
        mPreferencesRequested = true;
        PreferenceManager.getDefaultSharedPreferences(this);
        getSharedPreferences(ColdStart.BOOT_STATE_PREFS, MODE_PRIVATE);
        getSharedPreferences(Helpers.SUS_PREFS, MODE_PRIVATE);
        getSharedPreferences(WidgetFit.PREFS, MODE_PRIVATE);
        getSharedPreferences(MediaFavoriteController.PREFS_NAME, MODE_PRIVATE);
        getSharedPreferences(com.fyt.skin.data.SkinPathDataSource.SKIN_SHARED, MODE_PRIVATE);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        // The build in every log, also where the capture's header is cut (BuildIdentity).
        Log.i(TAG, "onCreate(): build " + BuildConfig.VERSION_NAME + ", commit " + BuildConfig.GIT_COMMIT
                + ", " + BuildConfig.FLAVOR + " " + BuildConfig.BUILD_TYPE);
        // First, so that a crash anywhere below is written to Launcher66_Logs too.
        CrashLogger.install(this);
        if (!isWallpaperPickerProcess() && DirectBootPlan.atStart(isUserUnlocked(this)) == DirectBootPlan.Start.WALLPAPER_ONLY) {
            startLocked();
            return;
        }
        runFullStart();
    }

    /** True once the user has unlocked the device (credential encrypted storage can be read); true where unknown. */
    static boolean isUserUnlocked(Context context) {
        try {
            UserManager users = (UserManager) context.getSystemService(Context.USER_SERVICE);
            return users == null || users.isUserUnlocked();
        } catch (RuntimeException e) {
            return true;   // cannot be asked: the start as it always was
        }
    }

    /** The start did not begin with the full steps: the user was locked (see DirectBootPlan). Main thread. */
    private boolean mStartedLocked;
    /** The full steps have been run (at the start, or at the unlock). Main thread. */
    private volatile boolean mFullStartDone;
    /** The wallpaper-only homes made and not destroyed (onWallpaperOnlyHome); main thread. */
    private int mWallpaperOnlyHomes;

    /**
     * A start before the first unlock (direct boot): nothing here reads the app's credential encrypted storage and
     * nothing is started that does, so only the statics the launcher activity's class reads when it loads are set
     * (they need no storage), and the unlock is waited for (DirectBootPlan). The widget host's id is not one of them:
     * it is a constant (WidgetHostId), the same as in a start with the user unlocked.
     */
    private void startLocked() {
        mStartedLocked = true;
        sApp = this;
        Log.i(TAG, "LauncherApplication: locked, only the wallpaper until the user unlocks");
        IntentFilter filter = new IntentFilter(Intent.ACTION_USER_UNLOCKED);
        BroadcastReceiver unlocked = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                unregisterReceiver(this);
                warmStartupPreferences();
                if (DirectBootPlan.completeAtUnlockBroadcast(mWallpaperOnlyHomes > 0)) {
                    completeStartAfterUnlock(LauncherApplication.this);
                    return;
                }
                if (!mFullStartDone) {
                    warmStartupClasses();
                    AppIconDiskCache.get(LauncherApplication.this).preloadAfterUnlock(() -> !mFullStartDone);
                }
                // The wallpaper-only home ends first, before StrictMode is on; the next home's onCreate completes the
                // start. Here only when none comes (another home is the user's): it does nothing when done already.
                Log.i(TAG, "LauncherApplication: unlocked; the wallpaper-only home hands off first, the next home"
                        + " completes the start");
                new Handler(Looper.getMainLooper()).postDelayed(
                        () -> completeStartAfterUnlock(LauncherApplication.this),
                        DirectBootPlan.FULL_START_BACKSTOP_MS);
            }
        };
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(unlocked, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(unlocked, filter);
        }
        // Unlocked between the check and the registration
        if (isUserUnlocked(this)) {
            new Handler(Looper.getMainLooper()).post(() -> {
                try {
                    unregisterReceiver(unlocked);
                } catch (IllegalArgumentException alreadyGone) {
                    // the broadcast came first
                }
                completeStartAfterUnlock(this);
            });
        }
    }

    /**
     * The unlock completes a start that began locked, once, whoever reports it first (this class's receiver or the
     * activity's): the same steps an unlocked start takes at once. Main thread.
     */
    static void completeStartAfterUnlock(Context context) {
        LauncherApplication app = appOf(context);
        if (app == null || !DirectBootPlan.completeOnUnlock(
                app.mStartedLocked ? DirectBootPlan.Start.WALLPAPER_ONLY : DirectBootPlan.Start.FULL,
                app.mFullStartDone)) {
            return;
        }
        Log.i(TAG, "LauncherApplication: unlocked, starting");
        // The new home can reach here before our unlock receiver.
        app.warmStartupPreferences();
        app.runFullStart();
    }

    /**
     * A wallpaper-only home was made (true) or destroyed (false). While there is one, the unlock broadcast leaves the
     * start to the home's hand-off (DirectBootPlan.completeAtUnlockBroadcast). Main thread.
     */
    static void onWallpaperOnlyHome(Context context, boolean made) {
        LauncherApplication app = appOf(context);
        if (app != null) {
            app.mWallpaperOnlyHomes = Math.max(0, app.mWallpaperOnlyHomes + (made ? 1 : -1));
        }
    }

    /** Whether the start has run its full part (for a test of a start that began locked). */
    boolean fullStartDone() {
        return mFullStartDone;
    }

    /** Whether this process is the first of the launcher's after a device restart (ColdStart); false before it knows. */
    static boolean startedAtBoot() {
        LauncherApplication app = sApp;
        return app != null && app.coldStart != null && app.coldStart.isColdBoot();
    }

    private static LauncherApplication appOf(Context context) {
        return context.getApplicationContext() instanceof LauncherApplication
                ? (LauncherApplication) context.getApplicationContext() : sApp;
    }

    /**
     * Everything the start does with the app's storage and services: an unlocked start runs it from onCreate(), a
     * start before the first unlock from the unlock (see DirectBootPlan). Main thread, once.
     */
    private void runFullStart() {
        if (mFullStartDone) {
            return;
        }
        mFullStartDone = true;
        if (!isWallpaperPickerProcess()) {
            CrashLoopGuard.onProcessStart(this);
        }
        long start = SystemClock.elapsedRealtime();
        if (isWallpaperPickerProcess()) {
            initWallpaperPickerProcess();
            Log.d(TAG, "onCreate() in the wallpaper picker process: "
                    + (SystemClock.elapsedRealtime() - start) + "ms");
            return;
        }
        // Which steps the time goes to, in one line at the end. Android gives the start up to
        // here a time limit ("failed to complete startup"), which a boot can use up.
        StartupSteps steps = new StartupSteps(start);
        // Which device this is, before anything asks (isFytDevice() has 60+ callers). The default
        // preferences are being read since attachBaseContext(), so this adds no disk read.
        DeviceIdentity.init(PreferenceManager.getDefaultSharedPreferences(this));
        steps.mark("device");
        long initCpu = StartupTiming.cpuMillis();
        StartupSteps init = BuildConfig.DEBUG ? new StartupSteps(SystemClock.elapsedRealtime(), initCpu) : null;
        initData(init);
        if (BuildConfig.DEBUG) initCpu = StartupTiming.cpuMillis() - initCpu;
        steps.mark("initData");
        // Android 11+ PiP panes: start listening for Shizuku (the lowest-priority pane host).
        com.syu.util.WindowHostVdClient.init(this);
        // Tells the sound channel logic a tapped app from one that came up by itself.
        com.syu.util.UserTouches.start();
        // And the buttons FYT's framework reports (HomeFrontGuard); calls into system_server.
        new Thread(com.syu.util.UserTouches::startButtons, "FytButtons").start();
        // As the system: are the hidden parts of Android the launcher looks up by name still there? (HiddenApiProbe)
        new Thread(() -> HiddenApiProbe.run(this), "HiddenApiProbe").start();
        steps.mark("touches");
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        // One setting became two (wake, cold start): both start from the old one, once.
        if (prefs.contains(Keys.LAUNCHER_HOME)) {
            boolean launcherHome = prefs.getBoolean(Keys.LAUNCHER_HOME, true);
            prefs.edit()
                    .putBoolean(Keys.LAUNCHER_HOME_WAKE, launcherHome)
                    .putBoolean(Keys.LAUNCHER_HOME_COLD_START, launcherHome)
                    .remove(Keys.LAUNCHER_HOME)
                    .apply();
        }
        // PiP splash colour: a boolean became three options (CustomNestedThreePreference), once.
        if (prefs.contains(Keys.COVER_SPLASH)) {
            boolean iconColour = prefs.getBoolean(Keys.COVER_SPLASH, true);
            prefs.edit()
                    .putString(Keys.COVER_SPLASH_MODE,
                            iconColour ? Keys.COVER_SPLASH_ICON : Keys.COVER_SPLASH_NIGHT_MODE)
                    .remove(Keys.COVER_SPLASH)
                    .apply();
        }
        // "Text and button color" was Black or White and became a colour of the user's choice, once. Black is
        // the colour black; White was no colour at all (the views' own look) and stays no colour, so the screen
        // looks as it did (WidgetStyle.tintOfLegacyBlack).
        if (prefs.contains(Keys.BLACK_WIDGETS) || prefs.contains(Keys.BLACK_BAR)) {
            SharedPreferences.Editor tints = prefs.edit();
            migrateTint(prefs, tints, Keys.BLACK_WIDGETS, Keys.WIDGETS_TINT_COLOR);
            migrateTint(prefs, tints, Keys.BLACK_BAR, Keys.BAR_TINT_COLOR);
            tints.apply();
        }
        // The background of the statistics window was three switches, a colour and a transparency and became one
        // choice, once: what the window really showed is what it keeps (StatsBackgroundMigration).
        com.android.launcher66.settings.StatsBackgroundMigration.run(prefs);
        // The widget bar's one-line switch became three choices (CustomNestedThreePreference), once.
        if (prefs.contains(Keys.WIDGET_BAR_ONE_LINE)) {
            prefs.edit()
                    .putString(Keys.WIDGET_BAR_LINE_MODE, WidgetBarLines.parse(null,
                            prefs.getBoolean(Keys.WIDGET_BAR_ONE_LINE, false)).value)
                    .remove(Keys.WIDGET_BAR_ONE_LINE)
                    .apply();
        }
        // Pinned PiP exists on the FYT platforms but the 7870: elsewhere every pane is a window,
        // and a mode saved as pinned (by an older version, or on another device's backup) is put
        // back right away, the 7870 included.
        if (!supportsPinnedPip()) {
            clearPinnedPipModes(prefs, DeviceIdentity.chipset().name());
        }
        if (!showsFytOptions()) {
            // Settings hide what only an FYT unit has, so none of it may stay on.
            prefs.edit()
                    .putBoolean(Keys.NIGHT_MODE_LIGHTS, false)
                    .putBoolean(Keys.USER_RADIO, false)
                    .putBoolean(Keys.USER_STATS, false)
                    .putBoolean(Keys.DISPLAY_CANBUS_READER, false)
                    // hidden with them: a value left on by a backup or an older version must not act
                    .putBoolean(Keys.COLD_START_LAST_APP_DELAY, false)
                    .apply();
        } else if (!prefs.contains(Keys.USER_RADIO)) {
            // The radio widget shows the FYT radio: on by default there only. Written down, as
            // the code reading it disagrees on the default.
            prefs.edit().putBoolean(Keys.USER_RADIO, isFytDevice()).apply();
        }
        warmUpOffMainThread();
        // The music widget's last cover used to live in these preferences: out to its file.
        if (prefs.contains(LauncherMusicWidget.PREF_LAST_ALBUM_ART)) {
            final Context app = this;
            new Thread(() -> LauncherMusicWidget.migrateAlbumArt(app, prefs), "AlbumArtMove").start();
        }
        steps.mark("prefs");
        // Before anything can start a HomeFrontGuard: it needs to know whether the launcher is in front.
        HomeFrontGuard.trackActivities(this);
        // First start after a device restart (not a wake from sleep): the launcher is kept in
        // front and the autostart is scheduled, see ColdStart.
        coldStart = ColdStart.start(this, prefs);
        steps.mark("coldStart");
        // Sleep and wake, for as long as the process lives; its calls into system_server run
        // on its own thread.
        WakeDetection.start(this);
        steps.mark("wake");
        initProperties();
        steps.mark("properties");
        sHandler = new Handler(Looper.getMainLooper());
        cfg();
        steps.mark("cfg");
        setupBase();
        steps.mark("setupBase");
        initWindow();
        steps.mark("initWindow");
        if (isFytDevice()) {
            connectService();
            steps.mark("connectService");
            DataPack.init(this);
            steps.mark("dataPack");
        }
        // The 7870's player (com.syu.media) reports nothing to MusicService by itself: follow it
        // over its binder, on FYT units only. Binds on its own thread; where com.syu.media is
        // missing (7862, 8581: com.syu.music) the bind just fails.
        if (isFytDevice()) {
            // Which stock source the music widget shows, from the MCU's channel; learns on its own
            // thread whether this is a 7870. Before the players below report into it.
            StockSources.init(this);
            MusicService.startSyuMedia(this);
        }
        enableStrictMode();
        // Keeps the process up for WakeDetection, see there. Two binder calls (resolveService,
        // startService), so off the main thread: at a cold boot they could block it during the
        // boot-time stall (see ColdStart).
        handler.postDelayed(() -> new Thread(() -> ServiceIntentGate.startIfAvailable(
                this,
                new Intent(this, WakeDetectionService.class),
                "wake detection"
        ), "StartWakeDetection").start(), 1000);
        // LeakCanary (debug builds only) installs itself from here, later, no longer from its own content provider
        // on the unlock's main thread; see LeakCanaryPlan.
        handler.postDelayed(() -> LeakCanaryInit.init(this),
                LeakCanaryPlan.installDelayMs(coldStart != null && coldStart.isColdBoot()));
        handler.postDelayed(this::runDeferredStartupWork,
                Math.max(DEFERRED_STARTUP_WORK_MS, ColdStart.bootStallDelayMs()));
        Log.d(TAG, "onCreate(): " + (SystemClock.elapsedRealtime() - start) + "ms" + steps
                + (BuildConfig.DEBUG ? " initDataCpu=" + initCpu + init : ""));
        sOnCreateEnd = SystemClock.elapsedRealtime();
    }

    /**
     * When onCreate() ended, for the first Launcher of the process to time its own start from
     * (see Launcher.mStartupSteps); 0 once taken.
     */
    private static long sOnCreateEnd;

    static long takeOnCreateEnd() {
        long end = sOnCreateEnd;
        sOnCreateEnd = 0;
        return end;
    }

    /**
     * True in the wallpaper picker's own process. Application.getProcessName() needs
     * Android 9, so older releases keep the full setup there, as before.
     */
    private static boolean isWallpaperPickerProcess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return false;
        }
        String processName = Application.getProcessName();
        return processName != null && processName.endsWith(WALLPAPER_PICKER_PROCESS_SUFFIX);
    }

    /**
     * Minimal setup for the wallpaper picker's process. The rest of onCreate() sets up the
     * launcher itself (CAN bus connections, services, file copies, overlay windows, logcat
     * capture), none of which the picker uses. In this process it only duplicated the
     * launcher's own work: about 0.3 s on the main thread during the picker's cold start, plus
     * CAN bus class loading on a background thread while the picker was starting.
     * The fields set here are the cheap ones that this class's static helpers read.
     */
    private void initWallpaperPickerProcess() {
        sApp = this;
        // Kept: cheap, and the skin may style views in this process too.
        SkinManager.init(this);
        sHandler = new Handler(Looper.getMainLooper());
        initStaticFields();
        enableStrictMode();
    }

    /** The system services and resources this class's static helpers read; in every process. */
    private void initStaticFields() {
        sActivityManager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        sWindowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        sResources = getResources();
        sAssetManager = sResources.getAssets();
        try {
            sScreenSizeId = sResources.getIntArray(R.array.screen_size)[0];
        } catch (RuntimeException e) {
            Log.w(TAG, "No screen size id", e);
        }
    }

    /**
     * Logs what StrictMode finds (disk or network on a thread that must not, leaked SQLite objects
     * and closables) and does nothing else: no penalty ever ends the process. It runs in release
     * builds too, so that a capture from an owner's device shows the same violations a debug build
     * does; the price is a stack trace per violation, written to the log only.
     */
    private void enableStrictMode() {
        StrictMode.setThreadPolicy(new StrictMode.ThreadPolicy.Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .penaltyLog()
                .build());
        StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder()
                .detectLeakedSqlLiteObjects()
                .detectLeakedClosableObjects()
                .penaltyLog()
                .build());
    }

    private void initProperties() {
        sSubplatform = SystemProperties.get("sys.fyt.subplatform", "0");
        sForeign = true;
        frontview_endble = Boolean.valueOf(SystemProperties.getBoolean("persist.fyt.zh_frontview_enable", true));
        justfrontView = Boolean.valueOf(SystemProperties.getBoolean("persist.fyt.justfrontView", false));
        boolean textShadow = Utils.getNameToBool("apps_textview_shadow");
        if (textShadow) {
            shadow_Large_Radius = 4.0f;
            shadow_Small_Radius = 1.75f;
        }
        // Only FYT firmware provides the AUX and front camera packages.
        if (!isFytDevice()) return;
        // Package manager calls, so off the main thread: at a cold boot they can block it for
        // seconds during the boot-time stall (see ColdStart). Nothing waits for them.
        final int auxEnable = justfrontView.booleanValue() ? 0 : 1;
        final int frontVideoEnable = frontview_endble.booleanValue() ? 1 : 0;
        new Thread(() -> {
            appEnable(FytPackage.auxAction, auxEnable);
            appEnable(FytPackage.frontvideoAction, frontVideoEnable);
        }, "AppEnable").start();
    }

    final BarLayoutPrefs barLayoutPrefs = new BarLayoutPrefs();
    private boolean mClassesRequested;

    // Sampled just before workspace loading, on the screen reader. Never wait for it.
    private volatile int unlockPackageSequence = -1;

    int unlockPackageSequence() {
        return unlockPackageSequence;
    }

    // Called on main once the user's storage is available. The wallpaper can still be up
    // for several seconds. Start the loader looper and Android's shared widget thread then,
    // without creating the model, starting a load or listening for widget updates.
    private void warmStartupClasses() {
        if (mClassesRequested) return;
        mClassesRequested = true;
        new Thread(() -> {
            long start = SystemClock.uptimeMillis();
            try {
                Class.forName("androidx.constraintlayout.widget.ConstraintLayout", true, getClassLoader());
                LauncherModel.getWorkerThread();
                AppWidgetManager.getInstance(this);
                ColdStart.readKernelBootId();
                // Workspace asks for the wallpaper service while inflating the first window.
                android.app.WallpaperManager.getInstance(this);
                // Link the views used by launcher.xml on the existing unlock
                // worker. Constructors and static initializers stay on the UI.
                if (!mFullStartDone && DeviceIdentity.savedChipset(HomePrefs.of(this))
                        == FytPlatform.Chipset.NOT_FYT) {
                    Class.forName("com.android.launcher66.DragLayer", false, getClassLoader());
                    if (!mFullStartDone) Class.forName("com.android.launcher66.Workspace", false, getClassLoader());
                }
                Log.d(TAG, "Class warm-up (layout, loader, widgets, boot id, wallpaper): " + (SystemClock.uptimeMillis() - start) + " ms");
            } catch (ClassNotFoundException | RuntimeException e) {
                Log.w(TAG, "Class warm-up failed: " + e);
            }
        }, "ClassWarmUp").start();
    }

    /** Start reading the screen ids before Workspace inflation opens the provider on the UI thread. */
    Thread startWorkspacePreload() {
        Thread reader = new Thread(() -> {
            try {
                WorkspaceScreensPreload.preload(this);
                // Package changes while the lock screen is still up needlessly invalidated
                // the later query. Finish the time-sensitive screen read before asking.
                if (!isFytDevice()) {
                    long at = StartupTiming.begin("Home.packageSequence");
                    long cpu = StartupTiming.cpuMillis();
                    unlockPackageSequence = WorkspacePackages.changeSequence(getPackageManager());
                    StartupTiming.end("Home.packageSequence", at, cpu);
                }
            } catch (Throwable t) {
                Log.w(TAG, "start-up screens read: " + t);
            }
        }, "StartupScreens");
        reader.start();
        return reader;
    }

    /** Prepare the bars, workspace database, preferences and folders off the UI thread. */
    private void warmUpOffMainThread() {
        BarRows.preload(BarCapacity.LEFT_MEMORY);
        startWorkspacePreload();
        warmStartupClasses();
        new Thread(() -> {
            try {
                // LauncherPrefs also holds pending updates. Publish it for the layout only after loading.
                SharedPreferences metrics = getSharedPreferences(Launcher.EvenVerticalLayoutManager.LM_PREFS, MODE_PRIVATE);
                getFilesDir();
                getCacheDir();
                barLayoutPrefs.preload(metrics);
                LauncherMusicWidget.preloadAlbumArt(this);
                getSharedPreferences(LauncherAppState.getSharedPreferencesKey(), MODE_PRIVATE);
                getSharedPreferences(com.android.launcher66.settings.AppListCacheDialogFragment.PREFS_NAME,
                        MODE_PRIVATE);
                getSharedPreferences(getPackageName(), MODE_PRIVATE);
                getSharedPreferences(WallpaperCropActivity.getSharedPreferencesKey(),
                        MODE_MULTI_PROCESS);
                getSharedPreferences(com.syu.util.WindowHostDualPane.PREFS, MODE_PRIVATE);
                WidgetFrames.load(this);
                getSharedPreferences(com.android.launcher66.settings.CanbusService.APP_STATS_PREFS,
                        MODE_PRIVATE);
                BaselineProfileCompiler.warmUp(this);
                BaselineProfileCompiler.logProcessStatus(this);
                // Whether Shizuku is installed (a PackageManager call), for HostAwait.isExpected().
                com.syu.util.HostAwait.warmUp(this);
                // The su files, once: the stats window asks hasRoot() on the main thread.
                com.syu.util.WindowHostVdClient.warmUpRootCheck();
                // "Double tap to wake" as the switch says (on its own thread), now that hasRoot() is cached.
                DoubleTapWake.sync(this, "start");
                // Only does anything when the previous run crashed: the message names the report.
                CrashLoopGuard.resolveReportPath(this);
            } catch (Throwable t) {
                Log.w(TAG, "start-up warm-up: " + t);
            }
        }, "StartupWarmUp").start();
    }

    private void initData(StartupSteps detail) {
        sApp = this;
        SkinManager.init(this);
        if (detail != null) detail.mark("skin");
        CustomIcons.loadIcons(this, R.xml.custom_icons);
        if (detail != null) detail.mark("customIcons");
        W3Utils.initialize(this);
        if (detail != null) detail.mark("w3");
        if (isFytDevice()) CarStates.getCar(this);
        this.apkPath = new File(getFilesDir(), APK_NAME).getAbsolutePath();
        if (detail != null) detail.mark("deviceFiles");
        // Copied once, 3 s after the start as before, but off the main thread: the file is large,
        // and at a cold boot this falls into the boot-time stall.
        handler.postDelayed(() -> new Thread(this::copyApkIfMissing, "ApkCopy").start(), 3000);
        initGaoDeCoverView();
        if (detail != null) detail.mark("coverView");
        new ObjApp(getApplicationContext());
        if (detail != null) detail.mark("appObject");
        initStaticFields();
        if (detail != null) detail.mark("statics");
    }


    /**
     * Copies the APK asset next to its final name first and renames it once it is complete and on
     * disk: whoever reads getApkPath() meanwhile finds no file rather than half of one, and a copy
     * cut off by a full storage, the process ending or a power cut is never taken for a finished
     * one at the next start (only exists() is checked).
     */
    private void copyApkIfMissing() {
        File target = new File(apkPath);
        if (target.exists()) {
            return;
        }
        File partial = new File(apkPath + ".partial");
        // Left by a copy that was cut off: removed first, so it can never be renamed into place.
        if (partial.exists() && !partial.delete()) {
            Log.w(TAG, "Cannot delete the stale " + partial);
            return;
        }
        try {
            // FileUtil reports whether the whole asset was written; the length alone did not
            // tell a complete copy from one cut off by a full storage.
            if (FileUtil.copyFileFromAssets(this, APK_NAME, partial.getAbsolutePath())
                    && partial.length() > 0
                    && syncToDisk(partial)
                    && partial.renameTo(target)) {
                return;
            }
            Log.w(TAG, "Copy of " + APK_NAME + " failed");
        } catch (RuntimeException e) {
            Log.w(TAG, "Copy of " + APK_NAME + " failed", e);
        }
        if (partial.exists() && !partial.delete()) {
            Log.w(TAG, "Cannot delete " + partial);
        }
    }

    /**
     * fsync before the rename: a head unit can lose power at any moment, and without it the
     * rename could reach the storage before the data, leaving an empty file under the final name.
     */
    private static boolean syncToDisk(File file) {
        try (FileOutputStream out = new FileOutputStream(file, true)) {
            out.getFD().sync();
            return true;
        } catch (IOException e) {
            Log.w(TAG, "Cannot sync " + file, e);
            return false;
        }
    }

    public void removeGaoDeCoverView() {
        try {
            if (btn_floatView != null && btn_floatView.isAttachedToWindow()) {
                wm.removeView(btn_floatView);
            }
        } catch (IllegalArgumentException e) {
            Log.w(TAG, "Cannot remove the GaoDe cover view", e);
        }
    }

    private void initGaoDeCoverView() {
        this.btn_floatView = new TextView(sApp);
        this.btn_floatView.setBackgroundColor(Color.parseColor("#ffffff"));
        this.wm = (WindowManager) sApp.getSystemService(Context.WINDOW_SERVICE);
        this.params = new WindowManager.LayoutParams();
        this.params.type = WindowManager.LayoutParams.TYPE_SYSTEM_ALERT;
        this.params.format = 1;
        this.params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        this.params.width = 45;
        this.params.height = 45;
        this.params.x = InstallShortcutReceiver.NEW_SHORTCUT_BOUNCE_DURATION;
        this.params.y = -230;
    }

    public Typeface getTypeface() {
        return this.typeface;
    }

    public void setTypeface(Typeface typeface) {
        this.typeface = typeface;
    }

    /** Enables (enable != 0) or disables a package, if it is not in that state already. */
    public static void appEnable(String packageName, int enable) {
        int state = enable == 0
                ? PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                : PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
        try {
            PackageManager pm = sApp.getPackageManager();
            if (pm.getApplicationEnabledSetting(packageName) != state) {
                pm.setApplicationEnabledSetting(packageName, state, PackageManager.DONT_KILL_APP);
            }
        } catch (RuntimeException e) { // not installed on this unit, or not allowed
            Log.d(TAG, "appEnable(" + packageName + ", " + enable + ") skipped: " + e);
        }
    }

    @Override
    public void onTerminate() {
        super.onTerminate();
        LauncherAppState.getInstance().onTerminate();
    }

    public static LauncherApplication getInstance() {
        return sApp;
    }

    public static Resources getRes() {
        return sResources;
    }

    public static AssetManager getAssetManager() {
        return sAssetManager;
    }

    public static int getScreenSizeId() {
        return sScreenSizeId;
    }

    public void postDelayed(Runnable runnable, int delay) {
        if (runnable != null) {
            sHandler.postDelayed(runnable, delay);
        }
    }

    public void removeCallbacks(Runnable runnable) {
        if (runnable != null) {
            sHandler.removeCallbacks(runnable);
        }
    }

    public int isScreensOriatationPortrait() {
        int result = getResources().getConfiguration().orientation;
        return result;
    }

    public static void showWindow(PopupWindow window, int gravity, int x, int y) {
        if (window == null || window.isShowing() || window.getContentView() == null
                || sWindowManager == null || sRootViewLp == null || rootOwners.contains(window)) return;
        if (sRootView == null) {
            View root = new View(sApp) {
                @Override protected void onDetachedFromWindow() {
                    super.onDetachedFromWindow();
                    if (sRootView == this) {
                        sRootView = null;
                        // Dismiss callbacks can mutate the owner list. Retire this window first.
                        ArrayList<PopupWindow> abandoned = new ArrayList<>(rootOwners);
                        rootOwners.clear();
                        for (PopupWindow popup : abandoned) dismissOrphanedPopup(popup);
                    }
                }
            };
            try {
                sWindowManager.addView(root, sRootViewLp);
                sRootView = root;
            } catch (RuntimeException e) {
                Log.w(TAG, "Cannot add the popup root", e);
                return;
            }
        }
        View root = sRootView;
        rootOwners.add(window);
        window.setOnDismissListener(() -> removeRootView(window));
        // A newly added window has no token until its first traversal. One post is enough,
        // even when overlay permission is revoked or the popup is cancelled before then.
        Runnable show = () -> {
            if (sRootView != root || !rootOwners.contains(window)) return;
            try {
                if (root.getWindowToken() != null) window.showAtLocation(root, gravity, x, y);
            } catch (RuntimeException e) {
                Log.w(TAG, "Cannot show the popup", e);
                // PopupWindow can set its showing flag before WindowManager rejects the token.
                dismissOrphanedPopup(window);
                removeRootView(window);
                return;
            }
            if (!window.isShowing()) removeRootView(window);
        };
        if (root.isAttachedToWindow()) show.run();
        else root.post(show);
    }

    /**
     * Whether the launcher's task is the most recently active one, of any display: the PiP panes'
     * virtual displays count too. That is on purpose: HandlerMain re-sends the launcher's app id to
     * the MCU while this is true, and com.syu.ms decides the same thing from getRunningTasks(1),
     * panes included. Judged by the screen alone (see DefaultDisplayTask) the two could keep
     * overriding each other.
     */
    @SuppressWarnings("deprecation")
    public static boolean isAppTop() {
        List<ActivityManager.RunningTaskInfo> list =
                sActivityManager != null ? sActivityManager.getRunningTasks(1) : null;
        if (list == null || list.isEmpty()) {
            return false;
        }
        // baseActivity is null for a task without activities.
        ComponentName base = list.get(0).baseActivity;
        return base != null && sApp.getPackageName().equals(base.getPackageName());
    }

    /**
     * Copies the Can_Back.ogg asset to Can_Back.bin, unless the existing file has the same content.
     * File work: runs off the main thread, see runDeferredStartupWork().
     */
    public void writeCanOgg() {
        File outFile = getWritableCanBackFile();
        if (outFile == null) {
            Log.w(TAG, "writeCanOgg: no writable storage");
            return;
        }
        try (InputStream asset = getAssets().open("Can_Back.ogg")) {
            if (sameAsLegacyFile(asset, outFile)) {
                return;
            }
            File parent = outFile.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                Log.w(TAG, "writeCanOgg: cannot create " + parent);
            }
            try (FileOutputStream out = new FileOutputStream(outFile)) {
                byte[] buffer = new byte[4096];
                int len;
                while ((len = asset.read(buffer)) != -1) {
                    out.write(buffer, 0, len);
                }
                out.flush();
            }
        } catch (Throwable t) {
            Log.w(TAG, "writeCanOgg failed safely", t);
        }
    }

    /**
     * Whether outFile is the legacy file and already holds the asset's content. The asset stream
     * is reset afterwards, so it can still be copied.
     */
    private static boolean sameAsLegacyFile(InputStream asset, File outFile) throws IOException {
        File existing = getReadableLegacyFile();
        if (existing == null || !outFile.equals(existing) || !asset.markSupported()) {
            return false;
        }
        try (InputStream existingIn = new FileInputStream(existing)) {
            asset.mark(asset.available());
            boolean same = ZipCompare.isSameZip(asset, existingIn);
            asset.reset();
            return same;
        }
    }

    /** /sdcard for the system build, else the app's scoped storage; null if that is unavailable. */
    private static File getWritableCanBackFile() {
        if (hasSystemPrivileges()) {
            return new File("/sdcard/Can_Back.bin");
        }
        File dir = sApp.getExternalFilesDir(null);
        return dir != null ? new File(dir, "Can_Back.bin") : null;
    }

    private static File getReadableLegacyFile() {
        if (!hasSystemPrivileges()) {
            return null;
        }
        File legacy = new File("/sdcard/Can_Back.bin");
        return legacy.exists() && legacy.canRead() ? legacy : null;
    }

    private void cfg() {
        CfgCustom.cfgCustom();
    }

    private void setupBase() {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams();
        lp.height = -1;
        lp.width = -1;
        lp.format = 1;
        lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        lp.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        sRootViewLp = lp;
        DebugView msgView = ObjApp.getMsgView();
        if (msgView.isDbg()) {
            ObjApp.getWindowManager().addView(msgView, msgView.getWindowLayoutParams());
        }
    }

    public View getRootView() {
        return sRootView;
    }

    public static Context getAppContext() {
        return sApp;
    }

    public static int getConfiguration() {
        return sApp.getResources().getConfiguration().orientation;
    }

    public static boolean isPortrait() {
        return getConfiguration() == 1;
    }

    private void initWindow() {
        Log.i("SCREEN", " LauncherApplication.getScreenWidth() == " + getScreenWidth() + "  LauncherApplication.getScreenHeight() = " + getScreenHeight() + "  smallestScreenWidth = " + getSmallestScreenWidth());
    }

    public static int getScreenHeight() {
        return getRealScreenSize().y;
    }

    public static int getScreenWidth() {
        return getRealScreenSize().x;
    }

    public static int getSmallestScreenWidth() {
        Configuration config = getAppContext().getResources().getConfiguration();
        return config.smallestScreenWidthDp;
    }

    public static Point getRealScreenSize() {
        if (sWindowManager == null) return new Point(0, 0);

        Display display = sWindowManager.getDefaultDisplay();
        Point screenSize = new Point();

        display.getRealSize(screenSize);
        return screenSize;
    }

    private void connectService() {
        MsToolkitConnection.getInstance().addObserver(ConnectionCanbus.getInstance());
        MsToolkitConnection.getInstance().addObserver(ConnectionMain.getInstance());
        MsToolkitConnection.getInstance().addObserver(ConnectionSound.getInstance());
        MsToolkitConnection.getInstance().addObserver(ConnectionCanUp.getInstance());
        MsToolkitConnection.getInstance().connect(this);
    }

    public void activityByIntentName(String value) {
        try {
            Intent intent = new Intent(value);
            defIntentSetForStartActivity(intent);
            startActivity(intent);
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot start " + value + ": " + e);
        }
    }

    private void defIntentSetForStartActivity(Intent intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.addFlags(Intent.FLAG_ACTIVITY_PREVIOUS_IS_TOP);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    private static void dismissOrphanedPopup(PopupWindow popup) {
        if (!popup.isShowing()) return;
        try {
            popup.dismiss();
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot dismiss a popup after its window was lost", e);
        }
    }

    /** Release the shared popup window only after its last user has gone. Main thread. */
    public static void removeRootView(PopupWindow window) {
        if (!rootOwners.remove(window) || !rootOwners.isEmpty()) return;
        View retired = sRootView;
        sRootView = null;
        if (retired != null) {
            try {
                sWindowManager.removeView(retired);
            } catch (IllegalArgumentException alreadyGone) {
                Log.d(TAG, "Popup root already removed");
            }
        }
    }

    public static boolean hasSystemPrivileges() {
        ApplicationInfo ai = sApp.getApplicationInfo();
        return ai.uid == android.os.Process.SYSTEM_UID || (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
    }

    /**
     * Whether a pane can be FYT's pinned PiP instead of a window: on every FYT platform but the
     * 7870, in the system and the standard version alike (see PinnedPip; the 7870 has no pinned
     * stack for the launcher to use, owner's decision). What it calls that a user app may be
     * refused (system properties, setPinnedStackVisible, forceStopPackage) is caught, see
     * WindowUtil.
     *
     * Known from the start of the process (DeviceIdentity), without waiting for StockSources.
     */
    public static boolean supportsPinnedPip() {
        return PinnedPip.supported(DeviceIdentity.chipset());
    }

    /** Whether the pane saved under modeKey is the pinned PiP, which is not where it is unsupported. */
    public static boolean isPinnedMode(SharedPreferences prefs, String modeKey) {
        return PinnedPip.mode(supportsPinnedPip(), prefs.getBoolean(modeKey, false));
    }

    /**
     * Puts every pane back to a window, if any is saved as pinned. Main thread; the write is apply().
     */
    /**
     * One of the two old Black / White settings into its colour (see the caller). The old key goes either way,
     * so this runs once; a colour that is already stored is not overwritten.
     */
    private static void migrateTint(SharedPreferences prefs, SharedPreferences.Editor editor, String oldKey,
                                    String newKey) {
        if (!prefs.contains(oldKey)) {
            return;
        }
        boolean black = false;
        try {
            black = prefs.getBoolean(oldKey, false);
        } catch (ClassCastException e) {
            // not the on/off value it should be: nothing to carry over
        }
        int tint = WidgetStyle.tintOfLegacyBlack(black);
        if (tint != WidgetStyle.NO_TINT && !prefs.contains(newKey)) {
            editor.putInt(newKey, tint);
        }
        editor.remove(oldKey);
    }

    public static void clearPinnedPipModes(SharedPreferences prefs, String why) {
        if (!prefs.getBoolean(Keys.PIP_FIRST_MODE, false)
                && !prefs.getBoolean(Keys.PIP_SECOND_MODE, false)
                && !prefs.getBoolean(Keys.PIP_THIRD_MODE, false)
                && !prefs.getBoolean(Keys.PIP_FOURTH_MODE, false)) {
            return;
        }
        prefs.edit()
                .putBoolean(Keys.PIP_FIRST_MODE, false)
                .putBoolean(Keys.PIP_SECOND_MODE, false)
                .putBoolean(Keys.PIP_THIRD_MODE, false)
                .putBoolean(Keys.PIP_FOURTH_MODE, false)
                .apply();
        Log.i(TAG, "Pinned PiP is not offered here (" + why + "): the panes are windows again");
    }

    /**
     * Whether this is an FYT unit. The rule is in FytPlatform; the answer is found once and kept,
     * see DeviceIdentity.
     */
    public static boolean isFytDevice() {
        return DeviceIdentity.isFyt();
    }

    /**
     * Whether settings show what only an FYT unit has (its music title source, night by car
     * lights, the radio widget, fuel statistics, the canbus reader): there, and in debug builds.
     */
    public static boolean showsFytOptions() {
        return BuildConfig.DEBUG || isFytDevice();
    }

    /**
     * Whether settings show an option that needs the launcher as system, root or Shizuku: where
     * it can work, and in debug builds anywhere. Without what it needs it does nothing there,
     * each one checks again when it runs.
     */
    public static boolean showsPrivilegedOption(boolean usable) {
        return usable || BuildConfig.DEBUG;
    }

    public static boolean isServiceRunning(Class<? extends Service> serviceClass) {
        ActivityManager activityManager = (ActivityManager) LauncherApplication.sApp.getSystemService(Context.ACTIVITY_SERVICE);
        if (activityManager != null) {
            List<ActivityManager.RunningServiceInfo> runningServices = activityManager.getRunningServices(Integer.MAX_VALUE);
            for (ActivityManager.RunningServiceInfo service : runningServices) {
                if (serviceClass.getName().equals(service.service.getClassName())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean sNoPaneHostLogged;

    /**
     * Whether the PiP panes can work here: wherever a VD host is there or on its way -- the
     * launcher installed as system (on Android 8-10 that is the framework's ActivityView), the
     * FYT VDHost Magisk module, or Shizuku (see vdhost/README.md). Being an FYT unit says nothing
     * of it: the standard version there without root or Shizuku would only wait for a host, and a
     * system install on another device has what the FYT one has. Root alone is not enough either:
     * without the module nothing would host the panes.
     */
    public static boolean canHostPips() {
        if (com.syu.util.WindowHostVdClient.canHostPanes()) return true;
        if (!sNoPaneHostLogged) {
            // Once per process, and the files of su are looked at on a thread of their own: this is asked on the main
            // thread (WindowUtil.removePip), where StrictMode reported the seven File.exists() of isRooted() at every
            // call (the A55's restart log of 2026-11-27)
            sNoPaneHostLogged = true;
            new Thread(() -> {
                if (isRooted()) {
                    Log.w(TAG, "PiP panes need the FYT VDHost Magisk module or Shizuku; neither is available");
                }
            }, "PaneHostNote").start();
        }
        return false;
    }

    /** Whether su is there or the build is a test one. It reads the file system: never on the main thread. */
    public static boolean isRooted() {
        String[] paths = {
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/system/su",
            "/vendor/bin/su",
            "/data/local/bin/su",
            "/data/local/xbin/su"
        };

        for (String path : paths) {
            if (new File(path).exists()) {
                return true;
            }
        }

        String tags = Build.TAGS;
        if (tags != null && tags.contains("test-keys")) {
            return true;
        }

        return false;
    }

    // ---------------------------------------------------------------------------------------------
    // Deferred startup work
    // ---------------------------------------------------------------------------------------------

    /** When not booting, the deferred startup work still runs after the first screen. */
    private static final long DEFERRED_STARTUP_WORK_MS = 3000L;

    /**
     * Startup work that neither the first screen nor the rest of the start needs. At a cold boot it
     * runs once the boot-time stall is over, by which time shared storage is mounted too:
     * writeCanOgg() used to run in onCreate() and failed with ENOENT on /sdcard at every boot. Its
     * file work runs off the main thread.
     */
    private void runDeferredStartupWork() {
        Thread canOgg = new Thread(this::writeCanOgg, "CanOggWriter");
        canOgg.setPriority(Thread.MIN_PRIORITY);
        canOgg.start();
        // A device restart always counts as a Baseline Profile usage session.
        BaselineProfileCompiler.scheduleIfNeeded(this, coldStart != null && coldStart.isColdBoot());
        VersionChecker.deleteInstalledUpdates(this);
        // After the stall of a boot (this runs after it): the bridge of fYT Rating is looked for
        // before the first resume of the launcher asks again
        FytRatingBridgeStarter.start(this, "process start");
        // Follows the home screen from here on by itself: the start has no part in it
        StartNotices.start(this, coldStart != null && coldStart.isColdBoot());
        // As well, and only where "Page indicator" is on: it is off by default and nothing is made then
        HomePageIndicator.start(this);
        // The same way, and only where "Corner radius" of "App widgets" was chosen
        HomeWidgetCorners.start(this);
        // And only where the drawer's folders have a look of their own ("Folders" of "App drawer")
        DrawerFolderStyles.start(this);
        // The finished pictures of the drawer's icons, made once the start is over
        DrawerIcons.start(this);
    }
}
