package com.android.launcher66;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;

import com.android.launcher66.settings.Keys;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowAppWidgetManager;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** A backup of the real preferences and the real database, put back over other ones. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherBackupTest.Host.class)
public class LauncherBackupTest {
    private static final Uri ROWS = LauncherSettings.Favorites.CONTENT_URI_NO_NOTIFICATION,
            SCREENS = Uri.parse("content://com.android.launcher66.settings/workspaceScreens?notify=false");
    private static final ComponentName CLOCK = new ComponentName("a.clock", "a.clock.Widget"),
            MAP = new ComponentName("a.map", "a.map.Widget"), GONE = new ComponentName("a.gone", "a.gone.Widget");
    private static final String PICTURE = "icon-1a2b.png", OLD_PICTURE = "icon-9f.png";

    /** The ids the system would give and take back. */
    @Implements(AppWidgetHost.class)
    public static class Host {
        public static final List<Integer> given = new ArrayList<>(), deleted = new ArrayList<>();

        public static void clear() {
            given.clear();
            deleted.clear();
        }

        @Implementation protected int allocateAppWidgetId() {
            int id = 500 + given.size();
            given.add(id);
            return id;
        }

        @Implementation protected void deleteAppWidgetId(int id) {
            deleted.add(id);
        }
    }

    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private final Context c = RuntimeEnvironment.getApplication();
    private final SharedPreferences prefs = HomePrefs.of(c);
    private final ShadowAppWidgetManager system = shadowOf(AppWidgetManager.getInstance(c));

    private final AppWidgetProviderInfo gone = provider(GONE);

    @Before public void clear() throws Exception {
        Host.clear();
        worker(() -> {
            c.getContentResolver().delete(ROWS, null, null);
            c.getContentResolver().delete(SCREENS, null, null);
            return null;
        });
    }

    /** Everything here runs where it runs in the launcher: not on the main thread. */
    private static <T> T worker(Callable<T> code) throws Exception {
        FutureTask<T> task = new FutureTask<>(code);
        LauncherModel.runOnWorkerThread(task);
        return task.get(20, TimeUnit.SECONDS);
    }

    private static AppWidgetProviderInfo provider(ComponentName name) {
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.provider = name;
        return info;
    }

    private void row(long id, int type, String title, Object cellX, int widget, ComponentName provider) {
        ContentValues row = new ContentValues();
        row.put("_id", id);
        row.put("title", title);
        row.put("itemType", type);
        row.put("container", -100);
        row.put("screen", 3);
        if (cellX instanceof Double half) row.put("cellX", half); else row.put("cellX", (Integer) cellX);
        row.put("spanX", 1);
        row.put("appWidgetId", widget);
        if (provider != null) row.put("appWidgetProvider", provider.flattenToString());
        if (type == 1) row.put("icon", new byte[] {1, 2, 3});
        c.getContentResolver().insert(ROWS, row);
    }

    private void screen(long id, int rank) {
        ContentValues row = new ContentValues();
        row.put("_id", id);
        row.put("screenRank", rank);
        c.getContentResolver().insert(SCREENS, row);
    }

    private List<String> read(Uri table, String columns) {
        List<String> rows = new ArrayList<>();
        try (Cursor cursor = c.getContentResolver().query(table, columns.split(","), null, null, "_id")) {
            while (cursor.moveToNext()) {
                List<String> cells = new ArrayList<>();
                for (int i = 0; i < cursor.getColumnCount(); i++) cells.add(cursor.getString(i));
                rows.add(String.join("|", cells));
            }
        }
        return rows;
    }

    /** The user's launcher: two pages, a folder, an edited shortcut and three widgets. */
    private byte[] backup() throws Exception {
        for (AppWidgetProviderInfo app : List.of(provider(CLOCK), provider(MAP), gone)) system.addInstalledProvider(app);
        system.addBoundWidget(41, provider(CLOCK));
        return worker(() -> {
            prefs.edit().putBoolean(Keys.USER_LAYOUT, true).putString("home_icon_pack", "a.pack").putInt("popup_radius", 9)
                    .putString("shortcut_style_12_mode", PICTURE).putString(Keys.SPOTIFY_ACCESS_TOKEN, "secret")
                    .putString("latiude", "52.1").putString(Keys.DEVICE_CHIPSET, "7862").commit();
            list("AppStatsPrefs").edit().putStringSet("stats_apps", Set.of("a.map", "a.clock")).commit();
            c.getSharedPreferences(WidgetFrames.PREFS, 0).edit().putString("41", "0.1,0.1,0.5,0.5").commit();
            c.getSharedPreferences(WidgetFit.PREFS, 0).edit().putBoolean("fit_42", true).commit();
            Files.write(new File(c.getFilesDir(), PICTURE).toPath(), new byte[] {5, 6});
            File wallpapers = new File(c.getFilesDir(), "wallpaper_img");
            wallpapers.mkdirs();
            Files.write(new File(wallpapers, "Night.webp").toPath(), new byte[] {7});
            screen(3, 0);
            screen(8, 1);
            row(10, 0, "Maps", 0, -1, null);
            row(11, 2, "Folder", 1.5, -1, null);
            row(12, 1, "Edited", 2, -1, null);
            row(13, 4, null, 0, 41, CLOCK);
            row(14, 4, null, 1, 42, MAP);
            row(15, 4, null, 2, 43, GONE);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            LauncherBackup.save(c, out);
            return out.toByteArray();
        });
    }

