package com.android.launcher66.settings;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.text.format.DateUtils;
import android.util.Log;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.android.launcher66.BackupFile;
import com.android.launcher66.LauncherBackup;
import com.android.launcher66.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * "Back up settings and layout" and "Restore from a backup" in "Launcher management" (the owner, 2026-12-25): asks for the
 * file, asks before anything is replaced, asks the system for the widgets, and hands the restore to LauncherRestart. What
 * is in a backup and how it comes back is LauncherBackup's.
 *
 * <p>The rules:
 * <ul>
 *   <li>Nothing changes before the user confirmed the question, which says where and when the backup was made. Until the
 *       settings close every step can still be left, and then nothing has changed.</li>
 *   <li>The step the restore is at outlives a turn of the screen, which makes this fragment again: the one that is there
 *       goes on with it ({@link #proceed}). Leaving the page ends it.</li>
 *   <li>A unit without an app for choosing files (some FYT units) saves to {@value #FOLDER} in the downloads and offers the
 *       backups found there.</li>
 * </ul>
 * A fragment without a view, for the results of the activities it starts.
 */
public final class BackupWork extends Fragment {

    private static final String TAG = "BackupWork";
    static final String FOLDER = "Launcher66_Backup";
    private static final String ZIP = ".zip";
    /** One thread: what gives the widgets of a restore back comes after what asked for them. */
    static final ExecutorService worker = Executors.newSingleThreadExecutor(work -> new Thread(work, "Backup"));

    private enum Step { WORKING, QUESTION, WIDGET, WIDGET_ASKED, READY }

    /** A backup that was opened to be restored. Main thread, but for the widgets, which are the worker's. */
    private static final class Restore {
        final BackupFile backup;
        final LauncherBackup.Widgets widgets;
        final String question;
        Step step = Step.QUESTION;
        Intent consent;

        Restore(BackupFile backup, LauncherBackup.Widgets widgets, String question) {
            this.backup = backup;
            this.widgets = widgets;
            this.question = question;
        }
    }

    @Nullable
    private static Restore sRestore;
    /** Counts the times the page was left, for a file that was still being read then. */
    private static int sLeft;
    /** The fragment on the screen, for a step that was made ready on the worker. */
    @Nullable
    private static BackupWork sShown;

    private final ActivityResultLauncher<String> target =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/zip"), uri -> {
                if (uri != null) save(uri);
            });
    private final ActivityResultLauncher<String[]> source =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) open(uri);
            });
    private final ActivityResultLauncher<Intent> widget =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> answered(result.getResultCode() == Activity.RESULT_OK));
    private AlertDialog dialog;

    /** The one that belongs to this page. */
    static BackupWork of(Fragment page) {
        Fragment there = page.getChildFragmentManager().findFragmentByTag(TAG);
        if (there == null) {
            there = new BackupWork();
            page.getChildFragmentManager().beginTransaction().add(there, TAG).commitNow();
        }
        return (BackupWork) there;
    }

    private static void main(Runnable work) {
        new Handler(Looper.getMainLooper()).post(work);
    }

    private static void toast(Context app, CharSequence text) {
        main(() -> Toast.makeText(app, text, Toast.LENGTH_LONG).show());
    }

    // The backup

    static String fileName(long now) {
        return "Launcher66_" + new SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.ROOT).format(new Date(now)) + ZIP;
    }

    void save() {
        try {
            target.launch(fileName(System.currentTimeMillis()));
        } catch (ActivityNotFoundException e) {
            save(null);
        }
    }

    /** @param chosen the user's file; null for one in the downloads */
    private void save(@Nullable Uri chosen) {
        Context app = requireContext().getApplicationContext();
        worker.execute(() -> {
            try {
                String place = chosen != null ? toDocument(app, chosen) : toDownloads(app);
                toast(app, app.getString(R.string.backup_saved, place));
            } catch (IOException | RuntimeException e) {
                Log.e(TAG, "The backup was not saved", e);
                toast(app, app.getString(R.string.backup_save_failed));
            }
        });
    }

    private static String toDocument(Context app, Uri file) throws IOException {
        try (OutputStream out = app.getContentResolver().openOutputStream(file, "wt")) {
            if (out == null) throw new IOException("no stream");
            LauncherBackup.save(app, out);
        } catch (IOException | RuntimeException e) {
            // The system has made the file already: one that is empty or cut short must not pass for a backup
            try {
                DocumentsContract.deleteDocument(app.getContentResolver(), file);
            } catch (Exception kept) {
                Log.w(TAG, "The unfinished file stays: " + kept);
            }
            throw e;
        }
        try (Cursor c = app.getContentResolver().query(file, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(0) != null) return c.getString(0);
        } catch (RuntimeException e) {
            Log.w(TAG, "The file has no name: " + e);
        }
        return "";
    }

    private static String toDownloads(Context app) throws IOException {
        File folder = LogcatWorker.usablePublicDir(app, FOLDER);
        boolean shared = folder != null;
        if (folder == null) folder = LogcatWorker.resolveFallbackDir(app, FOLDER);
        if (folder == null) throw new IOException("no folder to save to");
        File file = new File(folder, fileName(System.currentTimeMillis()));
        try (OutputStream out = new FileOutputStream(file)) {
            LauncherBackup.save(app, out);
        } catch (IOException | RuntimeException e) {
            file.delete();
            throw e;
        }
        return shared ? "Download/" + FOLDER + "/" + file.getName() : file.getPath();
    }

    // The restore

    void choose() {
        try {
            // Some apps know a zip file only as any file
            source.launch(new String[] {"application/zip", "application/octet-stream", "*/*"});
        } catch (ActivityNotFoundException e) {
            chooseFromDownloads();
        }
    }

    private void chooseFromDownloads() {
        Context app = requireContext().getApplicationContext();
        worker.execute(() -> {
            File folder = LogcatWorker.usablePublicDir(app, FOLDER);
            if (folder == null) folder = LogcatWorker.resolveFallbackDir(app, FOLDER);
            String[] names = folder == null ? null : folder.list((dir, name) -> name.endsWith(ZIP));
            if (names == null || names.length == 0) {
                toast(app, app.getString(R.string.action_unavailable));
                return;
            }
            // The names begin with the date: the newest first
            Arrays.sort(names, Collections.reverseOrder());
            File from = folder;
            main(() -> {
                BackupWork shown = sShown;
                if (shown == null) return;
                shown.show(SettingsDialogs.builder(shown.requireContext()).setTitle(R.string.backup_restore)
                        .setItems(names, (d, which) -> shown.open(Uri.fromFile(new File(from, names[which]))))
                        .setNegativeButton(android.R.string.cancel, null));
            });
        });
    }

    private void open(Uri file) {
        if (sRestore != null) return;
        Context app = requireContext().getApplicationContext();
        // The dates and texts in the language of the settings
        Context texts = requireContext();
        int left = sLeft;
        worker.execute(() -> {
            try (InputStream in = app.getContentResolver().openInputStream(file)) {
                if (in == null) throw new IOException("no stream");
                BackupFile backup = LauncherBackup.open(app, in);
                LauncherBackup.Widgets widgets = new LauncherBackup.Widgets(backup);
                Restore restore = new Restore(backup, widgets, question(texts, backup.header,
                        LauncherBackup.header(app, 0), widgets.missing(app)));
                main(() -> {
                    sRestore = restore;
                    if (left == sLeft) proceed(); else leave(app);
                });
            } catch (IOException | RuntimeException e) {
                Log.w(TAG, "No backup to restore", e);
                LauncherBackup.discard(app);
                toast(app, app.getString(e instanceof IOException io && LauncherBackup.newer(io)
                        ? R.string.backup_too_new : R.string.backup_not_valid));
            }
        });
    }

    static String question(Context c, BackupFile.Header made, BackupFile.Header here, boolean widgets) {
        StringBuilder text = new StringBuilder(DateUtils.formatDateTime(c, made.made(),
                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_YEAR | DateUtils.FORMAT_SHOW_TIME));
        for (String part : new String[] {made.device(), made.version()}) {
            if (!part.isEmpty()) text.append(" · ").append(part);
        }
        text.append("\n\n").append(c.getString(R.string.backup_question));
        if (!made.sameScreen(here)) text.append("\n\n").append(c.getString(R.string.backup_other_screen));
        if (widgets) text.append("\n\n").append(c.getString(R.string.backup_widgets));
        return text.toString();
    }

    @Override public void onStart() {
        super.onStart();
        sShown = this;
        proceed();
    }

    @Override public void onStop() {
        if (sShown == this) sShown = null;
        super.onStop();
    }

    @Override public void onDestroy() {
        if (dialog != null) dialog.dismiss();
        Fragment page = getParentFragment();
        if (requireActivity().isFinishing() || page != null && page.isRemoving()) {
            sLeft++;
            leave(requireContext().getApplicationContext());
        }
        super.onDestroy();
    }

    private void show(AlertDialog.Builder question) {
        if (dialog != null) dialog.dismiss();
        dialog = question.show();
    }

    /** Goes on with the restore where it is; the fragment that is on the screen does it. */
    private static void proceed() {
        Restore restore = sRestore;
        BackupWork here = sShown;
        if (restore == null || here == null) return;
        Context app = here.requireContext().getApplicationContext();
        switch (restore.step) {
            case QUESTION:
                if (here.dialog != null && here.dialog.isShowing()) return;
                here.show(SettingsDialogs.builder(here.requireContext()).setTitle(R.string.backup_restore)
                        .setMessage(restore.question)
                        .setOnCancelListener(d -> leave(app))
                        .setNegativeButton(android.R.string.cancel, (d, which) -> leave(app))
                        .setPositiveButton(android.R.string.ok, (d, which) -> here.next(restore, true, false)));
                break;
            case WIDGET:
                restore.step = Step.WIDGET_ASKED;
                try {
                    here.widget.launch(restore.consent);
                } catch (ActivityNotFoundException | SecurityException e) {
                    here.answered(false);
                }
                break;
            case READY:
                sRestore = null;
                LauncherRestart.request(here.requireActivity(), end -> LauncherBackup.restore(app, restore.backup,
                        restore.widgets, end, () -> toast(app, app.getString(R.string.backup_restore_failed))));
                break;
            default:
                // The worker, or the system's question about a widget, goes on with it
        }
    }

    /** The system's question about a widget was answered. */
    private void answered(boolean allowed) {
        if (sRestore != null && sRestore.step == Step.WIDGET_ASKED) next(sRestore, false, allowed);
    }

    /** The user confirmed, or answered for a widget: on to the next widget, or to the end. */
    private void next(Restore restore, boolean first, boolean allowed) {
        Context app = requireContext().getApplicationContext();
        restore.step = Step.WORKING;
        worker.execute(() -> {
            Intent consent = null;
            try {
                if (first) restore.widgets.prepare(app); else restore.widgets.answer(app, allowed);
                consent = restore.widgets.next(app);
            } catch (RuntimeException e) {
                // Without the ones that have no id yet
                Log.e(TAG, "The widgets could not be asked for", e);
            }
            Intent question = consent;
            main(() -> {
                if (sRestore != restore) return;
                restore.consent = question;
                restore.step = question != null ? Step.WIDGET : Step.READY;
                proceed();
            });
        });
    }

    /** Nothing is replaced. */
    private static void leave(Context app) {
        Restore restore = sRestore;
        if (restore == null) return;
        sRestore = null;
        worker.execute(() -> {
            restore.widgets.release(app);
            LauncherBackup.discard(app);
        });
    }
}
