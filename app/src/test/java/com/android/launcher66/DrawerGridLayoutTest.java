package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TabWidget;

import com.android.launcher66.settings.Keys;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.util.ArrayList;
import java.util.Collections;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class DrawerGridLayoutTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Test
    @Config(qualifiers = "w384dp-h832dp-port-450dpi")
    public void phoneFillsThePageWithTheRowsThatFit() {
        checkGrid(1080, 2340, 12, 4);
    }

    @Test
    @Config(qualifiers = "w1333dp-h800dp-land-240dpi")
    public void headUnitFillsThePageWithTheRowsThatFit() {
        ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", FytPlatform.Chipset.FYT_7862);
        ReflectionHelpers.setStaticField(ScreenScale.class, "sApplies", null);
        checkGrid(2000, 1200, 7, 8);
    }

    private AppsCustomizeTabHost drawer(Launcher launcher) {
        DragController drag = new DragController(launcher);
        ReflectionHelpers.setField(launcher, "mDragController", drag);
        // Robolectric's legacy TabHost looks up the TabWidget on the activity during inflation.
        TabWidget legacyTabs = new TabWidget(launcher);
        legacyTabs.setId(android.R.id.tabs);
        legacyTabs.addView(new View(launcher));
        launcher.setContentView(legacyTabs);
        AppsCustomizeTabHost host = (AppsCustomizeTabHost) LayoutInflater.from(launcher)
                .inflate(R.layout.apps_customize_pane, null);
        host.setId(R.id.apps_customize_pane);
        launcher.setContentView(host);
        AppsCustomizePagedView pager = host.findViewById(R.id.apps_customize_pane_content);
        pager.setup(launcher, drag);

        return host;
    }

    @Test public void theHiddenListCanOpenBeforeTheWorkspaceFinishes() {
        checkEarlyList(true);
    }

    @Test public void theHiddenListCanWaitUntilAfterTheLastWidget() {
        checkEarlyList(false);
    }

    private void checkEarlyList(boolean openEarly) {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        Launcher.app_icon_size = 100;
        LauncherAppState.getInstance().initDynamicGrid(launcher, 1080, 2340, 1080, 2340, 1080, 2340);
        HomePrefs.of(launcher).edit().putBoolean(Keys.USER_LAYOUT, true)
                .putString(Keys.ALL_APPS_SCROLL, "vertical").apply();
        AppsCustomizeTabHost host = drawer(launcher);
        AppsCustomizePagedView pager = host.findViewById(R.id.apps_customize_pane_content);
        AppsVerticalView vertical = host.findViewById(R.id.apps_vertical);
        host.setVisibility(View.INVISIBLE);
        AppInfo app = new AppInfo();
        app.title = "Maps";
        app.intent = new Intent().setPackage("test.maps");
        app.iconBitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
        pager.setOrderedApps(new ArrayList<>(Collections.singletonList(app)), true);
        layout(host, 1080, 2340);
        assertEquals("Maps", pager.appTitle("test.maps"));
        assertEquals(0, vertical.itemCount());
        if (openEarly) {
            pager.onLauncherTransitionPrepare(launcher, false, false);
        } else {
            pager.finishDrawerLayout();
        }
        assertEquals(1, vertical.itemCount());
        host.setVisibility(View.VISIBLE);
        layout(host, 1080, 2340);
        View icon = vertical.list().getChildAt(0);
        assertSame(app, icon.getTag());
        pager.finishDrawerLayout();
        layout(host, 1080, 2340);
        assertSame(icon, vertical.list().getChildAt(0));
    }

    private void checkGrid(int width, int height, int longCells, int shortCells) {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        SharedPreferences prefs = HomePrefs.of(launcher);
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.ALL_APPS_SEARCH, true)
                .putInt(Keys.ALL_APPS_GRID_LONG, longCells).putInt(Keys.ALL_APPS_GRID_SHORT, shortCells)
                .putString(Keys.ALL_APPS_TEXT_SIZE, "50").apply();
        DrawerTabs tabs = new DrawerTabs();
        int tools = tabs.add("Tools", true);
        tabs.setPackages(tools, Collections.singletonList("test.app1"));
        DrawerTabsStore.save(prefs, tabs);
        Launcher.app_icon_size = Math.round(Math.max(width, height) * 0.066f);
        Launcher.workspaceTopPadding = 24;
        DeviceProfile grid = LauncherAppState.getInstance().initDynamicGrid(launcher, width, height,
                width, height, width, height);
        AppsCustomizeTabHost host = drawer(launcher);
        AppsCustomizePagedView pager = host.findViewById(R.id.apps_customize_pane_content);

        ArrayList<AppInfo> apps = new ArrayList<>();
        Bitmap bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
        for (int i = 0; i < 80; i++) {
            AppInfo app = new AppInfo();
            app.title = "App " + i;
            app.intent = new Intent().setPackage("test.app" + i);
            app.iconBitmap = bitmap;
            apps.add(app);
        }
        pager.setApps(apps);
        pager.syncTabs();
        layout(host, width, height);
        AppsVerticalView vertical = host.findViewById(R.id.apps_vertical);
        int columns = grid.allAppsNumCols;
        Rect first = bounds(host, vertical.list().getChildAt(0));
        Rect secondRow = bounds(host, vertical.list().getChildAt(columns));

        prefs.edit().putString(Keys.ALL_APPS_SCROLL, "horizontal").apply();
        pager.setContentType(AppsCustomizePagedView.ContentType.Applications);
        layout(host, width, height);
        assertTrue("the app grid must not wait for the widget picker", pager.isDataReady());
        AppsCustomizeCellLayout page = (AppsCustomizeCellLayout) pager.getPageAt(0);
        ResolveInfo shortcut = new ResolveInfo();
        shortcut.activityInfo = new android.content.pm.ActivityInfo();
        shortcut.activityInfo.packageName = "test.widget";
        pager.onPackagesUpdated(new ArrayList<>(Collections.singletonList(shortcut)));
        layout(host, width, height);
        assertSame("a late widget list must keep the app pages", page, pager.getPageAt(0));
        assertEquals(Boolean.TRUE, pager.offersWidgets("test.widget"));
        View icon = page.getShortcutsAndWidgets().getChildAt(0);
        assertEquals(first.top, bounds(host, icon).top);
        assertEquals(0, icon.getPaddingTop());
        int fittedHeight = page.getHeight() / page.getCountY();
        assertEquals(first.top + fittedHeight, bounds(host, page.getShortcutsAndWidgets().getChildAt(columns)).top);
        assertEquals(fittedHeight, icon.getHeight());
        assertTrue(fittedHeight >= secondRow.top - first.top);
        assertTrue(page.getCountY() < grid.allAppsNumRows);
        int capacity = columns * page.getCountY();
        View lastIcon = page.getShortcutsAndWidgets().getChildAt(capacity - 1);
        int unused = bounds(host, page).bottom - bounds(host, lastIcon).bottom;
        assertTrue("only the pixel rounding remainder below the last cell", unused >= 0 && unused < page.getCountY());
        int mainPages = (apps.size() + capacity - 1) / capacity;
        // Move both ways across the boundary with an icon on each side.
        assertEquals(mainPages + 1, pager.getPageCount());
        int from = mainPages - 1;
        pager.setCurrentPage(from);
        pager.loadAssociatedPages(from);
        layout(host, width, height);
        int start = pager.getScrollForPage(from);
        int distance = pager.getScrollForPage(mainPages) - start;
        assertTrue(distance > 0);
        for (int percent : new int[]{10, 50, 90, 50, 10}) {
            int scroll = start + distance * percent / 100;
            pager.scrollTo(scroll, 0);
            pager.screenScrolled(scroll + pager.getViewportWidth() / 2);
            for (int i = from; i <= mainPages; i++) {
                AppsCustomizeCellLayout gridPage = (AppsCustomizeCellLayout) pager.getPageAt(i);
                assertTrue(gridPage.getShortcutsAndWidgets().getChildCount() > 0);
                assertEquals(View.VISIBLE, gridPage.getVisibility());
                assertEquals(1f, gridPage.getAlpha(), 0f);
                assertEquals(1f, gridPage.getScaleX(), 0f);
                assertEquals(0f, gridPage.getTranslationX(), 0f);
            }
        }
        pager.setCurrentPage(0);

        DrawerFolders folders = new DrawerFolders();
        folders.order = DrawerFolders.Order.FIRST;
        folders.add().packages.add("test.app0");
        folders.save(prefs);
        pager.syncTabs();
        layout(host, width, height);
        page = (AppsCustomizeCellLayout) pager.getPageAt(0);
        assertTrue(page.getShortcutsAndWidgets().getChildAt(0).getTag() instanceof DrawerFolderItem);
        prefs.edit().putString(Keys.ALL_APPS_SCROLL, "vertical").apply();
        pager.setContentType(AppsCustomizePagedView.ContentType.Applications);
        layout(host, width, height);
        assertTrue(vertical.list().getChildAt(0).getTag() instanceof DrawerFolderItem);
        assertEquals(80, apps.size());
    }

    private static Rect bounds(AppsCustomizeTabHost host, View child) {
        Rect bounds = new Rect(0, 0, child.getWidth(), child.getHeight());
        host.offsetDescendantRectToMyCoords(child, bounds);
        return bounds;
    }

    private static void layout(View view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, height);
    }
}

