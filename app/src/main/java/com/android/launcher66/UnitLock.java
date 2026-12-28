package com.android.launcher66;

import android.os.Bundle;
import android.os.Process;
import android.util.Log;

import com.syu.ipc.data.FinalMain;
import com.syu.module.main.DataMain;

/**
 * "Lock without sleep" of the FYT 7862: the lock screen comes up and the screen goes black, while Android stays awake.
 *
 * <p>Why it exists (read in archive/decompiled/7862, 2026-12-28; not tried on a unit): both of Android's ways to lock put the
 * device to sleep first, and the unit's framework (LsecPower.sleep) then turns GPS and Bluetooth off and switches USB over.
 * From that sleep the power button wakes it; whether a touch does is not known. The unit's own black screen is no sleep, and
 * the first touch ends it ({@link ScreenOffPlan}).
 *
 * <p>The rules:
 * <ul>
 *   <li>Only on the FYT 7862 and only as the system's uid: WindowManagerService.lockNow asks for DEVICE_POWER, which no
 *       other app gets. Without the lock screen this would be "Turn off screen" and no lock, so it is not offered then.</li>
 *   <li>The lock screen is asked for first, so that the touch that turns the screen on meets it.</li>
 *   <li>The user's own setting decides whether there is a lock screen: with "None" the screen only goes black.</li>
 *   <li>The screen is told to go black (1) and not to change over (2), so that a lock never turns it on.</li>
 *   <li>Without com.syu.ms the lock screen comes up and the screen stays on: the launcher's own black window would lie
 *       under the lock screen.</li>
 * </ul>
 */
public final class UnitLock {

    private static final String TAG = "UnitLock";

    private UnitLock() {
    }

    public static boolean available() {
        return available(DeviceIdentity.chipset(), Process.myUid() == Process.SYSTEM_UID);
    }

    static boolean available(FytPlatform.Chipset chipset, boolean systemUid) {
        return chipset == FytPlatform.Chipset.FYT_7862 && systemUid;
    }

    /** Main thread: the call only posts the lock in the system's process, and the command goes from a thread of its own. */
    static void lock() {
        boolean shown = showLockScreen();
        boolean black = DataMain.PROXY.getRemoteModule() != null;
        if (black) DataMain.PROXY.cmdAsync(FinalMain.C_BLACKSCREEN, new int[] {1}, null, null);
        Log.i(TAG, "Lock without sleep: lock screen " + (shown ? "asked for" : "refused")
                + ", black screen " + (black ? "asked for" : "not there, no com.syu.ms"));
    }

    /** IWindowManager.lockNow, by name as it is no public API. Its failure leaves the black screen, and the log says so. */
    private static boolean showLockScreen() {
        try {
            Object windows = Class.forName("android.view.WindowManagerGlobal")
                    .getMethod("getWindowManagerService").invoke(null);
            Class.forName("android.view.IWindowManager").getMethod("lockNow", Bundle.class).invoke(windows, (Object) null);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w(TAG, "The lock screen cannot be shown", e);
            return false;
        }
    }
}
