package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.SharedPreferences;
import android.view.View;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * The summaries of the rows from "Dual PiP" to "Restart PiP" have the grey of every other summary of the settings.
 * These rows have layouts of their own, whose text appearance alone gives the white of a title: the colour has to be
 * named there, as the other layouts do (the owner saw them white, 2026-12-23).
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class, qualifiers = "w1080dp-h2340dp-port-mdpi")
public class PipRowSummaryViewTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    /** The panes' rows, and as a measure the row below them and one with the layout of androidx.preference. */
    private static final String[] ROWS = {Keys.PIP_DUAL, Keys.PIP_FIRST, Keys.PIP_SECOND, Keys.PIP_THIRD,
            Keys.PIP_FOURTH, Keys.RESTART_PIP, Keys.FAB_OVERLAY_BUTTON, "infinite_scroll"};

    private static TextView summary(SettingsFragmentSecond screen, String key) {
        RecyclerView list = screen.getListView();
        int position = ((PreferenceGroup.PreferencePositionCallback) list.getAdapter())
                .getPreferenceAdapterPosition(key);
        list.scrollToPosition(position);
        list.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, 1080, 2000);
        ShadowLooper.idleMainLooper();
        RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(position);
        assertNotNull("the row " + key + " is shown", holder);
        TextView summary = holder.itemView.findViewById(android.R.id.summary);
        assertEquals(key, View.VISIBLE, summary.getVisibility());
        return summary;
    }

    @Test
    public void theSummariesOfThePanesAreAsGreyAsTheOthers() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.DISPLAY_PIP, true).apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = new SettingsFragmentSecond();
        controller.get().getSupportFragmentManager().beginTransaction().replace(android.R.id.content, screen).commitNow();
        ShadowLooper.idleMainLooper();
        int grey = ContextCompat.getColor(controller.get(), R.color.gray_medium);
        StringBuilder colours = new StringBuilder();
        for (String key : ROWS) {
            colours.append(key).append('=').append(Integer.toHexString(summary(screen, key).getCurrentTextColor())).append(' ');
        }
        for (String key : ROWS) {
            assertEquals(colours.toString(), grey, summary(screen, key).getCurrentTextColor());
        }
        controller.pause().stop().destroy();
    }
}
