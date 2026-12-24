package com.android.launcher66;

import android.content.Context;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Set;

/** Presentation item shared by the pager and vertical adapter. Never enters AllAppsList or the workspace. */
final class DrawerFolderItem extends AppInfo {
    final DrawerFolders.Entry folder;
    final List<AppInfo> members = new ArrayList<>();

    private DrawerFolderItem(DrawerFolders.Entry entry, Map<String, AppInfo> byPackage) {
        folder = entry;
        title = entry.name;
        itemType = LauncherSettings.Favorites.ITEM_TYPE_FOLDER;
        for (String pkg : entry.packages) {
            AppInfo app = byPackage.get(pkg);
            if (app != null) members.add(app);
        }
    }

    static List<AppInfo> merge(List<AppInfo> apps, List<AppInfo> installed, DrawerTabs tabs,
                               DrawerFolders folders, int tab) {
        List<DrawerFolders.Entry> entries = folders.inTab(tab);
        if (entries.isEmpty()) return apps;
        Map<String, AppInfo> byPackage = new HashMap<>();
        for (AppInfo app : installed) {
            String pkg = app.getPackageName();
            if (!tabs.isHidden(pkg)) byPackage.putIfAbsent(pkg, app);
        }
        List<AppInfo> result = new ArrayList<>();
        for (DrawerFolders.Entry entry : entries) {
            if (entry.enabled) result.add(new DrawerFolderItem(entry, byPackage));
        }
        if (result.isEmpty()) return apps;
        Set<String> exclusive = folders.exclusivePackages(tab, 0);
        apps = new ArrayList<>(apps);
        apps.removeIf(app -> exclusive.contains(app.getPackageName()));
        Collator collator = Collator.getInstance();
        if (folders.order == DrawerFolders.Order.ALPHABETICAL) result.addAll(apps);
        result.sort((a, b) -> collator.compare(a.title.toString().trim(), b.title.toString().trim()));
        if (folders.order == DrawerFolders.Order.FIRST) result.addAll(apps);
        if (folders.order == DrawerFolders.Order.LAST) result.addAll(0, apps);
        return result;
    }

    /** Copy exactly the installed, non-hidden members the user can see in the drawer. */
    boolean canCopy() {
        if (members.isEmpty()) return false;
        for (AppInfo app : members) {
            if (app.intent == null || app.componentName == null || app.title == null) return false;
        }
        return true;
    }

    /** Selection is shared by the initial bind and by edits, including skipped missing icons. */
    List<AppInfo> previewMembers() {
        List<AppInfo> shown = new ArrayList<>(4);
        for (AppInfo app : members) {
            if (app.iconBitmap != null && !app.iconBitmap.isRecycled()) shown.add(app);
            if (shown.size() == 4) break;
        }
        return shown;
    }

    /** The members in a picture with another number of icons (DrawerFolderLook), chosen as {@link #previewMembers} does. */
    List<AppInfo> pictured(int most) {
        List<AppInfo> shown = new ArrayList<>(most);
        for (AppInfo app : members) {
            if (shown.size() == most) break;
            if (app.iconBitmap != null && !app.iconBitmap.isRecycled()) shown.add(app);
        }
        return shown;
    }

    /** Ring used on Home, with up to four live app icons. Scale with the bounds set by PagedViewIcon. */
    Drawable preview(Context context) {
        return preview(context, previewMembers());
    }

    static Drawable preview(Context context, List<AppInfo> shown) {
        List<Drawable> layers = new ArrayList<>();
        layers.add(context.getDrawable(R.drawable.portal_ring_inner_holo));
        for (AppInfo app : shown) {
            layers.add(ShortcutEditor.drawable(context, app, Utilities.createIconDrawable(app.iconBitmap)));
        }
        Drawable icon = new LayerDrawable(layers.toArray(new Drawable[0])) {
            @Override protected void onBoundsChange(Rect bounds) {
                super.onBoundsChange(bounds);
                int size = bounds.width() * 31 / 100;
                for (int i = 0; i < getNumberOfLayers() - 1; i++) {
                    int x = bounds.left + bounds.width() * (18 + 33 * (i % 2)) / 100;
                    int y = bounds.top + bounds.height() * (18 + 33 * (i / 2)) / 100;
                    getDrawable(i + 1).setBounds(x, y, x + size, y + size);
                }
            }
        };
        Utilities.resizeIconDrawable(icon);
        return icon;
    }
}
