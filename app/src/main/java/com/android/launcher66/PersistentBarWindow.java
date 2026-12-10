package com.android.launcher66;

/**
 * The window of the bar on every page (without auto-hide), free of android.* so that its rules can
 * be tested. The window is the bar on every page, the first one too, and it is built with the page,
 * so that it is already shown when a move begins: nothing is built, shown or swapped in a gesture.
 * Building it there took 144 ms on a fast phone, and the pane under the finger stood still for that
 * long and then jumped; swapping it with the first page's own bar there showed both bars on the FYT
 * 7862 for a frame of 60 to 280 ms.
 *
 * <p>The rule: the window exists for as long as the launcher's window does in that mode, not only
 * while the launcher is in front. It is a sub-window of the launcher's window (BarWindows), which the
 * system hides and shows together with that window, as it does the panes of the PiPs; an app coming to
 * the front changes nothing in it, and what is decided while the launcher is away (all apps closed, the
 * overview left) is done while nothing of the launcher is seen. Until 2026-11-16 the window was removed
 * when an app came to the front and built again 250 ms after the return; until then the first page
 * showed its own bar and the other pages none, and a swipe in that time moved the first page's bar
 * with its page.
 */
final class PersistentBarWindow {

    /** What the window is now (or should be). */
    enum State {
        /** No window. */
        NONE,
        /** The window exists, is invisible and takes no touch; the widgets are bound to the page's own bar. */
        STANDBY,
        /** The bar is shown by the window: visible, touchable, the widgets are bound to it. */
        SHOWN
    }

    /** What to do to get from the current state to the target. */
    enum Action {
        /** NONE to STANDBY, at rest. */
        BUILD_STANDBY,
        /** NONE to SHOWN, at rest. */
        BUILD_SHOWN,
        /** STANDBY to SHOWN. */
        ACTIVATE,
        /** SHOWN to STANDBY. */
        PARK,
        /** Any state to NONE. */
        REMOVE,
        NOTHING
    }

    private PersistentBarWindow() {
    }

    /**
     * Whether the launcher is in front is not asked: see the class's rule.
     *
     * @param mode 'Horizontal bar on every page' without auto-hide, in the user layout
     * @param permitted the window can be added (the launcher's window is there, BarWindows) and did not fail
     * @param barIsOverlay HorizontalBarPlacement says the bar is the overlay's now (the page moves, or
     *                     rests on another page than the first)
     * @param free nothing else is in the bar's place: the normal state at rest (no change of state
     *             under way, the pages at full size: PageBox.atRest), the workspace (not all apps or
     *             the overview), nothing dragged, no folder or list of apps open
     */
    static State target(boolean mode, boolean permitted, boolean barIsOverlay, boolean free) {
        if (!mode || !permitted) {
            return State.NONE;
        }
        return barIsOverlay && free ? State.SHOWN : State.STANDBY;
    }

    /**
     * The rule: while the pages move no window is built and none is shown; the settling of the pages
     * asks again. The bar on every page is its window on every page, the first one too
     * (HorizontalBarPlacement), so at rest it is already shown when a move begins and nothing changes
     * then. A window is built at once at rest: there is no delay after which a swipe could find the
     * first page's own bar instead of the window. Putting the window away (PARK, REMOVE) is not held back:
     * what takes its place (a drag, a folder) needs it gone.
     *
     * @param pageMoving the pages are moving
     */
    static Action action(State current, State target, boolean pageMoving) {
        return actionNow(current, target, pageMoving);
    }

    /**
     * The vertical bar's window while the app drawer comes in (the owner on the A55, 2026-11-28: the bar showed more
     * icons for a moment before the drawer was there): it is parked only when the drawer is wholly in, so the bar stays
     * exactly as it was until the drawer covers it. Parking at the start of the drawer's transition showed the first
     * page's own bar in its place for the length of the transition. The window lies over the drawer meanwhile, as it
     * lay over the page; nothing else waits (a drag or a folder needs the window gone at once).
     *
     * @param drawerComing the pages are going to the drawer's state and the drawer is not wholly in yet
     */
    static Action verticalAction(State current, State target, boolean pageMoving, boolean drawerComing) {
        Action action = actionNow(current, target, pageMoving);
        return action == Action.PARK && drawerComing ? Action.NOTHING : action;
    }

    /**
     * The vertical bar window's alpha while the app drawer comes in. The window lies above the launcher's window, so
     * the drawer cannot slide over it, and it was parked only when the whole transition ended: the bar stood over a
     * drawer that looked complete for 100 to 150 ms (the owner on the A55, 2026-12-03). Until round 36 it faded out as
     * the drawer faded in (D-109); since then the whole home screen goes at once, in the drawer's first frame, with no
     * zoom and no fade (the owner, 2026-12-09: the home screen's way out "looks bad"), so the window has no alpha from
     * the start of the drawer's transition and takes no touch (D-132). It still counts as shown, so the first page's
     * own bar stays hidden under it until the park at the end.
     */
    static final float ALPHA_DRAWER_COMING = 0f;

    /**
     * The alpha of the bars' windows while the app drawer slides down and out (a swipe down). They were shown whole the
     * moment the launcher was back at the workspace, over a drawer that still covered the screen (the owner, 2026-12-09:
     * "the horizontal bar is seen at the very start"). They are shown as before, but as much as the drawer has gone, as
     * the pages, the hotseat and the page indicator are, and take no touch until the slide has ended (D-133).
     *
     * @param drawerGone how far the drawer has slid out: 0 at the start, 1 when it is off the screen
     */
    static float drawerReveal(float drawerGone) {
        if (Float.isNaN(drawerGone)) {
            return 1f;
        }
        return Math.max(0f, Math.min(1f, drawerGone));
    }

    /**
     * Whether parking a bar's window waits for the page to draw its own bar first (PageBarSwap), so that no frame
     * shows neither. Only when the page can be seen: with the launcher not in front nothing is seen until it comes
     * back, and under the app drawer the page draws nothing at all, so the window waited for the next frame of
     * anything else (the owner on the A55, 2026-12-02: the bar went 1-2 s after the drawer was in). Then it goes at
     * once. The same while the drawer comes in (round 36): the home screen is gone from the drawer's first frame
     * (D-132), so the horizontal bar's window goes with it and does not stand over the drawer for a frame.
     *
     * @param launcherInFront the launcher's window is the one seen
     * @param drawerIn the app drawer is in, or on its way in
     */
    static boolean parkWaitsForPage(boolean launcherInFront, boolean drawerIn) {
        return launcherInFront && !drawerIn;
    }

    private static Action actionNow(State current, State target, boolean pageMoving) {
        switch (target) {
            case NONE:
                return current == State.NONE ? Action.NOTHING : Action.REMOVE;
            case STANDBY:
                switch (current) {
                    case NONE:
                        return pageMoving ? Action.NOTHING : Action.BUILD_STANDBY;
                    case SHOWN:
                        return Action.PARK;
                    default:
                        return Action.NOTHING;
                }
            default:
                if (pageMoving) {
                    return Action.NOTHING;
                }
                switch (current) {
                    case NONE:
                        return Action.BUILD_SHOWN;
                    case STANDBY:
                        return Action.ACTIVATE;
                    default:
                        return Action.NOTHING;
                }
        }
    }
}
