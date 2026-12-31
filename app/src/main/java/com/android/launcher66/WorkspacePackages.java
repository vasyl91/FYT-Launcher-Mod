package com.android.launcher66;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.database.CursorWindow;
import android.os.SystemClock;
import android.util.Log;

import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Package answers for one pass over the workspace. Validation and the icon lookup share the same
 * launcher activities and install metadata. A new load or package event always asks Android again,
 * including for apps that were unavailable during boot.
 */
final class WorkspacePackages {
    private final PackageManager manager;
    private final HashMap<String, List<ResolveInfo>> launchers = new HashMap<>();
    private final ConcurrentHashMap<String, PackageSlot> apps = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<ComponentName, Activity> activities = new ConcurrentHashMap<>();
    private volatile boolean finished;
    private int prefetched; // Written and logged only by the single read-ahead worker.
    private IntentRow[] intentRows;

    // The helper publishes once, after its last use of the mutable Intent. Only
    // the loader consumes it. Identical shortcuts still own separate instances.
    private static final class IntentRow {
        final String uri;
        volatile Intent ready;

        IntentRow(String uri) {
            this.uri = uri;
        }
    }

    Intent takeIntent(int position, String trimmedUri) {
        IntentRow[] rows = intentRows;
        if (rows == null || position < 0 || position >= rows.length || finished) return null;
        IntentRow row = rows[position];
        if (row == null) return null;
        Intent intent = row.ready;
        if (intent == null || !trimmedUri.equals(row.uri.trim())) return null;
        row.ready = null;
        return intent;
    }

    WorkspacePackages(PackageManager manager) {
        this.manager = manager;
    }

    /** A broadcast can invalidate a result even when a replacement keeps its APK path. */
    record DrawerInstalls(int generation, Map<String, PackageInfo> packages, long durationMs, int iconGeneration) {
        static DrawerInstalls read(PackageManager manager, int generation) {
            long start = SystemClock.uptimeMillis();
            int iconGeneration = IconSet.generation();
            Map<String, PackageInfo> packages = AppIconDiskCache.readInstalls(manager);
            return new DrawerInstalls(generation, packages, SystemClock.uptimeMillis() - start, iconGeneration);
        }

        Map<String, PackageInfo> current(int generation) {
            return this.generation == generation ? packages : null;
        }
    }

    // Only positive results from the fresh launcher query. The bars must still
    // check disabled, missing and non-launcher packages with PackageManager.
    record Enabled(int generation, Set<String> names) {
        boolean contains(String pkg, int current) {
            return generation == current && names.contains(pkg);
        }
    }

    Enabled enabledPackages(int generation) {
        Set<String> names = new HashSet<>();
        for (List<ResolveInfo> group : launchers.values()) {
            for (ResolveInfo resolved : group) {
                var activity = resolved.activityInfo;
                var app = activity.applicationInfo;
                if (activity.enabled && app != null && app.enabled && app.packageName != null
                        && app.packageName.equals(activity.packageName)) {
                    names.add(app.packageName);
                    break;
                }
            }
        }
        return new Enabled(generation, names);
    }

    // Keep the original query order. The per-package map loses the relative
    // order of activities with equal labels, and is shared with read-ahead.
    private List<ResolveInfo> ordered;

    static int changeSequence(PackageManager manager) {
        try {
            var changes = manager.getChangedPackages(0);
            return changes == null ? 0 : changes.getSequenceNumber();
        } catch (RuntimeException unavailable) {
            return -1;
        }
    }

