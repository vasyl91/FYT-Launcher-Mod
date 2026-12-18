package com.android.launcher66;

import android.content.SharedPreferences;

import com.android.launcher66.settings.Keys;

/** A shortcut on a launcher page (including folders and opted-in bars), or an app in the drawer.
 * The old shared settings are read-only defaults. Neither editor ever writes the other's defaults. */
public enum IconTarget {
    HOME("home_"), DRAWER("drawer_");

    public final String packKey, themedKey, shapeKey, reshapeKey;

    IconTarget(String prefix) {
        packKey = prefix + "icon_pack";
        themedKey = prefix + "themed_icons";
        shapeKey = prefix + "icon_shape";
        reshapeKey = prefix + Keys.ICON_RESHAPE_LEGACY;
    }

    public boolean owns(String key) {
        return packKey.equals(key) || themedKey.equals(key) || shapeKey.equals(key) || reshapeKey.equals(key);
    }

    public String pack(SharedPreferences prefs) {
        return prefs.getString(packKey, prefs.getString("icon_pack", ""));
    }

    public boolean themed(SharedPreferences prefs) {
        return prefs.getBoolean(themedKey, prefs.getBoolean("themed_icons", false));
    }

    public String shape(SharedPreferences prefs) {
        return prefs.getString(shapeKey, prefs.getString("icon_shape", LegacyIcons.NONE));
    }

    public boolean reshape(SharedPreferences prefs) {
        return prefs.getBoolean(reshapeKey, prefs.getBoolean(Keys.ICON_RESHAPE_LEGACY, LegacyIcons.RESHAPE_BY_DEFAULT));
    }

    public void select(SharedPreferences prefs, String pack, boolean themed) {
        prefs.edit().putString(packKey, pack).putBoolean(themedKey, themed).apply();
    }

    public String signature(SharedPreferences prefs) {
        String pack = pack(prefs);
        return pack + ":" + themed(prefs) + ":" + shape(prefs) + ":" + reshape(prefs)
                + ":" + (pack.isEmpty() ? 0 : IconThemes.packRevision(pack));
    }
}
