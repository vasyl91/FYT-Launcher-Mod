package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.robolectric.Shadows.shadowOf;

import android.content.SharedPreferences;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

/** "Margins" of the layout creator: a slider with its number at the end, in steps of 1 (the owner, 2026-12-24). */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w2000dp-h1200dp-land-mdpi")
public class LayoutMarginViewTest {

    @Test
    public void everyStepShowsAndStoresItsNumber() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = new SettingsFragmentSecond();
        controller.get().getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, screen).commitNow();
        shadowOf(Looper.getMainLooper()).idle();

        Preference row = screen.findPreference(Keys.LAYOUT_MARGIN);
        assertEquals("Margins", row.getTitle().toString());
        assertFalse("nothing is stored by showing it", prefs.contains(Keys.LAYOUT_MARGIN));
        View view = LayoutInflater.from(controller.get()).inflate(row.getLayoutResource(),
                new FrameLayout(controller.get()), false);
        row.onBindViewHolder(PreferenceViewHolder.createInstanceForTests(view));
        SeekBar slider = view.findViewById(R.id.seekbar);
        TextView value = view.findViewById(R.id.seekbar_value);
        assertEquals("5 unless chosen, as before", "5", value.getText().toString());
        assertEquals(5, slider.getProgress());
        assertEquals(25, slider.getMax());
        for (int margin = 0; margin <= 25; margin++) {
            shadowOf(slider).getOnSeekBarChangeListener().onProgressChanged(slider, margin, true);
            assertEquals(String.valueOf(margin), value.getText().toString());
            assertEquals("text, as every reader takes it", String.valueOf(margin), prefs.getString(Keys.LAYOUT_MARGIN, ""));
        }
        Object before = ShadowDialog.getLatestDialog();
        row.performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals("no dialog any more", before, ShadowDialog.getLatestDialog());
        assertNull(before);
        controller.pause().stop().destroy();
    }
}
