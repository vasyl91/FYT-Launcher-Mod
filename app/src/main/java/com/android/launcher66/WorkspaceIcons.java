package com.android.launcher66;

import android.content.ComponentName;
import android.content.pm.ApplicationInfo;
import android.content.res.AssetManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Bitmap;

import com.fyt.skin.SkinUtils;

import java.util.HashMap;

/** Loader-local, for the interval between reading a shortcut and loading the same app in the drawer. */
final class WorkspaceIcons {
    private record Rendered(Bitmap source, int sourceVersion, int sourceDensity,
                            Bitmap output, int outputVersion, int outputDensity) {}

    private final LoadTimes times;
    final IconLookupTimes lookupTimes = BuildConfig.DEBUG ? new IconLookupTimes() : null;
    private final HashMap<ComponentName, Rendered> rendered = new HashMap<>();
    private final int packageGeneration;
    private final int size = Utilities.minifyIconSize();
    private final Resources resources = LauncherApplication.sApp.getResources();
    private final AssetManager assets = resources.getAssets();
    private final Configuration configuration = new Configuration(resources.getConfiguration());
    private final int density = resources.getDisplayMetrics().densityDpi;
    private final Utilities.IconOffsets offsets = Utilities.IconOffsets.read(resources);
    private long last;
    int prepared;

    WorkspaceIcons(LoadTimes times, int packageGeneration) {
        this.times = times;
        this.packageGeneration = packageGeneration;
    }

    void begin(long start) {
        last = start;
    }

    void mark(String part) {
        long now = times.now();
        times.put(part, now - last);
        if ("shortcutLabelCache".equals(part) || "shortcutLabelPm".equals(part)) {
            times.put("shortcutLabel", now - last);
        }
        last = now;
    }

    // Only the base launcher picture is shared. Edited shortcuts, skins, custom
    // resources, scaling for a specific view and target-specific themes stay separate.
    void remember(ComponentName name, Bitmap source, Bitmap output, int resource) {
        if (resource != 0 || source == null || output == null || size != Utilities.minifyIconSize()
                || !SkinUtils.getSkinResources().isDefaultRes()) return;
        rendered.put(name, new Rendered(source, source.getGenerationId(), source.getDensity(),
                output, output.getGenerationId(), output.getDensity()));
    }

    // Resources can update their Configuration in place. Keep a value snapshot
    // and reject offsets invalidated between two rows of the same load.
    Utilities.IconOffsets currentOffsets() {
        if (resources != LauncherApplication.sApp.getResources() || assets != resources.getAssets()
                || density != resources.getDisplayMetrics().densityDpi) return null;
        Configuration current = resources.getConfiguration();
        if (configuration.equals(current)) return offsets;
        // The modem can publish the operator partway through reading the rows.
        // Even MCC/MNC can select resources, so re-resolve the actual values.
        // Compare full configurations, including changes back to an unset field.
        if (current.mcc == configuration.mcc && current.mnc == configuration.mnc) return null;
        Configuration updated = new Configuration(configuration);
        updated.mcc = current.mcc;
        updated.mnc = current.mnc;
        if (!updated.equals(current) || !offsets.equals(Utilities.IconOffsets.read(resources))
                || resources.getAssets() != assets || !updated.equals(resources.getConfiguration())) return null;
        configuration.setTo(updated);
        return offsets;
    }

    boolean matches(int generation, Utilities.IconOffsets current) {
        return generation == packageGeneration && offsets.equals(current)
                && size == Utilities.minifyIconSize()
                && density == LauncherApplication.sApp.getResources().getDisplayMetrics().densityDpi;
    }

    Bitmap take(ComponentName name, ApplicationInfo app, Bitmap source, int resource, AppIconDiskCache disk) {
        Rendered item = rendered.remove(name);
        if (item == null || resource != 0 || item.source != source || source.isRecycled()
                || source.getDensity() != item.sourceDensity
                || source.getGenerationId() != item.sourceVersion || size != Utilities.minifyIconSize()
                || !SkinUtils.getSkinResources().isDefaultRes()) return null;
        Bitmap result = item.output;
        if (result.isRecycled() || result.getGenerationId() != item.outputVersion
                || result.getDensity() != item.outputDensity
                || result.getWidth() != Utilities.sIconTextureWidth
                || result.getHeight() != Utilities.sIconTextureHeight) return null;
        return disk.isCurrentIcon(name, app, source) ? result : null;
    }
}
