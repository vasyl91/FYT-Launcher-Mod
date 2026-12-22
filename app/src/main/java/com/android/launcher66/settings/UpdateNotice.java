package com.android.launcher66.settings;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.VisibleForTesting;
import androidx.appcompat.app.AlertDialog;

import com.android.launcher66.BuildConfig;
import com.android.launcher66.HomePrefs;
import com.android.launcher66.LauncherApplication;
import com.android.launcher66.R;

/**
 * The notice over the home screen that there is an update of the launcher (the owner, 2026-12-22; StartNoticePlan says
 * when it comes).
 *
 * <p>The rules:
 * <ul>
 *   <li>A dialog of the usual size. A touch beside it and Back do nothing; only its three buttons close it: "Turn off" in
 *       the lower left corner, the same switch as in the settings' section of the version ({@link Keys#UPDATE_NOTICE});
 *       "Later" in the middle; "Update" in the lower right corner, which does what the button in the settings does.</li>
 *   <li>It lies over everything of the launcher: as a dialog it is above the launcher's window with the drawer and above
 *       the windows of the panes and bars. Only the pinned PiP of FYT, a task of its own, would cover it; where one is
 *       set, the dialog is a window over all apps, and goes while the launcher is not in front.</li>
 *   <li>The download and the installation show in the same dialog, with "Cancel" until the installation begins.</li>
 *   <li>A new activity of the launcher (a turn of the screen) shows the dialog again as it was.</li>
 *   <li>Without leave to install apps Android's screen for it opens first; the notice stays for another tap.</li>
 * </ul>
 * One for the process, main thread only.
 */
public final class UpdateNotice {

    private static final String TAG = "UpdateNotice";

    /** What looking for an update came to. */
    public interface Look {
        void found();

        void upToDate();

        void unknown();
    }

    private enum Phase {
        NONE, LOOKING, ASKING, DOWNLOADING, INSTALLING
    }

    private static boolean sUpdating;

    private final Context app;
    private final Runnable answered;
    private final VersionChecker checker = new VersionChecker();
    private Phase phase = Phase.NONE;
    private String version;
    private int progress;
    private Activity host;
    private AlertDialog dialog;
    private View content;
    private boolean overAllApps;

    /** @param answered the user pressed one of the three buttons */
    public UpdateNotice(Context app, Runnable answered) {
        this.app = app;
        this.answered = answered;
    }

    /** Whether the home screen's notice is updating the launcher: one download at a time (SettingsFragmentFirst). */
    static boolean updating() {
        return sUpdating;
    }

    /** An update is looked for, or the notice is open. */
    public boolean busy() {
        return phase != Phase.NONE;
    }

    public void look(Look look) {
        phase = Phase.LOOKING;
        checker.checkForUpdate(BuildConfig.VERSION_NAME, new VersionChecker.VersionCheckCallback() {
            @Override
            public void onUpdateAvailable(String latest) {
                // A debug build is offered the release of its own version too, in the settings only
                if (VersionChecker.compareVersions(latest, BuildConfig.VERSION_NAME) <= 0) {
                    onUpToDate();
                    return;
                }
                Log.i(TAG, "Version " + latest + " can be installed");
                ask(latest);
                look.found();
            }

            @Override
            public void onUpToDate() {
                phase = Phase.NONE;
                look.upToDate();
            }

            @Override
            public void onError(String error) {
                Log.i(TAG, error);
                phase = Phase.NONE;
                look.unknown();
            }
        });
    }

    @VisibleForTesting
    void ask(String latest) {
        version = latest;
        phase = Phase.ASKING;
    }

    /** Shows the notice over this activity, if there is one to show and it is not there already. */
    public void attach(Activity activity) {
        if (phase == Phase.NONE || phase == Phase.LOOKING || activity.isFinishing() || activity.isDestroyed()) return;
        if (dialog != null && host == activity) return;
        dismiss();
        host = activity;
        AlertDialog.Builder builder = SettingsDialogs.builder(activity);
        content = LayoutInflater.from(builder.getContext()).inflate(R.layout.update_notice, null);
        dialog = builder.setTitle(R.string.update_notice_title).setMessage(" ").setView(content).create();
        dialog.setCancelable(false);
        dialog.setCanceledOnTouchOutside(false);
        overAllApps = pinnedPipSet(activity) && Settings.canDrawOverlays(activity);
        if (overAllApps && dialog.getWindow() != null) {
            dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
        }
        content.findViewById(R.id.update_notice_off).setOnClickListener(v -> {
            HomePrefs.of(app).edit().putBoolean(Keys.UPDATE_NOTICE, false).apply();
            close();
        });
        content.findViewById(R.id.update_notice_later).setOnClickListener(v -> later());
        content.findViewById(R.id.update_notice_update).setOnClickListener(v -> update());
        try {
            dialog.show();
        } catch (RuntimeException e) {
            // The activity's window is going away: its next resume shows it
            Log.w(TAG, "The notice could not be shown: " + e);
            forget();
            return;
        }
        fill();
    }

