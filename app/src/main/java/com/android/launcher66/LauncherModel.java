package com.android.launcher66;

import android.app.SearchManager;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentProviderClient;
import android.content.ContentProviderOperation;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.Intent.ShortcutIconResource;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PackageManager.NameNotFoundException;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.database.CrossProcessCursor;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.HandlerThread;
import android.os.Parcelable;
import android.os.Process;
import android.os.RemoteException;
import android.os.SystemClock;
import android.provider.BaseColumns;
import android.util.Log;
import android.util.Pair;


import com.android.launcher66.InstallWidgetReceiver.WidgetMimeTypeHandlerData;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.LogcatWorker;
import com.android.launcher66.settings.WorkspaceGrids;

import java.lang.ref.WeakReference;
import java.net.URISyntaxException;
import java.text.CollationKey;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Maintains in-memory state of the Launcher. It is expected that there should be only one
 * LauncherModel object held in a static. Also provide APIs for updating the database state
 * for the Launcher.
 */
public class LauncherModel extends BroadcastReceiver {
    static final boolean DEBUG_LOADERS = Build.TYPE.equals("eng") || Build.TYPE.equals("userdebug");
    static final String TAG = "Launcher.Model";

    // true = use a "More Apps" folder for non-workspace apps on upgrade
    // false = strew non-workspace apps across the workspace on upgrade
    public static final boolean UPGRADE_USE_MORE_APPS_FOLDER = false;

    private static final int ITEMS_CHUNK = 6; // batch size for the workspace icons
    private final boolean mAppsCanBeOnRemoveableStorage;

    private final LauncherAppState mApp;
    private final Object mLock = new Object();
    private DeferredHandler mHandler = new DeferredHandler();
    // Main thread only. A complete list may arrive while custom pages are being placed.
    private DrawerDelivery mAfterHomeDrawer;

    private LoaderTask mLoaderTask;
    private boolean mIsLoaderTaskRunning;
    private volatile boolean mFlushingWorkerThread;

    // Specific runnable types that are run on the main thread deferred handler, this allows us to
    // clear all queued binding runnables when the Launcher activity is destroyed.
    private static final int MAIN_THREAD_NORMAL_RUNNABLE = 0;
    private static final int MAIN_THREAD_BINDING_RUNNABLE = 1;

    private static final String PROTECT_WORKSPACE_LOADING_BROKEN = "PROTECT_WORKSPACE_LOADING_BROKEN";

    private boolean isBeingShutDown = false;

    private static final HandlerThread sWorkerThread = new HandlerThread("launcher-loader");
    static {
        sWorkerThread.start();
    }
    private static final Handler sWorker = new Handler(sWorkerThread.getLooper());

    /** The loader's thread, for the launcher to log what it is doing when a load goes quiet. */
    static Thread getWorkerThread() {
        return sWorkerThread;
    }

    // We start off with everything not loaded.  After that, we assume that
    // our monitoring of the package manager provides all updates and we never
    // need to do a requery.  These are only ever touched from the loader thread.
    private boolean mWorkspaceLoaded;
    private volatile boolean mAllAppsLoaded;
    // Package broadcasts arrive on main while the loader is waiting for the first page.
    private final AtomicInteger mPackageChanges = new AtomicInteger();
    private final AtomicInteger mWidgetChanges = new AtomicInteger();

    boolean knownBarPackage(WorkspacePackages.Enabled packages, String pkg) {
        return packages != null && packages.contains(pkg, mPackageChanges.get());
    }

    void widgetProvidersChanged() {
        mWidgetChanges.incrementAndGet();
    }

    /** The result of validating one widget, for its first bind in this load only. */
    record InitialProvider(int id, AppWidgetProviderInfo info, int packages, int widgets, WidgetConfig config) {
        AppWidgetProviderInfo current(LauncherAppWidgetInfo item, int packageVersion,
                                      int widgetVersion, WidgetConfig configuration) {
            String miss = null;
            if (id <= 0 || id != item.appWidgetId) miss = "id";
            else if (info == null || info.provider == null || !info.provider.equals(item.providerName)) miss = "provider";
            else if (packages != packageVersion) miss = "package change";
            else if (widgets != widgetVersion) miss = "widget change";
            else if (config == null || !config.equals(configuration)) miss = "configuration";
            if (miss == null) return info;
            if (BuildConfig.DEBUG) Log.d(TAG, "Widget provider refresh " + id + ": " + miss);
            return null;
        }
    }

    // This cache holds system provider metadata for one bind, never inflated
    // RemoteViews or resolved artwork. A SIM update alone does not change the
    // provider's resource IDs. Keep all other qualifiers, assets and metrics.
    record WidgetConfig(Configuration qualifiers, android.content.res.AssetManager assets,
                        int densityDpi, float density, float scaledDensity) {
        WidgetConfig {
            qualifiers = new Configuration(qualifiers);
            qualifiers.mcc = 0;
            qualifiers.mnc = 0;
        }
    }

    static WidgetConfig widgetConfiguration(Context context) {
        Resources resources = context.getApplicationContext().getResources();
        android.util.DisplayMetrics metrics = resources.getDisplayMetrics();
        return new WidgetConfig(resources.getConfiguration(), resources.getAssets(),
                metrics.densityDpi, metrics.density, metrics.scaledDensity);
    }

    AppWidgetProviderInfo initialProvider(InitialProvider initial, LauncherAppWidgetInfo item, Context context) {
        if (initial == null) return null;
        return initial.current(item, mPackageChanges.get(), mWidgetChanges.get(), widgetConfiguration(context));
    }

    // When we are loading pages synchronously, we can't just post the binding of items on the side
    // pages as this delays the rotation process.  Instead, we wait for a callback from the first
    // draw (in Workspace) to initiate the binding of the remaining side pages.  Any time we start
    // a normal load, we also clear this set of Runnables.
    /**
     * Maximum wait for the first page's frame, or for main looper idle on other loads.
     *
     * The original rule -- never start step 2 until the workspace has settled -- assumed a launcher
     * whose main thread has nothing else to do. Here it spends ten seconds building PiP panes, and
     * the idle never comes: measured waits of 6.8, 11.4 and 11.2 seconds, during which the app list
     * does not exist, so the recycler has no adapter, the layout health checks keep failing and
     * initAppData() cannot run. Everything loadAllApps() does that is expensive -- the
     * PackageManager query, the label sort, the icon bitmaps -- happens on this worker thread;
     * only bindAllApplications() touches the main thread, and that is a few milliseconds.
     */
    private static final long MAX_IDLE_WAIT_MS = 2500L;
    static final int BULK_INSTALL_MIN_ACTIVITIES = 100;

    static final ArrayList<Runnable> mDeferredBindRunnables = new ArrayList<Runnable>();

    private WeakReference<Callbacks> mCallbacks;

    // < only access in worker thread >
    AllAppsList mBgAllAppsList;

    // The lock that must be acquired before referencing any static bg data structures.  Unlike
    // other locks, this one can generally be held long-term because we never expect any of these
    // static data structures to be referenced outside of the worker thread except on the first
    // load after configuration change.
    static final Object sBgLock = new Object();

    // sBgItemsIdMap maps *all* the ItemInfos (shortcuts, folders, and widgets) created by
    // LauncherModel to their ids
    static final HashMap<Long, ItemInfo> sBgItemsIdMap = new HashMap<Long, ItemInfo>();

    // sBgWorkspaceItems is passed to bindItems, which expects a list of all folders and shortcuts
    //       created by LauncherModel that are directly on the home screen (however, no widgets or
    //       shortcuts within folders).
    static final ArrayList<ItemInfo> sBgWorkspaceItems = new ArrayList<ItemInfo>();

    // sBgAppWidgets is all LauncherAppWidgetInfo created by LauncherModel. Passed to bindAppWidget()
    static final ArrayList<LauncherAppWidgetInfo> sBgAppWidgets =
        new ArrayList<LauncherAppWidgetInfo>();

    // sBgFolders is all FolderInfos created by LauncherModel. Passed to bindFolders()
    static final HashMap<Long, FolderInfo> sBgFolders = new HashMap<Long, FolderInfo>();

    // sBgDbIconCache is the set of ItemInfos that need to have their icons updated in the database
    static final HashMap<Object, byte[]> sBgDbIconCache = new HashMap<Object, byte[]>();

    // sBgWorkspaceScreens is the ordered set of workspace screens.
    static final ArrayList<Long> sBgWorkspaceScreens = new ArrayList<Long>();

    // The screen where every custom element lives, from the last screen plan.
    static final EnumMap<CustomElement, Long> sBgCustomElementScreens =
            new EnumMap<CustomElement, Long>(CustomElement.class);

    // Screens kept only because an item that is not shown (its package is not available for the moment)
    // is stored on them.
    static final HashSet<Long> sBgRetainedScreens = new HashSet<Long>();

    // What the main thread and the settings may read about the screens without querying the database.
    private static volatile WorkspaceScreenPlan.Snapshot sScreenSnapshot =
            WorkspaceScreenPlan.Snapshot.EMPTY;

    // The plan of the last load, bound to the launcher with the screens.
    private volatile WorkspaceScreenPlan.Result mScreenPlan;
    private SharedPreferences mPrefs;

    // </ only access in worker thread >

    private IconCache mIconCache;
    private Bitmap mDefaultIcon;

    protected int mPreviousConfigMcc;
    final FirstUse mFirstUse = new FirstUse();

    public interface Callbacks {
        public boolean setLoadOnResume();
        public int getCurrentWorkspaceScreen();
        public void startBinding();
        default void startupBarPackages(WorkspacePackages.Enabled packages, boolean hiddenBatches) {}
        default void startupShortcuts(boolean pending) {}
        default void startupPageDrawn() {}
        default boolean isAppsCustomizeVisibleOrOpening() { return true; }
        public void bindItems(ArrayList<ItemInfo> shortcuts, int start, int end,
                              boolean forceAnimateIcons);
        public void bindScreenPlan(WorkspaceScreenPlan.Result plan);
        public void bindScreenStrip(WorkspaceScreenPlan.Result plan, ArrayList<Long> basedOn,
                                    String source);
        public void bindScreens(ArrayList<Long> orderedScreenIds);
        public void bindAddScreens(ArrayList<Long> orderedScreenIds);
        public void bindFolders(HashMap<Long,FolderInfo> folders);
        public void finishBindingItems(boolean upgradePath);
        public void bindAppWidget(LauncherAppWidgetInfo info);
        default void bindAppWidget(LauncherAppWidgetInfo info, InitialProvider initial) {
            bindAppWidget(info);
        }
        public void bindAllApplications(ArrayList<AppInfo> apps, boolean ordered);
        public void finishBindingApplications();
        public void bindAppsAdded(ArrayList<Long> newScreens,
                                  ArrayList<ItemInfo> addNotAnimated,
                                  ArrayList<ItemInfo> addAnimated,
                                  ArrayList<AppInfo> addedApps);
        public void bindAppsUpdated(ArrayList<AppInfo> apps);
        public void bindComponentsRemoved(ArrayList<String> packageNames,
                        ArrayList<AppInfo> appInfos,
                        boolean matchPackageNamesOnly);
        public void onWidgetListChanged();
        public void bindSearchablesChanged();
        public boolean isAllAppsButtonRank(int rank);
        public void onPageBoundSynchronously(int page);
        public void dumpLogsToLocalData();
    }

    /**
     * Per load. The worker publishes a complete list, never a partial one. The UI can take
     * it before or after an off-screen batch or between widgets. The normal entry keeps
     * bar refreshes and the widget picker behind the workspace in either case.
     */
    static final class DrawerDelivery {
        private final AtomicReference<Runnable> ready = new AtomicReference<>();

        void publish(DeferredHandler queue, Runnable bind, Runnable afterWorkspace) {
            ready.set(bind);
            queue.post(() -> {
                deliverIfReady();
                afterWorkspace.run();
            });
        }

        boolean deliverIfReady() {
            Runnable bind = ready.getAndSet(null);
            if (bind == null) return false;
            bind.run();
            return true;
        }

        // A list published in the last gap can wait for one batch in this same
        // callback. A visible or opening drawer always has priority.
        boolean deliverBeforeBatch(boolean lastOffScreen, boolean drawerOpen) {
            return (!lastOffScreen || drawerOpen) && deliverIfReady();
        }
    }

    void deliverDrawerBetweenPages() {
        if (mAfterHomeDrawer == null) return;
        boolean delivered = mAfterHomeDrawer.deliverIfReady();
        if (BuildConfig.DEBUG && delivered) Log.d(TAG, "Drawer delivered between custom pages");
    }

    public interface ItemInfoFilter {
        public boolean filterItem(ItemInfo parent, ItemInfo info, ComponentName cn);
    }

    LauncherModel(LauncherAppState app, IconCache iconCache, AppFilter appFilter) {
        final Context context = app.getContext();
        // The general warm-up can still be loading album art. Opening the file and waiting for its contents
        // here triggered two main-thread StrictMode reports after the SIM unlock on the A55.
        FirstUse firstUse = mFirstUse;
        sWorker.post(() -> firstUse.loaded(context.getSharedPreferences(
                LauncherAppState.getSharedPreferencesKey(), Context.MODE_PRIVATE).getBoolean("first_use", true)));

        mAppsCanBeOnRemoveableStorage = Environment.isExternalStorageRemovable();
        mApp = app;
        mBgAllAppsList = new AllAppsList(iconCache, appFilter);
        mIconCache = iconCache;

        mDefaultIcon = Utilities.createIconBitmap(
                mIconCache.getFullResDefaultActivityIcon(), context);

        final Resources res = context.getResources();
        Configuration config = res.getConfiguration();
        mPreviousConfigMcc = config.mcc;
    }

    /** Runs the specified runnable immediately if called from the main thread, otherwise it is
     * posted on the main thread handler. */
    private void runOnMainThread(Runnable r) {
        runOnMainThread(r, 0);
    }
    private void runOnMainThread(Runnable r, int type) {
        if (sWorkerThread.getThreadId() == Process.myTid()) {
            // If we are on the worker thread, post onto the main handler
            mHandler.post(r, type);
        } else {
            r.run();
        }
    }

    /** Runs the specified runnable immediately if called from the worker thread, otherwise it is
     * posted on the worker thread handler. */
    static void runOnWorkerThread(Runnable r) {
        if (sWorkerThread.getThreadId() == Process.myTid()) {
            r.run();
        } else {
            // If we are not on the worker thread, then post to the worker handler
            sWorker.post(r);
        }
    }

    static boolean findNextAvailableIconSpaceInScreen(ArrayList<ItemInfo> items, int[] xy,
                                 long screen) {
        // The grid of that screen's page: fewer rows or columns where a bar stays on it (WorkspaceGrid)
        final WorkspaceGrid.Cells grid = gridOf(screen);
        final int xCount = grid.countX;
        final int yCount = grid.countY;
        boolean[][] occupied = new boolean[xCount][yCount];

        int cellX, cellY, spanX, spanY;
        for (int i = 0; i < items.size(); ++i) {
            final ItemInfo item = items.get(i);
            if (item.container == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                if (item.screenId == screen) {
                    cellX = item.cellX;
                    cellY = item.cellY;
                    spanX = item.spanX + HalfGrid.x(item.halfCell);
                    spanY = item.spanY + HalfGrid.y(item.halfCell);
                    for (int x = cellX; 0 <= x && x < cellX + spanX && x < xCount; x++) {
                        for (int y = cellY; 0 <= y && y < cellY + spanY && y < yCount; y++) {
                            occupied[x][y] = true;
                        }
                    }
                }
            }
        }

        return CellLayout.findVacantCell(xy, 1, 1, xCount, yCount, occupied);
    }
    /** The grid of a screen of the home screen as its page has it now; the first page has a negative id. */
    static WorkspaceGrid.Cells gridOf(long screenId) {
        Context context = LauncherApplication.sApp;
        return WorkspaceGrids.cells(HomePrefs.of(context),
                WorkspaceGrids.landscape(context), screenId < 0);
    }

    static Pair<Long, int[]> findNextAvailableIconSpace(Context context, String name,
                                                        Intent launchIntent,
                                                        int firstScreenIndex,
                                                        ArrayList<Long> workspaceScreens) {
        // Lock on the app so that we don't try and get the items while apps are being added
        LauncherAppState app = LauncherAppState.getInstance();
        LauncherModel model = app.getModel();
        boolean found = false;
        synchronized (app) {
            if (sWorkerThread.getThreadId() != Process.myTid()) {
                // Flush the LauncherModel worker thread, so that if we just did another
                // processInstallShortcut, we give it time for its shortcut to get added to the
                // database (getItemsInLocalCoordinates reads the database)
                model.flushWorkerThread();
            }
            final ArrayList<ItemInfo> items = LauncherModel.getItemsInLocalCoordinates(context);

            // Try adding to the workspace screens incrementally, starting at the default or center
            // screen and alternating between +1, -1, +2, -2, etc. (using ~ ceil(i/2f)*(-1)^(i-1))
            firstScreenIndex = Math.min(firstScreenIndex, workspaceScreens.size());
            int count = workspaceScreens.size();
            for (int screen = firstScreenIndex; screen < count && !found; screen++) {
                int[] tmpCoordinates = new int[2];
                if (findNextAvailableIconSpaceInScreen(items, tmpCoordinates,
                        workspaceScreens.get(screen))) {
                    // Update the Launcher db
                    return new Pair<Long, int[]>(workspaceScreens.get(screen), tmpCoordinates);
                }
            }
        }
        return null;
    }

    public void addAndBindAddedApps(final Context context, final ArrayList<ItemInfo> workspaceApps,
                                    final ArrayList<AppInfo> allAppsApps) {
        Callbacks cb = mCallbacks != null ? mCallbacks.get() : null;
        addAndBindAddedApps(context, workspaceApps, cb, allAppsApps);
    }
    public void addAndBindAddedApps(final Context context, final ArrayList<ItemInfo> workspaceApps,
                                    final Callbacks callbacks, final ArrayList<AppInfo> allAppsApps) {
        if ((workspaceApps == null || workspaceApps.isEmpty()) && (allAppsApps == null || allAppsApps.isEmpty())) {
            return;
        }
        // Process the newly added applications and add them to the database first
        Runnable r = new Runnable() {
            public void run() {
                final ArrayList<ItemInfo> addedShortcutsFinal = new ArrayList<ItemInfo>();
                final ArrayList<Long> addedWorkspaceScreensFinal = new ArrayList<Long>();

                if (workspaceApps != null && !workspaceApps.isEmpty()) {
                    // Get the list of workspace screens.  We need to append to this list and
                    // can not use sBgWorkspaceScreens because loadWorkspace() may not have been
                    // called.
                    ArrayList<Long> workspaceScreens = new ArrayList<Long>();
                    TreeMap<Integer, Long> orderedScreens = loadWorkspaceScreensDb(context);
                    for (Integer i : orderedScreens.keySet()) {
                        long screenId = orderedScreens.get(i);
                        workspaceScreens.add(screenId);
                    }

                    synchronized(sBgLock) {
                        Iterator<ItemInfo> iter = workspaceApps.iterator();
                        while (iter.hasNext()) {
                            ItemInfo a = iter.next();
                            final String name = a.title.toString();
                            final Intent launchIntent = a.getIntent();

                            // Short-circuit this logic if the icon exists somewhere on the workspace
                            if (LauncherModel.shortcutExists(context, name, launchIntent)) {
                                continue;
                            }

                            // Add this icon to the db, creating a new page if necessary.  If there
                            // is only the empty page then we just add items to the first page.
                            // Otherwise, we add them to the next pages.
                            int startSearchPageIndex = workspaceScreens.isEmpty() ? 0 : 1;
                            Pair<Long, int[]> coords = LauncherModel.findNextAvailableIconSpace(context,
                                    name, launchIntent, startSearchPageIndex, workspaceScreens);
                            if (coords == null) {
                                LauncherProvider lp = LauncherAppState.getLauncherProvider();

                                // If we can't find a valid position, then just add a new screen.
                                // This takes time so we need to re-queue the add until the new
                                // page is added.  Create as many screens as necessary to satisfy
                                // the startSearchPageIndex.
                                int numPagesToAdd = Math.max(1, startSearchPageIndex + 1 -
                                        workspaceScreens.size());
                                while (numPagesToAdd > 0) {
                                    long screenId = lp.generateNewScreenId();
                                    // Save the screen id for binding in the workspace
                                    workspaceScreens.add(screenId);
                                    addedWorkspaceScreensFinal.add(screenId);
                                    numPagesToAdd--;
                                }

                                // Find the coordinate again
                                coords = LauncherModel.findNextAvailableIconSpace(context,
                                        name, launchIntent, startSearchPageIndex, workspaceScreens);
                            }
                            if (coords == null) {
                                throw new RuntimeException("Coordinates should not be null");
                            }

                            ShortcutInfo shortcutInfo;
                            if (a instanceof ShortcutInfo) {
                                shortcutInfo = (ShortcutInfo) a;
                            } else if (a instanceof AppInfo) {
                                shortcutInfo = ((AppInfo) a).makeShortcut();
                            } else {
                                throw new RuntimeException("Unexpected info type");
                            }

                            // Add the shortcut to the db
                            addItemToDatabase(context, shortcutInfo,
                                    LauncherSettings.Favorites.CONTAINER_DESKTOP,
                                    coords.first, coords.second[0], coords.second[1], false);
                            // Save the ShortcutInfo for binding in the workspace
                            addedShortcutsFinal.add(shortcutInfo);
                        }
                    }

                    // Update the workspace screens
                    updateWorkspaceScreenOrder(context, workspaceScreens);
                }

                if (!addedShortcutsFinal.isEmpty() || !(allAppsApps == null || allAppsApps.isEmpty())) {
                    runOnMainThread(new Runnable() {
                        public void run() {
                            Callbacks cb = mCallbacks != null ? mCallbacks.get() : null;
                            if (callbacks == cb && cb != null) {
                                final ArrayList<ItemInfo> addAnimated = new ArrayList<ItemInfo>();
                                final ArrayList<ItemInfo> addNotAnimated = new ArrayList<ItemInfo>();
                                if (!addedShortcutsFinal.isEmpty()) {
                                    ItemInfo info = addedShortcutsFinal.get(addedShortcutsFinal.size() - 1);
                                    long lastScreenId = info.screenId;
                                    for (ItemInfo i : addedShortcutsFinal) {
                                        if (i.screenId == lastScreenId) {
                                            addAnimated.add(i);
                                        } else {
                                            addNotAnimated.add(i);
                                        }
                                    }
                                }
                                callbacks.bindAppsAdded(addedWorkspaceScreensFinal,
                                        addNotAnimated, addAnimated, allAppsApps);
                            }
                        }
                    });
                }
            }
        };
        /* @} */
        runOnWorkerThread(r);
    }

    public Bitmap getFallbackIcon() {
        return Bitmap.createBitmap(mDefaultIcon);
    }

