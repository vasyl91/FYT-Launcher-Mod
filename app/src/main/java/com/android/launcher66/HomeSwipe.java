package com.android.launcher66;

/**
 * The course of one touch on the home screen as a swipe ({@link HomeGestures}): when it becomes a gesture, when it
 * fires, and when it can no longer be one.
 *
 * <p>The rules (the owner on the A55, 2026-11-27: a swipe down sometimes fired during a long press, and the drawer came
 * only when the finger was lifted):
 * <ul>
 *   <li>A touch is armed when it goes down where a gesture may start ({@link HomeGesture#mayStart}) and a gesture is
 *       on. It is disarmed for good by {@link #cancel()} (a drag began) and when the long press timeout has passed
 *       before the touch became a gesture: by then the touch is a long press, of an icon (a drag) or of the
 *       empty space (the overview), and a move after it is not a swipe.</li>
 *   <li>It becomes a gesture ({@link Step#TAKE}) when it has moved past the touch slop and steeper than
 *       {@link HomeGesture#MIN_ANGLE_DEG}, or as clearly to the side ({@link DrawerTabGeometry#sideways}), before the
 *       long press timeout. Which of the two it is stays so. A direction that is not on leaves the rest of
 *       the touch with its original target.</li>
 *   <li>It fires as soon as it is long enough, on the move that reaches {@link HomeGesture#MIN_DISTANCE_SHARE} of the
 *       screen's shorter side, in a direction whose setting is on; not when the finger is lifted. A short fast flick
 *       fires when the finger is lifted, by its speed ({@link HomeGesture#classify}).</li>
 *   <li>It fires once per touch; the rest of the touch is still the gesture's, so the pages do not move.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class HomeSwipe {

    /** What a step of the touch did. A direction has a bit, for a set of them. */
    enum Step {
        NONE(0), TAKE(0), UP(1), DOWN(2), LEFT(4), RIGHT(8);

        final int bit;

        Step(int bit) {
            this.bit = bit;
        }
    }

    private final int mSlopPx;
    private final long mLongPressMs;

    private boolean mArmed;
    private boolean mTaking;
    private boolean mFired;
    private int mOn;
    private boolean mSideways;
    private boolean mDrawer;
    private long mDownTime;
    private float mDownX;
    private float mDownY;
    private int mShortSidePx;

    HomeSwipe(int slopPx, long longPressMs) {
        mSlopPx = slopPx;
        mLongPressMs = longPressMs;
    }

    /**
     * The touch went down.
     *
     * @param on the directions of the gestures that may start there, a set of {@link Step#bit}
     */
    void down(long time, float x, float y, int on, int shortSidePx) {
        mArmed = on != 0;
        mTaking = false;
        mFired = false;
        mOn = on;
        mSideways = false;
        mDrawer = false;
        mDownTime = time;
        mDownX = x;
        mDownY = y;
        mShortSidePx = shortSidePx;
    }

    /** A second touch during opening can only pull the drawer down, even if notifications are off. */
    void downOnDrawer(long time, float x, float y) {
        down(time, x, y, Step.DOWN.bit, 0);
        mDrawer = true;
    }

    /** A move: {@link Step#TAKE} when the touch becomes a gesture, its direction when it fires, else NONE. */
    Step move(long time, float x, float y) {
        float dx = x - mDownX;
        float dy = y - mDownY;
        if (!mTaking) {
            if (!mArmed) {
                return Step.NONE;
            }
            boolean sideways = DrawerTabGeometry.sideways(dx, dy, mSlopPx);
            if (time - mDownTime >= mLongPressMs || mDrawer && sideways) {
                mArmed = false;
                return Step.NONE;
            }
            if (mDrawer) {
                if (dy < -mSlopPx) mArmed = false;
                mTaking = DrawerSwipeDismiss.startsFollow(dx, dy, mSlopPx);
                return mTaking ? Step.TAKE : Step.NONE;
            }
            if (sideways || Math.abs(dy) > mSlopPx && HomeGesture.steep(dx, dy)) {
                mSideways = sideways;
                if ((mOn & direction(sideways ? dx < 0f : dy < 0f).bit) == 0) {
                    mArmed = false;
                    return Step.NONE;
                }
                mTaking = true;
                Step fired = fire(dx, dy, 0f);
                return fired == Step.NONE ? Step.TAKE : fired;
            }
            return Step.NONE;
        }
        return mDrawer ? Step.NONE : fire(dx, dy, 0f);
    }

    /** The finger is lifted, at a speed along the way of the gesture: its direction when a short fast flick fires now, else NONE. */
    Step up(float x, float y, float speedDpPerS) {
        Step step = Step.NONE;
        if (mTaking && !mDrawer) {
            step = fire(x - mDownX, y - mDownY, speedDpPerS);
        }
        reset();
        return step;
    }

    /** The touch can no longer be a gesture: a drag began, or it was cancelled. */
    void cancel() {
        reset();
    }

    /** Whether the touch is a gesture now (the pages leave it alone). */
    boolean taking() {
        return mTaking;
    }

    /** Whether the gesture goes to the side, not up or down. */
    boolean sideways() {
        return mSideways;
    }

    boolean onDrawer() {
        return mDrawer;
    }

    /** Whether the touch may still become a gesture. */
    boolean armed() {
        return mArmed;
    }

    /** Whether it has fired in this touch. */
    boolean fired() {
        return mFired;
    }

    /** Of the two directions of this touch the one towards the screen's top or left, or the other. */
    private Step direction(boolean first) {
        if (mSideways) return first ? Step.LEFT : Step.RIGHT;
        return first ? Step.UP : Step.DOWN;
    }

    private Step fire(float dx, float dy, float speedDpPerS) {
        // To the side the same rules hold with the two ways exchanged
        HomeGesture.Result result = mSideways ? HomeGesture.classify(dy, dx, mShortSidePx, speedDpPerS)
                : HomeGesture.classify(dx, dy, mShortSidePx, speedDpPerS);
        if (mFired || result == HomeGesture.Result.NONE) {
            return Step.NONE;
        }
        Step direction = direction(result == HomeGesture.Result.UP);
        if ((mOn & direction.bit) == 0) {
            return Step.NONE;
        }
        mFired = true;
        return direction;
    }

    private void reset() {
        mArmed = false;
        mTaking = false;
    }
}
