package com.android.launcher66;

/**
 * Whether the app drawer is seen, for every way a PiP pane starts. Pure Java, so that it has a test.
 *
 * <p>The rules (round 36, D-134):
 * <ul>
 *   <li>No pane starts while any of the drawer is seen: from the first moment of its opening ({@link #opening}, on the
 *       main thread, before anything else of the opening) to the moment it is wholly gone ({@link #closed}: the end
 *       of the close's animation, or at once for a close without one). A drag out of the drawer belongs to it: the
 *       gate stays shut until the drag ends in the drawer's close.</li>
 *   <li>The close to the home screen starts the panes once, when the drawer is gone (PipStartRule.startsAfterDrawer):
 *       the starts asked while it was still seen were refused.</li>
 *   <li>Each start asks here at the last moment, on its own thread: the check of the launcher's start of the panes
 *       after its delay, openPip() on its worker thread, each pane of a set before it starts, the pinned PiP, the
 *       watchdog. A state read before a delay or on another thread and not read again let a pane come up over the
 *       drawer (the owner's A55 log of 2026-12-09: "Third: start ok" 0.3 s after the drawer opened and the panes
 *       were removed).</li>
 *   <li>A start that began before an opening does not mark the panes as added after it
 *       ({@link #markIfStillWanted}, one step with the opening): the mark kept every later start from opening the
 *       panes, and the watchdog took it for panes on the screen.</li>
 *   <li>The home screen shown without the drawer never keeps the gate shut ({@link #settle}).</li>
 *   <li>Forcing the panes (the watchdog) skips the launcher's other checks, never this one.</li>
 * </ul>
 * The fields are volatile: the gate is set on the main thread and read on the workers.
 */
public final class DrawerPipGate {

    private static volatile boolean sShown;
    private static volatile int sGeneration;

    private DrawerPipGate() {
    }

    /** The drawer begins to open. Main thread. */
    public static synchronized void opening() {
        sGeneration++;
        sShown = true;
    }

    /** The drawer is wholly gone. Main thread. */
    public static void closed() {
        sShown = false;
    }

    /** Whether some of the drawer is seen, so that no pane may start. */
    public static boolean blocks() {
        return sShown;
    }

    /** The number of the drawer's openings so far: taken at the start of a start, asked at its end. */
    public static int generation() {
        return sGeneration;
    }

    /** Whether a start begun at {@code generation} may still count its panes as up: no opening since, none now. */
    public static boolean stillWanted(int generation) {
        return !sShown && generation == sGeneration;
    }

    /**
     * Marks the panes of a start begun at {@code generation} as up ({@code mark}) if it is still wanted; returns
     * whether it did. One step with {@link #opening}: the opening's removePip() runs after it, so it either sees the
     * mark and takes the panes down, or the mark is not made. A check and a mark apart left the mark set behind a
     * removePip() that had already looked.
     */
    public static synchronized boolean markIfStillWanted(int generation, Runnable mark) {
        if (!stillWanted(generation)) {
            return false;
        }
        mark.run();
        return true;
    }

    /**
     * The launcher shows its home screen and the drawer is not on it ({@code drawerSeen} false): a gate still shut is
     * opened, and true returned. A way out of the drawer that does not pass its close (a recreated launcher, a state
     * set back) must not keep the panes away for good.
     */
    public static synchronized boolean settle(boolean drawerSeen) {
        if (drawerSeen || !sShown) {
            return false;
        }
        sShown = false;
        return true;
    }

    /** For the tests: no drawer, no opening. */
    static synchronized void reset() {
        sShown = false;
        sGeneration = 0;
    }
}
