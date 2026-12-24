package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import androidx.fragment.app.FragmentManager;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;

import com.android.launcher66.BadgeGeometry;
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
 * The screen "Notification badges" (H2): its rows are in the order the owner gave, the defaults are the ones of the brief,
 * and with the first switch off every row below it is dimmed but there.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w1080dp-h2340dp-port-mdpi")
public class NotificationBadgesFragmentTest {

    private static SharedPreferences prefs() {
        return PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
    }

    private static NotificationBadgesFragment open(ActivityController<SettingsActivity> controller) {
        FragmentManager manager = controller.get().getSupportFragmentManager();
        NotificationBadgesFragment screen = new NotificationBadgesFragment();
        manager.beginTransaction().replace(android.R.id.content, screen).commitNow();
        ShadowLooper.idleMainLooper();
        return screen;
    }

    @Test
    public void theRowsAreThereWithTheDefaultsOfTheBrief() {
        prefs().edit().clear().commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        NotificationBadgesFragment screen = open(controller);
        for (String key : new String[] {Keys.BADGES_ENABLED, Keys.BADGES_PREVIEW, Keys.BADGES_POSITION,
                Keys.BADGES_SIZE_TITLE, Keys.BADGES_SIZE_PERCENT, Keys.BADGES_CORNER,
                Keys.BADGES_OFFSET_TITLE, Keys.BADGES_OFFSET, Keys.BADGES_COLOR,
                Keys.BADGES_OUTLINE, Keys.BADGES_POPUP_NOTIFICATIONS, Keys.DISPLAY_BADGES_HORIZONTAL,
                Keys.DISPLAY_BADGES_VERTICAL}) {
            assertNotNull(key + " is a row of the screen", screen.findPreference(key));
        }
        assertTrue(prefs().getBoolean(Keys.BADGES_ENABLED, true));
        // "Notifications in popup menu" (round 35): a switch, on by default, the last row of the section
        androidx.preference.TwoStatePreference popup = screen.findPreference(Keys.BADGES_POPUP_NOTIFICATIONS);
        assertTrue(popup.isChecked());
        androidx.preference.PreferenceGroup section = popup.getParent();
        assertEquals(Keys.DISPLAY_BADGES_VERTICAL,
                section.getPreference(section.getPreferenceCount() - 1).getKey());
        androidx.preference.ListPreference position = screen.findPreference(Keys.BADGES_POSITION);
        assertEquals("top_right", position.getValue());
        assertEquals(4, position.getEntries().length);
        // the size is a slider from MIN_PERCENT to MAX_PERCENT per cent (20 to 40), and its default is inside that range
        assertTrue(screen.findPreference(Keys.BADGES_SIZE_PERCENT) instanceof BadgeSizeSeekBarPreference);
        assertTrue("the default size is inside the slider's range",
                BadgeGeometry.DEFAULT_PERCENT >= BadgeGeometry.MIN_PERCENT
                        && BadgeGeometry.DEFAULT_PERCENT <= BadgeGeometry.MAX_PERCENT);
        controller.pause().stop().destroy();
    }

    @Test
    public void withTheBadgesOffEveryRowBelowTheSwitchIsDimmedAndStillThere() {
        prefs().edit().clear().putBoolean(Keys.BADGES_ENABLED, false).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        NotificationBadgesFragment screen = open(controller);
        for (String key : new String[] {Keys.BADGES_POSITION, Keys.BADGES_SIZE_PERCENT, Keys.BADGES_CORNER,
                Keys.BADGES_OFFSET, Keys.BADGES_COLOR, Keys.BADGES_OUTLINE, Keys.BADGES_POPUP_NOTIFICATIONS, 
                Keys.DISPLAY_BADGES_HORIZONTAL, Keys.DISPLAY_BADGES_VERTICAL}) {
            Preference row = screen.findPreference(key);
            assertNotNull(row);
            assertTrue(row.isVisible());
            assertFalse(key + " does not respond", row.isEnabled());
        }
        assertTrue("the switch itself does", screen.findPreference(Keys.BADGES_ENABLED).isEnabled());
        controller.pause().stop().destroy();
    }

    /** "Restore defaults" (the owner, 2026-12-24): asks first, then every row of the page is as on a new launcher. */
    @Test
    public void restoreDefaultsTakesEveryRowBackOnceConfirmed() {
        prefs().edit().clear().putBoolean(Keys.BADGES_ENABLED, false).putString(Keys.BADGES_POSITION, "bottom_left")
                .putInt(Keys.BADGES_SIZE_PERCENT, BadgeGeometry.MAX_PERCENT).putInt(Keys.BADGES_CORNER, 100)
                .putFloat(Keys.BADGES_OFFSET, 0.5f).putInt(Keys.BADGES_COLOR, 0xff00ff00)
                .putBoolean(Keys.BADGES_OUTLINE, true).putBoolean(Keys.BADGES_POPUP_NOTIFICATIONS, false)
                .putBoolean(Keys.DISPLAY_BADGES_HORIZONTAL, true).putBoolean(Keys.DISPLAY_BADGES_VERTICAL, true)
                .putString("another_setting", "kept").commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        NotificationBadgesFragment screen = open(controller);
        android.view.View restore = screen.requireView().findViewById(com.android.launcher66.R.id.popup_restore);
        assertEquals(android.view.View.VISIBLE, restore.getVisibility());

        restore.performClick();
        androidx.appcompat.app.AlertDialog question =
                (androidx.appcompat.app.AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog();
        question.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("bottom_left", prefs().getString(Keys.BADGES_POSITION, ""));
        assertFalse(prefs().getBoolean(Keys.BADGES_ENABLED, true));

        restore.performClick();
        ((androidx.appcompat.app.AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog())
                .getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        for (String key : new String[] {Keys.BADGES_SIZE_PERCENT, Keys.BADGES_CORNER, Keys.BADGES_OFFSET,
                Keys.BADGES_COLOR}) {
            assertFalse(key, prefs().contains(key));
        }
        assertEquals("top_right", prefs().getString(Keys.BADGES_POSITION, ""));
        assertTrue(prefs().getBoolean(Keys.BADGES_ENABLED, false));
        assertFalse(prefs().getBoolean(Keys.BADGES_OUTLINE, true));
        assertTrue(prefs().getBoolean(Keys.BADGES_POPUP_NOTIFICATIONS, false));
        assertFalse(prefs().getBoolean(Keys.DISPLAY_BADGES_HORIZONTAL, true));
        assertFalse(prefs().getBoolean(Keys.DISPLAY_BADGES_VERTICAL, true));
        assertEquals("kept", prefs().getString("another_setting", ""));
        assertTrue("the rows respond again", screen.findPreference(Keys.BADGES_SIZE_PERCENT).isEnabled());
        controller.pause().stop().destroy();
    }

    @Test
    public void theBadgeSettingsAreNotTheCreators() {
        // CreatorKeys has none of them: the badges work with the stock layout too
        for (String key : new String[] {Keys.BADGES_ENABLED, Keys.BADGES_POSITION, Keys.BADGES_SIZE_PERCENT,
                Keys.BADGES_OFFSET, Keys.BADGES_CORNER, Keys.BADGES_COLOR, Keys.BADGES_OUTLINE,
                Keys.BADGES_POPUP_NOTIFICATIONS, Keys.DISPLAY_BADGES_HORIZONTAL, 
                Keys.DISPLAY_BADGES_VERTICAL}) {
            assertFalse(key, com.android.launcher66.CreatorKeys.contains(key));
        }
    }
}
