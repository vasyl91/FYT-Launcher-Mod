package com.android.launcher66;

import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * One observer per launcher window. A child gets the original touch until a vertical gesture wins,
 * then one CANCEL. Observing before the view tree also works when a widget disallows interception
 * or the drawer moves between DOWN and MOVE. The status bar's edge gets first refusal.
 *
 * The home screen and both bars use the same screen coordinates. Only the workspace handles
 * empty-space double taps. A second touch during a drawer opening stays eligible through handoff.
 * What a gesture does is its choice on the page "Gestures and input" (GestureSettings), read at DOWN. A swipe up that
 * opens the drawer and a swipe down that opens the notifications move them with the finger, every other action comes
 * once, when the swipe is long enough (GestureActions).
 * When a home folder is open the DragLayer handles DOWN first, including through the folder mirror.
 * A swipe can start if that DOWN actually closed the folder and menu. Touches on the folder and
 * touches that only ended name editing stay with the folder. Bar windows never close it.
 */
final class HomeGestures {
    private static final String TAG = "HomeGestures";

    interface Target {
        boolean dispatch(MotionEvent event);
    }

    private final Workspace mWorkspace;
    private final View mRoot;
    private final float mDensity;
    private final DoubleTap mDoubleTap = new DoubleTap();
    private long mLastTapEvent = -1L;
    private final HomeSwipe mSwipe;
    private final HomeSwipeTarget mTarget = new HomeSwipeTarget();
    private VelocityTracker mVelocity;
    private enum Moves { NOTHING, BAR, DRAWER }
    private Moves mMoves = Moves.NOTHING;
    private DrawerSwipeDismiss mOpenFallback;
    private float mDownRawY;
    private long mDownTime;
    /** What the swipes of this touch do; null until the first touch that may be one. */
    private GestureChoice mUp;
    private GestureChoice mDown;
    /** When this touch and the one before it went down: a double tap began with the first of its two. */
    private long mTouchTime;
    private long mTouchTimeBefore;

    HomeGestures(Workspace workspace, View root) {
        mWorkspace = workspace;
        mRoot = root;
        mDensity = root.getResources().getDisplayMetrics().density;
        mSwipe = new HomeSwipe(ViewConfiguration.get(root.getContext()).getScaledTouchSlop(),
                ViewConfiguration.getLongPressTimeout());
    }

    private boolean busy(Launcher launcher) {
        DragController drag = launcher.getDragController();
        DragLayer layer = launcher.getDragLayer();
        return layer == null || layer.isWidgetBeingResized() || launcher.isItemMenuShowing()
                || (drag != null && drag.isDragging());
    }

    private void down(MotionEvent ev) {
        cancel();
        Launcher launcher = mWorkspace.homeLauncher();
        float x = ev.getRawX(), y = ev.getRawY();
        if (launcher == null || busy(launcher) || y < launcher.statusBarSurfaceBottom()
                || launcher.hiddenEdgeMonitored(y)) return;
        mDownRawY = y;
        mDownTime = ev.getEventTime();
        if (launcher.canCatchOpeningDrawer()) {
            mSwipe.downOnDrawer(mDownTime, x, y);
            return;
        }
        if (launcher.mState != Launcher.State.WORKSPACE || mWorkspace.homePrefs() == null) return;
        mUp = TouchSettings.gesture(mRoot.getContext(), GestureInput.SWIPE_UP);
        mDown = TouchSettings.gesture(mRoot.getContext(), GestureInput.SWIPE_DOWN);
        if (mUp.none() && mDown.none()) return;

        // Only the activity can hit a placeholder. A bar above a pane has its own touch target.
        boolean pip = mRoot == mWorkspace && mWorkspace.onPip(x, y);
        if (!HomeGesture.mayStart(pip, mWorkspace.isSwitchingState(), TouchOwner.wants(x, y),
                mWorkspace.isSmall(), launcher.isAllAppsVisible(), mWorkspace.getOpenFolder() != null,
                mWorkspace.mIsDragOccuring)) return;
        int scroll = mTarget.scrollDirections(mRoot, x, y);
        mSwipe.down(mDownTime, x, y, true, !mUp.none() && (scroll & HomeSwipeTarget.UP) == 0,
                !mDown.none() && (scroll & HomeSwipeTarget.DOWN) == 0,
                Math.min(mWorkspace.getWidth(), mWorkspace.getHeight()));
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
        if (!mSwipe.armed()) return target.dispatch(ev);
        if (mSwipe.taking()) {
            follow(ev);
            return true;
        }
        if (action != MotionEvent.ACTION_MOVE && action != MotionEvent.ACTION_UP) {
            if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_CANCEL) cancel();
            return target.dispatch(ev);
        }

        Launcher launcher = mWorkspace.homeLauncher();
        if (launcher == null || busy(launcher) || (!mSwipe.onDrawer() && (TouchOwner.claimed()
                || launcher.mState != Launcher.State.WORKSPACE || mWorkspace.isSmall()))) {
            cancel();
            return target.dispatch(ev);
        }
        if (mVelocity != null) mVelocity.addMovement(ev);
        HomeSwipe.Step step = mSwipe.move(ev.getEventTime(), ev.getRawX(), ev.getRawY());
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
        MotionEvent stop = MotionEvent.obtainNoHistory(ev);
        stop.setAction(MotionEvent.ACTION_CANCEL);
        try {
            target.dispatch(stop);
        } finally {
            stop.recycle();
        }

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

    /** The drawer or the hidden status bar follows the finger; false for an action that comes at once. */
    private boolean startMoving(Launcher launcher, MotionEvent ev) {
        float dy = ev.getRawY() - mDownRawY;
        if (!(dy < 0f ? mUp.is(GestureAction.APP_DRAWER) : mDown.is(GestureAction.NOTIFICATIONS))) {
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
                    speed = mVelocity.getYVelocity() / mDensity;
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

    private void act(HomeSwipe.Step step, MotionEvent ev, float speed) {
        if (step != HomeSwipe.Step.UP && step != HomeSwipe.Step.DOWN) return;
        Launcher launcher = mWorkspace.homeLauncher();
        if (launcher == null) return;
        GestureChoice choice = step == HomeSwipe.Step.UP ? mUp : mDown;
        Log.i(TAG, "Home swipe " + step + " (dy " + Math.round(ev.getRawY() - mDownRawY)
                + " px, " + Math.round(speed) + " dp/s): " + choice);
        if (step == HomeSwipe.Step.DOWN && choice.is(GestureAction.NOTIFICATIONS)
                && SystemBarRules.downSwipe(launcher.statusBarHiddenBySetting(), launcher.statusBarPeeking())
                == SystemBarRules.DownSwipe.BAR) {
            GestureActions.haptic(launcher, choice);
            launcher.peekStatusBar("home swipe down");
        } else {
            GestureActions.perform(launcher, choice, mDownTime);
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
        GestureChoice choice = TouchSettings.gesture(mWorkspace.getContext(), GestureInput.DOUBLE_TAP);
        if (choice.none()) {
            mDoubleTap.reset();
            return;
        }
        if (up.getEventTime() == mLastTapEvent) {
            return;
        }
        mLastTapEvent = up.getEventTime();
        ViewConfiguration configuration = ViewConfiguration.get(mWorkspace.getContext());
        if (mDoubleTap.onTap(up.getEventTime(), up.getX(), up.getY(), ViewConfiguration.getDoubleTapTimeout(),
                configuration.getScaledDoubleTapSlop())) {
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
