package com.android.launcher66;

/**
 * The top of the screen while the launcher hides the status bar ("Show notification bar" off). Pure Java, so that it has
 * a test; one instance serves one window, one gesture at a time.
 *
 * <p>The top edge, while the bar is hidden: a swipe down from there is the system's, it brings the bar
 * (SystemBarRules). The launcher's views under the finger must not take it as theirs. Since the page takes the whole
 * height, the first row of icons lies where that swipe starts, and a short swipe stayed on one icon and opened its app
 * like a tap (the owner, 2026-12-14; a longer one left the icon, which then dropped its press). A touch that goes down
 * within {@code zone} px of the screen's top is watched. As soon as it moves down past the touch slop, more down than
 * sideways, before the long press timeout, the window's views get ACTION_CANCEL ({@link Verdict#CANCEL}) and none of
 * the rest of the gesture ({@link Verdict#SWALLOW}): no tap, no press, no swipe of the home screen. A tap there stays a
 * tap, a sideways swipe still moves the pages, and a long press (the item menu, a drag) is never cut, as the system
 * takes only a swipe made in about that time.
 *
 * <p>The surface under the bar, while it is shown for a while (StatusBarPeek; the owner, 2026-12-14, D-144): from the
 * top of the screen down to {@code surface} px, two bars' height under the bar (see {@link #surface}). A touch that goes
 * down there and moves up or down past the touch slop, more up or down than sideways, before the long press timeout,
 * is the surface's: the window's views get ACTION_CANCEL as above, and {@link #firedAction} says what it asks for, the
 * bar hidden (up) or the notifications (down; the second swipe down, as on the bar itself). Nothing waits: a tap, a long
 * press and a sideways swipe reach the views as they come, as if there were no surface.
 */
final class TopEdgeSwipe {

    /** What the window does with the event. */
    enum Verdict {
        /** Its views get it, as always. */
        PASS,
        /** Its views get ACTION_CANCEL instead, and the gesture is over for them. */
        CANCEL,
        /** Nobody gets it: the rest of a gesture its views were cancelled for. */
        SWALLOW
    }

    /** What a swipe over the surface under a shown status bar asks for. */
    enum Action {
        /** Nothing: the swipe from the top edge is the system's. */
        NONE,
        /** A swipe up: the bar goes at once. */
        HIDE_BAR,
        /** A swipe down: the notifications. */
        OPEN_SHADE
    }

    // MotionEvent's masked actions
    static final int ACTION_DOWN = 0;
    static final int ACTION_UP = 1;
    static final int ACTION_MOVE = 2;
    static final int ACTION_CANCEL = 3;

    /** How many bars' heights the surface under the shown bar is tall. */
    static final int SURFACE_BARS = 2;

    private final int mSlop;
    private final long mLongPressMs;

    private boolean mArmed;
    private boolean mSurfaceArmed;
    private boolean mSwallowing;
    private Action mFired = Action.NONE;
    private float mDownX;
    private float mDownY;
    private long mDownTime;

    /**
     * @param slop        the touch slop, px
     * @param longPressMs the long press timeout
     */
    TopEdgeSwipe(int slop, long longPressMs) {
        mSlop = slop;
        mLongPressMs = longPressMs;
    }

    /** {@link #onTouch(int, float, float, long, int, int)} without the surface under a shown bar. */
    Verdict onTouch(int action, float rawX, float rawY, long eventTime, int zone) {
        return onTouch(action, rawX, rawY, eventTime, zone, 0);
    }

