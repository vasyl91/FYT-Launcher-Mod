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
 *   <li>The drawer's own opening and closing do the work (Launcher.showAllApps, closeAllAppsBySwipe): their state
 *       changes come at the start, as before (the home screen goes at once under the drawer coming up, D-132, and comes
 *       back as the drawer goes down, D-133), and their animations are held there and moved by the finger
 *       ({@link Host}), one to one: the drawer's top follows the finger ({@link SwipeFollow}).</li>
 *   <li>When the finger is lifted it goes the way the finger was still going (SwipeFollow.completes); a finger that
 *       stopped leaves it to the gesture's own rule for far enough (the home screen's swipe up, HomeGesture; the
 *       drawer's swipe down, DrawerSwipeDismiss, both on the screen's coordinates): then the drawer goes on to where the
 *       gesture aimed; else it goes back. Going back starts the other of the two, held at
 *       the drawer's place, so the state is right when it ends.</li>
 *   <li>The rest of the way takes its share of {@link SwipeFollow#FULL_SETTLE_MS}, decelerating.</li>
 *   <li>Where another change takes the drawer (Back, the home button), the finger lets it go: the other change is the
 *       one that counts.</li>
 * </ul>
 * Main thread only.
 */
final class DrawerDrag {

    private static final String TAG = "DrawerDrag";

    /** The drawer's opening and closing, held where the finger puts them (the Launcher). */
    interface Host {
        /**
         * Starts the drawer's opening, its animation held at {@code open} (0 at the bottom, unseen; 1 open).
         *
         * @param fresh from the home screen: the drawer at its first page and the top of its list, as an opening from a
         *              swipe; false for the drawer the finger took down and brings back
         * @return false when it cannot open now
         */
        boolean holdOpen(float open, boolean fresh);

        /** Starts the drawer's closing, its animation held at {@code open}; false when it cannot close now. */
        boolean holdClose(float open);

        /** Puts the held animation at {@code open}; false when another change took the drawer. */
        boolean showAt(float open);

        /** Ends the held animation where the finger let it settle: its own end runs (the drawer open, or gone). */
        void finishHeld();
    }

    private enum Phase { IDLE, FOLLOWING, SETTLING }

    private final Host mHost;
    private final float mDirectionPxPerS;

    private Phase mPhase = Phase.IDLE;
    private SwipeFollow mFollow;
    /** Whether the held animation is the opening (else the closing). */
    private boolean mHeldOpens;
    /** Whether the gesture aims at the drawer open (a swipe up on the home screen) or closed (a swipe down on it). */
    private boolean mAimsOpen;
    private ValueAnimator mSettle;

    /** @param directionPxPerS the finger's speed at the lift from which its direction decides (SwipeFollow.completes) */
    DrawerDrag(Host host, float directionPxPerS) {
        mHost = host;
        mDirectionPxPerS = directionPxPerS;
    }

    /** Whether the finger moves the drawer, or it settles. */
    boolean active() {
        return mPhase != Phase.IDLE;
    }

    /** Whether the finger moves the drawer now. */
    boolean following() {
        return mPhase == Phase.FOLLOWING;
    }

    /**
     * Starts moving the drawer with the finger at {@code rawY}.
     *
     * @param fromOpen whether the drawer is open now (a swipe down takes it down) or not (a swipe up brings it)
     * @param lengthPx how far the drawer goes from closed to open: the screen's height
     * @return false when it cannot: the gesture does what it did before
     */
    boolean begin(boolean fromOpen, float rawY, long time, int lengthPx) {
        if (mPhase != Phase.IDLE || lengthPx <= 0) {
            return false;
        }
        boolean held = fromOpen ? mHost.holdClose(1f) : mHost.holdOpen(0f, true);
        if (!held) {
            return false;
        }
        mFollow = new SwipeFollow(rawY, time, fromOpen ? 1f : 0f, lengthPx, false);
        mHeldOpens = !fromOpen;
        mAimsOpen = !fromOpen;
        mPhase = Phase.FOLLOWING;
        Log.i(TAG, "The drawer follows the finger: " + (fromOpen ? "down" : "up"));
        return true;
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

    /**
     * The gesture ended. Lifted, the drawer goes the way the finger was still going, or where the gesture aimed when the
     * finger stopped and {@code farEnough} (the gesture's own rule for a swipe long or fast enough); else, and when the
     * gesture was cancelled, it goes back.
     */
    void end(float rawY, long time, boolean lifted, boolean farEnough) {
        if (mPhase != Phase.FOLLOWING) {
            return;
        }
        mFollow.move(rawY, time);
        // Up is toward the drawer open
        float towardOpen = -mFollow.velocityPxPerS();
        float towardAim = mAimsOpen ? towardOpen : -towardOpen;
        boolean reaches = lifted && SwipeFollow.completes(farEnough, towardAim, mDirectionPxPerS);
        boolean open = mAimsOpen == reaches;
        Log.d(TAG, "The finger let the drawer go at " + Math.round(mFollow.position() * 100) + " % (far enough "
                + farEnough + ", " + Math.round(towardOpen) + " px/s up): it settles " + (open ? "open" : "closed"));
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
        float from = mFollow.position();
        if (open != mHeldOpens) {
            // Back the other way: the other change, held at the drawer's place, so that the state is right at its end
            boolean held = open ? mHost.holdOpen(from, false) : mHost.holdClose(from);
            if (!held) {
                Log.w(TAG, "The drawer could not go back " + (open ? "up" : "down") + ": left to its own change");
                mPhase = Phase.IDLE;
                return;
            }
            mHeldOpens = open;
        }
        mPhase = Phase.SETTLING;
        long duration = mFollow.settleMs(open);
        if (duration <= 0L) {
            finish(open);
            return;
        }
        ValueAnimator settle = ValueAnimator.ofFloat(from, open ? 1f : 0f);
        settle.setDuration(duration);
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
            mHost.finishHeld();
        }
    }
}
