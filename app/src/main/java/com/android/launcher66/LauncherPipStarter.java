package com.android.launcher66;

import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.WakeDetection;
import com.syu.util.WindowHost;
import com.syu.util.WindowHostVdClient;
import com.syu.util.WindowUtil;

/**
 * When the launcher asks WindowUtil for its PiP panes: the throttled initPip() every resume, home
 * and workspace path goes through, and the watchdog that forces the panes when they did not come
 * up. The panes themselves are built by WindowUtil and WindowHost. Split out of Launcher.
 */
final class LauncherPipStarter {

    // Not final: field initializers below use it in lambdas, which javac rejects for a blank final.
    private Launcher mLauncher;

    LauncherPipStarter(Launcher launcher) {
        mLauncher = launcher;
    }

    static final long PIP_INIT_THROTTLE_MS = 700L;

    static final long PIP_WATCHDOG_DELAY_MS = 1200L;

    static final int  PIP_WATCHDOG_MAX_RETRIES = 2;

    boolean mPipInitPending = false;

    long mLastPipInitMs = 0L;

    Runnable mPipWatchdogRunnable;

    int mPipWatchdogRetries = 0;

    void schedulePipWatchdog(String source) {
        cancelPipWatchdog();
        if (!mLauncher.mPrefs.getBoolean(Keys.USER_LAYOUT, false)) return;
        if (!mLauncher.mPrefs.getBoolean(Keys.DISPLAY_PIP, true)) return;
        // After the sleep signal the panes are meant to be down (WindowUtil.removePip()), and the
        // launcher only comes to the front for the home press that parks it. A watchdog armed by
        // that would force the panes up twice and log an error for a screen that is off.
        if (WakeDetection.skipPipWork("pipWatchdog")) {
            mPipWatchdogRetries = 0;
            return;
        }

        mPipWatchdogRunnable = () -> {
            mPipWatchdogRunnable = null;
            runPipWatchdog(source);
        };
        mLauncher.mHandler.postDelayed(mPipWatchdogRunnable, PIP_WATCHDOG_DELAY_MS);
    }

    public void cancelPipWatchdog() {
        if (mPipWatchdogRunnable != null) {
            mLauncher.mHandler.removeCallbacks(mPipWatchdogRunnable);
            mPipWatchdogRunnable = null;
        }
    }

    void runPipWatchdog(String source) {
        if (WakeDetection.skipPipWork("pipWatchdog")) {
            // Slept after the watchdog was armed: no retries, no error.
            mPipWatchdogRetries = 0;
            return;
        }
        // The drawer's close starts the panes once it is gone (D-134): no forcing them under it
        if (DrawerPipGate.blocks()) {
            mPipWatchdogRetries = 0;
            return;
        }
        if (mLauncher.mPaused || mLauncher.mWorkspace == null) return;
        if (mLauncher.isAllAppsVisible()) return;
        if (mLauncher.mState != Launcher.State.WORKSPACE) return;
        if (mLauncher.helpers.isInOverviewMode() || mLauncher.helpers.isInAllApps() || mLauncher.helpers.isInWidgets()) return;
        if (mLauncher.mDragController != null && mLauncher.mDragController.isDragging()) return;

        if (mLauncher.mColdPip != null && (!mLauncher.mColdPip.canBuild()
                || WindowUtil.isPipRebuildInProgress())) {
            mLauncher.mColdPip.request("watchdog", false);
            return;
        }
        if (WindowUtil.isPipOnScreen()) {
            mPipWatchdogRetries = 0;
            return;
        }
        // No host for the panes yet: forcing them does nothing, and they start when it attaches.
        if (WindowHostVdClient.panesAwaitHost()) {
            mPipWatchdogRetries = 0;
            Log.d(Launcher.TAG, "pipWatchdog(" + source + "): no VD host yet, the panes start when it attaches");
            return;
        }

        if (mPipWatchdogRetries >= PIP_WATCHDOG_MAX_RETRIES) {
        Log.e(Launcher.TAG, "pipWatchdog(" + source + "): PiP still did not start after "
                + mPipWatchdogRetries + " attempts - giving up");
        mPipWatchdogRetries = 0;
        return;
        }

        mPipWatchdogRetries++;
        Log.w(Launcher.TAG, "pipWatchdog(" + source + "): PiP did not start, forcing it (attempt "
                + mPipWatchdogRetries + ")");
        mLauncher.onResumePip = false;
        mLauncher.onBackPip = false;
        mLauncher.onWorkspacePip = false;
        initPip("pipWatchdog", null, true);          

        mPipWatchdogRunnable = () -> {
            mPipWatchdogRunnable = null;
            runPipWatchdog(source + "+retry");
        };
        mLauncher.mHandler.postDelayed(mPipWatchdogRunnable, PIP_WATCHDOG_DELAY_MS);
    }

    private static final String HOST_START = "VD host starting";
    private boolean prepareAfterBind;
    private int prepareGeneration;

    // Earlier starts may all have run before Shizuku was usable. Give that home one
    // unforced retry. The ordinary attach callback still covers every skipped case.
    void onVdHostStarting() {
        if (mLastPipInitMs == 0 || mPipInitPending || !canPreparePanes()) return;
        prepareGeneration = DrawerPipGate.generation();
        prepareAfterBind = true;
        if (!mLauncher.mWorkspaceLoading) onWorkspaceBound();
    }

    void onWorkspaceBound() {
        if (!prepareAfterBind) return;
        prepareAfterBind = false;
        if (prepareGeneration != DrawerPipGate.generation() || !canPreparePanes()) return;
        initPip(HOST_START, null, false);
    }