    // Keep only the ordered activity descriptors across a SIM update. Names,
    // resources and sort keys are still resolved by the normal drawer pass.
    record DrawerActivities(int generation, int sequence, Configuration config, List<ResolveInfo> apps,
                            LauncherModel.WidgetConfig environment) {
        // Check the system sequence too. A package broadcast can still be queued
        // on main while the loader is already asking for the drawer.
        List<ResolveInfo> current(PackageManager manager, int version, Configuration now) {
            return miss(manager, version, now) == null ? apps : null;
        }

        String miss(PackageManager manager, int version, Configuration now) {
            return miss(manager, version, now, null);
        }

        String miss(PackageManager manager, int version, Configuration now,
                    LauncherModel.WidgetConfig current) {
            if (version != generation) return "broadcast";
            if (sequence < 0) return "sequence unavailable";
            if (!config.equals(now)) {
                if (environment == null) return "configuration";
                Configuration check = new Configuration(now);
                check.mcc = config.mcc;
                check.mnc = config.mnc;
                if (!config.equals(check)) return "configuration " + ConfigChanges.describe(ConfigChanges.diff(config, now));
            }
            if (environment != null && !environment.equals(current)) return "resources or display changed";
            try {
                return manager.getChangedPackages(sequence) == null ? null : "system packages changed";
            } catch (RuntimeException unavailable) {
                return "package service unavailable";
            }
        }
    }

    DrawerActivities drawerActivities(int generation, int sequence, Configuration config) {
        return drawerActivities(generation, sequence, config, null);
    }

    DrawerActivities drawerActivities(int generation, int sequence, Configuration config,
                                      LauncherModel.WidgetConfig environment) {
        if (sequence < 0 || ordered == null) return null;
        return new DrawerActivities(generation, sequence, new Configuration(config),
                new ArrayList<>(ordered), environment);
    }

    int preloadLaunchers() {
        ordered = null;
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        try {
            List<ResolveInfo> results = manager.queryIntentActivities(intent, 0);
            if (results == null) return 0;
            boolean complete = true;
            for (ResolveInfo result : results) {
                if (result == null || result.activityInfo == null) {
                    complete = false;
                    continue;
                }
                launchers.computeIfAbsent(result.activityInfo.packageName, k -> new ArrayList<>()).add(result);
            }
            if (complete && results.size() >= LauncherModel.BULK_INSTALL_MIN_ACTIVITIES) {
                ordered = results;
            }
            return results.size();
        } catch (RuntimeException e) {
            launchers.clear();
            Log.w("Launcher.Model", "Checking workspace activities individually", e);
            return 0;
        }
    }

    /**
     * Read ahead only in the first window SQLite already filled. Copy strings on the loader, so
     * the helper never touches the cursor or its blobs. It starts at the other end while the
     * loader checks the first rows and draws their icons. Only exact matches are shared with the loader.
     */
    void preloadInstalls(CursorWindow window, int typeIndex, int intentIndex, Executor worker,
                         Consumer<List<ComponentName>> preferIcons) {
        if (window == null || launchers.isEmpty() || window.getStartPosition() != 0) return;
        int limit = Math.min(64, window.getNumRows());
        IntentRow[] rows = new IntentRow[limit];
        int count = 0, first = -1;
        for (int i = 0; i < limit; i++) {
            if (window.getLong(i, typeIndex) != LauncherSettings.Favorites.ITEM_TYPE_APPLICATION) continue;
            String value = window.getString(i, intentIndex);
            if (value == null) continue;
            if (count == 0) first = i;
            count++;
            rows[i] = new IntentRow(value);
        }
        if (count < 4) return;
        intentRows = rows;
        final int firstApp = first;
        worker.execute(() -> {
            List<ComponentName> icons = new ArrayList<>();
            LinkedHashSet<ComponentName> ahead = new LinkedHashSet<>();
            // Tell the decoder about the whole page before any slow package queries.
            for (int i = rows.length - 1; i >= firstApp && !finished; i--) {
                IntentRow row = rows[i];
                if (row == null) continue;
                try {
                    Intent parsed = Intent.parseUri(row.uri.trim(), 0);
                    ComponentName name = parsed.getComponent();
                    if (name == null) continue;
                    String pkg = name.getPackageName();
                    List<ResolveInfo> known = launchers.get(pkg);
                    // Leave missing and renamed activities to the normal validation and repair path.
                    if (known == null || find(known, name) == null) continue;
                    icons.add(name);
                    if (i > firstApp) ahead.add(name); // the loader already checks the first row
                    row.ready = parsed;
                } catch (URISyntaxException | RuntimeException ignored) {
                    // The loader handles bad rows and retries unavailable packages as usual.
                }
            }
            if (!finished && !icons.isEmpty()) preferIcons.accept(icons);
            for (ComponentName name : ahead) {
                if (finished) break;
                if (activities.containsKey(name)) continue;
                String pkg = name.getPackageName();
                try {
                    App app = slot(pkg).read(pkg, launchers.get(pkg), true);
                    if (app != null && app.info != null && !finished) {
                        activities.putIfAbsent(name, new Activity(manager, name, app));
                    }
                } catch (RuntimeException unavailable) {
                    // Let the loader retry this package.
                }
            }
            Log.d("Launcher.Model", "Workspace package read-ahead: " + prefetched + " packages");
        });
    }

