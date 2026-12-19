package com.android.launcher66.settings;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The line that says which build wrote a log: its version, the git commit it was built from, the
 * variant, when the APK was installed and the folder Android installed it in.
 *
 * <p>Why the last two: on 2026-12-19 three logs taken hours apart, the owner sure each time that a
 * newer APK was in place, all came from the same install (the same random folder under
 * /data/app). Android gives every install, also of the same APK, a new random folder and a new
 * install time, so this line tells at once whether an install did replace the app, and the
 * commit tells which code it runs.
 *
 * <p>Plain Java, without android.*: the caller reads the package's details (a binder call, so off
 * the main thread) and passes them in.
 */
public final class BuildIdentity {

    /** What a build made without git (a source archive, no git on the machine) reports. */
    public static final String UNKNOWN = "unknown";

    private BuildIdentity() {
    }

    /**
     * The header line, e.g. {@code ===== app=1.2.1, commit=72093718, standardDebug, installed
     * 2026-12-19 17:20:05 in ~~Lzzh.../com.android.launcher66-ffOI... =====}.
     *
     * @param installedWallMs the package's last update time (wall clock), or 0 when unknown
     * @param apkPath         the installed base.apk, or null when unknown
     */
    public static String line(String versionName, String commit, String flavor, String buildType,
                              long installedWallMs, String apkPath, Locale locale) {
        StringBuilder sb = new StringBuilder("===== app=")
                .append(orUnknown(versionName))
                .append(", commit=").append(orUnknown(commit))
                .append(", ").append(variant(flavor, buildType));
        if (installedWallMs > 0) {
            sb.append(", installed ")
                    .append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", locale).format(new Date(installedWallMs)));
        }
        String folder = installFolder(apkPath);
        if (folder != null) {
            sb.append(" in ").append(folder);
        }
        return sb.append(" =====").toString();
    }

    /** "standard" and "debug" give "standardDebug", as Gradle names the variant. */
    static String variant(String flavor, String buildType) {
        String f = flavor == null ? "" : flavor;
        String b = buildType == null ? "" : buildType;
        if (f.isEmpty()) return b.isEmpty() ? UNKNOWN : b;
        if (b.isEmpty()) return f;
        return f + Character.toUpperCase(b.charAt(0)) + b.substring(1);
    }

    /**
     * The part of the APK's path that changes with every install: what lies between /data/app/
     * and /base.apk (on Android 11+ two random folders, before that one folder with a suffix).
     * A system app in /system or /oem keeps its path; then the path's folder is given as it is.
     */
    static String installFolder(String apkPath) {
        if (apkPath == null || apkPath.isEmpty()) return null;
        String path = apkPath;
        int slash = path.lastIndexOf('/');
        if (slash > 0) path = path.substring(0, slash);   // without base.apk
        String dataApp = "/data/app/";
        if (path.startsWith(dataApp) && path.length() > dataApp.length()) {
            return path.substring(dataApp.length());
        }
        return path;
    }

    private static String orUnknown(String s) {
        return s == null || s.isEmpty() ? UNKNOWN : s;
    }
}
