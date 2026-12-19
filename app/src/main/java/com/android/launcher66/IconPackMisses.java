package com.android.launcher66;

import java.util.HashSet;
import java.util.Set;

/**
 * Why an icon shows its app's own picture although an icon pack is chosen: one log line per app and pack, so that a
 * log answers it. Until 2026-12-19 every such case was silent (IconThemes caught and dropped the errors), and the
 * owner's Camera and Google Drive kept their own icons under Arcticons, even after the launcher started again, with
 * nothing in the log to say why. Rules:
 * <ul>
 *   <li>A line is written the first time a pack and an activity (or a home screen item) miss in this process, at
 *       most {@link #MAX_LINES} lines, so a large app list cannot flood the log.</li>
 *   <li>Each line names the pack, the activity and the {@link Reason}: the reason decides the fix (the pack, the
 *       item, or the launcher).</li>
 *   <li>Only the log: the icon shown does not change.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class IconPackMisses {

    /** The most lines one process writes. */
    static final int MAX_LINES = 64;

    /** Why the pack's picture is not shown. */
    enum Reason {
        /** The pack's appfilter names neither the activity, nor its short form, nor its package. */
        NOT_IN_FILTER,
        /** The appfilter names a drawable the pack does not have. */
        NO_DRAWABLE,
        /** Reading or styling the pack's drawable threw. */
        FAILED,
        /** A home screen item that opens no activity of an app (no component), so no pack can map it. */
        NO_COMPONENT,
        /** The user chose the item's picture in "Edit shortcut" (the original icon or a picture of their own). */
        CHOSEN_BY_USER
    }

    private final Set<String> mSeen = new HashSet<>();

    /** Whether this miss is logged now: the first time for this pack and this activity or item, within the limit. */
    synchronized boolean first(String pack, String what) {
        if (mSeen.size() >= MAX_LINES) {
            return false;
        }
        return mSeen.add(pack + "|" + what);
    }

    /** The log line: the pack, the activity or item, the reason and its detail (a drawable's name, an error). */
    static String message(String pack, String what, Reason reason, String detail) {
        String why = switch (reason) {
            case NOT_IN_FILTER -> "its appfilter does not name it, nor its package"
                    + (detail == null ? "" : " (" + detail + ")");
            case NO_DRAWABLE -> "its appfilter names the drawable \"" + detail + "\", which the pack does not have";
            case FAILED -> "reading or styling its picture failed: " + detail;
            case NO_COMPONENT -> "the item opens no app's activity (" + detail + ")";
            case CHOSEN_BY_USER -> "the picture was chosen in Edit shortcut (" + detail + ")";
        };
        return "pack " + pack + " gives no icon for " + what + ": " + why + "; the app's own icon is shown";
    }
}
