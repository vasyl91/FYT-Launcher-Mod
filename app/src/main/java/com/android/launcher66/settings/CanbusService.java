package com.android.launcher66.settings;

import com.android.launcher66.HomePrefs;
import com.android.launcher66.SysCalls;
import android.SystemProperties;
import android.annotation.SuppressLint;
import android.app.Service;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;

import com.android.launcher66.Folder;
import com.android.launcher66.HomeReceivers;
import com.android.launcher66.BackgroundChoice;
import com.android.launcher66.BarBackground;
import com.android.launcher66.BarWindows;
import com.android.launcher66.DrawerPipGate;
import com.android.launcher66.Launcher;
import com.android.launcher66.RoundedColorDrawable;
import com.android.launcher66.LauncherApplication;
import com.android.launcher66.R;
import com.android.launcher66.Workspace;
import com.syu.ipc.IModuleCallback;
import com.syu.module.IUiNotify;
import com.syu.module.canbus.DataCanbus;
import com.syu.util.HostAwait;
import com.syu.util.PaneWindows;
import com.syu.util.WindowHostVdClient;

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

public class CanbusService extends Service implements PropertyChangeListener {

    private static final String TAG = "CanbusService";
    /** The apps the fuel statistics are shown over; read at the start, see LauncherApplication. */
    public static final String APP_STATS_PREFS = "AppStatsPrefs";
    private AccessibilityManager accessibilityManager;
    private DeviceLocation.Handle locationUpdates;
    /**
     * Set first in onDestroy: no GPS request is made after it. Work posted before the end (a speed code from the
     * binder thread, a fix still queued, the code check stopping) could otherwise ask for updates that nothing would
     * ever remove, and the system would keep the service with them.
     */
    private boolean destroyed;
    private Runnable stopStatsReceiver;
    private AccessibilityManager.AccessibilityStateChangeListener accessibilityListener;
    private SharedPreferences prefs;
    /** The window's class of the last such broadcast, when the accessibility service sent it (for the log only). */
    private String mLastReportedClass;
    /** The last package of a Keys.ACCESIBILITY_SERVICE broadcast; see getCurrentActivityName(). */
    private String mLastReportedPackage;
    private Helpers helpers = new Helpers();
    private IBinder binder;
    private View absoluteStats;
    /**
     * The window of the stats on the home screen from Android 14 on: as wide as a page and left
     * where it is while the pages move, absoluteStats moving inside it (see addStatsView()). Null
     * before Android 14, where the stats are a window of their own size moved by WindowManager, and
     * for the stats over a map app.
     */
    private FrameLayout statsHost;
    private TextView consumptionTextView;
    private TextView mileageTextView;
    private WindowManager wm;  
    private String textColor = "#FFFFFFFF"; 
    private String curForegroundApp = "";
    private String prevView = "";
    private final PropertyChangeClass mPropertyChangeClass = new PropertyChangeClass();
    private boolean userLayout = false;
    private boolean userStats = false;
    private int statsWidthSelector;
    /** The codes of the settings; 0 = not set, the library's code (fuel, range) or the reader's (speed) is used then. */
    /** The automatic code check; null off an FYT unit. Main thread. */
    private CanbusAutoCheck autoCheck;
    /** The scale the speed code is read with now (see selectCodes()). */
    private int speedScaleOf = -1;
    private volatile int fuel = 0;
    private volatile int range = 0;
    private volatile int rpm = 0;
    private volatile int speed = 0;
    /** The codes in use: those of the settings, else those the library knows for the car, else 0. */
    private volatile int fuelCode = 0;
    private volatile int rangeCode = 0;
    /** The speed code in use: that of the settings, else the one the code reader found, else 0 (the GPS). */
    private volatile int speedCode = 0;
    /** The RPM code in use: that of the settings, else the one the code reader found, else 0 (no RPM). */
    private volatile int rpmCode = 0;
    /**
     * Which pair of the library's fuel and range codes the radio reports (the codes moved between the versions of
     * the canbus module); null for a car the library has no pair for. The codes of the settings come before it.
     */
    private volatile CodePairChooser pairChooser;
    private int pairCarId;
    /** The choice last written to the settings, to write only a change. Main thread. */
    private String pairSaved = "";
    /** The last value of each code the service listens to, to show the values of a pair that has just been chosen. */
    private final Map<Integer, Integer> lastCodeValues = new ConcurrentHashMap<>();
    /**
     * Where the protocol of the car reports the unit of the instantaneous consumption (the U record of the canbus
     * library), or null: the library does not say, and the unit is then not known.
     */
    private volatile FuelUnit fuelUnit;
    /** The widget shows the car's value in litres per hour now (it must change back when the speed rises). Main thread. */
    private boolean fuelShownPerHour;
    /** The last values of the codes above, from the update of com.syu.ms (binder thread). */
    private volatile int fuelRaw = 0;
    private volatile int fuelValue = 0;
    private volatile int rangeValue = 0;
    private volatile int rpmValue = 0;
    private volatile int speedValue = 0;
    /**
     * The estimate of the consumption where the car gives none, learned from its own values; null without a
     * fuel code (no estimate then). Main thread.
     */
    private FuelModel fuelModel;
    private String fuelModelKey;
    private long fuelModelSavedAt;
    private FuelModel.SpeedScale speedScale = new FuelModel.SpeedScale(0);
    private static final long FUEL_MODEL_SAVE_MS = 60_000L;
    /**
     * The codes of com.syu.ms come only when they change: at a stop the speed stays 0 and the fuel "no value", so nothing
     * would recompute the estimate, and it would stay where it was on the way down to the idle (the smoothing goes on only
     * with each estimate). With no new speed or fuel value for this long (ms), the estimate is computed again.
     */
    private static final long FUEL_TICK_MS = 1_000L;
    /** The last time the estimate was computed (ms). Main thread. */
    private long fuelRefreshedAt;
    private final Runnable fuelTick = new Runnable() {
        @Override
        public void run() {
            long now = System.currentTimeMillis();
            if (fuelModel != null && now - fuelRefreshedAt >= FUEL_TICK_MS - 100
                    && (fuelModel.carGivesNoValue(now) || fuelModel.fuelCutOff(now))) {
                touchRpm(now);
                refreshFuelEstimate();
            }
            uiHandler.postDelayed(this, FUEL_TICK_MS);
        }
    };
    /** Above this speed (km/h) the car counts as driving, for the choice of the pair of codes. */
    private static final double DRIVING_KMH = 5.0;

    private Workspace workspaceRef = null;
    private ViewTreeObserver.OnScrollChangedListener workspaceScrollListener = null;
    private ViewTreeObserver workspaceObserver;
    private java.lang.ref.WeakReference<Launcher> statsOwner;
    private WindowManager.LayoutParams statsLayoutParams = null;
    /** The stats window is in the WindowManager (StatsOverlayAlpha has been told). */
    private boolean statsWindowAdded;
    private int statsAbsoluteBaseX = 0; // absolute X in pixels (page index * pageWidth + local offset)
    private int statsPageWidth = 0;
    int statsWidth;
    int statsHeight;
    int statsTopLeftX, statsTopLeftY;

    /** Set for the lifetime of the service; see Launcher.isServiceRunning(). */
    private static volatile boolean sRunning;

    /** The pair of codes in use for a car, for the settings. */
    private static final class PairInfo {
        final int carId;
        final CodePairChooser.Status status;

        PairInfo(int carId, CodePairChooser.Status status) {
            this.carId = carId;
            this.status = status;
        }
    }

    private static volatile PairInfo sPairInfo;

    /** The pair of fuel and range codes in use for the car (confirmed or not), from the running service; else null. */
    static CodePairChooser.Status pairStatus(int carId) {
        PairInfo info = sPairInfo;
        return info != null && info.carId == carId ? info.status : null;
    }

    /** The running service, for onPagesFrame(); main thread. */
    private static CanbusService sInstance;

    /**
     * Main thread, from Workspace in the animation phase of each frame the pages move in, with the
     * scroll the pages will be drawn with in that frame. The stats then move in the same frame as
     * the pages; from the workspace's scroll listener alone they came a frame later, as that runs
     * in the draw.
     */
    public static void onPagesFrame(int scrollX) {
        CanbusService service = sInstance;
        if (service != null) {
            service.updateStatsPositionForScroll(scrollX);
        }
    }

    public static boolean isRunning() {
        return sRunning;
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    @Override
    public void onCreate() {
        super.onCreate();
        sRunning = true;
        sInstance = this;
        Log.d(TAG, "Service created");
        // A limit raised by a process that died without onDestroy goes back now
        StatsOverlayAlpha.onWindowHiddenNow(this);
        // The application's context: it has the file's path already, this service's would look it up
        prefs = HomePrefs.of(getApplicationContext());
        userLayout = prefs.getBoolean(Keys.USER_LAYOUT, false);
        userStats = prefs.getBoolean(Keys.USER_STATS, false);
        helpers = new Helpers();
        if (LauncherApplication.isFytDevice()) {
            statsCallback = new StatsCallback(this);
            autoCheck = new CanbusAutoCheck(getApplicationContext(), uiHandler);
            autoCheck.setPhaseListener(() -> updateLocationNeed("the code check's phase"));
            CanbusLibrary.preload(getApplicationContext());
        }
        // The application owns the asynchronous registration. The service can
        // disappear while the call is in progress. Keep FYT registration synchronous.
        if (statsCallback == null) {
            stopStatsReceiver = HomeReceivers.registerStats(getApplicationContext(), pipReceiver, statsFilter());
        }
        accessibilityManager = (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        registerAccessibilityEventListener();
        // Only a car callback can create a fuel model. LocationNeed always gives
        // NONE on phones, where this service only needs the statistics windows.
        if (statsCallback != null) {
            registerBarometer();
            requestLocationUpdates();
            uiHandler.postDelayed(fuelTick, FUEL_TICK_MS);
        }

        mPropertyChangeClass.addObserver(Keys.ALLAPPS, this);
        mPropertyChangeClass.addObserver(Keys.FUELSTATS, this);
        if (statsCallback != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(pipReceiver, statsFilter(), Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(pipReceiver, statsFilter());
            }
        }
    }

    private static IntentFilter statsFilter() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Keys.PIP_STARTED);
        filter.addAction(Keys.PIP_REMOVED);
        filter.addAction(Keys.LIST_OPEN);
        filter.addAction(Keys.LIST_CLOSE);
        filter.addAction(Keys.OVERVIEW_MODE_OPEN);
        filter.addAction(Keys.OVERVIEW_MODE_CLOSE);
        filter.addAction(Keys.STATS_APP_FOREGROUND);
        filter.addAction(Keys.ALL_APPS);
        filter.addAction(Keys.ALL_APPS_VISIBLE);
        filter.addAction(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);
        filter.addAction(Keys.RECYCLER_APP);
        filter.addAction(Keys.RECYCLER_APP_MAP);
        filter.addAction(Keys.ACCESIBILITY_SERVICE);
        return filter;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "Service started");
        if (intent != null) {
            fuel = intent.getIntExtra("fuel", 0);
            range = intent.getIntExtra("range", 0);
            rpm = intent.getIntExtra("rpm", 0);
            speed = intent.getIntExtra("speed", 0);
        } else {
            // A sticky restart brings no intent: the codes are the ones of the settings
            readSavedCodes();
            Log.i(TAG, "restarted without an intent, the codes are those of the settings");
        }
        // Until the library says otherwise (mNotifyCar) the codes of the settings are the ones in use
        fuelCode = fuel;
        rangeCode = range;
        addStatsViewMainScreen();
        addNotify();
        // The permission may have been given since onCreate
        retryLocationUpdates();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        destroyed = true;
        sRunning = false;
        if (sInstance == this) {
            sInstance = null;
            sPairInfo = null;
        }
        uiHandler.removeCallbacks(fuelTick);
        // Before the code check stops: its last phase change asks for the GPS (updateLocationNeed), which is refused now
        removeLocationUpdates();
        saveFuelModel();
        if (autoCheck != null) {
            autoCheck.destroy();
            autoCheck = null;
        }
        Log.d(TAG, "Service destroyed");
        unregisterBarometer();
        unregisterAccessibilityEventListener();
        if (hostWait != null) {
            hostWait.cancel();
            hostWait = null;
        }
        ForegroundAppTracker.stop();
        mPropertyChangeClass.deleteObserver(Keys.ALLAPPS, this);
        mPropertyChangeClass.deleteObserver(Keys.FUELSTATS, this);
        if (stopStatsReceiver != null) {
            stopStatsReceiver.run();
            stopStatsReceiver = null;
        } else {
            try {
                unregisterReceiver(pipReceiver);
            } catch (IllegalArgumentException e) {
                Log.w(TAG, "pipReceiver was not registered", e);
            }
        }
        removeNotify();
        // The remote process keeps the stub for a while: it must not keep this service.
        if (statsCallback != null) statsCallback.detach();
        removeView();
        StatsOverlayAlpha.onWindowHiddenNow(this);
        Intent broadcastIntent = new Intent(this, ServiceRestarter.class);
        SysCalls.sendBroadcast(CanbusService.this, broadcastIntent);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    /*
     * Whether StateAccessibilityService is switched on is read from the settings, not from
     * AccessibilityManager.isEnabled(): after a restart the system binds the accessibility services
     * only ~25 s into the boot, and until then isEnabled() is false for a service the user switched
     * on long ago. At every cold boot this opened the accessibility settings over the launcher
     * (capture 05-10-2026 04:45:30), where they stayed until the user went back, ~23 s, with the
     * PiP panes waiting behind them.
     */
    private void registerAccessibilityEventListener() {
        // With system privileges, or a VD host (root or Shizuku), the foreground app comes from
        // the task stack, and the accessibility service (and its settings screen) is not needed.
        if (ForegroundAppTracker.start(this)) {
            return;
        }
        if (accessibilityManager == null) {
            return;
        }
        accessibilityManager.addAccessibilityStateChangeListener(accessibilityListener = enabled -> {
            if (enabled) {
                Log.d(TAG, "Accessibility service enabled");
            } else if (!isStateServiceSwitchedOn()) {
                Log.d(TAG, "Accessibility service disabled");
                openAccessibilitySettingsIfNeeded();
            }
        });
        if (!accessibilityManager.isEnabled() && !isStateServiceSwitchedOn()) {
            Log.d(TAG, "Accessibility service is not enabled");
            openAccessibilitySettingsIfNeeded();
        }
    }

