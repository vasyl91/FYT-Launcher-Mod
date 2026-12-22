package com.android.launcher66.settings;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.FrameLayout;

import com.android.launcher66.Launcher;
import com.android.launcher66.StatusBarPageMonitor;
import com.android.launcher66.Workspace;

/**
 * "Status bar swipe detection": swipes over the middle of the shown status bar move the home screen's pages. Only those
 * swipes are taken; a tap, a long press and a swipe down belong to what lies there (the owner on the 7862, 2026-12-22).
 *
 * <p>Two ways, one at a time: an input monitor, which takes nothing but the swipes (StatusBarPageMonitor), and a window,
 * which takes every touch. The monitor is used where one may run, once the user has touched the bound home
 * ({@link #onHomeTouched}); until then, and on a device without monitors, it is the window: the launcher's start is not
 * to change (claude/STARTUP_PROTECTION.md).
 */
public class StatusBarSwipeDetector extends Service {

    private static final String TAG = "StatusBarSwipeDetector";

    private WindowManager windowManager;
    private int touchSlop;

    /*
     * The strip's window lives on its own thread. Adding a window on this ROM makes the Unisoc
     * ViewRootImpl constructor ask system_server whether there is a navigation bar, and at boot
     * system_server stalls for seconds: on the main thread that froze the whole launcher for over
     * seven seconds (capture of 28-09-2026 20:41: IWindowManager.hasNavigationBar <-
     * SprdViewRootImpl.<init> <- WindowManager.addView <- StatusBarSwipeDetector.onCreate).
     * The window thread only owns the window and delivers its touches; each event is handed to the
     * main thread as a copy, and the gesture is handled there exactly as before.
     *
     * The rule: one window thread for the life of the process. The service starts at every return of
     * the launcher to the front and stops at every pause; a thread of its own for each start ended with
     * its window, and left the Choreographer the window's ViewRootImpl made for it (with the display
     * event receiver it holds) to the finalizer, which StrictMode reported as a leaked resource each
     * time (log of 2026-11-20, KI-45). The thread waits idle between starts. Its messages run in order,
     * so the removal of one instance's window comes before the next instance adds its own.
     */
    private static HandlerThread sWindowThread;   // main thread only
    private static Handler sWindowHandler;
    private Handler windowHandler;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private View overlayView;      // window thread only
    private StatusBarPageMonitor monitor; // window thread only
    private boolean destroyed;     // main thread only

    private static StatusBarSwipeDetector sRunning; // main thread only
    private WindowManager.LayoutParams area; // the watched area; the display's coordinates
    private boolean monitorAsked;  // main thread only
    private boolean stripTouched;  // a finger is on the window; main thread only

    // State of the current gesture, from its ACTION_DOWN. Main thread only.
    private Workspace gestureWorkspace;       // the workspace this gesture pages, null if none
    private boolean barHiddenThisGesture;
    private float downRawX;
    private float downRawY;
    private float lastX; // last position in this window, for a closing ACTION_CANCEL
    private float lastY;

    @Override
    public void onCreate() {
        super.onCreate();

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();

        final WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_SYSTEM_ERROR, // For system apps only
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
        );

        // Calculate overlay dimensions and position
        int displayWidth = getResources().getDisplayMetrics().widthPixels;
        int statusBarHeight = getStatusBarHeight();


        params.width = displayWidth / 2; // 1/2 of display width
        params.height = (statusBarHeight * 2) / 3; // 2/3 of status bar height
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL; // Horizontally centered, vertically top-aligned
        params.y = statusBarHeight - params.height; // Positioned at the bottom of the status bar

