package com.android.launcher66;

import android.content.Context;
import android.hardware.input.InputManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Log;
import android.view.Display;
import android.view.InputChannel;
import android.view.InputEvent;
import android.view.InputEventReceiver;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

/**
 * Watches touches with an input monitor on the main display (the hidden InputManager.monitorGestureInput(), as
 * SystemUI's back gesture and {@code UserTouches} do), for a gesture of the launcher's own that must not depend on which
 * window is under the finger. The monitor sees every touch of the screen, panes, apps on virtual displays and the
 * status bar included, and takes none; the input dispatcher gives them to the windows as if nothing watched. When the
 * {@link Judge} recognises its gesture, the pointers are taken away from the window below
 * ({@code InputMonitor.pilferPointers()}: it gets a cancel instead of a lift, as under SystemUI's back gesture) and
 * what the judge asks for runs on the main thread.
 *
 * <p>Two users: the edge handle of the auto-hide bar, whose window then takes no touch either (the swipe inwards opens
 * the bar, {@link EdgeMonitorTracker}), and a status bar shown for a while (StatusBarPeek: a swipe up over the bar or the
 * surface under it hides it, {@link StatusBarMonitorTracker}).
 *
 * <p>Needs the system permission for input monitors, i.e. the platform signed launcher, and Android 10. A monitor is
 * created when its user needs it and disposed of when it does not. The events come on a thread of its own: a monitor
 * that is slow to finish its events would hold the input dispatcher up, and the main thread does stall now and then.
 * Every event is finished, always.
 */
final class EdgeSwipeMonitor {

    private static final String TAG = "EdgeSwipeMonitor";

    /** Decides, on the monitor's thread, what a touch is. */
    interface Judge {
        /**
         * @return what to run on the main thread once the pointers are taken from the window below, or null to leave the
         *         touch alone
         */
        Runnable onEvent(MotionEvent event);
    }

    private final HandlerThread thread;
    private final Object monitor;
    private final Receiver receiver;
    private final Handler main;
    private final Judge judge;
    /** The edge handle's own judge, for {@link #setArea}; null for another user. */
    private HandleJudge handle;

    private volatile boolean disposed;

    private EdgeSwipeMonitor(HandlerThread thread, Object monitor, InputChannel channel, Handler main, Judge judge) {
        this.thread = thread;
        this.monitor = monitor;
        this.main = main;
        this.judge = judge;
        this.receiver = new Receiver(channel, thread.getLooper());
    }

    /**
     * Starts the edge handle's monitor.
     *
     * @param onSwipe run on the main thread when the swipe inwards is recognised
     * @return null if the monitor is not available (no permission, a framework without it)
     */
    static EdgeSwipeMonitor start(Context context, Runnable onSwipe) {
        ViewConfiguration configuration = ViewConfiguration.get(context);
        HandleJudge judge = new HandleJudge(new EdgeMonitorTracker(configuration.getScaledTouchSlop(),
                ViewConfiguration.getTapTimeout()), onSwipe);
        EdgeSwipeMonitor started = start("launcher66-edge-handle", judge);
        if (started != null) {
            started.handle = judge;
        }
        return started;
    }

    /**
     * Starts a monitor with a judge of its own.
     *
     * @param name the monitor's name, for the system's dumps
     * @return null if the monitor is not available (no permission, a framework without it)
     */
    static EdgeSwipeMonitor start(String name, Judge judge) {
        HandlerThread thread = new HandlerThread(name);
        try {
            Object im = InputManager.class.getMethod("getInstance").invoke(null);
            Object monitor = im.getClass()
                    .getMethod("monitorGestureInput", String.class, int.class)
                    .invoke(im, name, Display.DEFAULT_DISPLAY);
            InputChannel channel = (InputChannel) monitor.getClass().getMethod("getInputChannel").invoke(monitor);
            thread.start();
            return new EdgeSwipeMonitor(thread, monitor, channel, new Handler(Looper.getMainLooper()), judge);
        } catch (Throwable t) {
            thread.quit();
            Log.w(TAG, "The input monitor " + name + " is not available: " + t);
            return null;
        }
    }

    /** The edge handle: the area of its window on the display; main thread. */
    void setArea(int left, int top, int right, int bottom, boolean rightEdge) {
        if (handle != null) {
            handle.setArea(left, top, right, bottom, rightEdge);
        }
    }

    /** Stops the monitor and its thread. */
    void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        try {
            receiver.dispose();
        } catch (Throwable t) {
            Log.w(TAG, "Disposing of the receiver failed: " + t);
        }
        try {
            monitor.getClass().getMethod("dispose").invoke(monitor);
        } catch (Throwable t) {
            Log.w(TAG, "Disposing of the input monitor failed: " + t);
        }
        thread.quit();
    }

    private void pilfer() {
        try {
            monitor.getClass().getMethod("pilferPointers").invoke(monitor);
        } catch (Throwable t) {
            Log.w(TAG, "pilferPointers failed, the app below keeps the gesture: " + t);
        }
    }

    private final class Receiver extends InputEventReceiver {
        Receiver(InputChannel channel, Looper looper) {
            super(channel, looper);
        }

        @Override
        public void onInputEvent(InputEvent event) {
            try {
                if (!disposed && event instanceof MotionEvent) {
                    Runnable then = judge.onEvent((MotionEvent) event);
                    if (then != null) {
                        pilfer();
                        main.post(then);
                    }
                }
            } finally {
                // Always, or the dispatcher waits on this monitor.
                finishInputEvent(event, false);
            }
        }
    }

    /** The edge handle's gesture: the swipe inwards from its area opens the bar ({@link EdgeMonitorTracker}). */
    private static final class HandleJudge implements Judge {
        private final EdgeMonitorTracker tracker;
        private final Runnable onSwipe;

        private volatile int left;
        private volatile int top;
        private volatile int right;
        private volatile int bottom;
        private volatile boolean rightEdge;

        HandleJudge(EdgeMonitorTracker tracker, Runnable onSwipe) {
            this.tracker = tracker;
            this.onSwipe = onSwipe;
        }

        void setArea(int left, int top, int right, int bottom, boolean rightEdge) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.rightEdge = rightEdge;
        }

        @Override
        public Runnable onEvent(MotionEvent e) {
            int action = e.getActionMasked();
            float x = e.getRawX();
            float y = e.getRawY();
            boolean inArea = action == MotionEvent.ACTION_DOWN
                    && x >= left && x < right && y >= top && y < bottom;
            EdgeMonitorTracker.Result result = tracker.onEvent(action, x, y, e.getEventTime(),
                    e.getPointerCount(), inArea, rightEdge);
            if (result == EdgeMonitorTracker.Result.PILFER_AND_OPEN) {
                Log.d(TAG, "Edge handle: swipe -> open (pilfered)");
                return onSwipe;
            }
            return null;
        }
    }
}
