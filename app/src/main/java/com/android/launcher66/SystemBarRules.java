package com.android.launcher66;

/**
 * The rules of "System bars" in the settings, for the launcher's own window. Pure Java, so that they have a test;
 * {@link SystemBars} applies them to the window.
 *
 * <p>"Show notification bar" off (the owner, 2026-12-14):
 * <ul>
 *   <li>The home screen takes the whole height of the screen. The page keeps no room for the status bar, nor for a
 *       camera cutout at the top ({@link #layoutTop}), so it does not move when the bar comes in for a while. To be
 *       drawn there at all, a window whose cutout mode is the default one is laid out into the short edges then
 *       ({@link #cutoutMode}): with the default mode Android 9 to 14 keep a hidden status bar's cutout free.</li>
 *   <li>The first swipe down from the top brings the status bar, the second one the notifications. The bar is not hidden
 *       with FLAG_FULLSCREEN any more: from Android 12 a swipe over a bar that flag hides brings the bar and pulls the
 *       notifications down in the same motion. From Android 11 the launcher hides it through the window's insets
 *       controller with transient bars ({@link #transientBars}): the system shows the bar over the page for a few
 *       seconds, draws it itself and hides it again. Up to Android 10 the swipe shows the bar for good, drawn in the
 *       window's colours, and the launcher hides it again {@link #hideDelayMs} later ({@link #rehide}), but not while
 *       the notifications are open over it. The time is the user's, from the
 *       slider under "Show notification bar" (3 to 15 s, 3 s unless moved; the owner, 2026-12-14).</li>
 * </ul>
 *
 * <p>"Transparent status bar" with the bar hidden (the owner, 2026-12-14, later: it worked only with the bar shown): the
 * transient bar is the system's, drawn with its own shade whatever the window's colours. From Android 11 the launcher
 * therefore turns it into the window's own bar as soon as it comes ({@link #ownBarForSwipe}): it asks for the bar shown,
 * which ends the transient one, and the bar stays in the window's colours, transparent, until the launcher hides it
 * again {@link #hideDelayMs} later, as up to Android 10. Since 2026-12-14 this is done without "Transparent status bar"
 * too, so that the bar stays the user's time (StatusBarPeek). A swipe over it then opens the notifications. It sees the
 * transient bar come by losing the control of the status bar while its window has the focus; it looks
 * {@link #TRANSIENT_CHECK_MS} later, when a dialog, the notifications or another app that took the control has the
 * focus too.
 *
 * <p>"Transparent status bar" and "Transparent navigation bar" do not depend on whether the status bar is shown. The
 * navigation bar is made transparent the way the status bar is: without the theme's translucent flag, which made the
 * system ignore the colour, and without the contrast scrim Android 10 and later lay over a transparent bar of buttons.
 *
 * <p>With the defaults (the bar shown, neither bar transparent) the window is left as the theme and the versions before
 * made it.
 */
final class SystemBarRules {

    /** The range of the slider of the time a status bar a swipe showed stays, s (AutoHideSeekBarPreference's). */
    static final int MIN_HIDE_SECONDS = 3;
    static final int MAX_HIDE_SECONDS = 15;

    /**
     * How long after its window lost the control of the status bar the launcher looks whether a transient bar took
     * it: the focus of a dialog, the notifications or another app, which take the control too, has arrived by then.
     */
    static final long TRANSIENT_CHECK_MS = 150L;

    /** {@code WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT}. */
    static final int CUTOUT_DEFAULT = 0;
    /** {@code WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES}. */
    static final int CUTOUT_SHORT_EDGES = 1;

    /** Android 11, the first with the window's insets controller and its transient bars. */
    static final int FIRST_TRANSIENT_SDK = 30;

    private SystemBarRules() {
    }

    /**
     * How long a status bar a swipe showed stays before the launcher hides it again, ms: the seconds of the slider under
     * "Show notification bar", kept within the slider's range whatever is stored.
     */
    static long hideDelayMs(int seconds) {
        return Math.max(MIN_HIDE_SECONDS, Math.min(MAX_HIDE_SECONDS, seconds)) * 1000L;
    }

    /** The room the page keeps at the top for the given top inset: none while the status bar is hidden. */
    static int layoutTop(boolean statusBarHidden, int top) {
        return statusBarHidden ? 0 : top;
    }

    /**
     * The window's cutout mode: a window that has the default one is laid out into the short edges while the status bar
     * is hidden; any other mode, and every mode while the bar is shown, stays as it was.
     */
    static int cutoutMode(int original, boolean statusBarHidden) {
        return statusBarHidden && original == CUTOUT_DEFAULT ? CUTOUT_SHORT_EDGES : original;
    }

    /** Whether the hidden status bar comes as a transient bar the system hides again by itself. */
    static boolean transientBars(int sdk) {
        return sdk >= FIRST_TRANSIENT_SDK;
    }

