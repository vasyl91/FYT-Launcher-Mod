package com.android.launcher66.settings;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import com.android.launcher66.AppInfo;
import com.android.launcher66.GestureShortcuts;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the apps that have shortcuts for the page "Shortcuts" ({@link GestureShortcutsPage}). It asks the system about every
 * app and opens their files, so it belongs on a worker.
 *
 * <p>The rules: an app has the name and the icon of the app list where it is there. Its shortcuts are first those it makes
 * on request, then those of its manifest, then those it published while it ran. The icons of the shortcuts are read app by
 * app, when they are to be seen ({@link #icons}).
 */
final class ShortcutCatalog {

    /**
     * @param icons     the icons of the apps by their package
     * @param published whether the system showed what the apps publish ({@link GestureShortcuts#seesPublished})
     */
    record Found(List<ShortcutTree.App> apps, Map<String, Drawable> icons, boolean published) {
    }

    private final Context context;
    private final PackageManager packages;
    private final Map<String, AppInfo> listed = new HashMap<>();
    private final Map<String, ShortcutTree.App> apps = new HashMap<>();
    private final Map<String, Drawable> icons = new HashMap<>();

    private ShortcutCatalog(Context context) {
        this.context = context;
        packages = context.getPackageManager();
        for (AppInfo app : DrawerAppsFragment.sortedApps()) listed.putIfAbsent(app.getPackageName(), app);
    }

    static Found read(Context context) {
        return new ShortcutCatalog(context).read();
    }

    private Found read() {
        for (ResolveInfo maker : packages.queryIntentActivities(new Intent(Intent.ACTION_CREATE_SHORTCUT), 0)) {
            ActivityInfo activity = maker.activityInfo;
            if (!activity.exported) continue;
            app(activity.packageName, activity.applicationInfo).shortcuts.add(ShortcutTree.Shortcut.made(
                    maker.loadLabel(packages).toString(),
                    new ComponentName(activity.packageName, activity.name).flattenToString()));
        }
        boolean published = GestureShortcuts.seesPublished(context);
        if (published) {
            List<ShortcutInfo> all = GestureShortcuts.published(context, null);
            all.sort(Comparator.comparing((ShortcutInfo shortcut) -> !shortcut.isDeclaredInManifest())
                    .thenComparing(ShortcutInfo::getRank));
            for (ShortcutInfo shortcut : all) {
                app(shortcut.getPackage(), null).shortcuts.add(ShortcutTree.Shortcut.published(shortcut.getPackage(),
                        GestureShortcuts.name(shortcut), shortcut.getId()));
            }
        }
        List<ShortcutTree.App> sorted = new ArrayList<>(apps.values());
        Collator collator = Collator.getInstance();
        sorted.sort(Comparator.comparing((ShortcutTree.App app) -> app.name, collator).thenComparing(app -> app.pkg));
        return new Found(sorted, icons, published);
    }

    /** @param info what the system said about the app; null when it still has to be asked */
    private ShortcutTree.App app(String pkg, ApplicationInfo info) {
        ShortcutTree.App known = apps.get(pkg);
        if (known != null) return known;
        AppInfo own = listed.get(pkg);
        String name = pkg;
        if (own != null) {
            name = own.title.toString();
            icons.put(pkg, new BitmapDrawable(context.getResources(), own.iconBitmap));
        } else {
            try {
                ApplicationInfo asked = info != null ? info : packages.getApplicationInfo(pkg, 0);
                name = asked.loadLabel(packages).toString();
                icons.put(pkg, asked.loadIcon(packages));
            } catch (PackageManager.NameNotFoundException gone) {
                // It went away meanwhile; its shortcuts will not start and say so
            }
        }
        ShortcutTree.App app = new ShortcutTree.App(pkg, name);
        apps.put(pkg, app);
        return app;
    }

    /** The icons of an app's shortcuts; one that has none is missing. */
    static Map<ShortcutTree.Shortcut, Drawable> icons(Context context, ShortcutTree.App app) {
        Map<String, ShortcutInfo> published = new HashMap<>();
        if (app.shortcuts.stream().anyMatch(shortcut -> shortcut.maker == null)) {
            for (ShortcutInfo shortcut : GestureShortcuts.published(context, app.pkg)) published.put(shortcut.getId(), shortcut);
        }
        LauncherApps launcherApps = context.getSystemService(LauncherApps.class);
        int density = context.getResources().getDisplayMetrics().densityDpi;
        Map<ShortcutTree.Shortcut, Drawable> icons = new HashMap<>();
        for (ShortcutTree.Shortcut shortcut : app.shortcuts) {
            try {
                Drawable icon;
                if (shortcut.maker != null) {
                    icon = context.getPackageManager().getActivityIcon(ComponentName.unflattenFromString(shortcut.maker));
                } else {
                    ShortcutInfo info = published.get(shortcut.choice.target);
                    icon = info == null ? null : launcherApps.getShortcutIconDrawable(info, density);
                }
                if (icon != null) icons.put(shortcut, icon);
            } catch (PackageManager.NameNotFoundException | RuntimeException noIcon) {
                // A row without a picture still opens its shortcut
            }
        }
        return icons;
    }
}
