package com.android.launcher66;

import android.util.Log;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/**
 * Root of the horizontal bar's window, both persistent and auto-hide. HomeGestures sees the
 * original screen position before the paging copy is anchored to the workspace. A horizontal
 * swipe on it never reached the workspace and the pages did not move, unlike a swipe on the
 * regular bar. Every touch is therefore shown to the workspace's paging as well (the way the
 * status bar swipe strip does it, Workspace.handleExternalSwipe()), while the bar's own views keep
 * receiving it until the pages take the gesture over. {@link BarSwipeGesture} holds the rules.
 *
 * The window stays until the finger is lifted: removing it in the middle of a gesture would cancel
 * it, and the pages would stop following the finger.
 */
final class BarSwipeFrame extends FrameLayout {

    private static final String TAG = "BarSwipeFrame";

    interface Host extends BarSwipeDispatcher.Host {
        /** A finger is on the window. */
        void onTouchStarted();

        /** The gesture is over (or the window is gone). */
        void onTouchEnded();
    }

    private final Host host;
    private final HomeGestures home;
    private final BarSwipeDispatcher paging;
    /** A swipe down from the top edge that brings the hidden status bar is no tap on the bar (TopEdgeSwipe). */
    private final TopEdgeSwipe topEdge;
    /** A touch that closes the item menu does nothing else on the bar (the owner, 2026-12-19). */
    private final OutsideTouchSwallow menuTouch = new OutsideTouchSwallow();
    /** The gesture went down in a widget's resize frame under this window: it is the launcher's (ResizeFrameTouch). */
    private boolean handingOn;
    private boolean touching;

    BarSwipeFrame(Workspace workspace, Host host) {
        super(workspace.getContext());
        this.host = host;
        this.home = new HomeGestures(workspace, this);
        this.paging = new BarSwipeDispatcher(host, super::dispatchTouchEvent);
        this.topEdge = new TopEdgeSwipe(ViewConfiguration.get(getContext()).getScaledTouchSlop(),
                ViewConfiguration.getLongPressTimeout());
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        final int action = ev.getActionMasked();
        if (ev.getAction() == MotionEvent.ACTION_OUTSIDE) {
            // A touch on the launcher: it hides the bar (setupOverlayView()), the pages are not ours.
            return super.dispatchTouchEvent(ev);
        }
        if (action == MotionEvent.ACTION_DOWN) {
            touching = true;
            host.onTouchStarted();
        }

        final boolean down = action == MotionEvent.ACTION_DOWN;
        final boolean end = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
        if (down) {
            handingOn = Launcher.isOnWidgetFrameNow(ev.getRawX(), ev.getRawY());
        }
        if (handingOn) {
            // The frame's handle or its widget, not the bar: the launcher's window closes the menu itself
            HomeWindowHandOn.dispatch(this, ev);
            if (end) {
                handingOn = false;
                touching = false;
                host.onTouchEnded();
            }
            return true;
        }
        final float rawX = ev.getRawX();
        final float rawY = ev.getRawY();
        if (menuTouch.swallows(down, end, ev.getDownTime(),
                downTime -> Launcher.touchDownOutsideHomeNow(downTime, rawX, rawY))) {
            // The touch closed the item menu and does nothing else: no tap on the bar's icon, no swipe of the pages
            if (end) {
                touching = false;
                host.onTouchEnded();
            }
            return true;
        }
        final TopEdgeSwipe.Verdict edge = topEdge.onTouch(action, ev.getRawX(), ev.getRawY(), ev.getEventTime(),
                down ? Launcher.topEdgeSwipeZoneNow() : 0, down ? Launcher.topSurfaceBottomNow() : 0);
        if (edge != TopEdgeSwipe.Verdict.PASS) {
            if (edge == TopEdgeSwipe.Verdict.CANCEL) {
                final TopEdgeSwipe.Action fired = topEdge.firedAction();
                Log.i(TAG, fired == TopEdgeSwipe.Action.NONE
                        ? "A swipe down from the top edge brings the status bar: the bar's views do not get it"
                        : "A swipe under the shown status bar (" + fired + "): the bar's views do not get it");
                final MotionEvent cancel = MotionEvent.obtain(ev);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                home.dispatch(cancel, paging);
                cancel.recycle();
            }
            // Its start and the rest of it: the status bar follows the finger (StatusBarPeek.onTopGesture)
            Launcher.topGestureNow(edge, topEdge.firedAction(), action, ev.getRawY(), ev.getEventTime());
        } else {
            home.dispatch(ev, paging);
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            touching = false;
            host.onTouchEnded();
        }
        return true;
    }

    @Override
    public void requestDisallowInterceptTouchEvent(boolean disallow) {
        paging.disallowIntercept(disallow);
        super.requestDisallowInterceptTouchEvent(disallow);
    }

    @Override
    protected void onDetachedFromWindow() {
        menuTouch.reset();
        handingOn = false;
        home.cancel();
        super.onDetachedFromWindow();
        if (touching) {
            paging.detach();
            touching = false;
            host.onTouchEnded();
        }
    }
}
