package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;

/** Last measured vertical bar sizes. A view can be created before Android has read LauncherPrefs. */
final class BarLayoutPrefs {
    private final Map<String, Integer> early = new HashMap<>();
    private SharedPreferences ready;

    static BarLayoutPrefs of(Context context) {
        Context app = context.getApplicationContext();
        return app instanceof LauncherApplication launcher ? launcher.barLayoutPrefs : new BarLayoutPrefs();
    }

    /** Startup worker only. Opening SharedPreferences starts the read but does not wait for it. */
    void preload(SharedPreferences prefs) {
        prefs.contains(Launcher.EvenVerticalLayoutManager.KEY_CAPACITY_PORT);
        synchronized (this) {
            if (!early.isEmpty()) {
                SharedPreferences.Editor editor = prefs.edit();
                early.forEach((key, value) -> update(editor, key, value));
                editor.apply();
                early.clear();
            }
            ready = prefs;
        }
    }

    synchronized int get(String key, int fallback) {
        if (ready == null) {
            Integer value = early.get(key);
            return value == null ? fallback : value;
        }
        try {
            return ready.getInt(key, fallback);
        } catch (ClassCastException badSetting) {
            return fallback;
        }
    }

    synchronized void put(String key, int value) {
        if (ready == null) {
            early.put(key, value);
        } else {
            ready.edit().putInt(key, value).apply();
        }
    }

    synchronized void remove(String... keys) {
        if (ready == null) {
            for (String key : keys) early.put(key, null);
        } else {
            SharedPreferences.Editor editor = ready.edit();
            for (String key : keys) editor.remove(key);
            editor.apply();
        }
    }

    private static void update(SharedPreferences.Editor editor, String key, Integer value) {
        if (value == null) editor.remove(key);
        else editor.putInt(key, value);
    }
}
