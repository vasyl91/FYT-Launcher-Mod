package com.android.launcher66;

/**
 * When LeakCanary, in debug builds, installs itself. Rules:
 * <ul>
 *   <li><b>Never from its own content provider.</b> When the process started before the user's first unlock
 *       (direct boot, D-99), Android installs every provider that is not direct boot aware on the main thread after
 *       the unlock, one by one. LeakCanary's install calls into system_server there: it registers a receiver and,
 *       for its dynamic shortcut, asks ShortcutService, which is loading every app's shortcuts at that moment. In the
 *       A55's three reboot logs of 2026-12-18 the main thread stood 11 to 14 s after the unlock, and each stall ended
 *       exactly where LeakCanary's install went on (KI-74). The debug build's {@code res/values/bools.xml} turns that
 *       provider and the shortcut off.</li>
 *   <li><b>Never before the user's unlock.</b> LeakCanary reads its preferences, which are in credential encrypted
 *       storage. The full start posts the install, and the full start runs only for an unlocked user.</li>
 *   <li><b>Not on the way to the home screen's first frame.</b> {@link #AFTER_START_MS} after the full start;
 *       {@link #AFTER_BOOT_MS} after it at a device restart, when system_server is busiest.</li>
 * </ul>
 * Activities and objects that are gone before the install are not watched; for a debug tool that is the price.
 */
final class LeakCanaryPlan {

    /** After an ordinary start (an update, a crash, a stop by the system). */
    static final long AFTER_START_MS = 3_000L;
    /** Give the first frame and the widget refresh time to run. At the old 20 s delay the
     * install held up that refresh on the A55 while it waited for a new handler thread. */
    static final long AFTER_BOOT_MS = WidgetBootRefresh.DELAY_MS + 10_000L;

    private LeakCanaryPlan() {
    }

    /** How long after the full start LeakCanary installs itself. */
    static long installDelayMs(boolean startedAtBoot) {
        return startedAtBoot ? AFTER_BOOT_MS : AFTER_START_MS;
    }
}
