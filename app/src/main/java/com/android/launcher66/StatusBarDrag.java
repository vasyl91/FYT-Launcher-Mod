package com.android.launcher66;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Insets;
import android.os.Build;
import android.os.CancellationSignal;
import android.util.Log;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsAnimationControlListener;
import android.view.WindowInsetsAnimationController;
import android.view.WindowInsetsController;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.RequiresApi;

import java.util.concurrent.Executor;

/**
 * The status bar the user hides, moved by the finger (the owner, 2026-12-15): it comes down and goes up as fast as the
 * finger moves, both ways in one gesture, and settles shown or hidden with the rest of a standard animation when the
 * finger is lifted ({@link SwipeFollow}). StatusBarPeek starts it and is told how it ended ({@link Host}).
 *
 * <p>Use fractional insets while control is available. If Android takes over the bar, keep
 * tracking the same stream and use show/hide until the controller can move it again.
 *
 * <p>The host hears of the drag's end on a later turn of the main thread, never from within the insets controller's
 * callbacks ({@link #StatusBarDrag}'s {@code post}). The system cancels the window's control of the bar from within its
 * own show of the bar (a swipe from the screen's top edge: InsetsController.show), and a show or hide asked for there
 * threw (the owner's A55 log of 2026-12-15: "Cannot start a new insets animation of statusBars while an existing
 * statusBars is being cancelled"), which took the launcher down.
 *
 * <p>Main thread only.
 */
final class StatusBarDrag {

    private static final String TAG = "StatusBarDrag";

    /** What moves the bar: the window's insets controller ({@link InsetsMover}), a fake in the tests. */
    interface Mover {
        /**
         * Takes the bar to move it, from {@code shownNow}. {@code onReady} once it may be moved; {@code onLost} when it may
         * not, or no longer (at once, within this call, when it may not at all).
         */
        void take(boolean shownNow, Runnable onReady, Runnable onLost);

        /** Puts the bar at {@code shown} of the way, 0 hidden, 1 shown. */
        void moveTo(float shown);

        /** Leaves the bar shown or hidden, and the window asks for it so; {@code onDone} once it is. */
        void release(boolean shown, Runnable onDone);

        /** Gives the bar up where it is: the window goes. */
        void cancel();
    }

    /** Told how a drag ended. */
    interface Host {
        /** The bar settled: {@code shown}, after a drag that began with the bar shown or not. */
        void onSettled(boolean shown, boolean fromShown);

        void onFallback(boolean shown);
        void onProgress(float shown);
    }

    private enum Phase { IDLE, TAKING, FOLLOWING, FALLBACK, SETTLING }

    private final Host mHost;
    private final Mover mMover;
    private final float mDirectionPxPerS;
    /** Runs the host's calls on a later turn of the main thread. */
    private final Executor mPost;

    private Phase mPhase = Phase.IDLE;
    private SwipeFollow mFollow;
    private boolean mFromShown;
    private int mGeneration;
    private boolean mFallbackShown;
    private boolean mRetried;
    private boolean mLifted;
    private boolean mTarget;
    private ValueAnimator mSettle;

    /**
     * @param directionPxPerS the finger's speed at the lift from which its direction decides (SwipeFollow.settlesAtOne)
     * @param post runs the host's calls ({@link Host#onSettled}, {@link Host#onLost}) on a later turn of the main thread:
     *             they show or hide the bar, which may not be asked for from within the insets controller's callbacks
     */
    StatusBarDrag(Host host, Mover mover, float directionPxPerS, Executor post) {
        mHost = host;
        mMover = mover;
        mDirectionPxPerS = directionPxPerS;
        mPost = post;
    }

    /** Whether a drag runs: the finger moves the bar, or it settles. */
    boolean active() {
        return mPhase != Phase.IDLE;
    }

    /** Whether the finger moves the bar now (not settling yet). */
    boolean following() {
        return !mLifted && (mPhase == Phase.TAKING || mPhase == Phase.FOLLOWING || mPhase == Phase.FALLBACK);
    }

