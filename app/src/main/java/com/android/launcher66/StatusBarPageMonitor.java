package com.android.launcher66;

import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

import java.util.function.Consumer;

/**
 * The input monitor behind "Status bar swipe detection" (StatusBarSwipeDetector): it takes the swipes between the screens
 * ({@link StatusBarPageGate}) over a shown status bar and leaves every other touch to the window there. It replaces a
 * window that took all of them, where a monitor may run ({@link EdgeHandleInput#monitorPossible}).
 */
public final class StatusBarPageMonitor {

    private final EdgeSwipeMonitor mMonitor;

    private StatusBarPageMonitor(EdgeSwipeMonitor monitor) {
        mMonitor = monitor;
    }

    /** Whether this device can have one at all. */
    public static boolean possible() {
        return EdgeHandleInput.monitorPossible(Build.VERSION.SDK_INT, LauncherApplication.hasSystemPrivileges());
    }

    /**
     * Any thread.
     *
     * @param swipe gets a swipe on the main thread, from its DOWN to its UP or CANCEL; the events are recycled after it
     * @return null when the monitor is not available
     */
    public static StatusBarPageMonitor start(int left, int top, int right, int bottom, int touchSlop,
                                             Consumer<MotionEvent> swipe) {
        Judge judge = new Judge(new StatusBarPageGate(left, top, right, bottom, touchSlop,
                ViewConfiguration.getLongPressTimeout()), swipe);
        EdgeSwipeMonitor monitor = EdgeSwipeMonitor.start("launcher66-status-bar-pages", judge);
        return monitor == null ? null : new StatusBarPageMonitor(monitor);
    }

    public void dispose() {
        mMonitor.dispose();
    }

    /** On the monitor's thread. The DOWN is kept until the touch is a swipe: the pages need it to follow the finger. */
    static final class Judge implements EdgeSwipeMonitor.Judge {
        private final StatusBarPageGate mGate;
        private final Consumer<MotionEvent> mSwipe;
        private final Handler mMain = new Handler(Looper.getMainLooper());
        private MotionEvent mDown;

        Judge(StatusBarPageGate gate, Consumer<MotionEvent> swipe) {
            mGate = gate;
            mSwipe = swipe;
        }

        @Override
        public Runnable onEvent(MotionEvent event) {
            int action = event.getActionMasked();
            StatusBarPageGate.Step step = mGate.onEvent(action, event.getRawX(), event.getRawY(), event.getEventTime(),
                    event.getPointerCount());
            if (action == MotionEvent.ACTION_DOWN) {
                forgetDown();
                mDown = MotionEvent.obtain(event);
                return null;
            }
            if (step == StatusBarPageGate.Step.TAKE) {
                MotionEvent down = mDown;
                mDown = null;
                MotionEvent move = MotionEvent.obtain(event);
                return () -> {
                    deliver(down);
                    deliver(move);
                };
            }
            if (step == StatusBarPageGate.Step.FOLLOW) {
                MotionEvent copy = MotionEvent.obtain(event);
                mMain.post(() -> deliver(copy));
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                forgetDown();
            }
            return null;
        }

        private void deliver(MotionEvent event) {
            try {
                mSwipe.accept(event);
            } finally {
                event.recycle();
            }
        }

        private void forgetDown() {
            if (mDown != null) {
                mDown.recycle();
                mDown = null;
            }
        }
    }
}
