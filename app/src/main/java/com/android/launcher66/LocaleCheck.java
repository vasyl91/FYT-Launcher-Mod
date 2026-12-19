package com.android.launcher66;

import java.util.Objects;

/**
 * Whether the launcher's start finds the system's language changed since the last start, and so throws its icons and
 * their names away (Launcher.checkForLocaleChange, IconCache.flush), the disk cache of them included (AppIconDiskCache).
 *
 * <p>The rules:
 * <ul>
 *   <li>Only another language does: the apps' names follow it. The first start, with no language saved, does not: the
 *       disk cache checks the language of its names itself when it reads its file.</li>
 *   <li>Another mobile network (mcc, mnc) does not. After a boot the SIM card is often not ready when the launcher
 *       starts: mcc and mnc are 0 and change two seconds later, and each such start emptied the disk cache. The A55's
 *       reboot log of 2026-12-19 15:53 [V]: the change at 49.39 s, then every one of the 195 apps had its name and its
 *       icon read again from its APK (the workspace's icons 6.3 s, the app list's sort 6.9 s and its icons 11.3 s).
 *       The apps' icons and names do not follow the network.</li>
 * </ul>
 * Plain Java, so that it has a test.
 */
final class LocaleCheck {

    private LocaleCheck() {
    }

    /** Whether the icons and their names are thrown away: the language saved at the last start is not this one. */
    static boolean flushesIcons(String savedLocale, String locale) {
        return savedLocale != null && !Objects.equals(savedLocale, locale);
    }

    /** The log's words for what changed since the last start; empty for nothing. */
    static String describe(String savedLocale, String locale, int savedMcc, int mcc, int savedMnc, int mnc) {
        StringBuilder text = new StringBuilder();
        if (!Objects.equals(savedLocale, locale)) {
            text.append("language ").append(savedLocale).append(" -> ").append(locale);
        }
        if (savedMcc != mcc || savedMnc != mnc) {
            if (text.length() > 0) {
                text.append(", ");
            }
            text.append("network ").append(savedMcc).append('/').append(savedMnc).append(" -> ").append(mcc)
                    .append('/').append(mnc);
        }
        return text.toString();
    }
}
