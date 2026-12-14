package com.android.launcher66;

/**
 * A swipe down from the top edge of the screen while the launcher hides the status bar ("Show notification bar" off)
 * is the system's: it brings the bar (SystemBarRules). The launcher's views under the finger must not take it as
 * theirs. Since the page takes the whole height, the first row of icons lies where that swipe starts, and a short swipe
 * stayed on one icon and opened its app like a tap (the owner, 2026-12-14; a longer one left the icon, which then
 * dropped its press). Pure Java, so that it has a test; one instance serves one window, one gesture at a time.
 *
 * <p>The rule: a touch that goes down within {@code zone} px of the screen's top while the bar is hidden is watched. As
 * soon as it moves down past the touch slop, more down than sideways, before the long press timeout, the window's views
 * get ACTION_CANCEL ({@link Verdict#CANCEL}) and none of the rest of the gesture ({@link Verdict#SWALLOW}): no tap, no
 * press, no swipe of the home screen. A tap there stays a tap, a sideways swipe still moves the pages, and a long press
 * (the item menu, a drag) is never cut, as the system takes only a swipe made in about that time.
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

    // MotionEvent's masked actions
    static final int ACTION_DOWN = 0;
    static final int ACTION_UP = 1;
    static final int ACTION_MOVE = 2;
    static final int ACTION_CANCEL = 3;

    private final int mSlop;
    private final long mLongPressMs;

    private boolean mArmed;
    private boolean mSwallowing;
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

    /**
     * @param action    the event's masked action
     * @param rawX      its place on the screen
     * @param rawY      its place on the screen
     * @param eventTime its time, ms
     * @param zone      at ACTION_DOWN: the height of the top edge the system takes a swipe from, px, or 0 while the
     *                  status bar is shown (nothing is watched then); ignored for the other actions
     */
    Verdict onTouch(int action, float rawX, float rawY, long eventTime, int zone) {
        switch (action) {
            case ACTION_DOWN:
                mSwallowing = false;
                mArmed = zone > 0 && rawY < zone;
                mDownX = rawX;
                mDownY = rawY;
                mDownTime = eventTime;
                return Verdict.PASS;
            case ACTION_MOVE:
                if (mSwallowing) {
                    return Verdict.SWALLOW;
                }
                if (!mArmed) {
                    return Verdict.PASS;
                }
                float dx = rawX - mDownX;
                float dy = rawY - mDownY;
                if (eventTime - mDownTime > mLongPressMs || Math.abs(dx) > mSlop || dy < -mSlop) {
                    mArmed = false; // a long press, a sideways swipe or a move up: not the system's swipe
                    return Verdict.PASS;
                }
                if (dy > mSlop && dy > Math.abs(dx)) {
                    mArmed = false;
                    mSwallowing = true;
                    return Verdict.CANCEL;
                }
                return Verdict.PASS;
            case ACTION_UP:
            case ACTION_CANCEL: {
                boolean swallowing = mSwallowing;
                mSwallowing = false;
                mArmed = false;
                return swallowing ? Verdict.SWALLOW : Verdict.PASS;
            }
            default:
                return mSwallowing ? Verdict.SWALLOW : Verdict.PASS;
        }
    }

    /** Whether the rest of the gesture is being swallowed. */
    boolean swallowing() {
        return mSwallowing;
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
}
