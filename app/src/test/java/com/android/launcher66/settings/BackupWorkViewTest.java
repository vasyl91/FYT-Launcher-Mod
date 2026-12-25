package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Looper;
import android.os.Process;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;

import com.android.launcher66.BackupFile;
import com.android.launcher66.BackupScope;
import com.android.launcher66.LauncherBackupTest;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowProcess;
import org.robolectric.shadows.ShadowToast;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.concurrent.TimeUnit;

/** The two rows of the backup in "Launcher management", from the tap to the end of the process (BackupWork). */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherBackupTest.Host.class,
        qualifiers = "w400dp-h800dp-port-mdpi")
public class BackupWorkViewTest {
    private static final Uri FILE = Uri.parse("content://documents/backup.zip");
    private static final ComponentName CLOCK = new ComponentName("a.clock", "a.clock.Widget");

    private final Context c = RuntimeEnvironment.getApplication();
    private SharedPreferences prefs;
    private ActivityController<SettingsActivity> controller;

    @Before public void openManagement() throws Exception {
        ShadowProcess.clearKilledProcesses();
        LauncherBackupTest.Host.clear();
        prefs = PreferenceManager.getDefaultSharedPreferences(c);
        prefs.edit().putInt("popup_radius", 9).commit();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        idle();
        SettingsFragmentFirst parent = (SettingsFragmentFirst) activity().getSupportFragmentManager()
                .findFragmentById(android.R.id.content);
        LayoutSettings.open(parent, "launcher_management");
        idle();
    }

    @After public void close() throws Exception {
        // As the user leaves it: a restore that a test left open ends, and the next one begins with none
        activity().finish();
        if (!activity().isDestroyed()) controller.pause().stop().destroy();
        settle();
        ShadowProcess.clearKilledProcesses();
    }

    private SettingsActivity activity() {
        return controller.get();
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    /** What the worker does, and what it posts, in turns. */
    private static void settle() throws Exception {
        for (int i = 0; i < 4; i++) {
            BackupWork.worker.submit(() -> { }).get(20, TimeUnit.SECONDS);
            idle();
        }
    }

    private LayoutSettings page() {
        return (LayoutSettings) activity().getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    private Intent tap(String key) {
        Preference row = page().findPreference(key);
        assertNotNull(key, row);
        row.performClick();
        idle();
        ShadowActivity.IntentForResult asked = shadowOf(activity()).getNextStartedActivityForResult();
        return asked == null ? null : asked.intent;
    }

    private void answer(Intent asked, int code, Uri file) throws Exception {
        shadowOf(activity()).receiveResult(asked, code, file == null ? null : new Intent().setData(file));
        idle();
        settle();
    }

    private byte[] save() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        shadowOf(c.getContentResolver()).registerOutputStream(FILE, out);
        Intent asked = tap("backup_save");
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, asked.getAction());
        assertEquals("application/zip", asked.getType());
        assertTrue(asked.getStringExtra(Intent.EXTRA_TITLE).matches("Launcher66_\\d{4}-\\d\\d-\\d\\d_\\d{4}\\.zip"));
        answer(asked, Activity.RESULT_OK, FILE);
        assertTrue(ShadowToast.getTextOfLatestToast().startsWith(c.getString(R.string.backup_saved, "")));
        return out.toByteArray();
    }

