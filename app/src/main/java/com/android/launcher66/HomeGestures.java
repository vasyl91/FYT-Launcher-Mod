package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;

import com.android.launcher66.settings.Keys;

/**
 * The gestures of the home screen that are not paging: a swipe up opens the app drawer, a swipe down opens the
 * notification shade ("Swipe up to open the app drawer", "Swipe down for notifications").
 *
 * <p>The rules (the owner, 2026-11-25, D-91; the arithmetic is {@link HomeGesture}):
 * <ul>
 *   <li>Both are settings of the layout creator, off by default, and so off with "Stock layout" ({@link CreatorPrefs}).
 *       The swipe up is on whatever is stored when the drawer has no other way to be opened ({@link DrawerAccess}).</li>
 *   <li>A touch is looked at only on the home screen at rest: not in the overview, the drawer or an open folder, not while
 *       an item is dragged, and not when it begins on an app's widget, on an element of the user's layout or on the
 *       music slider (the touches those own). The pages keep every other touch until it is a clearly vertical
 *       move made before the long press timeout: then this takes it (the pages do not scroll). It fires as soon as the
 *       swipe is long enough, and a short fast flick when the finger is lifted ({@link HomeSwipe}).</li>
 *   <li>The drawer comes up from the bottom with a slide (Launcher.showAllApps with {@code fromSwipe}); the shade is
 *       opened by {@link StatusBarPanel}. With "Show notification bar" off the first swipe down shows the status bar
 *       for a while, and the shade comes with the next one, while the bar is shown (SystemBarRules.downSwipe, D-144).</li>
 *   <li>From Android 11 that bar follows the finger from the moment the touch is a swipe down (the owner, 2026-12-15,
 *       D-145): it comes in as fast as the finger moves, goes back with a finger that goes back, and settles shown or
 *       hidden when the finger is lifted (StatusBarPeek.followDown). The rest of the touch is the bar's: it does not
 *       open the drawer or the shade. Where the bar cannot follow it comes as before.</li>
 *   <li>The drawer follows the finger the same way from the moment the touch is a swipe up (D-145; DrawerDrag): when
 *       the finger is lifted it opens if the swipe went far or fast enough by the rule above and the finger did not
 *       fling it back, else it goes back down and the home screen comes back.</li>
 * </ul>
 * Main thread only; made and used by {@link Workspace}.
 */
final class HomeGestures {

    private static final String TAG = "HomeGestures";

    private final Workspace mWorkspace;
    private final int mSlop;
    private final float mDensity;

    private final DoubleTap mDoubleTap = new DoubleTap();
    private long mLastTapEvent = -1L;

    private final HomeSwipe mSwipe;
    private VelocityTracker mVelocity;
    /** What the rest of the touch moves, once it is a swipe (D-145): then it fires nothing of its own. */
    private enum Moves { NOTHING, BAR, DRAWER }

    private Moves mMoves = Moves.NOTHING;
    private int mShortSidePx;
    /** Where the touch came down on the screen: the drawer's swipe is judged there at its lift ({@link #drawerFarEnough}). */
    private float mDownRawX;
    private float mDownRawY;

    HomeGestures(Workspace workspace) {
        mWorkspace = workspace;
        Context context = workspace.getContext();
        mSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        mDensity = context.getResources().getDisplayMetrics().density;
        mSwipe = new HomeSwipe(mSlop, ViewConfiguration.getLongPressTimeout());
    }

    /** Whether this is a gesture of the home screen now: the pages and the touch's other users leave it alone. */
    boolean taking() {
        return mSwipe.taking();
    }

    private SharedPreferences prefs() {
        return mWorkspace.homePrefs();
    }

    /** The settings are kept between their changes (TouchSettings): this is asked at every touch. */
    private boolean wantsUp() {
        return prefs() != null && TouchSettings.swipeUp(mWorkspace.getContext());
    }

    private boolean wantsDown() {
        return prefs() != null && TouchSettings.swipeDown(mWorkspace.getContext());
    }

    /** Whether a touch that begins at x, y (the workspace's coordinates) may become a gesture. */
    private boolean armedAt(MotionEvent down) {
        Launcher launcher = mWorkspace.homeLauncher();
        if (launcher == null || !(wantsUp() || wantsDown())) {
            return false;
        }
        // A touch that begins on the surface under the shown status bar is the surface's (TopEdgeSwipe, StatusBarPeek)
        int surface = launcher.statusBarSurfaceBottom();
        if (surface > 0 && down.getRawY() < surface) {
            return false;
        }
        View item = mWorkspace.itemAt(down.getX(), down.getY());
        boolean onAppWidget = item instanceof LauncherAppWidgetHostView;
        boolean onUserElement = item != null && mWorkspace.isUserElement(item);
        boolean onSlider = TouchOwner.wants(down.getRawX(), down.getRawY());
        DragController drag = launcher.getDragController();
        return HomeGesture.mayStart(onAppWidget, onUserElement, onSlider,
                mWorkspace.isInOverviewMode() || mWorkspace.isSmall(),
                launcher.mState != Launcher.State.WORKSPACE,
                mWorkspace.getOpenFolder() != null,
                drag != null && drag.isDragging());
    }

