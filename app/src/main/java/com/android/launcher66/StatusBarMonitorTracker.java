package com.android.launcher66;

/**
 * The state of one gesture seen by the input monitor of a status bar shown for a while (StatusBarPeek, D-144). The monitor
 * sees every touch of the screen, the status bar's own included, and takes none until this says so. Free of android.*
 * so that the rules have a test; the thresholds are those of {@link TopEdgeSwipe}'s surface.
 *
 * <p>The area is the bar and the surface under it, two bars high ({@link TopEdgeSwipe#surface}). A gesture that goes
 * down there and moves up or down past the touch slop, more up or down than sideways, before the long press timeout:
 * <ul>
 *   <li>up, on the bar or under it: {@link Result#PILFER_AND_HIDE}, the bar goes at once;</li>
 *   <li>down under the bar: {@link Result#PILFER_AND_SHADE}, the notifications (the second swipe down);</li>
 *   <li>down on the bar itself: {@link Result#STOP}, the system's own swipe opens the notifications.</li>
 * </ul>
 * A tap, a long press, a sideways swipe and two fingers are left alone ({@link Result#STOP}): the window under the
 * finger gets them from the input dispatcher as if nothing watched. One instance belongs to the monitor's thread.
 */
final class StatusBarMonitorTracker {

    enum Result { NONE, PILFER_AND_HIDE, PILFER_AND_SHADE, STOP }

    static final int ACTION_DOWN = 0;
    static final int ACTION_UP = 1;
    static final int ACTION_MOVE = 2;
    static final int ACTION_CANCEL = 3;
    static final int ACTION_POINTER_DOWN = 5;

    private enum State { IDLE, OBSERVING, DONE }

    private final float mSlop;
    private final long mLongPressMs;

    private State mState = State.IDLE;
    private boolean mOnBar;
    private float mDownX;
    private float mDownY;
    private long mDownTime;

    StatusBarMonitorTracker(float slop, long longPressMs) {
        mSlop = slop;
        mLongPressMs = longPressMs;
    }

    /**
     * @param action        the action with the pointer index masked out (MotionEvent.getActionMasked())
     * @param x             of the first pointer, in the coordinates of the display
     * @param y             likewise
     * @param pointerCount  the number of fingers down
     * @param barBottom     for a DOWN: the bottom of the status bar, px from the top of the screen
     * @param surfaceBottom for a DOWN: the bottom of the surface under it, px; 0 while nothing is watched
     */
    Result onEvent(int action, float x, float y, long timeMs, int pointerCount, int barBottom, int surfaceBottom) {
        if (action == ACTION_DOWN) {
            mState = State.IDLE;
            if (surfaceBottom <= 0 || y >= surfaceBottom) {
                return Result.NONE;
            }
            if (pointerCount > 1) {
                mState = State.DONE;
                return Result.STOP;
            }
            mOnBar = y < barBottom;
            mDownX = x;
            mDownY = y;
            mDownTime = timeMs;
            mState = State.OBSERVING;
            return Result.NONE;
        }
        if (mState != State.OBSERVING) {
            return Result.NONE;
        }
        if (pointerCount > 1 || action == ACTION_POINTER_DOWN) {
            mState = State.DONE;
            return Result.STOP;
        }
        switch (action) {
            case ACTION_MOVE: {
                float dx = x - mDownX;
                float dy = y - mDownY;
                if (timeMs - mDownTime > mLongPressMs || (Math.abs(dx) > mSlop && Math.abs(dx) >= Math.abs(dy))) {
                    mState = State.DONE; // a long press or a sideways swipe: not the surface's
                    return Result.STOP;
                }
                if (Math.abs(dy) > mSlop && Math.abs(dy) > Math.abs(dx)) {
                    mState = State.DONE;
                    if (dy < 0) {
                        return Result.PILFER_AND_HIDE;
                    }
                    // Down over the bar itself: the system's own swipe, which opens the notifications
                    return mOnBar ? Result.STOP : Result.PILFER_AND_SHADE;
                }
                return Result.NONE;
            }
            case ACTION_UP:
            case ACTION_CANCEL:
                // A lift without a swipe is a tap; whatever it was, the gesture is over
                mState = State.DONE;
                return Result.STOP;
            default:
                return Result.NONE;
        }
    }
}
