package com.android.launcher66;

import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Why the disk cache of the apps' icons (AppIconDiskCache) missed, and why it was written, for one line in the log per
 * load of the app list. After every A55 start about 20 entries were saved again, and nothing said why (December 2026):
 * an icon that is a miss is rendered again and saved again. Each app counts once per reason, with the first few named.
 *
 * <p>Plain Java; the cache's lock guards it.
 */
final class IconCacheNotes {

    /** What happened to an app's entry. */
    enum Reason {
        /** Asked for, not in the file. */
        NO_ENTRY("no entry"),
        /** In the file, for another install of the app (another update time, version or path). */
        OTHER_INSTALL("other install"),
        /** In the file at another icon size. */
        OTHER_SIZE("other size"),
        /** In the file for its name or install time only, without an icon. */
        NO_ICON("no icon"),
        /** In the file, but its picture could not be read back. */
        UNREADABLE("unreadable"),
        /** Written: a new name. */
        NEW_TITLE("new title"),
        /** Written: a new picture. */
        NEW_ICON("new icon"),
        /** Written: the picture's legacy flag changed. */
        NEW_LEGACY("new legacy flag"),
        /** Written: another first install time. */
        NEW_INSTALL_TIME("new install time");

        final String text;

        Reason(String text) {
            this.text = text;
        }
    }

    /** How many apps are named per reason. */
    static final int NAMED = 5;

    private final Map<Reason, Set<String>> apps = new EnumMap<>(Reason.class);
    private int decodes;
    private long decodeNanos;

    /** Time callers spent decoding a PNG themselves, excluding the unlock worker. */
    void onDemandDecode(long nanos) {
        decodes++;
        decodeNanos += nanos;
    }

    void note(Reason reason, String app) {
        apps.computeIfAbsent(reason, r -> new LinkedHashSet<>()).add(app);
    }

    /**
     * The notes since the last report, as {@code "no entry 3 (a/.A, b/.B, c/.C), new icon 1 (d/.D)"}, and starts over;
     * empty when there were none.
     */
    String takeReport() {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<Reason, Set<String>> entry : apps.entrySet()) {
            if (text.length() > 0) {
                text.append(", ");
            }
            Set<String> named = entry.getValue();
            text.append(entry.getKey().text).append(' ').append(named.size()).append(" (");
            Iterator<String> it = named.iterator();
            for (int i = 0; i < NAMED && it.hasNext(); i++) {
                if (i > 0) {
                    text.append(", ");
                }
                text.append(it.next());
            }
            if (named.size() > NAMED) {
                text.append(", ...");
            }
            text.append(')');
        }
        apps.clear();
        if (decodes > 0) {
            if (text.length() > 0) text.append(", ");
            text.append("on-demand PNGs ").append(decodes)
                    .append(" in ").append(decodeNanos / 1_000_000L).append(" ms");
            decodes = 0;
            decodeNanos = 0;
        }
        return text.toString();
    }
}
