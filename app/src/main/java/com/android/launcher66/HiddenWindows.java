package com.android.launcher66;

/**
 * Whether a window of the bars that shows nothing is still a window the system counts over the keyboard.
 *
 * <p>The rule (the owner on the A55, Android 17, 2026-12-02: in the drawer's and the widget list's search the keys on
 * the left, "a" and "w", did not type and Samsung's toast said touches may be delayed or not recognised): a bar's
 * window that is put away (parked, in standby) stays a window, only see-through (its view at alpha 0) and taking no
 * touch, so that showing it again is a change of alpha in its own frame (PersistentBarWindow). Such windows lie over
 * the keyboard (a window that takes no focus is put above the input method), and from Android 12 the system blocks a
 * touch that passes through a window of another app that is not see-through as a window (untrusted touch occlusion:
 * the window's own alpha counts, its view's does not). So, from Android 12 and while the keyboard is shown, a bar's
 * window that shows nothing has its view INVISIBLE: the system does not count it. It is VISIBLE again as soon as it
 * shows something, or the keyboard is gone (its next showing is a change of alpha again). Before Android 12 (the 7862)
 * nothing changes. The cause is assumed from the code and the platform's rules, not seen in a log. Pure Java, so that
 * it has a test.
 */
final class HiddenWindows {

    /** View.VISIBLE and View.INVISIBLE (constants of the framework, the same on every version). */
    static final int VISIBLE = 0;
    static final int INVISIBLE = 4;

    /** Android 12, the first version that blocks touches through other apps' windows. */
    static final int FIRST_OCCLUDING_SDK = 31;

    private HiddenWindows() {
    }

    /**
     * The visibility of a bar window's view.
     *
     * @param showsSomething the window shows something (its view's alpha is above 0)
     * @param imeShown       the keyboard is shown
     * @param sdk            the version of Android
     */
    static int rootVisibility(boolean showsSomething, boolean imeShown, int sdk) {
        return showsSomething || !imeShown || sdk < FIRST_OCCLUDING_SDK ? VISIBLE : INVISIBLE;
    }
}
