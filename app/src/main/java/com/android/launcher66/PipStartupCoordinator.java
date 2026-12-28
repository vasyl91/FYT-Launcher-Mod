package com.android.launcher66;

import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import android.view.View;

import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.WakeDetection;
import com.syu.util.WindowHostVdClient;
import com.syu.util.WindowUtil;

/**
 * One cold non-FYT home, until its first windowed pane set. The host connects independently.
 * Decisions run on main. The worker only reads the ticket before committing a request.
 */
final class PipStartupCoordinator implements WindowHostVdClient.Listener {
    private final Launcher home;
    private final Gate gate = new Gate();
    private final long since = SystemClock.uptimeMillis();
    private boolean first, page, shortcuts, bindingHost, stopped;
    private int frame;
    private Runnable frameFallback;
    private Runnable splash;
    private long requestedAt;
    private volatile int ticket;

    /** Keep access and layout independent. Only a fresh request may cross a drawer opening. */
    static final class Gate {
        boolean bound, pending, force, submitted;
        private int generation;

        void request(int drawer, boolean forced) {
            if (generation != drawer) cancel();
            generation = drawer;
            pending = true;
            force |= forced;
        }

        boolean take(int drawer, boolean connected, boolean safe) {
            if (generation != drawer) cancel();
            if (!bound || !pending || submitted || !connected || !safe) return false;
            submitted = true;
            return true;
        }

        void cancel() {
            pending = force = submitted = false;
        }
    }

    PipStartupCoordinator(Launcher home) {
        this.home = home;
        WindowHostVdClient.addListener(this);
        trace("CP0", "host=" + WindowHostVdClient.hostSourceName());
    }

    void firstFrame() {
        if (stopped || first) return;
        first = true;
        trace("CP1", "first frame");
        splash = WindowUtil.prewarmConfiguredPipPackages(home, true);
        prepareIcons();
    }

    void pageFrame() {
        if (page || stopped) return;
        page = true;
        if (BuildConfig.DEBUG && home.mWorkspace != null) {
            trace("CP2", "page=" + home.mWorkspace.getCurrentPage() + " size="
                    + home.mWorkspace.getWidth() + "x" + home.mWorkspace.getHeight());
        }
    }

    void shortcutsBound() {
        if (shortcuts || stopped) return;
        shortcuts = true;
        trace("CP3", "shortcuts bound");
        prepareIcons();
    }

    private void prepareIcons() {
        if (splash == null || !shortcuts) return;
        Runnable task = splash;
        splash = null;
        try {
            task.run();
        } catch (RuntimeException unavailable) {
            Log.w("Launcher.PipStartup", "Preparing covers when the panes open", unavailable);
        }
    }

    void loading() {
        gate.bound = false;
        gate.submitted = false;
        ticket++;
        cancelFrame();
    }

    void workspaceBound() {
        if (stopped || gate.bound || frameFallback != null || home.mWorkspaceLoading || home.mPaused
                || home.mWorkspace == null) return;
        int id = ++frame;
        // A frame callback itself precedes traversal. Post out of it to let the widgets draw first.
        frameFallback = () -> afterFrame(id, true);
        home.mHandler.postDelayed(frameFallback, 300);
        home.mWorkspace.postInvalidateOnAnimation();
        Choreographer.getInstance().postFrameCallback(
                time -> home.mHandler.post(() -> afterFrame(id, false)));
    }

    private void afterFrame(int id, boolean fallback) {
        if (frame != id || stopped) return;
        if (home.mWorkspaceLoading || home.mPaused || !laidOut()) {
            if (fallback) cancelFrame();
            return;
        }
        cancelFrame();
        // Empty pages, direct binds and a lost frame callback have no earlier checkpoint.
        firstFrame();
        pageFrame();
        shortcutsBound();
        gate.bound = true;
        trace("CP4", fallback ? "layout verified" : "post-widget frame");
        request("workspace", false);
    }

    private void cancelFrame() {
        frame++;
        if (frameFallback != null) home.mHandler.removeCallbacks(frameFallback);
        frameFallback = null;
    }

