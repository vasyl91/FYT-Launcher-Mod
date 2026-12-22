package com.android.launcher66;

import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.Lifecycle;

import com.android.launcher66.settings.HomeAppPrompt;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.UpdateNotice;
import com.android.launcher66.settings.WakeDetection;

/**
 * The notices the home screen shows by itself, by the rules of {@link StartNoticePlan}: 5 s after a wake or 15 s after a
 * restart of the device the one about an update, and Android's question for the default home app.
 *
 * <p><b>The start of the launcher knows nothing of this</b> (claude/STARTUP_PROTECTION.md). It is made in the work
 * LauncherApplication puts off until the start and the boot's stall are over, and follows the activities from there by
 * itself, so the launcher's own onStart() and onResume() are as they were. A restart of the device is therefore counted
 * then, and its notice comes no earlier than that. Nothing is shown before the home is bound, during a drag, or over
 * another app: a notice that is due waits until the home screen is in front again.
 *
 * <p>An opening from another app is a return of the launcher after it was stopped for {@link #AWAY_MS} at least, and not
 * right after a wake: the system stops and starts the launcher then by itself. A return from a screen of the launcher's
 * own is none: not from its settings and the other activities of this process, which are seen here, and not from its
 * wallpaper picker, which has a process of its own and is announced ({@link #ownPickerOpened}). Main thread only.
 */
public final class StartNotices implements Application.ActivityLifecycleCallbacks {

    private static final String TAG = "StartNotices";

    /** The request code of Android's question; its answer needs nothing of the launcher (Launcher.onActivityResult). */
    static final int REQUEST_HOME = 1020;

    private static final long AFTER_WAKE_MS = 5_000L;
    private static final long AFTER_BOOT_MS = 15_000L;
    /** The home screen stays in front this long before anything is counted or shown. */
    private static final long SETTLE_MS = 1_000L;
    private static final long AWAY_MS = 1_000L;
    private static final long WAKE_RETURN_MS = 5_000L;
    /** The home is still being bound, or something is dragged: asked again after this. */
    private static final long BUSY_MS = 2_000L;
    /** Without an answer from the network: tried again after this, and so often in a cycle. */
    private static final long RETRY_MS = 10_000L;
    private static final int TRIES = 6;

    private static StartNotices sInstance;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final StartNoticePlan mPlan;
    private final UpdateNotice mNotice;
    private final Runnable mDue = () -> act(false);
    private final Runnable mSettled = this::settled;

    /** The launcher while it is resumed. */
    private Launcher mFront;
    /** The other screens of the launcher that are started: its settings, the pickers. */
    private int mOthers;
    /** The launcher's own wallpaper picker was opened and no screen of this process has come to the front since. */
    private boolean mOwnPicker;
    private long mStoppedAt;
    private boolean mReturned;
    private long mNotBefore;
    private int mTries;

    private StartNotices(Application app) {
        mPlan = new StartNoticePlan(new Counts(HomePrefs.of(app)));
        mNotice = new UpdateNotice(app, mPlan::updateDone);
    }

    /** From the work put off after the start of the process (LauncherApplication.runDeferredStartupWork), once. */
    static void start(Application app, boolean coldBoot) {
        if (sInstance != null) return;
        StartNotices notices = new StartNotices(app);
        sInstance = notices;
        app.registerActivityLifecycleCallbacks(notices);
        Launcher launcher = Launcher.getLauncher();
        if (launcher != null && launcher.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
            notices.mFront = launcher;
        }
        long sinceWake = WakeDetection.msSinceWake();
        if (coldBoot) {
            notices.cycle("restart", AFTER_BOOT_MS - (SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()));
        } else if (sinceWake >= 0L) {
            // Android ended the process during the sleep, or it woke before this was made
            notices.cycle("wake", AFTER_WAKE_MS - sinceWake);
        }
    }

    /** From WakeDetection, at every wake. A wake before start() is seen there. */
    public static void onWake() {
        if (sInstance != null) sInstance.cycle("wake", AFTER_WAKE_MS);
    }

    /** The launcher's own wallpaper picker was started: Home from there is no opening from another app. */
    public static void ownPickerOpened() {
        if (sInstance != null) sInstance.mOwnPicker = true;
    }

