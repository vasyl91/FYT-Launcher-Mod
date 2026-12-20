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
 *   <li><b>When the home the user chose is this launcher and the wallpaper-only home is on the screen, the next home
 *       replaces it in place</b> ({@link #replaceInPlace}): it is started with the task cleared, and the system keeps
 *       the wallpaper-only window until the new home has drawn its first frame. Ended with finish(), its window went at
 *       once, no window showed the wallpaper, and the screen was black for the 1.5 s until the next home drew (the A55,
 *       2026-12-19 21:18 and 21:20, after the SIM card's PIN). Another home, or a window that is not shown: it ends
 *       as before. No home of this launcher made {@link #REPLACE_MAX_WAIT_MS} after the request, or the request come
 *       to the wallpaper-only home itself: it ends then, as before.</li>
 *   <li><b>The wallpaper-only home hands off first, the start is completed after it.</b> It ends once its window is
 *       shown again (the lock screen hid it), has drawn a frame and the lock screen has gone for good (the next
 *       rule; {@link #handOffNow}): ended before it drew, no
 *       window showed the wallpaper until the next home's first frame, a black second on the A55 (2026-12-18).
 *       <b>No deadline ends it while its window is not shown</b>: the lock screen leaves when the system is done with
 *       it, not when the launcher expects it. A 1.5 s deadline after the unlock ended the home 4 ms after the system
 *       had shown it again, before it drew, and the screen was black for 2.5 s until the next home drew (the A55,
 *       2026-12-19 15:53). Shown, it waits for its frame at most {@link #HAND_OFF_MAX_WAIT_MS}. Not shown, it waits
 *       for the lock screen: that one is gone once the system says the user is present (ACTION_USER_PRESENT), and a
 *       window still not shown {@link #HAND_OFF_PRESENT_NOT_SHOWN_MS} after that means the user unlocked into another
 *       app; it ends then. Without that word it ends {@link #HAND_OFF_NOT_SHOWN_MAX_WAIT_MS} after the unlock at the
 *       latest. The start is completed once, with the same
 *       steps an unlocked start takes at once, by the next home's onCreate (this launcher's), by the wallpaper-only
 *       home's end once it has handed off ({@link #completeAtHomesEnd}), or by the application
 *       {@link #FULL_START_BACKSTOP_MS} after the unlock when neither comes. So the
 *       activity never ends with StrictMode on, which the full start turns on: its end and its pause made Android
 *       read files inside system_server for it, and StrictMode reported seven of those reads to the main thread
 *       (the A55, 2026-12-18; KNOWN_ISSUES KI-31). Without a wallpaper-only home the unlock completes the start at
 *       once, as before ({@link #completeAtUnlockBroadcast}).</li>
 *   <li><b>Shown and drawn, it hands off only once the lock screen has gone</b> ({@link LockScreen}): the system
 *       shows the window while the lock screen leaves, and the lock screen can come back before it has gone. After
 *       the SIM card's PIN, Samsung's lock screen went away, came back for 0.2 to 0.3 s when the card reported it was
 *       ready, and then went for good (the A55, 2026-12-20 01:46 and 01:41: 0.1 s and 0.9 s after it had started to
 *       go). Its return paused every activity and hid the screen's tasks until the top activity drew again; when the
 *       hand-off had made the next home the top one, the screen was black for 1.2 to 1.5 s until that home drew. The
 *       wallpaper-only home, still the top one, draws again at once. So it waits while the system says the lock screen
 *       is there (KeyguardManager.isKeyguardLocked(), checked every {@link #LOCK_SCREEN_CHECK_MS}), and once it is
 *       seen gone, it checks once more after what the system has already sent the window (a hide comes before it): the
 *       window shown, drawn and the lock screen gone at both checks, it hands off. A lock screen that stays
 *       {@link #HAND_OFF_LOCK_SCREEN_MAX_WAIT_MS} after the window was shown never holds it up.</li>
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

    /**
     * How long the wallpaper-only home, its window shown after the unlock, waits for that window to draw before it
     * ends: counted from when it was shown, or from the unlock when it was shown already.
     */
    static final long HAND_OFF_MAX_WAIT_MS = 1500L;

    /**
     * How long the wallpaper-only home waits after the unlock for its window to be shown at all, when the system does
     * not say that the lock screen has gone. The lock screen stayed 5 s after the unlock on the A55 (2026-12-19 01:59),
     * 7.6 s and 7.1 s later that day (17:23, 19:37); a home that ended under it left the screen black for 2 s until
     * the next home had drawn. A safety limit only: the lock screen's end ({@link #HAND_OFF_PRESENT_NOT_SHOWN_MS})
     * ends the wait of an unlock into another app much sooner.
     */
    static final long HAND_OFF_NOT_SHOWN_MAX_WAIT_MS = 30_000L;

    /**
     * How long the wallpaper-only home waits for its window after the system has said the user is present (the lock
     * screen has gone): still not shown then, the user unlocked into another app. Not at once: the broadcast and the
     * window's return come in either order, and both can be late on a phone that has just booted.
     */
    static final long HAND_OFF_PRESENT_NOT_SHOWN_MS = 3_000L;

    /**
     * When the application completes the start itself after an unlock that a wallpaper-only home hands off: after the
     * home's longest wait. The next home's start, or the wallpaper-only home's end, has completed it long before; this
     * is for a home that neither ends nor hands off.
     */
    static final long FULL_START_BACKSTOP_MS = HAND_OFF_NOT_SHOWN_MAX_WAIT_MS + 1500L;

    /**
     * How long the wallpaper-only home waits, after it asked for the next home in its place ({@link #replaceInPlace}),
     * for a home of this launcher to be made. The system ends the wallpaper-only home itself once the new one has
     * drawn; with no new home by then, it ends itself, and the system starts the home the user chose. The new home was
     * made 0.1 s after the hand-off on the A55 (2026-12-19 21:18).
     */
    static final long REPLACE_MAX_WAIT_MS = 5_000L;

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
     * Whether the wallpaper-only home asks for the next home in its place instead of only ending: its window is on the
     * screen, and the home the user chose (the system's answer to a home intent) is this launcher's activity. Another
     * home, or no choice made (the system's chooser answers), is not started by this launcher.
     *
     * @param chosenPackage  the package of the activity a home intent goes to, null when none
     * @param chosenActivity that activity's class (an alias's target), null when none
     */
    static boolean replaceInPlace(boolean windowShown, String chosenPackage, String chosenActivity,
                                  String ownPackage, String ownActivity) {
        return windowShown && chosenPackage != null && chosenActivity != null
                && chosenPackage.equals(ownPackage) && chosenActivity.equals(ownActivity);
    }

    /** What {@link #handOffNow} is given for the user's presence before the system has said it. */
    static final long NOT_PRESENT = -1L;

    /**
     * The lock screen, as the wallpaper-only home's last checks saw it while its window was shown and had drawn.
     * {@link #GONE} needs two checks in a row: the second one runs after what the system had sent the window before the
     * first one, so a window that the lock screen's return hid is not taken for shown.
     */
    enum LockScreen {
        /** The system says the lock screen is there, or the window was not shown and drawn at the check. */
        THERE,
        /** Seen gone at this check, not at the one before. */
        GONE_JUST_NOW,
        /** Seen gone at this check and at the one before. */
        GONE
    }

    /** How often the wallpaper-only home, shown and drawn, asks whether the lock screen has gone. */
    static final long LOCK_SCREEN_CHECK_MS = 100L;

    /**
     * How long the wallpaper-only home, shown and drawn, waits for the lock screen to go, counted from when its window
     * was shown. The lock screen went for good 0.4 s and 1.1 s after it had started to go on the A55 (2026-12-20 01:46
     * and 01:41, both with its return after the SIM card's PIN).
     */
    static final long HAND_OFF_LOCK_SCREEN_MAX_WAIT_MS = 3_000L;

    /** The lock screen as two checks in a row saw it: gone at this one ({@code goneNow}) and at the one before. */
    static LockScreen lockScreen(boolean goneNow, boolean goneAtTheCheckBefore) {
        return !goneNow ? LockScreen.THERE : goneAtTheCheckBefore ? LockScreen.GONE : LockScreen.GONE_JUST_NOW;
    }

    /**
     * Whether the wallpaper-only home ends now, after the unlock: its window is shown, has drawn since, and the lock
     * screen has gone ({@link LockScreen#GONE}); or it is shown and drawn and has waited
     * {@link #HAND_OFF_LOCK_SCREEN_MAX_WAIT_MS} for the lock screen to go; or it is shown and has waited
     * {@link #HAND_OFF_MAX_WAIT_MS} for a frame (a window that does not draw never holds it up); or its window is not
     * shown {@link #HAND_OFF_PRESENT_NOT_SHOWN_MS} after the system said the user is present; or
     * {@link #HAND_OFF_NOT_SHOWN_MAX_WAIT_MS} after the unlock. A window that is not shown yet is waited for: it is
     * under the lock screen, and that leaves on its own time.
     *
     * @param lockScreen the lock screen as the checks saw it; {@link LockScreen#THERE} when the window is not shown
     *     and drawn
     * @param sinceUnlockMs how long ago the unlock was seen
     * @param sinceShownMs how long the window has been shown after the unlock (from the unlock when it was shown
     *     already); ignored when it is not shown
     * @param sincePresentMs how long ago the system said the user is present (from the unlock when it said so
     *     before), or {@link #NOT_PRESENT}
     */
    static boolean handOffNow(boolean shown, boolean drawnSinceShown, LockScreen lockScreen, long sinceUnlockMs,
                              long sinceShownMs, long sincePresentMs) {
        if (shown && drawnSinceShown
                && (lockScreen == LockScreen.GONE || sinceShownMs >= HAND_OFF_LOCK_SCREEN_MAX_WAIT_MS)) {
            return true;
        }
        if (shown && !drawnSinceShown && sinceShownMs >= HAND_OFF_MAX_WAIT_MS) {
            return true;
        }
        if (!shown && sincePresentMs >= HAND_OFF_PRESENT_NOT_SHOWN_MS) {
            return true;
        }
        return sinceUnlockMs >= HAND_OFF_NOT_SHOWN_MAX_WAIT_MS;
    }

    /**
     * How long from now until the wait's next check ({@link #handOffNow}), never less than 0: at once after a check
     * that saw the lock screen gone for the first time (posted, so after what is already queued); the next look at the
     * lock screen, or its limit, when the window is shown and drawn; the frame's limit when it is shown and has not
     * drawn; the lock screen's end's when it is not shown and the user is present; and the safety limit.
     */
    static long nextDeadlineInMs(boolean shown, boolean drawnSinceShown, LockScreen lockScreen, long sinceUnlockMs,
                                 long sinceShownMs, long sincePresentMs) {
        long left = HAND_OFF_NOT_SHOWN_MAX_WAIT_MS - sinceUnlockMs;
        if (shown && drawnSinceShown) {
            if (lockScreen == LockScreen.GONE_JUST_NOW) {
                return 0L;
            }
            left = Math.min(left, Math.min(LOCK_SCREEN_CHECK_MS, HAND_OFF_LOCK_SCREEN_MAX_WAIT_MS - sinceShownMs));
        } else if (shown) {
            left = Math.min(left, HAND_OFF_MAX_WAIT_MS - sinceShownMs);
        } else if (sincePresentMs != NOT_PRESENT) {
            left = Math.min(left, HAND_OFF_PRESENT_NOT_SHOWN_MS - sincePresentMs);
        }
        return Math.max(0L, left);
    }

    /**
     * Whether the wallpaper-only home's end completes the start: only once it has handed off (the user has unlocked;
     * it is also destroyed while locked, when it is made again for a new configuration, and then nothing may read the
     * storage). Usually the next home has completed it already; this is for an unlock where none comes (another home
     * is the user's), so that it does not wait for {@link #FULL_START_BACKSTOP_MS}.
     */
    static boolean completeAtHomesEnd(boolean handedOff) {
        return handedOff;
    }

    /**
     * Whether the application's unlock broadcast completes the start at once: only without a wallpaper-only home,
     * which hands off first so that it ends before the full start turns StrictMode on.
     */
    static boolean completeAtUnlockBroadcast(boolean wallpaperOnlyHomeThere) {
        return !wallpaperOnlyHomeThere;
    }
}