    private boolean canPreparePanes() {
        return Launcher.getLauncher() == mLauncher && !mLauncher.mPaused && mLauncher.allowPip
                && !mLauncher.isFinishing() && !mLauncher.isDestroyed()
                && mLauncher.mState == Launcher.State.WORKSPACE && mLauncher.mWorkspace != null
                && mLauncher.mDragController != null && mLauncher.mAppsCustomizeTabHost != null
                && !DrawerPipGate.blocks() && !mLauncher.isAppsCustomizeVisibleOrOpening()
                && mLauncher.mPrefs.getBoolean(Keys.USER_LAYOUT, false)
                && mLauncher.mPrefs.getBoolean(Keys.DISPLAY_PIP, true)
                && !WindowHostVdClient.isPrivilegedHostAttached()
                && WindowUtil.getActiveWindowHost() == null && !WindowUtil.isPipRebuildInProgress();
    }

    void cancelHostPreparation() {
        prepareAfterBind = false;
        if (hostInitPending) cancelPendingInit();
    }

    private boolean hostInitPending;

    /** The check of initPip() waiting for its delay, so that the drawer's opening can take it back. */
    private Runnable mPipInitRunnable;

    /** Takes back a start that waits for its delay (the drawer opens, or its close starts the panes itself). */
    void cancelPendingInit() {
        if (mLauncher.mColdPip != null) mLauncher.mColdPip.cancel();
        prepareAfterBind = false;
        hostInitPending = false;
        if (mPipInitRunnable != null) {
            mLauncher.mHandler.removeCallbacks(mPipInitRunnable);
            mPipInitRunnable = null;
        }
        mPipInitPending = false;
    }

    boolean initPip(String whereInitiated, View view, boolean forceOpen) {
        // Reopening the panes makes the players hosted there announce playback
        // on their own; that must not be taken for the user switching source.
        // Set before the throttle below, so coalesced calls still extend it.
        NotificationListener mediaListener = NotificationListener.getInstance();
        if (mediaListener != null) {
            mediaListener.suppressAutoSourceSwitch();
        }

        long now = SystemClock.uptimeMillis();
        boolean hostStart = HOST_START.equals(whereInitiated);
        if (!forceOpen && (mPipInitPending || (!hostStart && now - mLastPipInitMs < PIP_INIT_THROTTLE_MS))) {
            Log.d(whereInitiated, "startMapPip coalesced");
            return false;
        }
        mPipInitPending = true;
        hostInitPending = hostStart;

        // The page is stationary while the drawer moves. Do not spend the entire slide waiting for it.
        final boolean underDrawer = forceOpen && PipStartRule.START_AFTER_DRAWER.equals(whereInitiated);
        final int drawerGeneration = DrawerPipGate.generation();
        mPipInitRunnable = ()-> {
            mPipInitRunnable = null;
            mPipInitPending = false;
            hostInitPending = false;
            if (hostStart && (drawerGeneration != DrawerPipGate.generation()
                    || mLauncher.mWorkspaceLoading || !canPreparePanes())) return;
            if (underDrawer && (mLauncher.mPaused || !DrawerPipGate.stillWanted(drawerGeneration))) return;
            boolean homeReady = mLauncher.helpers.displayStateBoolean()
                    && !mLauncher.helpers.isFirstPreferenceWindow()
                    && !mLauncher.helpers.isWallpaperWindow()
                    && !mLauncher.helpers.isInOverviewMode()
                    && !mLauncher.mDragController.isDragging()
                    && !mLauncher.helpers.allAppsVisibility(mLauncher.mAppsCustomizeTabHost.getVisibility());
            boolean listOpenPath = !mLauncher.helpers.userWasInRecents() && mLauncher.helpers.isListOpen()
                    && !mLauncher.helpers.pipsAdded();
            // The drawer is asked now, after the delay, and stops a forced start too (PipStartRule, D-134)
            boolean drawer = DrawerPipGate.blocks();
            boolean shouldStartPip = PipStartRule.shouldStart(homeReady, listOpenPath, forceOpen, drawer);

            if (shouldStartPip) {
                Log.d(whereInitiated, "startMapPip");
                mLastPipInitMs = SystemClock.uptimeMillis();
                if (!mLauncher.deferColdPip(whereInitiated, forceOpen)) WindowUtil.startMapPip(forceOpen);
            } else {
                Log.w(whereInitiated, "startMapPip SKIPPED"
                        + " display=" + mLauncher.helpers.displayStateBoolean()
                        + " prefWin=" + mLauncher.helpers.isFirstPreferenceWindow()
                        + " wallpaper=" + mLauncher.helpers.isWallpaperWindow()
                        + " overview=" + mLauncher.helpers.isInOverviewMode()
                        + " dragging=" + mLauncher.mDragController.isDragging()
                        + " allApps=" + mLauncher.helpers.allAppsVisibility(mLauncher.mAppsCustomizeTabHost.getVisibility())
                        + " wasInRecents=" + mLauncher.helpers.userWasInRecents()
                        + " listOpen=" + mLauncher.helpers.isListOpen()
                        + " drawer=" + drawer);
            }
            mLauncher.helpers.setFirstPreferenceWindow(false);
            mLauncher.helpers.setWallpaperWindow(false);
            mLauncher.helpers.setWasInRecents(false);
        };
        if (underDrawer) {
            mPipInitRunnable.run();
        } else {
            mLauncher.mHandler.postDelayed(mPipInitRunnable, 250);
        }

        return true;
    }
}
