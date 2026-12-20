package com.android.launcher66;

import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.UserManager;

/**
 * The test application of a process that starts before the user's first unlock: its onCreate() takes the locked
 * start (DirectBootPlan) and waits for the unlock broadcast, as on the A55 after a restart. The storage itself is not
 * locked here (LockedTestApplication does that); this is for the order of the start's steps at the unlock.
 */
public class LockedAtStartTestApplication extends TestLauncherApplication {

    @Override
    protected void attachBaseContext(Context base) {
        shadowOf((UserManager) base.getSystemService(Context.USER_SERVICE)).setUserUnlocked(false);
        super.attachBaseContext(base);
    }

    int widgetPreferencesRequested;
    int bootPreferencesRequested;

    @Override
    public SharedPreferences getSharedPreferences(String name, int mode) {
        if (WidgetFit.PREFS.equals(name)) widgetPreferencesRequested++;
        if (ColdStart.BOOT_STATE_PREFS.equals(name)) bootPreferencesRequested++;
        return super.getSharedPreferences(name, mode);
    }
}
