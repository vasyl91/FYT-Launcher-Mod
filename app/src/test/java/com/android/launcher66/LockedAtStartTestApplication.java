package com.android.launcher66;

import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.UserManager;

/**
 * The test application of a process that starts before the user's first unlock: its onCreate() takes the locked
 * start (DirectBootPlan) and waits for the unlock broadcast, as on the A55 after a restart. The storage itself is not
 * locked here (LockedTestApplication does that); this is for the order of the start's steps at the unlock.
 */
public class LockedAtStartTestApplication extends TestLauncherApplication {

    @Override
    public void onCreate() {
        shadowOf((UserManager) getSystemService(Context.USER_SERVICE)).setUserUnlocked(false);
        super.onCreate();
    }
}
