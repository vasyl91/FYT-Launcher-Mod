package com.android.launcher66;

import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Resources;
import android.database.ContentObserver;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.lang.ref.WeakReference;

public class LauncherAppState {
    private static LauncherAppState INSTANCE = null;
    private static final String SHARED_PREFERENCES_KEY = "com.android.launcher66.prefs";
    private static final String TAG = "LauncherAppState";
    static boolean appsWidgetsDetach = true;
    private static Context sContext;
    private final Context mApplication;
    private static WeakReference<LauncherProvider> sLauncherProvider;
    private AppFilter mAppFilter;
    private DynamicGrid mDynamicGrid;
    private IconCache mIconCache;
    private boolean mIsScreenLarge;
    private LauncherModel mModel;
    private float mScreenDensity;
    private WidgetPreviewLoader.CacheDb mWidgetPreviewCacheDb;
    private int mLongPressTimeout = 300;
    private final ContentObserver mFavoritesObserver = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            LauncherAppState.this.mModel.resetLoadedState(false, true, "favorites changed");
            LauncherAppState.this.mModel.startLoaderFromBackground();
        }
    };

    public static LauncherAppState getInstance() {
        if (INSTANCE == null) {
            INSTANCE = new LauncherAppState();
        }
        return INSTANCE;
    }

    public static LauncherAppState getInstanceNoCreate() {
        return INSTANCE;
    }

    public Context getContext() {
        return sContext;
    }

    public static void setApplicationContext(Context context) {
        Context app = context.getApplicationContext();
        // Every Launcher instance calls this, so a recreation is the same object again: nothing to say.
        if (sContext != null && sContext != app) {
            Log.w("Launcher", "setApplicationContext called twice! old=" + sContext + " new=" + context);
        }
        sContext = app;
    }

    private LauncherAppState() {
        if (sContext == null) {
            throw new IllegalStateException("LauncherAppState inited before app context set");
        }
        mApplication = sContext;
        Log.v("Launcher", "LauncherAppState inited");
        if (sContext.getResources().getBoolean(R.bool.debug_memory_enabled)) {
            MemoryTracker.startTrackingMe(sContext, "L");
        }
        this.mIsScreenLarge = isScreenLarge(sContext.getResources());
        this.mScreenDensity = sContext.getResources().getDisplayMetrics().density;
        this.mWidgetPreviewCacheDb = new WidgetPreviewLoader.CacheDb(sContext);
        this.mIconCache = new IconCache(sContext);
        appsWidgetsDetach = sContext.getResources().getBoolean(R.bool.apps_widgets_detach);
        this.mAppFilter = AppFilter.loadByName(sContext.getString(R.string.app_filter_class));
        this.mModel = new LauncherModel(this, this.mIconCache, this.mAppFilter);
        // Post before the first loader task. The screen can draw while system_server
        // registers us, and both the initial database and package reads follow registration.
        LauncherModel.runOnWorkerThread(() -> registerModel(mApplication));
    }

    private boolean observingFavorites;
    private boolean receivingModelEvents;

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private void registerModel(Context app) {
        long start = android.os.SystemClock.uptimeMillis();
        app.getContentResolver().registerContentObserver(
                LauncherSettings.Favorites.CONTENT_URI, true, mFavoritesObserver);
        observingFavorites = true;
        long observed = android.os.SystemClock.uptimeMillis();
        // Only package broadcasts have a data scheme. Search and configuration
        // changes can share a filter. Android still dispatches both on main.
        IntentFilter packages = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        packages.addAction(Intent.ACTION_PACKAGE_REMOVED);
        packages.addAction(Intent.ACTION_PACKAGE_CHANGED);
        packages.addDataScheme("package");
        IntentFilter changes = new IntentFilter(Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE);
        changes.addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE);
        changes.addAction(Intent.ACTION_LOCALE_CHANGED);
        changes.addAction(Intent.ACTION_CONFIGURATION_CHANGED);
        changes.addAction(android.app.SearchManager.INTENT_GLOBAL_SEARCH_ACTIVITY_CHANGED);
        changes.addAction(android.app.SearchManager.INTENT_ACTION_SEARCHABLES_CHANGED);
        for (IntentFilter filter : new IntentFilter[]{packages, changes}) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                app.registerReceiver(mModel, filter, Context.RECEIVER_EXPORTED);
            } else {
                app.registerReceiver(mModel, filter);
            }
            receivingModelEvents = true;
        }
        Log.d(TAG, "Model registration on loader (ms): observer " + (observed - start)
                + ", receivers " + (android.os.SystemClock.uptimeMillis() - observed));
    }

    public void onTerminate() {
        LauncherModel.runOnWorkerThread(() -> {
            if (receivingModelEvents) mApplication.unregisterReceiver(mModel);
            if (observingFavorites) mApplication.getContentResolver().unregisterContentObserver(mFavoritesObserver);
            receivingModelEvents = observingFavorites = false;
        });
    }

    LauncherModel setLauncher(Launcher launcher) {
        if (this.mModel == null) {
            throw new IllegalStateException("setLauncher() called before init()");
        }
        this.mModel.initialize(launcher);
        return this.mModel;
    }

    public IconCache getIconCache() {
        return this.mIconCache;
    }

    LauncherModel getModel() {
        return this.mModel;
    }

    boolean shouldShowAppOrWidgetProvider(ComponentName componentName) {
        return this.mAppFilter == null || this.mAppFilter.shouldShowApp(componentName);
    }

    WidgetPreviewLoader.CacheDb getWidgetPreviewCacheDb() {
        return this.mWidgetPreviewCacheDb;
    }

    static void setLauncherProvider(LauncherProvider provider) {
        sLauncherProvider = new WeakReference<>(provider);
    }

    static LauncherProvider getLauncherProvider() {
        return sLauncherProvider.get();
    }

    public static String getSharedPreferencesKey() {
        return SHARED_PREFERENCES_KEY;
    }

    DeviceProfile initDynamicGrid(Context context, int minWidth, int minHeight, int width, int height, int availableWidth, int availableHeight) {
        if (this.mDynamicGrid == null) {
            this.mDynamicGrid = new DynamicGrid(context, context.getResources(), minWidth, minHeight, width, height, availableWidth, availableHeight);
        } else {
            // The constructor already applied this configuration on the first load.
            mDynamicGrid.getDeviceProfile().updateFromConfiguration(context.getResources(),
                    width, height, availableWidth, availableHeight);
        }
        Utilities.setIconSize(Launcher.app_icon_size);
        return mDynamicGrid.getDeviceProfile();
    }

    public DynamicGrid getDynamicGrid() {
        return this.mDynamicGrid;
    }

    public boolean isScreenLarge() {
        return this.mIsScreenLarge;
    }

    public static boolean isScreenLarge(Resources res) {
        return res.getBoolean(R.bool.is_large_tablet);
    }

    public static boolean isScreenLandscape(Context context) {
        return context.getResources().getConfiguration().orientation == 2;
    }

    public float getScreenDensity() {
        return this.mScreenDensity;
    }

    public int getLongPressTimeout() {
        return this.mLongPressTimeout;
    }
}
