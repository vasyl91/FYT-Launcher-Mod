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
import com.android.launcher66.BadgePlace;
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
                Keys.BADGES_OFFSET_TITLE, Keys.BADGES_OFFSET,
                Keys.BADGES_OUTLINE, Keys.BADGES_POPUP_NOTIFICATIONS, Keys.DISPLAY_BADGES_HORIZONTAL,
                Keys.DISPLAY_BADGES_VERTICAL}) {
            assertNotNull(key + " is a row of the screen", screen.findPreference(key));
        }
        // Each place has a category of its own with its two colours, a bar's below the switch of its badges
        for (BadgePlace place : BadgePlace.values()) {
            androidx.preference.PreferenceGroup rows = screen.findPreference(place.fillKey).getParent();
            boolean bar = place.ordinal() >= BadgePlace.HORIZONTAL_BAR.ordinal();
            assertEquals(place.name(), bar ? 3 : 2, rows.getPreferenceCount());
            if (bar) assertTrue(rows.getPreference(0) instanceof androidx.preference.TwoStatePreference);
            assertEquals(place.fillKey, rows.getPreference(rows.getPreferenceCount() - 2).getKey());
            assertEquals(place.numberKey, rows.getPreference(rows.getPreferenceCount() - 1).getKey());
        }
        assertTrue(prefs().getBoolean(Keys.BADGES_ENABLED, true));
        // "Notifications in popup menu" (round 35): a switch, on by default, the last row above the places
        androidx.preference.TwoStatePreference popup = screen.findPreference(Keys.BADGES_POPUP_NOTIFICATIONS);
        assertTrue(popup.isChecked());
        androidx.preference.PreferenceGroup section = popup.getParent();
        assertEquals(screen.findPreference(BadgePlace.HOME.fillKey).getParent(),
                section.getPreference(section.getPreferenceCount() - BadgePlace.values().length));
        assertEquals(popup, section.getPreference(section.getPreferenceCount() - BadgePlace.values().length - 1));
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
                Keys.BADGES_OFFSET, BadgePlace.HOME.fillKey, BadgePlace.DRAWER.numberKey, Keys.BADGES_OUTLINE,
                Keys.BADGES_POPUP_NOTIFICATIONS, BadgePlace.VERTICAL_BAR.fillKey,
                Keys.DISPLAY_BADGES_HORIZONTAL, Keys.DISPLAY_BADGES_VERTICAL}) {
            Preference row = screen.findPreference(key);
            assertNotNull(row);
            assertTrue(row.isVisible());
            assertFalse(key + " does not respond", row.isEnabled());
        }
        assertTrue("the switch itself does", screen.findPreference(Keys.BADGES_ENABLED).isEnabled());
        controller.pause().stop().destroy();
    }

    /** The colours of a bar's badges have nothing to act on while its icons show none (the owner, 2026-12-25). */
    @Test
    public void theColoursOfABarFollowItsSwitch() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putInt(Keys.BADGES_COLOR, 0xff00ff00).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        NotificationBadgesFragment screen = open(controller);
        assertFalse("the common colour is each place's own now", prefs().contains(Keys.BADGES_COLOR));
        assertEquals(0xff00ff00, prefs().getInt(BadgePlace.DRAWER.fillKey, 0));
        assertTrue(screen.findPreference(BadgePlace.HOME.fillKey).isEnabled());
        assertTrue(screen.findPreference(BadgePlace.DRAWER.numberKey).isEnabled());
        assertFalse(screen.findPreference(BadgePlace.HORIZONTAL_BAR.fillKey).isEnabled());

        screen.findPreference(Keys.DISPLAY_BADGES_HORIZONTAL).performClick();
        layOut(screen);
        assertTrue(screen.findPreference(BadgePlace.HORIZONTAL_BAR.fillKey).isEnabled());
        assertTrue(screen.findPreference(BadgePlace.HORIZONTAL_BAR.numberKey).isEnabled());
        assertFalse(screen.findPreference(BadgePlace.VERTICAL_BAR.fillKey).isEnabled());

        screen.findPreference(Keys.BADGES_ENABLED).performClick();
        assertFalse(screen.findPreference(BadgePlace.HORIZONTAL_BAR.fillKey).isEnabled());
        assertFalse(screen.findPreference(BadgePlace.HOME.numberKey).isEnabled());
        controller.pause().stop().destroy();
    }

    /** One preview with the name of its place; a tap on the icon goes through the places with badges (the owner, 2026-12-25). */
    @Test
    public void aTapOnTheIconOfThePreviewGoesToTheNextPlaceWithBadges() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        NotificationBadgesFragment screen = open(controller);
        String home = screen.getString(R.string.badges_place_home);
        String drawer = screen.getString(R.string.all_apps_category);
        String horizontal = screen.getString(R.string.badges_place_horizontal);
        assertEquals(home, place(screen));
        // The plain small text of the theme is black, on the dark page of the settings
        android.view.ViewGroup preview = (android.view.ViewGroup) screen.requireView()
                .findViewById(R.id.badge_preview_icon).getParent();
        for (int i = 1; i < preview.getChildCount(); i++) {
            android.widget.TextView text = (android.widget.TextView) preview.getChildAt(i);
            assertTrue(text.getText() + " can be read",
                    androidx.core.graphics.ColorUtils.calculateLuminance(text.getCurrentTextColor()) > 0.3);
        }
        assertEquals(drawer, tap(screen));
        assertEquals("a bar without badges is passed over", home, tap(screen));

        // A place that is changed comes into the preview, so the change is seen
        screen.findPreference(Keys.DISPLAY_BADGES_HORIZONTAL).performClick();
        assertEquals(horizontal, place(screen));
        assertEquals(home, tap(screen));
        prefs().edit().putInt(BadgePlace.DRAWER.numberKey, 0xff00ff00).commit();
        assertEquals(drawer, place(screen));
        prefs().edit().putInt(BadgePlace.VERTICAL_BAR.fillKey, 0xff00ff00).commit();
        assertEquals("a bar without badges does not", drawer, place(screen));

        assertEquals(horizontal, tap(screen));
        screen.findPreference(Keys.DISPLAY_BADGES_HORIZONTAL).performClick();
        assertEquals("a bar that has no badges any more gives way", home, place(screen));
        controller.pause().stop().destroy();
    }

    /** With the badges off the preview is dimmed as the rows below, and a tap does nothing. */
    @Test
    public void thePreviewDoesNotRespondWhileTheBadgesAreOff() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.BADGES_ENABLED, false).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        NotificationBadgesFragment screen = open(controller);
        layOut(screen);
        assertFalse(screen.requireView().findViewById(R.id.badge_preview_icon).isEnabled());
        screen.findPreference(Keys.BADGES_ENABLED).performClick();
        layOut(screen);
        assertTrue(screen.requireView().findViewById(R.id.badge_preview_icon).isEnabled());
        controller.pause().stop().destroy();
    }

    /** The place outlives a turn of the screen. */
    @Test
    public void thePlaceOfThePreviewIsKeptWhenTheScreenIsMadeAgain() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        NotificationBadgesFragment screen = open(controller);
        String drawer = tap(screen);
        android.os.Bundle state = new android.os.Bundle();
        screen.getPreferenceScreen().saveHierarchyState(state);
        NotificationBadgesFragment again = open(controller);
        assertEquals(again.getString(R.string.badges_place_home), place(again));
        again.getPreferenceScreen().restoreHierarchyState(state);
        ((BadgePreviewPreference) again.findPreference(Keys.BADGES_PREVIEW)).setVisible(false);
        again.findPreference(Keys.BADGES_PREVIEW).setVisible(true);
        assertEquals(drawer, place(again));
        controller.pause().stop().destroy();
    }

    private static String place(NotificationBadgesFragment screen) {
        layOut(screen);
        return ((android.widget.TextView) screen.requireView().findViewById(R.id.badge_preview_name)).getText().toString();
    }

    private static String tap(NotificationBadgesFragment screen) {
        layOut(screen);
        screen.requireView().findViewById(R.id.badge_preview_icon).performClick();
        return place(screen);
    }

    private static void layOut(NotificationBadgesFragment screen) {
        ShadowLooper.idleMainLooper();
        androidx.recyclerview.widget.RecyclerView list = screen.getListView();
        list.setItemAnimator(null);
        list.measure(android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(4000, android.view.View.MeasureSpec.EXACTLY));
        list.layout(0, 0, 1000, 4000);
        ShadowLooper.idleMainLooper();
    }

    /** The picker stores the colour of its own row, also when a turn of the screen made it again. */
    @Test
    public void aPickedColourIsThatOfItsPlaceAndItsMarkFollows() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).commit();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        NotificationBadgesFragment screen = open(controller);
        layOut(screen);
        int accent = com.android.launcher66.ThemeAccent.color(screen.requireContext());
        assertEquals(Integer.valueOf(accent), mark(screen, BadgePlace.DRAWER.fillKey));
        screen.findPreference(BadgePlace.DRAWER.fillKey).performClick();
        ShadowLooper.idleMainLooper();
        com.android.launcher66.colorpicker.ColorPicker picker =
                ColorPickerTargets.find(screen.getParentFragmentManager(), ColorPickerTargets.TAG_BADGE);
        assertEquals(BadgePlace.DRAWER.fillKey, picker.storeKey());
        ColorPickerTargets.rebind(screen.getParentFragmentManager(), prefs(), screen.requireContext());
        picker.requireView().findViewById(R.id.okColorButton).performClick();
        prefs().edit().putInt(BadgePlace.DRAWER.fillKey, 0xff123456).commit();
        layOut(screen);
        assertEquals(Integer.valueOf(0xff123456), mark(screen, BadgePlace.DRAWER.fillKey));
        assertEquals(Integer.valueOf(accent), mark(screen, BadgePlace.HOME.fillKey));
        controller.pause().stop().destroy();
    }

    private static Integer mark(NotificationBadgesFragment screen, String key) {
        return ColorMarkViewTest.mark(screen, key);
    }

    /** "Restore defaults" (the owner, 2026-12-24): asks first, then every row of the page is as on a new launcher. */
    @Test
    public void restoreDefaultsTakesEveryRowBackOnceConfirmed() {
        prefs().edit().clear().putBoolean(Keys.BADGES_ENABLED, false).putString(Keys.BADGES_POSITION, "bottom_left")
                .putInt(Keys.BADGES_SIZE_PERCENT, BadgeGeometry.MAX_PERCENT).putInt(Keys.BADGES_CORNER, 100)
                .putFloat(Keys.BADGES_OFFSET, 0.5f).putInt(BadgePlace.HOME.fillKey, 0xff00ff00)
                .putInt(BadgePlace.VERTICAL_BAR.numberKey, 0xff00ff00)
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
        for (BadgePlace place : BadgePlace.values()) {
            assertFalse(place.fillKey, prefs().contains(place.fillKey));
            assertFalse(place.numberKey, prefs().contains(place.numberKey));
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