    /**
     * @param action    the event's masked action
     * @param rawX      its place on the screen
     * @param rawY      its place on the screen
     * @param eventTime its time, ms
     * @param zone      at ACTION_DOWN: the height of the top edge the system takes a swipe from, px, or 0 while the
     *                  status bar is shown (nothing is watched there then); ignored for the other actions
     * @param surface   at ACTION_DOWN: the bottom of the surface under a status bar shown for a while, px from the top of
     *                  the screen, or 0 without one; ignored for the other actions
     */
    Verdict onTouch(int action, float rawX, float rawY, long eventTime, int zone, int surface) {
        switch (action) {
            case ACTION_DOWN:
                mSwallowing = false;
                mFired = Action.NONE;
                mArmed = zone > 0 && rawY < zone;
                mSurfaceArmed = !mArmed && surface > 0 && rawY < surface;
                mDownX = rawX;
                mDownY = rawY;
                mDownTime = eventTime;
                return Verdict.PASS;
            case ACTION_MOVE: {
                if (mSwallowing) {
                    return Verdict.SWALLOW;
                }
                float dx = rawX - mDownX;
                float dy = rawY - mDownY;
                if (mSurfaceArmed) {
                    return onSurfaceMove(dx, dy, eventTime);
                }
                if (!mArmed) {
                    return Verdict.PASS;
                }
                if (eventTime - mDownTime > mLongPressMs || dy < -mSlop
                        || (Math.abs(dx) > mSlop && Math.abs(dx) >= dy)) {
                    mArmed = false; // a long press, a sideways swipe or a move up: not the system's swipe
                    return Verdict.PASS;
                }
                if (dy > mSlop && dy > Math.abs(dx)) {
                    mArmed = false;
                    mSwallowing = true;
                    return Verdict.CANCEL;
                }
                return Verdict.PASS;
            }
            case ACTION_UP:
            case ACTION_CANCEL: {
                boolean swallowing = mSwallowing;
                // A fast flick may cross the threshold between the last delivered MOVE and UP.
                float dy = rawY - mDownY;
                boolean reveal = mArmed && action == ACTION_UP && eventTime - mDownTime <= mLongPressMs
                        && dy > mSlop && dy > Math.abs(rawX - mDownX);
                mSwallowing = false;
                mArmed = false;
                mSurfaceArmed = false;
                if (reveal) return Verdict.CANCEL;
                return swallowing ? Verdict.SWALLOW : Verdict.PASS;
            }
            default:
                return mSwallowing ? Verdict.SWALLOW : Verdict.PASS;
        }
    }

    private Verdict onSurfaceMove(float dx, float dy, long eventTime) {
        if (eventTime - mDownTime > mLongPressMs || (Math.abs(dx) > mSlop && Math.abs(dx) >= Math.abs(dy))) {
            mSurfaceArmed = false; // a long press or a sideways swipe: the views' own
            return Verdict.PASS;
        }
        if (Math.abs(dy) > mSlop && Math.abs(dy) > Math.abs(dx)) {
            mSurfaceArmed = false;
            mSwallowing = true;
            mFired = dy < 0 ? Action.HIDE_BAR : Action.OPEN_SHADE;
            return Verdict.CANCEL;
        }
        return Verdict.PASS;
    }

    /** Whether the rest of the gesture is being swallowed. */
    boolean swallowing() {
        return mSwallowing;
    }

    /**
     * What the gesture the window's views were last cancelled for asks for: {@link Action#NONE} for the system's swipe
     * from the top edge, the bar hidden or the notifications for a swipe over the surface under a shown bar.
     */
    Action firedAction() {
        return mFired;
    }

    /**
     * The height of the top edge from which the system takes a swipe down for the status bar, px: its threshold (24 dp
     * in Android) below a camera cutout at the top, and at least the status bar's height.
     *
     * @param statusBarHeight the status bar's height, px
     * @param cutoutTop       the cutout's room at the top of the window, px (0 without one)
     * @param density         the display's density
     */
    static int zone(int statusBarHeight, int cutoutTop, float density) {
        int threshold = Math.round(24 * density);
        return Math.max(statusBarHeight, cutoutTop + threshold);
    }

    /**
     * The bottom of the surface under a status bar shown for a while, px from the top of the screen: the bar itself and
     * {@link #SURFACE_BARS} bars' height under it (the owner: "two status bars high").
     */
    static int surface(int statusBarHeight) {
        return statusBarHeight * (1 + SURFACE_BARS);
    }

    /**
     * The status bar's height for {@link #surface}, px: the room it takes at the top of the window when shown, or the
     * status_bar_height dimension where that is more (or where the window does not say). A bar that clears a camera
     * cutout is taller than the dimension, and the surface was short of two bars with the dimension alone (the A55).
     *
     * @param dimension the status_bar_height dimension, px
     * @param shownTop  the bar's room at the top of the window when shown, px; 0 where the window does not say
     */
    static int barHeight(int dimension, int shownTop) {
        return Math.max(dimension, shownTop);
    }
}
