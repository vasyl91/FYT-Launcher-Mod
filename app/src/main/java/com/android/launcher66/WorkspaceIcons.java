package com.android.launcher66;

import android.content.ComponentName;
import android.content.pm.ApplicationInfo;
import android.graphics.Bitmap;

import com.fyt.skin.SkinUtils;

import java.util.HashMap;

/** Loader-local, for the interval between reading a shortcut and loading the same app in the drawer. */
final class WorkspaceIcons {
    private record Rendered(Bitmap source, int sourceVersion, Bitmap output, int outputVersion) {}

    private final LoadTimes times;
    final IconLookupTimes lookupTimes = BuildConfig.DEBUG ? new IconLookupTimes() : null;
    private final HashMap<ComponentName, Rendered> rendered = new HashMap<>();
    private final int packageGeneration;
    private final int size = Utilities.minifyIconSize();
    private final int density = LauncherApplication.sApp.getResources().getDisplayMetrics().densityDpi;
    final Utilities.IconOffsets offsets = Utilities.IconOffsets.read(LauncherApplication.sApp.getResources());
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
        rendered.put(name, new Rendered(source, source.getGenerationId(), output, output.getGenerationId()));
    }

    boolean matches(int generation, Utilities.IconOffsets current) {
        return generation == packageGeneration && offsets.equals(current)
                && size == Utilities.minifyIconSize()
                && density == LauncherApplication.sApp.getResources().getDisplayMetrics().densityDpi;
    }

    Bitmap take(ComponentName name, ApplicationInfo app, Bitmap source, int resource, AppIconDiskCache disk) {
        Rendered item = rendered.remove(name);
        if (item == null || resource != 0 || item.source != source || source.isRecycled()
                || source.getGenerationId() != item.sourceVersion || size != Utilities.minifyIconSize()
                || !SkinUtils.getSkinResources().isDefaultRes()) return null;
        Bitmap result = item.output;
        if (result.isRecycled() || result.getGenerationId() != item.outputVersion
                || result.getWidth() != Utilities.sIconTextureWidth
                || result.getHeight() != Utilities.sIconTextureHeight) return null;
        return disk.isCurrentIcon(name, app, source) ? result : null;
    }
}
