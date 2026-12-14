package com.android.launcher66.settings;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.core.content.FileProvider;

import com.android.async.AsyncTask;
import com.android.launcher66.BuildConfig;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.atomic.AtomicReference;

import ru.solrudev.ackpine.DisposableSubscriptionContainer;
import ru.solrudev.ackpine.installer.PackageInstaller;
import ru.solrudev.ackpine.installer.parameters.InstallParameters;
import ru.solrudev.ackpine.session.Failure;
import ru.solrudev.ackpine.session.Session;
import ru.solrudev.ackpine.session.parameters.Confirmation;

public class VersionChecker {

    private static final String TAG = "VersionChecker";
    private static final String GITHUB_RELEASES_URL = "https://github.com/vasyl91/FYT-Launcher-Mod/releases/latest";
    /**
     * The release asset this build updates from, which is also the downloaded file's name:
     * system_release_ or standard_release_ + version. Up to 1.2.1 the download fetched
     * update<version>.apk (the system build) whatever the flavor, so the standard build (then
     * "phone") got the system build, which declares permissions in a group Android 12+ does not
     * have: -127, INSTALL_FAILED_BAD_PERMISSION_GROUP (and its shared system uid could not have
     * replaced the standard build either). Releases still carry the system build as
     * update<version>.apk too, for those versions, and as fyt_release_<version>.apk, the name
     * it had while this build was called "fyt" (.github/workflows/release-assets.yml).
     */
    private static final String UPDATE_FILE_PREFIX = BuildConfig.FLAVOR + "_release_";
    private static final String UPDATE_FILE_SUFFIX = ".apk";
    /** Names earlier versions downloaded updates as: such files are never used again. */
    private static final String[] LEGACY_UPDATE_FILE_PREFIXES = { "update", "phone_release_", "fyt_release_" };

    /** The name of the release file this build downloads for the given version. */
    public static String updateFileName(String version) {
        // A debug 1.2.1 can install the published release of the same version.
        // Its GitHub assets still use the flavor names from before the rename.
        if ("1.2.1".equals(version)) {
            String prefix = switch (BuildConfig.FLAVOR) {
                case "standard" -> "phone_release_";
                case "system" -> "fyt_release_";
                default -> UPDATE_FILE_PREFIX;
            };
            return prefix + version + UPDATE_FILE_SUFFIX;
        }
        return UPDATE_FILE_PREFIX + version + UPDATE_FILE_SUFFIX;
    }

    private AsyncTask<Void, Void, String> checkTask;
    private AsyncTask<Void, Integer, File> downloadTask;
    private DisposableSubscriptionContainer installSubscriptions;

    /**
     * Callbacks behind a reference that can be cleared. This is the leak from the
     * LeakCanary report:
     *   Thread 'pool-4-thread-1'
     *     -> VersionChecker$1 (anonymous AsyncTask, Java Local on the thread's stack)
     *       -> VersionChecker$1.val$callback
     *         -> SettingsFragmentFirst$2
     *           -> SettingsFragmentFirst$2.this$0  == SettingsFragmentFirst
     *
     * The callback used to be captured directly in the synthetic val$callback field, so
     * while doInBackground() sat on HttpURLConnection (up to 10 s connect + 10 s read,
     * and an interrupt does not break that) the destroyed fragment stayed reachable from
     * the pool thread's stack, with no way for cancelCheck() to break the chain.
     *
     * The task now only sees an AtomicReference, which cancelCheck() clears immediately.
     */
    private final AtomicReference<VersionCheckCallback> checkCallbackRef = new AtomicReference<>();
    private final AtomicReference<DownloadCallback> downloadCallbackRef = new AtomicReference<>();

    /** Open connections, closed on cancel so the pool thread is released. */
    private final AtomicReference<HttpURLConnection> checkConnectionRef = new AtomicReference<>();
    private final AtomicReference<HttpURLConnection> downloadConnectionRef = new AtomicReference<>();