    public void unbindItemInfosAndClearQueuedBindRunnables() {
        if (sWorkerThread.getThreadId() == Process.myTid()) {
            throw new RuntimeException("Expected unbindLauncherItemInfos() to be called from the " +
                    "main thread");
        }

        // Clear any deferred bind runnables
        mDeferredBindRunnables.clear();
        // Remove any queued bind runnables
        mHandler.cancelAllRunnablesOfType(MAIN_THREAD_BINDING_RUNNABLE);
        // Unbind all the workspace items
        unbindWorkspaceItemsOnMainThread();
    }

    /** Unbinds all the sBgWorkspaceItems and sBgAppWidgets on the main thread */
    void unbindWorkspaceItemsOnMainThread() {
        // Ensure that we don't use the same workspace items data structure on the main thread
        // by making a copy of workspace items first.
        final ArrayList<ItemInfo> tmpWorkspaceItems = new ArrayList<ItemInfo>();
        final ArrayList<ItemInfo> tmpAppWidgets = new ArrayList<ItemInfo>();
        synchronized (sBgLock) {
            tmpWorkspaceItems.addAll(sBgWorkspaceItems);
            tmpAppWidgets.addAll(sBgAppWidgets);
        }
        Runnable r = new Runnable() {
                @Override
                public void run() {
                   for (ItemInfo item : tmpWorkspaceItems) {
                       item.unbind();
                   }
                   for (ItemInfo item : tmpAppWidgets) {
                       item.unbind();
                   }
                }
            };
        runOnMainThread(r);
    }

    /**
     * Adds an item to the DB if it was not created previously, or move it to a new
     * <container, screen, cellX, cellY>
     */
    static void addOrMoveItemInDatabase(Context context, ItemInfo item, long container,
            long screenId, int cellX, int cellY) {
        if (item.container == ItemInfo.NO_ID) {
            // From all apps
            addItemToDatabase(context, item, container, screenId, cellX, cellY, false);
        } else {
            // From somewhere else
            moveItemInDatabase(context, item, container, screenId, cellX, cellY);
        }
    }

    static void checkItemInfoLocked(
            final long itemId, final ItemInfo item, StackTraceElement[] stackTrace) {
        ItemInfo modelItem = sBgItemsIdMap.get(itemId);
        if (modelItem != null && item != modelItem) {
            // check all the data is consistent
            if (modelItem instanceof ShortcutInfo && item instanceof ShortcutInfo) {
                ShortcutInfo modelShortcut = (ShortcutInfo) modelItem;
                ShortcutInfo shortcut = (ShortcutInfo) item;
                if (modelShortcut.title.toString().equals(shortcut.title.toString()) &&
                        modelShortcut.intent.filterEquals(shortcut.intent) &&
                        modelShortcut.id == shortcut.id &&
                        modelShortcut.itemType == shortcut.itemType &&
                        modelShortcut.container == shortcut.container &&
                        modelShortcut.screenId == shortcut.screenId &&
                        modelShortcut.cellX == shortcut.cellX &&
                        modelShortcut.cellY == shortcut.cellY &&
                        modelShortcut.spanX == shortcut.spanX &&
                        modelShortcut.spanY == shortcut.spanY &&
                        ((modelShortcut.dropPos == null && shortcut.dropPos == null) ||
                        (modelShortcut.dropPos != null &&
                                shortcut.dropPos != null &&
                                modelShortcut.dropPos[0] == shortcut.dropPos[0] &&
                        modelShortcut.dropPos[1] == shortcut.dropPos[1]))) {
                    // For all intents and purposes, this is the same object
                    return;
                }
            }

            // the modelItem needs to match up perfectly with item if our model is
            // to be consistent with the database-- for now, just require
            // modelItem == item or the equality check above
            String msg = "item: " + ((item != null) ? item.toString() : "null") +
                    "modelItem: " +
                    ((modelItem != null) ? modelItem.toString() : "null") +
                    "Error: ItemInfo passed to checkItemInfo doesn't match original";
            RuntimeException e = new RuntimeException(msg);
            if (stackTrace != null) {
                e.setStackTrace(stackTrace);
            }
            // TODO: something breaks this in the upgrade path
            //throw e;
        }
    }

    static void updateItemInDatabaseHelper(Context context, final ContentValues values,
            final ItemInfo item, final String callingFunction) {
        final long itemId = item.id;
        final Uri uri = LauncherSettings.Favorites.getContentUri(itemId, false);
        final ContentResolver cr = context.getContentResolver();

        final StackTraceElement[] stackTrace = new Throwable().getStackTrace();
        Runnable r = new Runnable() {
            public void run() {
                cr.update(uri, values, null, null);
                updateItemArrays(item, itemId, stackTrace);
            }
        };
        runOnWorkerThread(r);
    }

