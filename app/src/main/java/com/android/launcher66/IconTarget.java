package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;

import com.android.launcher66.settings.Keys;

/** A shortcut on a launcher page (including folders and opted-in bars), or an app in the drawer.
 * The old shared settings are read-only defaults. Neither editor ever writes the other's defaults. */
public enum IconTarget {
    HOME("home_"), DRAWER("drawer_");

    public final String packKey, themedKey, variantKey, shapeKey, reshapeKey;
    private final String colorsPrefix;

    IconTarget(String prefix) {
        packKey = prefix + "icon_pack";
        themedKey = prefix + "themed_icons";
        variantKey = prefix + "icon_variant";
        colorsPrefix = prefix + "icon_colors:";
        shapeKey = prefix + "icon_shape";
        reshapeKey = prefix + Keys.ICON_RESHAPE_LEGACY;
    }

    public boolean owns(String key) {
        return packKey.equals(key) || themedKey.equals(key) || variantKey.equals(key)
                || shapeKey.equals(key) || reshapeKey.equals(key) || (key != null && key.startsWith(colorsPrefix));
    }

    public String pack(SharedPreferences prefs) {
        return prefs.getString(packKey, prefs.getString("icon_pack", ""));
    }

    public boolean themed(SharedPreferences prefs) {
        return prefs.getBoolean(themedKey, prefs.getBoolean("themed_icons", false));
    }

    public IconVariant variant(SharedPreferences prefs) {
        if (themed(prefs)) return IconVariant.MATERIAL;
        String value = prefs.getString(variantKey, "");
        for (IconVariant variant : IconVariant.values()) if (variant.name().equals(value)) return variant;
        return IconVariant.STANDARD;
    }

    public String shape(SharedPreferences prefs) {
        return prefs.getString(shapeKey, prefs.getString("icon_shape", LegacyIcons.NONE));
    }

    public boolean reshape(SharedPreferences prefs) {
        return prefs.getBoolean(reshapeKey, prefs.getBoolean(Keys.ICON_RESHAPE_LEGACY, LegacyIcons.RESHAPE_BY_DEFAULT));
    }

    public void select(SharedPreferences prefs, String pack, boolean themed) {
        select(prefs, pack, themed ? IconVariant.MATERIAL : IconVariant.STANDARD);
    }

    public void select(SharedPreferences prefs, String pack, IconVariant variant) {
        selection(prefs, pack, variant).apply();
    }

    private SharedPreferences.Editor selection(SharedPreferences prefs, String pack, IconVariant variant) {
        SharedPreferences.Editor edit = prefs.edit().putString(packKey, pack)
                .putBoolean(themedKey, variant == IconVariant.MATERIAL);
        if (variant == IconVariant.STANDARD || variant == IconVariant.MATERIAL) edit.remove(variantKey);
        else edit.putString(variantKey, variant.name());
        return edit;
    }

    public IconColors colors(Context context, SharedPreferences prefs, String pack) {
        // Both colours are opaque, so even black on black has a nonzero packed value.
        long stored = prefs.getLong(colorsPrefix + pack, 0L);
        return stored == 0L ? IconColors.defaults(context) : IconColors.unpack(stored);
    }

    public void selectColors(SharedPreferences prefs, String pack, IconColors colors) {
        selection(prefs, pack, IconVariant.CUSTOM).putLong(colorsPrefix + pack, colors.packed()).apply();
    }

    /**
     * "Restore defaults" of this place's icons, from the settings only: the system's icons in their own shape, and every
     * colour chosen for a pack forgotten. A value of the old shared settings would show through once the one of this
     * place is gone, so the default is stored over it.
     */
    public void restoreDefaults(SharedPreferences prefs) {
        SharedPreferences.Editor edit = prefs.edit();
        for (String key : prefs.getAll().keySet()) if (owns(key)) edit.remove(key);
        if (prefs.contains("icon_pack")) edit.putString(packKey, "");
        if (prefs.contains("themed_icons")) edit.putBoolean(themedKey, false);
        if (prefs.contains("icon_shape")) edit.putString(shapeKey, LegacyIcons.NONE);
        if (prefs.contains(Keys.ICON_RESHAPE_LEGACY)) edit.putBoolean(reshapeKey, LegacyIcons.RESHAPE_BY_DEFAULT);
        edit.apply();
    }

    public String signature(SharedPreferences prefs) {
        String pack = pack(prefs);
        IconVariant variant = variant(prefs);
        String colors = variant == IconVariant.CUSTOM ? ":" + prefs.getLong(colorsPrefix + pack, 0L) : "";
        return pack + ":" + variant + colors + ":" + shape(prefs) + ":" + reshape(prefs)
                + ":" + (pack.isEmpty() ? 0 : IconThemes.packRevision(pack));
    }
}