    public interface VersionCheckCallback {
        void onUpdateAvailable(String latestVersion);
        void onUpToDate();
        void onError(String error);
    }

    public interface DownloadCallback {
        void onDownloadStarted(String fileName);
        void onDownloadProgress(int progress);
        void onInstallStarted();
        void onDownloadComplete();
        void onDownloadError(String error);
    }

    // =====================================================================================
    // VERSION CHECK
    // =====================================================================================

    public void checkForUpdate(final String currentVersion, VersionCheckCallback callback) {
        checkCallbackRef.set(callback);

        checkTask = new AsyncTask<Void, Void, String>() {
            private Exception exception;

            @Override
            protected void onProgress(Void[] progress) {
                //
            }

            @Override
            protected String doInBackground(Void... params) {
                HttpURLConnection connection = null;
                try {
                    URL url = new URL(GITHUB_RELEASES_URL);
                    connection = (HttpURLConnection) url.openConnection();
                    checkConnectionRef.set(connection);
                    connection.setInstanceFollowRedirects(false);
                    connection.setRequestMethod("GET");
                    connection.setRequestProperty("User-Agent", "Update-Checker/1.0");
                    connection.setConnectTimeout(10000);
                    connection.setReadTimeout(10000);

                    int responseCode = connection.getResponseCode();

                    // Handle redirect manually to ensure we get the final URL
                    if (responseCode == HttpURLConnection.HTTP_MOVED_PERM ||
                        responseCode == HttpURLConnection.HTTP_MOVED_TEMP) {
                        String location = connection.getHeaderField("Location");

                        // Check if the redirect location contains a valid tag
                        if (location == null || !location.contains("/tag/")) {
                            throw new IOException("Invalid redirect location");
                        }

                        // Extract version from redirect URL
                        String[] parts = location.split("/tag/v?");
                        if (parts.length < 2) {
                            throw new IOException("Invalid version tag format");
                        }
                        return parts[1].split("/")[0];
                    }

                    throw new IOException("Unexpected response code: " + responseCode);
                } catch (IOException e) {
                    exception = e;
                    return null;
                } finally {
                    // disconnect() used to run only on the redirect path; any other
                    // response left the connection sitting in the keep-alive pool.
                    checkConnectionRef.compareAndSet(connection, null);
                    if (connection != null) {
                        connection.disconnect();
                    }
                }
            }

            @Override
            protected void onPostExecute(String latestVersion) {
                VersionCheckCallback cb = checkCallbackRef.get();
                if (cb == null) {
                    return;
                }

                if (exception != null) {
                    cb.onError("Error checking version: " + exception.getMessage());
                    return;
                }

                if (latestVersion == null) {
                    cb.onError("Failed to get version information");
                    return;
                }

                try {
                    if (isNewerVersion(currentVersion, latestVersion)) {
                        cb.onUpdateAvailable(latestVersion);
                    } else {
                        cb.onUpToDate();
                    }
                } catch (NumberFormatException e) {
                    cb.onError("Invalid version format: " + latestVersion);
                }
            }

            @Override
            protected void onBackgroundError(Exception e) {
                VersionCheckCallback cb = checkCallbackRef.get();
                if (cb != null) {
                    cb.onError("Error checking version: " + e.getMessage());
                }
            }

            /**
             * Whether latest is offered: a newer version, or for a debug build also the same
             * one (a debug build may be replaced by its release). It used to count a debug
             * build's equal first number as newer, so a debug 1.3.0 was offered release 1.2.2.
             */
            private boolean isNewerVersion(String current, String latest) {
                int comparison = compareVersions(latest, current);
                return BuildConfig.DEBUG ? comparison >= 0 : comparison > 0;
            }
        }.execute();
    }

    public void cancelCheck() {
        // Order matters: drop the callback reference (and with it the Fragment) first,
        // then try to stop the task itself.
        checkCallbackRef.set(null);
        closeQuietly(checkConnectionRef.getAndSet(null));
        if (checkTask != null && !checkTask.isCancelled()) {
            checkTask.cancel(true);
        }
        checkTask = null;
    }