    /**
     * Workspace.onInterceptTouchEvent: true when this touch has become a gesture of the home screen, that is, when it has
     * moved clearly upward or downward from a place where nothing else owns it.
     */
    boolean onIntercept(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                recycleVelocity();
                mMoves = Moves.NOTHING;
                boolean armed = armedAt(ev);
                mShortSidePx = Math.min(mWorkspace.getWidth(), mWorkspace.getHeight());
                mSwipe.down(ev.getEventTime(), ev.getX(), ev.getY(), armed, armed && wantsUp(), armed && wantsDown(),
                        mShortSidePx);
                mDownRawX = ev.getRawX();
                mDownRawY = ev.getRawY();
                if (mSwipe.armed()) {
                    mVelocity = VelocityTracker.obtain();
                    track(ev);
                }
                return false;
            }
            case MotionEvent.ACTION_MOVE:
                return maybeTake(ev);
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                release();
                return false;
            default:
                return mSwipe.taking();
        }
    }

    /**
     * A move of a touch that was armed: whether it has become a gesture of the home screen ({@link HomeSwipe}). Asked
     * from {@link #onIntercept} when an icon has the touch, and from {@link Workspace#onTouchEvent} when the workspace
     * has it itself (a touch on empty space never passes the intercept again after its first event). A drag that has
     * begun disarms it.
     */
    boolean maybeTake(MotionEvent ev) {
        if (mSwipe.taking()) {
            return true;
        }
        if (!mSwipe.armed()) {
            return false;
        }
        Launcher launcher = mWorkspace.homeLauncher();
        DragController drag = launcher == null ? null : launcher.getDragController();
        if (drag != null && drag.isDragging()) {
            mSwipe.cancel();
            recycleVelocity();
            return false;
        }
        track(ev);
        HomeSwipe.Step step = mSwipe.move(ev.getEventTime(), ev.getX(), ev.getY());
        if (mSwipe.taking() && startMoving(ev)) {
            return true;
        }
        act(step, ev, 0f);
        if (!mSwipe.armed() && !mSwipe.taking()) {
            recycleVelocity();
        }
        return mSwipe.taking();
    }

    /** The touch ended without being a gesture of this class. */
    void release() {
        if (!mSwipe.taking()) {
            mSwipe.cancel();
            recycleVelocity();
        }
    }

    /**
     * At the move that makes the touch a swipe of the home screen: a swipe down that brings the hidden status bar moves
     * it with the finger from here, where it can (StatusBarPeek.followDown), and a swipe up moves the drawer
     * (Launcher.beginAllAppsDrag).
     */
    private boolean startMoving(MotionEvent ev) {
        Launcher launcher = mWorkspace.homeLauncher();
        float dy = mSwipe.dy(ev.getY());
        if (launcher == null || dy == 0f) {
            return false;
        }
        if (dy < 0f) {
            if (!wantsUp() || !launcher.beginAllAppsDrag(ev.getRawY(), ev.getEventTime())) {
                return false;
            }
            mMoves = Moves.DRAWER;
            Log.i(TAG, "Home swipe up: the app drawer follows the finger (dy " + Math.round(dy) + " px)");
            return true;
        }
        if (!wantsDown() || SystemBarRules.downSwipe(launcher.statusBarHiddenBySetting(), launcher.statusBarPeeking())
                != SystemBarRules.DownSwipe.BAR) {
            return false;
        }
        if (!launcher.followStatusBarDown(ev.getRawY(), ev.getEventTime())) {
            return false;
        }
        mMoves = Moves.BAR;
        Log.i(TAG, "Home swipe down: the hidden status bar follows the finger (dy " + Math.round(dy) + " px)");
        return true;
    }

    /**
     * At the lift of a swipe up that moves the drawer: whether it went far or fast enough to open it, by the rule of the
     * swipe that opens it (HomeGesture.classify), on the screen. The workspace's own coordinates are not the screen's once
     * the drawer is on its way (the owner's A55 log of 2026-12-15: a swipe up at 5318 px a second was "not far enough"
     * and the drawer went back down).
     */
    private boolean drawerFarEnough(MotionEvent ev) {
        float speed = 0f;
        if (mVelocity != null) {
            mVelocity.computeCurrentVelocity(1000);
            speed = mVelocity.getYVelocity() / mDensity;
        }
        return HomeGesture.classify(ev.getRawX() - mDownRawX, ev.getRawY() - mDownRawY, mShortSidePx, speed)
                == HomeGesture.Result.UP;
    }

    /**
     * Gives the finger's speed the event where it was on the screen: the workspace's own coordinates change under the
     * finger while the drawer comes (its state changes), and a speed taken from them was wrong.
     */
    private void track(MotionEvent ev) {
        if (mVelocity == null) {
            return;
        }
        MotionEvent onScreen = MotionEvent.obtain(ev);
        onScreen.setLocation(ev.getRawX(), ev.getRawY());
        mVelocity.addMovement(onScreen);
        onScreen.recycle();
    }

    /** Workspace.onTouchEvent while {@link #taking()}: follows the finger, fires when the swipe is long enough. */
    boolean onTouch(MotionEvent ev) {
        if (mMoves != Moves.NOTHING) {
            int action = ev.getActionMasked();
            track(ev);
            Launcher launcher = mWorkspace.homeLauncher();
            if (launcher != null) {
                if (mMoves == Moves.BAR) {
                    launcher.followStatusBar(action, ev.getRawY(), ev.getEventTime());
                } else {
                    launcher.dragAllApps(action, ev.getRawY(), ev.getEventTime(),
                            action == MotionEvent.ACTION_UP && drawerFarEnough(ev));
                }
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                mMoves = Moves.NOTHING;
                mSwipe.cancel();
                recycleVelocity();
            }
            return true;
        }
        track(ev);
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                act(mSwipe.move(ev.getEventTime(), ev.getX(), ev.getY()), ev, 0f);
                break;
            case MotionEvent.ACTION_UP: {
                float speed = 0f;
                if (mVelocity != null) {
                    mVelocity.computeCurrentVelocity(1000);
                    speed = mVelocity.getYVelocity() / mDensity;
                }
                boolean firedBefore = mSwipe.fired();
                float dy = mSwipe.dy(ev.getY());
                HomeSwipe.Step step = mSwipe.up(ev.getX(), ev.getY(), speed);
                if (step == HomeSwipe.Step.NONE && !firedBefore) {
                    Log.d(TAG, "Home swipe: nothing to do (dy " + Math.round(dy) + " px, " + Math.round(speed)
                            + " dp/s)");
                }
                act(step, ev, speed);
                recycleVelocity();
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                mSwipe.cancel();
                recycleVelocity();
                break;
            default:
                break;
        }
        return true;
    }

    /** Opens what a swipe that fired asks for. */
    private void act(HomeSwipe.Step step, MotionEvent ev, float speed) {
        if (step != HomeSwipe.Step.UP && step != HomeSwipe.Step.DOWN) {
            return;
        }
        Launcher launcher = mWorkspace.homeLauncher();
        if (launcher == null) {
            return;
        }
        String how = "(dy " + Math.round(mSwipe.dy(ev.getY())) + " px"
                + (ev.getActionMasked() == MotionEvent.ACTION_UP ? ", " + Math.round(speed) + " dp/s, lifted)"
                : ", moving)");
        if (step == HomeSwipe.Step.UP) {
            Log.i(TAG, "Home swipe up: the app drawer " + how);
            launcher.showAllApps(true, AppsCustomizePagedView.ContentType.Applications, true, true);
        } else if (SystemBarRules.downSwipe(launcher.statusBarHiddenBySetting(), launcher.statusBarPeeking())
                == SystemBarRules.DownSwipe.BAR) {
            // The first swipe brings the bar the user hides, the second the notifications (StatusBarPeek)
            Log.i(TAG, "Home swipe down: the hidden status bar, the notifications with the next one " + how);
            launcher.peekStatusBar("home swipe down");
        } else {
            Log.i(TAG, "Home swipe down: the notification shade " + how);
            StatusBarPanel.expand(launcher);
        }
    }

    /**
     * A tap on empty space of the home screen (the up of a touch that began on no icon and no widget): the second of two
     * close in time and place ({@link DoubleTap}, with the system's timeout and slop) does what "Double-tap action" says.
     * Both ways a tap reaches the workspace may report the same up: the same event counts once.
     */
    void onEmptyTap(MotionEvent up) {
        SharedPreferences prefs = prefs();
        Launcher launcher = mWorkspace.homeLauncher();
        if (prefs == null || launcher == null || launcher.mState != Launcher.State.WORKSPACE
                || mWorkspace.isInOverviewMode() || mWorkspace.isSmall()) {
            return;
        }
        String action = DoubleTapActions.chosen(prefs);
        if (DoubleTapActions.NONE.equals(action)) {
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
            Log.i(TAG, "Home double tap: " + action);
            DoubleTapActions.perform(launcher, action);
        }
    }

    private void recycleVelocity() {
        if (mVelocity != null) {
            mVelocity.recycle();
            mVelocity = null;
        }
    }
}
