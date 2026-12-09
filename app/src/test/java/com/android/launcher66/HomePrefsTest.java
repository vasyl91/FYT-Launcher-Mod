package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import com.android.launcher66.settings.Keys;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * The preferences the home screen reads (HomePrefs, D-131): with "Stock layout" every setting of the creator gives the
 * default, whatever is stored, in a read and in a listener's callback alike; the launcher's other settings, writing and
 * what is stored are as they are.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class HomePrefsTest {

    private SharedPreferences mStored;

    @Before
    public void setUp() {
        mStored = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        mStored.edit().clear()
                .putBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, true)
                .putString(Keys.START_PAGE, "3")
                .putBoolean(Keys.PIP_FIRST, true)
                .putStringSet("drawer_tabs", new HashSet<>(Collections.singleton("a tab")))
                .putBoolean(Keys.BADGES_ENABLED, true)
                .commit();
    }

    private HomePrefs home() {
        return HomePrefs.of(RuntimeEnvironment.getApplication());
    }

    @Test
    public void theStockLayoutReadsTheCreatorsDefaults() {
        mStored.edit().putBoolean(Keys.USER_LAYOUT, false).commit();
        HomePrefs prefs = home();
        assertFalse(prefs.creatorOn());
        assertFalse(prefs.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false));
        assertEquals("1", prefs.getString(Keys.START_PAGE, "1"));
        assertFalse("a PiP row (app:key)", prefs.getBoolean(Keys.PIP_FIRST, false));
        assertNull(prefs.getStringSet("drawer_tabs", null));
        assertFalse(prefs.contains(Keys.AUTO_HIDE_HORIZONTAL_BAR));
        // the launcher's own settings, and the switch itself
        assertTrue(prefs.getBoolean(Keys.BADGES_ENABLED, false));
        assertTrue(prefs.contains(Keys.USER_LAYOUT));
        // what is stored stays, for the creator to find again
        assertTrue(mStored.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false));
        assertTrue(prefs.getAll().containsKey(Keys.AUTO_HIDE_HORIZONTAL_BAR));
    }

    @Test
    public void withTheCreatorOnEverythingIsAsStored() {
        mStored.edit().putBoolean(Keys.USER_LAYOUT, true).commit();
        HomePrefs prefs = home();
        assertTrue(prefs.creatorOn());
        assertTrue(prefs.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false));
        assertEquals("3", prefs.getString(Keys.START_PAGE, "1"));
        assertTrue(prefs.getBoolean(Keys.PIP_FIRST, false));
        assertEquals(Collections.singleton("a tab"), prefs.getStringSet("drawer_tabs", null));
    }

    @Test
    public void writingGoesToTheStoredPreferences() {
        mStored.edit().putBoolean(Keys.USER_LAYOUT, false).commit();
        home().edit().putBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false).commit();
        assertFalse(mStored.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, true));
        HomePrefs prefs = home();
        assertSame("already gated", prefs, HomePrefs.wrap(prefs));
    }

    @Test
    public void aListenerReadsTheGatedPreferencesAndAnotherInstanceUnregistersIt() {
        mStored.edit().putBoolean(Keys.USER_LAYOUT, false).commit();
        final Set<String> seen = new HashSet<>();
        SharedPreferences.OnSharedPreferenceChangeListener listener = (prefs, key) -> {
            seen.add(key + "=" + prefs.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false));
        };
        // registered on one instance that is let go at once, as BadgeModel does
        home().registerOnSharedPreferenceChangeListener(listener);
        mStored.edit().putBoolean("home_prefs_test_key", true).commit();
        assertEquals(Collections.singleton("home_prefs_test_key" + "=false"), seen);

        home().unregisterOnSharedPreferenceChangeListener(listener);
        seen.clear();
        mStored.edit().putBoolean("home_prefs_test_key", false).commit();
        assertTrue(seen.isEmpty());
    }
}