    // =====================================================================================
    // DOWNLOAD + INSTALL
    // =====================================================================================

    public void downloadAndInstallApk(final Context context, final String latestVersion,
                                      DownloadCallback callback) {
        // The task outlives the caller, so never hold on to an Activity context.
        final Context appContext = context.getApplicationContext();
        downloadCallbackRef.set(callback);

        downloadTask = new AsyncTask<Void, Integer, File>() {
            private Exception exception;
            private String downloadUrl;
            /** Why the downloaded file cannot be installed, found on the background thread. */
            private String invalid;
            /** The file's address for the installer, made on the background thread. */
            private Uri apkUri;

            @Override
            protected void onPreExecute() {
                downloadUrl = GITHUB_RELEASES_URL.replace("/releases/latest",
                        "/releases/download/v" + latestVersion + "/"
                                + updateFileName(latestVersion));
            }

            @Override
            protected File doInBackground(Void... params) {
                HttpURLConnection connection = null;
                InputStream input = null;
                FileOutputStream output = null;
                File outputFile = null;
                boolean complete = false;
                try {
                    URL url = new URL(downloadUrl);
                    connection = (HttpURLConnection) url.openConnection();
                    downloadConnectionRef.set(connection);
                    connection.setRequestMethod("GET");
                    connection.setRequestProperty("User-Agent", "Update-Checker/1.0");
                    connection.setConnectTimeout(10000);
                    connection.setReadTimeout(10000);
                    int lenghtOfFile = connection.getContentLength();

                    int responseCode = connection.getResponseCode();
                    if (responseCode != HttpURLConnection.HTTP_OK) {
                        throw new IOException("Server returned HTTP " + responseCode);
                    }

                    // This is a pool thread: the callback touches the UI, and the fragment may have
                    // been detached (callback cleared) in the meantime, so look it up on the main thread.
                    final String startedName = updateFileName(latestVersion);
                    new Handler(Looper.getMainLooper()).post(() -> {
                        DownloadCallback started = downloadCallbackRef.get();
                        if (started != null) {
                            started.onDownloadStarted(startedName);
                        }
                    });

                    input = connection.getInputStream();
                    outputFile = new File(appContext.getExternalFilesDir(null),
                            updateFileName(latestVersion));
                    output = new FileOutputStream(outputFile);

                    byte[] buffer = new byte[4096];
                    int bytesRead;
                    long total = 0;
                    int lastProgress = -1;
                    while ((bytesRead = input.read(buffer)) != -1) {
                        // The download loop never checked for cancellation, so the file
                        // kept streaming after the settings screen was closed.
                        if (isCancelled()) {
                            return null;
                        }
                        total += bytesRead;
                        if (lenghtOfFile > 0) {
                            int progress = (int) ((total * 100) / lenghtOfFile);
                            if (progress != lastProgress) {
                                publishProgress(progress);
                                lastProgress = progress;
                            }
                        }
                        output.write(buffer, 0, bytesRead);
                    }

                    // A dropped connection can end the stream early without an exception.
                    if (lenghtOfFile > 0 && total != lenghtOfFile) {
                        throw new IOException("Incomplete download: " + total + " of " + lenghtOfFile + " bytes");
                    }

                    // The file is checked and its address made here, not in onPostExecute(): both
                    // read the disk (StrictMode on the main thread). A file that fails is deleted
                    // in finally, as complete stays false.
                    String problem = UpdateApkCheck.problem(outputFile);
                    if (problem != null) {
                        invalid = problem;
                        return null;
                    }
                    try {
                        apkUri = FileProvider.getUriForFile(appContext,
                                appContext.getPackageName() + ".fileprovider", outputFile);
                    } catch (IllegalArgumentException e) {
                        invalid = "Installation failed: " + e.getMessage();
                        return null;
                    }

                    complete = true;
                    return outputFile;
                } catch (IOException e) {
                    exception = e;
                    return null;
                } finally {
                    closeQuietly(output);
                    closeQuietly(input);
                    // Never leave a partial APK behind (cancelled or failed download).
                    if (!complete) {
                        deleteQuietly(outputFile);
                    }
                    downloadConnectionRef.compareAndSet(connection, null);
                    if (connection != null) {
                        connection.disconnect();
                    }
                }
            }

            @Override
            protected void onProgress(Integer[] values) {
                DownloadCallback cb = downloadCallbackRef.get();
                if (cb != null && values != null && values.length > 0) {
                    cb.onDownloadProgress(values[0]);
                }
            }

            @Override
            protected void onPostExecute(File apkFile) {
                DownloadCallback cb = downloadCallbackRef.get();
                if (cb == null) {
                    return;
                }
                if (exception != null) {
                    cb.onDownloadError("Download failed: " + exception.getMessage());
                    return;
                }
                if (invalid != null) {
                    cb.onDownloadError(invalid);
                    return;
                }
                if (apkFile == null || apkUri == null) {
                    return;
                }

                installApk(appContext, apkFile, apkUri);
            }

            @Override
            protected void onBackgroundError(Exception e) {
                DownloadCallback cb = downloadCallbackRef.get();
                if (cb != null) {
                    cb.onDownloadError("Background error: " + e.getMessage());
                }
            }
        }.execute();
    }

