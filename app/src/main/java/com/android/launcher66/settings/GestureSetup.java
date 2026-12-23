package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Vibrator;
import android.util.Log;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.android.launcher66.DoubleTapActions;
import com.android.launcher66.GestureAction;
import com.android.launcher66.GestureActions;
import com.android.launcher66.GestureChoice;
import com.android.launcher66.GestureInput;
import com.android.launcher66.GestureSettings;
import com.android.launcher66.GestureShortcuts;
import com.android.launcher66.LauncherModel;
import com.android.launcher66.R;
import com.android.launcher66.WorkspaceScreenPlan;

/**
 * Stores what a gesture does, after what the action asks for first, and opens the settings an action has (the gear).
 *
 * <p>The rules:
 * <ul>
 *   <li>"Screen lock" is stored only after the warning, unless locking is allowed already ("Allow screen lock"): a unit
 *       without buttons may not turn its screen on again. Its gear opens the page "Screen lock method".</li>
 *   <li>"Jump to page" asks for the page first; its gear asks again.</li>
 *   <li>An action that needs the accessibility service while it is off says so and offers its page. Without a way to
 *       work it is not stored.</li>
 *   <li>"Haptic feedback" is asked for only where the device can vibrate.</li>
 * </ul>
 * One dialog at a time; the screen dismisses it with its view.
 */
final class GestureSetup {

    private static final String TAG = "GestureSetup";

    private final Fragment screen;
    private final SharedPreferences prefs;
    private AlertDialog dialog;
    private Boolean vibrates;

    GestureSetup(Fragment screen, SharedPreferences prefs) {
        this.screen = screen;
        this.prefs = prefs;
    }

    /** An action was tapped in the list; {@code stored} runs once it is the choice. */
    void choose(GestureInput input, GestureAction action, Runnable stored) {
        GestureChoice before = GestureSettings.stored(prefs, input);
        GestureChoice choice = before.is(action) ? before : GestureChoice.action(action);
        switch (action) {
            case JUMP_TO_PAGE -> askForPage(input, choice, stored);
            case SCREEN_LOCK -> {
                if (DoubleTapActions.lockAllowed(prefs)) storeLock(input, stored);
                else askForLock(input, stored);
            }
            case SCREEN_OFF -> {
                store(input, choice, stored);
                Toast.makeText(context().getApplicationContext(), R.string.gesture_screen_off_hint, Toast.LENGTH_LONG).show();
            }
            default -> {
                if (GestureActions.needsAccessibility(action)) askForAccessibility(input, choice, stored);
                else store(input, choice, stored);
            }
        }
    }

    /** Stores a choice as it is. The shortcuts an app publishes are kept for as long as one of the inputs has them. */
    void store(GestureInput input, GestureChoice choice, Runnable stored) {
        GestureChoice before = GestureSettings.stored(prefs, input);
        Log.i(TAG, input.key + ": " + choice);
        prefs.edit().putString(input.key, choice.store()).apply();
        keepShortcuts(before);
        keepShortcuts(choice);
        stored.run();
    }

    private void keepShortcuts(GestureChoice changed) {
        if (changed.kind != GestureChoice.Kind.SHORTCUT_ID) return;
        Context app = context().getApplicationContext();
        LayoutSettings.catalogs.execute(() -> GestureShortcuts.keepChosen(app, prefs, changed.owner));
    }

    /** Whether the choice has settings of its own, behind a gear. */
    boolean hasOptions(GestureChoice choice) {
        return choice.is(GestureAction.SCREEN_LOCK) || choice.is(GestureAction.JUMP_TO_PAGE)
                || choice.action.hasHaptic() && vibrates();
    }

    /** The gear of an input's row; {@code changed} runs once something was stored. */
    void options(GestureInput input, Runnable changed) {
        GestureChoice choice = GestureSettings.chosen(prefs, input);
        if (choice.is(GestureAction.SCREEN_LOCK)) openLockMethod();
        else if (choice.is(GestureAction.JUMP_TO_PAGE)) askForPage(input, choice, changed);
        else if (choice.action.hasHaptic()) askForHaptic(input, choice, changed);
    }

    /** "Screen lock method": how the screen locks, whether it may, and "Double tap to wake". */
    void openLockMethod() {
        LayoutSettings.open(screen, "screen_lock_method");
    }

    void dismiss() {
        if (dialog != null) dialog.dismiss();
        dialog = null;
    }

    private Context context() {
        return screen.requireContext();
    }

    private void show(AlertDialog.Builder builder) {
        dismiss();
        dialog = builder.show();
    }

    /** How many pages the home screen has; 1 while they are not known. */
    static int pages() {
        WorkspaceScreenPlan.Snapshot screens = LauncherModel.getScreenSnapshot();
        return screens != null && screens.isReady() ? screens.pageCount() : 1;
    }

    private void askForPage(GestureInput input, GestureChoice choice, Runnable stored) {
        CharSequence[] numbers = new CharSequence[Math.max(choice.page, pages())];
        for (int i = 0; i < numbers.length; i++) numbers[i] = String.valueOf(i + 1);
        show(SettingsDialogs.builder(context())
                .setTitle(R.string.gesture_jump_to_page)
                .setSingleChoiceItems(numbers, choice.page - 1, (asked, which) -> {
                    asked.dismiss();
                    store(input, choice.withPage(which + 1), stored);
                })
                .setNegativeButton(android.R.string.cancel, null));
    }

    private void askForHaptic(GestureInput input, GestureChoice choice, Runnable changed) {
        boolean[] on = {choice.haptic};
        show(SettingsDialogs.builder(context())
                .setTitle(GestureLooks.name(choice.action))
                .setMultiChoiceItems(new CharSequence[] {context().getString(R.string.gesture_haptic)}, on,
                        (asked, which, checked) -> on[0] = checked)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (asked, which) -> store(input, choice.withHaptic(on[0]), changed)));
    }

    private void askForLock(GestureInput input, Runnable stored) {
        show(lockWarning(context(), () -> storeLock(input, stored)));
    }

    /** The question every time locking gets allowed, here and by "Allow screen lock". */
    static AlertDialog.Builder lockWarning(Context context, Runnable allow) {
        return SettingsDialogs.builder(context)
                .setTitle(R.string.double_tap_lock_allowed)
                .setMessage(R.string.double_tap_lock_warning)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.double_tap_lock_allow, (asked, which) -> allow.run());
    }

    private void storeLock(GestureInput input, Runnable stored) {
        // Written down also where the lock of an older version stands for it (DoubleTapActions.lockAllowed)
        prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true).apply();
        store(input, GestureChoice.action(GestureAction.SCREEN_LOCK), stored);
        if ("accessibility".equals(DoubleTapActions.lockMethod(prefs)) && !StateAccessibilityService.isRunning()) {
            DoubleTapActions.lockChosen();
        }
    }

    private void askForAccessibility(GestureInput input, GestureChoice choice, Runnable stored) {
        show(SettingsDialogs.builder(context())
                .setTitle(GestureLooks.name(choice.action))
                .setMessage(R.string.gesture_needs_accessibility)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.settings_button_text, (asked, which) -> {
                    AccessibilityPage.open(context());
                    store(input, choice, stored);
                }));
    }

    private boolean vibrates() {
        if (vibrates == null) {
            Vibrator vibrator = context().getSystemService(Vibrator.class);
            vibrates = vibrator != null && vibrator.hasVibrator();
        }
        return vibrates;
    }
}
