package com.android.launcher66;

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
        super.onCreate();
    }

    @Override
    public void onTerminate() {
        // LauncherAppState was never made in a test
    }
}
