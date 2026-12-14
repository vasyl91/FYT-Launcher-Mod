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
 *       window's colours, and the launcher hides it again {@link #REHIDE_DELAY_MS} later ({@link #rehide}), but only
 *       while its window has the focus: not while the notifications are open over it.</li>
 * </ul>
 *
 * <p>"Transparent status bar" and "Transparent navigation bar" do not depend on whether the status bar is shown. The
 * navigation bar is made transparent the way the status bar is: without the theme's translucent flag, which made the
 * system ignore the colour, and without the contrast scrim Android 10 and later lay over a transparent bar of buttons.
 *
 * <p>With the defaults (the bar shown, neither bar transparent) the window is left as the theme and the versions before
 * made it.
 */
final class SystemBarRules {

    /** How long a status bar the swipe showed stays, up to Android 10: about as long as a transient bar does. */
    static final long REHIDE_DELAY_MS = 3000L;

    /** {@code WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT}. */
    static final int CUTOUT_DEFAULT = 0;
    /** {@code WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES}. */
    static final int CUTOUT_SHORT_EDGES = 1;

    /** Android 11, the first with the window's insets controller and its transient bars. */
    static final int FIRST_TRANSIENT_SDK = 30;

    private SystemBarRules() {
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
     * Up to Android 10: whether the launcher hides the status bar again now. Only when the user wants it hidden, the
     * swipe showed it, and the launcher's window has the focus (the notifications are not open over it).
     */
    static boolean rehide(boolean statusBarHidden, boolean barShown, boolean hasFocus) {
        return statusBarHidden && barShown && hasFocus;
    }
}
