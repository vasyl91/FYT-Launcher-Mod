package com.android.launcher66;

/**
 * The course of a touch of two fingers on the pages ({@link HomeGestures}): a swipe up or down, a pinch or a rotation.
 *
 * <p>The rules:
 * <ul>
 *   <li>Everything counts from where the fingers were when the second one came down.</li>
 *   <li>The fingers go together when they move the same way and the slower one makes at least half the way of the faster
 *       one. Only then they can swipe, and only else they can pinch or turn: a finger that leads in a swipe turns nothing,
 *       and a thumb that rests is no obstacle to a pinch.</li>
 *   <li>The touch belongs to the gesture as soon as the fingers move ({@link #taking}), so that no page moves along. Two
 *       that go to the side together turn the pages as before, and two that only tap are left to what is under them.</li>
 *   <li>The first of these ends it, whether it has an action or not: a swipe of {@link HomeGesture#MIN_DISTANCE_SHARE} of
 *       the screen's shorter side, a distance between the fingers {@link #SPREAD} times as long or as short, a turn of
 *       {@link #TURN_DEG}.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class TwoFingerGesture {

    /** A pinch out makes the distance between the fingers this many times longer, a pinch in this many times shorter. */
    static final double SPREAD = 1.25;
    static final double TURN_DEG = 30.0;

    /** What it can end in. */
    static final GestureInput[] RESULTS = {GestureInput.TWO_FINGER_SWIPE_UP, GestureInput.TWO_FINGER_SWIPE_DOWN,
            GestureInput.PINCH_IN, GestureInput.PINCH_OUT, GestureInput.ROTATE_COUNTERCLOCKWISE, GestureInput.ROTATE_CLOCKWISE};

    private final int mSlopPx;
    private boolean mArmed;
    private boolean mTaking;
    private float mX1;
    private float mY1;
    private float mX2;
    private float mY2;
    private int mShortSidePx;

    TwoFingerGesture(int slopPx) {
        mSlopPx = slopPx;
    }

    /** The second finger came down. */
    void down(float x1, float y1, float x2, float y2, int shortSidePx) {
        mArmed = true;
        mTaking = false;
        mX1 = x1;
        mY1 = y1;
        mX2 = x2;
        mY2 = y2;
        mShortSidePx = shortSidePx;
    }

    /** The fingers moved: the gesture this ends in, null while there is none. */
    GestureInput move(float x1, float y1, float x2, float y2) {
        if (!mArmed) return null;
        float dx1 = x1 - mX1, dy1 = y1 - mY1, dx2 = x2 - mX2, dy2 = y2 - mY2;
        double way1 = Math.hypot(dx1, dy1), way2 = Math.hypot(dx2, dy2);
        // Both ways, not the longer one: whether the fingers go together shows once the second one moves too
        if (!mTaking && way1 + way2 <= 2 * mSlopPx) return null;
        boolean together = dx1 * dx2 + dy1 * dy2 > 0f && 2 * Math.min(way1, way2) >= Math.max(way1, way2);
        float dx = (dx1 + dx2) / 2f, dy = (dy1 + dy2) / 2f;
        if (!mTaking && together && !HomeGesture.steep(dx, dy)) {
            end();
            return null;
        }
        mTaking = true;
        GestureInput gesture = together ? swipe(dx, dy) : pinchOrTurn(x2 - x1, y2 - y1);
        if (gesture != null) end();
        return gesture;
    }

    private GestureInput swipe(float dx, float dy) {
        return switch (HomeGesture.classify(dx, dy, mShortSidePx, 0f)) {
            case UP -> GestureInput.TWO_FINGER_SWIPE_UP;
            case DOWN -> GestureInput.TWO_FINGER_SWIPE_DOWN;
            case NONE -> null;
        };
    }

    /** @param x from the first finger to the second one now */
    private GestureInput pinchOrTurn(float x, float y) {
        float x0 = mX2 - mX1, y0 = mY2 - mY1;
        double spread = Math.log(Math.hypot(x, y) / Math.hypot(x0, y0)) / Math.log(SPREAD);
        // The angle between the two lines; y grows downward, so a positive one is clockwise
        double turn = Math.toDegrees(Math.atan2(x0 * y - y0 * x, x0 * x + y0 * y)) / TURN_DEG;
        // One move can pass both: the one further past its threshold is meant
        if (Math.abs(spread) >= 1 && Math.abs(spread) >= Math.abs(turn)) {
            return spread > 0 ? GestureInput.PINCH_OUT : GestureInput.PINCH_IN;
        }
        if (Math.abs(turn) >= 1) return turn > 0 ? GestureInput.ROTATE_CLOCKWISE : GestureInput.ROTATE_COUNTERCLOCKWISE;
        return null;
    }

    /** Nothing more comes of this touch: a finger left, a third one came, or the gesture is over. */
    void end() {
        mArmed = false;
    }

    void reset() {
        mArmed = false;
        mTaking = false;
    }

    /** Whether the rest of the touch is watched: it may still end in a gesture, or belongs to one. */
    boolean active() {
        return mArmed || mTaking;
    }

    /** Whether the touch belongs to the gesture: nothing under the fingers gets it. */
    boolean taking() {
        return mTaking;
    }
}