    boolean isInstalling() {
        return installSubscriptions != null;
    }

    /**
     * Starts the installation of a file the download checked (UpdateApkCheck). Runs on the main
     * thread, as do the installer's listeners: the file is deleted through deleteLater().
     */
    private void installApk(Context context, File apkFile, Uri apkUri) {
        DownloadCallback cb = downloadCallbackRef.get();

        try {
            var packageInstaller = PackageInstaller.getInstance(context);
            var parameters = new InstallParameters.Builder(apkUri)
                    .setRequireUserAction(false)
                    .setConfirmation(Confirmation.IMMEDIATE)
                    .build();
            var session = packageInstaller.createSession(parameters);
            installSubscriptions = new DisposableSubscriptionContainer();
            if (cb != null) cb.onInstallStarted();
            Session.TerminalStateListener.bind(session, installSubscriptions)
                    .addOnCancelListener(sessionId -> {
                        deleteLater(apkFile);
                        finishInstall();
                    })
                    .addOnSuccessListener(sessionId -> {
                        Log.i(TAG, "Install success");
                        // Usually not reached: replacing the launcher package kills this process
                        // right after the commit. deleteInstalledUpdates() on the next start
                        // covers that case; this only helps when the process survives.
                        deleteLater(apkFile);
                        finishInstall();
                    })
                    .addOnFailureListener((sessionId, failure) -> {
                        // The file is not reused (every update is downloaded again).
                        deleteLater(apkFile);
                        cancelInstall();
                        DownloadCallback current = downloadCallbackRef.get();
                        if (current == null) {
                            return;
                        }
                        if (failure instanceof Failure.Exceptional f) {
                            current.onDownloadError("Installation failed: " + f.getException());
                        } else {
                            current.onDownloadError("Installation failed: " + failure.getMessage());
                        }
                    });
        } catch (Exception e) {
            cancelInstall();
            if (cb != null) cb.onDownloadError("Installation failed: " + e.getMessage());
            deleteLater(apkFile); // Clean up invalid file
        }
    }

    private void finishInstall() {
        cancelInstall();
        DownloadCallback callback = downloadCallbackRef.getAndSet(null);
        if (callback != null) callback.onDownloadComplete();
    }

    public void cancelDownload() {
        downloadCallbackRef.set(null);
        closeQuietly(downloadConnectionRef.getAndSet(null));
        if (downloadTask != null && !downloadTask.isCancelled()) {
            downloadTask.cancel(true);
        }
        downloadTask = null;
    }

