package com.android.launcher66;

import android.content.Intent;
import android.os.SystemClock;
import android.util.Log;

import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.Lifecycle;

import com.android.launcher66.DrawerHomeRule.Signal;
import com.android.launcher66.HomeButtonRule.Found;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.WakeDetection;
import com.syu.car.CarStates;
import com.syu.util.WindowHostVdView;
import com.syu.util.WindowUtil;

/**
 * The action of the Home button ("Gestures and input"): what a press finds on the screen, and the action itself.
 * {@link HomeButtonRule} says which press has it.
 *
 * <p>The rules:
 * <ul>
 *   <li>The way back to the home screen stays as it is. What is asked here is in memory and nothing waits: the action is a
 *       message of its own after the resume. The launcher asks only with an action chosen and its pages loaded.</li>
 *   <li>The launcher is in front when it was resumed until the press. The system pauses it, hands it the home intent and
 *       resumes it, all in one message: what {@link #pausing} noted in the same message is what the press found. An intent
 *       without that pause finds a launcher that something else had paused. Then its window must still have the focus and
 *       its task must not come from behind.</li>
 *   <li>A window without the focus has another one over it, such as the notifications, and the press closes that. Only
 *       the PiP panes take the focus beside the home screen ({@link WindowHostVdView#mayHaveFocus}).</li>
 *   <li>A press while the device still starts, or that may be a head unit's own ({@link WakeDetection#ownHomePress}), has
 *       no action.</li>
 *   <li>"Toggle dock" and "Toggle notification bar" do not bring back a bar the press itself puts away.</li>
 * </ul>
 * Main thread.
 */
final class HomeButton {

    private static final String TAG = "HomeButton";
    /** One press told twice: a phone does it at once if at all, the 7870's pairs came 0.26 s apart (log 26-10-2026). */
    private static final long ECHO_MS = 100L;
    private static final long ECHO_FYT_MS = 300L;
    /** The system closes its panels for the same press: one opened at once would go again. */
    private static final long PANELS_CLOSED_MS = 250L;

    /** What a press finds, before the launcher puts any of it away. */
    private record Screen(boolean covered, boolean barShown) { }

    private final Launcher mLauncher;
    private final HomeButtonRule mRule = new HomeButtonRule(LauncherApplication.isFytDevice() ? ECHO_FYT_MS : ECHO_MS);
    private final Runnable mAction = this::perform;
    /** The screen before the pause in the message being handled; null in every other message. */
    private Screen mPaused;
    private final Runnable mPauseOver = () -> mPaused = null;
    /** The press in progress puts away the bar that its action toggles. */
    private boolean mBarShown;

    HomeButton(Launcher launcher) {
        mLauncher = launcher;
    }

    private GestureChoice choice() {
        return TouchSettings.gesture(mLauncher, GestureInput.HOME_BUTTON);
    }

    private boolean resumed() {
        return mLauncher.getLifecycle().getCurrentState() == Lifecycle.State.RESUMED;
    }

    /** From {@code onPause}, before it closes anything: the home intent may come in this very message. */
    void pausing() {
        mPaused = screen();
        mLauncher.mHandler.postAtFrontOfQueue(mPauseOver);
    }

    /**
     * Whether the pages stay where they are for this signal of a press, because the press has the action. The home intent
     * brings the action.
     *
     * @param flags the home intent's, 0 for the other signals
     */
    boolean acts(Signal signal, int flags) {
        boolean acts = mRule.acts(signal, () -> found(signal, flags),
                HomePrefs.of(mLauncher).getBoolean(Keys.HOME_START_PAGE_FIRST, true), SystemClock.uptimeMillis());
        if (acts && signal == Signal.INTENT) {
            GestureChoice choice = choice();
            boolean panel = choice.is(GestureAction.NOTIFICATIONS) || choice.is(GestureAction.QUICK_SETTINGS);
            mLauncher.mHandler.removeCallbacks(mAction);
            mLauncher.mHandler.postDelayed(mAction, panel ? PANELS_CLOSED_MS : 0L);
        }
        return acts;
    }

    /** Whether the press of this signal has had its action: nothing more is to be done for it, or it would close what came. */
    boolean done(Signal signal) {
        return mRule.done(signal, SystemClock.uptimeMillis());
    }

    private Found found(Signal signal, int flags) {
        Screen screen = mPaused != null ? mPaused : screen();
        Workspace workspace = mLauncher.getWorkspace();
        boolean front = signal == Signal.HOME_KEY ? resumed() : mPaused != null
                || mLauncher.mHasFocus && (flags & Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT) == 0;
        Found found;
        if (!front || workspace == null) found = Found.AWAY;
        else if (ColdStart.bootStallDelayMs() > 0L || LauncherApplication.isFytDevice()
                && (CarStates.mBlackScreen != 0 || WakeDetection.ownHomePress())) found = Found.UNIT;
        else if (screen.covered) found = Found.COVERED;
        else found = workspace.getNextPage() == mLauncher.getStartPageIndex() ? Found.START_PAGE : Found.OTHER_PAGE;
        mBarShown = screen.barShown;
        Log.i(TAG, signal + " finds " + found + ", focus " + mLauncher.mHasFocus);
        return found;
    }

    private Screen screen() {
        Workspace workspace = mLauncher.getWorkspace();
        if (workspace == null) return new Screen(true, false);
        GestureChoice choice = choice();
        return new Screen(covered(workspace), choice.is(GestureAction.TOGGLE_DOCK) && workspace.autoHideBarShown()
                || choice.is(GestureAction.TOGGLE_STATUS_BAR) && mLauncher.statusBarPeeking());
    }

    private boolean covered(Workspace workspace) {
        DragController drag = mLauncher.getDragController();
        DragLayer layer = mLauncher.getDragLayer();
        return mLauncher.mState != Launcher.State.WORKSPACE || mLauncher.isAppsCustomizeVisibleOrOpening()
                || workspace.isSmall() || workspace.isSwitchingState() || workspace.getOpenFolder() != null
                || drag != null && drag.isDragging() || layer != null && layer.hasResizeFrames()
                || mLauncher.isItemMenuShowing() || mLauncher.isNotificationsDialogShowing() || ScreenOffOverlay.shown()
                || mLauncher.getSupportFragmentManager().getFragments().stream().anyMatch(f -> f instanceof DialogFragment)
                || !mLauncher.mHasFocus && !(WindowUtil.isPipOnScreen() && WindowHostVdView.mayHaveFocus());
    }

    private void perform() {
        if (!resumed() || mLauncher.mState != Launcher.State.WORKSPACE || mLauncher.getWorkspace().isSmall()) {
            Log.i(TAG, "No action: the home screen is not in front any more");
            return;
        }
        if (mBarShown) {
            Log.i(TAG, "No action: the press has put the bar away");
            return;
        }
        GestureChoice choice = choice();
        Log.i(TAG, "Home button: " + choice);
        // The check of the home screen this press began would leave the previews again
        if (choice.is(GestureAction.DESKTOP_PREVIEWS)) mLauncher.mHomeRecovery.stop("home action");
        GestureActions.perform(mLauncher, choice, SystemClock.uptimeMillis());
    }
}
