package com.android.launcher66;

import java.util.Locale;

/**
 * One line of the launcher's health for the log (round 32: the owner's launcher got slower after hours and a restart
 * cured it). The Launcher logs it every {@link #INTERVAL_MS} while it lives, so that the lines before a restart show
 * what grew: the heaps, the threads, the widget previews' cache, the bars' icon cache.
 *
 * <p>Rule: the numbers are counters the process already holds in memory (Runtime, Debug's native heap counter, the
 * caches' sizes). Nothing is read from a file or asked of another process, so the line may be made on the main
 * thread under StrictMode. Pure Java, so that it has a test.
 */
final class HealthLine {

    /** How often the line is logged. */
    static final long INTERVAL_MS = 30L * 60L * 1000L;

    private static final double MB = 1024.0 * 1024.0;

    private HealthLine() {
    }

    /**
     * @param uptimeMs how long the process has run
     * @param javaUsedBytes the Java heap in use
     * @param javaMaxBytes the largest the Java heap may grow
     * @param nativeBytes the native heap allocated
     * @param threads the threads of the process's main group
     * @param previewBytes the bytes in the widget previews' cache, -1 while there is none
     * @param barIcons the icons in the bars' cache
     */
    static String format(long uptimeMs, long javaUsedBytes, long javaMaxBytes, long nativeBytes, int threads,
                         long previewBytes, int barIcons) {
        return "Health: up " + duration(uptimeMs)
                + ", Java heap " + mb(javaUsedBytes) + "/" + mb(javaMaxBytes) + " MB"
                + ", native heap " + mb(nativeBytes) + " MB"
                + ", threads " + threads
                + ", widget previews " + (previewBytes < 0 ? "none" : mb(previewBytes) + " MB")
                + ", bar icons " + barIcons;
    }

    /** "2 h 05 min", or "12 min" under an hour. */
    static String duration(long ms) {
        long minutes = Math.max(0L, ms) / 60000L;
        long hours = minutes / 60L;
        return hours > 0 ? String.format(Locale.ROOT, "%d h %02d min", hours, minutes % 60L) : minutes + " min";
    }

    /** Megabytes with one decimal, the same in every locale. */
    static String mb(long bytes) {
        return String.format(Locale.ROOT, "%.1f", bytes / MB);
    }
}
