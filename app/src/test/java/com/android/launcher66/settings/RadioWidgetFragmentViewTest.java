package com.android.launcher66.settings;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.HomeRadioLayout.Part;
import com.android.launcher66.HomeRadioLayout;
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

import java.time.Duration;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "en-w1200dp-h800dp-land-mdpi")
public class RadioWidgetFragmentViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private ActivityController<SettingsActivity> controller;
    private SharedPreferences prefs;
    private RadioWidgetFragment page;
    private HomeRadioPreview preview;

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
    }

    @Before public void open() {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true)
                .putInt("radioTopRightX", 600).putInt("radioBottomLeftY", 200).apply();
        controller = Robolectric.buildActivity(SettingsActivity.class,
                SettingsActivity.radioWidgetIntent(RuntimeEnvironment.getApplication())).setup();
        idle();
        page = (RadioWidgetFragment) controller.get().getSupportFragmentManager()
                .findFragmentById(android.R.id.content);
        preview = page.requireView().findViewById(R.id.home_radio_preview);
    }

    @After public void close() {
        if (controller != null) controller.pause().stop().destroy();
        HomeDateExit.pending = null;
    }

    private CheckBox check(Part part) {
        ViewGroup rows = page.requireView().findViewById(R.id.home_date_checks);
        return (CheckBox) rows.getChildAt(part.ordinal());
    }

    private GridValueBar slider(String key) {
        RecyclerView list = page.getListView();
        int position = ((PreferenceGroup.PreferencePositionCallback) list.getAdapter()).getPreferenceAdapterPosition(key);
        return list.findViewHolderForAdapterPosition(position).itemView.findViewById(R.id.grid_value_bar);
    }

    private void back() {
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        idle();
    }

    private AlertDialog dialog() {
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(dialog.isShowing());
        return dialog;
    }

    @Test public void discardRevertsTheSessionIncludingFitActionsAndMargins() {
        assertEquals(3f, preview.getWidth() / (float) preview.getHeight(), .02f);
        assertEquals(page.getString(R.string.home_radio_open), page.findPreference(Keys.HOME_RADIO_CLICK).getSummary());
        assertEquals(page.getString(R.string.date_edit_widget), page.findPreference(Keys.HOME_RADIO_LONG_CLICK).getSummary());
        page.findPreference(Keys.HOME_RADIO_FIT_UNIT).performClick();
        page.findPreference(Keys.HOME_RADIO_FIT_FREQUENCY).performClick();
        assertFalse(prefs.getBoolean(Keys.HOME_RADIO_FIT_UNIT, true));
        check(Part.NEXT).performClick();
        idle();
        assertEquals(View.GONE, preview.findViewById(R.id.radio_btn_next).getVisibility());
        page.findPreference(Keys.HOME_RADIO_SPLIT_MARGINS).performClick();
        idle();
        page.findPreference(Keys.HOME_RADIO_CLICK).performClick();
        idle();
        android.widget.ListView actions = dialog().getListView();
        assertEquals(4, actions.getCount());
        actions.performItemClick(actions.getChildAt(0), 0, 0);
        idle();
        assertEquals("none", prefs.getString(Keys.HOME_RADIO_CLICK, null));
        slider(Keys.HOME_RADIO_INNER).onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT,
                new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT));
        idle();
        assertEquals(1, prefs.getInt(Keys.HOME_RADIO_INNER, 0));
        long now = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action,
                    preview.getWidth() * (action == MotionEvent.ACTION_DOWN ? .11f : .45f),
                    preview.getHeight() * .70f, 0);
            preview.dispatchTouchEvent(event);
            event.recycle();
            idle();
        }
        assertTrue(preview.guides().collision(Part.FREQUENCY));
        assertTrue(preview.guides().collision(Part.PREVIOUS));
        TextView frequency = preview.findViewById(R.id.tv_freq);
        assertEquals(android.graphics.Color.BLACK, frequency.getCurrentTextColor());
        assertEquals(android.graphics.Color.RED,
                ((android.graphics.drawable.ColorDrawable) frequency.getBackground()).getColor());
        back();
        assertEquals(page.getString(R.string.home_date_warning),
                ((TextView) dialog().findViewById(android.R.id.message)).getText().toString());
        dialog().getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
        assertTrue(controller.get().isFinishing());
        for (String key : prefs.getAll().keySet()) assertFalse(key, key.startsWith("home_radio_"));
    }

    @Test public void settingsRowKeepsItsSwitchAndReturnsToTheCreatorAfterReset() {
        prefs.edit().putBoolean(Keys.USER_RADIO, false).putInt(Keys.RADIO_SCREEN, 3)
                .putBoolean(Keys.HOME_RADIO_FIT_BAND, false).apply();
        var manager = controller.get().getSupportFragmentManager();
        SettingsFragmentSecond creator = new SettingsFragmentSecond();
        manager.beginTransaction().replace(android.R.id.content, creator).commitNow();
        idle();
        CustomWidgetSwitchPreference row = creator.findPreference(Keys.USER_RADIO);
        assertEquals(creator.getString(R.string.radio_widget_summary), row.getSummary());
        row.performClick();
        idle();
        assertFalse(row.isChecked());
        RadioWidgetFragment editor = (RadioWidgetFragment) manager.findFragmentById(android.R.id.content);
        editor.requireView().findViewById(R.id.bar_order_default).performClick();
        idle();
        dialog().getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
        assertFalse(prefs.contains(Keys.HOME_RADIO_FIT_BAND));
        back();
        assertSame(creator, manager.findFragmentById(android.R.id.content));
        assertEquals(3, prefs.getInt(Keys.RADIO_SCREEN, 0));
    }

    @Test public void centerAndSaveKeepsHiddenItemsAndFitsTheMargins() {
        check(Part.UNIT).performClick();
        idle();
        slider(Keys.HOME_RADIO_OUTER_X).onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT,
                new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT));
        idle();
        back();
        dialog().getButton(DialogInterface.BUTTON_NEUTRAL).performClick();
        idle();
        HomeRadioLayout saved = new HomeRadioLayout(prefs.getString(Keys.HOME_RADIO_LAYOUT, null));
        assertFalse(saved.shown(Part.UNIT));
        assertTrue(saved.valid(1, 0, 0));
    }
}
