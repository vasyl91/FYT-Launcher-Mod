package com.android.launcher66.settings;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.SharedPreferences;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.ViewGroup;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.BarDate;
import com.android.launcher66.DateWidgetOptions;
import com.android.launcher66.HomeWidgetLayout;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/** Both buttons write immediately. Neither may replace the values remembered on entry. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "en-w1200dp-h800dp-land-mdpi")
public class HomeWidgetDiscardTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private ActivityController<SettingsActivity> controller;
    private SharedPreferences prefs;

    private enum Save { CENTER, RESTORE, CENTER_THEN_RESTORE }

    @Test public void dateCenter() { verify(new HomeDateFragment(), Save.CENTER); }
    @Test public void dateRestore() { verify(new HomeDateFragment(), Save.RESTORE); }
    @Test public void dateBoth() { verify(new HomeDateFragment(), Save.CENTER_THEN_RESTORE); }
    @Test public void musicCenter() { verify(new MusicWidgetFragment(), Save.CENTER); }
    @Test public void musicRestore() { verify(new MusicWidgetFragment(), Save.RESTORE); }
    @Test public void musicBoth() { verify(new MusicWidgetFragment(), Save.CENTER_THEN_RESTORE); }
    @Test public void radioCenter() { verify(new RadioWidgetFragment(), Save.CENTER); }
    @Test public void radioRestore() { verify(new RadioWidgetFragment(), Save.RESTORE); }
    @Test public void radioBoth() { verify(new RadioWidgetFragment(), Save.CENTER_THEN_RESTORE); }

    @After public void close() {
        if (controller != null) controller.pause().stop().destroy();
        HomeDateExit.pending = null;
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
    }

    private Map<String, Object> widgetValues() {
        Map<String, Object> values = new HashMap<>();
        prefs.getAll().forEach((key, value) -> {
            if (key.startsWith("home_date_") || key.startsWith("home_music_") || key.startsWith("home_radio_")
                    || key.equals(Keys.HOME_TIME_FORMAT) || key.equals(Keys.HOME_WEEKDAY_FORMAT)) {
                values.put(key, value);
            }
        });
        return values;
    }

    private void verify(HomeWidgetFragment<?> page, Save save) {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        var keys = page.layoutKeys();
        HomeWidgetLayout<?> original = page.decode(null);
        original.fit(HomeWidgetLayout.content(1, 2, 3, 4), 2);
        SharedPreferences.Editor seed = prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true)
                .putString(keys.layout(), original.encode()).putInt(keys.inner(), 2)
                .putBoolean(keys.split(), true).putInt(keys.x(), 5).putInt(keys.y(), 6)
                .putInt(keys.left(), 1).putInt(keys.top(), 2).putInt(keys.right(), 3).putInt(keys.bottom(), 4)
                .putString(page.gestures().click(), "app:test.player").putString(page.gestures().longClick(), "none");
        if (page instanceof HomeDateFragment) {
            seed.putString(Keys.HOME_DATE_FORMAT, "dd/MM").putString(Keys.HOME_WEEKDAY_FORMAT, "EEE")
                    .putString(Keys.HOME_TIME_FORMAT, "HH:mm:ss");
            for (BarDate.Part part : BarDate.Part.values()) seed.putBoolean(DateWidgetOptions.HOME.fitKey(part), false);
        } else if (page instanceof MusicWidgetFragment) {
            seed.putString(Keys.HOME_MUSIC_LINE_MODE, "two_artist_first")
                    .putBoolean(Keys.HOME_MUSIC_FIT_TITLE, false).putBoolean(Keys.HOME_MUSIC_FIT_ARTIST, false);
        } else {
            seed.putBoolean(Keys.HOME_RADIO_FIT_BAND, false).putBoolean(Keys.HOME_RADIO_FIT_FREQUENCY, false)
                    .putBoolean(Keys.HOME_RADIO_FIT_UNIT, false);
        }
        seed.apply();
        Map<String, Object> entry = widgetValues();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        controller.get().getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, page).addToBackStack(null).commit();
        idle();
        if (page instanceof MusicWidgetFragment) {
            page.findPreference(Keys.MUSIC_ONLY_KNOWN_TEXT).performClick();
            prefs.edit().putBoolean(Keys.YOUTUBE_REVANCED_KIDS, true).putString(Keys.SPOTIFY_CLIENT_ID, "player").apply();
        }
        if (save != Save.RESTORE) {
            ViewGroup checks = page.requireView().findViewById(R.id.home_date_checks);
            checks.getChildAt(0).performClick();
            PreferenceGroup margins = (PreferenceGroup) page.getPreferenceScreen().getPreference(0);
            margins.getPreference(3).performClick();
            idle();
            String saved = prefs.getString(keys.layout(), null);
            assertNotNull(saved);
            assertNotEquals(original.encode(), saved);
            assertEquals(original.count() - 1, page.decode(saved).count());
        }
        if (save != Save.CENTER) {
            page.requireView().findViewById(R.id.bar_order_default).performClick();
            confirm(R.string.bar_order_reset_confirm);
            assertTrue(widgetValues().toString(), widgetValues().isEmpty());
        }

        // A valid layout exits automatically. Increasing the inner gap brings up the conflict dialog.
        RecyclerView list = page.getListView();
        int position = ((PreferenceGroup.PreferencePositionCallback) list.getAdapter())
                .getPreferenceAdapterPosition(keys.inner());
        GridValueBar bar = list.findViewHolderForAdapterPosition(position).itemView.findViewById(R.id.grid_value_bar);
        bar.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT, new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT));
        idle();
        assertEquals(save == Save.CENTER ? 3 : 1, prefs.getInt(keys.inner(), 0));
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        confirm(R.string.home_date_discard);
        assertFalse(page.isAdded());
        assertEquals(entry, widgetValues());
        if (page instanceof MusicWidgetFragment) {
            assertTrue(prefs.getBoolean(Keys.YOUTUBE_REVANCED_KIDS, false));
            assertEquals("player", prefs.getString(Keys.SPOTIFY_CLIENT_ID, null));
            assertTrue(prefs.getBoolean(Keys.MUSIC_ONLY_KNOWN_TEXT, false));
        }
    }

    private void confirm(int label) {
        idle();
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(dialog.isShowing());
        var button = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        assertEquals(controller.get().getString(label), button.getText().toString());
        button.performClick();
        idle();
    }
}
