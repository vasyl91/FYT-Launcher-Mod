package com.android.launcher66;

/**
 * Something that follows the finger up and down, as fast as the finger moves, between two states: the status bar
 * hidden or shown (StatusBarDrag), the app drawer closed or open. When the finger is lifted it settles in one of them
 * with the rest of a standard animation (the owner, 2026-12-15: "without lifting the finger the user moves the bar in
 * and out at the finger's speed; the standard animation goes on once the finger is lifted").
 *
 * <p>The rules:
 * <ul>
 *   <li>Its position is a share of the way, 0 in one state and 1 in the other ({@link #position}). The finger's travel
 *       since the start, over the way's length in px, moves it one to one, both ways, within 0..1: a finger that goes
 *       back brings it back in the same gesture.</li>
 *   <li>The status bar uses {@link #settlesAtOne} with its own speed threshold. The drawer uses
 *       {@link #completes} with its own release speed and a strict halfway threshold.</li>
 *   <li>The rest of the way takes its share of {@link #FULL_SETTLE_MS} ({@link #settleMs}).</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class SwipeFollow {

    /** How long the whole way takes when it settles, ms: about a standard insets animation. */
    static final long FULL_SETTLE_MS = 250L;
    /** Status bar direction threshold in dp/s. */
    static final float DIRECTION_DP_PER_S = 150f;
    /** How far back the finger's speed at the end is measured, ms. */
    static final long VELOCITY_WINDOW_MS = 100L;
    // About two frames at 60 Hz. A slower lead-in must not dilute a flick at lift-off.
    private static final long DRAWER_WINDOW_MS = 32L;

    private static final int SAMPLES = 20;

    private final float mStartY;
    private final float mStartPosition;
    private final float mLengthPx;
    private final int mDirection;
    private float mPosition;

    private final float[] mSampleY = new float[SAMPLES];
    private final long[] mSampleTime = new long[SAMPLES];
    private int mSampleCount;
    private int mSampleNext;

    /**
     * @param startY        the finger's place at the start, px on the screen
     * @param time          its time, ms
     * @param startPosition the position at the start, 0 or 1
     * @param lengthPx      the way's length, px: how far the finger goes from one state to the other
     * @param downToOne     whether a move down goes toward 1 (the status bar: 1 is shown) or a move up (the drawer: 1
     *                      is open)
     */
    SwipeFollow(float startY, long time, float startPosition, float lengthPx, boolean downToOne) {
        mStartY = startY;
        mStartPosition = clamp(startPosition);
        mLengthPx = Math.max(1f, lengthPx);
        mDirection = downToOne ? 1 : -1;
        mPosition = mStartPosition;
        sample(startY, time);
    }

    /** The finger moved to {@code y} at {@code time}; returns the new position. */
    float move(float y, long time) {
        mPosition = clamp(mStartPosition + mDirection * (y - mStartY) / mLengthPx);
        sample(y, time);
        return mPosition;
    }

    /** The short bar can travel much less than the finger. Ignore excess travel at either stop. */
    float moveBar(float y, long time) {
        float last = mSampleY[(mSampleNext - 1 + SAMPLES) % SAMPLES];
        mPosition = clamp(mPosition + (y - last) / mLengthPx);
        sample(y, time);
        return mPosition;
    }

    void barAt(boolean shown) {
        mPosition = shown ? 1f : 0f;
    }

    /** The share of the way the thing has come, 0..1. */
    float position() {
        return mPosition;
    }

    /**
     * Whether it settles at 1 when the finger is lifted now: a finger still moving at the end, at {@code directionPxPerS}
     * or faster, decides by its direction; else the position does, from the half way.
     *
     * @param directionPxPerS the speed from which the direction decides, px a second ({@link #DIRECTION_DP_PER_S} at the
     *                        screen's density)
     */
    boolean settlesAtOne(float directionPxPerS) {
        float towardOne = mDirection * velocityPxPerS();
        if (Math.abs(towardOne) >= directionPxPerS) {
            return towardOne > 0f;
        }
        return mPosition >= 0.5f;
    }

    /**
     * Whether a gesture with a rule of its own for "far enough" reaches where it aimed: a finger still on its way at the
     * end ({@code directionPxPerS} or faster) toward the aim reaches it, and one on its way back does not, whatever the
     * rule says; a finger that stopped leaves it to the rule.
     *
     * @param speedTowardAim  the finger's speed at the end toward where the gesture aimed, px a second
     * @param directionPxPerS the gesture-specific fling threshold in px/s
     */
    static boolean completes(boolean farEnough, float speedTowardAim, float directionPxPerS) {
        if (speedTowardAim >= directionPxPerS) {
            return true;
        }
        if (speedTowardAim <= -directionPxPerS) {
            return false;
        }
        return farEnough;
    }

    /** How long the rest of the way to the state it settles in takes, ms. */
    long settleMs(boolean atOne) {
        float rest = atOne ? 1f - mPosition : mPosition;
        return Math.round(FULL_SETTLE_MS * rest);
    }

    /**
     * The finger's speed at the end, px a second, positive downward: over the last {@link #VELOCITY_WINDOW_MS} of its
     * moves; 0 when they took no time.
     */
    float velocityPxPerS() {
        return velocityPxPerS(false);
    }

    float drawerVelocityPxPerS() {
        return velocityPxPerS(true);
    }

    private float velocityPxPerS(boolean drawer) {
        if (mSampleCount < 2) {
            return 0f;
        }
        int newest = (mSampleNext - 1 + SAMPLES) % SAMPLES;
        int last = newest;
        int first = last;
        for (int i = 1; i < mSampleCount; i++) {
            int index = (newest - i + SAMPLES) % SAMPLES;
            long age = mSampleTime[newest] - mSampleTime[index];
            if (age > VELOCITY_WINDOW_MS) {
                break;
            }
            if (drawer) {
                // UP often repeats the last MOVE. Ignore a brief duplicate, but count a pause.
                if (first == last && mSampleY[index] == mSampleY[last]) {
                    if (age > DRAWER_WINDOW_MS) return 0f;
                    last = first = index;
                    continue;
                }
                // Keep one interval for sparse events (including a DOWN followed only by UP).
                if (mSampleTime[last] - mSampleTime[index] > DRAWER_WINDOW_MS
                        && mSampleTime[first] < mSampleTime[last]) break;
            }
            first = index;
        }
        long dt = mSampleTime[last] - mSampleTime[first];
        if (dt <= 0L) {
            return 0f;
        }
        return (mSampleY[last] - mSampleY[first]) * 1000f / dt;
    }

    private void sample(float y, long time) {
        mSampleY[mSampleNext] = y;
        mSampleTime[mSampleNext] = time;
        mSampleNext = (mSampleNext + 1) % SAMPLES;
        mSampleCount = Math.min(SAMPLES, mSampleCount + 1);
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
