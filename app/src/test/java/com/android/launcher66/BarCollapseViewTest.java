package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import androidx.preference.PreferenceManager;

import com.android.launcher66.settings.Keys;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * The first page's bar collapsed by the auto-hide (WidgetBarLayout.hideWidgetsForCollapse): its widgets are out of sight
 * in portrait too, the date included (the owner on the A55, 2026-12-03: the date stayed over the collapsed bar), and a
 * widget hidden in the settings stays GONE.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "port")
public class BarCollapseViewTest {

    private static View page(int layout, boolean dateShown) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.NO_DATE_PORT, !dateShown).commit();
        Context context = RuntimeEnvironment.getApplication();
        LayoutInflater inflater = LayoutInflater.from(context);
        View page = inflater.inflate(layout, new FrameLayout(context), false);
        WidgetBarLayout.apply(page, inflater, prefs, true);
        return page;
    }

    @Test
    public void theDateGoesWithTheOtherWidgetsInPortrait() {
        for (int layout : new int[] {R.layout.custom_layout_two_user, R.layout.custom_layout_two_user_vertical}) {
            View page = page(layout, true);
            View date = page.findViewById(R.id.bar_widget_date);
            assertNotNull(date);
            assertEquals("shown before", View.VISIBLE, date.getVisibility());
            View[] widgets = WidgetBarLayout.hideWidgetsForCollapse(page);
            assertEquals(View.INVISIBLE, date.getVisibility());
            assertEquals(date, widgets[2]);
            assertEquals(View.INVISIBLE, page.findViewById(R.id.rl_music_two).getVisibility());
            assertEquals(View.INVISIBLE, page.findViewById(R.id.bar_widget_weather).getVisibility());
        }
    }

    @Test
    public void aDateHiddenInTheSettingsStaysGone() {
        View page = page(R.layout.custom_layout_two_user_vertical, false);
        View date = page.findViewById(R.id.bar_widget_date);
        assertEquals(View.GONE, date.getVisibility());
        WidgetBarLayout.hideWidgetsForCollapse(page);
        assertEquals(View.GONE, date.getVisibility());
    }
}