    private void cycle(String why, long delayMs) {
        long delay = Math.max(0L, delayMs);
        mPlan.cycle();
        mTries = 0;
        mNotBefore = SystemClock.elapsedRealtime() + delay;
        mHandler.removeCallbacks(mDue);
        if (mPlan.updateDue()) {
            Log.i(TAG, "An update is looked for in " + delay + " ms (" + why + ")");
            mHandler.postDelayed(mDue, delay);
        }
    }

    private void settled() {
        long sinceWake = WakeDetection.msSinceWake();
        boolean opening = mReturned && !WakeDetection.isAsleep() && (sinceWake < 0L || sinceWake > WAKE_RETURN_MS);
        mReturned = false;
        if (opening) mPlan.opened();
        act(opening);
    }

    /** The home screen may be in front: what is due now, if anything. */
    private void act(boolean opening) {
        Launcher launcher = mFront;
        // Not in front: the next resume asks again
        if (launcher == null || WakeDetection.isAsleep()) return;
        if (mNotice.busy()) {
            mNotice.attach(launcher);
            return;
        }
        StartNoticePlan.Step step = mPlan.next(opening, SystemClock.elapsedRealtime() >= mNotBefore);
        if (step == StartNoticePlan.Step.NOTHING) return;
        if (!Launcher.homeBound() || launcher.getDragController().isDragging()) {
            again(BUSY_MS);
            return;
        }
        if (step == StartNoticePlan.Step.LOOK_FOR_UPDATE) {
            lookForUpdate();
        } else {
            HomeAppPrompt.ask(launcher, REQUEST_HOME, () -> mFront == launcher && !mNotice.busy(), mPlan::homeDone);
        }
    }

    private void again(long delayMs) {
        mHandler.removeCallbacks(mDue);
        if (mPlan.updateDue()) mHandler.postDelayed(mDue, delayMs);
    }

    private void lookForUpdate() {
        mNotice.look(new UpdateNotice.Look() {
            @Override
            public void found() {
                if (mFront != null) mNotice.attach(mFront);
            }

            @Override
            public void upToDate() {
                mPlan.updateDone();
            }

            @Override
            public void unknown() {
                if (++mTries < TRIES) {
                    again(RETRY_MS);
                } else {
                    mPlan.updateUnknown();
                }
            }
        });
    }

    @Override
    public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle state) {
        // A new activity of the launcher (another night mode, language) is no opening from another app
        if (activity instanceof Launcher) mStoppedAt = 0L;
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
        if (!(activity instanceof Launcher)) {
            mOthers++;
            return;
        }
        mReturned = mStoppedAt > 0L && mOthers == 0 && !mOwnPicker && SystemClock.elapsedRealtime() - mStoppedAt >= AWAY_MS;
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
        mOwnPicker = false;
        if (!(activity instanceof Launcher)) return;
        mFront = (Launcher) activity;
        mHandler.removeCallbacks(mSettled);
        mHandler.postDelayed(mSettled, SETTLE_MS);
    }

    @Override
    public void onActivityPaused(@NonNull Activity activity) {
        if (!(activity instanceof Launcher) || mFront != activity) return;
        mFront = null;
        mHandler.removeCallbacks(mSettled);
        mNotice.paused(activity);
    }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
        if (!(activity instanceof Launcher)) {
            mOthers = Math.max(0, mOthers - 1);
            return;
        }
        mStoppedAt = SystemClock.elapsedRealtime();
        mReturned = false;
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle state) {
    }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
        mNotice.detach(activity);
    }

    /** The counts, in the launcher's settings: in memory there, written off the main thread by apply(). */
    private static final class Counts implements StartNoticePlan.Store {
        private static final String CYCLES = "update_notice_cycles";
        private static final String OPENINGS = "home_app_prompt_openings";
        private final SharedPreferences prefs;

        Counts(SharedPreferences prefs) {
            this.prefs = prefs;
        }

        @Override
        public int cycles() {
            return prefs.getInt(CYCLES, 0);
        }

        @Override
        public void cycles(int count) {
            prefs.edit().putInt(CYCLES, count).apply();
        }

        @Override
        public int openings() {
            return prefs.getInt(OPENINGS, 0);
        }

        @Override
        public void openings(int count) {
            prefs.edit().putInt(OPENINGS, count).apply();
        }

        @Override
        public boolean updatesOn() {
            return prefs.getBoolean(Keys.UPDATE_NOTICE, true);
        }

        @Override
        public boolean homeOn() {
            return prefs.getBoolean(Keys.HOME_APP_PROMPT, true);
        }
    }
}
