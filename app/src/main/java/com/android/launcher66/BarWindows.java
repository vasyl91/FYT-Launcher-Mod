package com.android.launcher66;

import android.app.Activity;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;

/**
 * The kind of window the bars that stay on every page live in.
 *
 * <p>The rule: the bars' windows (the horizontal bar of the other pages and the auto-hide bar, the vertical
 * bar's window, the edge handle) are sub-windows of the launcher's own window. A sub-window lies over the
 * window it belongs to, so over the pages drawn in it, and under every window of another layer: the floating
 * buttons of the launcher (the PiP swap buttons, Stop logcat), the statistics window, and the floating buttons
 * and overlays of every other app. Before 2026-11-15 the bars were overlays of the same layer as those, and an
 * overlay added later lies over one added earlier; the bars are built after the floating buttons, so the owner
 * saw them cover the buttons on the pages after the first.
 *
 * <p>The layers of the launcher's own sub-windows, from the bottom: the panes of the PiPs ({@code PANEL}, they
 * move with the pages), the statistics window on the home screen ({@link #HOME_STATS_TYPE}, a sub-panel, it
 * moves with its page and lies over a pane it shares a place with), the bars on every page
 * ({@link #EVERY_PAGE_TYPE}, the layer above sub-panels), which stand still while everything else moves under
 * them. A layer decides whatever the order the windows were added in; within one layer the one added later lies
 * higher, and the panes are added again at every start of the PiPs, the bars once. Before 2026-11-18 the
 * statistics window was an overlay above every window of the launcher and passed over the vertical bar during a
 * swipe (the owner, 7862). Since round 33 the auto-hide bar and the edge handle are in the top layer as well, the
 * handle added again after the bars on every page and the bar at each reveal, so both lie above everything of the
 * launcher (WindowLayers, the owner on the A55, 2026-12-03); before, as panels, the revealed bar lay under the
 * vertical bar and the handle under the panes. If the system refuses a type, the window takes the next one down
 * ({@link #addEveryPageBar}) and the log says so.
 *
 * <p>The keyboard is kept above the bars by ImeAnchor, a window of one pixel above them that is the keyboard's target
 * (Android 10 and older; the owner on the 7862, 2026-11-27). From Android 12, while the keyboard is shown, a bar's
 * window that shows nothing has its view INVISIBLE, so that the system does not block the keyboard's touches through it
 * ({@link HiddenWindows}, round 32; {@link #applyRootVisibility} after every change of a window's alpha, and for every
 * window when the keyboard comes or goes).
 *
 * <p>A sub-window needs the launcher's window to be there (its token), and nothing else: no permission to
 * draw over other apps. It goes with the launcher's window. The coordinates stay the screen's: the windows keep
 * FLAG_LAYOUT_IN_SCREEN.
 */
public final class BarWindows {

    private static final String TAG = "BarWindows";

    /** A panel of the launcher's window: the lowest layer a bar's window falls back to (EVERY_PAGE_TYPES). */
    static final int TYPE = WindowManager.LayoutParams.TYPE_APPLICATION_PANEL;

    /**
     * The window type of the bars on every page: the layer above the sub-panels
     * (WindowManager.LayoutParams.TYPE_APPLICATION_ABOVE_SUB_PANEL, hidden in the SDK, FIRST_SUB_WINDOW + 5).
     */
    static final int EVERY_PAGE_TYPE = WindowManager.LayoutParams.FIRST_SUB_WINDOW + 5;

    /** The window type of the statistics window on the home screen: a sub-panel, between the panes and the bars. */
    public static final int HOME_STATS_TYPE = WindowManager.LayoutParams.TYPE_APPLICATION_SUB_PANEL;

    /** The types a bar on every page is tried with, in this order (see the class). */
    private static final int[] EVERY_PAGE_TYPES = {EVERY_PAGE_TYPE, HOME_STATS_TYPE, TYPE};

    private BarWindows() {
    }

    /** Whether the keyboard is shown over the launcher's window (DragLayer.onApplyWindowInsets). Main thread. */
    private static boolean sImeShown;

    static boolean imeShown() {
        return sImeShown;
    }

    /** @return whether it changed */
    static boolean setImeShown(boolean shown) {
        boolean changed = sImeShown != shown;
        sImeShown = shown;
        return changed;
    }

    /**
     * The view of a bar's window INVISIBLE while it shows nothing (its alpha is 0) and the keyboard is shown, from
     * Android 12; VISIBLE otherwise (HiddenWindows).
     */
    static void applyRootVisibility(View root) {
        if (root == null) {
            return;
        }
        int visibility = HiddenWindows.rootVisibility(root.getAlpha() > 0f, sImeShown,
                android.os.Build.VERSION.SDK_INT) == HiddenWindows.VISIBLE ? View.VISIBLE : View.INVISIBLE;
        if (root.getVisibility() != visibility) {
            root.setVisibility(visibility);
        }
    }

    /**
     * Whether the launcher's window is there for a bar's window to be added to. A bar that could not be added
     * while it was not there has not failed: it is built again by the next update.
     */
    public static boolean parentReady(Activity launcher) {
        if (launcher == null || launcher.getWindow() == null) {
            return false;
        }
        View decor = launcher.getWindow().peekDecorView();
        return decor != null && decor.getWindowToken() != null;
    }

    /**
     * Adds a bar's window (a bar on every page, the auto-hide bar, the edge handle) in the layer above the sub-panels,
     * else in the next one down that the system takes (EVERY_PAGE_TYPES).
     *
     * @throws RuntimeException what adding it as a panel threw: the launcher's window is not there
     */
    static void addEveryPageBar(WindowManager windowManager, View root, WindowManager.LayoutParams params,
                                String what) {
        addAbovePanes(windowManager, root, params, what);
        StatusBarStyle.raiseAbove(windowManager, params);
        ImeAnchor.afterBar(windowManager, root.getContext(), params.token);
    }

    // The status bar background also needs the layer fallback, including in settings
    // where it must leave the home window's keyboard anchor alone.
    static void addAbovePanes(WindowManager windowManager, View root, WindowManager.LayoutParams params,
                              String what) {
        for (int i = 0; i < EVERY_PAGE_TYPES.length; i++) {
            params.type = EVERY_PAGE_TYPES[i];
            try {
                windowManager.addView(root, params);
                if (i > 0) {
                    Log.w(TAG, what + ": added with the window type " + params.type);
                }
                return;
            } catch (RuntimeException e) {
                if (i == EVERY_PAGE_TYPES.length - 1) {
                    throw e;
                }
                Log.w(TAG, what + ": not added with the window type " + params.type + " (" + e + ")");
            }
        }
    }
}
