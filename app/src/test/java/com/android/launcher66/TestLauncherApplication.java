package com.android.launcher66;

import android.database.sqlite.SQLiteOpenHelper;

import org.robolectric.util.ReflectionHelpers;

import java.lang.ref.WeakReference;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/**
 * The launcher's application for the tests of views that need it (SettingsActivity reads it). Robolectric ends
 * every test with onTerminate(), which in the app asks for LauncherAppState; the tests never set that up, so
 * here it is not asked for.
 */
public class TestLauncherApplication extends LauncherApplication {

    @Override
    public void onCreate() {
        // Robolectric tears the Android process down after every method. A real logcat
        // capture can outlive it and unregister its clock receiver in the next test.
        androidx.preference.PreferenceManager.getDefaultSharedPreferences(this).edit()
                .putBoolean(com.android.launcher66.settings.Keys.LOGCAT_SERVICE, false).apply();
        // As of a new process: its pictures and its preferences are those of the test before
        ReflectionHelpers.setStaticField(DrawerIcons.class, "sInstance", null);
        ReflectionHelpers.setStaticField(DrawerIcons.class, "sStartOver", false);
        IconSetTest.forget();
        super.onCreate();
    }

    private Thread workspaceReader;

    @Override
    Thread startWorkspacePreload() {
        return workspaceReader = super.startWorkspacePreload();
    }

    @Override
    public void onTerminate() {
        // A short test can finish before the reader has even registered its provider.
        // Wait only in the test process and before looking up the helper to close.
        if (workspaceReader != null) {
            try {
                workspaceReader.join(10_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
            if (workspaceReader.isAlive()) throw new AssertionError("StartupScreens still running");
        }
        // Android keeps the provider for the lifetime of the process. Close its database
        // before Robolectric discards it and a finalizer reports a leak in another test.
        WeakReference<LauncherProvider> reference =
                ReflectionHelpers.getStaticField(LauncherAppState.class, "sLauncherProvider");
        LauncherProvider provider = reference == null ? null : reference.get();
        if (provider == null) return;
        SQLiteOpenHelper db = ReflectionHelpers.getField(provider, "mOpenHelper");
        // Test loopers can already be paused at teardown.
        FutureTask<Void> close = new FutureTask<>(db::close, null);
        new Thread(close, "CloseTestWorkspace").start();
        try {
            close.get(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
            throw new AssertionError("Closing the test workspace database", e);
        }
    }
}
