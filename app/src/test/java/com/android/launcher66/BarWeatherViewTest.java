package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Paint;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.settings.BarWeatherFragment;
import com.android.launcher66.settings.Helpers;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.SettingsActivity;
import com.android.launcher66.settings.SettingsFragmentSecond;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

import java.time.Duration;

/** "Bars: Weather widget": its page, the user's arrangement on the bar and the gestures of the widget there. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "en-w2000dp-h1200dp-land-mdpi")
public class BarWeatherViewTest {
    private static final int WIDTH = 240, HEIGHT = 200;

    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private final Context context = RuntimeEnvironment.getApplication();
    private ActivityController<SettingsActivity> controller;
    private SharedPreferences prefs;

    @Before public void clear() {
        prefs = PreferenceManager.getDefaultSharedPreferences(context);
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).apply();
    }

    @After public void close() {
        if (controller != null) controller.pause().stop().destroy();
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
    }

    // ---------------------------------------------------------------- on the bar

    private BarWeatherLayout tile() {
        View bar = LayoutInflater.from(context).inflate(R.layout.custom_layout_two_user, null);
        BarWeatherLayout tile = bar.findViewById(R.id.bar_widget_weather);
        tile.arrange(prefs);
        return tile;
    }

    private static void layout(View tile) {
        tile.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY));
        tile.layout(0, 0, WIDTH, HEIGHT);
    }

    @Test public void untilSomethingIsChangedTheTileIsTheUsualOne() {
        BarWeatherLayout tile = tile();
        assertFalse(tile.arranged());
        layout(tile);
        assertEquals("sized by the bar", 0f, tile.<TextView>findViewById(R.id.weather_city1).getTextSize(), 0f);
        prefs.edit().putBoolean(Keys.BAR_WEATHER_FIT_CITY, false).putBoolean(Keys.BAR_WEATHER_ONE_LINE, true).apply();
        assertFalse("the default values are no change", tile().arranged());
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test public void theElementsFollowTheUsersOrder() {
        prefs.edit().putString(Keys.BAR_WEATHER_ORDER, "temperature,city,icon,-conditions").apply();
        BarWeatherLayout tile = tile();
        assertTrue(tile.arranged());
        layout(tile);
        TextView temperature = tile.findViewById(R.id.weather_temp1), city = tile.findViewById(R.id.weather_city1);
        View icon = tile.findViewById(R.id.weather_imge1);
        assertEquals(View.GONE, tile.findViewById(R.id.weather_weather1).getVisibility());
        assertEquals(0, temperature.getLeft());
        assertEquals("beside it", temperature.getRight(), city.getLeft());
        assertEquals(WIDTH, city.getRight());
        assertEquals(temperature.getTop(), city.getTop());
        assertTrue("the icon is the last", icon.getTop() >= city.getBottom());
        assertTrue(icon.getBottom() <= HEIGHT);
        // The usual size of a bar this high, however high the row is
        Paint.FontMetrics line = city.getPaint().getFontMetrics();
        assertEquals(HEIGHT * .65f / 3f, line.bottom - line.top, 1f);
        prefs.edit().putBoolean(Keys.BAR_WEATHER_ONE_LINE, false).apply();
        tile = tile();
        layout(tile);
        assertTrue(tile.findViewById(R.id.weather_city1).getTop() >= tile.findViewById(R.id.weather_temp1).getBottom());
        assertEquals(WIDTH, tile.findViewById(R.id.weather_city1).getWidth());
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test public void aFittedTextFillsTheHeightOfItsRowAndALongOneScrolls() {
        prefs.edit().putBoolean(Keys.BAR_WEATHER_FIT_CITY, true).apply();
        BarWeatherLayout tile = tile();
        TextView city = tile.findViewById(R.id.weather_city1);
        for (String name : new String[] {"Wien", "Llanfairpwllgwyngyllgogerychwyrndrobwllllantysiliogogogoch"}) {
            city.setText(name);
            layout(tile);
            Paint.FontMetrics line = city.getPaint().getFontMetrics();
            assertEquals(name, .9f * city.getHeight(), line.descent - line.ascent, 1f);
        }
        assertEquals(TextUtils.TruncateAt.MARQUEE, city.getEllipsize());
        assertTrue(city.isSelected());
        assertTrue(city.getTextSize() > tile.<TextView>findViewById(R.id.weather_weather1).getTextSize());
    }

    @Test public void aLongPressOpensThePage() {
        BarWeatherLayout tile = tile();
        layout(tile);
        assertFalse("nothing is bound while the bar is built", tile.isClickable() || tile.isLongClickable());
        MotionEvent down = MotionEvent.obtain(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(),
                MotionEvent.ACTION_DOWN, 20, 20, 0);
        tile.dispatchTouchEvent(down);
        down.recycle();
        assertTrue(tile.performClick());
        assertEquals("a tap does nothing by default", null, shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity());
        assertTrue(tile.performLongClick());
        Intent opened = shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();
        assertNotNull(opened);
        controller = Robolectric.buildActivity(SettingsActivity.class, opened).setup();
        assertTrue(shown() instanceof BarWeatherFragment);
        back();
        assertTrue("back to the home screen", controller.get().isFinishing());
    }

    // ---------------------------------------------------------------- the page

    private Fragment shown() {
        idle();
        return controller.get().getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    private void back() {
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        idle();
    }

    private BarWeatherFragment page() {
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        controller.get().getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new SettingsFragmentSecond()).commitNow();
        ((SettingsFragmentSecond) shown()).findPreference(Keys.BAR_WEATHER_WIDGET).performClick();
        return (BarWeatherFragment) shown();
    }

    private static CheckBox check(BarWeatherFragment page, int list, int row) {
        RecyclerView rows = page.requireView().findViewById(list);
        return rows.findViewHolderForAdapterPosition(row).itemView.findViewById(R.id.bar_order_check);
    }

    @Test public void theElementsAreShownAndHiddenAndTheRowSaysWhich() {
        BarWeatherFragment page = page();
        assertEquals("Weather widget (Bar)",
                ((TextView) page.requireView().findViewById(R.id.bar_order_title)).getText().toString());
        new Helpers().setBarSettingsChanged(false);
        CheckBox conditions = check(page, R.id.bar_order_list, 1);
        assertEquals("Conditions", conditions.getContentDescription().toString());
        conditions.performClick();
        idle();
        assertEquals("icon,-conditions,city,temperature", prefs.getString(Keys.BAR_WEATHER_ORDER, null));
        assertTrue("the bar is built again on the way home", new Helpers().hasBarSettingsChanged());
        assertFalse(check(page, R.id.bar_order_disabled_list, 0).isChecked());
        back();
        assertEquals("Icon · City · Temperature",
                ((SettingsFragmentSecond) shown()).findPreference(Keys.BAR_WEATHER_WIDGET).getSummary());
    }

    @Test public void restoringTheDefaultsKeepsTheKey() {
        // Of the length and the letters of a key, and plainly not one
        String own = "a".repeat(28) + "cdef";
        prefs.edit().putString(Keys.OPENWEATHER_API_KEY, own).apply();
        BarWeatherFragment page = page();
        assertTrue(page.findPreference(Keys.OPENWEATHER_API_KEY).getSummary().toString().contains("cdef"));
        check(page, R.id.bar_order_list, 0).performClick();
        for (String key : new String[] {Keys.BAR_WEATHER_ONE_LINE, Keys.BAR_WEATHER_FIT_CITY}) {
            page.findPreference(key).performClick();
        }
        idle();
        assertFalse(prefs.getBoolean(Keys.BAR_WEATHER_ONE_LINE, true));
        assertTrue(prefs.getBoolean(Keys.BAR_WEATHER_FIT_CITY, false));
        page.requireView().findViewById(R.id.bar_order_default).performClick();
        idle();
        ((androidx.appcompat.app.AlertDialog) ShadowDialog.getLatestDialog())
                .getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
        assertFalse(prefs.contains(Keys.BAR_WEATHER_ORDER));
        assertTrue(prefs.getBoolean(Keys.BAR_WEATHER_ONE_LINE, true));
        assertFalse(prefs.getBoolean(Keys.BAR_WEATHER_FIT_CITY, false));
        assertEquals(4, ((RecyclerView) page.requireView().findViewById(R.id.bar_order_list)).getAdapter().getItemCount());
        assertEquals(own, prefs.getString(Keys.OPENWEATHER_API_KEY, null));
    }
}
