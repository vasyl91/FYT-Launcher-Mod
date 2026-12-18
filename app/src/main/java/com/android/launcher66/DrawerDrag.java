package com.android.launcher66;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.util.Log;
import android.view.animation.DecelerateInterpolator;

/**
 * The app drawer moved by the finger (the owner, 2026-12-15, D-145): a swipe up on the home screen brings it up as fast
 * as the finger moves, and a swipe down on it, with its list at the top, takes it down; a finger that goes back brings it
 * back in the same gesture. When the finger is lifted it settles open or closed with a gentle animation; a drawer the
 * finger brought back up stays open (the owner).
 *
 * <p>The rules:
 * <ul>
 *   <li>One host transition owns the whole gesture, including reversals and settling (D-147).</li>
 *   <li>A slow drag must cross halfway. A fling in either direction wins at release.</li>
 *   <li>Even a short return gets several frames to decelerate.</li>
 *   <li>Where another change takes the drawer (Back, the home button), the finger lets it go: the other change is the
 *       one that counts.</li>
 * </ul>
 * Main thread only.
 */
final class DrawerDrag {

    private static final String TAG = "DrawerDrag";
    private static final long MIN_SETTLE_MS = 90L;

    interface Host {
        boolean start(boolean fromOpen);
        /** Take over an opening while it settles or waits for its last frame. */
        float takeOpening();
        boolean showAt(float open);
        void whenReady(boolean target, Runnable settle);
        void finish(boolean open);
    }

    private enum Phase { IDLE, FOLLOWING, SETTLING }

    private final Host mHost;
    private final float mDirectionPxPerS;

    private Phase mPhase = Phase.IDLE;
    private SwipeFollow mFollow;
    private boolean mFromOpen;
    private ValueAnimator mSettle;
    private boolean settlingOpen;

    DrawerDrag(Host host, float density) {
        mHost = host;
        mDirectionPxPerS = DrawerSwipeDismiss.FLING_SPEED_DP * density;
    }

    /** Whether the finger moves the drawer, or it settles. */
    boolean active() {
        return mPhase != Phase.IDLE;
    }

    /** Whether the finger moves the drawer now. */
    boolean following() {
        return mPhase == Phase.FOLLOWING;
    }

    /** Includes the wait for the first frame, before the animator itself exists. */
    boolean opening() {
        return mPhase == Phase.SETTLING && settlingOpen;
    }

    /**
     * Starts moving the drawer with the finger at {@code rawY}.
     *
     * @param fromOpen whether the drawer is open now (a swipe down takes it down) or not (a swipe up brings it)
     * @param lengthPx how far the drawer goes from closed to open: the screen's height
     * @return false when it cannot: the gesture does what it did before
     */
    boolean begin(boolean fromOpen, float rawY, long time, int lengthPx) {
        if (lengthPx <= 0 || following()) return false;
        if (mPhase == Phase.SETTLING && (!fromOpen || !settlingOpen)) return false;
        float start = fromOpen ? mHost.takeOpening() : -1f;
        if (start >= 0f) {
            cancel(); // Suppress the animator's end action before replacing the gesture.
        } else {
            if (mPhase != Phase.IDLE || !mHost.start(fromOpen)) return false;
            start = fromOpen ? 1f : 0f;
        }
        mFollow = new SwipeFollow(rawY, time, start, lengthPx, false);
        mFromOpen = fromOpen;
        mPhase = Phase.FOLLOWING;
        Log.i(TAG, "The drawer follows the finger: " + (fromOpen ? "down" : "up"));
        return true;
    }

    /** A recognised swipe whose stream could not be followed from the start. */
    void animate(boolean fromOpen) {
        if (begin(fromOpen, 0f, 0L, 1)) {
            settle(!fromOpen);
        }
    }

    /** Batched samples contribute to release speed without redrawing intermediate frames. */
    void history(android.view.MotionEvent event) {
        if (following()) DrawerSwipeDismiss.history(mFollow, event);
    }

    /** The finger moved. */
    void move(float rawY, long time) {
        if (mPhase != Phase.FOLLOWING) {
            return;
        }
        if (!mHost.showAt(mFollow.move(rawY, time))) {
            lost();
        }
    }

    /** Screen coordinates throughout, including the last sample. A cancel always restores the origin. */
    void end(float rawY, long time, boolean lifted) {
        if (mPhase != Phase.FOLLOWING) {
            return;
        }
        // A synthetic CANCEL may carry the origin or no coordinates. Settle from the last drawn position.
        float position = lifted ? mFollow.move(rawY, time) : mFollow.position();
        float towardOpen = -mFollow.drawerVelocityPxPerS();
        boolean open = lifted ? DrawerSwipeDismiss.settlesOpen(position, mFromOpen, towardOpen, mDirectionPxPerS)
                : mFromOpen;
        String reason = !lifted ? "cancel" : Math.abs(towardOpen) >= mDirectionPxPerS ? "fling" : "halfway";
        Log.d(TAG, "Released at " + Math.round(position * 100) + "%, " + Math.round(towardOpen)
                + " px/s up, " + reason + " -> " + (open ? "open" : "closed"));
        settle(open);
    }

    /** Lets the drawer go where it is: another change took it. */
    void cancel() {
        if (mPhase == Phase.IDLE) {
            return;
        }
        mPhase = Phase.IDLE;
        if (mSettle != null) {
            ValueAnimator settle = mSettle;
            mSettle = null;
            settle.cancel();
        }
    }

    private void lost() {
        Log.i(TAG, "Another change took the drawer from the finger");
        cancel();
    }

    private void settle(boolean open) {
        mPhase = Phase.SETTLING;
        settlingOpen = open;
        SwipeFollow gesture = mFollow;
        mHost.whenReady(open, () -> {
            if (mPhase == Phase.SETTLING && mFollow == gesture) animateRest(open);
        });
    }

    private void animateRest(boolean open) {
        float from = mFollow.position();
        long duration = mFollow.settleMs(open);
        if (duration <= 0L) {
            finish(open);
            return;
        }
        ValueAnimator settle = ValueAnimator.ofFloat(from, open ? 1f : 0f);
        settle.setDuration(Math.max(MIN_SETTLE_MS, duration));
        settle.setInterpolator(new DecelerateInterpolator());
        settle.addUpdateListener(animation -> {
            if (mSettle == animation && !mHost.showAt((float) animation.getAnimatedValue())) {
                lost();
            }
        });
        settle.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (mSettle == animation) {
                    mSettle = null;
                    finish(open);
                }
            }
        });
        mSettle = settle;
        settle.start();
    }

    private void finish(boolean open) {
        if (mPhase != Phase.SETTLING) {
            return;
        }
        mPhase = Phase.IDLE;
        if (mHost.showAt(open ? 1f : 0f)) {
            mHost.finish(open);
        }
    }
}
