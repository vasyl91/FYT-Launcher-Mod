package com.android.launcher66;

import android.accessibilityservice.AccessibilityService;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Process;
import android.util.Log;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Toast;

import com.android.launcher66.settings.SettingsActivity;
import com.android.launcher66.settings.StateAccessibilityService;
import com.syu.util.FytPackage;

/**
 * Does what a gesture of the home screen or the Home button is set to do ({@link GestureChoice}).
 *
 * <p>The rules:
 * <ul>
 *   <li>It is called on the main thread, once the touch that asks for it is over for the views: the pages open no overview
 *       while they are held.</li>
 *   <li>Nothing of the system is changed. The status bar and the bar that hide by themselves are shown or put away for
 *       now, their settings stay.</li>
 *   <li>What cannot be done here says so in a toast; the choice stays.</li>
 * </ul>
 */
public final class GestureActions {

    private static final String TAG = "GestureActions";

    private GestureActions() {
    }

    /** @param since when the gesture began, {@code SystemClock.uptimeMillis()} (Workspace.toggleAutoHideBar) */
    static void perform(Launcher launcher, GestureChoice choice, long since) {
        haptic(launcher, choice);
        if (choice.kind == GestureChoice.Kind.APP) {
            openApp(launcher, ComponentName.unflattenFromString(choice.target));
            return;
        }
        if (choice.shortcut()) {
            GestureShortcuts.open(launcher, choice);
            return;
        }
        switch (choice.action) {
            case APP_DRAWER -> launcher.onClickAllAppsButton();
            case DEFAULT_PAGE -> launcher.getWorkspace().moveToDefaultScreen(true);
            case JUMP_TO_PAGE -> jumpToPage(launcher, choice.page);
            case DESKTOP_PREVIEWS -> desktopPreviews(launcher);
            case RECENT_APPS -> recentApps(launcher);
            case NOTIFICATIONS -> StatusBarPanel.expand(launcher);
            case QUICK_SETTINGS -> quickSettings(launcher);
            case TOGGLE_STATUS_BAR -> {
                if (!launcher.toggleStatusBarPeek("a gesture")) PopupOperations.unavailable(launcher);
            }
            case TOGGLE_DOCK -> {
                if (!launcher.getWorkspace().toggleAutoHideBar(since)) PopupOperations.unavailable(launcher);
            }
            case SCREEN_LOCK -> DoubleTapActions.lock(launcher);
            case SCREEN_OFF -> DoubleTapActions.screenOff(launcher);
            case ASSISTANT -> assistant(launcher);
            case LAUNCHER_SETTINGS -> launcher.onClickSettingsButton(null);
            case NONE -> { }
        }
    }

    /** An app as its icon opens it (AppInfo): it goes to the front of the vertical bar's list, the radio stops the music. */
    private static void openApp(Launcher launcher, ComponentName app) {
        if (app == null) return;
        if (app.equals(new ComponentName(launcher, SettingsActivity.class))) {
            launcher.onClickSettingsButton(null);
            return;
        }
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        if (!launcher.startActivitySafely(null, intent, "a gesture")) return;
        if (app.getClassName().contains("com.syu.radio")) launcher.stopMusic();
        launcher.mMusicWidget.refreshLeftCycleForIntent(intent);
    }

    /** "Haptic feedback" of the choice, when the gesture is recognized. */
    static void haptic(Launcher launcher, GestureChoice choice) {
        if (choice.haptic) haptic(launcher.getWorkspace());
    }

    /**
     * The vibration of "Haptic feedback", also as the sample its dialog gives. For Android it is touch feedback: the system
     * drops it without a word while the user has that, or every vibration, turned off, and in power saving. Since Android 13
     * no app may pass that setting over, and the launcher does not try to on an older one.
     */
    public static void haptic(View view) {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
    }

    private static void jumpToPage(Launcher launcher, int page) {
        Workspace workspace = launcher.getWorkspace();
        if (!workspace.moveToPage(page)) {
            Toast.makeText(launcher, launcher.getString(R.string.start_page_missing, page, workspace.getChildCount()),
                    Toast.LENGTH_LONG).show();
        }
    }

    /** The overview, as a long press on empty space opens it (Launcher.onLongClick). */
    private static void desktopPreviews(Launcher launcher) {
        Workspace workspace = launcher.getWorkspace();
        if (launcher.isDraggingEnabled() && !launcher.isWorkspaceLocked() && launcher.mState == Launcher.State.WORKSPACE
                && !workspace.isInOverviewMode() && workspace.enterOverviewMode()) {
            launcher.hideHotseat(true, true);
        }
    }

    /**
     * Whether an action cannot work before the launcher's accessibility service is on. The recent apps need it, except for
     * the system uid of a FYT unit, which may press the system's key; the quick settings where the platform refuses its
     * own method to an app.
     */
    public static boolean needsAccessibility(GestureAction action) {
        if (StateAccessibilityService.isRunning()) return false;
        return action == GestureAction.RECENT_APPS ? Process.myUid() != Process.SYSTEM_UID
                : action == GestureAction.QUICK_SETTINGS && !StatusBarPanel.quickSettingsWithoutService();
    }

    private static void recentApps(Launcher launcher) {
        if (!StateAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_RECENTS)
                && !EdgeInject.key(launcher, KeyEvent.KEYCODE_APP_SWITCH)) {
            sayAccessibility(launcher);
        }
    }

    private static void quickSettings(Launcher launcher) {
        if (!StatusBarPanel.expandQuickSettings(launcher)) sayAccessibility(launcher);
    }

    private static void sayAccessibility(Launcher launcher) {
        Toast.makeText(launcher, R.string.gesture_needs_accessibility, Toast.LENGTH_LONG).show();
    }

    /** The assistant's voice screen, else the assistant itself, else the voice app of a FYT unit. */
    private static void assistant(Launcher launcher) {
        if (!start(launcher, new Intent(Intent.ACTION_VOICE_COMMAND)) && !start(launcher, new Intent(Intent.ACTION_ASSIST))
                && !start(launcher, FytPackage.getLaunchIntent(launcher, FytPackage.voiceAction))) {
            Toast.makeText(launcher, R.string.activity_not_found, Toast.LENGTH_SHORT).show();
        }
    }

    private static boolean start(Launcher launcher, Intent intent) {
        if (intent == null) return false;
        try {
            launcher.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            Log.i(TAG, "Nothing opened for " + intent.getAction() + ": " + e.getMessage());
            return false;
        }
    }
}
