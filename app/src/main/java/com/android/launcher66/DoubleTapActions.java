package com.android.launcher66;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.StateAccessibilityService;
import com.syu.ipc.data.FinalMain;
import com.syu.module.main.DataMain;

/**
 * "Screen lock" and "Turn off screen", the two actions the double tap had before every gesture could have one
 * ({@link GestureActions}). Locking uses the selected accessibility service or device administrator, or on the FYT 7862
 * the lock without a sleep ({@link UnitLock}), and must be allowed ({@link #lockAllowed}). Turning off follows
 * {@link ScreenOffPlan}. Main thread.
 */
public final class DoubleTapActions {

    private static final String TAG = "DoubleTapActions";

    /** The values of the old "Double-tap action", read while the double tap has no choice of its own (GestureSettings). */
    public static final String NONE = "none";
    public static final String LOCK = "lock";
    public static final String SCREEN_OFF = "screen_off";

    private static final String LOCK_METHOD = "screen_lock_method";
    /** The lock without a sleep of the FYT 7862 as {@link #LOCK_METHOD}, next to "accessibility" and "admin". */
    public static final String UNIT_LOCK = "without_sleep";

    private DoubleTapActions() {
    }

    /**
     * "Allow screen lock" ("Screen lock method"). Off by default: a unit without physical buttons, as many FYT units are,
     * may not turn its screen on again after a lock. An install that locked with a double tap before the switch existed
     * keeps it: while the switch was never set it counts as on as long as that old setting is the double tap's.
     */
    public static boolean lockAllowed(SharedPreferences prefs) {
        return prefs.getBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, !prefs.contains(Keys.GESTURE_DOUBLE_TAP)
                && LOCK.equals(prefs.getString(Keys.DOUBLE_TAP_ACTION, NONE)));
    }

    /** Whether the lock without a sleep is the choice, and this unit has it: a restored choice may come from another one. */
    public static boolean unitLock(SharedPreferences prefs) {
        return UNIT_LOCK.equals(prefs.getString(LOCK_METHOD, null)) && UnitLock.available();
    }

    /** What "Screen lock method" shows and a gesture does: {@link #UNIT_LOCK}, "accessibility" or "admin". */
    public static String chosenLock(SharedPreferences prefs) {
        return unitLock(prefs) ? UNIT_LOCK : lockMethod(prefs);
    }

    /**
     * Locking is about to be allowed. Where the lock without a sleep is there and no method was ever chosen, it becomes the
     * choice; an earlier choice stays. An install that already locks is not asked here and keeps its way.
     *
     * @return whether that lock is the choice now, which needs no warning
     */
    public static boolean unitLockFirst(SharedPreferences prefs) {
        if (UnitLock.available() && !prefs.contains(LOCK_METHOD)) {
            prefs.edit().putString(LOCK_METHOD, UNIT_LOCK).apply();
        }
        return unitLock(prefs);
    }

    /** The lock that puts the device to sleep. A restored choice must still be usable on the current Android version. */
    public static String lockMethod(SharedPreferences prefs) {
        return lockAvailable() && !"admin".equals(prefs.getString("screen_lock_method", "accessibility"))
                ? "accessibility" : "admin";
    }

    /**
     * Whether a gesture locks the screen through a service that is off. The permission flow asks soon after a start, so the
     * switch comes before the choices: while locking is not allowed, as by default, none is looked at. The lock without a
     * sleep needs no service (the owner opened this path for that one condition, 2026-12-28).
     */
    static boolean needsAccessibility(SharedPreferences prefs) {
        return lockAvailable() && !"admin".equals(lockMethod(prefs)) && !StateAccessibilityService.isRunning()
                && lockAllowed(prefs) && GestureSettings.locks(prefs) && !unitLock(prefs);
    }

    /** "Lock screen" was chosen in the settings: the permission flow asks for the service at the next return to the home screen. */
    public static void lockChosen() {
        LauncherPermissionFlow.armAccessibilityStep();
    }

    /** Whether the locking action exists on this Android (the global action is from Android 9). */
    public static boolean lockAvailable() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P;
    }

    public static boolean adminAvailable(Context context) {
        return context.getPackageManager().hasSystemFeature(
                android.content.pm.PackageManager.FEATURE_DEVICE_ADMIN);
    }

    /** Whether this is an FYT 7862, whose screen goes off and on in ways of its own (ScreenOffPlan, LayoutSettings). */
    public static boolean onFyt7862() {
        return DeviceIdentity.chipset() == FytPlatform.Chipset.FYT_7862;
    }

    /** What turns the screen on after "Turn off screen", for the toast that comes with the choice. */
    public static int screenOffHint() {
        return ScreenOffPlan.endsWithATouch(onFyt7862(), DataMain.PROXY.getRemoteModule() != null)
                ? R.string.gesture_screen_off_touch_hint : R.string.gesture_screen_off_hint;
    }

    static void lock(Launcher launcher) {
        if (unitLock(HomePrefs.of(launcher))) {
            UnitLock.lock();
            return;
        }
        if ("admin".equals(lockMethod(HomePrefs.of(launcher)))) {
            android.app.admin.DevicePolicyManager policy = launcher.getSystemService(android.app.admin.DevicePolicyManager.class);
            try {
                if (policy != null && policy.isAdminActive(new android.content.ComponentName(launcher,LauncherAdmin.class))) {
                    policy.lockNow();
                    return;
                }
            } catch (SecurityException ignored) {}
            PopupOperations.unavailable(launcher);
            return;
        }
        if (lockAvailable() && StateAccessibilityService.perform(
                AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)) {
            Log.i(TAG, "The screen locked through the accessibility service");
            return;
        }
        Log.w(TAG, "Cannot lock the screen (accessibility service "
                + (StateAccessibilityService.isRunning() ? "refused" : "off") + ")");
        Toast.makeText(launcher, R.string.gesture_needs_accessibility, Toast.LENGTH_LONG).show();
        armIfOff();
    }

    private static void armIfOff() {
        if (!StateAccessibilityService.isRunning()) {
            LauncherPermissionFlow.armAccessibilityStep();
        }
    }

    static void screenOff(Launcher launcher) {
        boolean fyt = LauncherApplication.isFytDevice();
        boolean mainModule = fyt && DataMain.PROXY.getRemoteModule() != null;
        ScreenOffPlan.Route route = ScreenOffPlan.route(fyt, mainModule,
                Settings.canDrawOverlays(launcher));
        switch (route) {
            case SYSTEM_COMMAND:
                // The stock tile's own command; the system turns the screen back on (ScreenOffPlan). Asynchronous: a call
                // into another process, not for the main thread
                DataMain.PROXY.cmdAsync(FinalMain.C_BLACKSCREEN, new int[] {2}, null, null);
                Log.i(TAG, "Black screen through com.syu.ms");
                break;
            case OVERLAY:
                ScreenOffOverlay.show(launcher);
                break;
            default:
                // The permission flow asks for it at the next return to the home screen (and says so if it is declined)
                Log.w(TAG, "No permission to draw over other apps, the screen stays on");
                LauncherPermissionFlow.armOverlayStep();
                break;
        }
    }
}
