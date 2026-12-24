package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Looper;
import android.view.View;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;

import com.android.launcher66.HomeWidgetCorners;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;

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
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.util.ReflectionHelpers;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** "App widgets": the corners of the widgets with their sample, and the two switches that were in the list before. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "w400dp-h800dp-port-mdpi")
public class AppWidgetsSettingsViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private ActivityController<SettingsActivity> controller;
    private SettingsActivity activity;
    private SharedPreferences prefs;
    private LayoutSettings page;

    @Before public void open() {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).apply();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        activity = controller.get();
        idle();
        ((SettingsFragmentFirst) shown()).findPreference(Keys.CREATOR_FIRST).performClick();
        idle();
        SettingsFragmentSecond list = (SettingsFragmentSecond) shown();
        assertNull(list.findPreference(Keys.WIDGET_FREEFORM));
        assertNull(list.findPreference(Keys.WIDGET_OVERLAP));
        list.findPreference("app_widgets").performClick();
        idle();
        page = (LayoutSettings) shown();
    }

    @After public void close() {
        prefs.edit().remove(Keys.WIDGET_CORNER_RADIUS).apply();
        HomeWidgetCorners.changed(activity);
        controller.pause().stop().destroy();
    }

    private Object shown() {
        return activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private View row(String key) {
        PreferenceGroupAdapter rows = (PreferenceGroupAdapter) page.getListView().getAdapter();
        return page.getListView().findViewHolderForAdapterPosition(rows.getPreferenceAdapterPosition(key)).itemView;
    }

    private String value() {
        return ((TextView) row(Keys.WIDGET_CORNER_RADIUS).findViewById(R.id.seekbar_value)).getText().toString();
    }

    private void slide(int dp) {
        SeekBar slider = row(Keys.WIDGET_CORNER_RADIUS).findViewById(R.id.seekbar);
        slider.setProgress(dp);
        shadowOf(slider).getOnSeekBarChangeListener().onProgressChanged(slider, dp, true);
        idle();
    }

    private float sampleRadius() {
        View sample = page.getListView().findViewById(R.id.widget_corner_sample);
        return ((GradientDrawable) sample.getBackground()).getCornerRadius();
    }

    private static Object corners() {
        return ReflectionHelpers.getStaticField(HomeWidgetCorners.class, "sInstance");
    }

    @Test public void theSampleComesFirstThenTheSliderAndTheSwitches() {
        PreferenceScreen screen = page.getPreferenceScreen();
        List<String> keys = new ArrayList<>();
        for (int i = 0; i < screen.getPreferenceCount(); i++) {
            Preference row = screen.getPreference(i);
            if (row.getKey() != null) keys.add(row.getKey());
        }
        assertEquals(R.layout.widget_corner_preview, screen.getPreference(0).getLayoutResource());
        assertEquals(Arrays.asList(Keys.WIDGET_CORNER_RADIUS, Keys.WIDGET_FREEFORM, Keys.WIDGET_OVERLAP), keys);
        assertEquals(activity.getString(R.string.app_widgets),
                ((TextView) page.requireView().findViewById(R.id.layout_settings_title)).getText().toString());
    }

    @Test public void theSliderRoundsTheSampleAtOnceAndRestoreGivesTheWidgetsTheirOwnCorners() {
        // The button of the other pages, under the list (RestoreDefaults)
        View restore = page.requireView().findViewById(R.id.popup_restore);
        assertEquals(View.VISIBLE, restore.getVisibility());
        assertEquals(activity.getString(R.string.popup_default), ((TextView) restore).getText().toString());
        prefs.edit().putBoolean(Keys.WIDGET_FREEFORM, true).putBoolean(Keys.WIDGET_OVERLAP, true).apply();
        assertEquals(activity.getString(R.string.color_picker_default), value());
        assertNull("nothing follows the home screen", corners());
        for (int dp : new int[] {0, 24, 32}) {
            slide(dp);
            assertEquals(dp, prefs.getInt(Keys.WIDGET_CORNER_RADIUS, -1));
            assertEquals(String.valueOf(dp), value());
            assertEquals(HomeWidgetCorners.px(activity, dp), sampleRadius(), 0.01f);
        }
        assertTrue(corners() != null);
        restore.performClick();
        AlertDialog question = (AlertDialog) ShadowDialog.getLatestDialog();
        question.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        idle();
        assertEquals("cancelled", 32, prefs.getInt(Keys.WIDGET_CORNER_RADIUS, -1));
        restore.performClick();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        assertFalse(prefs.contains(Keys.WIDGET_CORNER_RADIUS));
        assertEquals(activity.getString(R.string.color_picker_default), value());
        assertNull(corners());
        assertTrue("where widgets may be is no matter of their corners", prefs.getBoolean(Keys.WIDGET_FREEFORM, false)
                && prefs.getBoolean(Keys.WIDGET_OVERLAP, false));
    }

    @Test public void overlapAsksBeforeItIsTurnedOff() {
        SwitchPreferenceCompat overlap = page.findPreference(Keys.WIDGET_OVERLAP);
        overlap.performClick();
        assertTrue(prefs.getBoolean(Keys.WIDGET_OVERLAP, false));
        overlap.performClick();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        idle();
        assertTrue(prefs.getBoolean(Keys.WIDGET_OVERLAP, false));
        overlap.performClick();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        assertFalse(prefs.getBoolean(Keys.WIDGET_OVERLAP, true));
        SwitchPreferenceCompat freeform = page.findPreference(Keys.WIDGET_FREEFORM);
        freeform.performClick();
        assertTrue(prefs.getBoolean(Keys.WIDGET_FREEFORM, false));
    }
}