    /**
     * Whether the launcher hides again now, at the end of its time, a status bar a swipe showed (up to Android 10, and
     * from Android 11 the bar it took over from the system, {@link #ownBarForSwipe}). Only when the user wants it hidden
     * and the swipe showed it; and while another window has the focus that the launcher's window had while the bar was
     * shown (the notifications or a dialog over it), not before that focus is back.
     *
     * <p>A window that had no focus at all while the bar was shown has none to wait for, and the bar goes at its time:
     * on a FYT unit the pinned PiP keeps the focus from the launcher's window whatever the user touches (PinnedPipFocus),
     * and the bar stayed until something else hid it (the owner, 2026-12-15: the time did not work on the 7862). The
     * notifications opened over it then are no reason to wait: up to Android 10 the system keeps the bar's state while
     * the status bar has the focus (DisplayPolicy.updateSystemBarsLw, the 7862's framework), so the bar goes when they
     * close.
     *
     * @param hasFocus           the launcher's window has the focus now
     * @param hadFocusWhileShown it had it at some time while the bar was shown
     */
    static boolean rehide(boolean statusBarHidden, boolean barShown, boolean hasFocus, boolean hadFocusWhileShown) {
        return statusBarHidden && barShown && (hasFocus || !hadFocusWhileShown);
    }

    /**
     * From Android 11: whether the window turns the transient bar a swipe brought into its own bar now, transparent or
     * not, so that it stays the user's time ({@link #hideDelayMs}; the owner, 2026-12-14). Only while the user wants the
     * bar hidden, the window has not shown it already, still lacks the control of the status bar (a transient bar has
     * it) and still has the focus (no dialog, notifications or other app took the control).
     */
    static boolean ownBarForSwipe(boolean statusBarHidden, boolean shownAlready, boolean controlLost,
                                  boolean hasFocus) {
        return statusBarHidden && !shownAlready && controlLost && hasFocus;
    }

    /**
     * Whether an input monitor watches the status bar shown for a while and the surface under it (where one may run:
     * system privileges, Android 10 and later). While the bar is shown and the launcher's window is on the screen,
     * focused or not: a FYT unit's pinned PiP keeps the focus from the launcher's window whatever the user touches, and
     * a monitor that waited for the focus never ran there, so a swipe over a PiP did nothing (the owner, 2026-12-15). The
     * monitor sees the touches over every window, a PiP's included, and takes only a swipe over the bar or the surface.
     *
     * @param onScreen the launcher's window is shown (between its onStart and onStop)
     */
    static boolean monitorWatches(boolean peeking, boolean hasFocus, boolean onScreen, boolean possible,
                                  boolean unavailable) {
        return peeking && (hasFocus || onScreen) && possible && !unavailable;
    }

    /**
     * How far down the windows of the surface over the PiP panes reach (StatusBarSurfaceWindows), px from the top of the
     * screen; 0 for none. They lie there while the bar is shown for a while and no input monitor watches the surface:
     * the panes are windows above the launcher's own, which watches the rest of the surface itself.
     */
    static int surfaceWindowsBottom(boolean peeking, boolean monitorWatches, int surfaceBottom) {
        return peeking && !monitorWatches ? Math.max(0, surfaceBottom) : 0;
    }

    /**
     * How long the launcher may be off the screen and still not have been left for another app, ms. A FYT unit's wake
     * brings the ROM's own activities up over the launcher, which goes through a stop and a start within ~80 ms
     * (Launcher.STOP_REMOVE_PIP_GRACE_MS waits as long for the same reason).
     */
    static final long BRIEF_STOP_MS = 600L;

    /**
     * Whether the launcher, back on the screen after {@code awayMs} off it, hides the status bar the user hides at once
     * (the owner, 2026-12-15: back from an app that shows the bar, the bar stayed). The bar shown for a while before the
     * launcher was left ends, and the window asks for the hidden bar again. Not after a stop as brief as the ROM's own
     * ({@link #BRIEF_STOP_MS}): a bar within its time stays then, as at a resume (StatusBarPeek.setHidden).
     */
    static boolean hideOnReturn(boolean statusBarHidden, long awayMs) {
        return statusBarHidden && awayMs >= BRIEF_STOP_MS;
    }

    /** What a swipe down on the home screen brings ("Swipe down for notifications"). */
    enum DownSwipe { BAR, SHADE }

    /**
     * The first swipe down brings the status bar the user hides, the second the notifications (the owner, 2026-12-14:
     * one swipe often brought both). With the bar shown, for good or for a while, the swipe opens the notifications.
     */
    static DownSwipe downSwipe(boolean statusBarHidden, boolean peeking) {
        return statusBarHidden && !peeking ? DownSwipe.BAR : DownSwipe.SHADE;
    }
}