    private SharedPreferences list(String name) {
        return c.getSharedPreferences(name, 0);
    }

    /** Another layout, as after the launcher was installed again. */
    private void startOver() throws Exception {
        system.removeInstalledProvider(gone);
        system.addBoundWidget(77, provider(MAP));
        worker(() -> {
            prefs.edit().clear().putInt("popup_radius", 3).putBoolean("all_apps_new_setting", true)
                    .putString("drawer_style_x_mode", OLD_PICTURE).putString(Keys.DEVICE_CHIPSET, "7870")
                    .putString(Keys.SPOTIFY_ACCESS_TOKEN, "mine").commit();
            list("AppStatsPrefs").edit().clear().putStringSet("stats_apps", Set.of("b")).commit();
            list("AppCachePrefs").edit().putStringSet("cache_apps", Set.of("b")).commit();
            c.getSharedPreferences(WidgetFrames.PREFS, 0).edit().clear().putString("77", "0,0,1,1").commit();
            c.getSharedPreferences(WidgetFit.PREFS, 0).edit().clear().putBoolean("fit_77", true).commit();
            list(LauncherAppState.getSharedPreferencesKey()).edit()
                    .putBoolean(LauncherProvider.EMPTY_DATABASE_CREATED, true).commit();
            c.getContentResolver().delete(ROWS, null, null);
            c.getContentResolver().delete(SCREENS, null, null);
            for (File file : c.getFilesDir().listFiles()) if (file.isFile()) file.delete();
            Files.write(new File(c.getFilesDir(), OLD_PICTURE).toPath(), new byte[] {8});
            screen(1, 0);
            row(1, 0, "Phone", 0, -1, null);
            row(12, 0, "Same id", 1, -1, null);
            row(13, 4, null, 2, 77, MAP);
            return null;
        });
    }

    private boolean restore(byte[] zip) throws Exception {
        BackupFile backup = worker(() -> LauncherBackup.open(c, new ByteArrayInputStream(zip)));
        LauncherBackup.Widgets widgets = new LauncherBackup.Widgets(backup);
        worker(() -> {
            widgets.prepare(c);
            for (Intent ask; (ask = widgets.next(c)) != null; ) widgets.answer(c, true);
            return null;
        });
        return restore(backup, widgets);
    }

    private boolean restore(BackupFile backup, LauncherBackup.Widgets widgets) throws Exception {
        FutureTask<Boolean> done = new FutureTask<>(() -> true), failed = new FutureTask<>(() -> true);
        LauncherBackup.restore(c, backup, widgets, done, failed);
        worker(() -> null);
        assertEquals("one of the two", !done.isDone(), failed.isDone());
        return done.isDone();
    }

    @Test public void theLayoutAndTheSettingsComeBackOnALauncherThatStartedOver() throws Exception {
        byte[] zip = backup();
        startOver();
        assertTrue(restore(zip));

        assertEquals(List.of("3|0", "8|1"), worker(() -> read(SCREENS, "_id,screenRank")));
        assertEquals("the widget of the app that is gone is left out, one is this launcher's still, one is new",
                List.of("10|Maps|0|0|-1", "11|Folder|2|1.5|-1", "12|Edited|1|2|-1", "13|null|4|0|41", "14|null|4|1|500"),
                worker(() -> read(ROWS, "_id,title,itemType,cellX,appWidgetId")));
        assertArrayEquals(new byte[] {1, 2, 3}, worker(() -> {
            try (Cursor icon = c.getContentResolver().query(ROWS, new String[] {"icon"}, "_id=12", null, null)) {
                icon.moveToFirst();
                return icon.getBlob(0);
            }
        }));
        assertEquals("the widget of the layout that was replaced", List.of(77), Host.deleted);
        assertEquals(Map.of("41", "0.1,0.1,0.5,0.5"), c.getSharedPreferences(WidgetFrames.PREFS, 0).getAll());
        assertEquals(Map.of("fit_500", true), c.getSharedPreferences(WidgetFit.PREFS, 0).getAll());

        assertTrue(prefs.getBoolean(Keys.USER_LAYOUT, false));
        assertEquals("a.pack", prefs.getString("home_icon_pack", ""));
        assertEquals(9, prefs.getInt("popup_radius", 0));
        assertFalse("it was not set then", prefs.contains("all_apps_new_setting"));
        assertFalse(prefs.contains("latiude"));
        assertEquals("this device's own", "7870", prefs.getString(Keys.DEVICE_CHIPSET, ""));
        assertEquals("this device's own", "mine", prefs.getString(Keys.SPOTIFY_ACCESS_TOKEN, ""));
        assertEquals(Set.of("a.map", "a.clock"), list("AppStatsPrefs").getStringSet("stats_apps", null));
        assertEquals(Map.of(), list("AppCachePrefs").getAll());
        assertFalse(list(LauncherAppState.getSharedPreferencesKey()).contains(LauncherProvider.EMPTY_DATABASE_CREATED));

        worker(() -> {
            assertArrayEquals(new byte[] {5, 6}, Files.readAllBytes(new File(c.getFilesDir(), PICTURE).toPath()));
            assertArrayEquals(new byte[] {7},
                    Files.readAllBytes(new File(c.getFilesDir(), "wallpaper_img/Night.webp").toPath()));
            assertFalse("no shortcut has it any more", new File(c.getFilesDir(), OLD_PICTURE).exists());
            assertFalse(new File(c.getFilesDir(), "backup_restore").exists());
            return null;
        });
    }

