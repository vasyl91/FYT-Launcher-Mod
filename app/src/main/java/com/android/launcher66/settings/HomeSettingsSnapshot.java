package com.android.launcher66.settings;

import java.util.HashMap;
import java.util.Map;

/**
 * An unchanged visit to the main settings page leaves the home and its bar windows in place.
 * Log capture and automatic sun data can write preferences during a visit without changing the
 * home. Treat any other change, including removing a key or adding a new setting, as a refresh.
 */
final class HomeSettingsSnapshot {
    private final Map<String, ?> initial;

    HomeSettingsSnapshot(Map<String, ?> values) {
        initial = relevant(values);
    }

    boolean changed(Map<String, ?> values) {
        return !initial.equals(relevant(values));
    }

    private static Map<String, ?> relevant(Map<String, ?> values) {
        Map<String, ?> copy = new HashMap<>(values);
        copy.keySet().removeIf(key -> key.startsWith("logcat_") || Keys.BOOT_LOGCAT.equals(key)
                || key.startsWith("sunApi") || "sunrise".equals(key) || "sunset".equals(key)
                || "latiude".equals(key) || "longitude".equals(key));
        return copy;
    }
}
