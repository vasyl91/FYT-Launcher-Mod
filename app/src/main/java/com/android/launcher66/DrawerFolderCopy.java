package com.android.launcher66;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

/** One completed drawer drop. No drawer entry, id, mutable intent or UI view is stored on Home. */
final class DrawerFolderCopy {
    private static String key(long id) { return "folder_home_grid_" + id; }

    static boolean followsHome(SharedPreferences prefs, long id) {
        return id >= 0 && prefs.getBoolean(key(id), false);
    }

    static void forget(Context context, long id) {
        SharedPreferences prefs = HomePrefs.of(context);
        if (prefs.contains(key(id))) prefs.edit().remove(key(id)).apply();
    }

    static void discard(Context context, FolderInfo folder) {
        forget(context, folder.id);
        for (ShortcutInfo member : folder.contents) ShortcutEditor.removeStyle(context, member.id);
        folder.unbind();
    }

    static FolderInfo create(Context context, DrawerFolderItem source, LongSupplier ids) {
        if (!source.canCopy()) throw new IllegalArgumentException("No launchable drawer folder");
        FolderInfo folder = new FolderInfo();
        folder.id = ids.getAsLong();
        folder.title = source.folder.name;
        SharedPreferences prefs = HomePrefs.of(context);
        SharedPreferences.Editor edit = prefs.edit().putBoolean(key(folder.id), true);
        for (AppInfo app : source.members) {
            ShortcutInfo child = new ShortcutInfo(app);
            child.itemType = LauncherSettings.Favorites.ITEM_TYPE_APPLICATION;
            child.id = ids.getAsLong();
            child.container = folder.id;
            child.screenId = 0;
            // Keep the drawer order until Folder.bind packs it to the actual page dimensions.
            child.cellX = 0;
            child.cellY = folder.contents.size();
            child.halfCell = 0;
            child.spanX = child.spanY = 1;
            ShortcutEditor.copyToHome(prefs, edit, app.componentName, child.id);
            folder.contents.add(child);
        }
        edit.apply();
        return folder;
    }

    private static ContentValues row(ItemInfo item) {
        ContentValues values = new ContentValues();
        item.onAddToDatabase(values);
        values.put(LauncherSettings.Favorites._ID, item.id);
        return values;
    }

    /** Snapshot on the UI thread, compress icons and insert all rows together on the model queue. */
    static void save(Launcher launcher, FolderInfo folder, long container, long screen, int x, int y) {
        folder.container = container;
        folder.screenId = container == LauncherSettings.Favorites.CONTAINER_HOTSEAT && screen < 0
                ? launcher.getHotseat().getOrderInHotseat(x, y) : screen;
        folder.cellX = x;
        folder.cellY = y;
        Context app = launcher.getApplicationContext();
        ContentValues parent = row(folder);
        List<ShortcutInfo> members = new ArrayList<>(folder.contents);
        List<ShortcutInfo> snapshots = new ArrayList<>(members.size());
        for (ShortcutInfo child : members) snapshots.add(new ShortcutInfo(child));
        LauncherModel.runOnWorkerThread(() -> {
            try {
                insert(app, parent, snapshots);
            } catch (RuntimeException failed) {
                Log.e("Launcher.Model", "Could not save drawer folder copy", failed);
                forget(app, folder.id);
                for (ShortcutInfo child : members) ShortcutEditor.removeStyle(app, child.id);
                new Handler(Looper.getMainLooper()).post(() ->
                        LauncherAppState.getInstance().getModel().forceReload("folder copy failed"));
                return;
            }
            synchronized (LauncherModel.sBgLock) {
                LauncherModel.sBgFolders.put(folder.id, folder);
                LauncherModel.sBgItemsIdMap.put(folder.id, folder);
                LauncherModel.sBgWorkspaceItems.add(folder);
                for (ShortcutInfo child : members) LauncherModel.sBgItemsIdMap.put(child.id, child);
            }
        });
    }

    static void insert(Context app, ContentValues parent, List<ShortcutInfo> children) {
        ContentValues[] rows = new ContentValues[children.size() + 1];
        rows[0] = parent;
        for (int i = 0; i < children.size(); i++) rows[i + 1] = row(children.get(i));
        int written = app.getContentResolver().bulkInsert(
                LauncherSettings.Favorites.CONTENT_URI_NO_NOTIFICATION, rows);
        if (written != rows.length) throw new IllegalStateException("Incomplete folder transaction");
    }

    private DrawerFolderCopy() {}
}
