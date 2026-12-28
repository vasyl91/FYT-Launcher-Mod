package com.android.launcher66;

import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;

import com.android.launcher66.HomeSwipe.Step;
import com.syu.car.CarStates;

/**
 * One observer per launcher window. A child gets the original touch until a gesture wins,
 * then one CANCEL. Observing before the view tree also works when a widget disallows interception
 * or the drawer moves between DOWN and MOVE. The status bar's edge gets first refusal.
 *
 * The home screen and both bars use the same screen coordinates. Only the workspace handles
 * empty-space double taps. A second touch during a drawer opening stays eligible through handoff.
 * What a gesture does is its choice on the page "Gestures and input" (GestureSettings), read at DOWN. A swipe up that
 * opens the drawer and a swipe down that opens the notifications move them with the finger, every other action comes
 * once, when the swipe is long enough (GestureActions).
 * A swipe right after a tap on empty space has a choice of its own; without one it is a plain swipe.
 * A touch that only turned the black screen of the FYT 7862 on is no tap ({@link #wakesScreen}).
 * A swipe to the side turns the pages. Only while the home screen has a single one it can have an action (the owner,
 * 2026-12-23).
 * Two fingers make a gesture on the pages only ({@link TwoFingerGesture}), not on a bar or a pane, and only while one of
 * their gestures has an action. They never land at the same moment: a swipe of the first one waits for the second then
 * ({@link #SECOND_FINGER_MS}). Later, up to the long press, the second one counts while the first one rests.
 * When a home folder is open the DragLayer handles DOWN first, including through the folder mirror.
 * A swipe can start if that DOWN actually closed the folder and menu. Touches on the folder and
 * touches that only ended name editing stay with the folder. Bar windows never close it.
 */
final class HomeGestures {
    private static final String TAG = "HomeGestures";
    /** How long after the first finger the second one of a quick gesture lands. */
    private static final long SECOND_FINGER_MS = 80L;

    interface Target {
        boolean dispatch(MotionEvent event);
    }

    private final Workspace mWorkspace;
    private final View mRoot;
    private final float mDensity;
    private final int mSlop;
    private final DoubleTap mDoubleTap = new DoubleTap();
    private long mLastTapEvent = -1L;
    /** The touch went down on a black screen, which it turned on ({@link #wakesScreen}). */
    private boolean mWoke;
    private final HomeSwipe mSwipe;
    private final HomeSwipeTarget mTarget = new HomeSwipeTarget();
    /** Made with the first touch that needs it: this object comes with the pages, at the launcher's start. */
    private TwoFingerGesture mFingers;
    private VelocityTracker mVelocity;
    private enum Moves { NOTHING, BAR, DRAWER }
    private Moves mMoves = Moves.NOTHING;
    private DrawerSwipeDismiss mOpenFallback;
    private float mDownRawX;
    private float mDownRawY;
    private long mDownTime;
    /** Whether a second finger can make this touch a gesture of two. */
    private boolean mSecondFinger;
    /** The touch went down right after a tap on empty space. */
    private boolean mAfterTap;
    /** What the swipes of this touch do; null until the first touch that may be one. */
    private GestureChoice mUp;
    private GestureChoice mDown;
    private GestureChoice mLeft;
    private GestureChoice mRight;
    /** When this touch and the one before it went down: a double tap began with the first of its two. */
    private long mTouchTime;
    private long mTouchTimeBefore;

    HomeGestures(Workspace workspace, View root) {
        mWorkspace = workspace;
        mRoot = root;
        mDensity = root.getResources().getDisplayMetrics().density;
        mSlop = ViewConfiguration.get(root.getContext()).getScaledTouchSlop();
        mSwipe = new HomeSwipe(mSlop, ViewConfiguration.getLongPressTimeout());
    }

    private GestureChoice choice(GestureInput input) {
        return TouchSettings.gesture(mRoot.getContext(), input);
    }

    /** What a swipe of one finger up or down does. */
    private GestureChoice swipe(GestureInput plain, GestureInput afterTap) {
        GestureChoice own = mAfterTap ? choice(afterTap) : GestureChoice.NONE;
        return own.none() ? choice(plain) : own;
    }

