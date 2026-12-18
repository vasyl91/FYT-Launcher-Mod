package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.preference.PreferenceManager;
import com.android.launcher66.settings.Keys;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * "Stock layout" gets the basic look only (the owner, 2026-12-14): the icon theme and shape, the popup menu's look and
 * actions, the badges and the own OpenWeather key are not read with it, and come back with the user's layout.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class StockLayoutLookTest {

    private static SharedPreferences stored(boolean userLayout) {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, userLayout)
                .putString("icon_pack", "com.example.pack").putString("icon_shape", "Teardrop")
                .putBoolean("themed_icons", true).putBoolean(Keys.ICON_SHAPE_HORIZONTAL_BAR, true)
                .putInt(PopupAppearance.TEXT_COLOR, 0xffaa1100).putInt("popup_color", 0xff123456).putInt("popup_radius", 3)
                .putBoolean(PopupAction.STORE.key(false), true).putBoolean(PopupAction.UNINSTALL.key(true), false)
                .putString(Keys.OPENWEATHER_API_KEY, "own-key").putBoolean(Keys.BADGES_ENABLED, true).commit();
        return prefs;
    }

    @Test public void theStockLayoutReadsTheDefaults() {
        stored(false);
        HomePrefs home = HomePrefs.of(RuntimeEnvironment.getApplication());
        assertEquals("", home.getString("icon_pack", ""));
        assertEquals("Default", home.getString("icon_shape", "Default"));
        assertFalse(home.getBoolean("themed_icons", false));
        assertFalse(home.getBoolean(Keys.ICON_SHAPE_HORIZONTAL_BAR, false));
        assertFalse(home.contains("popup_color"));
        assertFalse(home.contains(PopupAppearance.TEXT_COLOR));
        assertEquals(12, home.getInt("popup_radius", 12));
        assertFalse(PopupAction.STORE.enabled(home, false));
        assertTrue("the drawer's Uninstall is on by default", PopupAction.UNINSTALL.enabled(home, true));
        assertEquals("", home.getString(Keys.OPENWEATHER_API_KEY, ""));
        assertFalse(BadgeStyle.enabled(home));
        assertFalse(BadgeStyle.load(RuntimeEnvironment.getApplication()).enabled);
    }

    @Test public void theUsersLayoutReadsWhatIsStored() {
        stored(true);
        HomePrefs home = HomePrefs.of(RuntimeEnvironment.getApplication());
        assertEquals("Teardrop", home.getString("icon_shape", "Default"));
        assertTrue(home.getBoolean(Keys.ICON_SHAPE_HORIZONTAL_BAR, false));
        assertEquals(0xff123456, home.getInt("popup_color", 0));
        assertEquals(0xffaa1100, home.getInt(PopupAppearance.TEXT_COLOR, 0));
        assertTrue(PopupAction.STORE.enabled(home, false));
        assertFalse(PopupAction.UNINSTALL.enabled(home, true));
        assertEquals("own-key", home.getString(Keys.OPENWEATHER_API_KEY, ""));
        assertTrue(BadgeStyle.enabled(home));
    }

    /** The names and pictures of "Edit shortcut" are the user layout's as well (the owner, 2026-12-14). */
    @Test public void editedNamesOnlyWithTheUsersLayout() {
        Context context = RuntimeEnvironment.getApplication();
        ShortcutInfo shortcut = new ShortcutInfo();
        shortcut.id = 42;
        shortcut.title = "Maps";
        AppInfo app = new AppInfo();
        app.title = "Music";
        app.componentName = new android.content.ComponentName("com.example.music", "com.example.music.Main");
        for (boolean userLayout : new boolean[]{false, true}) {
            stored(userLayout).edit().putString("shortcut_style_42_label", "Navigation")
                    .putString("shortcut_style_42_mode", "original")
                    .putString(ShortcutEditor.key(app.componentName) + "label", "Radio").commit();
            HomePrefs home = HomePrefs.of(context);
            assertEquals(userLayout ? "Navigation" : "Maps", ShortcutEditor.label(context, shortcut).toString());
            assertEquals(userLayout ? "Radio" : "Music", ShortcutEditor.label(context, app).toString());
            assertEquals(userLayout ? "original" : "", home.getString("shortcut_style_42_mode", ""));
        }
    }

    @Test public void everyPopupActionIsTheCreators() {
        for (PopupAction action : PopupAction.values()) {
            for (boolean drawer : new boolean[]{false, true}) {
                assertTrue(action.key(drawer), CreatorKeys.contains(action.key(drawer)));
            }
        }
    }

    @Test public void theBadgesNeedTheirSwitchAndTheCreator() {
        assertTrue(BadgeStyle.enabled(true, true));
        assertFalse(BadgeStyle.enabled(true, false));
        assertFalse(BadgeStyle.enabled(false, true));
    }
}
