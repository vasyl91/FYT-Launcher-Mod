package com.android.launcher66;

import com.android.launcher66.DrawerHomeRule.Signal;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Whether a press of Home runs the action chosen for it ("Gestures and input", the owner, 2026-12-23).
 *
 * <p>The rules:
 * <ul>
 *   <li>The action belongs to the home screen. Home pressed in an app brings the launcher and nothing more. A press that
 *       finds something open over the pages (the drawer, a folder, a menu, the overview, the notifications) closes it as
 *       it always did, and is used up by that.</li>
 *   <li>With "Start page comes first" a press on any other page goes to the start page, and only one made there runs the
 *       action. Pages on their way count as the page they go to, so the second press need not wait for the first.</li>
 *   <li>One press reaches the launcher as up to four signals in an order that is not fixed ({@link DrawerHomeRule}).
 *       What the first of them finds counts for all, each kind once, within {@link DrawerHomeRule#PRESS_MS} of the one
 *       before. Only the key's broadcast and the home intent begin a press: the system closes its dialogs and the launcher
 *       resumes without Home too.</li>
 *   <li>The action comes once, with the home intent. No press lacks it, and once it is delivered the launcher is in front
 *       again and may start an app.</li>
 *   <li>A kind that comes again is the next press, unless it follows within the echo time: no finger is that fast, but one
 *       press may be told twice.</li>
 * </ul>
 * Pure Java, so that it has a test. Main thread.
 */
final class HomeButtonRule {

    /** What a press finds. */
    enum Found {
        /** The launcher is not in front, or its pages are not there yet. */
        AWAY,
        /** The head unit presses Home by itself around its sleep. */
        UNIT,
        /** Something is open over the pages. */
        COVERED,
        /** A page that is not the start page. */
        OTHER_PAGE,
        START_PAGE
    }

    private final long mEchoMs;
    /** The signals of the press in progress, with their times. */
    private final Map<Signal, Long> mSeen = new EnumMap<>(Signal.class);
    private boolean mActs;
    private long mLast;

    /** @param echoMs how long the same kind of signal is still the same press's */
    HomeButtonRule(long echoMs) {
        mEchoMs = echoMs;
    }

    /**
     * @param found          asked only by the signal that begins a press
     * @param startPageFirst the switch
     * @param now            a clock that only goes on, ms
     * @return whether the signal is one of a press that runs the action: the pages stay where they are
     */
    boolean acts(Signal signal, Supplier<Found> found, boolean startPageFirst, long now) {
        if (belongs(signal, now)) {
            if (mSeen.putIfAbsent(signal, now) == null) mLast = now;
            return mActs;
        }
        mSeen.clear();
        mActs = false;
        if (signal == Signal.HOME_KEY || signal == Signal.INTENT) {
            Found what = found.get();
            mActs = what == Found.START_PAGE || what == Found.OTHER_PAGE && !startPageFirst;
            mSeen.put(signal, now);
            mLast = now;
        }
        return mActs;
    }

    /** Whether the press of this signal has had its action already: nothing more is to be done for it. */
    boolean done(Signal signal, long now) {
        return mActs && mSeen.containsKey(Signal.INTENT) && belongs(signal, now);
    }

    private boolean belongs(Signal signal, long now) {
        if (mSeen.isEmpty() || now - mLast > DrawerHomeRule.PRESS_MS) return false;
        Long before = mSeen.get(signal);
        return before == null || now - before <= mEchoMs || signal == Signal.DIALOGS || signal == Signal.RESUME;
    }
}