    private boolean twoFingersHaveAnAction() {
        for (GestureInput input : TwoFingerGesture.RESULTS) if (!choice(input).none()) return true;
        return false;
    }

    private boolean busy(Launcher launcher) {
        DragController drag = launcher.getDragController();
        DragLayer layer = launcher.getDragLayer();
        return layer == null || layer.isWidgetBeingResized() || launcher.isItemMenuShowing()
                || (drag != null && drag.isDragging());
    }

    /** Whether something else has the touch by now, or the home screen is not there any more. */
    private boolean lost(Launcher launcher) {
        return busy(launcher) || TouchOwner.claimed() || launcher.mState != Launcher.State.WORKSPACE || mWorkspace.isSmall();
    }

    /** Where a gesture may start, for each finger of it. */
    private boolean mayStart(Launcher launcher, float x, float y) {
        // Only the activity can hit a placeholder. A bar above a pane has its own touch target.
        boolean pip = mRoot == mWorkspace && mWorkspace.onPip(x, y);
        return HomeGesture.mayStart(pip, mWorkspace.isSwitchingState(), TouchOwner.wants(x, y),
                mWorkspace.isSmall(), launcher.isAllAppsVisible(), mWorkspace.getOpenFolder() != null,
                mWorkspace.mIsDragOccuring);
    }

    private int shortSide() {
        return Math.min(mWorkspace.getWidth(), mWorkspace.getHeight());
    }

    private float doubleTapSlop() {
        return ViewConfiguration.get(mRoot.getContext()).getScaledDoubleTapSlop();
    }

    /**
     * Whether a touch that comes down now does so on the black screen of the FYT 7862. com.syu.ms turns that screen on with
     * the first touch anywhere, but it only watches the touches: the same one reaches the launcher too. As the first of two
     * taps it let "Turn off screen" on the double tap make the screen black again at once. The unit reports the screen as on
     * after the touch, by way of its MCU. The others are left as they were: what their com.syu.ms does is not known.
     */
    private static boolean wakesScreen() {
        return DeviceIdentity.chipset() == FytPlatform.Chipset.FYT_7862 && CarStates.mBlackScreen != 0;
    }

    private void down(MotionEvent ev) {
        cancel();
        Launcher launcher = mWorkspace.homeLauncher();
        float x = ev.getRawX(), y = ev.getRawY();
        if (launcher == null || busy(launcher) || y < launcher.statusBarSurfaceBottom()
                || launcher.hiddenEdgeMonitored(y)) return;
        mDownRawX = x;
        mDownRawY = y;
        mDownTime = ev.getEventTime();
        if (launcher.canCatchOpeningDrawer()) {
            mSwipe.downOnDrawer(mDownTime, x, y);
            return;
        }
        if (launcher.mState != Launcher.State.WORKSPACE || mWorkspace.homePrefs() == null) return;
        mAfterTap = mDoubleTap.follows(mDownTime, x, y, ViewConfiguration.getDoubleTapTimeout(), doubleTapSlop());
        mUp = swipe(GestureInput.SWIPE_UP, GestureInput.DOUBLE_TAP_SWIPE_UP);
        mDown = swipe(GestureInput.SWIPE_DOWN, GestureInput.DOUBLE_TAP_SWIPE_DOWN);
        boolean singlePage = mWorkspace.getPageCount() == 1;
        mLeft = singlePage ? choice(GestureInput.SWIPE_LEFT) : GestureChoice.NONE;
        mRight = singlePage ? choice(GestureInput.SWIPE_RIGHT) : GestureChoice.NONE;
        int one = (mUp.none() ? 0 : Step.UP.bit) | (mDown.none() ? 0 : Step.DOWN.bit)
                | (mLeft.none() ? 0 : Step.LEFT.bit) | (mRight.none() ? 0 : Step.RIGHT.bit);
        boolean two = mRoot == mWorkspace && twoFingersHaveAnAction();
        if (one == 0 && !two || !mayStart(launcher, x, y)) return;
        mSecondFinger = two;
        if (one == 0) return;

        mSwipe.down(mDownTime, x, y, one & ~mTarget.scrollDirections(mRoot, x, y), shortSide());
        if (mSwipe.armed()) {
            mVelocity = VelocityTracker.obtain();
            mVelocity.addMovement(ev);
        }
    }