    /**
     * Not while a VD host reports the foreground app, nor while one is on its way: Shizuku binds
     * a moment after the start, and ForegroundAppTracker takes over as soon as it is there.
     */
    private void openAccessibilitySettingsIfNeeded() {
        if (ForegroundAppTracker.isActive() || WindowHostVdClient.canHostPanes()) {
            Log.d(TAG, "Accessibility settings not opened: the VD host reports the foreground app");
            return;
        }
        if (HostAwait.isExpected(this)) {
            // Shizuku installed but not running yet (the 7870 starts it minutes after the launcher):
            // the settings opened over the launcher at the start, before it. The window is the boot's
            // for a start in the first minutes, a wake's later; a host that attaches ends the question
            // (canHostPanes() is true then), one that does not leaves what was done before.
            if (hostWait != null) return;
            hostWait = HostAwait.await(HostAwait.windowForUptime(SystemClock.elapsedRealtime()),
                    "accessibility settings", attached -> {
                hostWait = null;
                if (attached || ForegroundAppTracker.isActive() || WindowHostVdClient.canHostPanes()
                        || isStateServiceSwitchedOn()) {
                    Log.d(TAG, "Accessibility settings not opened: the VD host reports the foreground app");
                    return;
                }
                openAccessibilitySettings();
            });
            return;
        }
        openAccessibilitySettings();
    }

    /** The wait for a VD host before the accessibility settings are opened; main thread. */
    private HostAwait.Handle hostWait;

