package com.android.launcher66;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.ContentProviderOperation;
import android.content.Context;
import android.content.Intent;
import android.content.OperationApplicationException;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.Build;
import android.os.RemoteException;
import android.util.Log;
import android.view.Display;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Collects what a backup holds ({@link BackupScope}) and puts it back, for the settings' "Back up settings and layout" and
 * "Restore from a backup" (the owner, 2026-12-25). Nothing here runs unless the user asked for it there, and never on the
 * main thread.
 *
 * <p>The rules of a restore:
 * <ul>
 *   <li>The launcher's process ends right after it ({@code LauncherRestart}). What the launcher has in memory is of the old
 *       layout, and a start reads everything the way it always does, so the start knows nothing of a restore.</li>
 *   <li>It runs on the thread of the model, where every other write of the layout happens: none can come between.</li>
 *   <li>The tables are replaced in one transaction, first of all. When that fails nothing has changed. The settings follow
 *       in one write for each file.</li>
 *   <li>The rows keep their ids: a folder's content and the look of an edited shortcut refer to them.</li>
 *   <li>A widget belongs to the system. One that this launcher still owns stays as it is; for any other a new one is asked
 *       for before anything is replaced ({@link Widgets}), and what the user does not allow is left out.</li>
 *   <li>Rows of apps that are not installed are put back too. The loader decides about them, as after any uninstall.</li>
 * </ul>
 */
public final class LauncherBackup {

    private static final String TAG = "LauncherBackup";
    private static final String ID = "_id", WIDGET_ID = "appWidgetId", PROVIDER = "appWidgetProvider";
    /** What the launcher itself keeps for a widget, by the id of its row. */
    private static final String WIDGETS = "widgets", FIT = "fit", FRAME = "frame";
    private static final Map<String, Uri> TABLES = Map.of(
            LauncherProvider.TABLE_FAVORITES, LauncherSettings.Favorites.CONTENT_URI_NO_NOTIFICATION,
            LauncherProvider.TABLE_WORKSPACE_SCREENS,
            LauncherSettings.WorkspaceScreens.CONTENT_URI.buildUpon().clearQuery()
                    .appendQueryParameter(LauncherProvider.PARAMETER_NOTIFY, "false").build());

    private LauncherBackup() {
    }

    /** This launcher on this device now. */
    public static BackupFile.Header header(Context app, long now) {
        Point size = new Point();
        Display display = app.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        if (display != null) display.getRealSize(size);
        return new BackupFile.Header(BuildConfig.VERSION_NAME, now, Build.MANUFACTURER + " " + Build.MODEL,
                Math.min(size.x, size.y), Math.max(size.x, size.y), app.getResources().getConfiguration().densityDpi);
    }

    /**
     * Writes a backup of what is stored now. It is made in the launcher's own folder first, so that the user's file gets
     * all of it or nothing.
     */
    public static void save(Context app, OutputStream target) throws IOException {
        File file = File.createTempFile("backup", null, app.getCacheDir());
        try {
            try (OutputStream out = new FileOutputStream(file)) {
                collect(app).write(out);
            }
            try (InputStream in = new FileInputStream(file)) {
                byte[] block = new byte[65536];
                for (int n; (n = in.read(block)) != -1; ) target.write(block, 0, n);
            }
            target.flush();
            Log.i(TAG, "Backup written, " + file.length() + " bytes");
        } finally {
            file.delete();
        }
    }

    private static BackupFile collect(Context app) throws IOException {
        BackupFile backup = new BackupFile(header(app, System.currentTimeMillis()));
        Map<String, Object> settings = new HashMap<>();
        for (Map.Entry<String, ?> setting : HomePrefs.of(app).getAll().entrySet()) {
            if (!BackupScope.setting(setting.getKey())) continue;
            settings.put(setting.getKey(), setting.getValue());
            if (BackupScope.picture(setting.getValue())) add(backup, app, (String) setting.getValue());
        }
        backup.prefs.put(BackupScope.SETTINGS, settings);
        for (String list : BackupScope.LISTS) {
            backup.prefs.put(list, new HashMap<>(app.getSharedPreferences(list, Context.MODE_PRIVATE).getAll()));
        }
        for (String name : BackupScope.files()) add(backup, app, name);
        for (Map.Entry<String, Uri> table : TABLES.entrySet()) {
            backup.tables.put(table.getKey(), rows(app, table.getValue()));
        }
        Map<String, ?> fits = app.getSharedPreferences(WidgetFit.PREFS, Context.MODE_PRIVATE).getAll();
        Map<String, ?> frames = app.getSharedPreferences(WidgetFrames.PREFS, Context.MODE_PRIVATE).getAll();
        List<Map<String, Object>> widgets = new ArrayList<>();
        for (Map<String, Object> row : backup.tables.get(LauncherProvider.TABLE_FAVORITES)) {
            int id = widgetId(row);
            if (id <= 0) continue;
            Map<String, Object> widget = new HashMap<>();
            widget.put(ID, row.get(ID));
            if (Boolean.TRUE.equals(fits.get(WidgetFit.key(id)))) widget.put(FIT, true);
            if (frames.get(String.valueOf(id)) instanceof String frame) widget.put(FRAME, frame);
            widgets.add(widget);
        }
        backup.tables.put(WIDGETS, widgets);
        return backup;
    }

