package com.android.launcher66.settings;

import java.util.ArrayList;
import java.util.List;

/**
 * The launcher's own log to the end of a capture whose full part was cut. In the owner's A55 boot logs (December 2026)
 * the "-b all" stream through the VD host was 44-52 s behind when the capture ended (D-84: the end comes on time,
 * DrainPlan), so the launcher's own lines after the host's arrival were never written, and with them the start of the
 * PiP panes. After such a cut a one-off {@code logcat -d} run as the app reads its own lines from the last line the
 * full part wrote to the end of the capture. Run as the app, logcat gives only the app's own lines: no host is needed.
 *
 * <p>The rules: at most {@link #MAX_LINES} lines and {@link #MAX_MS} ms, on the capture's own thread; lines after the
 * end of the capture are left out. Plain Java.
 */
final class OwnLogTail {

    /** The most lines the tail writes. */
    static final int MAX_LINES = 20_000;
    /** The longest the tail may take, ms; logcat -d returns at once on a healthy device. */
    static final long MAX_MS = 5_000L;

    private OwnLogTail() {
    }

    /**
     * The command: the given buffer of this process, dumped and ended.
     *
     * @param since the time of the first line in logcat's "MM-dd HH:mm:ss.SSS" form, or null for all that logd holds
     */
    static List<String> command(String buffer, int pid, String since) {
        List<String> cmd = new ArrayList<>();
        cmd.add("logcat");
        cmd.add("-d");
        cmd.add("-b");
        cmd.add(buffer);
        cmd.add("-v");
        cmd.add("threadtime");
        cmd.add("--pid=" + pid);
        if (since != null) {
            // No shell involved, so the space inside the timestamp needs no quoting.
            cmd.add("-T");
            cmd.add(since);
        }
        return cmd;
    }

    /** The line before the tail. */
    static String header(String since) {
        return "===== the launcher's own log (--pid) "
                + (since != null ? "from " + since : "from what logd still holds")
                + " to the end of the capture: the full part above was cut =====";
    }

    /** The line after the tail. */
    static String footer(long lines, boolean cut, String error) {
        if (error != null) {
            return "===== the launcher's own log could not be read (" + error + "), lines=" + lines + " =====";
        }
        return "===== end of the launcher's own log, lines=" + lines
                + (cut ? " (cut at " + MAX_LINES + " lines or " + MAX_MS / 1000L + " s)" : "") + " =====";
    }
}
