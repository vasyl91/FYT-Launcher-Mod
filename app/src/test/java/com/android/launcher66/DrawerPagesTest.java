package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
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

/** The pages of the horizontal drawer: their margins. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "w384dp-h832dp-port-450dpi")
public class DrawerPagesTest {
    private static final int WIDTH = 1080, HEIGHT = 2340;

    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private SharedPreferences prefs;
    private AppsCustomizeTabHost host;
    private AppsCustomizePagedView pager;

    private void open(int apps, String direction, DrawerTabs tabs) {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        prefs = HomePrefs.of(launcher);
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).putString(Keys.ALL_APPS_SCROLL, direction)
                .putInt(Keys.ALL_APPS_GRID_LONG, 6).putInt(Keys.ALL_APPS_GRID_SHORT, 4).apply();
        if (tabs != null) DrawerTabsStore.save(prefs, tabs);
        Launcher.app_icon_size = Math.round(HEIGHT * 0.066f);
        Launcher.workspaceTopPadding = 24;
        LauncherAppState.getInstance().initDynamicGrid(launcher, WIDTH, HEIGHT, WIDTH, HEIGHT, WIDTH, HEIGHT);
        DragController drag = new DragController(launcher);
        ReflectionHelpers.setField(launcher, "mDragController", drag);
        // Robolectric's legacy TabHost looks up the TabWidget on the activity during inflation.
        TabWidget legacyTabs = new TabWidget(launcher);
        legacyTabs.setId(android.R.id.tabs);
        legacyTabs.addView(new View(launcher));
        launcher.setContentView(legacyTabs);
        host = (AppsCustomizeTabHost) LayoutInflater.from(launcher).inflate(R.layout.apps_customize_pane, null);
        host.setId(R.id.apps_customize_pane);
        launcher.setContentView(host);
        pager = host.findViewById(R.id.apps_customize_pane_content);
        pager.setup(launcher, drag);
        ArrayList<AppInfo> list = new ArrayList<>();
        Bitmap bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
        for (int i = 0; i < apps; i++) {
            AppInfo app = new AppInfo();
            app.title = "App " + i;
            app.intent = new Intent().setPackage("test.app" + i);
            app.iconBitmap = bitmap;
            list.add(app);
        }
        pager.setApps(list);
        pager.syncTabs();
        pager.setContentType(AppsCustomizePagedView.ContentType.Applications);
        layout();
    }

    private void layout() {
        host.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY));
        host.layout(0, 0, WIDTH, HEIGHT);
    }

    @Test public void splitMarginsPutThePagesToTheirOwnSide() {
        open(80, "horizontal", null);
        int left = pager.getPageAt(0).getLeft(), right = WIDTH - pager.getPageAt(0).getRight();
        int top = pager.getPageAt(0).getTop();
        int next = pager.getScrollForPage(1);
        assertTrue(Math.abs(left - right) <= 1);
        prefs.edit().putBoolean("drawer_margin_split", true).putInt("drawer_margin_left", 8)
                .putInt("drawer_margin_top", 4).apply();
        pager.requestLayout();
        layout();
        int wide = GridMargins.pixels(WIDTH - left - right, 8);
        assertEquals(left + wide, pager.getPageAt(0).getLeft(), 1);
        assertEquals("the right side stays", right, WIDTH - pager.getPageAt(0).getRight(), 1);
        assertTrue(pager.getPageAt(0).getTop() > top);
        assertEquals("a page is still a screen's width", next, pager.getScrollForPage(1));
        assertEquals("a second layout moves nothing", left + wide, relayout(), 1);
    }

    private int relayout() {
        pager.requestLayout();
        layout();
        return pager.getPageAt(0).getLeft();
    }
}
