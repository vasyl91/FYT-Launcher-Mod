package com.android.launcher66;

import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Styles exposed by a pack's own drawable resources, plus the launcher's Material You treatment. */
public enum IconVariant {
    STANDARD, LIGHT, DARK, ALTERNATIVE, MATERIAL, CUSTOM;

    public String label(Context context) {
        return switch (this) {
            case STANDARD -> context.getString(R.string.status_bar_standard);
            case LIGHT -> context.getString(R.string.status_bar_light);
            case DARK -> context.getString(R.string.status_bar_dark);
            case ALTERNATIVE -> context.getString(R.string.icon_style_alternate);
            case MATERIAL -> "Material You";
            case CUSTOM -> context.getString(R.string.icon_style_custom_colors);
        };
    }

    /** A separate package context keeps the other surface and the launcher in their own night mode. */
    Resources resources(Context app, String pkg, Resources original) {
        if (this != LIGHT && this != DARK) return original;
        int mode = this == DARK ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
        if ((original.getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == mode) return original;
        try {
            Configuration override = new Configuration();
            override.uiMode = mode;
            return app.createPackageContext(pkg, 0).createConfigurationContext(override).getResources();
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            return original;
        }
    }

    int drawable(Resources resources, String pkg, String name) {
        if (this == ALTERNATIVE) {
            int alternate = resources.getIdentifier(name + "_alt", "drawable", pkg);
            if (alternate != 0) return alternate;
        }
        return resources.getIdentifier(name, "drawable", pkg);
    }

    /** Worker only. Read the catalogue once and compare the same sample activities across styles. */
    public static Map<IconVariant, List<Drawable>> previews(Context app, String pkg) {
        Map<IconVariant, List<Drawable>> result = new EnumMap<>(IconVariant.class);
        Resources res;
        try {
            res = app.getPackageManager().getResourcesForApplication(pkg);
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            return result;
        }
        Set<String> names = IconCatalogue.list(res, pkg).keySet();
        List<String> alternates = new ArrayList<>();
        for (String name : names) {
            if (names.contains(name + "_alt")) alternates.add(name);
            if (alternates.size() == 3) break;
        }
        // Show matching originals wherever possible so that "Alternative" is easy to compare.
        List<String> examples = new ArrayList<>(alternates);
        List<Drawable> normal = STANDARD.samples(res, pkg, examples);
        if (normal.size() < 3) {
            for (String name : names) {
                if (name.endsWith("_alt") || name.endsWith("_foreground") || examples.contains(name)) continue;
                Drawable sample = STANDARD.sample(res, pkg, name);
                if (sample == null) continue;
                examples.add(name);
                normal.add(sample);
                if (normal.size() == 3) break;
            }
        }
        if (normal.isEmpty()) return result;
        result.put(STANDARD, normal);
        boolean night = false, material = false;
        for (Drawable d : normal) {
            boolean adaptive = d instanceof AdaptiveIconDrawable;
            boolean changes = (d.getChangingConfigurations() & ActivityInfo.CONFIG_UI_MODE) != 0;
            night |= changes;
            material |= !changes || !adaptive || (Build.VERSION.SDK_INT >= 33
                    && ((AdaptiveIconDrawable) d).getMonochrome() != null);
        }
        if (night) {
            for (IconVariant variant : new IconVariant[]{LIGHT, DARK}) {
                Resources themed = variant.resources(app, pkg, res);
                int wanted = variant == DARK ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
                if ((themed.getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) != wanted) continue;
                List<Drawable> pictures = variant.samples(themed, pkg, examples);
                if (!pictures.isEmpty()) result.put(variant, pictures);
            }
        }
        if (!alternates.isEmpty()) {
            List<Drawable> pictures = ALTERNATIVE.samples(res, pkg, alternates);
            if (!pictures.isEmpty()) result.put(ALTERNATIVE, pictures);
        }
        if (material) {
            List<Drawable> pictures = new ArrayList<>();
            for (Drawable raw : STANDARD.samples(res, pkg, examples)) pictures.add(IconThemes.material(app, raw));
            if (!pictures.isEmpty()) result.put(MATERIAL, pictures);
        }
        return result;
    }

    private List<Drawable> samples(Resources res, String pkg, List<String> names) {
        List<Drawable> result = new ArrayList<>();
        for (String name : names) {
            Drawable picture = sample(res, pkg, name);
            if (picture != null) result.add(picture);
            if (result.size() == 3) break;
        }
        return result;
    }

    private Drawable sample(Resources res, String pkg, String name) {
        int id = drawable(res, pkg, name);
        if (id == 0) return null;
        try { return res.getDrawable(id, null).mutate(); }
        catch (Resources.NotFoundException ignored) { return null; }
    }
}