    void finishReadAhead() {
        finished = true;
        intentRows = null;
    }

    // Never call PackageManager from a ConcurrentHashMap mapping function. Its bin lock
    // also covers unrelated packages, which stalled the loader behind read-ahead on the A55.
    private PackageSlot slot(String pkg) {
        return apps.computeIfAbsent(pkg, key -> new PackageSlot());
    }

    private final class PackageSlot {
        private App value;

        synchronized App read(String pkg, List<ResolveInfo> known, boolean ahead) {
            if (value != null || (ahead && finished)) return value;
            App candidate = new App(manager, pkg, known);
            if (ahead) {
                if (candidate.info == null || finished) return null;
                prefetched++;
            }
            value = candidate;
            return value;
        }
    }

    private static final class App {
        final PackageInfo info;
        final List<ResolveInfo> launchers;

        App(PackageManager manager, String name, List<ResolveInfo> known) {
            PackageInfo installed = null;
            try {
                installed = manager.getPackageInfo(name, 0);
            } catch (PackageManager.NameNotFoundException ignored) {
                // A component Android can start is still shown even if package metadata is missing.
            }
            info = installed;
            // Some packages become available during boot or only answer a scoped query.
            launchers = known != null ? known : AllAppsList.findActivitiesForPackage(manager, name);
        }
    }

    static final class Activity {
        final PackageInfo info;
        final ResolveInfo launcher;
        final boolean startable;
        final ComponentName replacement;

        Activity(PackageManager manager, ComponentName name, App app) {
            info = app.info;
            launcher = find(app.launchers, name);
            startable = launcher != null || canStart(manager, name);
            Intent launch = info != null && !startable
                    ? manager.getLaunchIntentForPackage(name.getPackageName()) : null;
            replacement = launch == null ? null : launch.getComponent();
        }

        ItemValidity.Result verdict(boolean mendable) {
            boolean enabled = info != null && info.applicationInfo != null && info.applicationInfo.enabled;
            return ItemValidity.of(info != null, enabled, startable, replacement != null, mendable);
        }
    }

    Activity lookup(ComponentName name) {
        Activity ready = activities.get(name);
        if (ready != null) return ready;
        String pkg = name.getPackageName();
        App app = slot(pkg).read(pkg, launchers.get(pkg), false);
        Activity checked = new Activity(manager, name, app);
        Activity concurrent = activities.putIfAbsent(name, checked);
        return concurrent == null ? checked : concurrent;
    }

    /** Only MAIN uses the list queried for validation. A custom action can resolve differently. */
    ResolveInfo resolve(Intent intent, Activity activity) {
        ResolveInfo result = activity.launcher;
        if (!Intent.ACTION_MAIN.equals(intent.getAction())) {
            ComponentName name = intent.getComponent();
            Intent query = new Intent(intent.getAction()).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setPackage(name.getPackageName());
            result = find(manager.queryIntentActivities(query, 0), name);
        }
        return result != null ? result : manager.resolveActivity(intent, 0);
    }

    private static ResolveInfo find(List<ResolveInfo> list, ComponentName name) {
        for (ResolveInfo candidate : list) {
            if (candidate.activityInfo != null && name.getClassName().equals(candidate.activityInfo.name)
                    && name.getPackageName().equals(candidate.activityInfo.packageName)) return candidate;
        }
        return null;
    }

    private static boolean canStart(PackageManager manager, ComponentName name) {
        if (manager.resolveActivity(new Intent(Intent.ACTION_MAIN).setComponent(name), 0) != null) return true;
        try {
            return manager.getActivityInfo(name, 0) != null;
        } catch (PackageManager.NameNotFoundException ignored) {
            return false;
        }
    }
}
