package com.android.launcher66;

import static org.junit.Assert.*;

import android.app.Application;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TabWidget;

import com.android.launcher66.settings.Keys;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * The look of the drawer's closed folders ("Folders" of "App drawer"): what is drawn, that the start of the launcher has
 * no part in it, that the icons beside a folder stay as they are, and that all of it is undone.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "w1280dp-h720dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DrawerFolderLookViewTest {
    private static final int WIDTH = 1280, HEIGHT = 720, SIDE = 100;
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private Application app;
    private HomePrefs prefs;
    private Launcher home;
    private AppsCustomizeTabHost host;
    private AppsCustomizePagedView pager;
    private AppsVerticalView vertical;
    private DrawerFolders folders;

    @Before public void setup() {
        app = RuntimeEnvironment.getApplication();
        prefs = HomePrefs.of(app);
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).putString(Keys.ALL_APPS_TEXT_SIZE, "18")
                .putString(Keys.ALL_APPS_SCROLL, "vertical").apply();
        ReflectionHelpers.setStaticField(DrawerFolderStyles.class, "sInstance", null);
        home = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(home);
        Launcher.app_icon_size = SIDE;
        LauncherAppState.getInstance().initDynamicGrid(home, HEIGHT, WIDTH, WIDTH, HEIGHT, WIDTH, HEIGHT);
        LauncherAppState.getInstance().getDynamicGrid().getDeviceProfile().updateIconTextSize(18);
        Utilities.setIconSize(SIDE);
        home.mPrefs = prefs;
        DragController drag = new DragController(home);
        ReflectionHelpers.setField(home, "mDragController", drag);
        // Robolectric's legacy TabHost looks up the TabWidget on the activity during inflation
        TabWidget legacyTabs = new TabWidget(home);
        legacyTabs.setId(android.R.id.tabs);
        legacyTabs.addView(new View(home));
        home.setContentView(legacyTabs);
        host = (AppsCustomizeTabHost) LayoutInflater.from(home).inflate(R.layout.apps_customize_pane, null);
        host.setId(R.id.apps_customize_pane);
        home.setContentView(host);
        home.mAppsCustomizeTabHost = host;
        pager = host.findViewById(R.id.apps_customize_pane_content);
        pager.setup(home, drag);
        vertical = host.findViewById(R.id.apps_vertical);
        Launcher.mLauncher = home;
        home.mWorkspaceLoading = false;
        folders = new DrawerFolders();
        DrawerFolders.Entry entry = folders.add();
        entry.rename("Travel");
        for (int i = 0; i < 10; i++) entry.packages.add("test.app" + i);
        folders.order = DrawerFolders.Order.FIRST;
        folders.save(prefs);
    }

    @After public void end() {
        android.content.SharedPreferences.Editor edit = prefs.edit();
        DrawerFolderLook.remove(edit);
        edit.apply();
        DrawerFolderStyles.changed(app);
        Launcher.mLauncher = null;
    }

    private static int color(int i) {
        return Color.HSVToColor(new float[] {i * 35, 1, 1});
    }

    private static ArrayList<AppInfo> apps() {
        ArrayList<AppInfo> apps = new ArrayList<>();
        for (int i = 0; i < 14; i++) {
            AppInfo info = new AppInfo();
            info.title = "App " + (char) ('a' + i);
            info.componentName = new ComponentName("test.app" + i, "Main");
            info.intent = new Intent(Intent.ACTION_MAIN).setComponent(info.componentName);
            info.iconBitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
            info.iconBitmap.eraseColor(color(i));
            apps.add(info);
        }
        return apps;
    }

    private DrawerFolderItem item(int members) {
        List<AppInfo> apps = apps().subList(0, members);
        return (DrawerFolderItem) DrawerFolderItem.merge(new ArrayList<>(apps), apps, new DrawerTabs(), folders,
                DrawerTabs.MAIN).get(0);
    }

    private static Bitmap draw(Drawable icon) {
        icon.setBounds(0, 0, SIDE, SIDE);
        Bitmap picture = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
        icon.draw(new Canvas(picture));
        return picture;
    }

    private static boolean shows(Bitmap picture, int color) {
        for (int x = 0; x < picture.getWidth(); x++) {
            for (int y = 0; y < picture.getHeight(); y++) if (picture.getPixel(x, y) == color) return true;
        }
        return false;
    }

    private void layout() {
        host.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY));
        host.layout(0, 0, WIDTH, HEIGHT);
    }

    private void openDrawer() {
        pager.setApps(apps());
        pager.syncTabs();
        pager.setContentType(AppsCustomizePagedView.ContentType.Applications);
        layout();
    }

    private static void idle(long ms) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private static DrawerFolderStyles styles() {
        return ReflectionHelpers.getStaticField(DrawerFolderStyles.class, "sInstance");
    }

    private PagedViewIcon listIcon(int position) {
        return (PagedViewIcon) vertical.list().getChildAt(position);
    }

    private static Drawable picture(PagedViewIcon icon) {
        return icon.getCompoundDrawables()[1];
    }

    private static int[] top(View root, PagedViewIcon icon) {
        android.graphics.Rect at = new android.graphics.Rect();
        icon.getDrawingRect(at);
        ((android.view.ViewGroup) root).offsetDescendantRectToMyCoords(icon, at);
        return new int[] {at.top + icon.getPaddingTop(), picture(icon).getBounds().width(), icon.getHeight()};
    }

    // ---- the picture

    @Test public void withoutAChoiceThePictureIsTheOldOne() {
        FolderLook look = DrawerFolderLook.of(prefs);
        assertTrue(DrawerFolderLook.usual(look));
        DrawerFolderItem folder = item(10);
        Bitmap old = draw(folder.preview(home));
        assertTrue(old.sameAs(draw(DrawerFolderLook.picture(look, folder).draw(home))));
        // The settings' sample has the places of the old arithmetic
        FolderPreviewLayout.Place[] places = DrawerFolderLook.places(look, 9);
        assertEquals(4, places.length);
        for (int i = 0; i < places.length; i++) {
            assertEquals("icon " + i, color(i), old.getPixel(Math.round(places[i].x() * SIDE), Math.round(places[i].y() * SIDE)));
        }
        // "Grid" chosen again in the settings is the same folder
        prefs.edit().putString(DrawerFolderLook.LAYOUT, FolderPreviewLayout.GRID_4.id).apply();
        assertTrue(DrawerFolderLook.usual(DrawerFolderLook.of(prefs)));
    }

    @Test public void everyLayoutShowsItsIconsInEveryBody() {
        for (String shape : new String[] {FolderLook.DEFAULT_SHAPE, "Round", "Pentagon"}) {
            for (FolderPreviewLayout layout : FolderPreviewLayout.values()) {
                prefs.edit().putString(DrawerFolderLook.LAYOUT, layout.id).putString(DrawerFolderLook.SHAPE, shape).apply();
                FolderLook look = DrawerFolderLook.of(prefs);
                Bitmap picture = draw(DrawerFolderLook.picture(look, item(10)).draw(home));
                for (int i = 0; i < 10; i++) {
                    assertEquals(layout + " in " + shape + ", icon " + i, i < layout.count, shows(picture, color(i)));
                }
                // Fewer apps than places
                Bitmap two = draw(DrawerFolderLook.picture(look, item(2)).draw(home));
                assertTrue(shows(two, color(0)) && shows(two, color(1)));
                assertFalse(shows(two, color(2)));
                draw(DrawerFolderLook.picture(look, item(10)).draw(home));
            }
        }
    }

    @Test public void theStockLayoutHasTheUsualFolders() {
        prefs.edit().putString(DrawerFolderLook.LAYOUT, "fan").putString(DrawerFolderLook.SHAPE, "Flower")
                .putBoolean(DrawerFolderLook.LABEL, false).putString(DrawerFolderLook.TEXT_SIZE, "40")
                .putInt(DrawerFolderLook.TEXT_COLOR, Color.RED).putBoolean(Keys.USER_LAYOUT, false).apply();
        assertTrue(DrawerFolderLook.usual(DrawerFolderLook.of(prefs)));
        assertTrue(DrawerFolderLook.labelShown(prefs));
        assertEquals(0, DrawerFolderLook.textNumber(prefs));
        assertEquals(Color.WHITE, DrawerFolderLook.textColor(prefs));
        assertTrue("but the choice is kept", DrawerFolderLook.stored(prefs.getAll()));
    }

    // ---- the drawer

    @Test public void withoutAChoiceNothingIsMade() {
        DrawerFolderStyles.start(app);
        assertNull(styles());
        DrawerFolderStyles.changed(app);
        assertNull(styles());
    }

    @Test public void theStartShowsTheUsualFolderAndTheLookComesOnceTheHomeIsBound() {
        prefs.edit().putString(DrawerFolderLook.LAYOUT, "grid_9").apply();
        home.mWorkspaceLoading = true;
        openDrawer();
        assertFalse(shows(draw(picture(listIcon(0))), color(8)));
        DrawerFolderStyles.start(app);
        styles().onActivityResumed(home);
        idle(10_000);
        layout();
        assertFalse("the home is not bound", shows(draw(picture(listIcon(0))), color(8)));
        home.mWorkspaceLoading = false;
        idle(1_100);
        layout();
        assertFalse("nor is it settled", shows(draw(picture(listIcon(0))), color(8)));
        idle(5_000);
        layout();
        assertTrue(shows(draw(picture(listIcon(0))), color(8)));
        // Whatever binds the folders later has the look too
        pager.setApps(apps());
        layout();
        assertTrue(shows(draw(picture(listIcon(0))), color(8)));
    }

    @Test public void aChangeInTheSettingsIsSeenAtOnceAndTakenBack() {
        openDrawer();
        Drawable app0 = picture(listIcon(1));
        prefs.edit().putInt(DrawerFolderLook.TEXT_COLOR, Color.RED).putString(DrawerFolderLook.LAYOUT, "line").apply();
        DrawerFolderStyles.changed(app);
        idle(20);
        layout();
        PagedViewIcon folder = listIcon(0);
        assertTrue(folder.getTag() instanceof DrawerFolderItem);
        assertEquals(Color.RED, folder.getCurrentTextColor());
        assertFalse(shows(draw(picture(folder)), color(3)));
        assertSame("the apps are not bound again", app0, picture(listIcon(1)));
        assertEquals(Color.WHITE, listIcon(1).getCurrentTextColor());
        assertEquals(app.getString(R.string.folder_name_format, "Travel"), folder.getContentDescription().toString());
        // The next choice reaches it through the preferences
        prefs.edit().putString(DrawerFolderLook.LAYOUT, "grid_9").apply();
        idle(20);
        layout();
        assertTrue(shows(draw(picture(listIcon(0))), color(8)));
        android.content.SharedPreferences.Editor edit = prefs.edit();
        DrawerFolderLook.remove(edit);
        edit.apply();
        DrawerFolderStyles.changed(app);
        idle(20);
        layout();
        assertNull(styles());
        folder = listIcon(0);
        assertEquals(Color.WHITE, folder.getCurrentTextColor());
        assertEquals("Travel", folder.getText().toString());
        Bitmap usual = draw(picture(folder));
        assertTrue(shows(usual, color(3)));
        assertFalse(shows(usual, color(4)));
    }

    @Test public void theFolderStandsInLineWithTheIconsWhateverItsName() {
        openDrawer();
        int[] row = top(host, listIcon(1));
        for (String size : new String[] {"9", "18", "40"}) {
            prefs.edit().putString(DrawerFolderLook.TEXT_SIZE, size).apply();
            DrawerFolderStyles.changed(app);
            idle(20);
            layout();
            int[] folder = top(host, listIcon(0)), icon = top(host, listIcon(1));
            assertEquals("top at " + size, icon[0], folder[0]);
            assertEquals("picture at " + size, icon[1], folder[1]);
            assertEquals("the pictures keep their size at " + size, row[1], icon[1]);
            assertTrue("the name fits at " + size, listIcon(0).getLayout().getHeight()
                    + listIcon(0).getCompoundPaddingTop() <= listIcon(0).getHeight());
        }
        assertEquals(40 * ScreenScale.textFactor(home.getResources()), listIcon(0).getTextSize(), 1);
        assertEquals(18 * ScreenScale.textFactor(home.getResources()), listIcon(1).getTextSize(), 1);
        prefs.edit().putBoolean(DrawerFolderLook.LABEL, false).apply();
        idle(20);
        layout();
        assertEquals("", listIcon(0).getText().toString());
        assertEquals(top(host, listIcon(1))[0], top(host, listIcon(0))[0]);
        assertEquals(top(host, listIcon(1))[1], top(host, listIcon(0))[1]);
        // The first app that is not in the folder
        assertEquals("App k", listIcon(1).getText().toString());
        // Names of the folders alone
        prefs.edit().putBoolean(IconLabels.DRAWER, false).putBoolean(DrawerFolderLook.LABEL, true).apply();
        openDrawer();
        idle(20);
        layout();
        assertEquals("Travel", listIcon(0).getText().toString());
        assertEquals("", listIcon(1).getText().toString());
        assertEquals(top(host, listIcon(1))[1], top(host, listIcon(0))[1]);
    }

    @Test public void theHorizontalPagesHaveItToo() {
        prefs.edit().putString(Keys.ALL_APPS_SCROLL, "horizontal").putString(DrawerFolderLook.LAYOUT, "grid_9")
                .putInt(DrawerFolderLook.TEXT_COLOR, Color.RED).apply();
        openDrawer();
        assertFalse(shows(draw(picture(pageIcon(0))), color(8)));
        DrawerFolderStyles.changed(app);
        layout();
        assertTrue(shows(draw(picture(pageIcon(0))), color(8)));
        assertEquals(Color.RED, pageIcon(0).getCurrentTextColor());
        assertEquals(Color.WHITE, pageIcon(1).getCurrentTextColor());
        // The pages and their icons are made anew
        openDrawer();
        assertTrue(shows(draw(picture(pageIcon(0))), color(8)));
        pager.invalidatePageData();
        layout();
        assertTrue(shows(draw(picture(pageIcon(0))), color(8)));
        android.content.SharedPreferences.Editor edit = prefs.edit();
        DrawerFolderLook.remove(edit);
        edit.apply();
        DrawerFolderStyles.changed(app);
        layout();
        assertFalse(shows(draw(picture(pageIcon(0))), color(8)));
        assertEquals(Color.WHITE, pageIcon(0).getCurrentTextColor());
        openDrawer();
        assertFalse(shows(draw(picture(pageIcon(0))), color(8)));
    }

    private PagedViewIcon pageIcon(int index) {
        return (PagedViewIcon) ((AppsCustomizeCellLayout) pager.getPageAt(0)).getShortcutsAndWidgets().getChildAt(index);
    }
}
