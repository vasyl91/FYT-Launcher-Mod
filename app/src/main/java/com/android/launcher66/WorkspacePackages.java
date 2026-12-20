package com.android.launcher66;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.CursorWindow;
import android.util.Log;

import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/**
 * Package answers for one pass over the workspace. Validation and the icon lookup share the same
 * launcher activities and install metadata. A new load or package event always asks Android again,
 * including for apps that were unavailable during boot.
 */
final class WorkspacePackages {
    private final PackageManager manager;
    private final HashMap<String, List<ResolveInfo>> launchers = new HashMap<>();
    private final ConcurrentHashMap<String, App> apps = new ConcurrentHashMap<>();
    private final HashMap<ComponentName, Activity> activities = new HashMap<>();
    private volatile boolean finished;
    private int prefetched; // Written and logged only by the single read-ahead worker.

    WorkspacePackages(PackageManager manager) {
        this.manager = manager;
    }

    /** One query for the whole workspace. The later drawer load still gets its own fresh list. */
    int preloadLaunchers() {
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        try {
            List<ResolveInfo> results = manager.queryIntentActivities(intent, 0);
            if (results == null) return 0;
            for (ResolveInfo result : results) {
                if (result == null || result.activityInfo == null) continue;
                launchers.computeIfAbsent(result.activityInfo.packageName, k -> new ArrayList<>()).add(result);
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
     * loader checks the first rows and draws their icons. Only the package answers are shared.
     */
    void preloadInstalls(CursorWindow window, int typeIndex, int intentIndex, Executor worker) {
        if (window == null || launchers.isEmpty() || window.getStartPosition() != 0) return;
        ArrayList<String> intents = new ArrayList<>();
        int limit = Math.min(64, window.getNumRows());
        for (int i = 0; i < limit; i++) {
            if (window.getLong(i, typeIndex) != LauncherSettings.Favorites.ITEM_TYPE_APPLICATION) continue;
            String value = window.getString(i, intentIndex);
            if (value != null) intents.add(value);
        }
        if (intents.size() < 4) return;
        worker.execute(() -> {
            // The first icon is already being checked on the loader.
            for (int i = intents.size() - 1; i > 0 && !finished; i--) {
                try {
                    ComponentName name = Intent.parseUri(intents.get(i).trim(), 0).getComponent();
                    if (name == null) continue;
                    String pkg = name.getPackageName();
                    List<ResolveInfo> known = launchers.get(pkg);
                    // Leave missing and renamed activities to the normal validation and repair path.
                    if (known == null || find(known, name) == null) continue;
                    apps.computeIfAbsent(pkg, key -> {
                        if (finished) return null;
                        App candidate = new App(manager, key, known);
                        if (candidate.info == null) return null;
                        prefetched++;
                        return candidate;
                    });
                } catch (URISyntaxException | RuntimeException ignored) {
                    // The loader handles bad rows and retries unavailable packages as usual.
                }
            }
            Log.d("Launcher.Model", "Workspace package read-ahead: " + prefetched + " packages");
        });
    }

    void finishReadAhead() {
        finished = true;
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
        return activities.computeIfAbsent(name, component -> new Activity(manager, component,
                apps.computeIfAbsent(component.getPackageName(),
                        pkg -> new App(manager, pkg, launchers.get(pkg)))));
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
