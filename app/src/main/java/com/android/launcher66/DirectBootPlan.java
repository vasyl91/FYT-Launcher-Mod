package com.android.launcher66;

/**
 * What the launcher does before the user has unlocked the device (direct boot), and when it finishes its start.
 *
 * <p>The rules:
 * <ul>
 *   <li>A launcher that is not direct boot aware is not started before the first unlock: the system shows its
 *       fallback home (a black window on the A55 after a restart, log of 2026-11-25). The launcher's
 *       activity is direct boot aware, so it is started at once, and while the user is locked it only shows
 *       the wallpaper (the theme's window background) and waits for the unlock.</li>
 *   <li>While locked nothing reads credential encrypted storage: no preference file, no database, no file of
 *       the app's files folder, and nothing is started that does (the services, the receivers, the model).
 *       Android refuses those reads with an exception ("not available until the user is unlocked"). Only
 *       the crash handler and the statics that need no storage are set up.</li>
 *   <li>The unlock ends the activity: the system starts the home the user chose (this launcher, fresh, or another
 *       one). Made again with recreate() it crashed on the A55 (2026-11-27: the kept window attached the views before
 *       the drag controller was there), and it kept this launcher in front where the user had chosen another home.</li>
 *   <li><b>The wallpaper-only home hands off first, the start is completed after it.</b> It ends once its window is
 *       shown again (the lock screen hid it) and has drawn a frame, and at the latest {@link #HAND_OFF_MAX_WAIT_MS}
 *       after the unlock ({@link #handOffNow}): ended before it drew, no window showed the wallpaper until the next
 *       home's first frame, a black second on the A55 (2026-12-18). The start is completed once, with the same
 *       steps an unlocked start takes at once, by the next home's onCreate (this launcher's), or by the application
 *       {@link #FULL_START_BACKSTOP_MS} after the unlock when none comes (another home is the user's). So the
 *       activity never ends with StrictMode on, which the full start turns on: its end and its pause made Android
 *       read files inside system_server for it, and StrictMode reported seven of those reads to the main thread
 *       (the A55, 2026-12-18; KNOWN_ISSUES KI-31). Without a wallpaper-only home the unlock completes the start at
 *       once, as before ({@link #completeAtUnlockBroadcast}).</li>
 *   <li>On a unit whose user is unlocked from the start (the FYT units are not encrypted) the path is the
 *       old one, step for step.</li>
 *   <li><b>No class reads storage when it loads</b> (no static field or static block opens a preference file, a
 *       database or a file), and the Launcher activity's field initializers read none either: they run before
 *       onCreate() and its check of the lock. A static read in Helpers did, and the round 28 build hung the A55 at
 *       boot (the owner, 2026-11-26): the activity could not be made, the home was started again and again.
 *       StorageAtClassLoadTest scans the sources for it; LockedStartViewTest makes the activity while the storage
 *       is locked.</li>
 *   <li>Until the owner confirms it on the A55 the activity is direct boot aware in debug builds only
 *       ({@code launcherDirectBoot} in build.gradle.kts); release builds start after the unlock as before.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class DirectBootPlan {

    /** How the process started. */
    enum Start { FULL, WALLPAPER_ONLY }

    /** How long the wallpaper-only home waits at the unlock for its window to be shown and drawn before it ends. */
    static final long HAND_OFF_MAX_WAIT_MS = 1500L;

    /**
     * When the application completes the start itself after an unlock that a wallpaper-only home hands off: the next
     * home's start has completed it long before, unless no home of this launcher comes.
     */
    static final long FULL_START_BACKSTOP_MS = HAND_OFF_MAX_WAIT_MS + 1500L;

    private DirectBootPlan() {
    }

    /** An unlocked user: the whole start. A locked one: the wallpaper only. */
    static Start atStart(boolean userUnlocked) {
        return userUnlocked ? Start.FULL : Start.WALLPAPER_ONLY;
    }

    /**
     * Whether an unlock completes the start now: the start was the wallpaper's only, and it has not been completed
     * already (the unlock is reported by the application's receiver and by the activity's; the first one wins).
     */
    static boolean completeOnUnlock(Start started, boolean alreadyCompleted) {
        return started == Start.WALLPAPER_ONLY && !alreadyCompleted;
    }

    /**
     * Whether the activity ends at the unlock: it was shown for the wallpaper only. It is not made again in place: the
     * system then starts the home the user chose, a fresh instance of this launcher when it is that one (made again with
     * recreate() it crashed on the A55, 2026-11-27, and it stayed in front where another home was the user's).
     */
    static boolean finishActivityOnUnlock(Start activityStartedAs) {
        return activityStartedAs == Start.WALLPAPER_ONLY;
    }

    /**
     * Whether the wallpaper-only home ends now, after the unlock: its window is shown and has drawn since, or it has
     * waited {@link #HAND_OFF_MAX_WAIT_MS} (a window that is not shown again, or does not draw, never holds it up).
     */
    static boolean handOffNow(boolean shown, boolean drawnSinceShown, long waitedMs) {
        return (shown && drawnSinceShown) || waitedMs >= HAND_OFF_MAX_WAIT_MS;
    }

    /**
     * Whether the application's unlock broadcast completes the start at once: only without a wallpaper-only home,
     * which hands off first so that it ends before the full start turns StrictMode on.
     */
    static boolean completeAtUnlockBroadcast(boolean wallpaperOnlyHomeThere) {
        return !wallpaperOnlyHomeThere;
    }
}
