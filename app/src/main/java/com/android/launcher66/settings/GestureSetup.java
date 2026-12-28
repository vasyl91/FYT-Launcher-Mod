package com.android.launcher66.settings;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Vibrator;
import android.provider.Settings;
import android.util.Log;
import android.view.LayoutInflater;
import android.widget.ListView;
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
 *   <li>"Haptic feedback" is asked for only where the device can vibrate. Its box vibrates once when it is ticked, as the
 *       gesture will. Android drops the vibration while its own touch feedback is off and tells no app, so the dialog says
 *       what it depends on and opens those settings; the launcher leaves them as they are.</li>
 *   <li>The gear of an action that is not the choice yet makes it the choice once its dialog is confirmed, after the same
 *       questions as a tap on the action.</li>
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
        GestureChoice choice = choice(input, action);
        switch (action) {
            case JUMP_TO_PAGE -> askForPage(input, choice, stored);
            case SCREEN_LOCK -> {
                if (DoubleTapActions.lockAllowed(prefs)) storeLock(input, stored);
                else askForLock(input, stored);
            }
            case SCREEN_OFF -> {
                store(input, choice, stored);
                Toast.makeText(context().getApplicationContext(), DoubleTapActions.screenOffHint(), Toast.LENGTH_LONG).show();
            }
            default -> storeWithService(input, choice, stored);
        }
    }

    /** This action for the input: with the settings it has there, or the default ones while it is not the choice. */
    private GestureChoice choice(GestureInput input, GestureAction action) {
        GestureChoice before = GestureSettings.stored(prefs, input);
        return before.is(action) ? before : GestureChoice.action(action);
    }

    private void storeWithService(GestureInput input, GestureChoice choice, Runnable stored) {
        if (GestureActions.needsAccessibility(choice.action)) askForAccessibility(input, choice, stored);
        else store(input, choice, stored);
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

    /** Whether the action has settings of its own, behind a gear: on the row of an input and in the list of the actions. */
    boolean hasOptions(GestureAction action) {
        return action == GestureAction.SCREEN_LOCK || action == GestureAction.JUMP_TO_PAGE || action.hasHaptic() && vibrates();
    }

    /** The gear of an action; {@code stored} runs once something was stored. */
    void options(GestureInput input, GestureAction action, Runnable stored) {
        if (action == GestureAction.SCREEN_LOCK) openLockMethod();
        else if (action == GestureAction.JUMP_TO_PAGE) askForPage(input, choice(input, action), stored);
        else if (action.hasHaptic()) askForHaptic(input, choice(input, action), stored);
    }

    /** "Screen lock method": how the screen locks, whether it may, and "Double tap to wake". */
    private void openLockMethod() {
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

    private void askForHaptic(GestureInput input, GestureChoice choice, Runnable stored) {
        boolean[] on = {choice.haptic};
        AlertDialog.Builder builder = SettingsDialogs.builder(context());
        show(builder
                .setTitle(GestureLooks.name(choice.action))
                .setMultiChoiceItems(new CharSequence[] {context().getString(R.string.gesture_haptic)}, on,
                        (asked, which, checked) -> {
                            on[0] = checked;
                            if (checked) GestureActions.haptic(((AlertDialog) asked).getListView());
                        })
                .setNeutralButton(R.string.settings_button_text, null)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (asked, which) -> {
                    GestureChoice changed = choice.withHaptic(on[0]);
                    if (GestureSettings.stored(prefs, input).is(choice.action)) store(input, changed, stored);
                    else storeWithService(input, changed, stored);
                }));
        ListView list = dialog.getListView();
        list.addFooterView(LayoutInflater.from(builder.getContext()).inflate(R.layout.gesture_haptic_note, list, false), null, false);
        // Set here and not by the builder, whose buttons close the dialog: the box can be tried again at the return
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(button -> openVibrationSettings());
    }

    /** "Sound and vibration" of the system, where touch feedback has its switch. */
    private void openVibrationSettings() {
        try {
            context().startActivity(new Intent(Settings.ACTION_SOUND_SETTINGS));
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            context().startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void askForLock(GestureInput input, Runnable stored) {
        if (DoubleTapActions.unitLockFirst(prefs)) storeLock(input, stored);
        else show(lockWarning(context(), () -> storeLock(input, stored)));
    }

    /**
     * The question every time locking gets allowed, here and by "Allow screen lock". On the FYT 7862 it says what the sleep
     * that comes with the lock does there (its framework's LsecPower.sleep): that unit has a power button. The lock without
     * a sleep ({@link com.android.launcher66.UnitLock}) needs no question.
     */
    static AlertDialog.Builder lockWarning(Context context, Runnable allow) {
        return SettingsDialogs.builder(context)
                .setTitle(R.string.double_tap_lock_allowed)
                .setMessage(DoubleTapActions.onFyt7862() ? R.string.lock_sleep_warning : R.string.double_tap_lock_warning)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.double_tap_lock_allow, (asked, which) -> allow.run());
    }

    private void storeLock(GestureInput input, Runnable stored) {
        // Written down also where the lock of an older version stands for it (DoubleTapActions.lockAllowed)
        prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true).apply();
        store(input, GestureChoice.action(GestureAction.SCREEN_LOCK), stored);
        if ("accessibility".equals(DoubleTapActions.chosenLock(prefs)) && !StateAccessibilityService.isRunning()) {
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
