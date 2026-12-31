package com.android.launcher66;

import static android.view.MotionEvent.ACTION_CANCEL;
import static android.view.MotionEvent.ACTION_DOWN;
import static android.view.MotionEvent.ACTION_MOVE;
import static android.view.MotionEvent.ACTION_UP;
import static org.junit.Assert.*;
import static org.robolectric.util.ReflectionHelpers.getField;
import static org.robolectric.util.ReflectionHelpers.setField;

import android.text.method.ScrollingMovementMethod;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.android.launcher66.settings.Keys;
import com.android.recycler.AppListBean;
import com.android.recycler.VerticalAppListAdapter;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class HomeWindowSwipeTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    public static class Home extends Launcher {
        final List<String> moves = new ArrayList<>();
        final List<String> endedPeeks = new ArrayList<>();
        @Override void endStatusPeek(String reason) { endedPeeks.add(reason); }
        boolean refuseDrag;
        @Override int drawerTravel() { return 1200; }
        @Override void openAllAppsBySwipe() { moves.add("open at release"); }
        @Override boolean beginAllAppsDrag(float y, long time) {
            moves.add("open " + y);
            return !refuseDrag;
        }
        @Override boolean beginAllAppsCloseDrag(float y, long time) {
            moves.add("close " + y);
            return !refuseDrag;
        }
        @Override void closeAllAppsBySwipe() { moves.add("close at release"); }
        @Override void dragAllApps(int action, float y, long time) {
            moves.add(action + " " + y);
        }
        @Override boolean statusBarHiddenBySetting() { return true; }
        @Override boolean followStatusBarDown(float y, long time) {
            moves.add("bar " + y);
            return true;
        }
        @Override void followStatusBar(int action, float y, long time) {
            moves.add("bar " + action);
        }
    }

    private Home home;
    private Workspace workspace;
    private final List<Integer> child = new ArrayList<>();

    @Before public void setup() {
        home = Robolectric.buildActivity(Home.class).get();
        LauncherAppState.setApplicationContext(home);
        LauncherAppState.getInstance().initDynamicGrid(home, 800, 1200, 800, 1200, 800, 1200);
        home.mPrefs = HomePrefs.of(home);
        home.mPrefs.edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.SWIPE_UP_APP_DRAWER, true)
                .putBoolean(Keys.SWIPE_DOWN_NOTIFICATIONS, true).apply();
        setField(home, "mDragController", new DragController(home));
        home.mDragLayer = new DragLayer(home, null);
        home.mDragLayer.setup(home, home.getDragController());
        workspace = home.mWorkspace = new Workspace(home, null);
    }

    @org.robolectric.annotation.Implements(value = LauncherAppBars.class, isInAndroidSdk = false)
    public static class Bars {
        int bottom, left;
        @org.robolectric.annotation.Implementation protected void setupRecyclerView(
                androidx.recyclerview.widget.RecyclerView view) { bottom++; }
        @org.robolectric.annotation.Implementation protected void setupLeftRecyclerView() { left++; }
    }

    @Test public void initialGridTracksOrientationAndReusesTheConfiguredDrawerDimensions() {
        for (boolean across : new boolean[]{true, false}) {
            android.content.res.Configuration config =
                    new android.content.res.Configuration(home.getResources().getConfiguration());
            config.orientation = across ? android.content.res.Configuration.ORIENTATION_LANDSCAPE
                    : android.content.res.Configuration.ORIENTATION_PORTRAIT;
            var res = home.createConfigurationContext(config).getResources();
            int w = across ? 1280 : 720;
            int h = across ? 720 : 1280;
            DeviceProfile profile = new DynamicGrid(home, res, w, h, w, h, w, h).getDeviceProfile();
            assertEquals(across ? 6 : 10, (int) profile.numRows);
            assertEquals(across ? 10 : 6, (int) profile.numColumns);
            assertEquals(Launcher.workspaceIconAndFolderSize, (int) profile.iconSize);
            assertEquals(res.getInteger(R.integer.nhotseat_count) / 2, profile.hotseatAllAppsRank);
            assertEquals(across, profile.isLandscape);
            int rows = profile.allAppsNumRows, columns = profile.allAppsNumCols;
            profile.updateFromConfiguration(res, w, h, w - 24, h - 48);
            assertEquals(w - 24, profile.availableWidthPx);
            assertEquals(h - 48, profile.availableHeightPx);
            assertEquals(rows, profile.allAppsNumRows);
            assertEquals(columns, profile.allAppsNumCols);
        }
    }

    @Test public void modelListensBeforeNextLoaderJobAndUnregistersInQueueOrder() throws Exception {
        // Robolectric clears the broadcast registry between tests but may keep
        // the launcher singleton in the same sandbox. Exercise a fresh registration.
        LauncherAppState state = org.robolectric.util.ReflectionHelpers.callConstructor(LauncherAppState.class);
        var app = org.robolectric.Shadows.shadowOf(home.getApplication());
        awaitModelQueue();
        assertTrue("model registration did not finish", (boolean) getField(state, "receivingModelEvents"));
        var registered = app.getRegisteredReceivers().stream()
                .filter(row -> row.getBroadcastReceiver() == state.getModel())
                .map(row -> row.getIntentFilter()).toList();
        assertEquals(2, registered.size());
        assertTrue(registered.stream().anyMatch(filter ->
                filter.hasAction(android.content.Intent.ACTION_PACKAGE_ADDED) && filter.hasDataScheme("package")));
        assertTrue(registered.stream().anyMatch(filter ->
                filter.hasAction(android.content.Intent.ACTION_LOCALE_CHANGED) && filter.countDataSchemes() == 0));
        state.onTerminate();
        awaitModelQueue();
        assertFalse(app.getRegisteredReceivers().stream()
                .anyMatch(row -> row.getBroadcastReceiver() == state.getModel()));
    }

    private static void awaitModelQueue() throws InterruptedException {
        var done = new java.util.concurrent.CountDownLatch(1);
        LauncherModel.runOnWorkerThread(done::countDown);
        assertTrue(done.await(5, java.util.concurrent.TimeUnit.SECONDS));
    }

    @Test public void barPublishRunsOnceAfterLastBatchOrAfterItsDeadline() {
        var main = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper());
        home.mAppBars.shortcutsPending(true);
        home.mAppBars.publishBarIcons(() -> home.moves.add("after"));
        main.idleFor(java.time.Duration.ofMillis(120));
        assertTrue(home.moves.isEmpty());
        home.mAppBars.shortcutsPending(false);
        assertTrue(home.moves.isEmpty());
        main.idle();
        assertEquals(List.of("after"), home.moves);
        home.mAppBars.shortcutsPending(true);
        home.mAppBars.publishBarIcons(() -> home.moves.add("timeout"));
        main.idleFor(java.time.Duration.ofMillis(249));
        assertEquals(List.of("after"), home.moves);
        main.idleFor(java.time.Duration.ofMillis(1));
        home.mAppBars.shortcutsPending(false);
        home.mAppBars.publishBarIcons(() -> home.moves.add("immediate"));
        main.idle();
        assertEquals(List.of("after", "timeout", "immediate"), home.moves);
    }

    private void mountBar() {
        androidx.recyclerview.widget.RecyclerView view = new androidx.recyclerview.widget.RecyclerView(home);
        view.setId(R.id.recycler_view);
        ((android.view.ViewGroup) workspace.getChildAt(0)).addView(view);
    }

    @Test @Config(shadows = Bars.class)
    public void firstBarSetupWaitsForHiddenBatchesAndCancelsTheMissingLayoutRetry() {
        org.robolectric.util.ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset",
                FytPlatform.Chipset.NOT_FYT);
        var main = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper());
        home.mWorkspaceLoading = true;
        home.mPaused = false;
        home.mAppBars.initAppData();
        mountBar();
        workspace.getScreenOrder().set(0, WorkspaceScreenPlan.USER_PAGE_ID);
        home.startupBarPackages(new WorkspacePackages.Enabled(0, java.util.Set.of()), true);
        home.startupShortcuts(true);
        home.mAppBars.initAppData();
        Bars bars = org.robolectric.shadow.api.Shadow.extract(home.mAppBars);
        home.mAppBars.firstSetup.batchFinished(0, 6, 23, true);
        main.idleFor(java.time.Duration.ofMillis(60));
        assertTrue(home.mAppBars.mAppDataPending);
        assertEquals(0, bars.bottom);
        home.mAppBars.firstSetup.batchFinished(6, 12, 23, true);
        main.idle();
        home.mAppBars.firstSetup.batchFinished(12, 18, 23, true);
        main.idle();
        home.mAppBars.firstSetup.batchFinished(18, 23, 23, false);
        assertEquals(0, bars.bottom);
        home.startupShortcuts(false);
        assertEquals(1, bars.bottom);
        main.idle();
        assertEquals(1, bars.bottom);
        assertEquals(1, bars.left);
        main.idleFor(java.time.Duration.ofMillis(600));
        assertEquals(1, bars.bottom);
        assertFalse(home.mAppBars.mAppDataPending);
    }

    @Test public void initialBarSetupJoinsExistingFallbackOnlyAfterFirstPair() {
        var main = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper());
        var gate = home.mAppBars.firstSetup;
        List<String> calls = new ArrayList<>();
        gate.begin(true);
        assertTrue(gate.defer(() -> calls.add("fallback")));
        gate.batchFinished(0, 6, 23, true);
        gate.joinLayout(false);
        assertTrue(calls.isEmpty());
        gate.batchFinished(6, 12, 23, true);
        gate.joinLayout(false);
        assertEquals(List.of("fallback"), calls);
        gate.joinLayout(true);
        main.idleFor(java.time.Duration.ofMillis(300));
        assertEquals(List.of("fallback"), calls);
    }

    @Test public void initialBarSetupReleasesEarlyForALongTailOrVisiblePage() {
        var main = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper());
        var gate = home.mAppBars.firstSetup;
        List<String> calls = new ArrayList<>();
        gate.begin(true);
        assertTrue(gate.defer(() -> calls.add("long")));
        gate.batchFinished(0, 6, 25, true);
        gate.batchFinished(6, 12, 25, true);
        main.idle();
        assertEquals(List.of("long"), calls);
        gate.begin(true);
        assertTrue(gate.defer(() -> calls.add("visible")));
        gate.batchFinished(0, 6, 23, false);
        main.idle();
        assertEquals(List.of("long", "visible"), calls);
    }

    @Test public void initialSetupAndIconDeliveryShareOneDeadline() {
        var main = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper());
        var bars = home.mAppBars;
        List<String> calls = new ArrayList<>();
        bars.firstSetup.begin(true);
        bars.shortcutsPending(true);
        assertTrue(bars.firstSetup.defer(() -> bars.publishBarIcons(() -> calls.add("icons"))));
        main.idleFor(java.time.Duration.ofMillis(175));
        bars.firstSetup.batchFinished(0, 6, 12, false);
        main.idleFor(java.time.Duration.ofMillis(74));
        assertTrue(calls.isEmpty());
        main.idleFor(java.time.Duration.ofMillis(1));
        assertEquals(List.of("icons"), calls);
        bars.shortcutsPending(false);
    }

    @Test public void initialBarSetupNeverExtendsItsDeadlineAndTeardownCancelsDelivery() {
        var main = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper());
        LauncherAppBars.FirstBarSetup gate = home.mAppBars.firstSetup;
        List<String> calls = new ArrayList<>();
        gate.begin(false);
        assertFalse(gate.defer(() -> calls.add("warm")));
        gate.begin(true);
        assertTrue(gate.defer(() -> calls.add("old")));
        main.idleFor(java.time.Duration.ofMillis(249));
        assertTrue(gate.defer(() -> calls.add("latest")));
        assertTrue(calls.isEmpty());
        main.idleFor(java.time.Duration.ofMillis(1));
        assertEquals(List.of("latest"), calls);
        assertFalse(gate.defer(() -> calls.add("late")));
        gate.begin(true);
        assertTrue(gate.defer(() -> calls.add("destroyed")));
        gate.release();
        gate.cancel();
        main.idleFor(java.time.Duration.ofMillis(300));
        assertEquals(List.of("latest"), calls);
    }

    @Test @Config(shadows = Bars.class)
    public void aRealBarSetupCancelsTheTimeoutBeforeItCanInterruptTheShortcuts() {
        org.robolectric.util.ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset",
                FytPlatform.Chipset.NOT_FYT);
        home.mAppBars.initAppData();
        assertTrue(home.mAppBars.mAppDataPending);
        mountBar();
        home.mAppBars.initAppData();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                .idleFor(java.time.Duration.ofMillis(600));
        Bars bars = org.robolectric.shadow.api.Shadow.extract(home.mAppBars);
        assertEquals(1, bars.bottom);
        assertEquals(1, bars.left);
        assertFalse(home.mAppBars.mAppDataPending);
        assertFalse(home.mAppBars.mIsInitializingAppData);
    }

    @Test @Config(shadows = Bars.class)
    public void missingLayoutStillHasABarFallback() {
        org.robolectric.util.ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset",
                FytPlatform.Chipset.NOT_FYT);
        home.mAppBars.initAppData();
        mountBar();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                .idleFor(java.time.Duration.ofMillis(600));
        Bars bars = org.robolectric.shadow.api.Shadow.extract(home.mAppBars);
        assertEquals(1, bars.bottom);
        assertEquals(1, bars.left);
        assertFalse(home.mAppBars.mAppDataPending);
        assertFalse(home.mAppBars.mIsInitializingAppData);
    }

    private LauncherPipStarter waitingPanes() {
        Launcher.mLauncher = home;
        home.allowPip = true;
        home.mAppsCustomizeTabHost = new AppsCustomizeTabHost(home, null);
        home.mAppsCustomizeTabHost.setVisibility(View.GONE);
        home.mPrefs.edit().putBoolean(Keys.DISPLAY_PIP, true).apply();
        home.mWorkspaceLoading = true;
        home.mPipStarter.mLastPipInitMs = 1L;
        return home.mPipStarter;
    }

    @org.robolectric.annotation.Implements(value = com.syu.util.WindowUtil.class, isInAndroidSdk = false)
    public static class Panes {
        static int preparations;
        @org.robolectric.annotation.Implementation protected static com.syu.util.WindowHost prepareColdPanes(
                Launcher owner, int page) {
            preparations++;
            return null;
        }
        static int starts;
        static int intents, icons;
        static java.util.function.BooleanSupplier valid;
        @org.robolectric.annotation.Implementation protected static Runnable prewarmConfiguredPipPackages(
                android.content.Context ctx, boolean defer) {
            assertTrue(defer);
            intents++;
            return () -> icons++;
        }
        @org.robolectric.annotation.Implementation protected static boolean isPipRebuildInProgress() { return false; }
        @org.robolectric.annotation.Implementation protected static void startColdPip(
                Launcher owner, boolean show, int drawer, java.util.function.BooleanSupplier current, Runnable done) {
            valid = current;
            starts++;
        }
        @org.robolectric.annotation.Implementation protected static void startMapPip(boolean force) {
            assertFalse(force);
            starts++;
        }
    }

    @org.robolectric.annotation.Implements(value = com.syu.util.WindowHostVdClient.class, isInAndroidSdk = false)
    public static class Host {
        static boolean ready;
        static com.syu.util.WindowHostVdClient.Listener listener;
        @org.robolectric.annotation.Implementation protected static void addListener(
                com.syu.util.WindowHostVdClient.Listener target) { listener = target; }
        @org.robolectric.annotation.Implementation protected static void removeListener(
                com.syu.util.WindowHostVdClient.Listener target) {
            if (listener == target) listener = null;
        }
        static void publish(boolean available) {
            ready = available;
            listener.onHostChanged(available);
        }
        @org.robolectric.annotation.Implementation protected static boolean startupHostReady() { return ready; }
    }

    private PipStartupCoordinator coldHome() {
        waitingPanes();
        home.helpers.setDisplayStateBoolean(true);
        home.helpers.setFirstPreferenceWindow(false);
        home.helpers.setWallpaperWindow(false);
        home.mWorkspace = new Workspace(home, null) {
            @Override public boolean isAttachedToWindow() { return true; }
            @Override public boolean isLaidOut() { return true; }
            @Override public int getWindowVisibility() { return VISIBLE; }
        };
        home.mWorkspace.setRight(800);
        home.mWorkspace.setBottom(1200);
        Panes.preparations = Panes.starts = Panes.intents = Panes.icons = 0;
        return home.mColdPip = new PipStartupCoordinator(home);
    }

    private void postWidgetFrame(PipStartupCoordinator cold) {
        home.mWorkspaceLoading = false;
        cold.workspaceBound();
        assertEquals(0, Panes.starts);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                .idleFor(java.time.Duration.ofMillis(70));
    }

    private void finishTestPanes() {
        home.mPipStarter.cancelPipWatchdog();
        home.finishColdPipStart();
        Launcher.mLauncher = null;
        Host.ready = false;
        assertNull(Host.listener);
    }

    @Test @Config(shadows = {Panes.class, Host.class})
    public void hostAlreadyPresentBeforeRegistrationNeedsNeitherCallbackNorDrawer() {
        Host.ready = true;
        PipStartupCoordinator cold = coldHome();
        try {
            assertSame(cold, Host.listener);
            cold.request("resume", false);
            postWidgetFrame(cold);
            assertEquals(1, Panes.starts);
            assertEquals(0, Panes.preparations);
            assertTrue(cold.canBuild());
            cold.drawerBound();
            Host.publish(true);
            assertEquals(1, Panes.starts);
        } finally { finishTestPanes(); }
    }

    @Test @Config(shadows = {Panes.class, Host.class})
    public void hostBetweenFramesAndShortcutsWaitsOnlyForTheWidgetFrame() {
        Host.ready = false;
        PipStartupCoordinator cold = coldHome();
        try {
            cold.firstFrame();
            cold.pageFrame();
            Host.publish(true);
            cold.shortcutsBound();
            assertEquals(1, Panes.icons);
            assertEquals(0, Panes.starts);
            postWidgetFrame(cold);
            assertEquals(1, Panes.starts);
            assertEquals(0, Panes.preparations);
        } finally { finishTestPanes(); }
    }

    @Test @Config(shadows = {Panes.class, Host.class})
    public void hostAtWidgetHandoffIsRecheckedBeforeDispatchEvenIfItDisconnects() {
        Host.ready = false;
        PipStartupCoordinator cold = coldHome();
        try {
            home.mWorkspaceLoading = false;
            cold.workspaceBound();
            Host.publish(true);
            Host.publish(false);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                    .idleFor(java.time.Duration.ofMillis(70));
            assertEquals(0, Panes.starts);
            assertFalse(cold.canBuild());
            Host.publish(true);
            assertEquals(1, Panes.starts);
            assertTrue(cold.canBuild());
            cold.drawerBound();
            assertEquals(1, Panes.starts);
        } finally { finishTestPanes(); }
    }

    @Test @Config(shadows = {Panes.class, Host.class})
    public void hostDuringDrawerBindingStartsImmediatelyWithoutWaitingForCP5() {
        Host.ready = false;
        PipStartupCoordinator cold = coldHome();
        try {
            postWidgetFrame(cold);
            assertEquals(0, Panes.starts);
            Host.publish(true);
            assertEquals(1, Panes.starts);
            cold.drawerBound();
            assertEquals(1, Panes.starts);
        } finally { finishTestPanes(); }
    }

    @Test @Config(shadows = {Panes.class, Host.class})
    public void busyWorkspaceRetriesAtPageSettleWithoutUsingWatchdogBudget() {
        Host.ready = false;
        PipStartupCoordinator cold = coldHome();
        try {
            postWidgetFrame(cold);
            home.mWorkspace.mIsPageMoving = true;
            Host.publish(true);
            cold.drawerBound();
            assertEquals(0, Panes.starts);
            home.mWorkspace.mIsPageMoving = false;
            cold.request("page settled", false);
            assertEquals(1, Panes.starts);
            assertEquals(0, home.mPipStarter.mPipWatchdogRetries);
        } finally { finishTestPanes(); }
    }

    @Test @Config(shadows = {Panes.class, Host.class})
    public void system7862WaitsForWidgetsButNeedsNoRemoteHostOrDrawerList() {
        Host.ready = false;
        coldHome().stop();
        PipStartupCoordinator system = home.mColdPip = new PipStartupCoordinator(home, true);
        try {
            home.mWorkspaceLoading = true;
            home.mPipStarter.runPipWatchdog("7862");
            system.request("resume", false);
            assertEquals(0, Panes.starts);
            assertEquals(0, home.mPipStarter.mPipWatchdogRetries);
            home.mWorkspaceLoading = false;
            system.workspaceBound();
            assertEquals(0, Panes.starts);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                    .idleFor(java.time.Duration.ofMillis(400));
            assertEquals(1, Panes.starts);
            assertEquals(0, Panes.preparations);
            assertEquals(0, Panes.intents);
            assertTrue(system.canBuild());
            assertFalse(home.finishColdPipStart());
            assertFalse(Panes.valid.getAsBoolean());
        } finally {
            home.finishColdPipStart();
            Launcher.mLauncher = null;
        }
    }

    @Test @Config(shadows = {Panes.class, Host.class})
    public void attachedHostWaitsForWidgetsAndFrameAndCannotOutliveHome() {
        Host.ready = true;
        PipStartupCoordinator cold = coldHome();
        try {
            cold.onHostChanged(true);
            assertEquals(0, Panes.intents);
            cold.firstFrame();
            cold.pageFrame();
            home.onVdHostStarting();
            assertEquals(1, Panes.intents);
            assertEquals(0, Panes.icons);
            cold.shortcutsBound();
            assertEquals(1, Panes.icons);
            cold.drawerBound();
            home.mWorkspaceLoading = false;
            cold.workspaceBound();
            assertEquals(0, Panes.starts);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                    .idleFor(java.time.Duration.ofMillis(70));
            cold.onHostChanged(true);
            assertEquals(1, Panes.starts);
            assertTrue(Panes.valid.getAsBoolean());
            home.finishColdPipStart();
            assertFalse(Panes.valid.getAsBoolean());
            cold.onHostChanged(true);
            assertEquals(1, Panes.starts);
        } finally {
            home.mPipStarter.cancelPipWatchdog();
            home.finishColdPipStart();
            Launcher.mLauncher = null;
        }
    }

    @Test @Config(shadows = {Panes.class, Host.class})
    public void delayedAccessDoesNotUseTheWatchdogBudgetOrOpenBehindDrawer() {
        Host.ready = false;
        PipStartupCoordinator cold = coldHome();
        try {
            home.mWorkspaceLoading = false;
            cold.workspaceBound();
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                    .idleFor(java.time.Duration.ofMillis(400));
            home.mPipStarter.runPipWatchdog("test");
            home.onVdHostStarting();
            if (android.os.Build.VERSION.SDK_INT >= 31) assertEquals(1, Panes.preparations);
            assertEquals(0, home.mPipStarter.mPipWatchdogRetries);
            assertEquals(0, Panes.starts);
            DrawerPipGate.opening();
            cold.cancel();
            Host.ready = true;
            cold.onHostChanged(true);
            assertEquals(0, Panes.starts);
            DrawerPipGate.closedSince(DrawerPipGate.generation());
            cold.request("drawer closed", false);
            assertEquals(1, Panes.starts);
            Host.ready = false;
            cold.onHostChanged(false);
            assertFalse(home.coldPanesReady());
            cold.cancel();
            assertFalse(Panes.valid.getAsBoolean());
        } finally {
            DrawerPipGate.closedSince(DrawerPipGate.generation());
            home.mPipStarter.cancelPipWatchdog();
            home.finishColdPipStart();
            Launcher.mLauncher = null;
        }
    }

    @Test @Config(shadows = Panes.class)
    public void aLateHostRequestCanPreparePanesBeforeTheConnectionCompletes() {
        LauncherPipStarter starter = waitingPanes();
        try {
            home.mWorkspaceLoading = false;
            home.helpers.setDisplayStateBoolean(true);
            home.helpers.setFirstPreferenceWindow(false);
            home.helpers.setWallpaperWindow(false);
            int before = Panes.starts;
            starter.onVdHostStarting();
            starter.onVdHostStarting();
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                    .idleFor(java.time.Duration.ofMillis(260));
            assertEquals(before + 1, Panes.starts);
            assertFalse(starter.mPipInitPending);
        } finally {
            starter.cancelPendingInit();
            Launcher.mLauncher = null;
        }
    }

    @Test public void earlyHostSignalWaitsForHomeAndDoesNotDuplicatePendingWork() {
        LauncherPipStarter starter = waitingPanes();
        try {
            starter.onVdHostStarting();
            assertFalse(starter.mPipInitPending);
            home.mWorkspaceLoading = false;
            starter.onWorkspaceBound();
            assertTrue(starter.mPipInitPending);
            Runnable pending = getField(starter, "mPipInitRunnable");
            starter.onVdHostStarting();
            assertSame(pending, getField(starter, "mPipInitRunnable"));
            starter.cancelHostPreparation();
            assertFalse(starter.mPipInitPending);
            starter.onWorkspaceBound();
            assertFalse(starter.mPipInitPending);
        } finally {
            starter.cancelPendingInit();
            Launcher.mLauncher = null;
        }
    }

    @Test public void theDrawerPauseOrAnotherHomeCanSupersedePanePreparation() {
        LauncherPipStarter starter = waitingPanes();
        try {
            starter.onVdHostStarting();
            DrawerPipGate.opening();
            DrawerPipGate.closedSince(DrawerPipGate.generation());
            home.mWorkspaceLoading = false;
            starter.onWorkspaceBound();
            assertFalse(starter.mPipInitPending);
            home.mPaused = true;
            starter.onVdHostStarting();
            assertFalse(starter.mPipInitPending);
            home.mPaused = false;
            starter.onVdHostStarting();
            assertTrue(starter.mPipInitPending);
            Launcher.mLauncher = null;
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                    .idleFor(java.time.Duration.ofMillis(260));
            assertEquals(1L, starter.mLastPipInitMs);
            assertFalse(starter.mPipInitPending);
        } finally {
            starter.cancelPendingInit();
            Launcher.mLauncher = null;
        }
    }

    @Test public void aHostRequestDoesNotStartUnrequestedDisabledOrFytPanes() {
        LauncherPipStarter starter = waitingPanes();
        FytPlatform.Chipset previous = org.robolectric.util.ReflectionHelpers.getStaticField(
                DeviceIdentity.class, "sChipset");
        try {
            home.mWorkspaceLoading = false;
            starter.mLastPipInitMs = 0;
            starter.onVdHostStarting();
            assertFalse(starter.mPipInitPending);
            starter.mLastPipInitMs = 1;
            home.mPrefs.edit().putBoolean(Keys.DISPLAY_PIP, false).apply();
            starter.onVdHostStarting();
            assertFalse(starter.mPipInitPending);
            home.mPrefs.edit().putBoolean(Keys.DISPLAY_PIP, true).apply();
            org.robolectric.util.ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset",
                    FytPlatform.Chipset.FYT_7862);
            home.onVdHostStarting();
            assertFalse(starter.mPipInitPending);
        } finally {
            org.robolectric.util.ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", previous);
            starter.cancelPendingInit();
            Launcher.mLauncher = null;
        }
    }

    @Test public void onlyFreshPhoneHomesWaitForTheModelToBuildTheirPages() {
        FytPlatform.Chipset previous = org.robolectric.util.ReflectionHelpers.getStaticField(
                DeviceIdentity.class, "sChipset");
        try {
            org.robolectric.util.ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset",
                    FytPlatform.Chipset.NOT_FYT);
            home.userLayout = true;
            setField(home, "mStartupSteps", new StartupSteps(android.os.SystemClock.elapsedRealtime()));
            Workspace fresh = home.mWorkspace = new Workspace(home, null);
            assertEquals(0, fresh.getChildCount());
            layout(fresh, 800, 1200);
            fresh.draw(new android.graphics.Canvas());
            fresh.removeAllWorkspaceScreens();
            ArrayList<Long> ids = new ArrayList<>(List.of(1L, 2L, 3L, 6L));
            home.bindAddScreens(ids);
            layout(fresh, 800, 1200);
            assertEquals(ids, fresh.getScreenOrder());
            assertEquals(4, fresh.getChildCount());
            assertSame(fresh.getChildAt(3), fresh.getScreenWithId(6L));

            setField(home, "mSavedState", new android.os.Bundle());
            assertEquals(1, new Workspace(home, null).getChildCount());
            setField(home, "mSavedState", null);
            home.userLayout = false;
            assertFalse(home.deferWorkspaceScreens());
            home.userLayout = true;
            org.robolectric.util.ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset",
                    FytPlatform.Chipset.FYT_7862);
            assertFalse(home.deferWorkspaceScreens());
        } finally {
            org.robolectric.util.ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", previous);
        }
    }

    private View button() {
        View view = new View(home);
        view.setOnTouchListener((v, event) -> {
            child.add(event.getActionMasked());
            if (event.getActionMasked() == ACTION_DOWN) v.getParent().requestDisallowInterceptTouchEvent(true);
            return true;
        });
        return view;
    }

    private static void layout(View view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, height);
    }

    private static void send(HomeGestures.Target window, int action, int dt, float rawY, float offset) {
        MotionEvent event = MotionEvent.obtain(1000, 1000 + dt, action, 60f, rawY, 0);
        event.offsetLocation(0, -offset);
        try {
            window.dispatch(event);
        } finally {
            event.recycle();
        }
    }

    @Test public void fallbackAlsoWaitsForReleaseAndUsesScreenHeightOrFinalSpeed() {
        home.refuseDrag = true;
        FrameLayout root = new FrameLayout(home);
        layout(root, 800, 1200);
        HomeGestures gestures = new HomeGestures(workspace, root);
        HomeGestures.Target window = e -> gestures.dispatch(e, event -> child.add(event.getActionMasked()));
        for (int travel : new int[]{200, 600, 601}) {
            send(window, ACTION_DOWN, 0, 900, 0);
            send(window, ACTION_MOVE, 120, 700, 0);
            send(window, ACTION_MOVE, 800, 900 - travel, 0);
            assertEquals(List.of("open 900.0"), home.moves);
            send(window, ACTION_UP, 950, 900 - travel, 0);
            assertEquals(travel > 600, home.moves.contains("open at release"));
            home.moves.clear();
        }
        send(window, ACTION_DOWN, 0, 900, 0);
        send(window, ACTION_MOVE, 120, 800, 0);
        send(window, ACTION_MOVE, 500, 780, 0);
        send(window, ACTION_UP, 520, 730, 0);
        assertEquals(List.of("open 900.0", "open at release"), home.moves);
    }

    @Test public void pagerAcceptsATerminalFlickAndUsesFullHeightWhenFollowingIsUnavailable() {
        home.mState = Launcher.State.APPS_CUSTOMIZE;
        AppsCustomizePagedView pager = new AppsCustomizePagedView(home, null);
        pager.setup(home, home.getDragController());
        FrameLayout root = new FrameLayout(home);
        root.addView(pager, new FrameLayout.LayoutParams(800, 900));
        layout(root, 800, 1200);
        send(pager::dispatchTouchEvent, ACTION_DOWN, 0, 100, 0);
        send(pager::dispatchTouchEvent, ACTION_UP, 20, 150, 0);
        assertEquals(List.of("close 100.0", "1 150.0"), home.moves);
        home.refuseDrag = true;
        for (int travel : new int[]{500, 600, 601}) {
            home.moves.clear();
            send(pager::dispatchTouchEvent, ACTION_DOWN, 0, 100, 0);
            send(pager::dispatchTouchEvent, ACTION_MOVE, 500, 100 + travel, 0);
            send(pager::dispatchTouchEvent, ACTION_UP, 800, 100 + travel, 0);
            assertEquals(travel > 600, home.moves.contains("close at release"));
        }
    }

    @Test public void aWidgetThatDisallowsInterceptionGetsItsTapOrOneCancel() {
        LauncherAppWidgetHostView widget = new LauncherAppWidgetHostView(home, home);
        widget.addView(button());
        home.mDragLayer.addView(widget);
        home.getWindow().setContentView(home.mDragLayer);
        layout(home.getWindow().getDecorView(), 800, 1200);
        send(home::dispatchTouchEvent, ACTION_DOWN, 0, 650, 0);
        send(home::dispatchTouchEvent, ACTION_UP, 20, 650, 0);
        assertEquals(List.of(ACTION_DOWN, ACTION_UP), child);
        child.clear();
        send(home::dispatchTouchEvent, ACTION_DOWN, 0, 650, 0);
        assertTrue(home.mDragLayer.isFingerDown());
        send(home::dispatchTouchEvent, ACTION_MOVE, 15, 590, 0);
        assertFalse(home.mDragLayer.isFingerDown());
        assertNull(getField(home.mDragLayer, "mTouchCompleteListener"));
        assertEquals(List.of("open 650.0", "2 590.0"), home.moves);
        send(home::dispatchTouchEvent, ACTION_MOVE, 35, 510, 0);
        send(home::dispatchTouchEvent, ACTION_UP, 60, 480, 0);
        assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL), child);
        assertEquals(List.of("open 650.0", "2 590.0", "2 510.0", "1 480.0"), home.moves);
    }

    @Test public void theSamePointWorksOnEachLauncherWidgetButNotOnAPipPlaceholder() {
        workspace.disableLayoutTransitions();
        CellLayout page = new CellLayout(home);
        page.setGridSize(4, 3);
        workspace.addView(page);
        workspace.setCurrentPage(workspace.indexOfChild(page));
        View item = new View(home);
        assertTrue(page.addViewToCellLayout(item, -1, 1, new CellLayout.LayoutParams(0, 0, 1, 1), false));
        item.layout(0, 0, 300, 800);
        assertSame(item, workspace.itemAt(60, 500));
        HomeGestures.Target window = e -> workspace.homeGestures().dispatch(e, event -> child.add(event.getActionMasked()));
        for (String widget : List.of("mUserMusicWidget", "mUserDateWidget", "mUserRadioWidget")) {
            setField(page, widget, item);
            assertTrue(page.isUserWidget(item));
            send(window, ACTION_DOWN, 0, 500, 0);
            send(window, ACTION_MOVE, 20, 430, 0);
            send(window, ACTION_UP, 40, 390, 0);
            assertEquals(List.of("open 500.0", "2 430.0", "1 390.0"), home.moves);
            assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL), child);
            setField(page, widget, null);
            home.moves.clear();
            child.clear();
        }
        java.util.Map<View, int[]> panes = getField(page, "mPipPlaceholderCells");
        panes.put(item, new int[] {0, 0, 1, 1});
        send(window, ACTION_DOWN, 0, 500, 0);
        send(window, ACTION_MOVE, 20, 430, 0);
        send(window, ACTION_UP, 40, 390, 0);
        assertTrue(home.moves.isEmpty());
        assertEquals(List.of(ACTION_DOWN, ACTION_MOVE, ACTION_UP), child);
    }

    @Test public void barKeepsItsContentHeightWhileTheWindowGrowsForTheNavigationInset() {
        for (boolean top : new boolean[]{false, true}) {
            BarSwipeFrame frame = horizontalBar(new ArrayList<>());
            frame.setLayoutParams(new FrameLayout.LayoutParams(1080, 158));
            View content = new View(home);
            frame.setBarContent(content, 158, top);
            android.view.WindowInsets insets = new android.view.WindowInsets.Builder()
                    .setSystemWindowInsets(android.graphics.Insets.of(0, 89, 0, 56)).build();
            frame.dispatchApplyWindowInsets(insets);
            layout(frame, 1080, 158);
            assertEquals(158, content.getHeight());
            assertEquals(top ? 158 : 214, frame.getLayoutParams().height);
            layout(frame, 1080, frame.getLayoutParams().height);
            assertEquals(0, content.getTop());
            assertEquals(158, content.getBottom());
            assertEquals(top ? 0 : 56, frame.getPaddingBottom());
            frame.dispatchApplyWindowInsets(insets);
            assertFalse("a repeated inset should not request another layout", frame.isLayoutRequested());
        }
    }

    private BarSwipeFrame horizontalBar(List<Integer> paging) {
        return new BarSwipeFrame(workspace, new BarSwipeFrame.Host() {
            @Override public boolean feed(MotionEvent e) {
                paging.add(e.getActionMasked());
                return true;
            }
            @Override public boolean isPaging() { return false; }
            @Override public void onTouchStarted() {}
            @Override public void onPagingStarted() { fail("A drawer drag is not paging"); }
            @Override public void onTouchEnded() { paging.add(-1); }
        });
    }

    @Test public void horizontalBarUsesScreenPositionAndEndsPagingExactlyOnce() {
        List<Integer> paging = new ArrayList<>();
        BarSwipeFrame bar = horizontalBar(paging);
        bar.addView(button());
        layout(bar, 800, 120);
        send(bar::dispatchTouchEvent, ACTION_DOWN, 0, 1150, 1080);
        send(bar::dispatchTouchEvent, ACTION_MOVE, 20, 1080, 1080);
        send(bar::dispatchTouchEvent, ACTION_UP, 40, 930, 1080);
        assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL), child);
        assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL, -1), paging);
        assertEquals(List.of("open 1150.0", "2 1080.0", "1 930.0"), home.moves);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void clippedWeekdayTitleAndArtistAllowBothSwipesOnTheHorizontalBar() {
        BarSwipeFrame bar = horizontalBar(new ArrayList<>());
        TextView label = new TextView(home);
        label.setSingleLine();
        label.setText("Wednesday");
        label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 100f);
        bar.addView(label);
        FrameLayout screen = new FrameLayout(home);
        FrameLayout.LayoutParams slot = new FrameLayout.LayoutParams(800, 40);
        slot.topMargin = 600;
        screen.addView(bar, slot);
        layout(screen, 800, 800);
        label.scrollTo(0, 3);
        assertTrue(label.canScrollVertically(1));
        assertTrue(label.canScrollVertically(-1));
        for (int id : new int[] {R.id.curWeek, R.id.tv_musicName_two, R.id.tv_artist_two}) {
            label.setId(id);
            send(bar::dispatchTouchEvent, ACTION_DOWN, 0, 620, 600);
            send(bar::dispatchTouchEvent, ACTION_MOVE, 20, 550, 600);
            send(bar::dispatchTouchEvent, ACTION_UP, 40, 510, 600);
            send(bar::dispatchTouchEvent, ACTION_DOWN, 0, 620, 600);
            send(bar::dispatchTouchEvent, ACTION_MOVE, 20, 690, 600);
            send(bar::dispatchTouchEvent, ACTION_UP, 40, 730, 600);
            assertEquals(List.of("open 620.0", "2 550.0", "1 510.0", "bar 690.0", "bar 1"), home.moves);
            home.moves.clear();
        }
        label.setMovementMethod(ScrollingMovementMethod.getInstance());
        assertEquals(HomeSwipe.Step.UP.bit | HomeSwipe.Step.DOWN.bit, new HomeSwipeTarget().scrollDirections(bar, 60, 620));
    }

    @Test public void finishingAScrollDoesNotCancelANewEdgeRevealButAnInstantPageChangeStillDoes() {
        workspace.setup(home.getDragController());
        workspace.disableLayoutTransitions();
        workspace.addView(new CellLayout(home));
        workspace.addView(new CellLayout(home));
        layout(workspace, 800, 1200);
        workspace.setCurrentPage(0);
        home.endedPeeks.clear();
        workspace.pageBeginMoving();
        assertEquals(List.of("workspace swipe"), home.endedPeeks);
        // The user revealed the bar after this swipe, just before the page settled.
        workspace.setCurrentPage(1);
        assertEquals(List.of("workspace swipe"), home.endedPeeks);
        workspace.pageEndMoving();
        workspace.setCurrentPage(0);
        assertEquals(List.of("workspace swipe", "page changed"), home.endedPeeks);
    }

    @Test public void swipeFromRightBarGoesToNextPage() {
        checkVerticalBarSwipe(true);
    }

    @Test public void swipeFromLeftBarGoesToPreviousPage() {
        checkVerticalBarSwipe(false);
    }

    private void checkVerticalBarSwipe(boolean right) {
        workspace = home.mWorkspace = new Workspace(home, null) {
            @Override boolean canPageFromExternalSwipe() { return true; }
        };
        workspace.disableLayoutTransitions();
        workspace.addView(new CellLayout(home));
        workspace.addView(new CellLayout(home));
        layout(workspace, 800, 1200);
        workspace.setCurrentPage(right ? 0 : 1);
        int start = workspace.getScrollX();
        int left = right ? 680 : 0;
        int direction = right ? -1 : 1;
        home.mAppBars.mVerticalAppListAdapter = new VerticalAppListAdapter(home,
                List.of(new AppListBean("Music", "example.music", "example.music.Player")));
        VerticalBarWindow bar = new VerticalBarWindow(home, null);
        assertTrue(bar.build(new int[] {left, 0, 120, 1100}, 0, false, false, right, false, 800));
        try {
            View root = bar.view();
            layout(root, 120, 1100);
            ViewGroup list = getField(bar, "recycler");
            View icon = list.getChildAt(0);
            icon.setOnClickListener(v -> {});
            icon.setOnTouchListener((v, event) -> {
                child.add(event.getActionMasked());
                return false;
            });
            float y = icon.getY() + icon.getHeight() / 2f;
            sendFromBar(root, left, ACTION_DOWN, 0, 60, y);
            sendFromBar(root, left, ACTION_UP, 20, 60, y);
            assertEquals(List.of(ACTION_DOWN, ACTION_UP), child);
            child.clear();
            sendFromBar(root, left, ACTION_DOWN, 0, 60, y);
            sendFromBar(root, left, ACTION_MOVE, 20, 60 + direction * 110, y);
            assertTrue(workspace.isExternalSwipePaging());
            sendFromBar(root, left, ACTION_MOVE, 40, 60 + direction * 500, y);
            assertTrue((start - workspace.getScrollX()) * direction > 0);
            sendFromBar(root, left, ACTION_UP, 60, 60 + direction * 570, y);
            assertFalse(workspace.isExternalSwipePaging());
            assertEquals(right ? 1 : 0, workspace.getNextPage());
            assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL), child);
            assertTrue(home.moves.isEmpty());
            assertTrue(bar.isShown());
        } finally {
            bar.remove();
        }
    }

    private static void sendFromBar(View root, int left, int action, int dt, float x, float y) {
        MotionEvent event = MotionEvent.obtain(1000, 1000 + dt, action, left + x, y, 0);
        event.offsetLocation(-left, 0);
        try {
            root.dispatchTouchEvent(event);
        } finally {
            event.recycle();
        }
    }

    @Test public void verticalBarTakesBothDirectionsOutsideTheStatusEdge() {
        VerticalBarWindow bar = new VerticalBarWindow(home, null);
        assertTrue(bar.build(new int[] {0, 0, 120, 1100}, 0, false, false, false, false, 800));
        try {
            View root = bar.view();
            layout(root, 120, 1100);
            send(root::dispatchTouchEvent, ACTION_DOWN, 0, 600, 0);
            send(root::dispatchTouchEvent, ACTION_MOVE, 20, 510, 0);
            send(root::dispatchTouchEvent, ACTION_UP, 30, 470, 0);
            send(root::dispatchTouchEvent, ACTION_DOWN, 0, 500, 0);
            send(root::dispatchTouchEvent, ACTION_MOVE, 20, 580, 0);
            send(root::dispatchTouchEvent, ACTION_UP, 30, 620, 0);
            assertEquals(List.of("open 600.0", "2 510.0", "1 470.0", "bar 580.0", "bar 1"), home.moves);
        } finally {
            bar.remove();
        }
    }

    @Test public void aDownBeforeHandoffCanStartClosingAfterTheOverlayHasGone() {
        home.mState = Launcher.State.APPS_CUSTOMIZE;
        home.mPrefs.edit().putBoolean(Keys.SWIPE_DOWN_NOTIFICATIONS, false).apply();
        DrawerOverlay overlay = new DrawerOverlay(home);
        setField(home, "mDrawerOverlay", overlay);
        setField(overlay, "mAttached", true);
        setField(overlay, "mOnScreen", true);
        HomeGestures.Target target = e -> child.add(e.getActionMasked());
        HomeGestures gestures = workspace.homeGestures();
        send(e -> gestures.dispatch(e, target), ACTION_DOWN, 0, 300, 0);
        setField(overlay, "mOnScreen", false);
        send(e -> gestures.dispatch(e, target), ACTION_MOVE, 20, 360, 60);
        send(e -> gestures.dispatch(e, target), ACTION_UP, 40, 500, 200);
        assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL), child);
        assertEquals(List.of("close 300.0", "2 360.0", "1 500.0"), home.moves);
    }

    @Test public void aListKeepsItsOwnScrollButGivesTheOtherDirectionToHome() {
        FrameLayout root = new FrameLayout(home);
        root.addView(new View(home) {
            @Override public boolean canScrollVertically(int direction) { return direction > 0; }
        });
        layout(root, 800, 1200);
        HomeGestures gestures = new HomeGestures(workspace, root);
        HomeGestures.Target window = e -> gestures.dispatch(e, event -> child.add(event.getActionMasked()));
        send(window, ACTION_DOWN, 0, 500, 0);
        send(window, ACTION_MOVE, 20, 430, 0);
        send(window, ACTION_UP, 40, 380, 0);
        assertEquals(List.of(ACTION_DOWN, ACTION_MOVE, ACTION_UP), child);
        assertTrue(home.moves.isEmpty());
        send(window, ACTION_DOWN, 0, 500, 0);
        send(window, ACTION_UP, 40, 620, 0);
        assertEquals(List.of("bar 620.0", "bar 1"), home.moves);
    }
}
