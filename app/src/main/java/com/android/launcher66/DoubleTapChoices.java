package com.android.launcher66;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What "Double-tap action" offers, and what a choice becomes when locking is no longer allowed (the owner, 2026-12-14).
 *
 * <p>The rules:
 * <ul>
 *   <li>"Lock screen" is offered only once "Allow screen lock" is on in "Screen lock method", and only where Android has
 *       a way to lock (the accessibility action from Android 9, or a device administrator). The switch is off by
 *       default: a unit without physical buttons, as many FYT units are, may not turn its screen on again after a
 *       lock.</li>
 *   <li>An install that already locks with a double tap keeps it: with the switch never set, it counts as on while
 *       "Lock screen" is the choice (nothing is written for it).</li>
 *   <li>"Allow screen lock" turned off while "Lock screen" is the choice makes the choice "None".</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
public final class DoubleTapChoices {

    private DoubleTapChoices() {
    }

    /** Whether "Lock screen" is allowed: the stored switch, or when it was never set whether locking is the choice. */
    public static boolean lockAllowed(Boolean stored, String chosen) {
        return stored != null ? stored : DoubleTapActions.LOCK.equals(chosen);
    }

    /** The values "Double-tap action" offers, in their order. */
    public static List<String> values(boolean lockAllowed, boolean accessibilityLock, boolean adminLock) {
        List<String> values = new ArrayList<>();
        values.add(DoubleTapActions.NONE);
        if (lockAllowed && (accessibilityLock || adminLock)) values.add(DoubleTapActions.LOCK);
        values.add(DoubleTapActions.SCREEN_OFF);
        return Collections.unmodifiableList(values);
    }

    /** The choice once "Allow screen lock" is off: "None" instead of "Lock screen", any other choice as it is. */
    public static String afterLockDisallowed(String chosen) {
        return DoubleTapActions.LOCK.equals(chosen) ? DoubleTapActions.NONE : chosen;
    }
}
