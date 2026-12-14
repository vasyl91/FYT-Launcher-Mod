package com.android.launcher66;

/**
 * The rules of "Double tap to wake" ("Screen lock method"), free of android.* so that they can be tested on the JVM.
 * {@link DoubleTapWake} applies them.
 *
 * <p>The way to wake: Settings.Secure double_tap_to_wake, AOSP's own setting. With the screen off and locked the
 * launcher gets no touch at all, so only the system can wake it: the PowerManagerService of the FYT 7862 (Android 10)
 * and 7870 (Android 13) frameworks watches this key and tells the power HAL to wake on a double tap, when the
 * framework's config_supportDoubleTapWake is set (archive/decompiled, 2026-12-14). Waking does not unlock: a PIN or a
 * fingerprint is asked for as before. The frameworks' other ways were looked at and are not the launcher's to change:
 * a touch screen that wakes on every touch (touch.wake of its input device configuration), the FYT gestures the 7862
 * forwards to com.syu.ms while asleep, and wake_gesture_enabled (a sensor's wake gesture, not a double tap).
 *
 * <p>The rules:
 * <ul>
 *   <li>The default is on for a FYT unit and applied with no step of the user: the owner's exception to D-29
 *       (2026-12-14), for FYT units only. Anywhere else it is off, and only the user turns it on.</li>
 *   <li>How it is written, in this order (the owner): the launcher's own permission (the system's uid on a FYT unit,
 *       or WRITE_SECURE_SETTINGS granted for good with pm grant), root (the FYT VDHost daemon, or su), Shizuku.</li>
 *   <li>Only "1" is written. Turned off, the value from before the launcher is put back, and only while the setting is
 *       still the launcher's "1" (D-28). A value that someone else changed after the launcher is left alone, and the
 *       launcher's switch follows it; on a FYT unit it is written again (the owner's exception above).</li>
 *   <li>The row: greyed with a note where the framework does not wake on a double tap at all; off, with a tap that
 *       opens the page to grant the permission, where nothing can write the setting; with Shizuku installed and the
 *       permission not granted for good, a note that Shizuku may be stopped and a tap that opens that page, while the
 *       switch itself still switches.</li>
 * </ul>
 */
public final class DoubleTapWakePlan {

    /** How the setting can be written now, the first that works in the owner's order. */
    public enum Route { SYSTEM, ROOT, SHIZUKU, UNAVAILABLE }

    /** What a sync does to the setting. */
    public enum Action {
        /** It is as it should be, or it is not the launcher's. */
        NOTHING,
        /** Writes "1"; keeps the value from before when the launcher had not written it yet. */
        ENABLE,
        /** Puts back the value from before the launcher. */
        RESTORE,
        /** Someone else changed the launcher's value: the launcher forgets it wrote it. */
        FORGET,
        /** As FORGET while the switch is on: the switch goes off too, so that the launcher does not write it again. */
        DISOWN
    }

    /** How the settings row looks and what a tap on it does. */
    public enum Row {
        /** The framework does not wake on a double tap: greyed, off. */
        UNSUPPORTED,
        /** Nothing can write the setting: off; a tap opens the page to grant the permission. */
        NO_PERMISSION,
        /** Shizuku is installed and the permission is not granted for good: a tap opens that page, the switch switches. */
        GRANT_FOR_GOOD,
        /** An ordinary switch. */
        READY
    }

    public static final String ON = "1";

    private DoubleTapWakePlan() {
    }

    /** The switch's value until the user sets it: on for a FYT unit only. */
    public static boolean defaultOn(boolean fyt) {
        return fyt;
    }

    /**
     * @param granted the launcher holds WRITE_SECURE_SETTINGS (the system's uid, or granted for good)
     * @param root the FYT VDHost daemon is there, or a su binary
     * @param shizukuHost Shizuku's host is attached now
     */
    public static Route route(boolean granted, boolean root, boolean shizukuHost) {
        if (granted) return Route.SYSTEM;
        if (root) return Route.ROOT;
        if (shizukuHost) return Route.SHIZUKU;
        return Route.UNAVAILABLE;
    }

    /**
     * @param wanted the switch is on
     * @param written the launcher wrote "1" and has not put the value from before back yet
     * @param current the setting now, null when it is not set
     * @param writeAgain a value changed by someone else is written again (a FYT unit, {@link #defaultOn})
     */
    public static Action action(boolean wanted, boolean written, String current, boolean writeAgain) {
        boolean on = ON.equals(current);
        if (wanted) {
            if (on) return Action.NOTHING;
            if (!written || writeAgain) return Action.ENABLE;
            return Action.DISOWN;
        }
        if (!written) return Action.NOTHING;
        return on ? Action.RESTORE : Action.FORGET;
    }

    /**
     * @param supported the framework wakes on a double tap (config_supportDoubleTapWake)
     * @param granted the launcher holds WRITE_SECURE_SETTINGS
     * @param route {@link #route}
     * @param shizukuInstalled Shizuku is installed, running or not
     */
    public static Row row(boolean supported, boolean granted, Route route, boolean shizukuInstalled) {
        if (!supported) return Row.UNSUPPORTED;
        if (route == Route.UNAVAILABLE) return Row.NO_PERMISSION;
        if (shizukuInstalled && !granted) return Row.GRANT_FOR_GOOD;
        return Row.READY;
    }

    /** Whether the row's switch shows on: the user's choice, where it can take effect. */
    public static boolean shownOn(Row row, boolean wanted) {
        return wanted && (row == Row.READY || row == Row.GRANT_FOR_GOOD);
    }
}
