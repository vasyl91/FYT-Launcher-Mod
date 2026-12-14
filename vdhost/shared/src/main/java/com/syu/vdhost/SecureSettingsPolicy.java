package com.syu.vdhost;

import java.util.regex.Pattern;

/**
 * The two secure-settings jobs the host does for the launcher, free of android.* so that they can be
 * tested on the JVM. The host runs as the system, root or shell, so it writes this one key and grants
 * this one permission, and nothing else:
 *
 * <ul>
 *   <li>{@link #DOUBLE_TAP_TO_WAKE} in Settings.Secure: "1" on, "0" off, deleted for null. It is AOSP's
 *       own "double tap to wake": PowerManagerService watches it and tells the power HAL to wake the
 *       screen on a double tap while it is off (the frameworks of the FYT 7862 and 7870 do so, when the
 *       framework's config_supportDoubleTapWake is set). No other value is written;</li>
 *   <li>{@link #WRITE_SECURE_SETTINGS} for the caller's own package (pm grant): with it the launcher
 *       writes the key itself, also when the host is gone later (Shizuku stopped, a restart). The
 *       permission is a development one, which shell and root may grant to a package that asks for it
 *       in its manifest.</li>
 * </ul>
 *
 * The same commands are what the launcher runs through su when the host is too old to know the calls.
 */
public final class SecureSettingsPolicy {

    /** Settings.Secure.DOUBLE_TAP_TO_WAKE ("double_tap_to_wake"), the AOSP setting. */
    public static final String DOUBLE_TAP_TO_WAKE = "double_tap_to_wake";

    public static final String WRITE_SECURE_SETTINGS = "android.permission.WRITE_SECURE_SETTINGS";

    /** A package name: letters, digits, '_' and '.', which also keeps the su command line plain. */
    private static final Pattern PACKAGE = Pattern.compile("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+");

    private SecureSettingsPolicy() {
    }

    /**
     * The command that writes double_tap_to_wake.
     *
     * @param value "1", "0", or null to delete the key (the device's own default again)
     * @throws IllegalArgumentException for any other value
     */
    public static String[] doubleTapWakeCommand(String value) {
        if (value == null) {
            return new String[]{"/system/bin/settings", "delete", "secure", DOUBLE_TAP_TO_WAKE};
        }
        if (!"0".equals(value) && !"1".equals(value)) {
            throw new IllegalArgumentException("double_tap_to_wake is 0 or 1, not " + value);
        }
        return new String[]{"/system/bin/settings", "put", "secure", DOUBLE_TAP_TO_WAKE, value};
    }

    /**
     * The command that grants {@link #WRITE_SECURE_SETTINGS} to pkg. The host checks before that pkg is
     * the caller's own.
     *
     * @throws IllegalArgumentException when pkg is not a package name
     */
    public static String[] grantCommand(String pkg) {
        if (pkg == null || !PACKAGE.matcher(pkg).matches()) {
            throw new IllegalArgumentException("not a package name: " + pkg);
        }
        return new String[]{"/system/bin/pm", "grant", pkg, WRITE_SECURE_SETTINGS};
    }

    /** One of the commands above as a line for "su -c": its parts never hold a space or a quote. */
    public static String shellLine(String[] command) {
        return String.join(" ", command);
    }
}