        area = params;
        sRunning = this;
        windowHandler = windowHandler();
        if (Launcher.homeTouched() && StatusBarPageMonitor.possible()) {
            monitorAsked = true;
            windowHandler.post(() -> {
                if (!startMonitor()) addOverlay(params);
            });
            return;
        }
        windowHandler.post(() -> addOverlay(params));
    }

    /** Main thread: the user has touched the bound home (Launcher.onHomeTouched). The window makes way for a monitor. */
    public static void onHomeTouched() {
        StatusBarSwipeDetector running = sRunning;
        if (running != null && StatusBarPageMonitor.possible()) running.replaceWindow();
    }

    private void replaceWindow() {
        // A swipe on the window ends there first: its end brings this back (onStripTouch)
        if (destroyed || monitorAsked || stripTouched) return;
        monitorAsked = true;
        windowHandler.post(() -> {
            if (!startMonitor()) return;
            removeOverlay();
            // A finger that came down in the meantime has lost its window: the pages settle
            mainHandler.post(this::endGesture);
        });
    }

    /** Window thread, as the start is a call into system_server. False without a monitor: the window stays or comes. */
    private boolean startMonitor() {
        int left = (getResources().getDisplayMetrics().widthPixels - area.width) / 2;
        monitor = StatusBarPageMonitor.start(left, area.y, left + area.width, area.y + area.height, touchSlop,
                this::onStripTouch);
        Log.d(TAG, monitor != null ? "An input monitor watches the status bar for page swipes"
                : "No input monitor: the window takes the touches of the status bar");
        return monitor != null;
    }

    /** Main thread: the process's window thread, started the first time it is needed. */
    private static Handler windowHandler() {
        if (sWindowHandler == null) {
            sWindowThread = new HandlerThread("StatusBarSwipeWindow");
            sWindowThread.start();
            sWindowHandler = new Handler(sWindowThread.getLooper());
        }
        return sWindowHandler;
    }

    /** Window thread: creates the strip and adds its window. */
    private void addOverlay(WindowManager.LayoutParams params) {
        View view = new FrameLayout(this);
        view.setOnTouchListener((v, event) -> {
            // A copy, since the original is recycled as soon as this returns.
            final MotionEvent copy = MotionEvent.obtain(event);
            mainHandler.post(() -> {
                try {
                    onWindowTouch(copy);
                } finally {
                    copy.recycle();
                }
            });
            return true;
        });
        try {
            windowManager.addView(view, params);
            overlayView = view;
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot add the status bar swipe strip", e);
        }
    }

    /** Main thread: a touch of the window. */
    private void onWindowTouch(MotionEvent event) {
        final int action = event.getActionMasked();
        stripTouched = action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL;
        onStripTouch(event);
        if (!stripTouched && Launcher.homeTouched() && StatusBarPageMonitor.possible()) {
            replaceWindow();
        }
    }

    /**
     * Main thread. The strip pages the workspace exactly like a swipe on the workspace itself:
     * every event goes through the workspace's own paging (Workspace.handleExternalSwipe()), so
     * the pages follow the finger and snap with the fling velocity on release.
     */
    private void onStripTouch(MotionEvent event) {
        if (destroyed) {
            return; // stragglers delivered after onDestroy(); the gesture was already cancelled
        }
        final int action = event.getActionMasked();
        lastX = event.getX();
        lastY = event.getY();
        if (action == MotionEvent.ACTION_DOWN) {
            barHiddenThisGesture = false;
            downRawX = event.getRawX();
            downRawY = event.getRawY();
            gestureWorkspace = currentWorkspace();
        } else if (action == MotionEvent.ACTION_MOVE && !barHiddenThisGesture
                && (Math.abs(event.getRawX() - downRawX) > touchSlop
                    || Math.abs(event.getRawY() - downRawY) > touchSlop)) {
            // The finger has started to move: the auto-hide bar goes away right now.
            hideAutoHideBarOnce();
        }

        Workspace workspace = gestureWorkspace;
        if (workspace != null && !workspace.handleExternalSwipe(event)) {
            gestureWorkspace = null; // cannot page now (e.g. all apps open): ignore the rest
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            gestureWorkspace = null;
        }
    }

    /**
     * The Workspace of the current launcher. Looked up for every gesture rather than kept from
     * onCreate(): this service outlives the activity, and a kept reference would point to the
     * destroyed Workspace (and keep it in memory) once the launcher has been recreated.
     */
    private static Workspace currentWorkspace() {
        Launcher launcher = Launcher.getLauncher();
        return launcher != null ? launcher.getWorkspace() : null;
    }

    /**
     * Swiping over this strip hides the auto-hide horizontal bar. The bar does not notice the swipe by
     * itself: this window lies above it, and only windows above the touched one get ACTION_OUTSIDE.
     */
    private void hideAutoHideBarOnce() {
        if (barHiddenThisGesture) {
            return;
        }
        barHiddenThisGesture = true;
        Workspace workspace = currentWorkspace();
        if (workspace != null) {
            workspace.hideAutoHideBarIfShown("status bar swipe");
        }
    }

    private int getStatusBarHeight() {
        int result = 0;
        int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (resourceId > 0) {
            result = getResources().getDimensionPixelSize(resourceId);
        }
        return result;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        destroyed = true;
        if (sRunning == this) sRunning = null;
        endGesture();
        // The window belongs to its thread, so it is removed there -- after the add, which may still
        // be waiting for system_server. The thread stays for the next start (see sWindowThread).
        if (windowHandler != null) {
            windowHandler.post(this::removeInput);
        }
    }

    /** Window thread: whichever of the two there is. */
    private void removeInput() {
        if (monitor != null) {
            monitor.dispose();
            monitor = null;
        }
        removeOverlay();
    }

    /** Main thread. */
    private void endGesture() {
        // Stopped in the middle of a swipe (the launcher lost the front): the window goes away
        // without an ACTION_UP, so let the pages settle instead of stopping between two of them.
        Workspace workspace = gestureWorkspace;
        gestureWorkspace = null;
        if (workspace != null) {
            long now = SystemClock.uptimeMillis();
            MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, lastX, lastY, 0);
            workspace.handleExternalSwipe(cancel);
            cancel.recycle();
        }
    }

    /** Window thread. */
    private void removeOverlay() {
        View view = overlayView;
        overlayView = null;
        if (view != null) {
            try {
                // Immediate: a plain removeView() finishes on a later message of this thread,
                // and the thread quits right below.
                windowManager.removeViewImmediate(view);
            } catch (RuntimeException e) {
                Log.w(TAG, "Cannot remove the status bar swipe strip", e);
            }
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
