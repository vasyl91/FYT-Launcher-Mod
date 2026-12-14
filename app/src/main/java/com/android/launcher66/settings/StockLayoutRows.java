package com.android.launcher66.settings;

import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import com.android.launcher66.HomePrefs;

/**
 * Rows of the first screen that only the layout creator has (the owner, 2026-12-14): with "Stock layout" the launcher
 * gets the basic look only, so "Icon appearance", "Popup menu", "Notification badges" and "Own OpenWeather API key" are
 * hidden, and come back as soon as "Layout type" is the user's layout again. What they set is not read with the stock
 * layout either (CreatorKeys.FIRST_SCREEN, BadgeStyle.enabled()); their stored values are kept.
 */
final class StockLayoutRows {
    static final String[] KEYS = {"icon_appearance", "popup_editor", Keys.NOTIFICATION_BADGES, Keys.OPENWEATHER_API_KEY};

    private StockLayoutRows() {}

    /** Shows the rows of {@code screen} for the layout type now and whenever it changes while the screen lives. */
    static void bind(PreferenceFragmentCompat screen) {
        if (screen.findPreference(KEYS[0]) == null) return;
        SharedPreferences prefs = HomePrefs.of(screen.requireContext());
        show(screen, prefs.getBoolean(Keys.USER_LAYOUT, false));
        // Held by the observer, which the screen's lifecycle holds: the preferences keep their listeners weakly
        SharedPreferences.OnSharedPreferenceChangeListener changes = (p, key) -> {
            if (Keys.USER_LAYOUT.equals(key)) show(screen, p.getBoolean(Keys.USER_LAYOUT, false));
        };
        prefs.registerOnSharedPreferenceChangeListener(changes);
        screen.getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override public void onDestroy(@NonNull LifecycleOwner owner) {
                prefs.unregisterOnSharedPreferenceChangeListener(changes);
            }
        });
    }

    static void show(PreferenceFragmentCompat screen, boolean userLayout) {
        for (String key : KEYS) {
            Preference row = screen.findPreference(key);
            if (row != null) row.setVisible(userLayout);
        }
    }
}