    private static void add(BackupFile backup, Context app, String name) {
        File file = new File(app.getFilesDir(), name);
        if (file.isFile()) backup.files.put(name, file);
    }

    private static List<Map<String, Object>> rows(Context app, Uri table) throws IOException {
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Cursor c = app.getContentResolver().query(table, null, null, null, ID)) {
            if (c == null) throw new IOException("no " + table);
            String[] columns = c.getColumnNames();
            while (c.moveToNext()) {
                Map<String, Object> row = new HashMap<>();
                for (int i = 0; i < columns.length; i++) {
                    Object value = value(c, i);
                    if (value != null) row.put(columns[i], value);
                }
                rows.add(row);
            }
        }
        return rows;
    }

    private static Object value(Cursor c, int column) {
        switch (c.getType(column)) {
            // A cell can be half of one (HalfCells), which is stored as a number with a point
            case Cursor.FIELD_TYPE_INTEGER: return c.getLong(column);
            case Cursor.FIELD_TYPE_FLOAT: return c.getDouble(column);
            case Cursor.FIELD_TYPE_STRING: return c.getString(column);
            case Cursor.FIELD_TYPE_BLOB: return c.getBlob(column);
            default: return null;
        }
    }

    /** The system's id of the widget in this row; 0 when there is no widget in it. */
    private static int widgetId(Map<String, Object> row) {
        Object type = row.get(LauncherSettings.BaseLauncherColumns.ITEM_TYPE), id = row.get(WIDGET_ID);
        return id instanceof Long && Long.valueOf(LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET).equals(type)
                ? ((Long) id).intValue() : 0;
    }

    /** Whether the file was made by a launcher that this one is too old for. */
    public static boolean newer(IOException e) {
        return e instanceof BackupFile.NewerException;
    }

    /**
     * Reads a backup and keeps its files at hand. Nothing of the launcher changes.
     *
     * @throws IOException if it is no backup, damaged, or of a newer launcher ({@link #newer})
     */
    public static BackupFile open(Context app, InputStream source) throws IOException {
        File staging = staging(app);
        discard(app);
        if (!staging.mkdirs()) throw new IOException("no folder " + staging);
        BackupFile backup = BackupFile.read(source, staging, BackupScope::file);
        if (!backup.prefs.containsKey(BackupScope.SETTINGS) || !backup.tables.keySet().containsAll(TABLES.keySet())) {
            throw new IOException("only " + backup.prefs.keySet() + " and " + backup.tables.keySet());
        }
        return backup;
    }

    /** Beside the files it becomes, so that putting them there only renames them. */
    private static File staging(Context app) {
        return new File(app.getFilesDir(), "backup_restore");
    }

    /** Takes away what {@link #open} left at hand. */
    public static void discard(Context app) {
        File staging = staging(app);
        File[] left = staging.listFiles();
        if (left != null) for (File file : left) file.delete();
        staging.delete();
    }

    /** The widgets of a backup and the ids they get on this device. Used by one thread at a time. */
    public static final class Widgets {
        private record Wanted(long row, int id, ComponentName provider) {
        }

        private final Map<Long, Integer> ids = new HashMap<>();
        private final Set<Integer> made = new HashSet<>();
        private final Deque<Wanted> open = new ArrayDeque<>();
        private final List<Wanted> saved = new ArrayList<>();

        public Widgets(BackupFile backup) {
            for (Map<String, Object> row : backup.tables.get(LauncherProvider.TABLE_FAVORITES)) {
                int id = widgetId(row);
                ComponentName provider = row.get(PROVIDER) instanceof String name
                        ? ComponentName.unflattenFromString(name) : null;
                if (id > 0 && provider != null && row.get(ID) instanceof Long key) {
                    saved.add(new Wanted(key, id, provider));
                }
            }
        }

        /** Whether a widget of an installed app is not this launcher's yet, so that the system may ask the user. */
        public boolean missing(Context app) {
            Set<ComponentName> installed = installed(app);
            for (Wanted widget : saved) {
                if (!owned(app, widget) && installed.contains(widget.provider)) return true;
            }
            return false;
        }

        private static boolean owned(Context app, Wanted widget) {
            AppWidgetProviderInfo info = AppWidgetManager.getInstance(app).getAppWidgetInfo(widget.id);
            return info != null && widget.provider.equals(info.provider);
        }

        private static Set<ComponentName> installed(Context app) {
            Set<ComponentName> installed = new HashSet<>();
            for (AppWidgetProviderInfo info : AppWidgetManager.getInstance(app).getInstalledProviders()) {
                installed.add(info.provider);
            }
            return installed;
        }

        /** Gives every widget of an installed app an id. The ones that need the user's word are left for {@link #next}. */
        public void prepare(Context app) {
            Set<ComponentName> installed = installed(app);
            for (Wanted widget : saved) {
                if (owned(app, widget)) {
                    ids.put(widget.row, widget.id);
                } else if (installed.contains(widget.provider)) {
                    int id = host(app).allocateAppWidgetId();
                    made.add(id);
                    open.add(new Wanted(widget.row, id, widget.provider));
                } else {
                    Log.i(TAG, "No app for the widget " + widget.provider.flattenToShortString());
                }
            }
        }

        /**
         * The question of the system about the next widget, to be started for its result; null when none is left. It is
         * asked only for a widget that the system does not give without it: the user can allow all of them in one answer.
         */
        public Intent next(Context app) {
            for (Wanted widget; (widget = open.peek()) != null; ) {
                boolean bound;
                try {
                    bound = AppWidgetManager.getInstance(app).bindAppWidgetIdIfAllowed(widget.id, widget.provider);
                } catch (RuntimeException e) {
                    Log.w(TAG, "The system refused " + widget.provider.flattenToShortString(), e);
                    answer(app, false);
                    continue;
                }
                if (!bound) {
                    return new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget.id)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, widget.provider);
                }
                answer(app, true);
            }
            return null;
        }

        /** The user's word about the widget {@link #next} asked for. */
        public void answer(Context app, boolean allowed) {
            Wanted widget = open.poll();
            if (widget == null) return;
            if (allowed) {
                ids.put(widget.row, widget.id);
            } else {
                made.remove(widget.id);
                host(app).deleteAppWidgetId(widget.id);
                Log.i(TAG, "Left out, not allowed: " + widget.provider.flattenToShortString());
            }
        }

        /** Gives back what was made for a restore that does not happen. */
        public void release(Context app) {
            for (int id : made) host(app).deleteAppWidgetId(id);
            made.clear();
            ids.clear();
            open.clear();
        }
    }

    /** The launcher's own host, by its id. It listens to nothing, that is the running launcher's (Launcher). */
    private static AppWidgetHost host(Context app) {
        return new AppWidgetHost(app, WidgetHostId.ID);
    }

    /**
     * Replaces the settings and the layout with the backup's.
     *
     * @param done   runs at once after it on the same thread, and ends the process
     * @param failed runs instead when nothing was replaced
     */
    public static void restore(Context app, BackupFile backup, Widgets widgets, Runnable done, Runnable failed) {
        LauncherModel.runOnWorkerThread(() -> {
            try {
                replace(app, backup, widgets.ids);
            } catch (IOException | RemoteException | OperationApplicationException | RuntimeException e) {
                Log.e(TAG, "The backup was not restored", e);
                widgets.release(app);
                discard(app);
                failed.run();
                return;
            }
            done.run();
        });
    }

    private static void replace(Context app, BackupFile backup, Map<Long, Integer> ids)
            throws IOException, RemoteException, OperationApplicationException {
        Set<Integer> unused = new HashSet<>();
        for (Map<String, Object> row : rows(app, TABLES.get(LauncherProvider.TABLE_FAVORITES))) unused.add(widgetId(row));
        unused.remove(0);
        unused.removeAll(ids.values());

        ArrayList<ContentProviderOperation> writes = new ArrayList<>();
        for (Map.Entry<String, Uri> table : TABLES.entrySet()) {
            replace(app, writes, table.getValue(), backup.tables.get(table.getKey()), ids);
        }
        app.getContentResolver().applyBatch(LauncherProvider.AUTHORITY, writes);
        Log.i(TAG, "Restored the tables, " + writes.size() + " writes and " + ids.size() + " widgets");
        try {
            settings(app, backup, ids, unused);
        } catch (RuntimeException e) {
            // The layout is the backup's already, and only a start can read it
            Log.e(TAG, "Not everything was restored", e);
        }
    }

    private static void settings(Context app, BackupFile backup, Map<Long, Integer> ids, Set<Integer> unused) {
        for (Map.Entry<String, File> file : backup.files.entrySet()) {
            File target = new File(app.getFilesDir(), file.getKey());
            File folder = target.getParentFile();
            if (folder != null) folder.mkdirs();
            if (!file.getValue().renameTo(target)) Log.w(TAG, "Not put back: " + file.getKey());
        }
        discard(app);
        for (int id : unused) host(app).deleteAppWidgetId(id);
        widgetLooks(app, backup.tables.getOrDefault(WIDGETS, Collections.emptyList()), ids);
        for (String list : BackupScope.LISTS) {
            write(app.getSharedPreferences(list, Context.MODE_PRIVATE), backup.prefs.get(list), true);
        }
        // A database made only now is empty on purpose: the next start must not fill it with the default layout
        app.getSharedPreferences(LauncherAppState.getSharedPreferencesKey(), Context.MODE_PRIVATE).edit()
                .remove(LauncherProvider.EMPTY_DATABASE_CREATED).commit();
        SharedPreferences settings = HomePrefs.of(app);
        boolean written = write(settings, backup.prefs.get(BackupScope.SETTINGS), false);
        if (written) forgetPictures(app, settings.getAll().values());
        Log.i(TAG, "Restored " + backup.files.size() + " files and the settings: " + written);
    }

    private static void replace(Context app, List<ContentProviderOperation> writes, Uri table,
            List<Map<String, Object>> rows, Map<Long, Integer> ids) throws IOException {
        Set<String> columns;
        try (Cursor c = app.getContentResolver().query(table, null, ID + "=-1", null, null)) {
            if (c == null) throw new IOException("no " + table);
            columns = new HashSet<>(Arrays.asList(c.getColumnNames()));
        }
        writes.add(ContentProviderOperation.newDelete(table).build());
        for (Map<String, Object> row : rows) {
            if (!(row.get(ID) instanceof Long key)) throw new IOException("a row without an id");
            boolean widget = widgetId(row) > 0;
            if (widget && !ids.containsKey(key)) continue;
            ContentProviderOperation.Builder write = ContentProviderOperation.newInsert(table);
            for (Map.Entry<String, Object> cell : row.entrySet()) {
                if (columns.contains(cell.getKey())) write.withValue(cell.getKey(), cell.getValue());
            }
            if (widget) write.withValue(WIDGET_ID, ids.get(key));
            writes.add(write.build());
        }
    }

    private static void widgetLooks(Context app, List<Map<String, Object>> widgets, Map<Long, Integer> ids) {
        SharedPreferences.Editor fits = app.getSharedPreferences(WidgetFit.PREFS, Context.MODE_PRIVATE).edit().clear();
        SharedPreferences.Editor frames = app.getSharedPreferences(WidgetFrames.PREFS, Context.MODE_PRIVATE).edit().clear();
        for (Map<String, Object> widget : widgets) {
            Integer id = widget.get(ID) instanceof Long row ? ids.get(row) : null;
            if (id == null) continue;
            if (Boolean.TRUE.equals(widget.get(FIT))) fits.putBoolean(WidgetFit.key(id), true);
            if (widget.get(FRAME) instanceof String frame) frames.putString(String.valueOf(id), frame);
        }
        fits.commit();
        frames.commit();
    }

    @SuppressWarnings("unchecked")
    private static boolean write(SharedPreferences prefs, Map<String, Object> saved, boolean all) {
        if (saved == null) return false;
        BackupScope.Change change = BackupScope.change(prefs.getAll(), saved, all);
        SharedPreferences.Editor edit = prefs.edit();
        for (String key : change.remove()) edit.remove(key);
        for (Map.Entry<String, Object> value : change.put().entrySet()) {
            String key = value.getKey();
            Object v = value.getValue();
            if (v instanceof Boolean) edit.putBoolean(key, (Boolean) v);
            else if (v instanceof Integer) edit.putInt(key, (Integer) v);
            else if (v instanceof Long) edit.putLong(key, (Long) v);
            else if (v instanceof Float) edit.putFloat(key, (Float) v);
            else if (v instanceof String) edit.putString(key, (String) v);
            else if (v instanceof Set) edit.putStringSet(key, (Set<String>) v);
        }
        return edit.commit();
    }

    /** The pictures of the shortcuts that were edited before the restore: nothing refers to them any more. */
    private static void forgetPictures(Context app, Collection<?> used) {
        String[] names = app.getFilesDir().list();
        if (names == null) return;
        for (String name : names) {
            if (BackupScope.picture(name) && !used.contains(name)) new File(app.getFilesDir(), name).delete();
        }
    }
}