    void drawerBound() {
        trace("CP5", "drawer bound");
        evaluate();
    }

    void hostStarting() {
        bindingHost = true;
        trace("host", "binding");
    }

    @Override public void onHostChanged(boolean available) {
        if (stopped) return;
        bindingHost = false;
        trace("CP7", "available=" + available + " host=" + WindowHostVdClient.hostSourceName());
        if (available) request("host", false);
    }

    void request(String source, boolean force) {
        if (stopped || home.mPaused || DrawerPipGate.blocks()) return;
        if (!gate.pending) requestedAt = SystemClock.uptimeMillis();
        gate.request(DrawerPipGate.generation(), force);
        trace("request", source);
        if (!home.mWorkspaceLoading && !gate.bound) workspaceBound();
        evaluate();
    }

    void postRequest(String source, boolean force, int delayMs) {
        int id = ticket;
        int drawer = DrawerPipGate.generation();
        home.mHandler.postDelayed(() -> {
            if (id == ticket && DrawerPipGate.stillWanted(drawer)) request(source, force);
        }, delayMs);
    }

    private boolean laidOut() {
        Workspace view = home.mWorkspace;
        return view != null && view.isAttachedToWindow() && view.getWindowVisibility() == View.VISIBLE
                && view.isLaidOut() && view.getWidth() > 0 && view.getHeight() > 0;
    }

    private boolean safe() {
        return !stopped && Launcher.getLauncher() == home && !home.isFinishing() && !home.isDestroyed()
                && home.allowPip && !home.mPaused && !home.mWorkspaceLoading && laidOut()
                && home.mState == Launcher.State.WORKSPACE && !DrawerPipGate.blocks()
                && !home.isAppsCustomizeVisibleOrOpening() && !home.mWorkspace.isPageMoving()
                && home.mDragController != null && !home.mDragController.isDragging()
                && !home.helpers.isInOverviewMode() && !home.helpers.isInWidgets()
                && !home.helpers.isInAllApps() && !home.helpers.isFirstPreferenceWindow()
                && !home.helpers.isWallpaperWindow() && home.helpers.displayStateBoolean()
                && home.mPrefs.getBoolean(Keys.USER_LAYOUT, false)
                && home.mPrefs.getBoolean(Keys.DISPLAY_PIP, true)
                && !WakeDetection.skipPipWork("coldPip");
    }

    private void evaluate() {
        if (stopped || !gate.pending || gate.submitted) return;
        if (!gate.bound) {
            trace("defer", "workspace");
            return;
        }
        if (!WindowHostVdClient.startupHostReady()) {
            trace("defer", bindingHost ? "binding" : "access");
            return;
        }
        int drawer = DrawerPipGate.generation();
        if (!gate.take(drawer, true, safe() && !WindowUtil.isPipRebuildInProgress())) {
            trace("defer", "home busy");
            return;
        }
        int id = ++ticket;
        trace("dispatch", "waitMs=" + (SystemClock.uptimeMillis() - requestedAt)
                + " host=" + WindowHostVdClient.hostSourceName());
        WindowUtil.startColdPip(home, gate.force, drawer, () -> ticket == id, () -> {
            if (ticket == id) gate.submitted = false;
        });
        if (home.mPipStarter.mPipWatchdogRetries == 0) home.mPipStarter.schedulePipWatchdog("coldPip");
    }

    /** Last check on main, after the worker and any wait for sys.boot_completed. */
    boolean canBuild() {
        return gate.bound && gate.pending && DrawerPipGate.stillWanted(gate.generation)
                && safe() && WindowHostVdClient.startupHostReady();
    }

    void cancel() {
        ticket++;
        gate.cancel();
        cancelFrame();
    }

    void stop() {
        stopped = true;
        cancel();
        splash = null;
        WindowHostVdClient.removeListener(this);
    }

    private void trace(String stage, String detail) {
        if (BuildConfig.DEBUG) {
            long now = SystemClock.uptimeMillis();
            Log.d("Launcher.PipStartup", stage + " " + detail + " after=" + (now - since)
                    + "ms (uptime " + now + ")");
        }
    }
}