    /** Dispatch to the original target even on DOWN. Empty parts of a window must keep getting moves. */
    boolean dispatch(MotionEvent ev, Target target) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            mTouchTimeBefore = mTouchTime;
            mTouchTime = ev.getEventTime();
            mWoke = wakesScreen();
            Launcher launcher = mWorkspace.homeLauncher();
            if (mRoot == mWorkspace && launcher != null && launcher.getDragLayer() != null
                    && mWorkspace.getOpenFolder() != null) {
                // Use the result of DragLayer.folderTouchDown, including the folder's animated bounds.
                cancel();
                boolean handled = target.dispatch(ev);
                down(ev);
                return handled || mSwipe.armed();
            }
            down(ev);
            return target.dispatch(ev) || mSwipe.armed();
        }
        if (mFingers != null && mFingers.active()) return fingers(ev, target);
        if (action == MotionEvent.ACTION_POINTER_DOWN && secondFinger(ev)) return target.dispatch(ev);
        if (!mSwipe.armed()) return target.dispatch(ev);
        if (action == MotionEvent.ACTION_MOVE && mSecondFinger && ev.getEventTime() - mDownTime < SECOND_FINGER_MS) {
            if (mVelocity != null) mVelocity.addMovement(ev);
            return target.dispatch(ev);
        }
        if (mSwipe.taking()) {
            follow(ev);
            return true;
        }
        if (action != MotionEvent.ACTION_MOVE && action != MotionEvent.ACTION_UP) {
            if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_CANCEL) cancel();
            return target.dispatch(ev);
        }

        Launcher launcher = mWorkspace.homeLauncher();
        if (launcher == null || (mSwipe.onDrawer() ? busy(launcher) : lost(launcher))) {
            cancel();
            return target.dispatch(ev);
        }
        if (mVelocity != null) mVelocity.addMovement(ev);
        Step step = mSwipe.move(ev.getEventTime(), ev.getRawX(), ev.getRawY());
        if (!mSwipe.taking()) {
            if (!mSwipe.armed() || action == MotionEvent.ACTION_UP) cancel();
            return target.dispatch(ev);
        }
        if (mSwipe.onDrawer()) {
            if (!launcher.beginAllAppsCloseDrag(mDownRawY, mDownTime)) {
                cancel();
                return target.dispatch(ev);
            }
            mMoves = Moves.DRAWER;
        }
        stop(ev, target);

        if (mSwipe.onDrawer()) {
            if (action == MotionEvent.ACTION_MOVE) launcher.dragAllApps(ev);
        } else if (!startMoving(launcher, ev)) {
            act(step, ev, 0f);
        }
        if (mMoves != Moves.NOTHING || mOpenFallback != null) recycleVelocity();
        // A batched flick can first cross the slop on the terminal sample.
        if (action == MotionEvent.ACTION_UP) follow(ev);
        return true;
    }

    /** The views under the finger lose the touch, and it is no tap any more. */
    private void stop(MotionEvent ev, Target target) {
        mDoubleTap.reset();
        MotionEvent stop = MotionEvent.obtainNoHistory(ev);
        stop.setAction(MotionEvent.ACTION_CANCEL);
        try {
            target.dispatch(stop);
        } finally {
            stop.recycle();
        }
    }

    /** A second finger came down: whether the touch may be a gesture of two from now on. */
    private boolean secondFinger(MotionEvent ev) {
        boolean may = mSecondFinger && !mSwipe.taking() && ev.getPointerCount() == 2;
        mSecondFinger = false;
        Launcher launcher = mWorkspace.homeLauncher();
        if (!may || launcher == null || lost(launcher)) return false;
        int second = ev.getActionIndex(), first = 1 - second;
        long time = ev.getEventTime() - mDownTime;
        boolean rests = Math.hypot(rawX(ev, first) - mDownRawX, rawY(ev, first) - mDownRawY) <= mSlop;
        if (time >= (rests ? ViewConfiguration.getLongPressTimeout() : SECOND_FINGER_MS)
                || !mayStart(launcher, rawX(ev, second), rawY(ev, second))) return false;
        cancel();
        if (mFingers == null) mFingers = new TwoFingerGesture(mSlop);
        mFingers.down(rawX(ev, 0), rawY(ev, 0), rawX(ev, 1), rawY(ev, 1), shortSide());
        return true;
    }

    /** The rest of a touch of two fingers. */
    private boolean fingers(MotionEvent ev, Target target) {
        Launcher launcher = mWorkspace.homeLauncher();
        boolean taking = mFingers.taking();
        GestureInput gesture = null;
        if (ev.getActionMasked() == MotionEvent.ACTION_MOVE && ev.getPointerCount() == 2 && launcher != null
                && (taking || !lost(launcher))) {
            gesture = mFingers.move(rawX(ev, 0), rawY(ev, 0), rawX(ev, 1), rawY(ev, 1));
        } else {
            mFingers.end();
        }
        if (!mFingers.taking()) return target.dispatch(ev);
        if (!taking) stop(ev, target);
        if (gesture != null) {
            GestureChoice choice = choice(gesture);
            Log.i(TAG, "Home gesture of two fingers, " + gesture + ": " + choice);
            if (!choice.none()) GestureActions.perform(launcher, choice, mDownTime);
        }
        return true;
    }

    /** {@code getRawX(int)} came with Android 10. All fingers of an event are as far from the screen's corner. */
    private static float rawX(MotionEvent ev, int finger) {
        return ev.getX(finger) + ev.getRawX() - ev.getX();
    }

    private static float rawY(MotionEvent ev, int finger) {
        return ev.getY(finger) + ev.getRawY() - ev.getY();
    }

    /** The drawer or the hidden status bar follows the finger; false for an action that comes at once. */
    private boolean startMoving(Launcher launcher, MotionEvent ev) {
        float dy = ev.getRawY() - mDownRawY;
        if (mSwipe.sideways() || !(dy < 0f ? mUp.is(GestureAction.APP_DRAWER) : mDown.is(GestureAction.NOTIFICATIONS))) {
            return false;
        }
        if (dy < 0f) {
            if (!launcher.beginAllAppsDrag(mDownRawY, mDownTime)) {
                mOpenFallback = new DrawerSwipeDismiss(false, mDownRawY, mDownTime, launcher.drawerTravel());
                if (ev.getActionMasked() == MotionEvent.ACTION_MOVE) mOpenFallback.track(ev);
                return true;
            }
            mMoves = Moves.DRAWER;
            if (ev.getActionMasked() == MotionEvent.ACTION_MOVE) launcher.dragAllApps(ev);
            if (mRoot instanceof BarSwipeFrame) mWorkspace.hideOverlayForSwipe();
            Log.i(TAG, "Home swipe up: the app drawer follows the finger (dy " + Math.round(dy) + " px)");
            return true;
        }
        if (SystemBarRules.downSwipe(launcher.statusBarHiddenBySetting(), launcher.statusBarPeeking())
                != SystemBarRules.DownSwipe.BAR || !launcher.followStatusBarDown(ev.getRawY(), ev.getEventTime())) {
            return false;
        }
        mMoves = Moves.BAR;
        GestureActions.haptic(launcher, mDown);
        Log.i(TAG, "Home swipe down: the hidden status bar follows the finger (dy " + Math.round(dy) + " px)");
        return true;
    }

    /** Called on a window detach as well as a cancellation from Android. */
    void cancel() {
        if (mMoves != Moves.NOTHING) move(MotionEvent.ACTION_CANCEL, mDownRawY, SystemClock.uptimeMillis());
        mOpenFallback = null;
        mMoves = Moves.NOTHING;
        mSecondFinger = false;
        if (mFingers != null) mFingers.reset();
        mSwipe.cancel();
        recycleVelocity();
    }

    private void move(int action, float y, long time) {
        Launcher launcher = mWorkspace.homeLauncher();
        if (launcher == null) return;
        if (mMoves == Moves.BAR) launcher.followStatusBar(action, y, time);
        else if (mMoves == Moves.DRAWER) launcher.dragAllApps(action, y, time);
    }

    private void follow(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_CANCEL) {
            cancel();
            return;
        }
        if (action != MotionEvent.ACTION_MOVE && action != MotionEvent.ACTION_UP) return;
        if (mOpenFallback != null) {
            mOpenFallback.track(ev);
            if (action == MotionEvent.ACTION_UP) {
                Launcher launcher = mWorkspace.homeLauncher();
                if (launcher != null && mOpenFallback.commits(mDensity)) launcher.openAllAppsBySwipe();
                mOpenFallback = null;
            }
        } else if (mMoves == Moves.DRAWER) {
            Launcher launcher = mWorkspace.homeLauncher();
            if (launcher != null) launcher.dragAllApps(ev);
        } else if (mMoves == Moves.BAR) {
            move(action, ev.getRawY(), ev.getEventTime());
        } else {
            if (mVelocity != null) mVelocity.addMovement(ev);
            if (action == MotionEvent.ACTION_MOVE) {
                act(mSwipe.move(ev.getEventTime(), ev.getRawX(), ev.getRawY()), ev, 0f);
            } else {
                float speed = 0f;
                if (mVelocity != null) {
                    mVelocity.computeCurrentVelocity(1000);
                    speed = (mSwipe.sideways() ? mVelocity.getXVelocity() : mVelocity.getYVelocity()) / mDensity;
                }
                act(mSwipe.up(ev.getRawX(), ev.getRawY(), speed), ev, speed);
            }
        }
        if (action == MotionEvent.ACTION_UP) {
            mMoves = Moves.NOTHING;
            mSwipe.cancel();
            recycleVelocity();
        }
    }

    private void act(Step step, MotionEvent ev, float speed) {
        GestureChoice choice = switch (step) {
            case UP -> mUp;
            case DOWN -> mDown;
            case LEFT -> mLeft;
            case RIGHT -> mRight;
            case NONE, TAKE -> null;
        };
        Launcher launcher = mWorkspace.homeLauncher();
        if (choice == null || launcher == null) return;
        Log.i(TAG, "Home swipe " + step + " (dx " + Math.round(ev.getRawX() - mDownRawX) + ", dy "
                + Math.round(ev.getRawY() - mDownRawY) + " px, " + Math.round(speed) + " dp/s): " + choice);
        if (step == Step.DOWN && choice.is(GestureAction.NOTIFICATIONS)
                && SystemBarRules.downSwipe(launcher.statusBarHiddenBySetting(), launcher.statusBarPeeking())
                == SystemBarRules.DownSwipe.BAR) {
            GestureActions.haptic(launcher, choice);
            launcher.peekStatusBar("home swipe down");
        } else {
            GestureActions.perform(launcher, choice, mAfterTap ? mTouchTimeBefore : mDownTime);
        }
    }

    /**
     * A tap on empty space of the home screen (the up of a touch that began on no icon and no widget): the second of two
     * close in time and place ({@link DoubleTap}, with the system's timeout and slop) does what "Double tap" is set to.
     * Both ways a tap reaches the workspace may report the same up: the same event counts once.
     */
    void onEmptyTap(MotionEvent up) {
        Launcher launcher = mWorkspace.homeLauncher();
        if (mWorkspace.homePrefs() == null || launcher == null || launcher.mState != Launcher.State.WORKSPACE
                || mWorkspace.isInOverviewMode() || mWorkspace.isSmall()) {
            return;
        }
        if (mWoke) {
            mDoubleTap.reset();
            return;
        }
        GestureChoice choice = choice(GestureInput.DOUBLE_TAP);
        if (choice.none() && choice(GestureInput.DOUBLE_TAP_SWIPE_UP).none()
                && choice(GestureInput.DOUBLE_TAP_SWIPE_DOWN).none()) {
            mDoubleTap.reset();
            return;
        }
        if (up.getEventTime() == mLastTapEvent) {
            return;
        }
        mLastTapEvent = up.getEventTime();
        if (mDoubleTap.onTap(up.getEventTime(), up.getRawX(), up.getRawY(), ViewConfiguration.getDoubleTapTimeout(),
                doubleTapSlop()) && !choice.none()) {
            Log.i(TAG, "Home double tap: " + choice);
            long since = mTouchTimeBefore;
            // The workspace is told of this up before the pages let go of the touch, and the overview refuses until then
            launcher.mHandler.post(() -> GestureActions.perform(launcher, choice, since));
        }
    }

    private void recycleVelocity() {
        if (mVelocity != null) {
            mVelocity.recycle();
            mVelocity = null;
        }
    }
}
