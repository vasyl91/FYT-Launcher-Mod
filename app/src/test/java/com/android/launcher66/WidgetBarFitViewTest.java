package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.preference.PreferenceManager;

import com.android.launcher66.settings.Keys;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * "Fit the apps to their icons" (WidgetBarPlan; the owner's choice of 2026-12-03, "tight to the icons"): the widget bar's
 * tiles stand as close as two icons may, the list is as wide as its tiles, also with every icon it has room for, the
 * music widget is wider by the room the list gives up (the date and the weather when the music is hidden), nothing
 * overlaps, and the window's widths (WidgetBarLayout.barShares, as forceOriginalSizes uses them) are the page's. In
 * portrait the list keeps its height. With the switch off, or no widget shown to take the room, nothing changes. "Hide
 * the apps": no list, and nothing else changes its width.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class WidgetBarFitViewTest {

    @After
    public void screen() {
        Launcher.screenWidth = 0;
    }

    private static SharedPreferences prefs(boolean portrait, boolean fit, int icons) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true)
                .putBoolean(Keys.WIDGET_BAR_FIT_APPS, fit).putBoolean(Keys.WIDGET_BAR_NO_APPS, false)
                .putInt(portrait ? Keys.HORIZONTAL_BAR_ICONS_PORT : Keys.HORIZONTAL_BAR_ICONS_LAND, icons)
                .remove(BarOrderLayout.key(portrait)).commit();
        return prefs;
    }

    private static View bar(boolean portrait, int width, int height) {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        LayoutInflater inflater = LayoutInflater.from(context);
        FrameLayout parent = new FrameLayout(context);
        View bar = inflater.inflate(R.layout.custom_layout_two_user, parent, false);
        WidgetBarLayout.apply(bar, inflater, prefs, portrait);
        BarOrderLayout.apply(bar, prefs, portrait);
        parent.addView(bar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        parent.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        parent.layout(0, 0, width, height);
        return bar;
    }

    private static int width(View bar, int id) {
        View view = bar.findViewById(id);
        return view.getRight() - view.getLeft();
    }

    private static void check(boolean portrait, int width, int height, int icons) {
        Launcher.screenWidth = width;
        SharedPreferences prefs = prefs(portrait, true, icons);
        int[] counted = WidgetBarLayout.appIcons(prefs, portrait);
        int shown = counted[0];
        int room = counted[1];
        assertTrue("no more icons than room: " + shown + " <= " + room, shown <= room);

        // A tile: the tightest pitch of two icons, the icon keeping its size in it
        int icon = BarCapacity.bottomIconSize(prefs, portrait, true);
        int tile = WidgetBarLayout.fittedTilePx(prefs, portrait);
        assertEquals("the tightest pitch", (int) Math.ceil(icon * BarCapacity.MIN_SLOT_PITCH), tile);
        assertTrue("the icon keeps its size", (int) (tile * BarCapacity.ICON_FILL) >= icon);

        BarShares.Result shares = WidgetBarLayout.barShares(prefs, portrait);
        float usual = BarShares.usual(BarOrder.Element.APPS, portrait);
        assertTrue(shares.share(BarOrder.Element.APPS) <= usual);
        if (icons > 0) {
            assertTrue(shares.share(BarOrder.Element.APPS) < usual);
        }
        View page = bar(portrait, width, height);

        // The list: as wide as its tiles, and no more than a pixel or two
        int list = width(page, R.id.recycler_view);
        assertTrue("the list holds its " + shown + " tiles: " + list + " >= " + shown * tile, list >= shown * tile);
        assertTrue("and no more than a pixel or two: " + list, list <= shown * tile + 2);

        // The widgets: wider by their parts; the page as the window
        assertEquals((int) (width * shares.share(BarOrder.Element.MUSIC)), width(page, R.id.rl_music_two), 2);
        assertEquals((int) (width * shares.share(BarOrder.Element.WEATHER)), width(page, R.id.bar_widget_weather), 2);
        if (icons > 0) {
            assertTrue(width(page, R.id.rl_music_two)
                    > (int) (width * WidgetBarLayout.storedWidth(prefs, BarOrder.Element.MUSIC, portrait)));
        }
        assertEquals((int) (width * shares.share(BarOrder.Element.DATE)), width(page, R.id.bar_widget_date), 2);

        // In the order, without overlapping, inside the bar
        List<BarOrder.Element> order = BarOrderLayout.shown(prefs, portrait);
        order.removeIf(e -> page.findViewById(BarOrderLayout.viewId(e)) == null);
        int end = 0;
        for (BarOrder.Element e : order) {
            View view = page.findViewById(BarOrderLayout.viewId(e));
            assertTrue(e + " right of the one before: " + view.getLeft() + " >= " + end, view.getLeft() >= end - 1);
            end = view.getRight();
        }
        assertTrue("inside the bar: " + end, end <= width + 1);
    }

    @Test
    @Config(qualifiers = "w2000dp-h1200dp-land-mdpi")
    public void inLandscapeTheListIsAsWideAsItsIcons() {
        check(false, 2000, 1200, 1);
        check(false, 2000, 1200, 3);
        // No "App icons" chosen: every icon it has room for, still as close as icons may stand
        check(false, 2000, 1200, 0);
    }

    @Test
    @Config(qualifiers = "w1080dp-h2340dp-port-mdpi")
    public void inPortraitTheListIsAsWideAsItsIconsAndKeepsItsHeight() {
        check(true, 1080, 2116, 1);
        check(true, 1080, 2116, 3);
        check(true, 1080, 2116, 0);

        Launcher.screenWidth = 1080;
        prefs(true, false, 2);
        int usualHeight = bar(true, 1080, 2116).findViewById(R.id.recycler_view).getHeight();
        prefs(true, true, 2);
        View fitted = bar(true, 1080, 2116);
        assertEquals("the height of its usual width", usualHeight,
                fitted.findViewById(R.id.recycler_view).getHeight(), 1);
        int usualWeather = (int) (1080 * 0.13f * 0.95f);
        assertEquals("the weather too", usualWeather, fitted.findViewById(R.id.bar_widget_weather).getHeight(), 2);
    }

    @Test
    @Config(qualifiers = "w2000dp-h1200dp-land-mdpi")
    public void withTheSwitchOffOrNoWidgetToTakeTheRoomNothingChanges() {
        Launcher.screenWidth = 2000;
        SharedPreferences prefs = prefs(false, false, 2);
        assertEquals(0.4395f, WidgetBarLayout.barShares(prefs, false).share(BarOrder.Element.APPS), 0.0001f);
        assertEquals(0, WidgetBarLayout.fittedTilePx(prefs, false));

        // The music, the date and the weather all hidden: nothing would take the room
        prefs(false, true, 2);
        prefs.edit().putBoolean(BarOrderLayout.hideKey(BarOrder.Element.MUSIC, false), true)
                .putBoolean(BarOrderLayout.hideKey(BarOrder.Element.DATE, false), true)
                .putBoolean(BarOrderLayout.hideKey(BarOrder.Element.WEATHER, false), true).commit();
        assertEquals(0, WidgetBarLayout.fittedTilePx(prefs, false));
        assertEquals(0.4395f, WidgetBarLayout.barShares(prefs, false).share(BarOrder.Element.APPS), 0.0001f);

        // Without the widget bar the switch does nothing
        prefs.edit().putBoolean(Keys.USER_LAYOUT, false).commit();
        assertEquals(0, WidgetBarLayout.fittedTilePx(prefs, false));
    }

    /**
     * The music hidden: the room the fitted list gives up goes to the date and the weather in proportion to their
     * widths; before, it went to the hidden music and was lost.
     */
    @Test
    @Config(qualifiers = "w2000dp-h1200dp-land-mdpi")
    public void withTheMusicHiddenTheDateAndTheWeatherTakeTheRoom() {
        Launcher.screenWidth = 2000;
        SharedPreferences prefs = prefs(false, false, 2);
        prefs.edit().putBoolean(BarOrderLayout.hideKey(BarOrder.Element.MUSIC, false), true).commit();
        BarShares.Result off = WidgetBarLayout.barShares(prefs, false);
        prefs.edit().putBoolean(Keys.WIDGET_BAR_FIT_APPS, true).commit();
        BarShares.Result on = WidgetBarLayout.barShares(prefs, false);

        float freed = off.share(BarOrder.Element.APPS) - on.share(BarOrder.Element.APPS);
        assertTrue("the list fitted: " + freed, freed > 0.1f);
        assertEquals(0f, on.share(BarOrder.Element.MUSIC), 0f);
        float date = on.share(BarOrder.Element.DATE);
        float weather = on.share(BarOrder.Element.WEATHER);
        assertEquals("all the room taken", off.share(BarOrder.Element.DATE) + off.share(BarOrder.Element.WEATHER) + freed,
                date + weather, 0.0001f);
        assertEquals("in proportion", off.share(BarOrder.Element.DATE) / off.share(BarOrder.Element.WEATHER),
                date / weather, 0.0001f);

        View page = bar(false, 2000, 1200);
        assertEquals((int) (2000 * date), width(page, R.id.bar_widget_date), 2);
        assertEquals((int) (2000 * weather), width(page, R.id.bar_widget_weather), 2);
    }

    @Test
    @Config(qualifiers = "w2000dp-h1200dp-land-mdpi")
    public void withTheListHiddenItsRoomGoesToTheWidgetsInLandscape() {
        hidden(false, 2000, 1200);
    }

    @Test
    @Config(qualifiers = "w1080dp-h2340dp-port-mdpi")
    public void withTheListHiddenItsRoomGoesToTheWidgetsInPortrait() {
        hidden(true, 1080, 2116);
    }

    private static void hidden(boolean portrait, int width, int height) {
        Launcher.screenWidth = width;
        SharedPreferences prefs = prefs(portrait, false, 0);
        prefs.edit().putBoolean(Keys.WIDGET_BAR_NO_APPS, true).commit();
        BarShares.Result shares = WidgetBarLayout.barShares(prefs, portrait);
        assertEquals(0f, shares.share(BarOrder.Element.APPS), 0.0001f);
        View page = bar(portrait, width, height);
        assertEquals(View.GONE, page.findViewById(R.id.recycler_view).getVisibility());
        assertEquals(View.GONE, WidgetBarLayout.appsListVisibility(prefs));
        assertEquals((int) (width * shares.share(BarOrder.Element.MUSIC)), width(page, R.id.rl_music_two), 2);
        assertEquals((int) (width * shares.share(BarOrder.Element.WEATHER)), width(page, R.id.bar_widget_weather), 2);
        assertEquals((int) (width * shares.share(BarOrder.Element.DATE)), width(page, R.id.bar_widget_date), 2);
        List<BarOrder.Element> shown = BarOrderLayout.shown(prefs, portrait);
        assertTrue("no list in the order", !shown.contains(BarOrder.Element.APPS));
        shown.removeIf(e -> page.findViewById(BarOrderLayout.viewId(e)) == null);
        int end = 0;
        for (BarOrder.Element e : shown) {
            View view = page.findViewById(BarOrderLayout.viewId(e));
            assertTrue(e + " right of the one before", view.getLeft() >= end - 1);
            end = view.getRight();
        }
        assertTrue("inside the bar: " + end, end <= width + 1);

        // The widget bar off: the list is shown whatever is stored
        prefs.edit().putBoolean(Keys.USER_LAYOUT, false).commit();
        assertEquals(View.VISIBLE, WidgetBarLayout.appsListVisibility(prefs));
        assertTrue(BarOrderLayout.shown(prefs, portrait).contains(BarOrder.Element.APPS));
        prefs.edit().putBoolean(Keys.WIDGET_BAR_NO_APPS, false).commit();
    }
}