    private static boolean pinnedPipSet(Context context) {
        if (!LauncherApplication.supportsPinnedPip()) return false;
        HomePrefs prefs = HomePrefs.of(context);
        return LauncherApplication.isPinnedMode(prefs, Keys.PIP_FIRST_MODE)
                || LauncherApplication.isPinnedMode(prefs, Keys.PIP_SECOND_MODE)
                || LauncherApplication.isPinnedMode(prefs, Keys.PIP_THIRD_MODE)
                || LauncherApplication.isPinnedMode(prefs, Keys.PIP_FOURTH_MODE);
    }

    /** What the dialog says in this phase. */
    private void fill() {
        if (dialog == null) return;
        boolean asking = phase == Phase.ASKING;
        dialog.setMessage(asking ? app.getString(R.string.update_notice_message, version, BuildConfig.VERSION_NAME)
                : phase == Phase.INSTALLING ? app.getString(R.string.installing_launcher_update)
                : app.getString(R.string.progress_dialog_str, version));
        content.findViewById(R.id.update_notice_off).setVisibility(asking ? View.VISIBLE : View.INVISIBLE);
        content.findViewById(R.id.update_notice_update).setVisibility(asking ? View.VISIBLE : View.INVISIBLE);
        Button middle = content.findViewById(R.id.update_notice_later);
        middle.setText(asking ? R.string.update_notice_later : R.string.cancel_btn);
        middle.setVisibility(phase == Phase.INSTALLING ? View.INVISIBLE : View.VISIBLE);
        ProgressBar bar = content.findViewById(R.id.update_notice_progress);
        bar.setVisibility(asking ? View.GONE : View.VISIBLE);
        bar.setIndeterminate(phase == Phase.INSTALLING);
        bar.setProgress(progress);
    }

    private void later() {
        if (phase == Phase.DOWNLOADING) checker.cancelDownload();
        close();
    }

    private void update() {
        if (phase != Phase.ASKING || host == null || openedInstallLeave(host)) return;
        progress = 0;
        phase = Phase.DOWNLOADING;
        sUpdating = true;
        answered.run();
        fill();
        checker.downloadAndInstallApk(app, version, new VersionChecker.DownloadCallback() {
            @Override
            public void onDownloadStarted(String fileName) {
            }

            @Override
            public void onDownloadProgress(int percent) {
                progress = percent;
                if (dialog != null) {
                    ((ProgressBar) content.findViewById(R.id.update_notice_progress)).setProgress(percent);
                }
            }

            @Override
            public void onInstallStarted() {
                phase = Phase.INSTALLING;
                fill();
            }

            @Override
            public void onDownloadComplete() {
                close();
            }

            @Override
            public void onDownloadError(String error) {
                close();
                Toast.makeText(app, error, Toast.LENGTH_LONG).show();
            }
        });
    }

    /**
     * Without leave to install unknown apps the download would end in a refused install: opens Android's screen to give
     * it and returns true. For the update in the settings as well.
     */
    static boolean openedInstallLeave(Activity activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || LauncherApplication.hasSystemPrivileges()
                || activity.getPackageManager().canRequestPackageInstalls()) {
            return false;
        }
        try {
            activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.getPackageName())));
            Toast.makeText(LauncherApplication.sApp, R.string.update_allow_install, Toast.LENGTH_LONG).show();
            return true;
        } catch (ActivityNotFoundException e) {
            Log.w(TAG, "No screen to allow installing unknown apps, trying the update anyway", e);
            return false;
        }
    }

    /** The launcher is no longer in front: a window over all apps goes with it, a dialog of the activity stays. */
    public void paused(Activity activity) {
        if (host == activity && overAllApps) dismiss();
    }

    public void detach(Activity activity) {
        if (host == activity) dismiss();
    }

    private void close() {
        boolean asked = phase == Phase.ASKING;
        phase = Phase.NONE;
        sUpdating = false;
        dismiss();
        if (asked) answered.run();
    }

    private void dismiss() {
        AlertDialog shown = dialog;
        forget();
        if (shown == null) return;
        try {
            shown.dismiss();
        } catch (RuntimeException e) {
            Log.w(TAG, "The notice could not be dismissed: " + e);
        }
    }

    private void forget() {
        dialog = null;
        content = null;
        host = null;
        overAllApps = false;
    }

    @VisibleForTesting
    AlertDialog dialog() {
        return dialog;
    }
}
