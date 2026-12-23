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

/** The pages of the horizontal drawer: their margins, and the way round their ends ("Infinite scroll"). */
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

    /** A slow drag of the finger, held for a look, then lifted without a fling. */
    private void drag(View view, float from, float to, Runnable held) {
        long down = android.os.SystemClock.uptimeMillis();
        float y = HEIGHT / 3f;
        touch(view, android.view.MotionEvent.ACTION_DOWN, down, down, from, y);
        for (int i = 1; i <= 20; i++) {
            touch(view, android.view.MotionEvent.ACTION_MOVE, down, down + 50 * i, from + (to - from) * i / 20f, y);
        }
        for (int i = 1; i <= 5; i++) touch(view, android.view.MotionEvent.ACTION_MOVE, down, down + 1000 + 50 * i, to, y);
        held.run();
        touch(view, android.view.MotionEvent.ACTION_UP, down, down + 1300, to, y);
    }

    private static void touch(View view, int action, long down, long now, float x, float y) {
        android.view.MotionEvent event = android.view.MotionEvent.obtain(down, now, action, x, y, 0);
        view.dispatchTouchEvent(event);
        event.recycle();
    }

    /** The end of the slide after the finger was lifted. */
    private void settle() {
        org.robolectric.shadows.ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS);
        for (int i = 0; i < 5; i++) pager.computeScroll();
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
    }

    private AppsCustomizeCellLayout page(int index) {
        return (AppsCustomizeCellLayout) pager.getPageAt(index);
    }

    private int icons(int index) {
        return page(index).getShortcutsAndWidgets().getChildCount();
    }

    @Test public void withoutInfiniteScrollThePagesEnd() {
        open(80, "horizontal", null);
        drag(pager, 200, 900, () -> assertEquals(0, pager.getScrollX()));
        settle();
        assertEquals(0, pager.getCurrentPage());
    }

    @Test public void infiniteScrollGoesFromTheFirstPageToTheLastAndBack() {
        open(200, "horizontal", null);
        prefs.edit().putBoolean(Keys.DRAWER_INFINITE_SCROLL, true).apply();
        int last = pager.getPageCount() - 1;
        assertTrue("more pages than are filled at once", last > 5);
        assertEquals("nothing differs before the first touch", 0, icons(last));
        drag(pager, 200, 900, () -> {
            org.robolectric.shadows.ShadowLooper.idleMainLooper();
            assertTrue(pager.getScrollX() < 0);
            assertTrue("the last page has its icons before it comes", icons(last) > 0);
            pager.screenScrolled(pager.getScrollX() + pager.getViewportWidth() / 2);
            for (int page : new int[] {0, last}) {
                assertEquals("side by side", 0f, page(page).getTranslationX(), 0f);
                assertEquals(1f, page(page).getAlpha(), 0f);
                assertEquals(View.VISIBLE, page(page).getVisibility());
            }
        });
        settle();
        assertEquals(last, pager.getCurrentPage());
        assertEquals(pager.getScrollForPage(last), pager.getScrollX());
        assertTrue("and the first one keeps its own for the way back", icons(0) > 0);
        assertEquals("the middle is empty", 0, icons(last / 2));
        drag(pager, 900, 200, () -> assertTrue(pager.getScrollX() > pager.getScrollForPage(last)));
        settle();
        assertEquals(0, pager.getCurrentPage());
        assertEquals(0, pager.getScrollX());
    }

    private DrawerTabs twoMoreTabs() {
        DrawerTabs tabs = new DrawerTabs();
        for (String name : new String[] {"Tools", "Games"}) {
            tabs.setPackages(tabs.add(name, true), java.util.Collections.singletonList("test.app" + name.length()));
        }
        return tabs;
    }

    @Test public void infiniteScrollGoesFromTheFirstTabToTheLast() {
        open(80, "horizontal", twoMoreTabs());
        prefs.edit().putBoolean(Keys.DRAWER_INFINITE_SCROLL, true).apply();
        DrawerTabStrip strip = host.findViewById(R.id.apps_tab_strip);
        drag(pager, 200, 900, () -> {
            pager.screenScrolled(pager.getScrollX() + pager.getViewportWidth() / 2);
            assertTrue("the underline crosses the strip", strip.underlinePosition() > 0.5f && strip.underlinePosition() < 2f);
        });
        settle();
        assertEquals(pager.getPageCount() - 1, pager.getCurrentPage());
        org.robolectric.shadows.ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals(2f, strip.underlinePosition(), 0.001f);
    }

    @Test public void theListGoesRoundItsTabsToo() {
        open(80, "vertical", twoMoreTabs());
        DrawerTabStrip strip = host.findViewById(R.id.apps_tab_strip);
        AppsVerticalView list = host.findViewById(R.id.apps_vertical);
        int all = list.itemCount();
        assertEquals(80, all);
        drag(list, 200, 900, () -> {});
        org.robolectric.shadows.ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals("no tab before the first", 80, list.itemCount());
        prefs.edit().putBoolean(Keys.DRAWER_INFINITE_SCROLL, true).apply();
        drag(list, 200, 900, () -> assertTrue(strip.underlinePosition() > 0.5f));
        org.robolectric.shadows.ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals("the last tab", 1, list.itemCount());
        assertEquals(2f, strip.underlinePosition(), 0.001f);
        drag(list, 900, 200, () -> {});
        org.robolectric.shadows.ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals("and on to the first", 80, list.itemCount());
    }

    private int relayout() {
        pager.requestLayout();
        layout();
        return pager.getPageAt(0).getLeft();
    }
}
