package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.LogcatWorker;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.util.ReflectionHelpers;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w800dp-h480dp-land-mdpi",
        shadows = LauncherStrictMode.Screens.class)
public class WorkspaceStartupTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private Launcher home;
    private CellLayout page;

    @Before public void setup() {
        home = Robolectric.buildActivity(Launcher.class).get();
        home.mPrefs = HomePrefs.of(home);
        home.mPrefs.edit().putBoolean(Keys.USER_LAYOUT, true).putString(Keys.START_PAGE, "1").apply();
        LauncherAppState.setApplicationContext(home);
        LauncherAppState state = LauncherAppState.getInstance();
        state.initDynamicGrid(home, 800, 480, 800, 480, 800, 480);
        home.mModel = state.getModel();
        DragController controller = new DragController(home);
        ReflectionHelpers.setField(home, "mDragController", controller);
        home.mDragLayer = new DragLayer(home, null);
        home.mDragLayer.setup(home, controller);
        home.mDragLayer.setId(R.id.drag_layer);
        controller.setScrollView(home.mDragLayer);
        home.setContentView(home.mDragLayer);
        Workspace workspace = home.mWorkspace = new Workspace(home, null);
        ReflectionHelpers.setField(workspace, "mDragController", controller);
        controller.setDragScoller(workspace);
        workspace.disableLayoutTransitions();
        workspace.insertNewWorkspaceScreen(17);
        page = workspace.getScreenWithId(17);
        workspace.setCurrentPage(workspace.indexOfChild(page));
    }

    @org.junit.After public void releaseDrawer() {
        ReflectionHelpers.setField(home.mModel, "mAfterHomeDrawer", null);
    }

    // Collect only the independent file notes. Do not start a logcat process or
    // rely on ShadowLog retaining the original burst.
    private static final class Capture implements AutoCloseable {
        final LogcatWorker previous = ReflectionHelpers.getStaticField(LogcatWorker.class, "sInstance");
        final LogcatWorker worker = ReflectionHelpers.callConstructor(LogcatWorker.class);
        final Queue<String> notes = ReflectionHelpers.getField(worker, "pendingNotes");

        Capture() {
            ReflectionHelpers.setField(worker, "trigger", LogcatWorker.Trigger.COLD_START);
            ReflectionHelpers.setField(worker, "running", true);
            ReflectionHelpers.setStaticField(LogcatWorker.class, "sInstance", worker);
        }

        String note(String section) {
            return notes.stream().filter(s -> s.startsWith("===== " + section + " "))
                    .findFirst().orElseThrow(() -> new AssertionError(notes.toString()));
        }

        @Override public void close() {
            ReflectionHelpers.setStaticField(LogcatWorker.class, "sInstance", previous);
        }
    }

    @Test public void captureKeepsOriginalHandoffAndFrameReasonButOmitsPipRequests() {
        StartupTiming.rememberHandOff(31057, 27000, 0, 30900, "shown and drawn, the lock screen gone");
        try (Capture capture = new Capture()) {
            StartupTiming.reportHandOff();
            StartupTiming.reportHandOff();
            assertEquals(1, capture.notes.size());
            assertEquals("===== Workspace handoff at=31057 unlockSeenAt=27000 presentSeenAt=0"
                            + " lastShownAt=30900 reason=[shown and drawn, the lock screen gone] =====",
                    capture.note("Workspace handoff"));
            PipStartupCoordinator coordinator = new PipStartupCoordinator(home, true);
            coordinator.firstFrame();
            coordinator.pageFrame();
            coordinator.shortcutsBound();
            coordinator.hostStarting();
            for (String reason : List.of("post-widget frame", "layout verified")) {
                ReflectionHelpers.callInstanceMethod(coordinator, "trace",
                        ReflectionHelpers.ClassParameter.from(String.class, "CP4"),
                        ReflectionHelpers.ClassParameter.from(String.class, reason));
                assertTrue(capture.note("Workspace checkpoint stage=CP4").endsWith(reason + " ====="));
                capture.notes.remove(capture.note("Workspace checkpoint stage=CP4"));
            }
            coordinator.drawerBound();
            for (int stage : new int[]{0, 1, 2, 3, 5}) {
                assertTrue(capture.note("Workspace checkpoint stage=CP" + stage).contains(" at="));
            }
            assertEquals(6, capture.notes.size());
            ReflectionHelpers.setField(capture.worker, "draining", true);
            coordinator.drawerBound();
            ReflectionHelpers.setField(capture.worker, "draining", false);
            ReflectionHelpers.setField(capture.worker, "trigger", LogcatWorker.Trigger.WAKE);
            coordinator.drawerBound();
            assertEquals(6, capture.notes.size());
        }
    }

    private ShortcutInfo shortcut(int id) {
        ShortcutInfo app = new ShortcutInfo();
        app.id = id;
        app.container = LauncherSettings.Favorites.CONTAINER_DESKTOP;
        app.screenId = 17;
        app.cellX = app.cellY = 0;
        app.title = "App " + id;
        app.intent = new Intent(Intent.ACTION_MAIN).setClassName("test.member" + id, "Main");
        app.setIcon(Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888));
        return app;
    }

    @Test public void viewCostsDistinguishInflationPreviewAndPlacementIncludingAnOccupiedCell() {
        try (Capture capture = new Capture()) {
            ReflectionHelpers.setField(home, "mInflater", home.getLayoutInflater());
            home.mPaused = false;
            home.mWorkspaceLoading = false;
            home.startupLayout = new StartupTiming.Layout();
            FolderInfo folder = new FolderInfo();
            folder.title = "Folder";
            folder.id = 50;
            folder.cellX = 1;
            folder.cellY = 0;
            folder.screenId = 17;
            folder.container = LauncherSettings.Favorites.CONTAINER_DESKTOP;
            folder.contents.add(shortcut(51));
            ArrayList<ItemInfo> items = new ArrayList<>(List.of(shortcut(1), folder, shortcut(2)));
            home.bindItems(items, 0, 2, false);
            home.bindItems(items, 2, 3, false);
            assertTrue(capture.notes.isEmpty());
            home.startupLayout.finish();
            String note = capture.note("Workspace views");
            assertTrue(note, note.contains("batches=2 shortcuts=2 shortcutCreateCpuMs="));
            assertTrue(note, note.contains("shortcutIconCpuMs="));
            assertTrue(note, note.contains("shortcutsPlaced=1 shortcutPlaceCpuMs="));
            assertTrue(note, note.contains("folders=1 folderCreateCpuMs="));
            assertTrue(note, note.contains("foldersPlaced=1 folderPlaceCpuMs="));
            assertTrue(note, note.contains("previews=1 previewIcons=1 previewCpuMs="));
            assertTrue(note, note.contains("shortcutInflateCpuMs=") && note.contains("folderInflateCpuMs="));
            assertTrue(note, note.contains("[0/1/") && note.contains(",2/1/"));
            assertEquals(2, page.getShortcutsAndWidgets().getChildCount());
        }
    }

    @Test public void drawerBackupSeparatesListWorkQueueWaitAndActualBind() throws Exception {
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        android.content.pm.ResolveInfo activity = new android.content.pm.ResolveInfo();
        activity.activityInfo = home.getPackageManager().getActivityInfo(home.getComponentName(), 0);
        shadowOf(home.getPackageManager()).addResolveInfoForIntent(query, activity);
        // This fixture skips Launcher.onCreate, which normally sets both icon sizes.
        int oldSize = ReflectionHelpers.getStaticField(Utilities.class, "sIconSize");
        int oldGridSize = Launcher.icon_size;
        List<String> events = new ArrayList<>();
        LauncherModel.Callbacks callbacks = (LauncherModel.Callbacks) Proxy.newProxyInstance(
                LauncherModel.Callbacks.class.getClassLoader(), new Class<?>[]{LauncherModel.Callbacks.class},
                (proxy, method, args) -> {
                    events.add(method.getName());
                    if (method.getName().equals("bindAllApplications")) {
                        org.robolectric.shadows.ShadowSystemClock.advanceBy(Duration.ofMillis(7));
                    }
                    return null;
                });
        var previous = ReflectionHelpers.getField(home.mModel, "mCallbacks");
        try (Capture capture = new Capture()) {
            Launcher.icon_size = 24;
            ReflectionHelpers.setStaticField(Utilities.class, "sIconSize", 24);
            home.mModel.initialize(callbacks);
            FutureTask<Void> task = new FutureTask<>(() -> {
                var loader = newLoader();
                ReflectionHelpers.setField(loader, "mInstallQueryMs", 31L);
                ReflectionHelpers.callInstanceMethod(loader, "loadAllApps");
                return null;
            });
            LauncherModel.runOnWorkerThread(task);
            task.get(10, TimeUnit.SECONDS);
            String list = capture.note("Drawer list");
            assertTrue(list, list.contains("querySource=system") && list.contains("packagesAhead 31")
                    && list.contains("icons "));
            assertTrue(events.isEmpty());
            org.robolectric.shadows.ShadowSystemClock.advanceBy(Duration.ofMillis(53));
            shadowOf(Looper.getMainLooper()).idle();
            String bind = capture.note("Drawer bind");
            assertTrue(bind, bind.contains("waitMs=53 bindMs=7"));
            assertEquals(List.of("bindAllApplications", "finishBindingApplications"), events);
        } finally {
            java.lang.ref.Reference.reachabilityFence(callbacks);
            Launcher.icon_size = oldGridSize;
            ReflectionHelpers.setStaticField(Utilities.class, "sIconSize", oldSize);
            ReflectionHelpers.setField(home.mModel, "mCallbacks", previous);
        }
    }

    private Object newLoader() throws Exception {
        Class<?> type = Class.forName(LauncherModel.class.getName() + "$LoaderTask");
        var constructor = type.getDeclaredConstructor(LauncherModel.class, Context.class,
                boolean.class, String.class);
        constructor.setAccessible(true);
        return constructor.newInstance(home.mModel, home, true, "test");
    }

    @Test public void emptyStartRegistersFoldersAtSetupAndStillWaitsForAFrame() throws Exception {
        checkStart(false, false);
    }

    @Test public void visibleShortcutStillComesBeforeTheFolderRegistryAndFrame() throws Exception {
        checkStart(true, false);
    }

    @Test public void twoHiddenBatchesOnEmptyHomeDeferBarsButStillWaitForAFrame() throws Exception {
        try (Capture capture = new Capture()) {
            checkStart(false, true);
            String note = capture.note("Workspace bind");
            assertTrue(note, note.contains("batches=2 ") && note.contains(" firstBatchAt="));
            assertTrue(note, note.matches(".*firstBatchCpuMs=\\[[0-9]+, [0-9]+\\] gapsMs=.*"));
        }
    }

    private void checkStart(boolean visible, boolean twoBatches) throws Exception {
        ShadowChoreographer.setPaused(true);
        List<String> events = new ArrayList<>();
        LauncherModel.Callbacks callbacks = (LauncherModel.Callbacks) Proxy.newProxyInstance(
                LauncherModel.Callbacks.class.getClassLoader(), new Class<?>[]{LauncherModel.Callbacks.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if (name.equals("isAppsCustomizeVisibleOrOpening")) return false;
                    if (name.equals("startupBarPackages")) {
                        assertEquals(!visible && twoBatches, args[1]);
                        events.add("bars");
                        return null;
                    }
                    if (name.equals("bindScreens")) {
                        new Handler(Looper.getMainLooper()).post(() -> events.add("next turn"));
                    }
                    if (name.equals("bindItems")) {
                        ItemInfo item = (ItemInfo) ((List<?>) args[0]).get(0);
                        events.add("page " + item.screenId);
                    } else if (!name.equals("startupShortcuts")) {
                        events.add(name);
                    }
                    return null;
                });
        var previous = ReflectionHelpers.getField(home.mModel, "mCallbacks");
        List<ItemInfo> items;
        List<Long> screens;
        synchronized (LauncherModel.sBgLock) {
            items = new ArrayList<>(LauncherModel.sBgWorkspaceItems);
            screens = new ArrayList<>(LauncherModel.sBgWorkspaceScreens);
            LauncherModel.sBgWorkspaceItems.clear();
            LauncherModel.sBgWorkspaceScreens.clear();
        }
        try {
            home.mModel.initialize(callbacks);
            bindAndCheck(visible, twoBatches, events);
        } finally {
            ReflectionHelpers.setField(home.mModel, "mCallbacks", previous);
            synchronized (LauncherModel.sBgLock) {
                LauncherModel.sBgWorkspaceItems.clear();
                LauncherModel.sBgWorkspaceItems.addAll(items);
                LauncherModel.sBgWorkspaceScreens.clear();
                LauncherModel.sBgWorkspaceScreens.addAll(screens);
            }
        }
    }

    private void bindAndCheck(boolean visible, boolean twoBatches, List<String> events) throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            synchronized (LauncherModel.sBgLock) {
                LauncherModel.sBgWorkspaceScreens.add(17L);
                int hidden = twoBatches ? 7 : 1;
                for (int i = visible ? -1 : 0; i < hidden; i++) {
                    ShortcutInfo shortcut = new ShortcutInfo();
                    shortcut.screenId = i < 0 ? WorkspaceScreenPlan.USER_PAGE_ID : 17;
                    shortcut.container = LauncherSettings.Favorites.CONTAINER_DESKTOP;
                    LauncherModel.sBgWorkspaceItems.add(shortcut);
                }
            }
            Object loader = newLoader();
            ReflectionHelpers.setField(loader, "mBarPackages", new WorkspacePackages.Enabled(0, java.util.Set.of()));
            var bind = loader.getClass().getDeclaredMethod("bindWorkspace", int.class, boolean.class);
            bind.setAccessible(true);
            bind.invoke(loader, -1, false);
            return null;
        });
        LauncherModel.runOnWorkerThread(task);
        task.get(10, TimeUnit.SECONDS);
        shadowOf(Looper.getMainLooper()).idle();
        List<String> beforeFrame = visible
                ? List.of("startBinding", "bars", "bindScreens", "next turn", "page -302", "bindFolders")
                : List.of("startBinding", "bars", "bindScreens", "bindFolders", "next turn");
        assertEquals(beforeFrame, events);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(64));
        assertEquals(twoBatches ? List.of("startupPageDrawn", "page 17", "page 17", "finishBindingItems")
                        : List.of("startupPageDrawn", "page 17", "finishBindingItems"),
                events.subList(beforeFrame.size(), events.size()));
    }

    @Test public void layoutDiagnosticsSeparateTheFirstAndThirdGapsAndRestoreTheCaller() {
        StartupTiming.Layout profile = home.startupLayout = new StartupTiming.Layout();
        Workspace workspace = home.mWorkspace;
        profile.startBatch(0);
        workspace.beginHiddenBatch();
        profile.during(StartupTiming.Layout.SHORTCUT, workspace::requestLayout);
        workspace.endHiddenBatch();
        profile.hiddenBatchFinished(false);
        profile.startBatch(6);
        profile.hiddenBatchFinished(false);
        profile.startBatch(12);
        profile.hiddenBatchFinished(false);
        profile.during(StartupTiming.Layout.BOTTOM_BAR, () -> {
            workspace.requestLayout();
            profile.during(StartupTiming.Layout.LEFT_BAR, workspace::requestLayout);
            assertEquals(StartupTiming.Layout.BOTTOM_BAR, profile.source);
        });
        assertEquals(StartupTiming.Layout.OTHER, profile.source);
        profile.measures++;
        profile.layouts++;
        profile.layoutMs += 19;
        profile.traversalCpu += 4;
        profile.startBatch(18);
        profile.finish();
        var logs = org.robolectric.shadows.ShadowLog.getLogsForTag("Launcher.Startup");
        assertTrue(logs.stream().anyMatch(log -> log.msg.contains("firstGapPasses=0/0")));
        assertTrue(logs.stream().anyMatch(log -> log.msg.contains("Home.shortcutViews start=12 ")
                && log.msg.contains("gapPasses=1/1 gapLayoutMs=19") && log.msg.contains("bottom=1 left=1")
                && log.msg.contains("gapLayoutCpuMs=4") && log.msg.contains("gapCpuMs=")));
        assertTrue(logs.stream().anyMatch(log -> log.msg.contains("Home.layoutRequests ")
                && log.msg.contains("startupPath=base-20261228-234846") && log.msg.contains("gapsCpuMs=")));
        assertEquals(1, profile.grouped);
    }

    @Test public void widgetWaitExcludesEarlierPassesAndBindingItself() {
        StartupTiming.Layout profile = new StartupTiming.Layout();
        profile.awaitWidget();
        profile.startWidget();
        profile.measureMs += 200;
        profile.layoutMs += 120;
        profile.traversalCpu += 40;
        profile.awaitWidget();
        org.robolectric.shadows.ShadowSystemClock.advanceBy(Duration.ofMillis(922));
        profile.measureMs += 47;
        profile.layoutMs += 98;
        profile.traversalCpu += 29;
        profile.startWidget();
        profile.awaitWidget();
        profile.startWidget();
        profile.finish();
        var logs = org.robolectric.shadows.ShadowLog.getLogsForTag("Launcher.Startup");
        assertTrue(logs.stream().anyMatch(log -> log.msg.contains("Home.widgetGap before=2 waitMs=922 ")
                && log.msg.contains("layoutMs=145 layoutCpuMs=29")));
    }

    @Test public void freeformFrameIsReadOncePerOperationAndChangesAreNotCached() {
        class CountingPage extends CellLayout {
            int reads;
            int[] frame = {10, 20, 100, 80};
            CountingPage(Context context) { super(context); }
            @Override int[] freeformRect(View child) {
                reads++;
                return frame;
            }
        }
        CountingPage grid = new CountingPage(home);
        ShortcutAndWidgetContainer cells = grid.getShortcutsAndWidgets();
        cells.setCellDimensions(64, 64, 0, 0, 6, 4);
        View widget = new LauncherAppWidgetHostView(home, home);
        CellLayout.LayoutParams lp = new CellLayout.LayoutParams(0, 0, 1, 1);
        cells.addView(widget, lp);
        grid.reads = 0;
        cells.setupLp(lp, widget);
        assertEquals(1, grid.reads);
        assertEquals(10, lp.x);
        grid.frame = new int[] {30, 40, 120, 90};
        cells.measureChild(widget);
        assertEquals(2, grid.reads);
        assertEquals(120, widget.getMeasuredWidth());
        grid.frame[0] = 50;
        cells.layout(0, 0, 384, 256);
        assertEquals(3, grid.reads);
        assertEquals(50, widget.getLeft());
        grid.frame = null;
        cells.measureChild(widget);
        assertEquals(4, grid.reads);
        assertEquals(64, widget.getMeasuredWidth());
    }

    @Test public void shortcutFallbackSharesTheLayoutAndPreventsADuplicateFinalBarSetup() {
        Workspace workspace = home.mWorkspace;
        home.mPaused = false;
        home.mWorkspaceLoading = true;
        home.startupShortcuts(true);
        StartupTiming.Layout profile = home.startupLayout = new StartupTiming.Layout();
        var gate = home.mAppBars.firstSetup;
        gate.begin(true);
        List<String> calls = new ArrayList<>();
        assertTrue(gate.defer(() -> {
            assertTrue(workspace.isLayoutRequested());
            assertEquals(1, profile.requests[StartupTiming.Layout.FALLBACK]);
            calls.add("bars");
        }));
        gate.batchFinished(0, 6, 23, true);
        gate.batchFinished(6, 12, 23, true);
        workspace.beginHiddenBatch();
        workspace.endHiddenBatch();
        Runnable due = ReflectionHelpers.getField(workspace, "mShortcutLayout");
        due.run();
        assertEquals(List.of("bars"), calls);
        assertFalse((boolean) ReflectionHelpers.getField(workspace, "mShortcutLayoutPending"));
        home.startupShortcuts(false);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
        assertEquals(List.of("bars"), calls);
    }

    @Test public void expiredLayoutRequestsItsPassImmediatelyEvenWithQueuedShortcuts() {
        Workspace workspace = home.mWorkspace;
        var queue = (DeferredHandler) ReflectionHelpers.getField(home.mModel, "mHandler");
        var profile = home.startupLayout = new StartupTiming.Layout();
        home.mPaused = false;
        home.mWorkspaceLoading = true;
        home.startupShortcuts(true);
        var calls = new ArrayList<Integer>();
        Object load = new Object();
        try {
            workspace.beginHiddenBatch();
            workspace.endHiddenBatch();
            queue.post(new DeferredHandler.ShortcutBatch(load, false, () -> calls.add(1)));
            queue.post(new DeferredHandler.ShortcutBatch(load, false, () -> calls.add(2)));
            Runnable timeout = ReflectionHelpers.getField(workspace, "mShortcutLayout");
            timeout.run();
            assertTrue(calls.isEmpty());
            assertEquals(1, profile.requests[StartupTiming.Layout.FALLBACK]);
            assertFalse((boolean) ReflectionHelpers.getField(workspace, "mShortcutLayoutPending"));
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(80));
            assertEquals(List.of(1, 2), calls);
            assertEquals(1, profile.requests[StartupTiming.Layout.FALLBACK]);
        } finally {
            queue.cancel();
            home.startupShortcuts(false);
        }
    }

    @Test public void lateDrawerDeliveryRunsBetweenCustomPagesOnceBeforeTheBarRefresh() {
        LauncherModel.DrawerDelivery drawer = new LauncherModel.DrawerDelivery();
        ReflectionHelpers.setField(home.mModel, "mAfterHomeDrawer", drawer);
        Runnable place = ReflectionHelpers.getField(page, "mPlacementRunnable");
        DeferredHandler queue = new DeferredHandler();
        List<String> events = new ArrayList<>();
        place.run();
        events.add("first page");
        drawer.publish(queue, () -> events.add("apps"), () -> events.add("bars"));
        place.run();
        events.add("second page");
        place.run();
        assertEquals(List.of("first page", "apps", "second page"), events);
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(List.of("first page", "apps", "second page", "bars"), events);
    }

    @Test public void measuredGridCannotSurviveSizeModeOrChildChanges() {
        int width = View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY);
        int height = View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY);
        assertFalse(page.canReuseGridMeasure(width, height));
        page.measure(width, height);
        page.layout(0, 0, 800, 480);
        assertTrue(page.canReuseGridMeasure(width, height));
        assertFalse(page.canReuseGridMeasure(height, width));
        assertFalse(page.canReuseGridMeasure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.AT_MOST), height));
        page.getShortcutsAndWidgets().forceLayout();
        assertFalse(page.canReuseGridMeasure(width, height));
        page.requestLayout();
        assertFalse(page.canReuseGridMeasure(width, height));
    }

    @Test public void gridGeometryFollowsResizingAndAChangeToMarginsAtTheSameWidth() {
        int height = View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY);
        int width = View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY);
        page.useWorkspaceGrid(false);
        page.measure(width, height);
        page.layout(0, 0, 800, 480);
        int first = ReflectionHelpers.getField(page, "mPeerCellWidth");
        page.measure(View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY), height);
        page.layout(0, 0, 1200, 480);
        int wide = ReflectionHelpers.getField(page, "mPeerCellWidth");
        assertTrue(wide > first);
        home.mPrefs.edit().putInt("home_margin_x", 8).apply();
        page.useWorkspaceGrid(false);
        page.requestLayout();
        page.measure(View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY), height);
        int reduced = ReflectionHelpers.getField(page, "mPeerCellWidth");
        assertTrue(reduced < wide);
    }

    @Test public void partialHiddenBatchSharesLayoutButVisiblePageAndFinalBatchNeverWait() {
        Workspace workspace = home.mWorkspace;
        home.mDragLayer.addView(workspace);
        workspace.insertNewWorkspaceScreen(18);
        View decor = home.getWindow().getDecorView();
        home.getWindowManager().addView(decor, home.getWindow().getAttributes());
        try {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(32));
            assertTrue(workspace.isAttachedToWindow());
            workspace.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY));
            workspace.layout(0, 0, 800, 480);
            workspace.setCurrentPage(workspace.indexOfChild(page));
            ItemInfo info = new ShortcutInfo();
            info.container = LauncherSettings.Favorites.CONTAINER_DESKTOP;
            info.screenId = 18;
            ArrayList<ItemInfo> items = new ArrayList<>(List.of(info, info));
            assertTrue(workspace.canGroupShortcuts(items, 0, 1));
            assertFalse(workspace.canGroupShortcuts(items, 1, 2));
            info.screenId = 17;
            assertFalse(workspace.canGroupShortcuts(items, 0, 1));
            info.screenId = 18;
            info.container = LauncherSettings.Favorites.CONTAINER_HOTSEAT;
            assertFalse(workspace.canGroupShortcuts(items, 0, 1));
            workspace.beginHiddenBatch();
            workspace.requestLayout();
            workspace.endHiddenBatch();
            assertTrue((boolean) ReflectionHelpers.getField(workspace, "mShortcutLayoutPending"));
            workspace.requestLayout();
            assertFalse((boolean) ReflectionHelpers.getField(workspace, "mShortcutLayoutPending"));
            assertTrue(workspace.isLayoutRequested());
            // A traversal requested by a parent after a hidden batch also
            // covers those new children. Do not schedule another pass 64 ms later.
            workspace.beginHiddenBatch();
            workspace.requestLayout();
            workspace.endHiddenBatch();
            workspace.forceLayout();
            workspace.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY));
            workspace.layout(0, 0, 800, 480);
            assertFalse((boolean) ReflectionHelpers.getField(workspace, "mShortcutLayoutPending"));
            workspace.beginHiddenBatch();
            workspace.endHiddenBatch();
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100));
            assertFalse((boolean) ReflectionHelpers.getField(workspace, "mShortcutLayoutPending"));
        } finally {
            home.getWindowManager().removeViewImmediate(decor);
        }
    }

}