    @Test public void theFileHasNoSecretInIt() throws Exception {
        byte[] zip = backup();
        BackupFile backup = worker(() -> LauncherBackup.open(c, new ByteArrayInputStream(zip)));
        Map<String, Object> settings = backup.prefs.get(BackupScope.SETTINGS);
        assertEquals("a.pack", settings.get("home_icon_pack"));
        for (String key : new String[] {Keys.SPOTIFY_ACCESS_TOKEN, "latiude", Keys.DEVICE_CHIPSET}) {
            assertNull(key, settings.get(key));
        }
        assertFalse(settings.containsValue("secret"));
    }

    @Test public void theUserIsAskedOnlyForWidgetsTheSystemDoesNotGive() throws Exception {
        byte[] zip = backup();
        BackupFile backup = worker(() -> LauncherBackup.open(c, new ByteArrayInputStream(zip)));
        system.setAllowedToBindAppWidgets(false);
        LauncherBackup.Widgets widgets = new LauncherBackup.Widgets(backup);
        worker(() -> {
            assertTrue(widgets.missing(c));
            widgets.prepare(c);
            Intent ask = widgets.next(c);
            assertNotNull("the clock is this launcher's", ask);
            assertEquals(AppWidgetManager.ACTION_APPWIDGET_BIND, ask.getAction());
            assertEquals(MAP, ask.getParcelableExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER));
            assertEquals(500, ask.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0));
            widgets.answer(c, false);
            assertEquals("it goes back", List.of(500), Host.deleted);
            ask = widgets.next(c);
            assertEquals(GONE, ask.getParcelableExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER));
            widgets.answer(c, true);
            assertNull(widgets.next(c));
            return null;
        });
        assertTrue(restore(backup, widgets));
        assertEquals(List.of("41", "501"), worker(() -> {
            List<String> ids = read(ROWS, "appWidgetId");
            ids.removeIf("-1"::equals);
            return ids;
        }));
    }

    @Test public void aLauncherThatKeptItsWidgetsIsNotAsked() throws Exception {
        byte[] zip = backup();
        system.addBoundWidget(42, provider(MAP));
        system.addBoundWidget(43, provider(GONE));
        BackupFile backup = worker(() -> LauncherBackup.open(c, new ByteArrayInputStream(zip)));
        LauncherBackup.Widgets widgets = new LauncherBackup.Widgets(backup);
        assertFalse(worker(() -> widgets.missing(c)));
        assertTrue(restore(zip));
        assertEquals(List.of(), Host.given);
        assertEquals(List.of(), Host.deleted);
        assertEquals(6, worker(() -> read(ROWS, "_id")).size());
    }

    @Test public void whenTheTablesCannotBeReplacedNothingIs() throws Exception {
        byte[] zip = backup();
        startOver();
        BackupFile backup = worker(() -> LauncherBackup.open(c, new ByteArrayInputStream(zip)));
        backup.tables.get("favorites").add(backup.tables.get("favorites").get(0));
        LauncherBackup.Widgets widgets = new LauncherBackup.Widgets(backup);
        worker(() -> {
            widgets.prepare(c);
            return widgets.next(c);
        });
        assertFalse(restore(backup, widgets));
        assertEquals(List.of("1|Phone", "12|Same id", "13|null"), worker(() -> read(ROWS, "_id,title")));
        assertEquals(List.of("1"), worker(() -> read(SCREENS, "_id")));
        assertEquals(3, prefs.getAll().get("popup_radius"));
        assertEquals("only the new one goes back", List.of(500), Host.deleted);
        worker(() -> {
            assertTrue(new File(c.getFilesDir(), OLD_PICTURE).exists());
            assertFalse(new File(c.getFilesDir(), PICTURE).exists());
            assertFalse(new File(c.getFilesDir(), "backup_restore").exists());
            return null;
        });
    }

    @Test public void aFileWithoutALayoutIsNoBackup() throws Exception {
        BackupFile half = new BackupFile(new BackupFile.Header("1", 1, "", 1, 2, 3));
        half.prefs.put(BackupScope.SETTINGS, Map.of("a", 1));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        half.write(out);
        worker(() -> assertThrows(IOException.class, () -> LauncherBackup.open(c, new ByteArrayInputStream(out.toByteArray()))));
        BackupFile.Header here = LauncherBackup.header(c, 5);
        assertTrue(here.shortSide() > 0 && here.shortSide() <= here.longSide() && here.density() > 0);
    }
}
