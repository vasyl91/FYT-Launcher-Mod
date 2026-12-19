package com.android.launcher66;

import android.view.MotionEvent;
import android.view.View;

/**
 * Hands a touch on another window of the launcher (a bar's) to the launcher's own window, at the same place on the
 * screen: a widget's resize frame under a bar's window then gets the finger that went down on it (ResizeFrameTouch).
 * The vertical bar's corner hands its touches on the same way (VerticalBarWindow.CornerPassLayout).
 */
final class HomeWindowHandOn {

    private HomeWindowHandOn() {
    }

    /** Gives the event to the launcher's window, moved from {@code from}'s window; nothing without one. */
    static void dispatch(View from, MotionEvent event) {
        Launcher launcher = Launcher.getLauncher();
        View target = launcher == null || launcher.getWindow() == null ? null : launcher.getWindow().getDecorView();
        if (target == null || !target.isAttachedToWindow()) {
            return;
        }
        int[] fromAt = new int[2];
        int[] targetAt = new int[2];
        from.getLocationOnScreen(fromAt);
        target.getLocationOnScreen(targetAt);
        MotionEvent copy = MotionEvent.obtain(event);
        copy.offsetLocation(fromAt[0] - targetAt[0], fromAt[1] - targetAt[1]);
        try {
            target.dispatchTouchEvent(copy);
        } finally {
            copy.recycle();
        }
    }
}