    /**
     * Starts moving the bar with the finger at {@code rawY}.
     *
     * @param fromShown whether the bar is shown now (a swipe up hides it) or hidden (a swipe down shows it)
     * @param lengthPx  how far the finger goes from hidden to shown: the bar's height, one to one
     * @return false for an overlapping gesture or an unmeasured bar
     */
    boolean begin(boolean fromShown, float rawY, long time, int lengthPx) {
        if (mPhase != Phase.IDLE || lengthPx <= 0) {
            return false;
        }
        mFollow = new SwipeFollow(rawY, time, fromShown ? 1f : 0f, lengthPx, true);
        mFromShown = fromShown;
        mLifted = false;
        mPhase = Phase.TAKING;
        mRetried = false;
        ++mGeneration;
        take(fromShown);
        return true;
    }

    private void take(boolean shown) {
        if (mMover == null) {
            onLost();
            return;
        }
        int generation = mGeneration;
        try {
            mMover.take(shown, () -> {
                if (generation == mGeneration) onReady();
            }, () -> {
                if (generation == mGeneration) onLost();
            });
        } catch (IllegalStateException unavailable) {
            Log.w(TAG, "Insets control unavailable", unavailable);
            onLost();
        }
    }

    private void moveController(float position) {
        mMover.moveTo(position);
        mHost.onProgress(position);
    }

    /** The finger moved. */
    void move(float rawY, long time) {
        if (!following()) {
            return;
        }
        float previous = mFollow.position();
        float position = mFollow.moveBar(rawY, time);
        if (mPhase == Phase.FOLLOWING) {
            moveController(position);
        } else if (mPhase == Phase.FALLBACK) {
            // The transient bar often cancels the first request. Try once on reversal,
            // outside the cancellation callback. If refused, keep both directions working.
            if (mMover != null && !mRetried && position != previous
                    && (position < previous) == mFallbackShown) {
                mRetried = true;
                mPhase = Phase.TAKING;
                take(mFallbackShown);
            } else if ((position >= 0.5f) != mFallbackShown) {
                fallback(position >= 0.5f, false);
            }
        }
    }

    /**
     * The gesture ended: lifted, the bar settles by the finger's direction or place ({@link SwipeFollow#settlesAtOne});
     * cancelled, by its place alone.
     */
    void end(float rawY, long time, boolean lifted) {
        if (!following()) {
            return;
        }
        mFollow.moveBar(rawY, time);
        mLifted = true;
        mTarget = lifted ? mFollow.settlesAtOne(mDirectionPxPerS) : mFollow.position() >= 0.5f;
        if (mPhase == Phase.FALLBACK) fallback(mTarget, true);
        else if (mPhase == Phase.FOLLOWING) settle();
    }

    /** Gives the bar up where it is: the window goes. */
    void cancel() {
        ++mGeneration;
        if (mPhase == Phase.IDLE) {
            return;
        }
        mPhase = Phase.IDLE;
        if (mSettle != null) {
            mSettle.cancel();
            mSettle = null;
        }
        if (mMover != null) mMover.cancel();
    }

    private void onReady() {
        if (mPhase != Phase.TAKING) {
            return;
        }
        mPhase = Phase.FOLLOWING;
        moveController(mFollow.position());
        if (mLifted) {
            settle();
        }
    }

    private void onLost() {
        if (mPhase == Phase.IDLE || mPhase == Phase.FALLBACK) return;
        mPhase = Phase.FALLBACK;
        if (mSettle != null) {
            mSettle.cancel();
            mSettle = null;
        }
        if (!mRetried && !mLifted) mFollow.barAt(!mFromShown);
        fallback(mLifted ? mTarget : mFollow.position() >= 0.5f, mLifted);
    }

    private void fallback(boolean shown, boolean done) {
        mFallbackShown = shown;
        int generation = mGeneration;
        mPost.execute(() -> {
            if (mGeneration != generation || mPhase != Phase.FALLBACK || shown != mFallbackShown) return;
            mHost.onFallback(shown);
            if (done) {
                mPhase = Phase.IDLE;
                mHost.onSettled(shown, mFromShown);
            }
        });
    }

    private void settle() {
        mPhase = Phase.SETTLING;
        final boolean shown = mTarget;
        float from = mFollow.position();
        long duration = mFollow.settleMs(shown);
        Log.d(TAG, "The finger let the status bar go at " + Math.round(from * 100) + " %: it settles "
                + (shown ? "shown" : "hidden") + " in " + duration + " ms (" + Math.round(mFollow.velocityPxPerS())
                + " px/s)");
        if (duration <= 0L) {
            release(shown);
            return;
        }
        ValueAnimator settle = ValueAnimator.ofFloat(from, shown ? 1f : 0f);
        settle.setDuration(duration);
        settle.setInterpolator(new DecelerateInterpolator());
        settle.addUpdateListener(animation -> {
            if (mSettle == animation) {
                moveController((float) animation.getAnimatedValue());
            }
        });
        settle.addListener(new AnimatorListenerAdapter() {
            private boolean mCancelled;

            @Override
            public void onAnimationCancel(Animator animation) {
                mCancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (!mCancelled && mSettle == animation) {
                    mSettle = null;
                    release(shown);
                }
            }
        });
        mSettle = settle;
        settle.start();
    }

