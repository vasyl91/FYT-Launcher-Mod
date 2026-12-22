package com.android.launcher66;

/**
 * Which touches of a shown status bar page the home screen ("Status bar swipe detection", StatusBarSwipeDetector), as an
 * input monitor sees them. Plain Java, so that the rules have a test; one instance belongs to the monitor's thread.
 *
 * <p>The rules (the owner on the 7862, 2026-12-22: the area took every touch, and what lay under it got no taps):
 * <ul>
 *   <li>Only one finger that goes down inside the area and moves sideways past the touch slop, more sideways than up or
 *       down, before the long press timeout, is a swipe between the screens. Its pointers are then taken from the
 *       window below, once ({@link Step#TAKE}), and the rest of it moves the pages ({@link Step#FOLLOW}).</li>
 *   <li>A tap, a long press, a swipe down (the notifications) or up and a second finger are {@link Step#PASS}: they
 *       reach the window below as if nothing watched, and the touch cannot become a swipe any more.</li>
 * </ul>
 */
final class StatusBarPageGate {

    enum Step { PASS, TAKE, FOLLOW }

    private final int mSlop;
    private final long mLongPressMs;
    private final int mLeft;
    private final int mTop;
    private final int mRight;
    private final int mBottom;

    private boolean mArmed;
    private boolean mTaken;
    private float mDownX;
    private float mDownY;
    private long mDownTime;

    /** The area is in the coordinates of the display; the right and the bottom are outside it. */
    StatusBarPageGate(int left, int top, int right, int bottom, int slop, long longPressMs) {
        mLeft = left;
        mTop = top;
        mRight = right;
        mBottom = bottom;
        mSlop = slop;
        mLongPressMs = longPressMs;
    }

    /** @param action the event's masked action, as MotionEvent has them (TopEdgeSwipe) */
    Step onEvent(int action, float x, float y, long time, int fingers) {
        if (action == TopEdgeSwipe.ACTION_DOWN) {
            mTaken = false;
            mArmed = fingers == 1 && x >= mLeft && x < mRight && y >= mTop && y < mBottom;
            mDownX = x;
            mDownY = y;
            mDownTime = time;
            return Step.PASS;
        }
        if (mTaken) {
            if (action == TopEdgeSwipe.ACTION_UP || action == TopEdgeSwipe.ACTION_CANCEL) mTaken = false;
            return Step.FOLLOW;
        }
        if (!mArmed) return Step.PASS;
        if (action != TopEdgeSwipe.ACTION_MOVE || fingers != 1 || time - mDownTime >= mLongPressMs) {
            mArmed = false;
            return Step.PASS;
        }
        float dx = Math.abs(x - mDownX);
        float dy = Math.abs(y - mDownY);
        if (Math.max(dx, dy) <= mSlop) return Step.PASS;
        mArmed = false;
        mTaken = dx > dy;
        return mTaken ? Step.TAKE : Step.PASS;
    }
}
