package com.android.launcher66;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;

import com.android.launcher66.settings.Keys;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** A shortcut on a launcher page (including folders and opted-in bars), or an app in the drawer.
 * The old shared settings are read-only defaults. Neither editor ever writes the other's defaults. */
public enum IconTarget {
    HOME("home_"), DRAWER("drawer_");

    public final String packKey, themedKey, variantKey, shapeKey, reshapeKey;
    /** Whether the apps that the pack does not have get an icon in its style (MissingIcons); off until it is chosen. */
    public final String missingKey;
    /** The apps among them that take the user's own pair of colours, and that pair. */
    public final String missingAppsKey, missingColorsKey;
    private final String colorsPrefix;

    IconTarget(String prefix) {
        packKey = prefix + "icon_pack";
        themedKey = prefix + "themed_icons";
        variantKey = prefix + "icon_variant";
        colorsPrefix = prefix + "icon_colors:";
        shapeKey = prefix + "icon_shape";
        reshapeKey = prefix + Keys.ICON_RESHAPE_LEGACY;
        missingKey = prefix + "icon_missing";
        missingAppsKey = missingKey + "_own_colors";
        missingColorsKey = missingKey + "_colors";
    }

    public boolean owns(String key) {
        return packKey.equals(key) || themedKey.equals(key) || variantKey.equals(key)
                || shapeKey.equals(key) || reshapeKey.equals(key)
                || (key != null && (key.startsWith(colorsPrefix) || key.startsWith(missingKey)));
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
        if (withoutPack(prefs)) {
            edit.putBoolean(missingKey, prefs.getBoolean(missingWithPackKey(), false)).remove(missingWithPackKey());
        }
        return edit;
    }

    /**
     * "Material You without an icon pack" (the owner, 2026-12-25): the themed icons of an empty pack, which has no app, with
     * the icons for the apps a pack does not have. So every icon is made from the app's own one (MissingIcons), and an icon
     * is found, kept and drawn by the same code as before, with nothing more to ask for while the launcher starts.
     *
     * <p>The themed icons of the old shared settings without a pack are not it: there only the apps with a monochrome layer
     * of their own changed, and they stay as they are.
     */
    public boolean withoutPack(SharedPreferences prefs) {
        return pack(prefs).isEmpty() && themed(prefs) && makesMissing(prefs);
    }

    /** What {@link #missingKey} was before {@link #selectWithoutPack}, for the next pack. Only the settings ask for it. */
    private String missingWithPackKey() {
        return missingKey + "_with_pack";
    }

    /** Any other choice of icons ends it, and gives the switch for a pack's missing apps back as it was. */
    public void selectWithoutPack(SharedPreferences prefs) {
        if (withoutPack(prefs)) return;
        selection(prefs, "", IconVariant.MATERIAL).putBoolean(missingWithPackKey(), makesMissing(prefs))
                .putBoolean(missingKey, true).apply();
    }

    public IconColors colors(Context context, SharedPreferences prefs, String pack) {
        // Both colours are opaque, so even black on black has a nonzero packed value.
        long stored = prefs.getLong(colorsPrefix + pack, 0L);
        return stored == 0L ? IconColors.defaults(context) : IconColors.unpack(stored);
    }

    public void selectColors(SharedPreferences prefs, String pack, IconColors colors) {
        selection(prefs, pack, IconVariant.CUSTOM).putLong(colorsPrefix + pack, colors.packed()).apply();
    }

    public boolean makesMissing(SharedPreferences prefs) {
        return prefs.getBoolean(missingKey, false);
    }

    /**
     * The colours of the icon of an app that the pack does not have.
     *
     * @param asPack the pack's own icons have the first word on them ({@link IconThemes#missingStyle}); these are for a
     *               pack that has no pair of its own
     */
    record Missing(IconColors colors, boolean asPack) {}

    /** What an app that the pack does not have gets now; null while it keeps its own icon. Only looks into memory. */
    Missing missing(Context context, SharedPreferences prefs, ComponentName app) {
        if (!makesMissing(prefs)) return null;
        return ownColorApps(prefs).contains(app.flattenToShortString()) ? new Missing(missingColors(context, prefs), false)
                : missingStyle(context, prefs);
    }

    /** The colours that go with the chosen style (the owner, 2026-12-25). */
    Missing missingStyle(Context context, SharedPreferences prefs) {
        String pack = pack(prefs);
        return switch (variant(prefs)) {
            case CUSTOM -> new Missing(colors(context, prefs, pack), false);
            case LIGHT -> new Missing(IconColors.defaults(context, false), true);
            case DARK -> new Missing(IconColors.defaults(context, true), true);
            default -> new Missing(IconColors.defaults(context), !pack.isEmpty());
        };
    }

    /** The apps that take {@link #missingColors} instead of those of the style, by their activities; not to be changed. */
    public Set<String> ownColorApps(SharedPreferences prefs) {
        return prefs.getStringSet(missingAppsKey, Collections.emptySet());
    }

    public void ownColors(SharedPreferences prefs, ComponentName app, boolean own) {
        Set<String> apps = new HashSet<>(ownColorApps(prefs));
        if (own ? apps.add(app.flattenToShortString()) : apps.remove(app.flattenToShortString())) {
            prefs.edit().putStringSet(missingAppsKey, apps).apply();
        }
    }

    /** The user's own pair for them; until one is chosen it is the one of the pack, and without that Material You's. */
    public IconColors missingColors(Context context, SharedPreferences prefs) {
        long stored = prefs.getLong(missingColorsKey, 0L);
        return stored == 0L ? colors(context, prefs, pack(prefs)) : IconColors.unpack(stored);
    }

    public void selectMissingColors(SharedPreferences prefs, IconColors colors) {
        prefs.edit().putLong(missingColorsKey, colors.packed()).apply();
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
        return signature(prefs, pack.isEmpty() ? 0 : IconThemes.packRevision(pack));
    }

    /** @param revision of the pack in this process; 0 for what is to be compared after the next start as well */
    String signature(SharedPreferences prefs, int revision) {
        String pack = pack(prefs);
        IconVariant variant = variant(prefs);
        String colors = variant == IconVariant.CUSTOM ? ":" + prefs.getLong(colorsPrefix + pack, 0L) : "";
        return pack + ":" + variant + colors + ":" + shape(prefs) + ":" + reshape(prefs)
                + ":" + revision
                + (makesMissing(prefs) ? ":" + ownColorApps(prefs).hashCode() + ":" + prefs.getLong(missingColorsKey, 0L)
                + ":" + prefs.getLong(colorsPrefix + pack, 0L) : "");
    }
}