    private void open(byte[] file) throws Exception {
        shadowOf(c.getContentResolver()).registerInputStreamSupplier(FILE, () -> new ByteArrayInputStream(file));
        Intent asked = tap("backup_restore");
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, asked.getAction());
        answer(asked, Activity.RESULT_OK, FILE);
    }

    private static AlertDialog dialog() {
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        return dialog != null && dialog.isShowing() ? dialog : null;
    }

    private static String message() {
        return ((TextView) dialog().findViewById(android.R.id.message)).getText().toString();
    }

    private void press(int button) throws Exception {
        dialog().getButton(button).performClick();
        idle();
        settle();
    }

    private boolean staged() {
        return new File(c.getFilesDir(), "backup_restore").exists();
    }

    private void waitForTheEnd() throws Exception {
        controller.pause().stop().destroy();
        long until = System.currentTimeMillis() + 10_000;
        while (!ShadowProcess.wasKilled(Process.myPid()) && System.currentTimeMillis() < until) Thread.sleep(20);
        assertTrue(ShadowProcess.wasKilled(Process.myPid()));
    }

    @Test public void aBackupIsPutBackOnceTheSettingsAreGoneAndTheProcessEnds() throws Exception {
        byte[] file = save();
        prefs.edit().putInt("popup_radius", 3).putBoolean("all_apps_new_setting", true).commit();
        open(file);
        String question = message();
        assertTrue(question, question.contains(c.getString(R.string.backup_question)));
        assertFalse("the same screen", question.contains(c.getString(R.string.backup_other_screen)));
        assertFalse("no widgets", question.contains(c.getString(R.string.backup_widgets)));
        assertEquals(3, prefs.getInt("popup_radius", 0));

        press(DialogInterface.BUTTON_POSITIVE);
        assertTrue(activity().isFinishing());
        assertEquals("nothing while the settings are there", 3, prefs.getInt("popup_radius", 0));
        assertFalse(ShadowProcess.wasKilled(Process.myPid()));
        waitForTheEnd();
        assertEquals(9, prefs.getInt("popup_radius", 0));
        assertFalse(prefs.contains("all_apps_new_setting"));
        assertFalse(staged());
    }

    @Test public void theQuestionOutlivesATurnOfTheScreenAndCancelLeavesEverything() throws Exception {
        byte[] file = save();
        prefs.edit().putInt("popup_radius", 3).commit();
        open(file);
        AlertDialog before = dialog();
        String question = message();
        controller.recreate();
        settle();
        assertFalse(before.isShowing());
        assertEquals(question, message());
        assertTrue(staged());
        press(DialogInterface.BUTTON_NEGATIVE);
        assertNull(dialog());
        assertFalse(staged());
        assertFalse(activity().isFinishing());
        controller.recreate();
        settle();
        assertNull("it is over", dialog());
        controller.pause().stop().destroy();
        settle();
        assertEquals(3, prefs.getInt("popup_radius", 0));
        assertFalse(ShadowProcess.wasKilled(Process.myPid()));
    }

    @Test public void leavingThePageEndsIt() throws Exception {
        byte[] file = save();
        open(file);
        AlertDialog question = dialog();
        activity().getSupportFragmentManager().popBackStackImmediate();
        settle();
        assertFalse(question.isShowing());
        assertFalse(staged());
    }

    @Test public void theSystemIsAskedForAWidgetBeforeAnythingIsReplaced() throws Exception {
        AppWidgetProviderInfo clock = new AppWidgetProviderInfo();
        clock.provider = CLOCK;
        shadowOf(AppWidgetManager.getInstance(c)).addInstalledProvider(clock);
        shadowOf(AppWidgetManager.getInstance(c)).setAllowedToBindAppWidgets(false);
        android.content.ContentValues row = new android.content.ContentValues();
        row.put("_id", 5);
        row.put("itemType", 4);
        row.put("appWidgetId", 41);
        row.put("appWidgetProvider", CLOCK.flattenToString());
        Uri rows = Uri.parse("content://com.android.launcher66.settings/favorites?notify=false");
        BackupWork.worker.submit(() -> {
            c.getContentResolver().delete(rows, null, null);
            return c.getContentResolver().insert(rows, row);
        }).get();
        open(save());
        assertTrue(message().contains(c.getString(R.string.backup_widgets)));
        press(DialogInterface.BUTTON_POSITIVE);
        Intent asked = shadowOf(activity()).getNextStartedActivityForResult().intent;
        assertEquals(AppWidgetManager.ACTION_APPWIDGET_BIND, asked.getAction());
        assertEquals(CLOCK, asked.getParcelableExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER));
        assertFalse(activity().isFinishing());
        answer(asked, Activity.RESULT_OK, null);
        assertTrue(activity().isFinishing());
        waitForTheEnd();
        BackupWork.worker.submit(() -> {
            try (android.database.Cursor back = c.getContentResolver().query(rows, new String[] {"appWidgetId"}, null,
                    null, null)) {
                assertTrue(back.moveToFirst());
                assertEquals(500, back.getInt(0));
            }
            return null;
        }).get();
    }

    @Test public void anotherFileIsRefusedAndSoIsANewerOne() throws Exception {
        open("no backup".getBytes());
        assertNull(dialog());
        assertEquals(c.getString(R.string.backup_not_valid), ShadowToast.getTextOfLatestToast());
        assertFalse(staged());
        ByteArrayOutputStream newer = new ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(newer)) {
            zip.putNextEntry(new java.util.zip.ZipEntry("backup.properties"));
            zip.write("format=99".getBytes());
        }
        open(newer.toByteArray());
        assertNull(dialog());
        assertEquals(c.getString(R.string.backup_too_new), ShadowToast.getTextOfLatestToast());
    }

    @Test public void aUnitWithoutAnAppForFilesUsesTheDownloads() throws Exception {
        shadowOf((android.app.Application) c).checkActivities(true);
        assertNull(tap("backup_restore"));
        settle();
        assertEquals(c.getString(R.string.action_unavailable), ShadowToast.getTextOfLatestToast());
        assertNull(tap("backup_save"));
        settle();
        String said = ShadowToast.getTextOfLatestToast();
        assertTrue(said, said.startsWith(c.getString(R.string.backup_saved, "")) && said.contains(BackupWork.FOLDER));
        prefs.edit().putInt("popup_radius", 3).commit();
        assertNull(tap("backup_restore"));
        settle();
        AlertDialog list = dialog();
        assertEquals(1, list.getListView().getCount());
        list.getListView().performItemClick(null, 0, 0);
        idle();
        settle();
        assertTrue(message().contains(c.getString(R.string.backup_question)));
    }

    @Test public void theQuestionSaysWhereItIsFrom() {
        BackupFile.Header here = new BackupFile.Header("2", 0, "", 720, 1280, 240);
        String same = BackupWork.question(activity(), new BackupFile.Header("1.9", 1_790_000_000_000L, "Unit 7", 720, 1280,
                240), here, false);
        assertTrue(same, same.contains("2026") && same.contains(" · Unit 7 · 1.9\n\n"));
        String other = BackupWork.question(activity(), new BackupFile.Header("", 1_790_000_000_000L, "", 1080, 2340, 420),
                here, true);
        assertFalse(other, other.contains("·"));
        assertTrue(other.contains(c.getString(R.string.backup_other_screen)));
        assertTrue(other.contains(c.getString(R.string.backup_widgets)));
    }

    @Test public void theFilesOfTheSettingsAreTheOnesABackupKnows() {
        assertTrue(BackupScope.file(CanbusLibrary.USER_FILE_NAME));
        assertTrue(BackupScope.file(CanbusLibrary.USER_FILE_NAME_7870));
    }
}
