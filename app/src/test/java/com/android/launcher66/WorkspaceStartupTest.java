package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import com.android.launcher66.settings.Keys;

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

    @Test public void emptyStartRegistersFoldersAtSetupAndStillWaitsForAFrame() throws Exception {
        checkStart(false);
    }

    @Test public void visibleShortcutStillComesBeforeTheFolderRegistryAndFrame() throws Exception {
        checkStart(true);
    }

    private void checkStart(boolean visible) throws Exception {
        ShadowChoreographer.setPaused(true);
        List<String> events = new ArrayList<>();
        LauncherModel.Callbacks callbacks = (LauncherModel.Callbacks) Proxy.newProxyInstance(
                LauncherModel.Callbacks.class.getClassLoader(), new Class<?>[]{LauncherModel.Callbacks.class},
                (proxy, method, args) -> {
                    String name = method.getName();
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
            bindAndCheck(visible, events);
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

    private void bindAndCheck(boolean visible, List<String> events) throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            synchronized (LauncherModel.sBgLock) {
                LauncherModel.sBgWorkspaceScreens.add(17L);
                for (long id : visible ? new long[]{-302, 17} : new long[]{17}) {
                    ShortcutInfo shortcut = new ShortcutInfo();
                    shortcut.screenId = id;
                    shortcut.container = LauncherSettings.Favorites.CONTAINER_DESKTOP;
                    LauncherModel.sBgWorkspaceItems.add(shortcut);
                }
            }
            Class<?> type = Class.forName(LauncherModel.class.getName() + "$LoaderTask");
            var constructor = type.getDeclaredConstructor(LauncherModel.class, Context.class,
                    boolean.class, String.class);
            constructor.setAccessible(true);
            Object loader = constructor.newInstance(home.mModel, home, true, "test");
            var bind = type.getDeclaredMethod("bindWorkspace", int.class, boolean.class);
            bind.setAccessible(true);
            bind.invoke(loader, -1, false);
            return null;
        });
        LauncherModel.runOnWorkerThread(task);
        task.get(10, TimeUnit.SECONDS);
        shadowOf(Looper.getMainLooper()).idle();
        List<String> beforeFrame = visible
                ? List.of("startBinding", "bindScreens", "next turn", "page -302", "bindFolders")
                : List.of("startBinding", "bindScreens", "bindFolders", "next turn");
        assertEquals(beforeFrame, events);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(64));
        assertEquals(List.of("startupPageDrawn", "page 17", "finishBindingItems"),
                events.subList(beforeFrame.size(), events.size()));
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