    static void updateItemsInDatabaseHelper(Context context, final ArrayList<ContentValues> valuesList,
            final ArrayList<ItemInfo> items, final String callingFunction) {
        final ContentResolver cr = context.getContentResolver();

        final StackTraceElement[] stackTrace = new Throwable().getStackTrace();
        Runnable r = new Runnable() {
            public void run() {
                ArrayList<ContentProviderOperation> ops =
                        new ArrayList<ContentProviderOperation>();
                int count = items.size();
                for (int i = 0; i < count; i++) {
                    ItemInfo item = items.get(i);
                    final long itemId = item.id;
                    final Uri uri = LauncherSettings.Favorites.getContentUri(itemId, false);
                    ContentValues values = valuesList.get(i);

                    ops.add(ContentProviderOperation.newUpdate(uri).withValues(values).build());
                    updateItemArrays(item, itemId, stackTrace);

                }
                try {
                    cr.applyBatch(LauncherProvider.AUTHORITY, ops);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        };
        runOnWorkerThread(r);
    }

    static void updateItemArrays(ItemInfo item, long itemId, StackTraceElement[] stackTrace) {
        // Lock on mBgLock *after* the db operation
        synchronized (sBgLock) {
            checkItemInfoLocked(itemId, item, stackTrace);

            if (item.container != LauncherSettings.Favorites.CONTAINER_DESKTOP &&
                    item.container != LauncherSettings.Favorites.CONTAINER_HOTSEAT) {
                // Item is in a folder, make sure this folder exists
                if (!sBgFolders.containsKey(item.container)) {
                    // An items container is being set to a that of an item which is not in
                    // the list of Folders.
                    String msg = "item: " + item + " container being set to: " +
                            item.container + ", not in the list of folders";
                    Log.e(TAG, msg);
                }
            }

            // Items are added/removed from the corresponding FolderInfo elsewhere, such
            // as in Workspace.onDrop. Here, we just add/remove them from the list of items
            // that are on the desktop, as appropriate
            ItemInfo modelItem = sBgItemsIdMap.get(itemId);
            if (modelItem != null && (modelItem.container == LauncherSettings.Favorites.CONTAINER_DESKTOP ||
                    modelItem.container == LauncherSettings.Favorites.CONTAINER_HOTSEAT)) {
                switch (modelItem.itemType) {
                    case LauncherSettings.Favorites.ITEM_TYPE_APPLICATION:
                    case LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT:
                    case LauncherSettings.Favorites.ITEM_TYPE_FOLDER:
                        if (!sBgWorkspaceItems.contains(modelItem)) {
                            sBgWorkspaceItems.add(modelItem);
                        }
                        break;
                    default:
                        break;
                }
            } else {
                sBgWorkspaceItems.remove(modelItem);
            }
        }
    }

    public void flushWorkerThread() {
        mFlushingWorkerThread = true;
        Runnable waiter = new Runnable() {
                public void run() {
                    synchronized (this) {
                        notifyAll();
                        mFlushingWorkerThread = false;
                    }
                }
            };

        synchronized(waiter) {
            runOnWorkerThread(waiter);
            if (mLoaderTask != null) {
                synchronized(mLoaderTask) {
                    mLoaderTask.notify();
                }
            }
            boolean success = false;
            while (!success) {
                try {
                    waiter.wait();
                    success = true;
                } catch (InterruptedException e) {
                }
            }
        }
    }

    /**
     * Move an item in the DB to a new <container, screen, cellX, cellY>
     */
    static void moveItemInDatabase(Context context, final ItemInfo item, final long container,
            final long screenId, final int cellX, final int cellY) {
        item.container = container;
        item.cellX = cellX;
        item.cellY = cellY;

        // We store hotseat items in canonical form which is this orientation invariant position
        // in the hotseat
        if (context instanceof Launcher && screenId < 0 &&
                container == LauncherSettings.Favorites.CONTAINER_HOTSEAT) {
            item.screenId = ((Launcher) context).getHotseat().getOrderInHotseat(cellX, cellY);
        } else {
            item.screenId = screenId;
        }

        final ContentValues values = new ContentValues();
        values.put(LauncherSettings.Favorites.CONTAINER, item.container);
        item.updateValuesWithCoordinates(values, item.cellX, item.cellY);
        values.put(LauncherSettings.Favorites.SCREEN, item.screenId);

        updateItemInDatabaseHelper(context, values, item, "moveItemInDatabase");
    }

    /**
     * Move items in the DB to a new <container, screen, cellX, cellY>. We assume that the
     * cellX, cellY have already been updated on the ItemInfos.
     */
    static void moveItemsInDatabase(Context context, final ArrayList<ItemInfo> items,
            final long container, final int screen) {

        ArrayList<ContentValues> contentValues = new ArrayList<ContentValues>();
        int count = items.size();

        for (int i = 0; i < count; i++) {
            ItemInfo item = items.get(i);
            item.container = container;

            // We store hotseat items in canonical form which is this orientation invariant position
            // in the hotseat
            if (context instanceof Launcher && screen < 0 &&
                    container == LauncherSettings.Favorites.CONTAINER_HOTSEAT) {
                item.screenId = ((Launcher) context).getHotseat().getOrderInHotseat(item.cellX,
                        item.cellY);
            } else {
                item.screenId = screen;
            }

            final ContentValues values = new ContentValues();
            values.put(LauncherSettings.Favorites.CONTAINER, item.container);
            item.updateValuesWithCoordinates(values, item.cellX, item.cellY);
            values.put(LauncherSettings.Favorites.SCREEN, item.screenId);

            contentValues.add(values);
        }
        updateItemsInDatabaseHelper(context, contentValues, items, "moveItemInDatabase");
    }

    /**
     * Move and/or resize item in the DB to a new <container, screen, cellX, cellY, spanX, spanY>
     */
    static void modifyItemInDatabase(Context context, final ItemInfo item, final long container,
            final long screenId, final int cellX, final int cellY, final int spanX, final int spanY) {
        item.container = container;
        item.cellX = cellX;
        item.cellY = cellY;
        item.spanX = spanX;
        item.spanY = spanY;

        // We store hotseat items in canonical form which is this orientation invariant position
        // in the hotseat
        if (context instanceof Launcher && screenId < 0 &&
                container == LauncherSettings.Favorites.CONTAINER_HOTSEAT) {
            item.screenId = ((Launcher) context).getHotseat().getOrderInHotseat(cellX, cellY);
        } else {
            item.screenId = screenId;
        }

        final ContentValues values = new ContentValues();
        values.put(LauncherSettings.Favorites.CONTAINER, item.container);
        item.updateValuesWithCoordinates(values, item.cellX, item.cellY);
        values.put(LauncherSettings.Favorites.SPANX, item.spanX);
        values.put(LauncherSettings.Favorites.SPANY, item.spanY);
        values.put(LauncherSettings.Favorites.SCREEN, item.screenId);

        updateItemInDatabaseHelper(context, values, item, "modifyItemInDatabase");
    }

    /**
     * Update an item to the database in a specified container.
     */
    static void updateItemInDatabase(Context context, final ItemInfo item) {
        final ContentValues values = new ContentValues();
        item.onAddToDatabase(values);
        item.updateValuesWithCoordinates(values, item.cellX, item.cellY);
        updateItemInDatabaseHelper(context, values, item, "updateItemInDatabase");
    }

    /**
     * Returns true if the shortcuts already exists in the database.
     * we identify a shortcut by its title and intent.
     */
    static boolean shortcutExists(Context context, String title, Intent intent) {
        final ContentResolver cr = context.getContentResolver();
        Cursor c = cr.query(LauncherSettings.Favorites.CONTENT_URI,
            new String[] { "title", "intent" }, "title=? and intent=?",
            new String[] { title, intent.toUri(0) }, null);
        boolean result = false;
        try {
            result = c.moveToFirst();
        } finally {
            c.close();
        }
        return result;
    }

    /**
     * Returns an ItemInfo array containing all the items in the LauncherModel.
     * The ItemInfo.id is not set through this function.
     */
    static ArrayList<ItemInfo> getItemsInLocalCoordinates(Context context) {
        ArrayList<ItemInfo> items = new ArrayList<ItemInfo>();
        final ContentResolver cr = context.getContentResolver();
        Cursor c = cr.query(LauncherSettings.Favorites.CONTENT_URI, new String[] {
                LauncherSettings.Favorites.ITEM_TYPE, LauncherSettings.Favorites.CONTAINER,
                LauncherSettings.Favorites.SCREEN, LauncherSettings.Favorites.CELLX, LauncherSettings.Favorites.CELLY,
                LauncherSettings.Favorites.SPANX, LauncherSettings.Favorites.SPANY }, null, null, null);

        final int itemTypeIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.ITEM_TYPE);
        final int containerIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.CONTAINER);
        final int screenIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.SCREEN);
        final int cellXIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.CELLX);
        final int cellYIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.CELLY);
        final int spanXIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.SPANX);
        final int spanYIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.SPANY);

        try {
            while (c.moveToNext()) {
                ItemInfo item = new ItemInfo();
                item.readCoordinates(c, cellXIndex, cellYIndex);
                item.spanX = Math.max(1, c.getInt(spanXIndex));
                item.spanY = Math.max(1, c.getInt(spanYIndex));
                item.container = c.getInt(containerIndex);
                item.itemType = c.getInt(itemTypeIndex);
                item.screenId = c.getInt(screenIndex);

                items.add(item);
            }
        } catch (Exception e) {
            items.clear();
        } finally {
            c.close();
        }

        return items;
    }

    /**
     * Find a folder in the db, creating the FolderInfo if necessary, and adding it to folderList.
     */
    FolderInfo getFolderById(Context context, HashMap<Long,FolderInfo> folderList, long id) {
        final ContentResolver cr = context.getContentResolver();
        Cursor c = cr.query(LauncherSettings.Favorites.CONTENT_URI, null,
                "_id=? and (itemType=? or itemType=?)",
                new String[] { String.valueOf(id),
                        String.valueOf(LauncherSettings.Favorites.ITEM_TYPE_FOLDER)}, null);

        try {
            if (c.moveToFirst()) {
                final int itemTypeIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.ITEM_TYPE);
                final int titleIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.TITLE);
                final int containerIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.CONTAINER);
                final int screenIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.SCREEN);
                final int cellXIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.CELLX);
                final int cellYIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.CELLY);

                FolderInfo folderInfo = null;
                switch (c.getInt(itemTypeIndex)) {
                    case LauncherSettings.Favorites.ITEM_TYPE_FOLDER:
                        folderInfo = findOrMakeFolder(folderList, id);
                        break;
                }

                folderInfo.title = c.getString(titleIndex);
                folderInfo.id = id;
                folderInfo.container = c.getInt(containerIndex);
                folderInfo.screenId = c.getInt(screenIndex);
                folderInfo.readCoordinates(c, cellXIndex, cellYIndex);

                return folderInfo;
            }
        } finally {
            c.close();
        }

        return null;
    }

    /**
     * Add an item to the database in a specified container. Sets the container, screen, cellX and
     * cellY fields of the item. Also assigns an ID to the item.
     */
    static void addItemToDatabase(Context context, final ItemInfo item, final long container,
            final long screenId, final int cellX, final int cellY, final boolean notify) {
        item.container = container;
        item.cellX = cellX;
        item.cellY = cellY;
        // We store hotseat items in canonical form which is this orientation invariant position
        // in the hotseat
        if (context instanceof Launcher && screenId < 0 &&
                container == LauncherSettings.Favorites.CONTAINER_HOTSEAT) {
            item.screenId = ((Launcher) context).getHotseat().getOrderInHotseat(cellX, cellY);
        } else {
            item.screenId = screenId;
        }

        final ContentValues values = new ContentValues();
        final ContentResolver cr = context.getContentResolver();
        item.onAddToDatabase(values);

        item.id = LauncherAppState.getLauncherProvider().generateNewItemId();
        values.put(LauncherSettings.Favorites._ID, item.id);
        item.updateValuesWithCoordinates(values, item.cellX, item.cellY);

        Runnable r = new Runnable() {
            public void run() {
                cr.insert(notify ? LauncherSettings.Favorites.CONTENT_URI :
                        LauncherSettings.Favorites.CONTENT_URI_NO_NOTIFICATION, values);

                // Lock on mBgLock *after* the db operation
                synchronized (sBgLock) {
                    checkItemInfoLocked(item.id, item, null);
                    sBgItemsIdMap.put(item.id, item);
                    switch (item.itemType) {
                        case LauncherSettings.Favorites.ITEM_TYPE_FOLDER:
                            sBgFolders.put(item.id, (FolderInfo) item);
                            // Fall through
                        case LauncherSettings.Favorites.ITEM_TYPE_APPLICATION:
                        case LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT:
                            if (item.container == LauncherSettings.Favorites.CONTAINER_DESKTOP ||
                                    item.container == LauncherSettings.Favorites.CONTAINER_HOTSEAT) {
                                sBgWorkspaceItems.add(item);
                            } else {
                                if (!sBgFolders.containsKey(item.container)) {
                                    // Adding an item to a folder that doesn't exist.
                                    String msg = "adding item: " + item + " to a folder that " +
                                            " doesn't exist";
                                    Log.e(TAG, msg);
                                }
                            }
                            break;
                        case LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET:
                            sBgAppWidgets.add((LauncherAppWidgetInfo) item);
                            break;
                    }
                }

                Launcher modelLauncher = Launcher.getLauncher();
                if (modelLauncher != null) {
                    modelLauncher.triggerAppData();
                }
            }
        };
        runOnWorkerThread(r);
    }

    /**
     * Creates a new unique child id, for a given cell span across all layouts.
     */
    static int getCellLayoutChildId(
            long container, long screen, int localCellX, int localCellY, int spanX, int spanY) {
        return CellChildId.of(container == LauncherSettings.Favorites.CONTAINER_DESKTOP, screen,
                localCellX, localCellY);
    }

    /**
     * Removes the specified item from the database
     * @param context
     * @param item
     */
    static void deleteItemFromDatabase(Context context, final ItemInfo item) {
        final ContentResolver cr = context.getContentResolver();
        final Uri uriToDelete = LauncherSettings.Favorites.getContentUri(item.id, false);

        Runnable r = new Runnable() {
            public void run() {
                cr.delete(uriToDelete, null, null);
                if (item instanceof ShortcutInfo) ShortcutEditor.removeStyle(context,item.id);
                if (item instanceof FolderInfo) DrawerFolderCopy.forget(context, item.id);

                // Lock on mBgLock *after* the db operation
                synchronized (sBgLock) {
                    switch (item.itemType) {
                        case LauncherSettings.Favorites.ITEM_TYPE_FOLDER:
                            sBgFolders.remove(item.id);
                            for (ItemInfo info: sBgItemsIdMap.values()) {
                                if (info.container == item.id) {
                                    // We are deleting a folder which still contains items that
                                    // think they are contained by that folder.
                                    String msg = "deleting a folder (" + item + ") which still " +
                                            "contains items (" + info + ")";
                                    Log.e(TAG, msg);
                                }
                            }
                            sBgWorkspaceItems.remove(item);
                            break;
                        case LauncherSettings.Favorites.ITEM_TYPE_APPLICATION:
                        case LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT:
                            sBgWorkspaceItems.remove(item);
                            break;
                        case LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET:
                            sBgAppWidgets.remove((LauncherAppWidgetInfo) item);
                            break;
                    }
                    sBgItemsIdMap.remove(item.id);
                    sBgDbIconCache.remove(item);
                }
                requestStripAfterDelete(item.container, "item");
            }
        };
        runOnWorkerThread(r);
    }

    /**
     * Asks the workspace to strip its empty screens once the model has dropped an item that was on
     * the desktop. The strip plan is computed on this worker after this runnable (the queue is
     * FIFO), so it sees the deletion. The strip that onDropCompleted() triggers comes before it:
     * DeleteDropTarget deletes only after the trash animation, 250-600 ms after the drop, so that
     * plan still counts the deleted widget and leaves its page in place until the next reload.
     * Debouncing in triggerStripEmptyScreens() merges the redundant calls.
     */
    private static void requestStripAfterDelete(long container, final String what) {
        if (container != LauncherSettings.Favorites.CONTAINER_DESKTOP) {
            return;
        }
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            public void run() {
                Launcher launcher = Launcher.getLauncher();
                if (launcher != null && launcher.getWorkspace() != null) {
                    launcher.getWorkspace().triggerStripEmptyScreens("Model, " + what + " deleted", true);
                }
            }
        });
    }

    /**
     * Update the order of the workspace screens in the database. The array list contains
     * a list of screen ids in the order that they should appear.
     */
    void updateWorkspaceScreenOrder(Context context, final ArrayList<Long> screens) {
        final ArrayList<Long> screensCopy = new ArrayList<Long>();
        final ContentResolver cr = context.getContentResolver();
        final Uri uri = LauncherSettings.WorkspaceScreens.CONTENT_URI;

        // Negative screen ids (the user page, the extra empty screen) are not persisted and a screen
        // is listed once. Workspace gives the extra empty screen a real id before it gets here
        // (screenIdForDrop()), so a screen is never saved under an id that is not its own.
        for (Long id : screens) {
            if (id != null && id >= 0 && !screensCopy.contains(id)) {
                screensCopy.add(id);
            }
        }

        Runnable r = new Runnable() {
            @Override
            public void run() {
                // One batch, which LauncherProvider.applyBatch() runs in a single transaction. The
                // old delete followed by bulkInsert left the table empty - every page gone - when
                // the process died in between, e.g. while the launcher was being updated.
                ArrayList<ContentProviderOperation> ops = new ArrayList<ContentProviderOperation>();
                ops.add(ContentProviderOperation.newDelete(uri).build());
                int count = screensCopy.size();
                for (int i = 0; i < count; i++) {
                    ContentValues v = new ContentValues();
                    v.put(LauncherSettings.WorkspaceScreens._ID, screensCopy.get(i));
                    v.put(LauncherSettings.WorkspaceScreens.SCREEN_RANK, i);
                    ops.add(ContentProviderOperation.newInsert(uri).withValues(v).build());
                }
                try {
                    cr.applyBatch(LauncherProvider.AUTHORITY, ops);
                } catch (Exception e) {
                    Log.e(TAG, "updateWorkspaceScreenOrder: screen order not saved", e);
                    return;
                }

                synchronized (sBgLock) {
                    sBgWorkspaceScreens.clear();
                    sBgWorkspaceScreens.addAll(screensCopy);
                    publishScreenSnapshotLocked();
                }
            }
        };
        runOnWorkerThread(r);
    }

    /**
     * Works out, on the worker, which of the screens the workspace shows are empty. The drops, moves
     * and deletes the user made are queued before this on the same worker, so sBgItemsIdMap is
     * up to date; the views are never asked. A plan that changes something goes back to the main
     * thread together with the list it was made for, and Workspace applies it only if its own
     * list still is that one.
     *
     * @param uiOrder the screens of the workspace in order, without the user page
     * @param keep screens that stay even if empty (an item is on its way to them)
     */
    void planScreenStrip(final Callbacks callbacks, final ArrayList<Long> uiOrder,
                         final HashSet<Long> keep, final String source) {
        runOnWorkerThread(new Runnable() {
            @Override
            public void run() {
                final WorkspaceScreenPlan.Result plan;
                synchronized (sBgLock) {
                    SharedPreferences prefs = HomePrefs.of(
                            LauncherApplication.sApp);
                    plan = WorkspaceScreenPlan.plan(new WorkspaceScreenPlan.Input(uiOrder,
                            screensWithContentLocked(), keep, CustomElementPrefs.requestedPages(prefs),
                            CustomElementPrefs.pageRefs(prefs), false, null));
                    publishScreenSnapshotLocked();
                }
                if (!plan.changed()) {
                    return;
                }
                runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        Callbacks cb = mCallbacks != null ? mCallbacks.get() : null;
                        if (cb != null && cb == callbacks) {
                            cb.bindScreenStrip(plan, uiOrder, source);
                        }
                    }
                });
            }
        });
    }

    /**
     * Remove the contents of the specified folder from the database
     */
    static void deleteFolderContentsFromDatabase(Context context, final FolderInfo info) {
        final ContentResolver cr = context.getContentResolver();

        Runnable r = new Runnable() {
            public void run() {
                cr.delete(LauncherSettings.Favorites.getContentUri(info.id, false), null, null);
                // Lock on mBgLock *after* the db operation
                synchronized (sBgLock) {
                    sBgItemsIdMap.remove(info.id);
                    sBgFolders.remove(info.id);
                    sBgDbIconCache.remove(info);
                    sBgWorkspaceItems.remove(info);
                }

                cr.delete(LauncherSettings.Favorites.CONTENT_URI_NO_NOTIFICATION,
                        LauncherSettings.Favorites.CONTAINER + "=" + info.id, null);
                // Lock on mBgLock *after* the db operation
                synchronized (sBgLock) {
                    for (ItemInfo childInfo : info.contents) {
                        sBgItemsIdMap.remove(childInfo.id);
                        sBgDbIconCache.remove(childInfo);
                    }
                }
                DrawerFolderCopy.forget(context, info.id);
                for (ItemInfo child:info.contents) ShortcutEditor.removeStyle(context,child.id);
                requestStripAfterDelete(info.container, "folder");
            }
        };
        runOnWorkerThread(r);
    }

    /**
     * Set this as the current Launcher activity object for the loader.
     */
    public void initialize(Callbacks callbacks) {
        synchronized (mLock) {
            mCallbacks = new WeakReference<Callbacks>(callbacks);
        }
    }

    /**
     * Call from the handler for ACTION_PACKAGE_ADDED, ACTION_PACKAGE_REMOVED and
     * ACTION_PACKAGE_CHANGED.
     */
    @Override
    public void onReceive(Context context, Intent intent) {
        if (DEBUG_LOADERS) Log.d(TAG, "onReceive intent=" + intent);

        final String action = intent.getAction();

        if (Intent.ACTION_PACKAGE_CHANGED.equals(action)
                || Intent.ACTION_PACKAGE_REMOVED.equals(action)
                || Intent.ACTION_PACKAGE_ADDED.equals(action)) {
            final String packageName = intent.getData().getSchemeSpecificPart();
            final boolean replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false);

            int op = PackageUpdatedTask.OP_NONE;

            if (packageName == null || packageName.length() == 0) {
                // they sent us a bad intent
                return;
            }

            if (Intent.ACTION_PACKAGE_CHANGED.equals(action)) {
                op = PackageUpdatedTask.OP_UPDATE;
            } else if (Intent.ACTION_PACKAGE_REMOVED.equals(action)) {
                if (!replacing) {
                    op = PackageUpdatedTask.OP_REMOVE;
                }
                // else, we are replacing the package, so a PACKAGE_ADDED will be sent
                // later, we will update the package at this time
            } else if (Intent.ACTION_PACKAGE_ADDED.equals(action)) {
                if (!replacing) {
                    op = PackageUpdatedTask.OP_ADD;
                } else {
                    op = PackageUpdatedTask.OP_UPDATE;
                }
            }

            if (op != PackageUpdatedTask.OP_NONE) {
                enqueuePackageUpdated(new PackageUpdatedTask(op, new String[] { packageName }));
            } else if (replacing) {
                // Invalidate even between REMOVED and ADDED during replacement.
                mPackageChanges.incrementAndGet();
            }

        } else if (Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE.equals(action)) {
            // First, schedule to add these apps back in.
            String[] packages = intent.getStringArrayExtra(Intent.EXTRA_CHANGED_PACKAGE_LIST);
            enqueuePackageUpdated(new PackageUpdatedTask(PackageUpdatedTask.OP_ADD, packages));
            mWorkspaceLoaded = false;
            // Then, rebind everything.
            startLoaderFromBackground();
        } else if (Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE.equals(action)) {
            String[] packages = intent.getStringArrayExtra(Intent.EXTRA_CHANGED_PACKAGE_LIST);
            enqueuePackageUpdated(new PackageUpdatedTask(
                        PackageUpdatedTask.OP_UNAVAILABLE, packages));
        } else if (Intent.ACTION_LOCALE_CHANGED.equals(action)) {
            // If we have changed locale we need to clear out the labels in all apps/workspace.
            forceReload("locale changed");
        } else if (Intent.ACTION_CONFIGURATION_CHANGED.equals(action)) {
             // Check if configuration change was an mcc/mnc change which would affect app resources
             // and we would need to clear out the labels in all apps/workspace. Same handling as
             // above for ACTION_LOCALE_CHANGED
             Configuration currentConfig = context.getResources().getConfiguration();
             /*if (mPreviousConfigMcc != currentConfig.mcc) {
                   Log.d(TAG, "Reload apps on config change. curr_mcc:"
                       + currentConfig.mcc + " prevmcc:" + mPreviousConfigMcc);
                   forceReload();
             }*/

            int delay = mFirstUse.onConfigurationChange() ? 300000 : 0;
            if (SystemClock.elapsedRealtime() > delay && mPreviousConfigMcc != currentConfig.mcc) {
                Log.d(TAG, "Reload apps on config change. curr_mcc:" + currentConfig.mcc + " prevmcc:" + mPreviousConfigMcc);
                forceReload("mcc changed");
            }
             // Update previousConfig
             mPreviousConfigMcc = currentConfig.mcc;
        } else if (SearchManager.INTENT_GLOBAL_SEARCH_ACTIVITY_CHANGED.equals(action) ||
                   SearchManager.INTENT_ACTION_SEARCHABLES_CHANGED.equals(action)) {
            if (mCallbacks != null) {
                Callbacks callbacks = mCallbacks.get();
                if (callbacks != null) {
                    callbacks.bindSearchablesChanged();
                }
            }
        } else if (Intent.ACTION_SHUTDOWN.equals(action)) {
            isBeingShutDown = true;
        }
    }

    public void forceReload(String reason) {
        resetLoadedState(true, true, reason);

        // Do this here because if the launcher activity is running it will be restarted.
        // If it's not running startLoaderFromBackground will merely tell it that it needs
        // to reload.
        startLoaderFromBackground();
    }

    public void resetLoadedState(boolean resetAllAppsLoaded, boolean resetWorkspaceLoaded, String reason) {
        synchronized (mLock) {
            // Stop any existing loaders first, so they don't set mAllAppsLoaded or
            // mWorkspaceLoaded to true later
            stopLoaderLocked(reason);
            if (resetAllAppsLoaded) mAllAppsLoaded = false;
            if (resetWorkspaceLoaded) mWorkspaceLoaded = false;
        }
    }

    /**
     * When the launcher is in the background, it's possible for it to miss paired
     * configuration changes.  So whenever we trigger the loader from the background
     * tell the launcher that it needs to re-run the loader when it comes back instead
     * of doing it now.
     */
    public void startLoaderFromBackground() {
        boolean runLoader = false;
        if (mCallbacks != null) {
            Callbacks callbacks = mCallbacks.get();
            if (callbacks != null) {
                // Only actually run the loader if they're not paused.
                if (!callbacks.setLoadOnResume()) {
                    runLoader = true;
                }
            }
        }
        if (runLoader) {
            startLoader(false, -1, "background request");
        }
    }

    // If there is already a loader task running, tell it to stop.
    // returns true if isLaunching() was true on the old task
    private boolean stopLoaderLocked(String reason) {
        boolean isLaunching = false;
        LoaderTask oldTask = mLoaderTask;
        if (oldTask != null) {
            if (oldTask.isLaunching()) {
                isLaunching = true;
            }
            oldTask.stopLocked(reason);
        }
        return isLaunching;
    }

    public void startLoader(boolean isLaunching, int synchronousBindPage) {
        startLoader(isLaunching, synchronousBindPage, "unspecified");
    }

    /** @param reason why the load is started, for the log (R1: every load says why it started and why it stopped) */
    public void startLoader(boolean isLaunching, int synchronousBindPage, String reason) {
        synchronized (mLock) {
            if (DEBUG_LOADERS) {
                Log.d(TAG, "startLoader isLaunching=" + isLaunching);
            }

            // Clear any deferred bind-runnables from the synchronized load process
            // We must do this before any loading/binding is scheduled below.
            mDeferredBindRunnables.clear();

            // Don't bother to start the thread if we know it's not going to do anything
            if (mCallbacks != null && mCallbacks.get() != null) {
                // If there is already one running, tell it to stop.
                // also, don't downgrade isLaunching if we're already running
                isLaunching = isLaunching || stopLoaderLocked("replaced by a load started for " + reason);
                mLoaderTask = new LoaderTask(mApp.getContext(), isLaunching, reason);
                if (synchronousBindPage > -1 && mAllAppsLoaded && mWorkspaceLoaded) {
                    mLoaderTask.runBindSynchronousPage(synchronousBindPage);
                } else {
                    sWorkerThread.setPriority(Thread.NORM_PRIORITY);
                    sWorker.post(mLoaderTask);
                }
            }
        }
    }

    void bindRemainingSynchronousPages() {
        // Post the remaining side pages to be loaded
        if (!mDeferredBindRunnables.isEmpty()) {
            for (final Runnable r : mDeferredBindRunnables) {
                mHandler.post(r, MAIN_THREAD_BINDING_RUNNABLE);
            }
            mDeferredBindRunnables.clear();
        }
    }

    public void stopLoader(String reason) {
        synchronized (mLock) {
            if (mLoaderTask != null) {
                mLoaderTask.stopLocked(reason);
            }
        }
    }

    /**
     * What the model knows of the load, for the launcher to judge a silent one by (WorkspaceLoadWatch). Read under
     * the lock, no I/O. After a load is gone the numbers are those of the last one.
     */
    public WorkspaceLoadWatch.Snapshot loadSnapshot() {
        synchronized (mLock) {
            LoaderTask task = mLoaderTask;
            return new WorkspaceLoadWatch.Snapshot(task != null ? task.mId : sLastLoadId, task != null,
                    task != null && task.mStopped, mIsLoaderTaskRunning, mWorkspaceLoaded, mAllAppsLoaded,
                    mHandler.size(), task != null ? task.mBindStartedMs : sLastBindStartedMs);
        }
    }

    private static int sLoadIdSeq = 0;
    private static int sLastLoadId = 0;
    private static long sLastBindStartedMs = 0L;

    /** Loads the workspace screens db into a map of Rank -> ScreenId */
    public static TreeMap<Integer, Long> loadWorkspaceScreensDb(Context context) {
        final ContentResolver contentResolver = context.getContentResolver();
        final Uri screensUri = LauncherSettings.WorkspaceScreens.CONTENT_URI;
        final Cursor sc = contentResolver.query(screensUri, null, null, null, null);
        TreeMap<Integer, Long> orderedScreens = new TreeMap<Integer, Long>();

        try {
            final int idIndex = sc.getColumnIndexOrThrow(
                    LauncherSettings.WorkspaceScreens._ID);
            final int rankIndex = sc.getColumnIndexOrThrow(
                    LauncherSettings.WorkspaceScreens.SCREEN_RANK);
            while (sc.moveToNext()) {
                try {
                    long screenId = sc.getLong(idIndex);
                    int rank = sc.getInt(rankIndex);
                    orderedScreens.put(rank, screenId);
                } catch (Exception e) {
                    Launcher.addDumpLog(TAG, "Desktop items loading interrupted - invalid screens: " + e, true);
                }
            }
        } finally {
            sc.close();
        }
        return orderedScreens;
    }

    /** The screens table as it is stored: the screens by rank and whether the table is in order. */
    static final class ScreenTable {
        final ArrayList<Long> order = new ArrayList<Long>();
        /** Every id once, no negative ids and the ranks are exactly 0..n-1. */
        boolean canonical = true;
    }

    /**
     * Reads the screens table, repairing what loadWorkspaceScreensDb() cannot: rows with the same
     * rank (two screens that were saved with the ranks of different writers) and the same id twice.
     * The table has no key, so both can be in it. When it is not canonical the loader writes it again.
     */
    static ScreenTable readWorkspaceScreens(Context context) {
        final ScreenTable table = new ScreenTable();
        final ArrayList<long[]> rows = new ArrayList<long[]>();
        final Cursor sc = context.getContentResolver().query(
                LauncherSettings.WorkspaceScreens.CONTENT_URI, null, null, null, null);
        if (sc == null) {
            return table;
        }
        try {
            final int idIndex = sc.getColumnIndexOrThrow(LauncherSettings.WorkspaceScreens._ID);
            final int rankIndex = sc.getColumnIndexOrThrow(
                    LauncherSettings.WorkspaceScreens.SCREEN_RANK);
            while (sc.moveToNext()) {
                rows.add(new long[] {sc.getInt(rankIndex), sc.getLong(idIndex)});
            }
        } finally {
            sc.close();
        }
        // The sort is stable, so rows with one rank keep the order they are stored in.
        Collections.sort(rows, new Comparator<long[]>() {
            @Override
            public int compare(long[] a, long[] b) {
                return Long.compare(a[0], b[0]);
            }
        });
        HashSet<Long> seen = new HashSet<Long>();
        for (int i = 0; i < rows.size(); i++) {
            long rank = rows.get(i)[0];
            long id = rows.get(i)[1];
            if (rank != i || id < 0 || !seen.add(id)) {
                table.canonical = false;
            }
            if (id >= 0 && !table.order.contains(id)) {
                table.order.add(id);
            }
        }
        return table;
    }

    public boolean isAllAppsLoaded() {
        return mAllAppsLoaded;
    }

    public static WorkspaceScreenPlan.Snapshot getScreenSnapshot() {
        return sScreenSnapshot;
    }

    /**
     * Screens that hold something: an icon, a folder or a widget placed on the desktop, and the
     * screens kept for an item that is not shown. Items the loader does not bind (outside the grid,
     * overlapping, rejected) are not in the map, so they do not keep a screen, as before. Caller
     * holds sBgLock.
     */
    static HashSet<Long> screensWithContentLocked() {
        HashSet<Long> screens = new HashSet<Long>();
        for (ItemInfo item : sBgItemsIdMap.values()) {
            if (item.container == LauncherSettings.Favorites.CONTAINER_DESKTOP && item.screenId >= 0) {
                screens.add(item.screenId);
            }
        }
        screens.addAll(sBgRetainedScreens);
        return screens;
    }

    /** The cells an item of the desktop occupies, in the page's own coordinates. */
    static final class DesktopCell {
        final long screenId;
        final int x;
        final int y;
        final int spanX;
        final int spanY;

        DesktopCell(long screenId, int x, int y, int spanX, int spanY) {
            this.screenId = screenId;
            this.x = x;
            this.y = y;
            this.spanX = spanX;
            this.spanY = spanY;
        }
    }

    /**
     * A copy of the cells that the icons, folders and widgets on the desktop occupy, from the
     * model's memory: no query, so the main thread may ask. Only meaningful once the model has
     * loaded (getScreenSnapshot().isReady()).
     */
    static ArrayList<DesktopCell> desktopItemCells() {
        ArrayList<DesktopCell> cells = new ArrayList<DesktopCell>();
        synchronized (sBgLock) {
            for (ItemInfo item : sBgItemsIdMap.values()) {
                if (item.container == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                    cells.add(new DesktopCell(item.screenId, item.cellX, item.cellY,
                            Math.max(1, item.spanX) + HalfGrid.x(item.halfCell),
                            Math.max(1, item.spanY) + HalfGrid.y(item.halfCell)));
                }
            }
        }
        return cells;
    }

    /** Makes the screens, the ones with content and the elements' screens readable off the lock. */
    static void publishScreenSnapshotLocked() {
        sScreenSnapshot = new WorkspaceScreenPlan.Snapshot(sBgWorkspaceScreens,
                screensWithContentLocked(), sBgCustomElementScreens);
    }

    boolean isLoadingWorkspace() {
        synchronized (mLock) {
            if (mLoaderTask != null) {
                return mLoaderTask.isLoadingWorkspace();
            }
        }
        return false;
    }

    /**
     * Runnable for the thread that loads the contents of the launcher:
     *   - workspace icons
     *   - widgets
     *   - all apps icons
     */
    private class LoaderTask implements Runnable {
        private final DrawerDelivery mDrawer = new DrawerDelivery();
        private Context mContext;
        private boolean mIsLaunching;
        private boolean mIsLoadingAndBindingWorkspace;
        private volatile boolean mStopped;
        private volatile boolean mLoadAndBindStepFinished;
        private boolean mWaitingForStartFrame;
        private volatile boolean mStartFrameSeen;
        private final int mId = ++sLoadIdSeq;
        /** The steps of this load's workspace, for its "workspace loaded" line (LoadTimes). */
        private LoadTimes mWorkspaceTimes;
        private WorkspaceIcons mWorkspaceIcons;
        private final IdentityHashMap<LauncherAppWidgetInfo, InitialProvider> mInitialProviders =
                new IdentityHashMap<>();
        /** How long this load waited for the main thread to settle before the app list, ms; -1 before. */
        private long mIdleWaitMs = -1L;
        private int mWorkspaceLauncherCount;
        private WorkspacePackages.DrawerActivities mDrawerActivities;
        private String mDrawerQueryReason;
        private WorkspacePackages.Enabled mBarPackages;
        private long mInstallQueryMs;
        private FutureTask<WorkspacePackages.DrawerInstalls> mEarlyInstalls;
        private long mItemBindMs;
        private long mLastItemEnd;
        private long mItemGapMs;
        private long mLongestItemGapMs;
        private int mBatchesBeforeLongestGap;
        private int mItemBatches;
        // A boot-time burst can overwrite logcat before the recorder gets CPU.
        // Keep bounded per-gap detail. The sums above include every batch.
        private final long[] mFirstGaps = BuildConfig.DEBUG ? new long[3] : null;
        private final long[] mFirstBatchCpu = BuildConfig.DEBUG ? new long[4] : null;
        private long mFirstBatchAt;
        private long mBatchCpuMs;
        private final String mStartReason;
        private long mStartedMs;
        private volatile long mBindStartedMs;
        private int mDroppedSteps;
        private String mDropReason;
        private boolean mDroppedLogged;

        private HashMap<Object, CharSequence> mLabelCache;

        LoaderTask(Context context, boolean isLaunching, String startReason) {
            mContext = context;
            mIsLaunching = isLaunching;
            mStartReason = startReason;
            sLastLoadId = mId;
            mLabelCache = new HashMap<Object, CharSequence>();
        }

        boolean isLaunching() {
            return mIsLaunching;
        }

        boolean isLoadingWorkspace() {
            return mIsLoadingAndBindingWorkspace;
        }

        /** Returns whether this is an upgrade path */
        private boolean loadAndBindWorkspace() {
            mIsLoadingAndBindingWorkspace = true;

            // Load the workspace
            if (DEBUG_LOADERS) {
                Log.d(TAG, "loadAndBindWorkspace mWorkspaceLoaded=" + mWorkspaceLoaded);
            }

            boolean isUpgradePath = false;
            if (!mWorkspaceLoaded) {
                final long loadStart = SystemClock.uptimeMillis();
                boolean coldHome = mIsLaunching && !LauncherApplication.isFytDevice();
                if (coldHome) mIconCache.readingWorkspace(true);
                try {
                    isUpgradePath = loadWorkspace();
                } finally {
                    if (coldHome) mIconCache.readingWorkspace(false);
                }
                synchronized (LoaderTask.this) {
                    if (mStopped) {
                        Log.i(TAG, "Loader " + mId + " was stopped while loading the workspace");
                        return isUpgradePath;
                    }
                    mWorkspaceLoaded = true;
                }
                int widgets;
                int items;
                synchronized (sBgLock) {
                    widgets = sBgAppWidgets.size();
                    items = sBgWorkspaceItems.size();
                }
                LoadTimes steps = mWorkspaceTimes;
                long loaded = SystemClock.uptimeMillis();
                String summary = steps == null ? "" : " (" + steps.summary() + ")";
                Log.i(TAG, "Loader " + mId + " workspace loaded: " + items + " items, " + widgets
                        + " widgets in " + (loaded - loadStart) + " ms" + summary);
                if (BuildConfig.DEBUG && mIsLaunching) {
                    LogcatWorker.noteStartup("Workspace data", "loader=" + mId + " loadedAt=" + loaded
                            + " readMs=" + (loaded - loadStart) + " items=" + items + " widgets=" + widgets
                            + summary + (coldHome ? " iconPlan=workspace-tail-v1" : ""));
                }
            }

            // Bind the workspace
            bindWorkspace(-1, isUpgradePath);
            return isUpgradePath;
        }

        private synchronized void allowAppListLoad() {
            mLoadAndBindStepFinished = true;
            notifyAll();
        }

        private void waitForWorkspace(long workspaceWaitTime) {
            synchronized (LoaderTask.this) {
                if (!mWaitingForStartFrame) mHandler.postIdle(this::allowAppListLoad);

                boolean timedOut = false;
                while (!mStopped && !mLoadAndBindStepFinished && !mFlushingWorkerThread) {
                    long remaining = MAX_IDLE_WAIT_MS - (SystemClock.uptimeMillis() - workspaceWaitTime);
                    if (remaining <= 0) {
                        timedOut = true;
                        break;
                    }
                    try {
                        // Just in case mFlushingWorkerThread changes but we aren't woken up,
                        // wait no longer than 1sec at a time
                        this.wait(Math.min(remaining, 1000L));
                    } catch (InterruptedException ex) {
                        // Ignore
                    }
                }

                if (timedOut) {
                    Log.w(TAG, "waitForWorkspace: main thread still busy after "
                            + (SystemClock.uptimeMillis() - workspaceWaitTime)
                            + "ms, loading all apps anyway");
                }
                if (DEBUG_LOADERS) {
                    Log.d(TAG, "waited "
                            + (SystemClock.uptimeMillis()-workspaceWaitTime)
                            + "ms for previous step to finish binding");
                }
            }
        }

        void runBindSynchronousPage(int synchronousBindPage) {
            if (synchronousBindPage < 0) {
                // Ensure that we have a valid page index to load synchronously
                throw new RuntimeException("Should not call runBindSynchronousPage() without " +
                        "valid page index");
            }
            if (!mAllAppsLoaded || !mWorkspaceLoaded) {
                // Ensure that we don't try and bind a specified page when the pages have not been
                // loaded already (we should load everything asynchronously in that case)
                throw new RuntimeException("Expecting AllApps and Workspace to be loaded");
            }
            synchronized (mLock) {
                if (mIsLoaderTaskRunning) {
                    // Ensure that we are never running the background loading at this point since
                    // we also touch the background collections
                    throw new RuntimeException("Error! Background loading is already running");
                }
            }

            // XXX: Throw an exception if we are already loading (since we touch the worker thread
            //      data structures, we can't allow any other thread to touch that data, but because
            //      this call is synchronous, we can get away with not locking).

            // The LauncherModel is static in the LauncherAppState and mHandler may have queued
            // operations from the previous activity.  We need to ensure that all queued operations
            // are executed before any synchronous binding work is done.
            mHandler.flush();

            // Divide the set of loaded items into those that we are binding synchronously, and
            // everything else that is to be bound normally (asynchronously).
            bindWorkspace(synchronousBindPage, false);
            // XXX: For now, continue posting the binding of AllApps as there are other issues that
            //      arise from that.
            onlyBindAllApps();
        }

        public void run() {
            boolean isUpgrade = false;

            mStartedMs = SystemClock.uptimeMillis();
            Log.i(TAG, "Loader " + mId + " started (" + mStartReason + ")");
            synchronized (mLock) {
                mIsLoaderTaskRunning = true;
            }
            // Optimize for end-user experience: if the Launcher is up and // running with the
            // All Apps interface in the foreground, load All Apps first. Otherwise, load the
            // workspace first (default).
            keep_running: {
                // Elevate priority when Home launches for the first time to avoid
                // starving at boot time. Staring at a blank home is not cool.
                synchronized (mLock) {
                    if (DEBUG_LOADERS) Log.d(TAG, "Setting thread priority to " +
                            (mIsLaunching ? "DEFAULT" : "BACKGROUND"));
                    android.os.Process.setThreadPriority(mIsLaunching
                            ? Process.THREAD_PRIORITY_DEFAULT : Process.THREAD_PRIORITY_BACKGROUND);
                }
                if (DEBUG_LOADERS) Log.d(TAG, "step 1: loading workspace");
                isUpgrade = loadAndBindWorkspace();

                if (mStopped) {
                    break keep_running;
                }

                // The first page is queued. Use the loader's frame wait for the large package
                // query without holding a lock that could delay the main thread. The activity
                // list, cache updates and rendering still wait for the first page's frame.
                final long frameWaitStart = SystemClock.uptimeMillis();
                if (mEarlyInstalls == null && mWaitingForStartFrame && !mAllAppsLoaded
                        && mWorkspaceLauncherCount >= BULK_INSTALL_MIN_ACTIVITIES) {
                    // No read-ahead worker for this cursor. Use the frame wait as before.
                    mEarlyInstalls = installQuery(mContext.getPackageManager());
                    mEarlyInstalls.run();
                    mInstallQueryMs = SystemClock.uptimeMillis() - frameWaitStart;
                }

                // Keep the original deadline, including any time spent on the query.
                synchronized (mLock) {
                    if (mIsLaunching) {
                        if (DEBUG_LOADERS) Log.d(TAG, "Setting thread priority to BACKGROUND");
                        android.os.Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                    }
                }
                final long idleWaitStart = SystemClock.uptimeMillis();
                waitForWorkspace(frameWaitStart);
                mIdleWaitMs = SystemClock.uptimeMillis() - idleWaitStart;

                // Back to DEFAULT before step 2.
                //
                // The demotion above was written for a wait that really did wait for the
                // main thread to go quiet, so whatever ran afterwards had the CPU to itself. With
                // the timeout it now returns while the launcher is still building its panes, and
                // step 2 runs alongside them -- at nice +10, and on ROMs that also move background
                // threads to the little cores. Building 63 icons took 1.7 s on an idle device and
                // 6.8 s here. Nothing is on screen until this finishes, which is the situation the
                // original "staring at a blank home is not cool" comment was about.
                synchronized (mLock) {
                    if (mIsLaunching) {
                        if (DEBUG_LOADERS) Log.d(TAG, "Setting thread priority to DEFAULT for step 2");
                        android.os.Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT);
                    }
                }

                if (mStopped) break keep_running;
                // second step
                if (DEBUG_LOADERS) Log.d(TAG, "step 2: loading all apps");
                if (LauncherApplication.isFytDevice()) {
                    FytStartupConfig.awaitFilters();
                    if (mStopped) break keep_running;
                }
                loadAndBindAllApps();

                // Restore the default thread priority after we are done loading items
                synchronized (mLock) {
                    android.os.Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT);
                }
            }

            // Update the saved icons if necessary
            if (DEBUG_LOADERS) Log.d(TAG, "Comparing loaded icons to database icons");
            synchronized (sBgLock) {
                for (Object key : sBgDbIconCache.keySet()) {
                    updateSavedIcon(mContext, (ShortcutInfo) key, sBgDbIconCache.get(key));
                }
                sBgDbIconCache.clear();
            }

            if (AppsCustomizePagedView.DISABLE_ALL_APPS) {
                // Ensure that all the applications that are in the system are
                // represented on the home screen.
                if (!UPGRADE_USE_MORE_APPS_FOLDER || !isUpgrade) {
                    verifyApplications();
                }
            }

            // Clear out this reference, otherwise we end up holding it until all of the
            // callback runnables are done.
            mContext = null;
            mEarlyInstalls = null;
            mDrawerActivities = null;
            mWorkspaceIcons = null;

            synchronized (mLock) {
                // If we are still the last one to be scheduled, remove ourselves.
                if (mLoaderTask == this) {
                    mLoaderTask = null;
                }
                mIsLoaderTaskRunning = false;
            }
        }

        public void stopLocked(String reason) {
            synchronized (LoaderTask.this) {
                if (!mStopped) {
                    Log.i(TAG, "Loader " + mId + " stopped by " + reason);
                }
                mStopped = true;
                this.notify();
            }
        }

        /** Counted for the one line that says how many bind steps this load lost (see logDropped()). */
        private void noteDropped(String why) {
            mDroppedSteps++;
            mDropReason = why;
        }

        private void logDropped() {
            if (mDroppedSteps > 0 && !mDroppedLogged) {
                mDroppedLogged = true;
                Log.w(TAG, "Loader " + mId + " dropped " + mDroppedSteps + " bind steps (" + mDropReason + ")");
            }
        }

        /**
         * Gets the callbacks object.  If we've been stopped, or if the launcher object
         * has somehow been garbage collected, return null instead.  Pass in the Callbacks
         * object that was around when the deferred message was scheduled, and if there's
         * a new Callbacks object around then also return null.  This will save us from
         * calling onto it with data that will be ignored.
         */
        Callbacks tryGetCallbacks(Callbacks oldCallbacks) {
            synchronized (mLock) {
                if (mStopped) {
                    noteDropped("stopped");
                    return null;
                }

                if (mCallbacks == null) {
                    noteDropped("other launcher");
                    return null;
                }

                final Callbacks callbacks = mCallbacks.get();
                if (callbacks != oldCallbacks) {
                    noteDropped("other launcher");
                    return null;
                }
                if (callbacks == null) {
                    Log.w(TAG, "no mCallbacks");
                    return null;
                }

                return callbacks;
            }
        }

        private void verifyApplications() {
            final Context context = mApp.getContext();

            // Cross reference all the applications in our apps list with items in the workspace
            ArrayList<ItemInfo> tmpInfos;
            ArrayList<ItemInfo> added = new ArrayList<ItemInfo>();
            synchronized (sBgLock) {
                for (AppInfo app : mBgAllAppsList.data) {
                    tmpInfos = getItemInfoForComponentName(app.componentName);
                    if (tmpInfos.isEmpty()) {
                        // We are missing an application icon, so add this to the workspace
                        added.add(app);
                        // This is a rare event, so lets log it
                        Log.e(TAG, "Missing Application on load: " + app);
                    }
                }
            }
            if (!added.isEmpty()) {
                Callbacks cb = mCallbacks != null ? mCallbacks.get() : null;
                addAndBindAddedApps(context, added, cb, null);
            }
        }

        /** The grids of the pages for the load that is running (WorkspaceGrids.signature). */
        private WorkspaceGrid.Signature mGrids;

        /** True when the item does not lie in the grid of its page: such an item is not loaded, and stays in the database. */
        private boolean checkItemDimensions(ItemInfo info) {
            WorkspaceGrid.Cells grid = mGrids != null ? mGrids.of(info.screenId) : gridOf(info.screenId);
            return !grid.holds(info.cellX, info.cellY, Math.max(1, info.spanX) + HalfGrid.x(info.halfCell),
                    Math.max(1, info.spanY) + HalfGrid.y(info.halfCell));
        }

        /**
         * Before the items are read: when the grid of the pages is not the one the items were last
         * arranged for (another number of rows or columns, a bar switched on, off or to another side),
         * every item gets its cell in the new grid, and one that has none there a free one
         * (GridOverflow). Nothing is deleted. The rows are written here, on the loader's thread, and
         * the load that follows reads them; the grid they were arranged for is noted after the rows,
         * so that a stop in between arranges once more rather than leaving items without a cell.
         */
        private void arrangeItemsForGrid(ContentResolver resolver, SharedPreferences prefs, boolean landscape) {
            final String key = WorkspaceGrids.arrangedKey(landscape);
            final String stored = prefs.getString(key, null);
            final WorkspaceGrid.Signature before = WorkspaceGrid.arrangedFor(stored,
                    prefs.getString(WorkspaceGrids.arrangedKey(!landscape), null), landscape, mGrids);
            if (before != null) {
                final ArrayList<GridOverflow.Item> items = new ArrayList<>();
                Cursor c = null;
                try {
                    c = resolver.query(LauncherSettings.Favorites.CONTENT_URI,
                            new String[] {BaseColumns._ID, LauncherSettings.Favorites.SCREEN,
                                    LauncherSettings.Favorites.CELLX, LauncherSettings.Favorites.CELLY,
                                    LauncherSettings.Favorites.SPANX, LauncherSettings.Favorites.SPANY,
                                    LauncherSettings.Favorites.ITEM_TYPE},
                            LauncherSettings.Favorites.CONTAINER + "=?",
                            new String[] {String.valueOf(LauncherSettings.Favorites.CONTAINER_DESKTOP)}, null);
                    if (c == null) {
                        Log.w(TAG, "Grid " + before + " -> " + mGrids + ": the items could not be read, not arranged");
                        return;
                    }
                    while (c.moveToNext()) {
                        // Only a widget has a span of its own; the loader gives everything else one cell
                        boolean widget = c.getInt(6) == LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET;
                        items.add(new GridOverflow.Item(c.getLong(0), c.getLong(1),
                                (int) (2 * c.getDouble(2)), (int) (2 * c.getDouble(3)),
                                2 * (widget ? Math.max(1, c.getInt(4)) : 1),
                                2 * (widget ? Math.max(1, c.getInt(5)) : 1)));
                    }
                } catch (RuntimeException e) {
                    Log.w(TAG, "Grid " + before + " -> " + mGrids + ": the items could not be read, not arranged", e);
                    return;
                } finally {
                    if (c != null) {
                        c.close();
                    }
                }
                final List<GridOverflow.Item> moves = GridOverflow.plan(items, before.inHalfCells(), mGrids.inHalfCells(),
                        readWorkspaceScreens(mContext).order,
                        () -> LauncherAppState.getLauncherProvider().generateNewScreenId());
                for (GridOverflow.Item move : moves) {
                    ContentValues values = new ContentValues();
                    values.put(LauncherSettings.Favorites.SCREEN, move.screen);
                    values.put(LauncherSettings.Favorites.CELLX, move.cellX / 2.0);
                    values.put(LauncherSettings.Favorites.CELLY, move.cellY / 2.0);
                    values.put(LauncherSettings.Favorites.SPANX, move.spanX / 2);
                    values.put(LauncherSettings.Favorites.SPANY, move.spanY / 2);
                    resolver.update(LauncherSettings.Favorites.getContentUri(move.id, false), values, null, null);
                }
                Log.i(TAG, "Grid " + before + " -> " + mGrids + " (" + (landscape ? "landscape" : "portrait")
                        + "): " + items.size() + " items, " + moves.size() + " given a new cell " + moves);
            }
            if (!mGrids.encode().equals(stored)) {
                prefs.edit().putString(key, mGrids.encode()).apply();
            }
        }

        // check & update map of what's occupied; used to discard overlapping/invalid items
        private boolean checkItemPlacement(HashMap<Long, ItemInfo[][]> occupied, ItemInfo item,
                                           AtomicBoolean deleteOnItemOverlap) {
            LauncherAppState app = LauncherAppState.getInstance();
            DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
            // Room for every grid a page or the hotseat can have; which cells an item may have is
            // checkItemDimensions()'s to say
            int countX = Math.max((int) grid.numColumns, WorkspaceGrid.MAX_LONG);
            int countY = Math.max((int) grid.numRows, WorkspaceGrid.MAX_LONG);

            long containerIndex = item.screenId;
            if (item.container == LauncherSettings.Favorites.CONTAINER_HOTSEAT) {
                // Return early if we detect that an item is under the hotseat button
                if (mCallbacks == null ||
                        mCallbacks.get().isAllAppsButtonRank((int) item.screenId)) {
                    deleteOnItemOverlap.set(true);
                    return false;
                }

                if (occupied.containsKey(item.container)) {
                    if (occupied.get(item.container)
                            [(int) item.screenId][0] != null) {
                        Log.e(TAG, "Error loading shortcut into hotseat " + item
                                + " into position (" + item.screenId + ":" + item.cellX + ","
                                + item.cellY + ") occupied by "
                                + occupied.get(item.container)
                                [(int) item.screenId][0]);
                            return false;
                    }
                    occupied.get(item.container)[(int) item.screenId][0] = item;
                    return true;
                } else {
                    ItemInfo[][] items = new ItemInfo[countX + 1][countY + 1];
                    items[(int) item.screenId][0] = item;
                    occupied.put((long) LauncherSettings.Favorites.CONTAINER_HOTSEAT, items);
                    return true;
                }
            } else if (item.container != LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                // Skip further checking if it is not the hotseat or workspace container
                return true;
            }

            // "Allow widgets to overlap": a widget holds no cells, so it is not refused for an icon's and does not refuse
            // the icon under it (LoadPlacement); it stays where it was left
            if (!LoadPlacement.takesCells(item instanceof LauncherAppWidgetInfo,
                    FreeformWidgets.overlapOn(app.getContext()))) {
                return true;
            }

            if (!occupied.containsKey(item.screenId)) {
                ItemInfo[][] items = new ItemInfo[2 * countX + 1][2 * countY + 1];
                occupied.put(item.screenId, items);
            }

            ItemInfo[][] screens = occupied.get(item.screenId);
            android.graphics.Rect bounds = HalfGrid.bounds(item.cellX, item.cellY, item.spanX, item.spanY, item.halfCell);
            // Check if any workspace icons overlap with each other
            for (int x = bounds.left; x < bounds.right; x++) {
                for (int y = bounds.top; y < bounds.bottom; y++) {
                    if (screens[x][y] != null) {
                        Log.e(TAG, "Error loading shortcut " + item
                            + " into cell (" + containerIndex + "-" + item.screenId + ":"
                            + x + "," + y
                            + ") occupied by "
                            + screens[x][y]);
                        return false;
                    }
                }
            }
            for (int x = bounds.left; x < bounds.right; x++) {
                for (int y = bounds.top; y < bounds.bottom; y++) {
                    screens[x][y] = item;
                }
            }

            return true;
        }

        /**
         * Screens that hold items but are missing from the screen table go back in, at the end (the screen plan saves the table):
         * a screen stripped as empty while an item was on its way to it (see
         * Workspace.mScreenAwaitingAdd) left the item on a screen that Workspace recreated in memory
         * only, at every start, and whose id a later new screen could get again. Caller holds sBgLock.
         */
        private void restoreMissingScreens() {
            java.util.TreeSet<Long> missing = new java.util.TreeSet<>();
            for (ItemInfo item : sBgItemsIdMap.values()) {
                if (item.container == LauncherSettings.Favorites.CONTAINER_DESKTOP
                        && item.screenId >= 0 && !sBgWorkspaceScreens.contains(item.screenId)) {
                    missing.add(item.screenId);
                }
            }
            if (missing.isEmpty()) return;
            Log.w(TAG, "screens " + missing + " hold items but were not saved: added");
            sBgWorkspaceScreens.addAll(missing);
        }

        /**
         * A desktop widget whose cells an item loaded before it holds: moved to the free cells
         * nearest to its own on its screen, or to a new screen at the end, rather than left out
         * (it stayed in the database, unseen, with its widget id). Caller holds sBgLock.
         */
        private void placeOverlappingWidget(LauncherAppWidgetInfo widget,
                HashMap<Long, ItemInfo[][]> occupied, int maxCountX, int maxCountY,
                ContentResolver resolver) {
            // The grid of the widget's own page; a new page is one of the pages after the first
            WorkspaceGrid.Cells grid = mGrids.of(widget.screenId);
            int spanX = Math.min(Math.max(1, widget.spanX), grid.countX);
            int spanY = Math.min(Math.max(1, widget.spanY), grid.countY);
            long screenId = widget.screenId;
            int[] cell = nearestVacantArea(occupied.get(screenId), widget.cellX, widget.cellY,
                    spanX, spanY, grid.countX, grid.countY);
            if (cell == null) {
                screenId = LauncherAppState.getLauncherProvider().generateNewScreenId();
                sBgWorkspaceScreens.add(screenId);
                cell = new int[] {0, 0};
                grid = mGrids.of(screenId);
                spanX = Math.min(spanX, grid.countX);
                spanY = Math.min(spanY, grid.countY);
            }
            final int countX = maxCountX;
            final int countY = maxCountY;
            Log.w(TAG, "widget " + widget.appWidgetId + " overlapped another item at "
                    + widget.screenId + ":" + widget.cellX + "," + widget.cellY + ", moved to "
                    + screenId + ":" + cell[0] + "," + cell[1]);
            widget.screenId = screenId;
            widget.halfCell = 0;
            widget.cellX = cell[0];
            widget.cellY = cell[1];
            widget.spanX = spanX;
            widget.spanY = spanY;

            ItemInfo[][] cells = occupied.get(screenId);
            if (cells == null) {
                cells = new ItemInfo[2 * countX + 1][2 * countY + 1];
                occupied.put(screenId, cells);
            }
            for (int x = 2 * cell[0]; x < 2 * (cell[0] + spanX); x++) {
                for (int y = 2 * cell[1]; y < 2 * (cell[1] + spanY); y++) {
                    cells[x][y] = widget;
                }
            }

            ContentValues values = new ContentValues();
            values.put(LauncherSettings.Favorites.SCREEN, screenId);
            values.put(LauncherSettings.Favorites.CELLX, cell[0]);
            values.put(LauncherSettings.Favorites.CELLY, cell[1]);
            values.put(LauncherSettings.Favorites.SPANX, spanX);
            values.put(LauncherSettings.Favorites.SPANY, spanY);
            resolver.update(LauncherSettings.Favorites.getContentUri(widget.id, false),
                    values, null, null);
            sBgItemsIdMap.put(widget.id, widget);
            sBgAppWidgets.add(widget);
        }

        /** The free spanX x spanY area whose corner is nearest to (cellX, cellY); null if none. */
        private static int[] nearestVacantArea(ItemInfo[][] cells, int cellX, int cellY,
                int spanX, int spanY, int countX, int countY) {
            int[] best = null;
            int bestDistance = Integer.MAX_VALUE;
            for (int y = 0; y + spanY <= countY; y++) {
                for (int x = 0; x + spanX <= countX; x++) {
                    boolean free = true;
                    for (int i = 2 * x; i < 2 * (x + spanX) && free && cells != null; i++) {
                        for (int j = 2 * y; j < 2 * (y + spanY); j++) {
                            if (cells[i][j] != null) {
                                free = false;
                                break;
                            }
                        }
                    }
                    int distance = (x - cellX) * (x - cellX) + (y - cellY) * (y - cellY);
                    if (free && distance < bestDistance) {
                        best = new int[] {x, y};
                        bestDistance = distance;
                    }
                }
            }
            return best;
        }

        /** Clears all the sBg data structures */
        private void clearSBgDataStructures() {
            synchronized (sBgLock) {
                sBgWorkspaceItems.clear();
                sBgAppWidgets.clear();
                sBgFolders.clear();
                sBgItemsIdMap.clear();
                sBgDbIconCache.clear();
                sBgWorkspaceScreens.clear();
                sBgCustomElementScreens.clear();
                sBgRetainedScreens.clear();
            }
        }

        /** Returns whether this is an upgradge path */
        private boolean loadWorkspace() {
            final long t = DEBUG_LOADERS ? SystemClock.uptimeMillis() : 0;
            // Where the time goes, in every build: the A55 took up to 7 s here after an unlock (LoadTimes)
            final LoadTimes times = new LoadTimes(SystemClock::uptimeMillis);
            mWorkspaceTimes = times;

            final Context context = mContext;
            final ContentResolver contentResolver = context.getContentResolver();
            final PackageManager manager = context.getPackageManager();
            final AppWidgetManager widgets = AppWidgetManager.getInstance(context);
            final boolean isSafeMode = manager.isSafeMode();

            LauncherAppState app = LauncherAppState.getInstance();
            DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
            // The sizes of the tables of taken cells below, as in checkItemPlacement()
            int countX = Math.max((int) grid.numColumns, WorkspaceGrid.MAX_LONG);
            int countY = Math.max((int) grid.numRows, WorkspaceGrid.MAX_LONG);

            // Make sure the default workspace is loaded, if needed
            LauncherAppState.getLauncherProvider().loadDefaultFavoritesIfNecessary(0);
            times.mark("defaults");

            // The grid of each page for this load, and the items arranged for it if it has changed
            final SharedPreferences gridPrefs = HomePrefs.of(context);
            IconThemes.preload(context, IconTarget.HOME);
            times.mark("themes");
            final boolean landscape = WorkspaceGrids.landscape(LauncherApplication.sApp);
            mGrids = WorkspaceGrids.signature(gridPrefs, landscape);
            try {
                arrangeItemsForGrid(contentResolver, gridPrefs, landscape);
            } catch (RuntimeException e) {
                Log.w(TAG, "The items could not be arranged for the grid " + mGrids, e);
            }
            times.mark("arrange");

            // The pictures of the shortcuts edited in ShortcutEditor are read here, on the loader's thread, so that
            // binding those shortcuts on the main thread finds them in memory and reads no file (StrictMode)
            ShortcutEditor.preload(context);
            times.mark("pictures");

            // Check if we need to do any upgrade-path logic
            boolean loadedOldDb = LauncherAppState.getLauncherProvider().justLoadedOldDb();
            if (loadedOldDb) {
                protectWorkspaceLoadingBroken();
            }

            final WorkspacePackages packages = new WorkspacePackages(manager);
            final boolean preloadPackages = mIsLaunching && !LauncherApplication.isFytDevice();
            if (preloadPackages) {
                int generation = mPackageChanges.get();
                int sequence = !mAllAppsLoaded && !AppsCustomizePagedView.DISABLE_ALL_APPS
                        ? LauncherApplication.sApp.unlockPackageSequence() : -1;
                Configuration config = sequence >= 0 ? new Configuration(context.getResources().getConfiguration()) : null;
                WidgetConfig environment = sequence >= 0 ? widgetConfiguration(context) : null;
                mWorkspaceLauncherCount = packages.preloadLaunchers();
                mDrawerActivities = packages.drawerActivities(generation, sequence, config, environment);
                if (BuildConfig.DEBUG && mDrawerActivities == null) {
                    mDrawerQueryReason = sequence < 0 ? "sequence unavailable"
                            : mWorkspaceLauncherCount < BULK_INSTALL_MIN_ACTIVITIES ? "small list" : "incomplete list";
                }
                mBarPackages = packages.enabledPackages(generation);
                times.mark("launchers");
            }
            long lockStart = times.now();
            synchronized (sBgLock) {
                if (BuildConfig.DEBUG) times.add("queryLock", lockStart);
                clearSBgDataStructures();

                final ArrayList<Long> itemsToRemove = new ArrayList<Long>();
                final Uri contentUri = LauncherSettings.Favorites.CONTENT_URI;
                if (DEBUG_LOADERS) Log.d(TAG, "loading model from " + contentUri);
                long resolverStart = times.now();
                final Cursor c = contentResolver.query(contentUri, null, null, null, null);
                if (BuildConfig.DEBUG) times.add("queryResolver", resolverStart);
                times.mark("query");

                long rowsCpu = preloadPackages ? StartupTiming.cpuMillis() : -1;
                int reusedIntents = 0, parsedIntents = 0;
                long parseMs = 0;
                // +1 for the hotseat (it can be larger than the workspace)
                // Load workspace in reverse order to ensure that latest items are loaded first (and
                // before any earlier duplicates)
                final HashMap<Long, ItemInfo[][]> occupied = new HashMap<Long, ItemInfo[][]>();
                final ArrayList<LauncherAppWidgetInfo> overlappingWidgets = new ArrayList<>();

                try {
                    final int idIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites._ID);
                    final int intentIndex = c.getColumnIndexOrThrow
                            (LauncherSettings.Favorites.INTENT);
                    final int titleIndex = c.getColumnIndexOrThrow
                            (LauncherSettings.Favorites.TITLE);
                    final int iconTypeIndex = c.getColumnIndexOrThrow(
                            LauncherSettings.Favorites.ICON_TYPE);
                    final int iconIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.ICON);
                    final int iconPackageIndex = c.getColumnIndexOrThrow(
                            LauncherSettings.Favorites.ICON_PACKAGE);
                    final int iconResourceIndex = c.getColumnIndexOrThrow(
                            LauncherSettings.Favorites.ICON_RESOURCE);
                    final int containerIndex = c.getColumnIndexOrThrow(
                            LauncherSettings.Favorites.CONTAINER);
                    final int itemTypeIndex = c.getColumnIndexOrThrow(
                            LauncherSettings.Favorites.ITEM_TYPE);
                    final int appWidgetIdIndex = c.getColumnIndexOrThrow(
                            LauncherSettings.Favorites.APPWIDGET_ID);
                    final int appWidgetProviderIndex = c.getColumnIndexOrThrow(
                            LauncherSettings.Favorites.APPWIDGET_PROVIDER);
                    final int screenIndex = c.getColumnIndexOrThrow(
                            LauncherSettings.Favorites.SCREEN);
                    final int cellXIndex = c.getColumnIndexOrThrow
                            (LauncherSettings.Favorites.CELLX);
                    final int cellYIndex = c.getColumnIndexOrThrow
                            (LauncherSettings.Favorites.CELLY);
                    final int spanXIndex = c.getColumnIndexOrThrow
                            (LauncherSettings.Favorites.SPANX);
                    final int spanYIndex = c.getColumnIndexOrThrow(
                            LauncherSettings.Favorites.SPANY);
                    //final int uriIndex = c.getColumnIndexOrThrow(LauncherSettings.Favorites.URI);
                    //final int displayModeIndex = c.getColumnIndexOrThrow(
                    //        LauncherSettings.Favorites.DISPLAY_MODE);

                    ShortcutInfo info;
                    String intentDescription;
                    LauncherAppWidgetInfo appWidgetInfo;
                    int container;
                    long id;
                    Intent intent;

                    long readAheadStart = times.now();
                    if (!mStopped && preloadPackages && c instanceof CrossProcessCursor) {
                        try {
                            packages.preloadInstalls(((CrossProcessCursor) c).getWindow(), itemTypeIndex,
                                    intentIndex, task -> startPackageReadAhead(task, manager),
                                    mIconCache::preferWorkspaceIcons);
                        } catch (RuntimeException e) {
                            Log.w(TAG, "Reading workspace packages on the loader only", e);
                        }
                    }
                    if (BuildConfig.DEBUG) times.add("rowReadAhead", readAheadStart);
                    while (!mStopped && c.moveToNext()) {
                        AtomicBoolean deleteOnItemOverlap = new AtomicBoolean(false);
                        try {
                            int itemType = c.getInt(itemTypeIndex);

                            switch (itemType) {
                            case LauncherSettings.Favorites.ITEM_TYPE_APPLICATION:
                            case LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT:
                                id = c.getLong(idIndex);
                                
                                intentDescription = c.getString(intentIndex);
                                if (intentDescription == null) {
                                    Log.w(TAG, "Skipping item with null intent, id=" + id);
                                    itemsToRemove.add(id);
                                    continue;
                                }
                                
                                String trimmedIntent = intentDescription.trim();
                                if (trimmedIntent.isEmpty()) {
                                    Log.w(TAG, "Skipping item with empty intent, id=" + id);
                                    itemsToRemove.add(id);
                                    continue;
                                }
                                
                                intentDescription = trimmedIntent;

                                try {
                                    // The helper may already have parsed this exact application row.
                                    // Always validate the activity and repair renamed targets below.
                                    intent = preloadPackages && itemType == LauncherSettings.Favorites.ITEM_TYPE_APPLICATION
                                            ? packages.takeIntent(c.getPosition(), trimmedIntent) : null;
                                    if (intent == null) {
                                        long parseStart = BuildConfig.DEBUG && preloadPackages ? times.now() : 0;
                                        intent = Intent.parseUri(trimmedIntent, 0);
                                        if (BuildConfig.DEBUG && preloadPackages) {
                                            parsedIntents++;
                                            parseMs += times.now() - parseStart;
                                        }
                                    } else if (BuildConfig.DEBUG) {
                                        reusedIntents++;
                                    }
                                    ComponentName cn = intent.getComponent();
                                    final long verdictStart = times.now();
                                    WorkspacePackages.Activity activity = cn == null ? null : packages.lookup(cn);
                                    ItemValidity.Result validity = activity == null ? null : activity.verdict(
                                            itemType == LauncherSettings.Favorites.ITEM_TYPE_APPLICATION);
                                    times.add("verdict", verdictStart);
                                    if (validity != null && validity.verdict == ItemValidity.Verdict.MEND) {
                                        // The app renamed its first activity: the icon starts the current one
                                        intent.setComponent(activity.replacement);
                                        ContentValues mended = new ContentValues();
                                        mended.put(LauncherSettings.Favorites.INTENT, intent.toUri(0));
                                        contentResolver.update(LauncherSettings.Favorites.getContentUri(id, false),
                                                mended, null, null);
                                        Log.i(TAG, "Icon " + id + ": " + cn.flattenToShortString() + " - "
                                                + validity.reason + ": " + activity.replacement.flattenToShortString());
                                        cn = activity.replacement;
                                    }
                                    if (validity != null && validity.verdict == ItemValidity.Verdict.HIDE) {
                                        // Kept in the database, just not shown. "Not valid" also
                                        // means "not available right now": a package that is
                                        // disabled for a moment, being updated, or on storage that
                                        // is not mounted yet at boot. Deleting the row lost the
                                        // icon for good; a real uninstall deletes it through
                                        // PackageUpdatedTask (OP_REMOVE).
                                        Launcher.addDumpLog(TAG, "Invalid package kept (not shown): " + cn
                                                + " (" + validity.reason + "; " + hiddenFacts(manager, cn) + ")", true);
                                        if (c.getInt(containerIndex)
                                                == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                                            sBgRetainedScreens.add(c.getLong(screenIndex));
                                        }
                                        continue;
                                    }
                                } catch (URISyntaxException e) {
                                    Launcher.addDumpLog(TAG, "Invalid uri: " + intentDescription, true);
                                    continue;
                                }

                                if (preloadPackages && mWorkspaceIcons == null) {
                                    mWorkspaceIcons = new WorkspaceIcons(times, mPackageChanges.get());
                                }
                                final long infoStart = times.now();
                                if (mWorkspaceIcons != null) mWorkspaceIcons.begin(infoStart);
                                if (itemType == LauncherSettings.Favorites.ITEM_TYPE_APPLICATION) {
                                    info = getShortcutInfo(manager, intent, context, c, iconIndex,
                                            titleIndex, mLabelCache, packages, mWorkspaceIcons);
                                } else {
                                    info = getShortcutInfo(c, context, iconTypeIndex,
                                            iconPackageIndex, iconResourceIndex, iconIndex,
                                            titleIndex, mWorkspaceIcons);

                                    // App shortcuts that used to be automatically added to Launcher
                                    // didn't always have the correct intent flags set, so do that
                                    // here
                                    if (intent.getAction() != null &&
                                        intent.getCategories() != null &&
                                        intent.getAction().equals(Intent.ACTION_MAIN) &&
                                        intent.getCategories().contains(Intent.CATEGORY_LAUNCHER)) {
                                        intent.addFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK |
                                            Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                                    }
                                }
                                times.add("info", infoStart);

                                if (info != null) {
                                    info.id = id;
                                    info.intent = intent;
                                    container = c.getInt(containerIndex);
                                    info.container = container;
                                    info.screenId = c.getInt(screenIndex);
                                    info.readCoordinates(c, cellXIndex, cellYIndex);
                                    info.spanX = 1;
                                    info.spanY = 1;
                                    // Skip loading items that are out of bounds
                                    if (container == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                                        if (checkItemDimensions(info)) {
                                            Launcher.addDumpLog(TAG, "Skipped loading out of bounds shortcut: "
                                                    + info + ", " + mGrids.of(info.screenId), true);
                                            continue;
                                        }
                                    }
                                    // check & update map of what's occupied
                                    deleteOnItemOverlap.set(false);
                                    if (!checkItemPlacement(occupied, info, deleteOnItemOverlap)) {
                                        if (deleteOnItemOverlap.get()) {
                                            itemsToRemove.add(id);
                                        }
                                        break;
                                    }

                                    switch (container) {
                                    case LauncherSettings.Favorites.CONTAINER_DESKTOP:
                                    case LauncherSettings.Favorites.CONTAINER_HOTSEAT:
                                        sBgWorkspaceItems.add(info);
                                        break;
                                    default:
                                        // Item is in a user folder
                                        FolderInfo folderInfo =
                                                findOrMakeFolder(sBgFolders, container);
                                        folderInfo.add(info);
                                        break;
                                    }
                                    sBgItemsIdMap.put(info.id, info);

                                    // now that we've loaded everthing re-save it with the
                                    // icon in case it disappears somehow.
                                    queueIconToBeChecked(sBgDbIconCache, info, c, iconIndex);
                                } else {
                                    throw new RuntimeException("Unexpected null ShortcutInfo");
                                }
                                break;

                            case LauncherSettings.Favorites.ITEM_TYPE_FOLDER:
                                id = c.getLong(idIndex);
                                FolderInfo folderInfo = findOrMakeFolder(sBgFolders, id);

                                folderInfo.title = c.getString(titleIndex);
                                folderInfo.id = id;
                                container = c.getInt(containerIndex);
                                folderInfo.container = container;
                                folderInfo.screenId = c.getInt(screenIndex);
                                folderInfo.readCoordinates(c, cellXIndex, cellYIndex);
                                folderInfo.spanX = 1;
                                folderInfo.spanY = 1;

                                // Skip loading items that are out of bounds
                                if (container == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                                    if (checkItemDimensions(folderInfo)) {
                                        Log.d(TAG, "Skipped loading out of bounds folder");
                                        continue;
                                    }
                                }
                                // check & update map of what's occupied
                                deleteOnItemOverlap.set(false);
                                if (!checkItemPlacement(occupied, folderInfo,
                                        deleteOnItemOverlap)) {
                                    if (deleteOnItemOverlap.get()) {
                                        itemsToRemove.add(id);
                                    }
                                    break;
                                }

                                switch (container) {
                                    case LauncherSettings.Favorites.CONTAINER_DESKTOP:
                                    case LauncherSettings.Favorites.CONTAINER_HOTSEAT:
                                        sBgWorkspaceItems.add(folderInfo);
                                        break;
                                }

                                sBgItemsIdMap.put(folderInfo.id, folderInfo);
                                sBgFolders.put(folderInfo.id, folderInfo);
                                break;

                            case LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET:
                                // Read all Launcher-specific widget details
                                int appWidgetId = c.getInt(appWidgetIdIndex);
                                String savedProvider = c.getString(appWidgetProviderIndex);

                                id = c.getLong(idIndex);

                                final long widgetStart = times.now();
                                final int packagesAtRead = mPackageChanges.get();
                                final int widgetsAtRead = mWidgetChanges.get();
                                final WidgetConfig configAtRead = preloadPackages ? widgetConfiguration(context) : null;
                                final AppWidgetProviderInfo provider =
                                        widgets.getAppWidgetInfo(appWidgetId);
                                times.add("widgets", widgetStart);

                                if (!isSafeMode && (provider == null || provider.provider == null ||
                                        provider.provider.getPackageName() == null)) {
                                    String log = "Deleting widget that isn't installed anymore: id="
                                        + id + " appWidgetId=" + appWidgetId;
                                    Log.e(TAG, log);
                                    Launcher.addDumpLog(TAG, log, false);
                                    itemsToRemove.add(id);
                                } else {
                                    appWidgetInfo = new LauncherAppWidgetInfo(appWidgetId,
                                            provider.provider);
                                    appWidgetInfo.id = id;
                                    appWidgetInfo.screenId = c.getInt(screenIndex);
                                    appWidgetInfo.readCoordinates(c, cellXIndex, cellYIndex);
                                    appWidgetInfo.spanX = c.getInt(spanXIndex);
                                    appWidgetInfo.spanY = c.getInt(spanYIndex);
                                    int[] minSpan = Launcher.getMinSpanForWidget(context, provider);
                                    appWidgetInfo.minSpanX = minSpan[0];
                                    appWidgetInfo.minSpanY = minSpan[1];

                                    container = c.getInt(containerIndex);
                                    if (container != LauncherSettings.Favorites.CONTAINER_DESKTOP &&
                                        container != LauncherSettings.Favorites.CONTAINER_HOTSEAT) {
                                        Log.e(TAG, "Widget found where container != " +
                                            "CONTAINER_DESKTOP nor CONTAINER_HOTSEAT - ignoring!");
                                        continue;
                                    }

                                    appWidgetInfo.container = c.getInt(containerIndex);
                                    // Skip loading items that are out of bounds
                                    if (container == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                                        if (checkItemDimensions(appWidgetInfo)) {
                                            Log.d(TAG, "Skipped loading out of bounds app widget");
                                            continue;
                                        }
                                    }
                                    // check & update map of what's occupied
                                    deleteOnItemOverlap.set(false);
                                    if (!checkItemPlacement(occupied, appWidgetInfo,
                                            deleteOnItemOverlap)) {
                                        if (deleteOnItemOverlap.get()) {
                                            itemsToRemove.add(id);
                                        } else if (container == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                                            // Placed once everything else is, see placeOverlappingWidget()
                                            overlappingWidgets.add(appWidgetInfo);
                                        }
                                        break;
                                    }
                                    String providerName = provider.provider.flattenToString();
                                    if (!providerName.equals(savedProvider)) {
                                        ContentValues values = new ContentValues();
                                        values.put(LauncherSettings.Favorites.APPWIDGET_PROVIDER,
                                                providerName);
                                        String where = BaseColumns._ID + "= ?";
                                        String[] args = {Integer.toString(c.getInt(idIndex))};
                                        contentResolver.update(contentUri, values, where, args);
                                    }
                                    sBgItemsIdMap.put(appWidgetInfo.id, appWidgetInfo);
                                    sBgAppWidgets.add(appWidgetInfo);
                                    if (preloadPackages) {
                                        mInitialProviders.put(appWidgetInfo, new InitialProvider(appWidgetId,
                                                provider, packagesAtRead, widgetsAtRead, configAtRead));
                                    }
                                }
                                break;
                            }
                        } catch (Exception e) {
                            Launcher.addDumpLog(TAG, "Desktop items loading interrupted: " + e, true);
                        }
                    }
                } finally {
                    packages.finishReadAhead();
                    if (c != null) {
                        c.close();
                    }
                }
                times.mark("rows");
                if (rowsCpu >= 0) times.put("rowsCpu", StartupTiming.cpuMillis() - rowsCpu);
                if (BuildConfig.DEBUG && preloadPackages) {
                    times.put("rowIntentsReused", reusedIntents);
                    times.put("rowIntentsParsed", parsedIntents);
                    times.put("rowIntentParseMs", parseMs);
                }
                if (mWorkspaceIcons != null && mWorkspaceIcons.lookupTimes != null) {
                    mWorkspaceIcons.lookupTimes.report(times, "shortcut");
                }

                // Break early if we've stopped loading
                if (mStopped) {
                    clearSBgDataStructures();
                    return false;
                }

                if (itemsToRemove.size() > 0) {
                    ContentProviderClient client = contentResolver.acquireContentProviderClient(
                            LauncherSettings.Favorites.CONTENT_URI);
                    try {
                        if (client == null) {
                            Log.w(TAG, "Could not acquire favorites provider to remove dead items");
                        } else {
                            // Remove dead items
                            for (long id : itemsToRemove) {
                                if (DEBUG_LOADERS) {
                                    Log.d(TAG, "Removed id = " + id);
                                }
                                // Don't notify content observers
                                try {
                                    client.delete(LauncherSettings.Favorites.getContentUri(id, false),
                                            null, null);
                                } catch (RemoteException e) {
                                    Log.w(TAG, "Could not remove id = " + id);
                                }
                            }
                        }
                    } finally {
                        if (client != null) {
                            client.close();
                        }
                    }
                }

                final SharedPreferences prefs = HomePrefs.of(mContext);
                mPrefs = prefs;
                final boolean userLayout = prefs.getBoolean(Keys.USER_LAYOUT, false);
                boolean forceTableWrite = false;
                ScreenTable table = null;
                if (loadedOldDb || isWorkspaceLoadingProtected()) {
                    long maxScreenId = 0;
                    // If we're importing we use the old screen order.
                    for (ItemInfo item: sBgItemsIdMap.values()) {
                        long screenId = item.screenId;
                        if (item.container == LauncherSettings.Favorites.CONTAINER_DESKTOP &&
                                !sBgWorkspaceScreens.contains(screenId)) {
                            sBgWorkspaceScreens.add(screenId);
                            if (screenId > maxScreenId) {
                                maxScreenId = screenId;
                            }
                        }
                    }
                    Collections.sort(sBgWorkspaceScreens);

                    LauncherAppState.getLauncherProvider().updateMaxScreenId(maxScreenId);
                    forceTableWrite = true;

                    // Update the max item id after we load an old db
                    long maxItemId = 0;
                    // If we're importing we use the old screen order.
                    for (ItemInfo item: sBgItemsIdMap.values()) {
                        maxItemId = Math.max(maxItemId, item.id);
                    }
                    LauncherAppState.getLauncherProvider().updateMaxItemId(maxItemId);
                } else {
                    long[] cached = preloadPackages ? WorkspaceScreensPreload.canonicalIds() : null;
                    long readAt = times.now();
                    if (cached == null) {
                        table = readWorkspaceScreens(mContext);
                        times.add("screenQuery", readAt);
                    } else {
                        table = new ScreenTable();
                        for (long id : cached) table.order.add(id);
                        times.add("screenMemory", readAt);
                    }
                    sBgWorkspaceScreens.addAll(table.order);
                    restoreMissingScreens();
                }
                // Placed before the plan: a widget that needed a new screen adds it to the list and
                // the widget is among the items that keep a screen.
                for (LauncherAppWidgetInfo widget : overlappingWidgets) {
                    placeOverlappingWidget(widget, occupied, countX, countY, contentResolver);
                }

                // The one decision about the screens: which exist, in what order and where every
                // custom element lives. With the user layout off nothing is bound to the screens, so
                // nothing in the table or in the preferences is touched.
                final WorkspaceScreenPlan.Result plan;
                if (userLayout) {
                    plan = WorkspaceScreenPlan.plan(new WorkspaceScreenPlan.Input(
                            sBgWorkspaceScreens, screensWithContentLocked(),
                            Collections.<Long>emptySet(), CustomElementPrefs.requestedPages(prefs),
                            CustomElementPrefs.pageRefs(prefs), true,
                            LauncherAppState.getLauncherProvider()::generateNewScreenId));
                } else {
                    plan = WorkspaceScreenPlan.plan(new WorkspaceScreenPlan.Input(
                            sBgWorkspaceScreens, new HashSet<Long>(sBgWorkspaceScreens),
                            Collections.<Long>emptySet(), null, null, false, null));
                }
                final ArrayList<Long> planned = new ArrayList<Long>(plan.order);
                if (userLayout && (forceTableWrite || table == null || !table.canonical
                        || !planned.equals(table.order))) {
                    updateWorkspaceScreenOrder(mContext, planned);
                }
                sBgWorkspaceScreens.clear();
                sBgWorkspaceScreens.addAll(planned);
                sBgCustomElementScreens.clear();
                sBgCustomElementScreens.putAll(plan.elementScreens);
                mScreenPlan = plan;
                publishScreenSnapshotLocked();
                Log.i(TAG, "Screen plan (load): " + plan.describe());
                unsetWorkspaceLoadingProtect();
                times.mark("screens");

                if (DEBUG_LOADERS) {
                    Log.d(TAG, "loaded workspace in " + (SystemClock.uptimeMillis()-t) + "ms");
                    Log.d(TAG, "workspace layout: ");
                    int nScreens = occupied.size();
                    for (int y = 0; y < countY; y++) {
                        String line = "";

                        Iterator<Long> iter = occupied.keySet().iterator();
                        while (iter.hasNext()) {
                            long screenId = iter.next();
                            if (screenId > 0) {
                                line += " | ";
                            }
                            for (int x = 0; x < countX; x++) {
                                int unit = screenId == LauncherSettings.Favorites.CONTAINER_HOTSEAT ? 1 : 2;
                                line += ((occupied.get(screenId)[unit * x][unit * y] != null) ? "#" : ".");
                            }
                        }
                        Log.d(TAG, "[ " + line + " ]");
                    }
                }
            }
            return loadedOldDb;
        }

        /** Filters the set of items who are directly or indirectly (via another container) on the
         * specified screen. */
        private void filterCurrentWorkspaceItems(long currentScreen,
                ArrayList<ItemInfo> allWorkspaceItems,
                ArrayList<ItemInfo> currentScreenItems,
                ArrayList<ItemInfo> otherScreenItems) {
            // Purge any null ItemInfos
            Iterator<ItemInfo> iter = allWorkspaceItems.iterator();
            while (iter.hasNext()) {
                ItemInfo i = iter.next();
                if (i == null) {
                    iter.remove();
                }
            }

            // Order the set of items by their containers first, this allows use to walk through the
            // list sequentially, build up a list of containers that are in the specified screen,
            // as well as all items in those containers.
            Set<Long> itemsOnScreen = new HashSet<Long>();
            Collections.sort(allWorkspaceItems, new Comparator<ItemInfo>() {
                @Override
                public int compare(ItemInfo lhs, ItemInfo rhs) {
                    return (int) (lhs.container - rhs.container);
                }
            });
            for (ItemInfo info : allWorkspaceItems) {
                if (info.container == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                    if (info.screenId == currentScreen) {
                        currentScreenItems.add(info);
                        itemsOnScreen.add(info.id);
                    } else {
                        otherScreenItems.add(info);
                    }
                } else if (info.container == LauncherSettings.Favorites.CONTAINER_HOTSEAT) {
                    currentScreenItems.add(info);
                    itemsOnScreen.add(info.id);
                } else {
                    if (itemsOnScreen.contains(info.container)) {
                        currentScreenItems.add(info);
                        itemsOnScreen.add(info.id);
                    } else {
                        otherScreenItems.add(info);
                    }
                }
            }
        }

        /** Filters the set of widgets which are on the specified screen. */
        private void filterCurrentAppWidgets(long currentScreen,
                ArrayList<LauncherAppWidgetInfo> appWidgets,
                ArrayList<LauncherAppWidgetInfo> currentScreenWidgets,
                ArrayList<LauncherAppWidgetInfo> otherScreenWidgets) {
            for (LauncherAppWidgetInfo widget : appWidgets) {
                if (widget == null) continue;
                if (widget.container == LauncherSettings.Favorites.CONTAINER_DESKTOP &&
                        widget.screenId == currentScreen) {
                    currentScreenWidgets.add(widget);
                } else {
                    otherScreenWidgets.add(widget);
                }
            }
        }

        /** Sorts the set of items by hotseat, workspace (spatially from top to bottom, left to
         * right) */
        private void sortWorkspaceItemsSpatially(ArrayList<ItemInfo> workspaceItems) {
            final LauncherAppState app = LauncherAppState.getInstance();
            final DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
            // XXX: review this
            Collections.sort(workspaceItems, new Comparator<ItemInfo>() {
                @Override
                public int compare(ItemInfo lhs, ItemInfo rhs) {
                    // Only an order: as wide as any grid of a page can be (WorkspaceGrid)
                    int cellCountX = Math.max((int) grid.numColumns, WorkspaceGrid.MAX_LONG);
                    int cellCountY = Math.max((int) grid.numRows, WorkspaceGrid.MAX_LONG);
                    int screenOffset = cellCountX * cellCountY;
                    int containerOffset = screenOffset * (Launcher.SCREEN_COUNT + 1); // +1 hotseat
                    long lr = (lhs.container * containerOffset + lhs.screenId * screenOffset +
                            lhs.cellY * cellCountX + lhs.cellX);
                    long rr = (rhs.container * containerOffset + rhs.screenId * screenOffset +
                            rhs.cellY * cellCountX + rhs.cellX);
                    return (int) (lr - rr);
                }
            });
        }

        private FutureTask<WorkspacePackages.DrawerInstalls> installQuery(PackageManager manager) {
            return new FutureTask<>(() -> mStopped ? null
                    : WorkspacePackages.DrawerInstalls.read(manager, mPackageChanges.get()));
        }

        // On a large cold load, reuse the workspace helper for the drawer once it has
        // checked the shortcuts. Never publish package answers to the icon cache here.
        private void startPackageReadAhead(Runnable shortcuts, PackageManager manager) {
            if (mAllAppsLoaded || mWorkspaceLauncherCount < BULK_INSTALL_MIN_ACTIVITIES) {
                new Thread(shortcuts, "WorkspacePackages").start();
                return;
            }
            FutureTask<WorkspacePackages.DrawerInstalls> query = installQuery(manager);
            new Thread(() -> {
                try {
                    shortcuts.run();
                } finally {
                    query.run();
                }
            }, "WorkspacePackages").start();
            mEarlyInstalls = query;
        }

        private void bindWorkspaceScreens(Callbacks oldCallbacks, WorkspaceScreenPlan.Result plan,
                ArrayList<Long> orderedScreens, boolean pendingShortcuts, boolean hiddenBatches,
                HashMap<Long, FolderInfo> initialFolders, Runnable emptyPageReady) {
            // Removing the old pages requests layout. Rebuild the screen containers in the same
            // main-loop turn so Android cannot lay out an empty workspace between these steps.
            // Items and widgets keep their separate turns and the visible page still gets a frame.
            runOnMainThread(() -> {
                Callbacks callbacks = tryGetCallbacks(oldCallbacks);
                if (callbacks == null) return;
                mBindStartedMs = SystemClock.uptimeMillis();
                sLastBindStartedMs = mBindStartedMs;
                mAfterHomeDrawer = null;
                Log.i(TAG, "Loader " + mId + " bind started");
                callbacks.startBinding();
                if (mBarPackages != null) callbacks.startupBarPackages(mBarPackages, hiddenBatches);
                callbacks.startupShortcuts(pendingShortcuts);
                long cleared = SystemClock.uptimeMillis();
                if (plan != null) {
                    if (tryGetCallbacks(oldCallbacks) == null) return;
                    callbacks.bindScreenPlan(plan);
                }
                if (tryGetCallbacks(oldCallbacks) == null) return;
                long planned = SystemClock.uptimeMillis();
                callbacks.bindScreens(orderedScreens);
                Log.i(TAG, "Loader " + mId + " screen setup (ms): clear " + (cleared - mBindStartedMs)
                        + ", plan " + (planned - cleared) + ", build " + (SystemClock.uptimeMillis() - planned));
                if (emptyPageReady != null && tryGetCallbacks(oldCallbacks) != null) {
                    callbacks.bindFolders(initialFolders);
                    emptyPageReady.run();
                }
            }, MAIN_THREAD_BINDING_RUNNABLE);
        }

        private void bindWorkspaceItems(final Callbacks oldCallbacks,
                final ArrayList<ItemInfo> workspaceItems,
                final ArrayList<LauncherAppWidgetInfo> appWidgets,
                final HashMap<Long, FolderInfo> folders,
                ArrayList<Runnable> deferredBindRunnables) {

            final boolean postOnMainThread = (deferredBindRunnables != null);

            // Capture this before posting. The visible page must precede the drawer
            // even if the worker has timed out by the time the UI takes this callback.
            final boolean offScreen = mWaitingForStartFrame && !postOnMainThread;
            final boolean shareTurn = offScreen && mIsLaunching && !LauncherApplication.isFytDevice();
            int N = workspaceItems.size();
            for (int i = 0; i < N; i += ITEMS_CHUNK) {
                final int start = i;
                final int chunkSize = (i+ITEMS_CHUNK <= N) ? ITEMS_CHUNK : (N-i);
                final boolean lastOffScreen = shareTurn && start > 0 && start + chunkSize == N;
                final DeferredHandler.BatchTiming timing = BuildConfig.DEBUG && shareTurn
                        ? new DeferredHandler.BatchTiming() : null;
                final Runnable r = new Runnable() {
                    @Override
                    public void run() {
                        Callbacks callbacks = tryGetCallbacks(oldCallbacks);
                        if (callbacks != null) {
                            // The first page and FYT keep their normal order. A list
                            // ready after the previous batch has already been delivered.
                            if (offScreen) {
                                mDrawer.deliverBeforeBatch(lastOffScreen,
                                        lastOffScreen && callbacks.isAppsCustomizeVisibleOrOpening());
                                if (tryGetCallbacks(oldCallbacks) == null) return;
                            }
                            long before = SystemClock.uptimeMillis();
                            long previousEnd = mLastItemEnd;
                            if (mLastItemEnd != 0L) {
                                long gap = before - mLastItemEnd;
                                mItemGapMs += gap;
                                if (mFirstGaps != null && mItemBatches > 0 && mItemBatches <= mFirstGaps.length) {
                                    mFirstGaps[mItemBatches - 1] = gap;
                                }
                                if (gap > mLongestItemGapMs) {
                                    mLongestItemGapMs = gap;
                                    mBatchesBeforeLongestGap = mItemBatches;
                                }
                            }
                            mItemBatches++;
                            long batchCpu = StartupTiming.cpuMillis();
                            if (BuildConfig.DEBUG) android.os.Trace.beginSection("Home.bindItems");
                            try {
                                callbacks.bindItems(workspaceItems, start, start + chunkSize, false);
                            } finally {
                                if (BuildConfig.DEBUG) android.os.Trace.endSection();
                            }
                            mLastItemEnd = SystemClock.uptimeMillis();
                            if (BuildConfig.DEBUG) {
                                long cpuMs = StartupTiming.cpuMillis() - batchCpu;
                                mBatchCpuMs += cpuMs;
                                if (mItemBatches == 1) mFirstBatchAt = before;
                                if (mItemBatches <= mFirstBatchCpu.length) {
                                    mFirstBatchCpu[mItemBatches - 1] = cpuMs;
                                }
                                Log.d(TAG, "Shortcut batch " + mItemBatches + " (" + chunkSize
                                        + " items) " + (mLastItemEnd - before) + " ms (uptime " + mLastItemEnd + ")"
                                        + (timing == null ? "" : timing.summary(previousEnd, before))
                                        + " cpuMs=" + cpuMs);
                            }
                            mItemBindMs += mLastItemEnd - before;
                            if (offScreen) {
                                // Also take a hidden list deferred at the start of the final
                                // batch. Do this before returning, ahead of any widget work.
                                mDrawer.deliverIfReady();
                                if (start + chunkSize == workspaceItems.size()) {
                                    callbacks.startupShortcuts(false);
                                }
                            }
                        }
                    }
                };
                if (postOnMainThread) {
                    deferredBindRunnables.add(r);
                } else if (shareTurn) {
                    boolean plain = true;
                    for (int j = start; j < start + chunkSize; j++) {
                        ItemInfo item = workspaceItems.get(j);
                        if (!(item instanceof ShortcutInfo) || item.screenId < 0
                                || item.container != LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                            plain = false;
                            break;
                        }
                    }
                    runOnMainThread(new DeferredHandler.ShortcutBatch(this, plain, r, timing), MAIN_THREAD_BINDING_RUNNABLE);
                } else {
                    runOnMainThread(r, MAIN_THREAD_BINDING_RUNNABLE);
                }
            }

            // Bind the folders
            if (folders != null) {
                final Runnable r = new Runnable() {
                    public void run() {
                        Callbacks callbacks = tryGetCallbacks(oldCallbacks);
                        if (callbacks != null) {
                            callbacks.bindFolders(folders);
                        }
                    }
                };
                if (postOnMainThread) {
                    deferredBindRunnables.add(r);
                } else {
                    runOnMainThread(r, MAIN_THREAD_BINDING_RUNNABLE);
                }
            }

            N = appWidgets.size();
            for (int i = 0; i < N; i++) {
                final LauncherAppWidgetInfo widget = appWidgets.get(i);
                final InitialProvider initial = mInitialProviders.remove(widget);
                final Runnable r = new Runnable() {
                    public void run() {
                        Callbacks callbacks = tryGetCallbacks(oldCallbacks);
                        if (callbacks != null) {
                            if (offScreen) mDrawer.deliverIfReady();
                            long startedAt = StartupTiming.begin("Home.bindWidget");
                            long cpu = StartupTiming.cpuMillis();
                            try {
                                callbacks.bindAppWidget(widget, initial);
                            } finally {
                                StartupTiming.end("Home.bindWidget", startedAt, cpu);
                            }
                        }
                    }
                };
                if (postOnMainThread) {
                    deferredBindRunnables.add(r);
                } else {
                    runOnMainThread(r, MAIN_THREAD_BINDING_RUNNABLE);
                }
            }
        }

        /**
         * Binds all loaded data to actual views on the main thread.
         */
        private void bindWorkspace(int synchronizeBindPage, final boolean isUpgradePath) {
            final long t = SystemClock.uptimeMillis();
            Runnable r;

            // Don't use these two variables in any of the callback runnables.
            // Otherwise we hold a reference to them.
            final Callbacks oldCallbacks = mCallbacks.get();
            if (oldCallbacks == null) {
                // This launcher has exited and nobody bothered to tell us.  Just bail.
                Log.w(TAG, "LoaderTask running with no launcher");
                return;
            }

            final boolean isLoadingSynchronously = (synchronizeBindPage > -1);
            // Load all the items that are on the current page first (and in the process, unbind
            // all the existing workspace items before we call startBinding() below.
            unbindWorkspaceItemsOnMainThread();
            ArrayList<ItemInfo> workspaceItems = new ArrayList<ItemInfo>();
            ArrayList<LauncherAppWidgetInfo> appWidgets =
                    new ArrayList<LauncherAppWidgetInfo>();
            HashMap<Long, FolderInfo> folders = new HashMap<Long, FolderInfo>();
            ArrayList<Long> orderedScreenIds = new ArrayList<Long>();
            synchronized (sBgLock) {
                mPrefs = HomePrefs.of(LauncherApplication.sApp);
                boolean userLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
                if (userLayout) {
                    appWidgets.addAll(sBgAppWidgets);
                    folders.putAll(sBgFolders);
                    // A child can precede a missing or rejected folder row in the database.
                    folders.keySet().retainAll(sBgItemsIdMap.keySet());
                    workspaceItems.addAll(sBgWorkspaceItems);
                    orderedScreenIds.addAll(sBgWorkspaceScreens);
                }
            }

            ArrayList<ItemInfo> currentWorkspaceItems = new ArrayList<ItemInfo>();
            ArrayList<ItemInfo> otherWorkspaceItems = new ArrayList<ItemInfo>();
            ArrayList<LauncherAppWidgetInfo> currentAppWidgets =
                    new ArrayList<LauncherAppWidgetInfo>();
            ArrayList<LauncherAppWidgetInfo> otherAppWidgets =
                    new ArrayList<LauncherAppWidgetInfo>();
            final WorkspaceScreenPlan.Result screenPlan = mScreenPlan;
            // createUserPage selects the stored page when the screens are built. At a cold start
            // getCurrentWorkspaceScreen() still describes the empty workspace.
            final long currentScreen = isLoadingSynchronously
                    ? WorkspaceScreenPlan.screenAt(orderedScreenIds, synchronizeBindPage)
                    : WorkspaceScreenPlan.startScreen(orderedScreenIds, mPrefs.getString(Keys.START_PAGE, "1"),
                            screenPlan != null ? screenPlan.prefChanges : Collections.emptyList());

            // Separate the items that are on the current screen, and all the other remaining items
            filterCurrentWorkspaceItems(currentScreen, workspaceItems, currentWorkspaceItems,
                    otherWorkspaceItems);
            filterCurrentAppWidgets(currentScreen, appWidgets, currentAppWidgets,
                    otherAppWidgets);
            sortWorkspaceItemsSpatially(currentWorkspaceItems);
            sortWorkspaceItemsSpatially(otherWorkspaceItems);

            boolean pendingShortcuts = !isLoadingSynchronously && mIsLaunching
                    && !otherWorkspaceItems.isEmpty() && !LauncherApplication.isFytDevice();
            boolean yieldAfterPage = !isLoadingSynchronously && mIsLaunching
                    && (!otherWorkspaceItems.isEmpty() || !otherAppWidgets.isEmpty());
            Runnable pageReady = () -> {
                if (tryGetCallbacks(oldCallbacks) == null) return;
                long bound = SystemClock.uptimeMillis();
                Log.i(TAG, "Loader " + mId + " start screen " + currentScreen + " bound in "
                        + (bound - t) + " ms, drawing before the other pages (uptime " + bound + ")");
                mHandler.yieldToFrame(() -> mStartFrameSeen = true);
            };
            // A page consisting solely of custom elements has no item callbacks. Arm its
            // frame during screen setup instead of waiting two more turns after layout.
            boolean emptyStart = yieldAfterPage && currentWorkspaceItems.isEmpty()
                    && currentAppWidgets.isEmpty() && !LauncherApplication.isFytDevice();
            bindWorkspaceScreens(oldCallbacks, screenPlan, orderedScreenIds, pendingShortcuts,
                    emptyStart && currentScreen == WorkspaceScreenPlan.USER_PAGE_ID
                            && otherWorkspaceItems.size() > ITEMS_CHUNK,
                    folders, emptyStart ? pageReady : null);

            // Register all folders exactly once. Their views still follow the owning page.
            if (!emptyStart) {
                bindWorkspaceItems(oldCallbacks, currentWorkspaceItems, currentAppWidgets, folders, null);
            }
            if (isLoadingSynchronously) {
                r = new Runnable() {
                    public void run() {
                        Callbacks callbacks = tryGetCallbacks(oldCallbacks);
                        if (callbacks != null) {
                            callbacks.onPageBoundSynchronously(synchronizeBindPage);
                        }
                    }
                };
                runOnMainThread(r, MAIN_THREAD_BINDING_RUNNABLE);
            }

            // A warm synchronous bind resumes from Workspace.onDraw. On a cold start yield one
            // frame in the same queue so the other pages cannot run ahead of the visible one.
            if (isLoadingSynchronously) {
                mDeferredBindRunnables.clear();
            } else if (yieldAfterPage) {
                if (!emptyStart) runOnMainThread(pageReady, MAIN_THREAD_BINDING_RUNNABLE);
                // Keep the worker behind traversal even for an empty start page.
                mWaitingForStartFrame = true;
                mHandler.post(() -> {
                    allowAppListLoad();
                    Callbacks home = tryGetCallbacks(oldCallbacks);
                    if (home != null && mStartFrameSeen) home.startupPageDrawn();
                    if (BuildConfig.DEBUG) Log.d(TAG, "Loader " + mId
                            + " start page frame wait ended (uptime " + SystemClock.uptimeMillis() + ")");
                }, MAIN_THREAD_BINDING_RUNNABLE);
            }
            bindWorkspaceItems(oldCallbacks, otherWorkspaceItems, otherAppWidgets, null,
                    isLoadingSynchronously ? mDeferredBindRunnables : null);

            // Tell the workspace that we're done binding items
            r = new Runnable() {
                public void run() {
                    Callbacks callbacks = tryGetCallbacks(oldCallbacks);
                    if (callbacks != null) {
                        // Also covers a workspace without off-screen widgets.
                        mDrawer.deliverIfReady();
                        if (mWaitingForStartFrame && !LauncherApplication.isFytDevice()) mAfterHomeDrawer = mDrawer;
                        callbacks.finishBindingItems(isUpgradePath);
                        mDrawer.deliverIfReady();
                        long finished = SystemClock.uptimeMillis();
                        Log.i(TAG, "Loader " + mId + " bind finished in " + (finished - t)
                                + " ms (uptime " + finished + "), items " + mItemBindMs
                                + " ms, between item batches " + mItemGapMs + " ms"
                                + (mLongestItemGapMs == 0 ? "" : ", longest " + mLongestItemGapMs
                                        + " ms after batch " + mBatchesBeforeLongestGap));
                        if (BuildConfig.DEBUG && mWaitingForStartFrame) {
                            LogcatWorker.noteStartup("Workspace bind", "loader=" + mId + " finishedAt=" + finished
                                    + " batches=" + mItemBatches + " lastBatchAt=" + mLastItemEnd
                                    + " workMs=" + mItemBindMs + " workCpuMs=" + mBatchCpuMs
                                    + " firstBatchAt=" + mFirstBatchAt + " firstBatchCpuMs="
                                    + java.util.Arrays.toString(java.util.Arrays.copyOf(mFirstBatchCpu,
                                            Math.min(mFirstBatchCpu.length, mItemBatches)))
                                    + " gapsMs=" + mItemGapMs + " firstGapsMs="
                                    + java.util.Arrays.toString(java.util.Arrays.copyOf(mFirstGaps,
                                            Math.min(mFirstGaps.length, Math.max(0, mItemBatches - 1)))));
                        }
                    } else {
                        logDropped();
                    }

                    // If we're profiling, ensure this is the last thing in the queue.
                    if (DEBUG_LOADERS) {
                        Log.d(TAG, "bound workspace in "
                            + (SystemClock.uptimeMillis()-t) + "ms");
                    }

                    mIsLoadingAndBindingWorkspace = false;
                }
            };
            if (isLoadingSynchronously) {
                mDeferredBindRunnables.add(r);
            } else {
                runOnMainThread(r, MAIN_THREAD_BINDING_RUNNABLE);
            }
        }

        private void loadAndBindAllApps() {
            if (DEBUG_LOADERS) {
                Log.d(TAG, "loadAndBindAllApps mAllAppsLoaded=" + mAllAppsLoaded);
            }
            if (!mAllAppsLoaded) {
                loadAllApps();
                synchronized (LoaderTask.this) {
                    if (mStopped) {
                        return;
                    }
                    mAllAppsLoaded = true;
                }
            } else {
                onlyBindAllApps();
            }
        }

        private void onlyBindAllApps() {
            final Callbacks oldCallbacks = mCallbacks.get();
            if (oldCallbacks == null) {
                // This launcher has exited and nobody bothered to tell us.  Just bail.
                Log.w(TAG, "LoaderTask running with no launcher (onlyBindAllApps)");
                return;
            }

            // shallow copy
            @SuppressWarnings("unchecked")
            final ArrayList<AppInfo> list
                    = (ArrayList<AppInfo>) mBgAllAppsList.data.clone();
            Runnable r = () -> {
                final long t = SystemClock.uptimeMillis();
                final Callbacks callbacks = tryGetCallbacks(oldCallbacks);
                if (callbacks != null) {
                    callbacks.bindAllApplications(list, false);
                    if (BuildConfig.DEBUG && mIsLaunching) {
                        LogcatWorker.noteStartup("Drawer bind", "loader=" + mId + " cached=true apps=" + list.size()
                                + " startAt=" + t + " boundAt=" + SystemClock.uptimeMillis());
                    }
                    callbacks.finishBindingApplications();
                }
                if (DEBUG_LOADERS) {
                    Log.d(TAG, "bound all " + list.size() + " apps from cache in "
                            + (SystemClock.uptimeMillis()-t) + "ms");
                }
            };
            boolean isRunningOnMainThread = !(sWorkerThread.getThreadId() == Process.myTid());
            if (isRunningOnMainThread) {
                r.run();
            } else {
                mHandler.post(r);
            }
        }

        private void loadAllApps() {
            final long loadTime = DEBUG_LOADERS ? SystemClock.uptimeMillis() : 0;
            // Where the time goes, in every build: the A55's app list came 14 s after an unlock (LoadTimes)
            final long listStart = SystemClock.uptimeMillis();
            final LoadTimes times = new LoadTimes(SystemClock::uptimeMillis);
            if (mInstallQueryMs > 0) times.put("packagesAhead", mInstallQueryMs);
            if (mIdleWaitMs >= 0L) {
                times.put(mWaitingForStartFrame ? "startFrameWait" : "idleWait", mIdleWaitMs);
            }

            final Callbacks oldCallbacks = mCallbacks.get();
            if (oldCallbacks == null) {
                // This launcher has exited and nobody bothered to tell us.  Just bail.
                Log.w(TAG, "LoaderTask running with no launcher (loadAllApps)");
                return;
            }

            IconThemes.preload(mContext, IconTarget.DRAWER);
            times.mark("themes");
            final PackageManager packageManager = mContext.getPackageManager();
            final Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
            mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

            // Clear the list of apps
            mBgAllAppsList.clear();
            mIconCache.beginLoad();

            // Query for the set of apps
            final long qiaTime = DEBUG_LOADERS ? SystemClock.uptimeMillis() : 0;
            WorkspacePackages.DrawerActivities previous = mDrawerActivities;
            mDrawerActivities = null;
            Configuration checked = previous == null ? null
                    : new Configuration(mContext.getResources().getConfiguration());
            String miss = previous == null ? mDrawerQueryReason : previous.miss(packageManager,
                    mPackageChanges.get(), checked, widgetConfiguration(mContext));
            // A broadcast or configuration change can arrive during the binder call.
            if (previous != null && miss == null) {
                if (mPackageChanges.get() != previous.generation()) miss = "broadcast during check";
                else if (!checked.equals(mContext.getResources().getConfiguration())
                        || previous.environment() == null || !previous.environment().equals(widgetConfiguration(mContext))) {
                    miss = "configuration during check";
                }
            }
            List<ResolveInfo> apps;
            if (previous == null || miss != null) {
                if (BuildConfig.DEBUG && miss != null) Log.d(TAG, "Drawer activity query: " + miss);
                apps = packageManager.queryIntentActivities(mainIntent, 0);
            } else {
                apps = previous.apps();
                if (BuildConfig.DEBUG) times.put("activitiesReused", apps.size());
                if (BuildConfig.DEBUG && !previous.config().equals(checked)) {
                    Log.d(TAG, "Drawer activities reused after network change");
                }
            }
            times.mark("query");
            if (DEBUG_LOADERS) {
                Log.d(TAG, "queryIntentActivities took "
                        + (SystemClock.uptimeMillis()-qiaTime) + "ms");
                Log.d(TAG, "queryIntentActivities got " + apps.size() + " apps");
            }
            // Fail if we don't have any apps
            if (apps == null || apps.isEmpty()) {
                mIconCache.stopPreloadingIcons();
                return;
            }
            // Avoid enumerating all installed packages on small head units and on later refreshes.
            boolean largeColdList = mIsLaunching && !LauncherApplication.isFytDevice()
                    && apps.size() >= BULK_INSTALL_MIN_ACTIVITIES;
            if (largeColdList) {
                if (mLoadAndBindStepFinished && mStartFrameSeen && !mStopped) {
                    mIconCache.startDrawerReaderBeforeSort();
                }
                Map<String, PackageInfo> installs = null;
                int iconGeneration = IconSet.generation();
                if (mEarlyInstalls != null) {
                    // Only the loader may wait, after the visible page and activity validation.
                    // packagesQuery is the full duration, packagesWait only the unhidden tail.
                    try {
                        WorkspacePackages.DrawerInstalls snapshot = mEarlyInstalls.get();
                        if (snapshot != null) {
                            times.put("packagesQuery", snapshot.durationMs());
                            installs = snapshot.current(mPackageChanges.get());
                            if (installs != null) iconGeneration = snapshot.iconGeneration();
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } catch (ExecutionException e) {
                        Log.w(TAG, "Reading installs with the drawer instead", e);
                    }
                    mEarlyInstalls = null;
                    times.mark("packagesWait");
                }
                if (mStopped) return;
                if (installs == null) installs = AppIconDiskCache.readInstalls(packageManager);
                mIconCache.primeInstallStamps(apps, installs, iconGeneration);
                installs.clear();
                times.mark("packages");
            }
            // Titles still valid on disk go straight into the label cache, so the sort (and
            // IconCache after it) only open the APKs of new or updated apps.
            mIconCache.prefillLabels(apps, mLabelCache);
            times.mark("labels");

            // Sort the applications by name
            final long sortTime = DEBUG_LOADERS ? SystemClock.uptimeMillis() : 0;
            DrawerLabelKeys warmKeys = largeColdList ? mIconCache.takeLabelKeys() : null;
            if (warmKeys != null) Log.d(TAG, "Preloaded drawer sort keys: " + warmKeys.size());
            DrawerLabelKeys sortKeys = largeColdList && warmKeys == null ? new DrawerLabelKeys() : warmKeys;
            Collections.sort(apps, new ShortcutNameComparator(packageManager, mLabelCache, sortKeys));
            times.mark("sort");
            if (DEBUG_LOADERS) {
                Log.d(TAG, "sort took "
                        + (SystemClock.uptimeMillis()-sortTime) + "ms");
            }

            // A short time between unlock and Home can leave most PNGs still compressed.
            // Keep the existing worker on the tail while the loader binds the front.
            // A frame callback precedes traversal. The following handler turn
            // must also have run, even if the worker's own wait timed out.
            AppIconDiskCache.DrawerTail tail = null;
            if (largeColdList) tail = mIconCache.warmDrawerFromEnd(apps,
                    mLoadAndBindStepFinished && mStartFrameSeen && !mStopped);
            else mIconCache.stopPreloadingIcons();
            // The list was just cleared. Avoid scanning every preceding component
            // for each insert. No index survives a reload or a package change.
            Set<ComponentName> inserted = largeColdList ? new HashSet<>(apps.size() * 2) : null;
            int prepared = 0, reused = 0;
            try {
                IconCache.DrawerPass pass = largeColdList ? new IconCache.DrawerPass() : null;
                if (pass != null && mWorkspaceIcons != null
                        && mWorkspaceIcons.matches(mPackageChanges.get(), pass.offsets)) {
                    pass.shortcuts = mWorkspaceIcons;
                }
                int index = 0;
                for (ResolveInfo app : apps) {
                    if (tail != null) tail.advance(index++);
                    AppInfo info = new AppInfo(packageManager, app, mIconCache, mLabelCache, pass);
                    mBgAllAppsList.add(info, inserted);
                    if (pass != null) pass.insert += pass.elapsed();
                }
                if (pass != null) {
                    pass.report(times);
                    prepared = pass.prepared;
                    reused = pass.reused;
                    Log.d(TAG, "Drawer reused " + pass.reused + " rendered shortcut icons, "
                            + "pre-rendered hits on Home " + (mWorkspaceIcons == null ? 0 : mWorkspaceIcons.prepared)
                            + ", in drawer " + pass.prepared);
                }
            } finally {
                if (largeColdList) mIconCache.stopPreloadingIcons();
            }
            // Apps that are gone leave the disk cache as well.
            long retainStart = times.now();
            mIconCache.retainDiskEntries(apps);
            if (largeColdList) times.add("iconRetain", retainStart);
            times.mark("icons");
            final ArrayList<AppInfo> added = mBgAllAppsList.added;
            mBgAllAppsList.added = new ArrayList<>();
            final boolean early = largeColdList && mWaitingForStartFrame
                    && !AppsCustomizePagedView.DISABLE_ALL_APPS;
            if (early) {
                // AppInfo can have a different cached label from ResolveInfo, and equal
                // labels need the component tie-break used by binarySearch on later adds.
                if (sortKeys != null && sortKeys.current()) added.sort(sortKeys::compareApps);
                else added.sort(getAppNameComparator());
                times.mark("drawerOrder");
            }
            final long ready = SystemClock.uptimeMillis();
            final long loadMs = mInstallQueryMs + ready - listStart;
            String summary = times.summary();
            Log.i(TAG, "Loader " + mId + " app list loaded: " + apps.size() + " apps in "
                    + loadMs + " ms (" + summary + ")");
            if (BuildConfig.DEBUG && mIsLaunching) {
                // packagesAhead can overlap the page wait. Preserve both the historical
                // loadMs and the actual uptime of the list pass, without summing substeps.
                LogcatWorker.noteStartup("Drawer list", "loader=" + mId + " startAt=" + listStart
                        + " readyAt=" + ready + " loadMs=" + loadMs + " activities=" + apps.size()
                        + " apps=" + added.size() + " early=" + early
                        + " querySource=" + (previous != null && miss == null ? "workspace" : "system")
                        + (miss == null ? "" : " reason=[" + miss + "]")
                        + (largeColdList ? " prepared=" + prepared + " reused=" + reused
                                + " homePrepared=" + (mWorkspaceIcons == null ? 0 : mWorkspaceIcons.prepared) : "")
                        + " (" + summary + ")");
            }
            // Why icons were rendered and saved again (AppIconDiskCache): about 20 after every A55 start
            String cacheNotes = mIconCache.takeDiskCacheNotes();
            if (!cacheNotes.isEmpty()) {
                Log.i(TAG, "Loader " + mId + " icon disk cache since the last list: " + cacheNotes);
            }

            Runnable bind = () -> {
                Callbacks callbacks = tryGetCallbacks(oldCallbacks);
                if (callbacks == null) return;
                long start = SystemClock.uptimeMillis();
                callbacks.bindAllApplications(added, early);
                long bound = SystemClock.uptimeMillis();
                Log.i(TAG, "Loader " + mId + " drawer wait " + (start - ready)
                        + " ms, bind " + (bound - start) + " ms");
                if (BuildConfig.DEBUG && mIsLaunching) {
                    LogcatWorker.noteStartup("Drawer bind", "loader=" + mId + " cached=false readyAt=" + ready
                            + " startAt=" + start + " boundAt=" + bound + " waitMs=" + (start - ready)
                            + " bindMs=" + (bound - start));
                }
            };
            Runnable finish = () -> {
                if (mAfterHomeDrawer == mDrawer) mAfterHomeDrawer = null;
                Callbacks callbacks = tryGetCallbacks(oldCallbacks);
                if (callbacks != null) callbacks.finishBindingApplications();
            };
            if (early) {
                mDrawer.publish(mHandler, bind, finish);
            } else {
                mHandler.post(() -> {
                    bind.run();
                    finish.run();
                });
            }

            if (DEBUG_LOADERS) {
                Log.d(TAG, "Icons processed in "
                        + (SystemClock.uptimeMillis() - loadTime) + "ms");
            }
        }

        public void dumpState() {
            synchronized (sBgLock) {
                Log.d(TAG, "mLoaderTask.mContext=" + mContext);
                Log.d(TAG, "mLoaderTask.mIsLaunching=" + mIsLaunching);
                Log.d(TAG, "mLoaderTask.mStopped=" + mStopped);
                Log.d(TAG, "mLoaderTask.mLoadAndBindStepFinished=" + mLoadAndBindStepFinished);
                Log.d(TAG, "mItems size=" + sBgWorkspaceItems.size());
            }
        }
    }

    void enqueuePackageUpdated(PackageUpdatedTask task) {
        mPackageChanges.incrementAndGet();
        sWorker.post(task);
    }

    private class PackageUpdatedTask implements Runnable {
        int mOp;
        String[] mPackages;

        public static final int OP_NONE = 0;
        public static final int OP_ADD = 1;
        public static final int OP_UPDATE = 2;
        public static final int OP_REMOVE = 3; // uninstlled
        public static final int OP_UNAVAILABLE = 4; // external media unmounted


        public PackageUpdatedTask(int op, String[] packages) {
            mOp = op;
            mPackages = packages;
        }

        public void run() {
            final Context context = mApp.getContext();

            final ArrayList<String> updatedPcksNeedRemoveAllData = new ArrayList<String>();

            final String[] packages = mPackages;
            final int N = packages.length;
            // Drop old pack resources before posting any icon rebinds, even without a live launcher.
            for (String changed : packages) IconThemes.invalidate(changed);
            switch (mOp) {
                case OP_ADD:
                    for (int i=0; i<N; i++) {
                        if (DEBUG_LOADERS) Log.d(TAG, "mAllAppsList.addPackage " + packages[i]);
                        mBgAllAppsList.addPackage(context, packages[i]);
                    }
                    mWorkspaceLoaded = false;
                    break;
                case OP_UPDATE:
                    for (int i=0; i<N; i++) {
                        if (DEBUG_LOADERS) Log.d(TAG, "mAllAppsList.updatePackage " + packages[i]);
                        if (mBgAllAppsList.updatePackageExt(context, packages[i])) {
                            updatedPcksNeedRemoveAllData.add(packages[i]);
                        }
                        WidgetPreviewLoader.removePackageFromDb(
                                mApp.getWidgetPreviewCacheDb(), packages[i]);
                    }
                    break;
                case OP_REMOVE:
                case OP_UNAVAILABLE:
                    for (int i=0; i<N; i++) {
                        if (DEBUG_LOADERS) Log.d(TAG, "mAllAppsList.removePackage " + packages[i]);
                        mBgAllAppsList.removePackage(packages[i]);
                        WidgetPreviewLoader.removePackageFromDb(
                                mApp.getWidgetPreviewCacheDb(), packages[i]);
                    }
                    break;
            }

            ArrayList<AppInfo> added = null;
            ArrayList<AppInfo> modified = null;
            final ArrayList<AppInfo> removedApps = new ArrayList<AppInfo>();

            if (mBgAllAppsList.added.size() > 0) {
                added = new ArrayList<AppInfo>(mBgAllAppsList.added);
                mBgAllAppsList.added.clear();
            }
            if (mBgAllAppsList.modified.size() > 0) {
                modified = new ArrayList<AppInfo>(mBgAllAppsList.modified);
                mBgAllAppsList.modified.clear();
            }
            if (mBgAllAppsList.removed.size() > 0) {
                removedApps.addAll(mBgAllAppsList.removed);
                mBgAllAppsList.removed.clear();
            }

            final Callbacks callbacks = mCallbacks != null ? mCallbacks.get() : null;
            if (callbacks == null) {
                Log.w(TAG, "Nobody to tell about the new app.  Launcher is probably loading.");
                return;
            }

            if (added != null) {
                // Ensure that we add all the workspace applications to the db
                Callbacks cb = mCallbacks != null ? mCallbacks.get() : null;
                if (!AppsCustomizePagedView.DISABLE_ALL_APPS) {
                    addAndBindAddedApps(context, new ArrayList<ItemInfo>(), cb, added);
                } else {
                    final ArrayList<ItemInfo> addedInfos = new ArrayList<ItemInfo>(added);
                    addAndBindAddedApps(context, addedInfos, cb, added);
                }
            }
            if (modified != null) {
                final ArrayList<AppInfo> modifiedFinal = modified;

                // Update the launcher db to reflect the changes
                for (AppInfo a : modifiedFinal) {
                    ArrayList<ItemInfo> infos =
                            getItemInfoForComponentName(a.componentName);
                    for (ItemInfo i : infos) {
                        if (isShortcutInfoUpdateable(i)) {
                            ShortcutInfo info = (ShortcutInfo) i;
                            info.title = a.title.toString();
                            updateItemInDatabase(context, info);
                        }
                    }
                }

                mHandler.post(new Runnable() {
                    public void run() {
                        Callbacks cb = mCallbacks != null ? mCallbacks.get() : null;
                        if (callbacks == cb && cb != null) {
                            callbacks.bindAppsUpdated(modifiedFinal);
                        }
                    }
                });
            }

            if (!updatedPcksNeedRemoveAllData.isEmpty()) {
                // An update left these packages without a launcher activity. This used to delete
                // EVERY item of the package - icons, shortcuts and widgets - and to take them off
                // the screen as if it had been uninstalled. Only the app icons depend on a launcher
                // activity; they are in removedApps and go through the check below like any other
                // component that went away. Widgets and shortcuts of the package stay.
                Log.d(TAG, "PackageUpdatedTask, no launcher activity left after update: "
                        + updatedPcksNeedRemoveAllData);
                // Remove any queued items from the install queue
                String spKey = LauncherAppState.getSharedPreferencesKey();
                SharedPreferences sp =
                        context.getSharedPreferences(spKey, Context.MODE_PRIVATE);
                InstallShortcutReceiver.removeFromInstallQueue(sp, updatedPcksNeedRemoveAllData);
            }

            // If a package has been removed, or an app has been removed as a result of
            // an update (for example), make the removed callback.
            if (mOp == OP_REMOVE || !removedApps.isEmpty()) {
                final boolean packageRemoved = (mOp == OP_REMOVE);
                final ArrayList<String> removedPackageNames =
                        new ArrayList<String>(Arrays.asList(packages));

                // Update the launcher db to reflect the removal of apps
                if (packageRemoved) {
                    for (String pn : removedPackageNames) {
                        ArrayList<ItemInfo> infos = getItemInfoForPackageName(pn);
                        for (ItemInfo i : infos) {
                            deleteItemFromDatabase(context, i);
                        }
                        // Rows the loader kept without showing them are not in memory.
                        deleteHiddenRowsForPackage(context, pn);
                    }

                    // Remove any queued items from the install queue
                    String spKey = LauncherAppState.getSharedPreferencesKey();
                    SharedPreferences sp =
                            context.getSharedPreferences(spKey, Context.MODE_PRIVATE);
                    InstallShortcutReceiver.removeFromInstallQueue(sp, removedPackageNames);
                } else if (mOp == OP_UNAVAILABLE) {
                    // The storage holding these apps went away (unmounted, or the unit going to
                    // sleep). Their icons are only taken off the screen; the rows stay, and the
                    // reload after EXTERNAL_APPLICATIONS_AVAILABLE shows them again. They used to
                    // be deleted, losing the icon of every app on that storage.
                    Log.d(TAG, "PackageUpdatedTask, apps unavailable, icons kept: "
                            + removedPackageNames);
                } else if (!isBeingShutDown) {
                    // Only a component that is really gone takes its icons with it. One that is
                    // still installed and enabled (between two steps of an update, say) stays.
                    final PackageManager pm = context.getPackageManager();
                    WorkspacePackages updated = new WorkspacePackages(pm);
                    for (AppInfo a : removedApps) {
                        ItemValidity.Verdict verdict = a.componentName == null ? ItemValidity.Verdict.HIDE
                                : updated.lookup(a.componentName).verdict(true).verdict;
                        if (verdict != ItemValidity.Verdict.HIDE) {
                            // Still there, or renamed by the app's update: the next load mends it (ItemValidity)
                            Log.d(TAG, "PackageUpdatedTask, component still valid or renamed, icon kept: "
                                    + a.componentName);
                            continue;
                        }
                        ArrayList<ItemInfo> infos =
                                getItemInfoForComponentName(a.componentName);
                        for (ItemInfo i : infos) {
                            deleteItemFromDatabase(context, i);
                        }
                    }
                }

                mHandler.post(new Runnable() {
                    public void run() {
                        Callbacks cb = mCallbacks != null ? mCallbacks.get() : null;
                        if (callbacks == cb && cb != null) {
                            callbacks.bindComponentsRemoved(removedPackageNames,
                                    removedApps, packageRemoved);
                        }
                    }
                });
            }

            // The picker queries the current state once for package and provider changes alike.
            mHandler.post(new Runnable() {
                @Override
                public void run() {
                    Callbacks cb = mCallbacks != null ? mCallbacks.get() : null;
                    if (callbacks == cb && cb != null) {
                        callbacks.onWidgetListChanged();
                    }
                }
            });

            HomePrefs prefs = HomePrefs.of(context);
            java.util.List<String> changedPackages = java.util.Arrays.asList(packages);
            if (changedPackages.contains(IconTarget.HOME.pack(prefs))
                    || changedPackages.contains(IconTarget.DRAWER.pack(prefs))) {
                mHandler.post(() -> forceReload("icon pack changed"));
            }

            // Write all the logs to disk
            mHandler.post(new Runnable() {
                public void run() {
                    Callbacks cb = mCallbacks != null ? mCallbacks.get() : null;
                    if (callbacks == cb && cb != null) {
                        callbacks.dumpLogsToLocalData();
                    }
                }
            });
        }
    }

    // Returns a list of ResolveInfos/AppWindowInfos in sorted order
    public static ArrayList<Object> getSortedWidgetsAndShortcuts(Context context) {
        PackageManager packageManager = context.getPackageManager();
        final ArrayList<Object> widgetsAndShortcuts = new ArrayList<Object>();
        widgetsAndShortcuts.addAll(AppWidgetManager.getInstance(context).getInstalledProviders());
        Intent shortcutsIntent = new Intent(Intent.ACTION_CREATE_SHORTCUT);
        widgetsAndShortcuts.addAll(packageManager.queryIntentActivities(shortcutsIntent, 0));
        Collections.sort(widgetsAndShortcuts,
            new LauncherModel.WidgetAndShortcutNameComparator(packageManager));
        return widgetsAndShortcuts;
    }

    /**
     * What the system reports for an icon the loader hides, for the log: so that the next log shows why, if an
     * icon the user sees in the list of apps still disappears.
     */
    private static String hiddenFacts(PackageManager pm, ComponentName cn) {
        StringBuilder facts = new StringBuilder();
        String pkg = cn.getPackageName();
        try {
            facts.append("enabled setting ").append(pm.getApplicationEnabledSetting(pkg));
        } catch (RuntimeException e) {
            facts.append("enabled setting unknown");
        }
        try {
            android.content.pm.ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            facts.append(", enabled ").append(ai.enabled)
                    .append(", suspended ").append((ai.flags & android.content.pm.ApplicationInfo.FLAG_SUSPENDED) != 0)
                    .append(", stopped ").append((ai.flags & android.content.pm.ApplicationInfo.FLAG_STOPPED) != 0)
                    .append(", installed ").append((ai.flags & android.content.pm.ApplicationInfo.FLAG_INSTALLED) != 0);
            if (android.os.Build.VERSION.SDK_INT >= 35) {
                facts.append(", archived ").append(ai.isArchived);
            }
        } catch (NameNotFoundException e) {
            facts.append(", no application info");
        }
        facts.append(", resolves ")
                .append(pm.resolveActivity(new Intent(Intent.ACTION_MAIN).setComponent(cn), 0) != null)
                .append(", activities in the list ").append(AllAppsList.findActivitiesForPackage(pm, pkg).size());
        return facts.toString();
    }

    /**
     * This is called from the code that adds shortcuts from the intent receiver.  This
     * doesn't have a Cursor, but
     */
    public ShortcutInfo getShortcutInfo(PackageManager manager, Intent intent, Context context) {
        return getShortcutInfo(manager, intent, context, null, -1, -1, null);
    }

    /**
     * Make an ShortcutInfo object for a shortcut that is an application.
     *
     * If c is not null, then it will be used to fill in missing data like the title and icon.
     */
    public ShortcutInfo getShortcutInfo(PackageManager manager, Intent intent, Context context,
            Cursor c, int iconIndex, int titleIndex, HashMap<Object, CharSequence> labelCache) {
        return getShortcutInfo(manager, intent, context, c, iconIndex, titleIndex, labelCache,
                new WorkspacePackages(manager), null);
    }

    private ShortcutInfo getShortcutInfo(PackageManager manager, Intent intent, Context context,
            Cursor c, int iconIndex, int titleIndex, HashMap<Object, CharSequence> labelCache,
            WorkspacePackages packages, WorkspaceIcons pass) {
        ComponentName componentName = intent.getComponent();
        if (componentName == null) return null;
        // Look up the final component. A repaired shortcut points at a different activity now.
        WorkspacePackages.Activity activity = packages.lookup(componentName);
        if (pass != null) pass.mark("shortcutPackage");
        if (!activity.startable) {
            Log.d(TAG, "Invalid package found in getShortcutInfo: " + componentName);
            return null;
        }
        final ShortcutInfo info = new ShortcutInfo();
        if (activity.info != null) info.initFlagsAndFirstInstallTime(activity.info);
        Bitmap icon = null;
        ResolveInfo resolveInfo = packages.resolve(intent, activity);
        if (pass != null) pass.mark("shortcutResolve");
        if (resolveInfo != null) {
            icon = mIconCache.getIcon(componentName, resolveInfo, labelCache, activity.info, pass);
        }
        // the db
        if (icon == null) {
            if (c != null) {
                icon = getIconFromCursor(c, iconIndex, context);
                if (pass != null) pass.mark("shortcutDb");
            }
        }
        // the fallback icon
        if (icon == null) {
            icon = getFallbackIcon();
            info.usingFallbackIcon = true;
        }
        info.setIcon(icon);

        // from the resource
        if (resolveInfo != null) {
            ComponentName key = LauncherModel.getComponentNameFromResolveInfo(resolveInfo);
            if (labelCache != null && labelCache.containsKey(key)) {
                info.title = labelCache.get(key);
            } else {
                info.title = resolveInfo.activityInfo.loadLabel(manager);
                if (labelCache != null) {
                    labelCache.put(key, info.title);
                }
            }
        }
        // from the db
        if (info.title == null) {
            if (c != null) {
                info.title =  c.getString(titleIndex);
            }
        }
        // fall back to the class name of the activity
        if (info.title == null) {
            info.title = componentName.getClassName();
        }
        if (pass != null) pass.mark("shortcutLabel");
        info.itemType = LauncherSettings.Favorites.ITEM_TYPE_APPLICATION;
        return info;
    }

    static ArrayList<ItemInfo> filterItemInfos(Collection<ItemInfo> infos,
            ItemInfoFilter f) {
        HashSet<ItemInfo> filtered = new HashSet<ItemInfo>();
        for (ItemInfo i : infos) {
            if (i instanceof ShortcutInfo) {
                ShortcutInfo info = (ShortcutInfo) i;
                ComponentName cn = info.intent.getComponent();
                if (cn != null && f.filterItem(null, info, cn)) {
                    filtered.add(info);
                }
            } else if (i instanceof FolderInfo) {
                FolderInfo info = (FolderInfo) i;
                for (ShortcutInfo s : info.contents) {
                    ComponentName cn = s.intent.getComponent();
                    if (cn != null && f.filterItem(info, s, cn)) {
                        filtered.add(s);
                    }
                }
            } else if (i instanceof LauncherAppWidgetInfo) {
                LauncherAppWidgetInfo info = (LauncherAppWidgetInfo) i;
                ComponentName cn = info.providerName;
                if (cn != null && f.filterItem(null, info, cn)) {
                    filtered.add(info);
                }
            }
        }
        return new ArrayList<ItemInfo>(filtered);
    }

    /**
     * Deletes the app and shortcut rows of an uninstalled package that are not loaded in memory:
     * the loader keeps the rows of packages that are not available without showing them. Their
     * intent column holds "...;component=<package>/<class>;...".
     */
    private void deleteHiddenRowsForPackage(Context context, final String packageName) {
        final ContentResolver cr = context.getContentResolver();
        final String pattern = "%;component=" + escapeLikePattern(packageName) + "/%";
        runOnWorkerThread(new Runnable() {
            public void run() {
                try {
                    int deleted = cr.delete(LauncherSettings.Favorites.CONTENT_URI_NO_NOTIFICATION,
                            LauncherSettings.Favorites.ITEM_TYPE + " IN ("
                                    + LauncherSettings.Favorites.ITEM_TYPE_APPLICATION + ","
                                    + LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT + ") AND "
                                    + LauncherSettings.Favorites.INTENT + " LIKE ? ESCAPE '\\'",
                            new String[] { pattern });
                    if (deleted > 0) {
                        Log.d(TAG, "Deleted " + deleted + " hidden rows of uninstalled " + packageName);
                    }
                } catch (Exception e) {
                    Log.w(TAG, "Could not delete hidden rows of " + packageName, e);
                }
            }
        });
    }

    private static String escapeLikePattern(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private ArrayList<ItemInfo> getItemInfoForPackageName(final String pn) {
        ItemInfoFilter filter  = new ItemInfoFilter() {
            @Override
            public boolean filterItem(ItemInfo parent, ItemInfo info, ComponentName cn) {
                return cn.getPackageName().equals(pn);
            }
        };
        return filterItemInfos(sBgItemsIdMap.values(), filter);
    }

    private ArrayList<ItemInfo> getItemInfoForComponentName(final ComponentName cname) {
        ItemInfoFilter filter  = new ItemInfoFilter() {
            @Override
            public boolean filterItem(ItemInfo parent, ItemInfo info, ComponentName cn) {
                return cn.equals(cname);
            }
        };
        return filterItemInfos(sBgItemsIdMap.values(), filter);
    }

    public static boolean isShortcutInfoUpdateable(ItemInfo i) {
        if (i instanceof ShortcutInfo) {
            ShortcutInfo info = (ShortcutInfo) i;
            // We need to check for ACTION_MAIN otherwise getComponent() might
            // return null for some shortcuts (for instance, for shortcuts to
            // web pages.)
            Intent intent = info.intent;
            ComponentName name = intent.getComponent();
            if (info.itemType == LauncherSettings.Favorites.ITEM_TYPE_APPLICATION &&
                    Intent.ACTION_MAIN.equals(intent.getAction()) && name != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Make an ShortcutInfo object for a shortcut that isn't an application.
     */
    private ShortcutInfo getShortcutInfo(Cursor c, Context context,
            int iconTypeIndex, int iconPackageIndex, int iconResourceIndex, int iconIndex,
            int titleIndex, WorkspaceIcons pass) {

        Bitmap icon = null;
        final ShortcutInfo info = new ShortcutInfo();
        info.itemType = LauncherSettings.Favorites.ITEM_TYPE_SHORTCUT;

        // TODO: If there's an explicit component and we can't install that, delete it.

        info.title = c.getString(titleIndex);
        if (pass != null) pass.mark("shortcutLabel");

        int iconType = c.getInt(iconTypeIndex);
        switch (iconType) {
        case LauncherSettings.Favorites.ICON_TYPE_RESOURCE:
            String packageName = c.getString(iconPackageIndex);
            String resourceName = c.getString(iconResourceIndex);
            PackageManager packageManager = context.getPackageManager();
            info.customIcon = false;
            // the resource
            try {
                Resources resources = packageManager.getResourcesForApplication(packageName);
                if (resources != null) {
                    final int id = resources.getIdentifier(resourceName, null, null);
                    icon = Utilities.createIconBitmap(
                            mIconCache.getFullResIcon(resources, id), context);
                }
            } catch (Exception e) {
                // drop this.  we have other places to look for icons
            }
            if (pass != null) pass.mark("shortcutResource");
            // the db
            if (icon == null) {
                icon = getIconFromCursor(c, iconIndex, context);
                if (pass != null) pass.mark("shortcutDb");
            }
            // the fallback icon
            if (icon == null) {
                icon = getFallbackIcon();
                info.usingFallbackIcon = true;
            }
            break;
        case LauncherSettings.Favorites.ICON_TYPE_BITMAP:
            icon = getIconFromCursor(c, iconIndex, context);
            if (pass != null) pass.mark("shortcutDb");
            if (icon == null) {
                icon = getFallbackIcon();
                info.customIcon = false;
                info.usingFallbackIcon = true;
            } else {
                info.customIcon = true;
            }
            break;
        default:
            icon = getFallbackIcon();
            info.usingFallbackIcon = true;
            info.customIcon = false;
            break;
        }
        info.setIcon(icon);
        return info;
    }

    Bitmap getIconFromCursor(Cursor c, int iconIndex, Context context) {
        @SuppressWarnings("all") // suppress dead code warning
        final boolean debug = false;
        if (debug) {
            Log.d(TAG, "getIconFromCursor app="
                    + c.getString(c.getColumnIndexOrThrow(LauncherSettings.Favorites.TITLE)));
        }
        byte[] data = c.getBlob(iconIndex);
        try {
            return Utilities.createIconBitmap(
                    BitmapFactory.decodeByteArray(data, 0, data.length), context);
        } catch (Exception e) {
            return null;
        }
    }

    ShortcutInfo addShortcut(Context context, Intent data, long container, int screen,
            int cellX, int cellY, boolean notify) {
        final ShortcutInfo info = infoFromShortcutIntent(context, data, null);
        if (info == null) {
            return null;
        }
        addItemToDatabase(context, info, container, screen, cellX, cellY, notify);

        return info;
    }

    /**
     * Attempts to find an AppWidgetProviderInfo that matches the given component.
     */
    AppWidgetProviderInfo findAppWidgetProviderInfoWithComponent(Context context,
            ComponentName component) {
        List<AppWidgetProviderInfo> widgets =
            AppWidgetManager.getInstance(context).getInstalledProviders();
        for (AppWidgetProviderInfo info : widgets) {
            if (info.provider.equals(component)) {
                return info;
            }
        }
        return null;
    }

    /**
     * Returns a list of all the widgets that can handle configuration with a particular mimeType.
     */
    List<WidgetMimeTypeHandlerData> resolveWidgetsForMimeType(Context context, String mimeType) {
        final PackageManager packageManager = context.getPackageManager();
        final List<WidgetMimeTypeHandlerData> supportedConfigurationActivities =
            new ArrayList<WidgetMimeTypeHandlerData>();

        final Intent supportsIntent =
            new Intent(InstallWidgetReceiver.ACTION_SUPPORTS_CLIPDATA_MIMETYPE);
        supportsIntent.setType(mimeType);

        // Create a set of widget configuration components that we can test against
        final List<AppWidgetProviderInfo> widgets =
            AppWidgetManager.getInstance(context).getInstalledProviders();
        final HashMap<ComponentName, AppWidgetProviderInfo> configurationComponentToWidget =
            new HashMap<ComponentName, AppWidgetProviderInfo>();
        for (AppWidgetProviderInfo info : widgets) {
            configurationComponentToWidget.put(info.configure, info);
        }

        // Run through each of the intents that can handle this type of clip data, and cross
        // reference them with the components that are actual configuration components
        final List<ResolveInfo> activities = packageManager.queryIntentActivities(supportsIntent,
                PackageManager.MATCH_DEFAULT_ONLY);
        for (ResolveInfo info : activities) {
            final ActivityInfo activityInfo = info.activityInfo;
            final ComponentName infoComponent = new ComponentName(activityInfo.packageName,
                    activityInfo.name);
            if (configurationComponentToWidget.containsKey(infoComponent)) {
                supportedConfigurationActivities.add(
                        new InstallWidgetReceiver.WidgetMimeTypeHandlerData(info,
                                configurationComponentToWidget.get(infoComponent)));
            }
        }
        return supportedConfigurationActivities;
    }

    ShortcutInfo infoFromShortcutIntent(Context context, Intent data, Bitmap fallbackIcon) {
        Intent intent = data.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT);
        String name = data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME);
        Parcelable bitmap = data.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON);

        if (intent == null) {
            // If the intent is null, we can't construct a valid ShortcutInfo, so we return null
            Log.e(TAG, "Can't construct ShorcutInfo with null intent");
            return null;
        }

        Bitmap icon = null;
        boolean customIcon = false;
        ShortcutIconResource iconResource = null;

        if (bitmap != null && bitmap instanceof Bitmap) {
            icon = Utilities.createIconBitmap(new FastBitmapDrawable((Bitmap)bitmap), context);
            customIcon = true;
        } else {
            Parcelable extra = data.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE);
            if (extra != null && extra instanceof ShortcutIconResource) {
                try {
                    iconResource = (ShortcutIconResource) extra;
                    final PackageManager packageManager = context.getPackageManager();
                    Resources resources = packageManager.getResourcesForApplication(
                            iconResource.packageName);
                    final int id = resources.getIdentifier(iconResource.resourceName, null, null);
                    icon = Utilities.createIconBitmap(
                            mIconCache.getFullResIcon(resources, id), context);
                } catch (Exception e) {
                    Log.w(TAG, "Could not load shortcut icon: " + extra);
                }
            }
        }

        final ShortcutInfo info = new ShortcutInfo();

        if (icon == null) {
            if (fallbackIcon != null) {
                icon = fallbackIcon;
            } else {
                icon = getFallbackIcon();
                info.usingFallbackIcon = true;
            }
        }
        info.setIcon(icon);

        info.title = name;
        info.intent = intent;
        info.customIcon = customIcon;
        info.iconResource = iconResource;

        return info;
    }

    boolean queueIconToBeChecked(HashMap<Object, byte[]> cache, ShortcutInfo info, Cursor c,
            int iconIndex) {
        // If apps can't be on SD, don't even bother.
        if (!mAppsCanBeOnRemoveableStorage) {
            return false;
        }
        // If this icon doesn't have a custom icon, check to see
        // what's stored in the DB, and if it doesn't match what
        // we're going to show, store what we are going to show back
        // into the DB.  We do this so when we're loading, if the
        // package manager can't find an icon (for example because
        // the app is on SD) then we can use that instead.
        if (!info.customIcon && !info.usingFallbackIcon) {
            cache.put(info, c.getBlob(iconIndex));
            return true;
        }
        return false;
    }
    void updateSavedIcon(Context context, ShortcutInfo info, byte[] data) {
        boolean needSave = false;
        try {
            if (data != null) {
                Bitmap saved = BitmapFactory.decodeByteArray(data, 0, data.length);
                Bitmap loaded = info.getIcon(mIconCache);
                needSave = !saved.sameAs(loaded);
            } else {
                needSave = true;
            }
        } catch (Exception e) {
            needSave = true;
        }
        if (needSave) {
            Log.d(TAG, "going to save icon bitmap for info=" + info);
            // This is slower than is ideal, but this only happens once
            // or when the app is updated with a new icon.
            updateItemInDatabase(context, info);
        }
    }

    /**
     * Return an existing FolderInfo object if we have encountered this ID previously,
     * or make a new one.
     */
    private static FolderInfo findOrMakeFolder(HashMap<Long, FolderInfo> folders, long id) {
        // See if a placeholder was created for us already
        FolderInfo folderInfo = folders.get(id);
        if (folderInfo == null) {
            // No placeholder -- create a new instance
            folderInfo = new FolderInfo();
            folders.put(id, folderInfo);
        }
        return folderInfo;
    }

    public static final Comparator<AppInfo> getAppNameComparator() {
        final Collator collator = Collator.getInstance();
        return new Comparator<AppInfo>() {
            public final int compare(AppInfo a, AppInfo b) {
                int result = collator.compare(a.title.toString().trim(),
                        b.title.toString().trim());
                if (result == 0) {
                    result = a.componentName.compareTo(b.componentName);
                }
                return result;
            }
        };
    }
    public static final Comparator<AppInfo> APP_INSTALL_TIME_COMPARATOR
            = new Comparator<AppInfo>() {
        public final int compare(AppInfo a, AppInfo b) {
            if (a.firstInstallTime < b.firstInstallTime) return 1;
            if (a.firstInstallTime > b.firstInstallTime) return -1;
            return 0;
        }
    };
    public static final Comparator<AppWidgetProviderInfo> getWidgetNameComparator() {
        final Collator collator = Collator.getInstance();
        return new Comparator<AppWidgetProviderInfo>() {
            public final int compare(AppWidgetProviderInfo a, AppWidgetProviderInfo b) {
                return collator.compare(a.label.toString().trim(), b.label.toString().trim());
            }
        };
    }
    static ComponentName getComponentNameFromResolveInfo(ResolveInfo info) {
        if (info.activityInfo != null) {
            return new ComponentName(info.activityInfo.packageName, info.activityInfo.name);
        } else {
            return new ComponentName(info.serviceInfo.packageName, info.serviceInfo.name);
        }
    }
    public static class ShortcutNameComparator implements Comparator<ResolveInfo> {
        private final Collator mCollator;
        private final DrawerLabelKeys mWarmKeys;
        private final PackageManager mPackageManager;
        private final HashMap<Object, CharSequence> mLabelCache;
        // The comparator lives for one sort. Compare with the same locale and strength,
        // but only construct a component and collate each activity's label once.
        private final IdentityHashMap<ResolveInfo, CollationKey> mKeys = new IdentityHashMap<>();

        ShortcutNameComparator(PackageManager pm) {
            this(pm, new HashMap<>());
        }

        ShortcutNameComparator(PackageManager pm, HashMap<Object, CharSequence> labelCache) {
            this(pm, labelCache, null);
        }

        ShortcutNameComparator(PackageManager pm, HashMap<Object, CharSequence> labelCache,
                               DrawerLabelKeys warmKeys) {
            mWarmKeys = warmKeys;
            mCollator = warmKeys == null ? Collator.getInstance() : null;
            mPackageManager = pm;
            mLabelCache = labelCache;
        }

        private CollationKey key(ResolveInfo info) {
            CollationKey key = mKeys.get(info);
            if (key == null) {
                ComponentName component = getComponentNameFromResolveInfo(info);
                CharSequence label = mLabelCache.get(component);
                if (label == null) {
                    label = info.loadLabel(mPackageManager).toString().trim();
                    mLabelCache.put(component, label);
                }
                key = mWarmKeys == null ? mCollator.getCollationKey(label.toString())
                        : mWarmKeys.key(label.toString());
                mKeys.put(info, key);
            }
            return key;
        }

        @Override public final int compare(ResolveInfo a, ResolveInfo b) {
            return key(a).compareTo(key(b));
        }
    };
    public static class WidgetAndShortcutNameComparator implements Comparator<Object> {
        private Collator mCollator;
        private PackageManager mPackageManager;
        private HashMap<Object, String> mLabelCache;
        WidgetAndShortcutNameComparator(PackageManager pm) {
            mPackageManager = pm;
            mLabelCache = new HashMap<Object, String>();
            mCollator = Collator.getInstance();
        }
        public final int compare(Object a, Object b) {
            String labelA, labelB;
            if (mLabelCache.containsKey(a)) {
                labelA = mLabelCache.get(a);
            } else {
                labelA = (a instanceof AppWidgetProviderInfo) ?
                    ((AppWidgetProviderInfo) a).label :
                    ((ResolveInfo) a).loadLabel(mPackageManager).toString().trim();
                mLabelCache.put(a, labelA);
            }
            if (mLabelCache.containsKey(b)) {
                labelB = mLabelCache.get(b);
            } else {
                labelB = (b instanceof AppWidgetProviderInfo) ?
                    ((AppWidgetProviderInfo) b).label :
                    ((ResolveInfo) b).loadLabel(mPackageManager).toString().trim();
                mLabelCache.put(b, labelB);
            }
            return mCollator.compare(labelA, labelB);
        }
    };

    public void dumpState() {
        Log.d(TAG, "mCallbacks=" + mCallbacks);
        AppInfo.dumpApplicationInfoList(TAG, "mAllAppsList.data", mBgAllAppsList.data);
        AppInfo.dumpApplicationInfoList(TAG, "mAllAppsList.added", mBgAllAppsList.added);
        AppInfo.dumpApplicationInfoList(TAG, "mAllAppsList.removed", mBgAllAppsList.removed);
        AppInfo.dumpApplicationInfoList(TAG, "mAllAppsList.modified", mBgAllAppsList.modified);
        if (mLoaderTask != null) {
            mLoaderTask.dumpState();
        } else {
            Log.d(TAG, "mLoaderTask=null");
        }
    }

    /**
     * Note: This method should only be called when
     * LauncherAppState.getLauncherProvider().justLoadedOldDb returns true.
     */
    private void protectWorkspaceLoadingBroken() {
        String spKey = LauncherAppState.getSharedPreferencesKey();
        SharedPreferences sp = LauncherAppState.getInstance()
                .getContext().getSharedPreferences(spKey, Context.MODE_PRIVATE);
        if (!sp.getBoolean(PROTECT_WORKSPACE_LOADING_BROKEN, false)) {
            sp.edit().putBoolean(PROTECT_WORKSPACE_LOADING_BROKEN, true).commit();
        }
    }

    private void unsetWorkspaceLoadingProtect() {
        String spKey = LauncherAppState.getSharedPreferencesKey();
        SharedPreferences sp = LauncherAppState.getInstance()
                .getContext().getSharedPreferences(spKey, Context.MODE_PRIVATE);
        if (sp.getBoolean(PROTECT_WORKSPACE_LOADING_BROKEN, false)) {
            sp.edit().putBoolean(PROTECT_WORKSPACE_LOADING_BROKEN, false).commit();
        }
    }

    private boolean isWorkspaceLoadingProtected() {
        String spKey = LauncherAppState.getSharedPreferencesKey();
        SharedPreferences sp = LauncherAppState.getInstance()
                .getContext().getSharedPreferences(spKey, Context.MODE_PRIVATE);
        return sp.getBoolean(PROTECT_WORKSPACE_LOADING_BROKEN, false);
    }
}