    /** StateAccessibilityService is on in the accessibility settings (bound or not yet). */
    private boolean isStateServiceSwitchedOn() {
        try {
            if (Settings.Secure.getInt(getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, 0) != 1) {
                return false;
            }
            String enabled = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (enabled == null) {
                return false;
            }
            ComponentName ours = new ComponentName(this, StateAccessibilityService.class);
            for (String entry : enabled.split(":")) {
                ComponentName component = ComponentName.unflattenFromString(entry);
                if (ours.equals(component)) {
                    return true;
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Could not read the accessibility settings", e);
        }
        return false;
    }

    private void openAccessibilitySettings() {
        Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY);
        intent.addFlags(Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        LauncherApplication.sApp.startActivity(intent);
    }
    
    private void unregisterAccessibilityEventListener() {
        if (accessibilityManager != null && accessibilityListener != null) {
            accessibilityManager.removeAccessibilityStateChangeListener(accessibilityListener);
        }
    }
    
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    /**
     * The codes are read the way the code reader reads them: straight from com.syu.ms, whatever the
     * callback of the car (Callback_XXXX) registered. DataCanbus.DATA and NOTIFY_EVENTS only know the
     * codes that callback registered, and for a car the launcher has no callback for, only code 0.
     */
    private StatsCallback statsCallback;

    /**
     * The binder stub com.syu.ms holds. The remote process keeps a proxy to it (a JNI global
     * reference) for minutes after unregister, until its own GC runs, and an anonymous class would
     * keep the whole service alive meanwhile. This one is static and reaches the service only through
     * a field that onDestroy clears.
     */
    private static final class StatsCallback extends IModuleCallback.Stub {
        private volatile CanbusService target;

        StatsCallback(CanbusService target) {
            this.target = target;
        }

        /** The service ended: the stub no longer refers to it. */
        void detach() {
            target = null;
        }

        @Override
        public void update(int updateCode, int[] ints, float[] flts, String[] strs) {
            CanbusService service = target;
            if (service == null) {
                return;
            }
            try {
                service.onStatsCode(updateCode, ints);
            } catch (RuntimeException | LinkageError e) {
                // The name of the area is built here, not before every call: this runs for every message.
                FytCompat.report("canbus.stats code " + updateCode, e);
            }
        }
    }

    private void onStatsCode(int updateCode, int[] ints) {
        if (ints == null || ints.length == 0) {
            return;
        }
        int value = ints[0];
        lastCodeValues.put(updateCode, value);
        CodePairChooser chooser = pairChooser;
        if (chooser != null && chooser.onValue(updateCode, value)) {
            uiHandler.post(this::onPairChanged);
        }
        if (updateCode == fuelCode) {
            fuelRaw = value;
            fuelValue = fuelFromRaw(value);
            uiHandler.post(this::mUpdaterOilExpend);
        }
        FuelUnit unit = fuelUnit;
        if (unit != null && unit.unitCode() == updateCode) {
            uiHandler.post(this::onFuelUnitChanged);
        }
        if (updateCode == rangeCode) {
            rangeValue = value;
            uiHandler.post(this::mUpdaterDrivingMileage);
        }
        if (updateCode == rpmCode) {
            rpmValue = value;
            uiHandler.post(this::mUpdaterRPM);
        }
        if (updateCode == speedCode) {
            speedValue = value;
            uiHandler.post(this::onSpeedCode);
        }
    }

    /** The codes registered with statsCallback; main thread. */
    private final Set<Integer> statsCodesRegistered = new HashSet<>();

    /**
     * The car is known (it is zeroed when the connection to com.syu.ms drops, and set again when it
     * is back): register the codes, and send the car the request of its fuel screen if it has one.
     * The fuel and range codes are those of the settings; where none is set, those of the library.
     */
    private final IUiNotify mNotifyCar = (updateCode, ints, flts, strs) -> {
        int carId = DataCanbus.DATA[1000];
        if (carId == 0) {
            return;
        }
        final Context app = getApplicationContext();
        // The library may still be loading, and loading reads files: not on this thread
        CanbusLibrary.executor().execute(() -> FytCompat.run("canbus.carcodes", () -> {
            CanbusLibrary.Library library = CanbusLibrary.loadBlocking(app);
            List<CanbusLibrary.CarCodes> pairs = library.codePairsFor(carId);
            FuelUnit unit = library.unitFor(carId);
            uiHandler.post(() -> {
                if (sInstance != this) {
                    return;
                }
                fuelUnit = unit;
                setUpPairs(carId, pairs);
                selectCodes(carId);
                if (autoCheck != null) {
                    autoCheck.onCarChanged(carId);
                }
            });
        }));
        CanbusLibrary.sendForCar(app, carId);
    };

    private final BroadcastReceiver pipReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            try {
                if(intent.getAction() != null) {
                    switch (intent.getAction()) {
                        case Keys.PIP_STARTED:
                            curForegroundApp = "com.android.launcher66";
                            mPropertyChangeClass.setString(Keys.FUELSTATS, curForegroundApp);
                            if (absoluteStats != null && !"main".equals(absoluteStats.getTag())) {
                                //removeView();  
                                addStatsViewMainScreen();                          
                            } else {
                                addStatsViewMainScreen();
                            }
                            break;
                        case Keys.PIP_REMOVED, Keys.RECYCLER_APP:
                            removeView();
                            break;
                        case Keys.RECYCLER_APP_MAP, Keys.STATS_APP_FOREGROUND:
                            //removeView();
                            addStatsView(true);
                            break;
                        case Keys.LIST_OPEN, Keys.OVERVIEW_MODE_OPEN:
                            curForegroundApp = "com.android.launcher66";
                            mPropertyChangeClass.setString(Keys.FUELSTATS, curForegroundApp);
                            removeView();
                            break;
                        case Keys.LIST_CLOSE:
                            curForegroundApp = "com.android.launcher66";
                            mPropertyChangeClass.setString(Keys.FUELSTATS, curForegroundApp);
                            if (absoluteStats != null && !"main".equals(absoluteStats.getTag())) {
                                //removeView();
                                addStatsViewMainScreen();                                
                            }
                            break;
                        case Keys.OVERVIEW_MODE_CLOSE:
                            curForegroundApp = "com.android.launcher66";
                            mPropertyChangeClass.setString(Keys.FUELSTATS, curForegroundApp);
                            // needs a while to properly return current page id
                            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                                if (absoluteStats != null && !"main".equals(absoluteStats.getTag())) {
                                    //removeView();
                                    addStatsViewMainScreen();
                                }
                            }, 1000);
                            break;
                        case Keys.ALL_APPS, Keys.ALL_APPS_VISIBLE:
                            // A quick close can finish before the opening broadcast arrives.
                            Launcher owner = Launcher.getLauncher();
                            if (!DrawerPipGate.blocks() && owner != null && owner.mAppsCustomizeTabHost != null
                                    && owner.mAppsCustomizeTabHost.getVisibility() != View.VISIBLE) break;
                            curForegroundApp = "com.android.launcher66";
                            mPropertyChangeClass.setBoolean(Keys.ALLAPPS, true);
                            mPropertyChangeClass.setString(Keys.FUELSTATS, curForegroundApp);
                            removeView();
                            break;
                        case Intent.ACTION_CLOSE_SYSTEM_DIALOGS:
                            String reason = intent.getStringExtra(Keys.SYSTEM_DIALOG_REASON_KEY);
                            if (reason != null) {
                                if (reason.equals(Keys.SYSTEM_DIALOG_REASON_HOME_KEY)) {
                                    // One reference: the static can be cleared while this runs.
                                    final Launcher launcher = Launcher.getLauncher();
                                    if (launcher == null || launcher.mWorkspace == null) {
                                        // Launcher not running, or mWorkspace not created yet
                                        return;
                                    }
                                    // PinnedPipFocus: false whenever the pinned PiP is shown,
                                    // also right after a touch on the launcher (PinnedPipFocus's
                                    // window has the focus then), as before PinnedPipFocus.
                                    final boolean alreadyOnHome = launcher.mHasFocus;
                                    Folder openFolder = launcher.getWorkspace().getOpenFolder();
                                    // In all these cases, only animate if we're already on home
                                    launcher.mWorkspace.exitWidgetResizeMode();
                                    if (alreadyOnHome && launcher.mState == Launcher.State.WORKSPACE && !launcher.mWorkspace.isTouchActive() &&
                                            openFolder == null) {
                                        curForegroundApp = "com.android.launcher66";
                                        mPropertyChangeClass.setString(Keys.FUELSTATS, curForegroundApp);
                                    }
                                } else if (reason.equals(Keys.SYSTEM_DIALOG_REASON_RECENT_APPS)) {
                                    helpers.setWasInRecents(true);
                                    mPropertyChangeClass.setBoolean(Keys.ALLAPPS, false);
                                }                    
                            }
                            break;
                        case Keys.ACCESIBILITY_SERVICE:
                            String packageName = intent.getStringExtra("package_name");
                            if (packageName == null) {
                                break;
                            }
                            mLastReportedPackage = packageName;
                            mLastReportedClass = intent.getStringExtra("class_name");
                            if (packageName.equals("com.android.launcher3")) {
                                helpers.setInRecent(true);
                                helpers.setInAllApps(false);
                                helpers.setInWidgets(false);
                                helpers.setWasInRecents(true);
                                curForegroundApp = "com.android.launcher66";
                                mPropertyChangeClass.setString(Keys.FUELSTATS, curForegroundApp);
                                removeView();
                            } else {
                                helpers.setInRecent(false);
                            }
                            currentForegroundApplication(packageName);
                            // After the service's own decisions: a window that does not belong to what is
                            // in front now goes (StatsWindowRule)
                            enforceWindowOwner(packageName);
                            break;
                        default:
                            break;
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error receiving broadcast: " + e.getMessage());
            }
        }

        private void currentForegroundApplication(String packageName) {
            SharedPreferences statsPrefs = getApplicationContext().getSharedPreferences(APP_STATS_PREFS, MODE_PRIVATE);
            Set<String> apps = new HashSet<>(statsPrefs.getStringSet("stats_apps", new HashSet<>()));
            String appPackageName = SystemProperties.get("persist.launcher.packagename", "");
            if (packageName.contains(":")) {
                packageName = packageName.substring(0, packageName.indexOf(":"));
            }
            if (apps.contains(packageName)) {
                // The first app of the list reported in front since the process started: what was in front
                // before a restart was not known, and an app's window waited for this (StatsWindowRule)
                mForegroundKnown = true;
            }
            if (packageName.contains("com.android.launcher66") && !helpers.isForegroundAppOpened()) {
                curForegroundApp = "com.android.launcher66";
            } 
            if (!appPackageName.isEmpty() && packageName.contains(appPackageName) && (helpers.hasPipStarted() || helpers.isInRecent()) && !helpers.isForegroundAppOpened()) {
                curForegroundApp = "com.android.launcher66";
            }
            if (apps.contains(packageName)) {
                if (!appPackageName.isEmpty() && packageName.contains(appPackageName) && (helpers.hasPipStarted() || helpers.isInRecent() || helpers.isInOverviewMode()) && !helpers.isForegroundAppOpened()) {
                    curForegroundApp = "com.android.launcher66";
                } else if (!helpers.isInOverviewMode() || !helpers.isListOpen() || !helpers.isInRecent()) {
                    curForegroundApp = packageName;
                }
            }
            
            // An app that is not in the list is in front for real: the app of the list that was in front before
            // it is not (it was left in curForegroundApp, and nothing took it out)
            Launcher front = Launcher.getLauncher();
            boolean frontResumed = front != null
                    && front.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED);
            if (StatsWindowRule.forgetForeground(frontResumed,
                    StatsWindowRule.isOwn(packageName, getPackageName(), appPackageName),
                    apps.contains(packageName), isApp(packageName)) && !curForegroundApp.isEmpty()) {
                Log.i(TAG, "Stats window: " + packageName + " is in front, the app of the list ("
                        + curForegroundApp + ") is not");
                curForegroundApp = "";
            }

            Launcher launcher = Launcher.getLauncher();
            if (launcher != null && launcher.mAppsCustomizeTabHost != null) {
                if (helpers.userWasInRecents() && !getCurrentActivityName().equals("com.android.launcher66")) {
                    helpers.setInRecent(false);
                    helpers.setInAllApps(false);
                    helpers.setInWidgets(false);
                    helpers.setWasInRecents(true);
                    mPropertyChangeClass.setBoolean(Keys.ALLAPPS, false);
                } else {
                    mPropertyChangeClass.setBoolean(Keys.ALLAPPS, helpers.allAppsVisibility(launcher.mAppsCustomizeTabHost.getVisibility()));
                }
            }  
            mPropertyChangeClass.setString(Keys.FUELSTATS, curForegroundApp);
        }
    };

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        switch (evt.getPropertyName()) {
            case Keys.ALLAPPS:
                Log.i("allappsChange", "\t(" + evt.getOldValue() + " -> " + evt.getNewValue() + ")");
                String val = String.valueOf(evt.getNewValue());
                if (val.contains("true") || val.contains("false")) {
                    Log.i("val", val);
                    helpers.setInAllApps(Boolean.parseBoolean(val));
                    if (Boolean.parseBoolean(val) && !curForegroundApp.contains("com.android.launcher")) {
                        removeView();
                    }                
                }
                break;
            case Keys.FUELSTATS:
                Log.i("fuelStatsChange", "\t(" + evt.getOldValue() + " -> " + evt.getNewValue() + ")");
                if (String.valueOf(evt.getNewValue()).isEmpty()) {
                    // No app of the list in front (an app outside it is): nothing to show, nothing to put up
                    removeView();
                    break;
                }
                if (String.valueOf(evt.getNewValue()).contains("com.android.launcher")) {
                    helpers.setForegroundAppOpened(false);
                }
                if (!String.valueOf(evt.getNewValue()).contains("com.android.launcher") 
                    && !helpers.isInAllApps() 
                    && !helpers.isInRecent() 
                    && !helpers.hasPipStarted() 
                    && !getCurrentActivityName().equals("com.android.settings")) {
                    helpers.setForegroundAppOpened(true);
                    removeView();
                    addStatsView(true);                   
                } else if (!helpers.hasPipStarted() || helpers.isInOverviewMode() || (helpers.isListOpen() && !helpers.isForegroundAppOpened())) {
                    removeView();
                }
                break;
            default:
                break;
        } 
    }   

    /**
     * The app in front: the one ForegroundAppTracker last reported when it runs (the task stack,
     * apps only), else the most recently used one by UsageStatsManager. That is a binder call
     * reading a day of usage, on the main thread: 2.3 s right after a boot (FYT, Android 10).
     */
    private String getCurrentActivityName() {
        String reported = mLastReportedPackage;
        if (reported != null && ForegroundAppTracker.isActive()) {
            return reported;
        }
        String currentApp = "NULL";
        UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        long time = System.currentTimeMillis();
        List<UsageStats> appList = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, time - 1000 * 1000, time);
        if (appList != null && !appList.isEmpty()) {
            SortedMap<Long, UsageStats> mySortedMap = new TreeMap<>();
            for (UsageStats usageStats : appList) {
                mySortedMap.put(usageStats.getLastTimeUsed(), usageStats);
            }
            if (!mySortedMap.isEmpty()) {
                currentApp = Objects.requireNonNull(mySortedMap.get(mySortedMap.lastKey())).getPackageName();
            }
        }
        return currentApp;
    }
    
    /** Main thread. Only the home sub-window can stay underneath the moving drawer. */
    public static void hideStatsForDrawer(boolean slidingAboveHome) {
        CanbusService service = sInstance;
        if (service == null || (slidingAboveHome && service.statsAsSubWindow)) return;
        if (StatsWindowRule.shown(service.prevView) == StatsWindowRule.Shown.HOME) {
            service.removeView(true);
        }
    }

    /** PIP_STARTED may already have run while the drawer was still sliding away. Main thread. */
    public static void onDrawerClosed() {
        CanbusService service = sInstance;
        if (service != null) service.showHomeStatsIfReady();
    }

    private void addStatsViewMainScreen() {
        uiHandler.postDelayed(this::showHomeStatsIfReady, 200);
    }

    private Launcher pendingStatsHome;

    /** Keep CAN data collection live. Only the Home overlay waits for widgets to draw. */
    public static void workspaceBound(Launcher owner) {
        CanbusService service = sInstance;
        if (service == null || service.pendingStatsHome != owner) return;
        service.pendingStatsHome = null;
        android.view.Choreographer.getInstance().postFrameCallback(frame -> service.uiHandler.post(() -> {
            if (owner == Launcher.getLauncher() && !owner.isDestroyed() && !owner.isFinishing()) {
                service.showHomeStatsIfReady();
            }
        }));
    }

    private void showHomeStatsIfReady() {
        if (sInstance != this || CrashLoopGuard.isSafeMode() || DrawerPipGate.blocks()) return;
        Launcher launcher = Launcher.getLauncher();
        if (launcher == null || launcher.mAppsCustomizeTabHost == null
                || helpers.allAppsVisibility(launcher.mAppsCustomizeTabHost.getVisibility())) return;
        // hasPipStarted survives a restart. Never show home stats over a restored foreground app.
        if (launcher.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)
                && prefs.getBoolean(Keys.USER_LAYOUT, false)
                && prefs.getBoolean("main_screen_stats", true)
                && helpers.hasPipStarted()) {
            if (LauncherApplication.isFytDevice() && launcher.isWorkspaceLoading()) {
                pendingStatsHome = launcher;
                return;
            }
            addStatsView(false);
        }
    }

    /** An app of the list has been reported in front since the process started (StatsWindowRule.mayShowAppWindow). */
    private boolean mForegroundKnown;

    private void addStatsView(boolean mapApp) {
        if ((mapApp && prevView.equals("app"))
         || (!mapApp && prevView.equals("main"))) {
            return;
        }
        if (mapApp && !StatsWindowRule.mayShowAppWindow(mForegroundKnown)) {
            Log.i(TAG, "Stats window: no app of the list reported in front yet, an app's window waits");
            return;
        }
        removeView();
        userLayout = prefs.getBoolean(Keys.USER_LAYOUT, false);
        userStats = prefs.getBoolean(Keys.USER_STATS, false);
        if (userLayout && userStats) {
            textColor = prefs.getString("stats_color", "#FFFFFFFF");
            // "Choose background for statistics": no background, a picture, or the user's own colour
            BackgroundChoice statsBackground = BarBackground.statsChoice(prefs);
            boolean verticalBar = prefs.getBoolean(Keys.VERTICAL_BAR, false);
            int margin = Integer.parseInt(prefs.getString(Keys.LAYOUT_MARGIN, "5"));
            int radius;

            wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
            LayoutInflater li = (LayoutInflater) getSystemService(Context.LAYOUT_INFLATER_SERVICE);
            int verticalBarSize = Launcher.calculatedVerticalBarWidth;
            StatsWindowSize.syncSavedRectangle(this, prefs, mapApp);
            statsWidthSelector = prefs.getInt(mapApp ? Keys.APP_STATS_WIDTH_SELECTOR : Keys.STATS_WIDTH_SELECTOR, 0);
            // From the size, not from the width saved: the saved widths of the large and the medium window (from their
            // longer line), the small one a quarter of the screen less 5 % (the editor does the same sum, so that the old
            // saves are right too)
            statsWidth = StatsWindowSize.widthFor(this, statsWidthSelector, Launcher.calculatedStatsWidth,
                    getScreenWidth(), margin);
            statsHeight = Launcher.calculatedStatsHeight;

            if (getResources().getDisplayMetrics().widthPixels <= 1024
                || (getResources().getDisplayMetrics().heightPixels <= 1024 && getResources().getDisplayMetrics().heightPixels != 720)) {
                radius = 10;
            } else if (getResources().getDisplayMetrics().heightPixels == 720) {
                radius = 12;
            } else {
                radius = 14;            
            } 
            if (mapApp) {
                int maxBorderX = getScreenWidth();
                statsTopLeftX = prefs.getInt("appStatsTopLeftX", maxBorderX - statsWidth - margin);
                statsTopLeftY = prefs.getInt("appStatsTopLeftY", margin + getStatusBarHeight()) + getStatusBarHeight();
            } else {
                // Shifted by the bar's width only when the vertical bar is on the left of the page the window
                // is for (the first one, and with 'Vertical bar on every page' the others)
                if (verticalBar && BarLayouts.verticalOnPage(prefs, prefs.getInt(Keys.STATS_SCREEN, 1) - 1)
                        && !BarLayouts.sides(prefs, true).right) {
                    statsTopLeftX = prefs.getInt("statsTopLeftX", margin + 10) + verticalBarSize;
                } else {
                    statsTopLeftX = prefs.getInt("statsTopLeftX", margin + 10);
                }   
                // Below the page's top on the screen, where the creator puts it (Launcher.getPageTopOnScreen())
                Launcher pageLauncher = Launcher.getLauncher();
                statsTopLeftY = prefs.getInt("statsTopLeftY", margin + 10)
                        + (pageLauncher != null ? pageLauncher.getPageTopOnScreen() : getStatusBarHeight());
            }
            
            absoluteStats = li.inflate(R.layout.absolute_stats, null); 

            TextView consumptionTV = absoluteStats.findViewById(R.id.instantaneous_consumption_str);
            TextView mileageTV = absoluteStats.findViewById(R.id.driving_mileage_str);

            if (statsWidthSelector == 1) {
                consumptionTV.setText(consumptionTV.getContext().getString(R.string.instantaneous_consumption_mini));
                mileageTV.setText(mileageTV.getContext().getString(R.string.driving_mileage_mini));
            } else if (statsWidthSelector == 2) {
                consumptionTV.setText("");
                mileageTV.setText(""); 
            }
            // One font for the three windows, worked out from the small one (never above the standard size)
            float fontPx = StatsWindowSize.fontPx(this, prefs);
            applyStatsTextSize(fontPx, consumptionTV, mileageTV);

            consumptionTextView = absoluteStats.findViewById(R.id.instantaneous_consumption_val);
            mileageTextView = absoluteStats.findViewById(R.id.driving_mileage_val);

            if (statsWidthSelector == 2) {
                setValueText(consumptionTextView, R.string.instantaneous_consumption_val_mini, "0.0");
                setValueText(mileageTextView, R.string.driving_mileage_val_mini, "-.-");
            } else {
                setValueText(consumptionTextView, R.string.instantaneous_consumption_val, "0.0");
                setValueText(mileageTextView, R.string.driving_mileage_val, "-.-");
            }

            applyStatsTextSize(fontPx, consumptionTextView, mileageTextView);
            // The saved widths and the font fit each other: this only shrinks the font where the window is cut to the screen
            // (or the margin changed since), the same measuring as the saved widths
            fitStatsText(this, statsWidthSelector, statsWidth, statsHeight, consumptionTV, consumptionTextView, mileageTV,
                    mileageTextView);
            if (statsBackground.kind == BackgroundChoice.Kind.CUSTOM) {
                // The colour with its transparency, in the rounded shape the coloured background always had
                GradientDrawable shape =  new GradientDrawable();
                shape.setCornerRadius(radius);
                shape.setColor(statsBackground.color);
                absoluteStats.setBackground(shape);
            } else if (statsBackground.kind == BackgroundChoice.Kind.PICTURE) {
                absoluteStats.setBackground(BarBackground.drawable(this, statsBackground, R.drawable.bg_custom,
                        RoundedColorDrawable.WIDGET_CORNERS));
            }

            // --- compute workspace & page metrics early so we can compute final placement BEFORE adding view ---
            statsLayoutParams = new WindowManager.LayoutParams(
                    statsWidth,
                    statsHeight,
                    statsTopLeftX, // temporary; we'll overwrite below with safeLayoutX
                    statsTopLeftY,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    // Display only: every touch (taps, swipes, long presses) goes through to the
                    // app or home screen underneath, which the stats would otherwise block.
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
            );
            statsLayoutParams.gravity = Gravity.TOP | Gravity.START;
            // The overlay follows the pages on every frame of a scroll; WindowManager would animate
            // each of those moves and the stats would trail the page (see PaneWindows).
            Log.i(TAG, "stats window move animation off (" + PaneWindows.disableMoveAnimation(statsLayoutParams) + ")");

            // tags / prevView (your existing code)
            if (mapApp) {
                prevView = "app";
                absoluteStats.setTag("app");
            } else {
                prevView = "main";
                absoluteStats.setTag("main");
            }

            // If this is the main/home stats, compute anchored coordinates BEFORE adding to WM
            if (!mapApp) {
                try {
                    // compute workspace & page metrics early
                    Launcher mainLauncher = Launcher.getLauncher();
                    statsOwner = new java.lang.ref.WeakReference<>(mainLauncher);
                    workspaceRef = mainLauncher != null ? mainLauncher.getWorkspace() : null;
                    if (workspaceRef != null) {
                        try {
                            statsPageWidth = workspaceRef.getViewportWidth();
                        } catch (Exception e) {
                            statsPageWidth = workspaceRef.getWidth();
                        }
                    } else {
                        statsPageWidth = getResources().getDisplayMetrics().widthPixels;
                    }

                    int statsScreen = prefs.getInt(Keys.STATS_SCREEN, 1) - 1;

                    // try to read placeholderX/Y if available
                    int placeholderX = statsTopLeftX;
                    int placeholderY = statsTopLeftY;
                    try {
                        View pageView = workspaceRef != null ? workspaceRef.getChildAt(statsScreen) : null;
                        if (pageView instanceof com.android.launcher66.CellLayout) {
                            int[] pos = ((com.android.launcher66.CellLayout) pageView).getStatsPlaceholderPosition();
                            if (pos != null && pos.length >= 4) {
                                placeholderX = pos[0];
                                placeholderY = pos[1];
                            }
                        }
                    } catch (Exception ignored) {}

                    // compute base absolute X
                    statsAbsoluteBaseX = (statsScreen * Math.max(1, statsPageWidth)) + placeholderX;

                    // compute desired screenX using current workspace scroll (use mUnboundedScrollX if available)
                    int currentScroll = 0;
                    if (workspaceRef != null) {
                        // prefer mUnboundedScrollX if launcher exposes it (keeps overscroll info)
                        try { currentScroll = workspaceRef.mUnboundedScrollX; } catch (Throwable t) { currentScroll = workspaceRef.getScrollX(); }
                    }
                    int pageWidth = Math.max(1, statsPageWidth);
                    // Where the page is drawn now, the copy beside the seam of an infinite scroll
                    // included (see updateStatsPositionForScroll())
                    int desiredScreenX = workspaceRef != null
                            ? workspaceRef.pageOffsetForPane(statsScreen, currentScroll, pageWidth) + placeholderX
                            : statsAbsoluteBaseX - currentScroll;
                    if (PaneWindows.relayoutIsAsync(Build.VERSION.SDK_INT)) {
                        // From Android 14 on a move of the window is a relayoutAsync() that queued
                        // up behind the panes' on the A55, 0.4-0.5 s. So the window spans the page
                        // and stays where it is; the stats move inside it by translationX, in the
                        // frame the pages are drawn in, and the window's edges are the screen's.
                        // Not touchable, so its width takes no touch from the home screen.
                        statsLayoutParams.width = pageWidth;
                        statsLayoutParams.x = 0;
                        statsLayoutParams.y = placeholderY;
                        statsHost = new FrameLayout(this);
                        statsHost.addView(absoluteStats, new FrameLayout.LayoutParams(statsWidth, statsHeight));

                        addHomeStatsWindow(statsHost);
                        absoluteStats.setTranslationX(desiredScreenX);
                    } else {
                        // Before Android 14 relayout() waits for WindowManager, which places the
                        // window in the frame it is asked in. The stats are moved as the panes
                        // are: a window of their own size at their place, partly or wholly beside
                        // the screen as well (FLAG_LAYOUT_NO_LIMITS, which the panes have), from
                        // the animation phase (onPagesFrame()). Clamped to the screen, as it was,
                        // the window stopped at the screen's edge and the stats left it by
                        // translationX, a new frame of their own window: on the 7862 the one
                        // render thread draws that after the launcher's frame, a vsync after the
                        // page.
                        statsLayoutParams.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
                        statsLayoutParams.x = desiredScreenX;
                        statsLayoutParams.y = placeholderY;

                        addHomeStatsWindow(absoluteStats);
                        absoluteStats.setTranslationX(0f);
                    }

                    // attach listener afterward (same as before)
                    if (!mapApp && workspaceRef != null) {
                        final Workspace wsFinal = workspaceRef;
                        workspaceScrollListener = () -> {
                            int scrollX;
                            try { scrollX = wsFinal.mUnboundedScrollX; } catch (Throwable t) { scrollX = wsFinal.getScrollX(); }
                            updateStatsPositionForScroll(scrollX);
                        };
                        workspaceObserver = workspaceRef.getViewTreeObserver();
                        workspaceObserver.addOnScrollChangedListener(workspaceScrollListener);
                        // update once
                        updateStatsPositionForScroll(currentScroll);
                    }

                } catch (Exception e) {
                    Log.w(TAG, "Failed to attach workspace scroll listener or add view: " + e.getMessage());
                    // fallback: ensure the view is added so at least mapApp path works
                    try {
                        if (statsHost != null ? statsHost.getParent() == null
                                : absoluteStats.getParent() == null) {
                            // The window did not make it: the stats go in on their own and are
                            // moved as a window of their size.
                            if (statsHost != null) {
                                statsHost.removeView(absoluteStats);
                                statsHost = null;
                                statsLayoutParams.width = statsWidth;
                            }
                            addHomeStatsWindow(absoluteStats);
                        }
                    } catch (Exception ex) {
                        Log.w(TAG, "Fallback addView failed: " + ex.getMessage());
                    }
                }
            } else {
                // mapApp case (no workspace anchoring) — add as before
                try {
                    StatsOverlayAlpha.applyBeforeAdd(this, statsLayoutParams);
                    wm.addView(absoluteStats, statsLayoutParams);
                    onStatsWindowAdded();
                } catch (Exception e) {
                    Log.w(TAG, "addView(mapApp) failed: " + e.getMessage());
                }
            }

            if (!statsAsSubWindow && !statsWindowAdded) {
                // Both attempts failed. Drop the workspace and allow a later show to retry.
                removeView();
                return;
            }
            View added = statsHost != null ? statsHost : absoluteStats;
            added.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View view) {}
                @Override public void onViewDetachedFromWindow(View view) {
                    view.removeOnAttachStateChangeListener(this);
                    if (view == (statsHost != null ? statsHost : absoluteStats)) {
                        // This window was closed independently of the service.
                        clearStatsReferences();
                    }
                }
            });
            // existing post-add calls
            mUpdaterOilExpend();
            mUpdaterDrivingMileage();
            mUpdaterRPM();
        }
    }

    /** The home screen's statistics window is a sub-window of the launcher's window (addHomeStatsWindow()). */
    private boolean statsAsSubWindow;

    /**
     * Adds the statistics window of the home screen. The rule: it is a sub-window of the launcher's window
     * (BarWindows.HOME_STATS_TYPE), between the panes of the PiPs, which it may lie over, and the bars on every page,
     * which it moves under during a swipe as the pages and the panes do; it goes and comes with the launcher's
     * window. Until 2026-11-18 it was an overlay above every window of the launcher and passed over the vertical
     * bar (the owner, 7862). A sub-window is not cut to the limit of obscuring opacity, so StatsOverlayAlpha is
     * not needed for it. Without the launcher's window, or if the system refuses the sub-window, it is an overlay
     * as before. The statistics over an app stay an overlay.
     */
    private void addHomeStatsWindow(View window) {
        Launcher launcher = Launcher.getLauncher();
        if (launcher != null && BarWindows.parentReady(launcher)) {
            int overlayType = statsLayoutParams.type;
            statsLayoutParams.type = BarWindows.HOME_STATS_TYPE;
            try {
                launcher.getWindowManager().addView(window, statsLayoutParams);
                statsAsSubWindow = true;
                Log.i(TAG, "stats window: a sub-window of the launcher's window, under the bars");
                // The keyboard stays above it, as above the bars (ImeAnchor)
                com.android.launcher66.ImeAnchor.raise(launcher.getWindowManager(), launcher, statsLayoutParams.token);
                return;
            } catch (RuntimeException e) {
                Log.w(TAG, "stats window: not added to the launcher's window (" + e + "), an overlay");
                statsLayoutParams.type = overlayType;
            }
        }
        StatsOverlayAlpha.applyBeforeAdd(this, statsLayoutParams);
        wm.addView(window, statsLayoutParams);
        onStatsWindowAdded();
    }

    /**
     * Where the statistics of the home screen are on the screen in this frame, for the page indicator: its window lies
     * above theirs, and it leaves out their place (HomePageIndicator). Only reads. Main thread.
     *
     * @return whether they are shown as a window under it; as an overlay they are above it anyway
     */
    public static boolean homeStatsUnderBars(android.graphics.Rect out) {
        CanbusService service = sInstance;
        View stats = service == null || !service.statsAsSubWindow ? null : service.absoluteStats;
        if (stats == null || service.statsLayoutParams == null || !stats.isShown() || stats.getAlpha() == 0f
                || stats.getWidth() == 0) {
            return false;
        }
        int[] place = new int[2];
        stats.getLocationOnScreen(place);
        // Their own window is moved with the pages before Android 14, and its view hears of it a frame later
        int left = service.statsHost != null ? place[0]
                : service.statsLayoutParams.x + Math.round(stats.getTranslationX());
        out.set(left, place[1], left + stats.getWidth(), place[1] + stats.getHeight());
        return true;
    }

    // A fallback overlay follows the same workspace as a sub-window. A replacement
    // launcher can already own the current stats when the previous one is destroyed.
    public static void onLauncherDestroyed(Launcher owner) {
        CanbusService service = sInstance;
        if (service != null && service.pendingStatsHome == owner) service.pendingStatsHome = null;
        if (service != null && service.statsOwner != null && service.statsOwner.get() == owner) {
            service.removeView(true);
        }
    }

    /** The stats window is in: its limit of obscuring opacity goes to 1, then the window is laid out again. */
    private void onStatsWindowAdded() {
        statsWindowAdded = true;
        StatsOverlayAlpha.onWindowShown(this, () -> {
            View v = statsHost != null ? statsHost : absoluteStats;
            if (v == null || v.getParent() == null || statsLayoutParams == null || wm == null) return;
            try {
                wm.updateViewLayout(v, statsLayoutParams);
            } catch (Exception e) {
                Log.w(TAG, "updateViewLayout after the limit failed: " + e.getMessage());
            }
        });
    }

    public void removeView() {
        removeView(false);
    }

    private void removeView(boolean immediate) {
        if (absoluteStats == null) return;
        View window = statsHost != null ? statsHost : absoluteStats;
        boolean added = statsAsSubWindow || statsWindowAdded;
        clearStatsReferences();
        if (wm == null || !added) return;
        try {
            if (immediate) wm.removeViewImmediate(window);
            else wm.removeView(window);
        } catch (RuntimeException e) {
            Log.w(TAG, "Error removing stats view", e);
        }
    }

    private void clearStatsReferences() {
        if (workspaceObserver != null && workspaceScrollListener != null) {
            if (!workspaceObserver.isAlive() && workspaceRef != null) {
                workspaceObserver = workspaceRef.getViewTreeObserver();
            }
            if (workspaceObserver.isAlive()) {
                workspaceObserver.removeOnScrollChangedListener(workspaceScrollListener);
            }
        }
        workspaceScrollListener = null;
        workspaceObserver = null;
        workspaceRef = null;
        statsOwner = null;
        statsAsSubWindow = false;
        absoluteStats = null;
        statsHost = null;
        statsLayoutParams = null;
        statsAbsoluteBaseX = 0;
        statsPageWidth = 0;
        consumptionTextView = null;
        mileageTextView = null;
        prevView = "";
        if (statsWindowAdded) {
            statsWindowAdded = false;
            StatsOverlayAlpha.onWindowHidden(this);
        }
    }

    /**
     * Update absoluteStats overlay position so it exactly matches the CellLayout stats placeholder
     * and smoothly moves off/on screen while avoiding OEM clamping of negative LayoutParams.x.
     */
    private void updateStatsPositionForScroll(int scrollOffset) {
        if (absoluteStats == null || statsLayoutParams == null || workspaceRef == null) return;

        // page metrics
        int pageWidth = Math.max(1, statsPageWidth > 0 ? statsPageWidth : workspaceRef.getWidth());

        // get placeholder (preferred) or fallback
        int statsScreen = prefs.getInt(Keys.STATS_SCREEN, 1) - 1;
        int placeholderX = Integer.MIN_VALUE;
        int placeholderY = Integer.MIN_VALUE;
        int placeholderW = 0;
        int placeholderH = 0;
        try {
            View pageView = workspaceRef.getChildAt(statsScreen);
            if (pageView instanceof com.android.launcher66.CellLayout) {
                com.android.launcher66.CellLayout cellLayout = (com.android.launcher66.CellLayout) pageView;
                int[] pos = null;
                try { pos = cellLayout.getStatsPlaceholderPosition(); } catch (Exception ignored) {}
                if (pos != null && pos.length >= 4) {
                    placeholderX = pos[0];
                    placeholderY = pos[1];
                    placeholderW = pos[2];
                    placeholderH = pos[3];
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to query stats placeholder: " + e.getMessage());
        }

        if (placeholderX == Integer.MIN_VALUE) {
            if (statsAbsoluteBaseX != 0 && pageWidth > 0) {
                int expectedPage = statsAbsoluteBaseX / pageWidth;
                placeholderX = statsAbsoluteBaseX - (expectedPage * pageWidth);
            } else {
                placeholderX = statsLayoutParams.x;
            }
        }
        if (placeholderY == Integer.MIN_VALUE) {
            placeholderY = statsLayoutParams.y;
        }
        if (placeholderW == 0) placeholderW = statsLayoutParams.width > 0 ? statsLayoutParams.width : absoluteStats.getWidth();
        if (placeholderH == 0) placeholderH = statsLayoutParams.height > 0 ? statsLayoutParams.height : absoluteStats.getHeight();

        // The page's place on the screen as the pages are drawn, as the panes take it
        // (PagedView.pageOffsetForPane()): with "Infinite scroll" past the seam between the last
        // page and the first that is the copy drawn beside it. Worked out from the scroll held to
        // the pages' range, the stats stood still while their page left past the seam and were
        // gone once the pages had wrapped (the owner, 2026-12-14).
        int desiredScreenX = workspaceRef.pageOffsetForPane(statsScreen, scrollOffset, pageWidth) + placeholderX;

        // *** NEW: clamp anchor to viewport so WM won't clamp it unexpectedly ***
        int viewWidth = Math.max(1, placeholderW);
        int maxAnchorX = Math.max(0, pageWidth - viewWidth); // if viewWidth > pageWidth this becomes 0
        int safeLayoutX = Math.max(0, Math.min(desiredScreenX, maxAnchorX));

        float translationX = (float) (desiredScreenX - safeLayoutX);

        // desired Y - make sure to use placeholderY if that was stored in screen coordinates
        int desiredY = placeholderY;

        if ((statsLayoutParams.flags & WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS) != 0) {
            // A window of the stats' size at their place, moved as a pane is (see addStatsView()).
            // Beside the screen before and after, it is left where it is: the move would show
            // nothing and only cost a relayout.
            try {
                int width = statsLayoutParams.width > 0 ? statsLayoutParams.width : Math.max(1, placeholderW);
                int screenWidth = Math.max(pageWidth, getScreenWidth());
                int oldX = statsLayoutParams.x;
                boolean moved = oldX != desiredScreenX && !PaneWindows.staysOffScreen(oldX,
                        oldX + width, desiredScreenX, desiredScreenX + width, true, screenWidth);
                if ((moved || statsLayoutParams.y != desiredY) && wm != null) {
                    statsLayoutParams.x = desiredScreenX;
                    statsLayoutParams.y = desiredY;
                    wm.updateViewLayout(absoluteStats, statsLayoutParams);
                }
            } catch (Exception e) {
                Log.w(TAG, "Failed to update absoluteStats position: " + e.getMessage());
            }
            return;
        }

        if (statsHost != null) {
            // The page-wide window stays; only the stats move inside it, see addStatsView().
            try {
                if (statsLayoutParams.y != desiredY || statsLayoutParams.width != pageWidth) {
                    statsLayoutParams.x = 0;
                    statsLayoutParams.y = desiredY;
                    statsLayoutParams.width = pageWidth;
                    wm.updateViewLayout(statsHost, statsLayoutParams);
                }
                int current = Math.round(absoluteStats.getTranslationX());
                int width = absoluteStats.getWidth() > 0 ? absoluteStats.getWidth() : statsWidth;
                // Beside the window before and after: drawn again, the stats would show nothing
                // (HWUI: "Dirty ... doesn't intersect with 0 0 1080 117", on every frame of a swipe
                // on the A55, log 28-10-2026 02:01).
                if (current != desiredScreenX && !PaneWindows.staysOffScreen(current,
                        current + width, desiredScreenX, desiredScreenX + width, true, pageWidth)) {
                    absoluteStats.setTranslationX(desiredScreenX);
                }
            } catch (Exception e) {
                Log.w(TAG, "Failed to update absoluteStats position: " + e.getMessage());
            }
            return;
        }

        boolean needUpdateLayout = false;
        if (statsLayoutParams.x != safeLayoutX) {
            statsLayoutParams.x = safeLayoutX;
            needUpdateLayout = true;
        }
        if (statsLayoutParams.y != desiredY) {
            statsLayoutParams.y = desiredY;
            needUpdateLayout = true;
        }

        try {
            if (needUpdateLayout && wm != null && absoluteStats != null) {
                wm.updateViewLayout(absoluteStats, statsLayoutParams);
            }
            // always apply translation; positive or negative allowed -- unless the window stays
            // and the stats are beside it before and after: drawn again, they would show nothing
            int current = Math.round(absoluteStats.getTranslationX());
            int target = Math.round(translationX);
            int width = Math.max(1, absoluteStats.getWidth() > 0 ? absoluteStats.getWidth() : viewWidth);
            int windowWidth = statsLayoutParams.width > 0 ? statsLayoutParams.width : Integer.MAX_VALUE;
            boolean hidden = !needUpdateLayout && PaneWindows.staysOffScreen(current,
                    current + width, target, target + width, true, windowWidth);
            if (absoluteStats.getTranslationX() != translationX && !hidden) {
                absoluteStats.setTranslationX(translationX);
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to update absoluteStats position: " + e.getMessage());
        }
    }

    public int getStatusBarHeight() { 
          int result = 0;
          int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");
          if (resourceId > 0) {
              result = getResources().getDimensionPixelSize(resourceId);
          } 
          return result;
    }

    public static int getScreenWidth() {
        return Resources.getSystem().getDisplayMetrics().widthPixels;
    }

    public void addNotify() {
        if (statsCallback == null) return;
        // The codes may differ from those of the last start
        unregisterStatsCodes();
        DataCanbus.NOTIFY_EVENTS[1000].addNotify(this.mNotifyCar, 1);
    }

    public void removeNotify() {
        if (statsCallback == null) return;
        DataCanbus.NOTIFY_EVENTS[1000].removeNotify(this.mNotifyCar);
        unregisterStatsCodes();
    }

    /**
     * The codes in use for the car: the fuel and range codes (the settings, else the pair of the library that gives
     * data, else the ones the automatic check found), the speed and the RPM (the settings, else the ones the code
     * reader or the check found); the model of the estimate and the registrations follow. Main thread.
     */
    private void selectCodes(int carId) {
        fuelValue = fuelFromRaw(fuelRaw);
        applyPairCodes();
        // The speed for the estimate: the code of the settings, else the one the code reader found
        // (it followed the GPS, and its scale is known), else the GPS
        ReaderGuesses reader = ReaderGuesses.parse(prefs.getString(ReaderGuesses.key(carId), null));
        int newSpeedCode = speed > 0 ? speed : reader != null && reader.speed > 0 ? reader.speed : 0;
        int newScale = reader != null && newSpeedCode == reader.speed ? reader.speedScale : 0;
        if (speedScale == null || newSpeedCode != speedCode || newScale != speedScaleOf) {
            speedScale = new FuelModel.SpeedScale(newScale);
            speedScaleOf = newScale;
        }
        speedCode = newSpeedCode;
        // and the RPM the same way: the model checks that the values look like revs
        rpmCode = rpm > 0 ? rpm : reader != null && reader.rpm > 0 ? reader.rpm : 0;
        loadFuelModel(carId);
        registerStatsCodes();
        updateLocationNeed("the codes of the car");
    }

    /** The codes of the settings, for a start without an intent. */
    private void readSavedCodes() {
        fuel = savedCode("fuel_code_int");
        range = savedCode("range_code_int");
        rpm = savedCode("rpm_code_int");
        speed = savedCode(Keys.SPEED_CODE);
    }

    private int savedCode(String key) {
        try {
            return Math.max(0, Integer.parseInt(prefs.getString(key, "0").trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * The code reader or the automatic check found codes, or the owner typed one in the Canbus codes window: the
     * service chooses its codes again at once, no restart. Any thread.
     */
    public static void readerGuessesChanged() {
        new Handler(Looper.getMainLooper()).post(() -> {
            CanbusService service = sInstance;
            if (service != null) {
                service.reselectCodes();
            }
        });
    }

    /** A code reader was started by hand: the automatic check gives way to it. Any thread. */
    public static void readerStarted() {
        new Handler(Looper.getMainLooper()).post(() -> {
            CanbusService service = sInstance;
            if (service != null && service.autoCheck != null) {
                service.autoCheck.interrupt("the code reader was started");
            }
        });
    }

    /** The unit sleeps or ACC went off (WakeDetection): an automatic check in progress is dropped. Any thread. */
    public static void onSleep() {
        new Handler(Looper.getMainLooper()).post(() -> {
            CanbusService service = sInstance;
            if (service != null && service.autoCheck != null) {
                service.autoCheck.interrupt("sleep / ACC off");
            }
        });
    }

    /**
     * The launcher is in front again: the GPS is asked for once more if it was not running, and the home
     * screen's statistics are asked for again (they were taken away when the launcher stopped, see
     * onLauncherStopped(); the conditions are those of every other time they are shown). Any thread.
     */
    public static void onLauncherResumed() {
        new Handler(Looper.getMainLooper()).post(() -> {
            CanbusService service = sInstance;
            if (service != null) {
                service.retryLocationUpdates();
                service.mAppStatsRemovedForOtherApp = false;
                service.addStatsViewMainScreen();
            }
        });
    }

    /**
     * The launcher has stopped, and it was not one of the brief stops around a wake (the caller waits them
     * out): the home screen's statistics go with it (StatsWindowRule). They used to go only together with the
     * PiP panes, and where the panes have no host (no root module, Shizuku not started yet after a wake) the
     * panes are not removed and the window stayed over the next app, or over another launcher. Any thread.
     */
    public static void onLauncherStopped() {
        new Handler(Looper.getMainLooper()).post(() -> {
            CanbusService service = sInstance;
            if (service == null) {
                return;
            }
            Launcher launcher = Launcher.getLauncher();
            boolean resumed = launcher != null
                    && launcher.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED);
            if (!resumed && StatsWindowRule.removeWhenLauncherStopped(StatsWindowRule.shown(service.prevView))) {
                Log.i(TAG, "Stats window: the home screen's window removed, the launcher has stopped");
                service.removeView();
            }
        });
    }

    /**
     * A screen of the launcher's own that is not its home screen has come to the front (SettingsActivity.onResume):
     * the windows over it go at once, without waiting for a report of the accessibility service or the task
     * tracker, which are silent for a while after a restart (StatsWindowRule). Any thread.
     */
    public static void onLauncherOwnScreen(String screen) {
        new Handler(Looper.getMainLooper()).post(() -> {
            CanbusService service = sInstance;
            if (service == null) {
                return;
            }
            Launcher launcher = Launcher.getLauncher();
            boolean resumed = launcher != null
                    && launcher.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED);
            StatsWindowRule.Shown shown = StatsWindowRule.shown(service.prevView);
            if (StatsWindowRule.removeForOwnScreen(shown, true, resumed)) {
                Log.i(TAG, "Stats window: " + (shown == StatsWindowRule.Shown.HOME ? "the home screen's" : "an app's")
                        + " window removed, " + screen + " is in front");
                service.mAppStatsRemovedForOtherApp = shown == StatsWindowRule.Shown.APP;
                service.removeView();
            }
        });
    }

    /** An app's window was taken away because an app outside the list came to the front (StatsWindowRule). */
    private boolean mAppStatsRemovedForOtherApp;
    /** Whether a package is an app (has something to open, or is a launcher), remembered per package. */
    private final java.util.HashMap<String, Boolean> mIsAppCache = new java.util.HashMap<>();

    /**
     * A package was reported in front. The window that is shown must belong to it: the home screen's window to
     * this launcher, an app's window to an app of the list (StatsWindowRule). Main thread.
     */
    private void enforceWindowOwner(String packageName) {
        if (packageName == null) {
            return;
        }
        if (packageName.contains(":")) {
            packageName = packageName.substring(0, packageName.indexOf(":"));
        }
        Launcher launcher = Launcher.getLauncher();
        boolean resumed = launcher != null
                && launcher.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED);
        boolean own = StatsWindowRule.isOwn(packageName, getPackageName(),
                SystemProperties.get("persist.launcher.packagename", ""));
        Set<String> apps = getApplicationContext().getSharedPreferences(APP_STATS_PREFS, MODE_PRIVATE)
                .getStringSet("stats_apps", new HashSet<>());
        boolean inList = apps != null && apps.contains(packageName);
        StatsWindowRule.Shown shown = StatsWindowRule.shown(prevView);
        // An overlay window of the launcher's own (these statistics, a bar's window) is reported with its package too,
        // as a view: it is no screen of the launcher (StatsWindowRule.isScreenOf)
        if (StatsWindowRule.isScreenOf(mLastReportedClass, packageName)
                && StatsWindowRule.removeForOwnScreen(shown, own, resumed)) {
            // The launcher's settings or another screen of its own, not its home screen: no window over it
            Log.i(TAG, "Stats window: " + (shown == StatsWindowRule.Shown.HOME ? "the home screen's" : "an app's")
                    + " window removed, a screen of the launcher itself is in front (" + packageName
                    + (mLastReportedClass == null ? "" : "/" + mLastReportedClass) + ")");
            mAppStatsRemovedForOtherApp = shown == StatsWindowRule.Shown.APP;
            removeView();
            return;
        }
        if (shown != StatsWindowRule.Shown.NONE
                && StatsWindowRule.removeForForeground(shown, resumed, own, inList, isApp(packageName))) {
            Log.i(TAG, "Stats window: " + (shown == StatsWindowRule.Shown.HOME ? "the home screen's" : "an app's")
                    + " window removed, " + packageName + " is in front");
            mAppStatsRemovedForOtherApp = shown == StatsWindowRule.Shown.APP;
            removeView();
        } else if (StatsWindowRule.restoreForForeground(shown, resumed, inList, mAppStatsRemovedForOtherApp)) {
            Log.i(TAG, "Stats window: an app's window back, " + packageName + " is in front again");
            mAppStatsRemovedForOtherApp = false;
            addStatsView(true);
        } else if (shown == StatsWindowRule.Shown.APP) {
            mAppStatsRemovedForOtherApp = false;
        }
    }

    /** An app has an activity to open from a launcher, or is a launcher itself. */
    private boolean isApp(String packageName) {
        Boolean known = mIsAppCache.get(packageName);
        if (known != null) {
            return known;
        }
        boolean app;
        try {
            PackageManager pm = getPackageManager();
            app = pm.getLaunchIntentForPackage(packageName) != null;
            if (!app) {
                Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                        .setPackage(packageName);
                app = pm.resolveActivity(home, 0) != null;
            }
        } catch (RuntimeException e) {
            app = false;   // cannot be asked: no reason to take a window away
        }
        mIsAppCache.put(packageName, app);
        return app;
    }

    private void reselectCodes() {
        if (statsCallback == null || prefs == null || sInstance != this) {
            return;
        }
        readSavedCodes();
        int carId = DataCanbus.DATA[1000];
        if (carId == 0) {
            return;
        }
        int fuelBefore = fuelCode;
        int rangeBefore = rangeCode;
        int speedBefore = speedCode;
        int rpmBefore = rpmCode;
        selectCodes(carId);
        Log.i(TAG, "codes chosen again: fuel " + fuelBefore + " -> " + fuelCode + ", range " + rangeBefore + " -> "
                + rangeCode + ", speed " + speedBefore + " -> " + speedCode + ", rpm " + rpmBefore + " -> " + rpmCode);
    }

    private void registerStatsCodes() {
        unregisterStatsCodes();
        // the codes of all the library's pairs: which one the radio reports is found out from their values
        Set<Integer> wanted = new LinkedHashSet<>(Arrays.asList(fuelCode, rangeCode, rpmCode, speedCode));
        FuelUnit unit = fuelUnit;
        if (unit != null && unit.unitCode() >= 0) {
            wanted.add(unit.unitCode());
        }
        CodePairChooser chooser = pairChooser;
        if (chooser != null) {
            wanted.addAll(chooser.codes());
        }
        for (int code : wanted) {
            if (code > 0 && statsCodesRegistered.add(code)) {
                DataCanbus.PROXY.unregister(statsCallback, code);
                DataCanbus.PROXY.register(statsCallback, code, 1);
            }
        }
    }

    /** The pairs of the library for the car: a new chooser, or the one that is there if nothing changed. Main thread. */
    private void setUpPairs(int carId, List<CanbusLibrary.CarCodes> pairs) {
        CodePairChooser chooser = pairChooser;
        if (chooser != null && pairCarId == carId && chooser.status().pairs.equals(pairs)) {
            return;
        }
        pairCarId = carId;
        lastCodeValues.clear();
        if (pairs.isEmpty()) {
            pairChooser = null;
            sPairInfo = null;
            return;
        }
        chooser = new CodePairChooser(pairs);
        String saved = prefs.getString(CodePairChooser.key(carId), null);
        pairSaved = saved == null ? "" : saved;
        CanbusLibrary.CarCodes before = CodePairChooser.decode(saved);
        if (before != null) {
            chooser.restore(before);
        }
        pairChooser = chooser;
        sPairInfo = new PairInfo(carId, chooser.status());
    }

    /**
     * The fuel and range codes in use: those of the settings, else those of the pair in use, else 0. Returns whether
     * the fuel code changed, which is another model of the estimate. Main thread.
     */
    private boolean applyPairCodes() {
        CodePairChooser chooser = pairChooser;
        CodePairChooser.Status status = chooser == null ? null : chooser.status();
        CanbusLibrary.CarCodes pair = status == null ? null : status.pair();
        // The automatic check's candidates stand in where the library has no pair or its code said nothing
        AutoCodes auto = AutoCodes.parse(prefs.getString(AutoCodes.key(pairCarId != 0 ? pairCarId : DataCanbus.DATA[1000]), null));
        boolean confirmed = status != null && status.confirmed;
        int libraryFuel = pair != null && pair.fuel > 0 ? pair.fuel : 0;
        int libraryRange = pair != null && pair.range > 0 ? pair.range : 0;
        int newFuel = AutoCodes.choose(fuel, libraryFuel, confirmed, auto == null ? -1 : auto.fuel,
                auto != null && auto.fuelSilent);
        int newRange = AutoCodes.choose(range, libraryRange, confirmed, auto == null ? -1 : auto.range,
                auto != null && auto.rangeSilent);
        if (auto != null && fuel <= 0 && newFuel != libraryFuel && libraryFuel > 0 && sLoggedDifference.add("fuel" + newFuel)) {
            Log.i(TAG, "the check's fuel code " + newFuel + " is used, the library's is " + libraryFuel);
        }
        if (auto != null && range <= 0 && newRange != libraryRange && libraryRange > 0 && sLoggedDifference.add("range" + newRange)) {
            Log.i(TAG, "the check's range code " + newRange + " is used, the library's is " + libraryRange);
        }
        boolean fuelChanged = newFuel != fuelCode;
        boolean rangeChanged = newRange != rangeCode;
        fuelCode = newFuel;
        rangeCode = newRange;
        if (fuelChanged) {
            Integer v = lastCodeValues.get(newFuel);
            fuelRaw = v == null ? 0 : v;
            fuelValue = fuelFromRaw(fuelRaw);
        }
        if (rangeChanged) {
            Integer v = lastCodeValues.get(newRange);
            rangeValue = v == null ? 0 : v;
        }
        return fuelChanged;
    }

    /** The differences between the check's codes and the library's, logged once each per process. */
    private static final Set<String> sLoggedDifference = new HashSet<>();

    /** The pair in use changed (a value confirmed one, or the chosen one has been silent for long). Main thread. */
    private void onPairChanged() {
        CodePairChooser chooser = pairChooser;
        if (chooser == null || sInstance != this) {
            return;
        }
        CodePairChooser.Status status = chooser.status();
        sPairInfo = new PairInfo(pairCarId, status);
        boolean fuelChanged = applyPairCodes();
        if (fuelChanged) {
            loadFuelModel(pairCarId);
        }
        if (status.confirmed) {
            final String text = CodePairChooser.encode(status.index, status.pair());
            if (!text.equals(pairSaved)) {
                pairSaved = text;
                final String key = CodePairChooser.key(pairCarId);
                // apply() writes in the background, but it also takes the editor's lock: not here
                CanbusLibrary.executor().execute(() -> prefs.edit().putString(key, text).apply());
            }
        }
        if (fuelChanged && lastCodeValues.containsKey(fuelCode)) {
            mUpdaterOilExpend();
        }
        if (lastCodeValues.containsKey(rangeCode)) {
            mUpdaterDrivingMileage();
        }
    }

    private void unregisterStatsCodes() {
        for (int code : statsCodesRegistered) {
            DataCanbus.PROXY.unregister(statsCallback, code);
        }
        statsCodesRegistered.clear();
    }

    /**
     * The car's mass or engine displacement changed in the settings: the model of the estimate starts from the new values
     * at once, no restart. Any thread.
     */
    public static void carDataChanged() {
        new Handler(Looper.getMainLooper()).post(() -> {
            CanbusService service = sInstance;
            if (service != null) {
                service.applyCarData();
            }
        });
    }

    /** The mass and engine displacement of the settings to the model of the estimate. Main thread. */
    private void applyCarData() {
        if (fuelModel != null && prefs != null) {
            fuelModel.setCar(carDatum(Keys.VEHICLE_MASS), carDatum(Keys.ENGINE_DISPLACEMENT));
        }
    }

    /** A number of the settings: empty, 0 or not a number is 0 (not given). */
    private int carDatum(String key) {
        try {
            return Integer.parseInt(prefs.getString(key, "0").trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * After a wake the car may have lost its request (the canbus connection does not always drop and
     * come back, which is what sends it again): once more, when the unit has had a moment to settle.
     * Any thread.
     */
    public static void resendRequestAfterWake() {
        if (!LauncherApplication.isFytDevice()) return;
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            CanbusService service = sInstance;
            if (service == null) {
                return;
            }
            int carId = DataCanbus.DATA[1000];
            if (carId != 0) {
                CanbusLibrary.sendForCar(service.getApplicationContext(), carId);
            }
        }, 3000L);
    }

    /** The consumption in the raw value of the fuel code: masked where the protocol keeps the unit in a bit of it. */
    private int fuelFromRaw(int raw) {
        FuelUnit unit = fuelUnit;
        return unit != null ? unit.consumption(raw) : raw;
    }

    /**
     * The unit of the consumption the protocol reports now: L/100 km or L/h, or null when the library does not say, the
     * code of the unit has not been reported yet, or it is a unit the launcher does not use (gallons, mpg).
     */
    private FuelUnit.Unit protocolUnit() {
        FuelUnit unit = fuelUnit;
        if (unit == null) {
            return null;
        }
        return unit.unitNow(unit.unitCode() >= 0 ? lastCodeValues.get(unit.unitCode()) : null, fuelRaw);
    }

    public void mUpdaterOilExpend() {
        if (fuelModel != null) {
            long now = System.currentTimeMillis();
            touchRpm(now);
            fuelModel.onFuel(now, fuelValue);
            if (now - fuelModelSavedAt > FUEL_MODEL_SAVE_MS) {
                saveFuelModel();        // what it learned survives a restart, now and then
            }
        }
        showFuel();
    }

    /**
     * The consumption in the widget: the car's value in the unit {@link ConsumptionUnits} says (the unit of the protocol, or
     * litres per hour at a low speed), the estimate where the car gives none, else 0. Main thread.
     */
    private void showFuel() {
        if (!(userLayout && userStats && absoluteStats != null)
                || absoluteStats.findViewById(R.id.instantaneous_consumption_val) == null) {
            return;
        }
        int value = fuelValue;
        ((TextView) absoluteStats.findViewById(R.id.instantaneous_consumption_str)).setTextColor(Color.parseColor(textColor));
        ((TextView) absoluteStats.findViewById(R.id.instantaneous_consumption_val)).setTextColor(Color.parseColor(textColor));
        // Slowing down above its threshold the car sends no code when it cuts the fuel: its last value would
        // stand for a consumption of 0
        boolean cutOff = fuelModel != null && fuelModel.fuelCutOff(System.currentTimeMillis());
        if (value > 0 && value < 3001 && !cutOff) {
            ConsumptionUnits.Shown shown = carValueShown(value);
            double blended = fuelModel != null ? fuelModel.blendedCarL100() : Double.NaN;
            if (!Double.isNaN(blended) && (shown == null || shown.unit != ConsumptionUnits.Unit.LH)) {
                // coming back from the estimate by a large jump: a value in between, with a tilde as the estimate has
                setFuelBlendedText(blended);
            } else {
                setFuelText(value, shown);
            }
        } else if (!showFuelEstimate()) {
            // No value from the car, and no estimate (none learned yet, or no fuel code)
            setFuelText(0, value == 0 || cutOff ? carValueShown(0) : null);
        }
    }

    /** What {@link ConsumptionUnits} makes of the car's value now; null = as it was shown before (L/100 km). */
    private ConsumptionUnits.Shown carValueShown(int value) {
        FuelModel model = fuelModel;
        FuelUnit.Unit reported = protocolUnit();
        ConsumptionUnits.Unit protocol = reported == null ? null
                : reported == FuelUnit.Unit.LH ? ConsumptionUnits.Unit.LH : ConsumptionUnits.Unit.L100;
        if (model == null) {
            return ConsumptionUnits.forCarValue(value, protocol, false, false, false, 0, false);
        }
        return ConsumptionUnits.forCarValue(value, protocol, model.thresholdCar(), model.lowSpeed(),
                model.speedKnown(System.currentTimeMillis()), model.speedKmh(), model.isMoving());
    }

    /** A value in between the estimate and the car's (L/100 km): shown like the estimate, with a tilde. */
    private void setFuelBlendedText(double l100) {
        boolean mini = statsWidthSelector == 2;
        fuelShownPerHour = false;
        setValueText(consumptionTextView,
                mini ? R.string.instantaneous_consumption_estimated_mini : R.string.instantaneous_consumption_estimated,
                String.format(Locale.ROOT, "%.1f", l100));
    }

    /** The text of a value of the car: {@code raw} as L/100 km (× 10) unless {@code shown} says litres per hour. */
    private void setFuelText(int raw, ConsumptionUnits.Shown shown) {
        boolean mini = statsWidthSelector == 2;
        fuelShownPerHour = shown != null && shown.unit == ConsumptionUnits.Unit.LH;
        if (fuelShownPerHour) {
            // the small window shows no unit at all: the number only, as for L/100 km
            setValueText(consumptionTextView,
                    mini ? R.string.instantaneous_consumption_val_mini : R.string.instantaneous_consumption_per_hour,
                    String.format(Locale.ROOT, "%.1f", shown.value));
            return;
        }
        // L/100 km: the value of the car (of the protocol: its own decimal), as it was
        int tenths = shown != null ? (int) Math.round(shown.value * 10) : raw;
        setValueText(consumptionTextView,
                mini ? R.string.instantaneous_consumption_val_mini : R.string.instantaneous_consumption_val,
                String.format(Locale.getDefault(), "%d.%d", tenths / 10, tenths % 10));
    }

    /**
     * The estimate in the widget, where the car gives no value, the model has learned enough of the car's own values and
     * the setting is on; false (nothing shown) otherwise. Main thread.
     */
    private boolean showFuelEstimate() {
        fuelRefreshedAt = System.currentTimeMillis();
        if (fuelModel != null && prefs != null) {
            // "Estimate below the car's threshold" (a creator setting, off by default): read each time, so a change
            // shows at the next tick
            fuelModel.setEstimateOn(com.android.launcher66.CreatorPrefs.of(prefs).getBoolean(Keys.FUEL_ESTIMATE, false));
        }
        FuelModel.Estimate e = fuelModel != null ? fuelModel.estimate(fuelRefreshedAt) : null;
        if (e == null || consumptionTextView == null) {
            return false;
        }
        boolean mini = statsWidthSelector == 2;
        // the small window has no unit, the tilde alone says it is an estimate
        int text = mini ? R.string.instantaneous_consumption_estimated_mini
                : e.perHour ? R.string.instantaneous_consumption_idle : R.string.instantaneous_consumption_estimated;
        setValueText(consumptionTextView, text, e.text());
        return true;
    }

    /**
     * Sets the text of a value from a string resource with the number: in the large and the medium window the unit (all that
     * follows the number) is {@link StatsWindowSize#UNIT_SCALE} of the size of the rest; the small window has no unit.
     */
    private void setValueText(TextView view, @StringRes int resId, String number) {
        String text = view.getContext().getString(resId, number);
        int unit = StatsWindowSize.unitStart(text, number);
        if (statsWidthSelector <= 1 && unit >= 0 && unit < text.length()) {
            SpannableString span = new SpannableString(text);
            span.setSpan(new RelativeSizeSpan(StatsWindowSize.UNIT_SCALE), unit, text.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            view.setText(span);
        } else {
            view.setText(text);
        }
    }

    /**
     * After a new speed: the estimate follows it while the car gives no value, and the car's own value changes its unit
     * at a low speed (litres per hour under 10 km/h, back to L/100 km above 13). Main thread.
     */
    private void refreshFuelEstimate() {
        if (fuelModel == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!fuelModel.carGivesNoValue(now)) {
            if (fuelModel.lowSpeed() || fuelShownPerHour || fuelModel.fuelCutOff(now)) {
                showFuel();
            }
            return;
        }
        if (userLayout && userStats && absoluteStats != null
                && absoluteStats.findViewById(R.id.instantaneous_consumption_val) != null) {
            showFuelEstimate();
        }
    }

    /** The code of the unit changed (the car, or its screen, switched between L/100 km and L/h). Main thread. */
    private void onFuelUnitChanged() {
        if (fuelModel != null && fuelModel.carGivesNoValue(System.currentTimeMillis())) {
            refreshFuelEstimate();
        } else {
            showFuel();
        }
    }

    /** The model of the car and its fuel code, from the settings; none without a fuel code. Main thread. */
    private void loadFuelModel(int carId) {
        saveFuelModel();
        if (fuelCode <= 0) {
            fuelModel = null;
            fuelModelKey = null;
            updateLocationNeed("no fuel code");
            return;
        }
        String key = FuelModel.key(carId, fuelCode);
        if (!key.equals(fuelModelKey)) {
            fuelModel = FuelModel.parse(prefs.getString(key, null));
            fuelModelKey = key;
            applyCarData();
            updateLocationNeed("the estimate's model");
        }
    }

    private void saveFuelModel() {
        fuelModelSavedAt = System.currentTimeMillis();
        if (fuelModel != null && fuelModelKey != null && prefs != null) {
            prefs.edit().putString(fuelModelKey, fuelModel.serialize()).apply();
        }
    }

    /** A value of the speed code: km/h once its scale is known. Main thread. */
    private void onSpeedCode() {
        int scaleBefore = speedScale.scale();
        speedScale.onValue(speedValue);
        int scale = speedScale.scale();
        if (scale != scaleBefore) {
            updateLocationNeed("the scale of the speed code");
        }
        if (scale > 0) {
            onDriving(speedValue / (double) scale);
            if (autoCheck != null) {
                autoCheck.onSpeed(speedValue / (double) scale);
            }
        }
        if (scale > 0 && fuelModel != null) {
            long now = System.currentTimeMillis();
            fuelModel.onSpeed(now, speedValue / (double) scale, true);
            touchRpm(now);
            refreshFuelEstimate();
        }
    }

    public void mUpdaterDrivingMileage() {
        if (userLayout && userStats && absoluteStats != null) {
            int value = rangeValue;
            if (absoluteStats.findViewById(R.id.driving_mileage_val) != null) {
                ((TextView) absoluteStats.findViewById(R.id.driving_mileage_str)).setTextColor(Color.parseColor(textColor));
                ((TextView) absoluteStats.findViewById(R.id.driving_mileage_val)).setTextColor(Color.parseColor(textColor));
                boolean known = value > -1 && value < 2001;
                setValueText(mileageTextView,
                        statsWidthSelector == 2 ? R.string.driving_mileage_val_mini : R.string.driving_mileage_val,
                        known ? String.valueOf(value) : "-.-");
            }
        }
    }

    public void mUpdaterRPM() {
        if (fuelModel != null) {
            fuelModel.onRpm(System.currentTimeMillis(), rpmValue);
        }
    }

    /**
     * The RPM is only reported when it changes, and the model takes a value older than 5 s as unknown: with each
     * new speed or fuel value the last one is given again (at a stop with the engine off it stays 0). Main thread.
     */
    private void touchRpm(long now) {
        if (fuelModel != null && rpmCode > 0 && lastCodeValues.containsKey(rpmCode)) {
            fuelModel.onRpm(now, rpmValue);
        }
    }

    /**
     * The GPS: for the speed and the altitude of the estimate where the car gives no consumption (FuelModel), the scale of
     * the speed code, the automatic code check and the driving time of the pair of codes, each at the rate it needs and
     * only while it needs it (LocationNeed). At the start the user is asked for the permission as before.
     */
    private void requestLocationUpdates() {
        updateLocationNeed("the service started");
        if (!hasLocationPermission()) {
            ActivityCompat.requestPermissions(
                    Launcher.getLauncher(),
                    new String[]{
                            android.Manifest.permission.ACCESS_FINE_LOCATION,
                            android.Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    0
            );
        }
    }

    /** The speed (km/h) from either source: driving time for the choice of the pair of codes. Main thread. */
    private void onDriving(double kmh) {
        CodePairChooser chooser = pairChooser;
        if (chooser != null && chooser.onDriving(System.currentTimeMillis(), kmh > DRIVING_KMH)) {
            onPairChanged();
        }
    }

    /**
     * The barometer, if the unit has one: its altitude (about every second, exact to 0.5 m) gives the grade of the road
     * better than the GPS's; the model takes no altitude from the GPS while it is fresh. The readings are given on the
     * main thread.
     */
    private SensorManager sensorManager;
    private final SensorEventListener pressureListener = new SensorEventListener() {
        private double sum;
        private int count;
        private long since;

        @Override
        public void onSensorChanged(SensorEvent event) {
            long now = System.currentTimeMillis();
            sum += SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, event.values[0]);
            count++;
            if (since == 0) {
                since = now;
            }
            if (now - since >= 1000L) {
                if (fuelModel != null) {
                    fuelModel.onBarometer(now, sum / count);
                }
                sum = 0;
                count = 0;
                since = now;
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
        }
    };

    private void registerBarometer() {
        if (sensorManager != null) {
            return;
        }
        SensorManager manager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        Sensor pressure = manager == null ? null : manager.getDefaultSensor(Sensor.TYPE_PRESSURE);
        if (pressure == null) {
            return;
        }
        if (manager.registerListener(pressureListener, pressure, SensorManager.SENSOR_DELAY_NORMAL, uiHandler)) {
            sensorManager = manager;
        }
    }

    private void unregisterBarometer() {
        if (sensorManager != null) {
            sensorManager.unregisterListener(pressureListener);
            sensorManager = null;
        }
    }

    /** A fix from the location updates: its speed, for the estimate and for the scale of the speed code, and its altitude. */
    private void onLocation(Location location) {
        if (location == null || !location.hasSpeed()) {
            return;
        }
        if (fuelModel != null && location.hasAltitude()) {
            // for the grade of the road, also where the speed comes from a code
            fuelModel.onAltitude(System.currentTimeMillis(), location.getAltitude(),
                    location.hasVerticalAccuracy() ? location.getVerticalAccuracyMeters() : 10.0);
        }
        if (autoCheck != null) {
            autoCheck.onLocation(location);
        }
        double kmh = location.getSpeed() * 3.6;
        onDriving(kmh);
        if (speedCode > 0) {
            int scaleBefore = speedScale.scale();
            speedScale.onGps(kmh);
            if (speedScale.scale() != scaleBefore) {
                updateLocationNeed("the scale of the speed code");
            }
        }
        // The speed code, once its scale is known, is the better speed: faster, and exactly 0 at a stop
        if (fuelModel != null && (speedCode <= 0 || speedScale.scale() == 0)) {
            long now = System.currentTimeMillis();
            fuelModel.onSpeed(now, kmh, false);
            touchRpm(now);
            refreshFuelEstimate();
        }
    }

    /** Main thread: the permission may have been given since, or something changed. */
    private void retryLocationUpdates() {
        updateLocationNeed("back in front");
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** The rate the GPS is asked for now; NONE while no updates run. */
    private LocationNeed.Rate locationRate = LocationNeed.Rate.NONE;

    /** What the statistics need of the GPS now (LocationNeed). Main thread. */
    private LocationNeed.Inputs locationInputs() {
        LocationNeed.Inputs in = new LocationNeed.Inputs();
        in.canbusUnit = LauncherApplication.isFytDevice();
        // LocationNeed always returns NONE without a CAN bus. In particular a service restart
        // on a phone need not query the permission service again on the UI thread.
        if (!in.canbusUnit) return in;
        in.permission = hasLocationPermission();
        in.fuelModel = fuelModel != null;
        int scale = speedScale != null ? speedScale.scale() : 0;
        in.speedFromCode = speedCode > 0 && scale > 0;
        in.learningSpeedScale = speedCode > 0 && scale == 0;
        in.barometer = sensorManager != null;
        CodePairChooser chooser = pairChooser;
        in.pairNeedsDriving = chooser != null && chooser.status().pairs.size() > 1;
        in.check = autoCheck != null ? autoCheck.phase() : LocationNeed.Check.OFF;
        in.checkSeesSpeedCode = true;   // CanbusAutoCheck.onSpeed()
        return in;
    }

    /**
     * Asks for the GPS at the rate the statistics need now, or stops it (LocationNeed). The updates are asked for again
     * only when the rate changes. Main thread.
     */
    private void updateLocationNeed(String reason) {
        if (destroyed) {
            Log.d(TAG, "GPS: not asked for after the service's end (" + reason + ")");
            return;
        }
        LocationNeed.Decision decision = LocationNeed.decide(locationInputs());
        boolean running = locationUpdates != null;
        if (decision.rate == locationRate && running == (decision.rate != LocationNeed.Rate.NONE)) {
            return;
        }
        removeLocationUpdates();
        if (decision.rate != LocationNeed.Rate.NONE) {
            // The platform's GPS provider; Google Play services only where the unit has none (DeviceLocation)
            locationUpdates = DeviceLocation.requestUpdates(this, decision.rate.intervalMs, this::onLocation,
                    Looper.getMainLooper());
        }
        locationRate = locationUpdates != null ? decision.rate : LocationNeed.Rate.NONE;
        Log.i(TAG, "GPS: " + (decision.rate == LocationNeed.Rate.NONE ? "none"
                : "every " + decision.rate.intervalMs + " ms" + (locationUpdates == null ? ", not available" : ""))
                + " (" + decision.why + "; " + reason + ")");
    }

    private void removeLocationUpdates() {
        if (locationUpdates != null) {
            locationUpdates.remove();
        }
        locationUpdates = null;
        locationRate = LocationNeed.Rate.NONE;
    }

    public static class PropertyChangeClass {
        private String pString = "initial";
        private boolean pBoolean;
        private final PropertyChangeSupport mPropertyChangeSupport = new PropertyChangeSupport(this);

        public void setString(String name, String str) {
            String old = pString;
            pString = str;
            mPropertyChangeSupport.firePropertyChange(name, old, str);
        }

        public void setBoolean(String name, boolean bool) {
            boolean old = pBoolean;
            pBoolean = bool;
            mPropertyChangeSupport.firePropertyChange(name, old, bool);
        }

        public void addObserver(String name, PropertyChangeListener listener) {
            mPropertyChangeSupport.addPropertyChangeListener(name, listener);
        }

        public void deleteObserver(String name, PropertyChangeListener listener) {
            mPropertyChangeSupport.removePropertyChangeListener(name, listener);
        }
    }

    /** The text size of the window: the saved one (px), else the launcher's standard (sp). */
    private static void applyStatsTextSize(float fontPx, TextView... views) {
        for (TextView view : views) {
            if (fontPx > 0f) {
                view.setTextSize(TypedValue.COMPLEX_UNIT_PX, fontPx);
            } else {
                // not worked out yet: the standard size of the launcher
                view.setTextSize(TypedValue.COMPLEX_UNIT_PX, TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                        Launcher.textSizeBasic, view.getResources().getDisplayMetrics()));
            }
        }
    }

    /**
     * Only a safety: the font and the widths are saved to fit each other (StatsWindowSize), but the window can be cut to the
     * screen or the margin changed after that. Shrinks the font of the four fields where the window is too narrow or too
     * low for the text, by the same measuring as the saved widths; does nothing where it fits.
     */
    private static void fitStatsText(Context context, int selector, int width, int height, TextView consumptionLabel,
            TextView consumptionValue, TextView mileageLabel, TextView mileageValue) {
        if (width <= 0 || height <= 0) return;
        float px = consumptionValue.getTextSize();
        if (px <= 0f) return;
        float scale = StatsWindowSize.fitScaleOfWindow(context, selector, consumptionValue.getPaint(), width, height);
        if (scale >= 1f) return;
        for (TextView view : new TextView[]{ consumptionLabel, consumptionValue, mileageLabel, mileageValue }) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_PX, px * scale);
        }
    }

}