    private void release(boolean shown) {
        final boolean fromShown = mFromShown;
        mMover.release(shown, () -> {
            if (mPhase != Phase.SETTLING) {
                return;
            }
            int generation = mGeneration;
            mPost.execute(() -> {
                if (generation != mGeneration || mPhase != Phase.SETTLING) return;
                mPhase = Phase.IDLE;
                mHost.onSettled(shown, fromShown);
            });
        });
    }

    /**
     * The window's insets controller moves the bar (Android 11 and later). The window may move it only while it has the
     * control of the bar: the system revokes it for a transient bar, a dialog or another app with the focus, and the
     * controller is cancelled then.
     */
    @RequiresApi(Build.VERSION_CODES.R)
    static final class InsetsMover implements Mover {

        private final Window mWindow;
        private WindowInsetsAnimationController mController;
        private CancellationSignal mCancel;
        private Runnable mOnDone;
        private boolean mUnusable;

        InsetsMover(Window window) {
            mWindow = window;
        }

        @Override
        public void take(boolean shownNow, Runnable onReady, Runnable onLost) {
            WindowInsetsController controller = mWindow.getDecorView().getWindowInsetsController();
            if (controller == null) {
                Log.d(TAG, "No insets controller: the status bar cannot follow the finger");
                onLost.run();
                return;
            }
            mController = null;
            mOnDone = null;
            mUnusable = false;
            final CancellationSignal request = mCancel = new CancellationSignal();
            controller.controlWindowInsetsAnimation(WindowInsets.Type.statusBars(), -1L, null, mCancel,
                    new WindowInsetsAnimationControlListener() {
                        @Override
                        public void onReady(WindowInsetsAnimationController animationController, int types) {
                            if (request != mCancel) return;
                            Insets hidden = animationController.getHiddenStateInsets();
                            Insets shown = animationController.getShownStateInsets();
                            if ((types & WindowInsets.Type.statusBars()) == 0 || shown.top <= hidden.top) {
                                // Nothing to move: the window was given no room of the bar to move through
                                Log.w(TAG, "The status bar cannot follow the finger: types " + types + ", hidden "
                                        + hidden + ", shown " + shown);
                                mUnusable = true;
                                animationController.finish(shownNow);
                                onLost.run();
                                return;
                            }
                            mController = animationController;
                            onReady.run();
                        }

                        @Override
                        public void onFinished(WindowInsetsAnimationController animationController) {
                            if (request != mCancel) return;
                            mController = null;
                            Runnable done = mOnDone;
                            mOnDone = null;
                            if (done != null) {
                                done.run();
                            }
                        }

                        @Override
                        public void onCancelled(WindowInsetsAnimationController animationController) {
                            if (request != mCancel) return;
                            mController = null;
                            mOnDone = null;
                            if (!mUnusable) {
                                Log.d(TAG, "The window may not move the status bar (" + (animationController == null
                                        ? "no control of it" : "the control went") + ")");
                                onLost.run();
                            }
                        }
                    });
        }

        @Override
        public void moveTo(float shown) {
            WindowInsetsAnimationController controller = mController;
            if (controller == null || !controller.isReady()) {
                return;
            }
            Insets hidden = controller.getHiddenStateInsets();
            Insets full = controller.getShownStateInsets();
            int top = hidden.top + Math.round((full.top - hidden.top) * shown);
            controller.setInsetsAndAlpha(Insets.of(0, top, 0, 0), 1f, shown);
        }

        @Override
        public void release(boolean shown, Runnable onDone) {
            WindowInsetsAnimationController controller = mController;
            if (controller == null || !controller.isReady()) {
                onDone.run();
                return;
            }
            mOnDone = onDone;
            controller.finish(shown);
        }

        @Override
        public void cancel() {
            mOnDone = null;
            if (mCancel != null) {
                CancellationSignal old = mCancel;
                mCancel = null;
                old.cancel();
            }
            mController = null;
        }
    }
}
