package com.android.launcher66;

import java.util.EnumSet;
import java.util.Set;

/**
 * Home with the app drawer open goes back to the page the drawer was opened from ("Return to the drawer's screen", the
 * owner, 2026-12-22; {@code Keys.DRAWER_HOME_RETURN}, on by default).
 *
 * <p>The rules:
 * <ul>
 *   <li>The pages do not move while the drawer is over them, so that page is the one they are on. Nothing is noted when the
 *       drawer opens: Home only leaves out the move to the start page. This holds for an app started from the drawer
 *       too, because the drawer stays open behind it.</li>
 *   <li>One press reaches the launcher as up to four signals ({@link Signal}), in an order that is not fixed, and the
 *       first one closes the drawer. The others belong to the same press and leave the page alone as well: each kind
 *       once, within {@link #PRESS_MS} of the one before.</li>
 *   <li>A kind that comes again is the next press. It goes to the start page, as Home on the home screen always does, and
 *       so does Home after the drawer was closed in another way.</li>
 *   <li>With the switch off Home goes to the start page from the drawer too.</li>
 * </ul>
 * Pure Java, so that it has a test. Main thread.
 */
final class DrawerHomeRule {

    /** How a press of Home reaches the launcher. */
    enum Signal {
        /** The launcher's own receiver of the home key. */
        HOME_KEY,
        /** The receiver that moves the pages when the system closes its dialogs ({@link SystemDialogs}). */
        DIALOGS,
        /** The home intent. */
        INTENT,
        /** The resume after it. */
        RESUME
    }

    /** The longest time between two signals of one press, ms. */
    static final long PRESS_MS = 1500L;

    private final Set<Signal> mSeen = EnumSet.noneOf(Signal.class);
    private long mLast;

    /**
     * @param drawerOpen whether the drawer is open as the signal comes
     * @param wanted     the switch
     * @param now        a clock that only goes on, ms
     * @return whether the pages stay where they are
     */
    boolean keepsPage(Signal signal, boolean drawerOpen, boolean wanted, long now) {
        boolean samePress = !mSeen.isEmpty() && !mSeen.contains(signal) && now - mLast <= PRESS_MS;
        if (!samePress) {
            mSeen.clear();
        }
        if (!wanted || !(drawerOpen || samePress)) {
            mSeen.clear();
            return false;
        }
        mSeen.add(signal);
        mLast = now;
        return true;
    }
}