    public void cancelInstall() {
        if (installSubscriptions != null) {
            installSubscriptions.dispose();
            installSubscriptions = null;
        }
    }

    /** One call to clean everything up, for onDestroyView(). */
    public void cancelAll() {
        cancelCheck();
        cancelDownload();
        cancelInstall();
    }

    // =====================================================================================
    // CLEANUP OF DOWNLOADED UPDATES
    // =====================================================================================

    /**
     * Deletes downloaded update APKs that are already installed, i.e. whose version (taken from
     * the file name "update<version>.apk") is not newer than the running version.
     *
     * Call once per process start, e.g. from LauncherApplication.onCreate() in the main process.
     * A successful update kills and restarts the launcher, so the next start is the reliable
     * moment to remove the file. Files of a newer version are kept: an install session that is
     * still pending (e.g. restored after the process died) may need them.
     * Runs on a background thread.
     */
    public static void deleteInstalledUpdates(Context context) {
        final Context appContext = context.getApplicationContext();
        final String currentVersion = BuildConfig.VERSION_NAME;
        new Thread(() -> {
            File dir = appContext.getExternalFilesDir(null);
            File[] files = dir != null ? dir.listFiles() : null;
            if (files == null) {
                return;
            }
            for (File file : files) {
                String name = file.getName();
                if (!file.isFile() || !name.endsWith(UPDATE_FILE_SUFFIX)) {
                    continue;
                }
                if (isLegacyUpdateFile(name)) {
                    Log.i(TAG, "Deleting update file of an earlier version " + name);
                    deleteQuietly(file);
                    continue;
                }
                if (!name.startsWith(UPDATE_FILE_PREFIX)) {
                    continue;
                }
                String fileVersion = name.substring(UPDATE_FILE_PREFIX.length(),
                        name.length() - UPDATE_FILE_SUFFIX.length());
                boolean installed;
                try {
                    installed = compareVersions(fileVersion, currentVersion) <= 0;
                } catch (NumberFormatException e) {
                    installed = true; // unparsable name - not useful for anything, remove it
                }
                if (installed) {
                    Log.i(TAG, "Deleting installed update file " + name);
                    deleteQuietly(file);
                }
            }
        }, "UpdateFileCleanup").start();
    }

    private static boolean isLegacyUpdateFile(String name) {
        for (String prefix : LEGACY_UPDATE_FILE_PREFIXES) {
            if (name.startsWith(prefix) && !prefix.equals(UPDATE_FILE_PREFIX)) return true;
        }
        return false;
    }

    /** Numeric comparison of dotted versions ("1.2.10" > "1.2.9"). Negative if a < b. */
    private static int compareVersions(String a, String b) {
        String[] pa = a.split("\\.");
        String[] pb = b.split("\\.");
        int max = Math.max(pa.length, pb.length);
        for (int i = 0; i < max; i++) {
            int na = i < pa.length ? Integer.parseInt(pa[i]) : 0;
            int nb = i < pb.length ? Integer.parseInt(pb[i]) : 0;
            if (na != nb) {
                return Integer.compare(na, nb);
            }
        }
        return 0;
    }

    /**
     * Deletes the file on a thread of its own, for the callers on the main thread: a delete
     * there is a disk write (StrictMode, which stays silent in release builds too).
     */
    private static void deleteLater(File file) {
        new Thread(() -> deleteQuietly(file), "UpdateFileDelete").start();
    }

    private static void deleteQuietly(File file) {
        if (file != null && file.exists() && !file.delete()) {
            Log.w(TAG, "Could not delete " + file);
        }
    }

    private static void closeQuietly(HttpURLConnection connection) {
        if (connection != null) {
            try {
                connection.disconnect();
            } catch (Throwable ignored) {
            }
        }
    }

    private static void closeQuietly(java.io.Closeable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (Throwable ignored) {
            }
        }
    }
}
