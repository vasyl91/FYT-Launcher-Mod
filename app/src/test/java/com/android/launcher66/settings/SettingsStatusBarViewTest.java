package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.SharedPreferences;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.WindowInsetsController;

import androidx.core.graphics.Insets;
import androidx.core.view.WindowInsetsCompat;
import androidx.preference.PreferenceManager;

import com.android.launcher66.StatusBarPeek;
import com.android.launcher66.TestLauncherApplication;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * "Show notification bar" off counts in the settings too (the owner, 2026-12-14, D-144): the bar is hidden there, the
 * pages keep no room for it, a change in "System bars" counts at once, "Stock layout" shows it, and a swipe up under a
 * bar shown for a while hides it without a tap on the row under the finger.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w2000dp-h1200dp-land-mdpi")
public class SettingsStatusBarViewTest {

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static SharedPreferences prefs() {
        return PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
    }

    private static SettingsActivity open() {
        SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        return activity;
    }

    private static WindowInsetsController controller(SettingsActivity activity) {
        return activity.getWindow().getDecorView().getWindowInsetsController();
    }

    @Test
    public void aHiddenBarIsHiddenInTheSettingsTooAndAChangeCountsAtOnce() {
        prefs().edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean("show_status_bar", false).apply();
        SettingsActivity activity = open();

        assertTrue(activity.statusBarHiddenByUser());
        assertEquals("no room for it", 0, activity.statusBarRoom());
        assertEquals("a swipe brings it for a while", WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE,
                controller(activity).getSystemBarsBehavior());

        prefs().edit().putBoolean("show_status_bar", true).apply();
        idle();
        assertFalse(activity.statusBarHiddenByUser());
        assertEquals(activity.getStatusBarHeight(), activity.statusBarRoom());
    }

    @Test
    public void theStockLayoutShowsTheBar() {
        prefs().edit().putBoolean(Keys.USER_LAYOUT, false).putBoolean("show_status_bar", false).apply();
        SettingsActivity activity = open();

        assertFalse(activity.statusBarHiddenByUser());
        assertEquals(activity.getStatusBarHeight(), activity.statusBarRoom());
    }

    @Test
    public void theContentKeepsNoRoomForAHiddenBar() {
        WindowInsetsCompat insets = new WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 63, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 48))
                .build();
        WindowInsetsCompat hidden = SettingsStatusBar.withoutStatusBar(insets, true);
        assertEquals(0, hidden.getInsets(WindowInsetsCompat.Type.systemBars()).top);
        assertEquals("the navigation bar's room stays", 48, hidden.getInsets(WindowInsetsCompat.Type.systemBars()).bottom);
        assertSame(insets, SettingsStatusBar.withoutStatusBar(insets, false));
    }

    @Test
    public void aSwipeUpUnderTheShownBarHidesItAndNoRowGetsIt() {
        prefs().edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean("show_status_bar", false).apply();
        SettingsActivity activity = open();
        StatusBarPeek peek = activity.statusBar().peek();
        peek.peek("test");
        assertTrue(peek.peeking());
        int under = peek.surfaceBottom() - 5;

        long t = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 300, under, 0);
        MotionEvent move = MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_MOVE, 301, under - 60, 0);
        MotionEvent up = MotionEvent.obtain(t, t + 60, MotionEvent.ACTION_UP, 301, under - 80, 0);
        assertEquals(StatusBarPeek.Touch.PASS, activity.statusBar().filterTouch(down));
        assertEquals(StatusBarPeek.Touch.CANCEL, activity.statusBar().filterTouch(move));
        assertEquals(StatusBarPeek.Touch.SWALLOW, activity.statusBar().filterTouch(up));
        idle();
        assertFalse("hidden at once", peek.peeking());
        down.recycle();
        move.recycle();
        up.recycle();
    }
}
