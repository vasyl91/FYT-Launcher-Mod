package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Looper;
import android.os.Process;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.TwoStatePreference;

import com.android.launcher66.DoubleTapActions;
import com.android.launcher66.FytPlatform;
import com.android.launcher66.GestureAction;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;
import com.syu.ipc.IRemoteModule;
import com.syu.module.main.DataMain;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowProcess;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;

/** "Screen lock method" and what the choice of a gesture says on the FYT 7862 (the owner, 2026-12-28). */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class, qualifiers = "w1080dp-h2340dp-port-mdpi")
public class Fyt7862LockViewTest {

    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private ActivityController<SettingsActivity> controller;
    private SettingsActivity activity;
    private SharedPreferences prefs;
    private Object chipset;
    private IRemoteModule module;
    private int uid;

    @Before public void open() throws Exception {
        chipset = ReflectionHelpers.getStaticField(identity(), "sChipset");
        module = DataMain.PROXY.getRemoteModule();
        uid = Process.myUid();
        unit(FytPlatform.Chipset.FYT_7862);
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).apply();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        activity = controller.get();
        idle();
    }

    @After public void close() throws Exception {
        ShadowProcess.setUid(uid);
        controller.pause().stop().destroy();
        ReflectionHelpers.setStaticField(identity(), "sChipset", chipset);
        DataMain.PROXY.setRemoteModule(module);
    }

    private static Class<?> identity() throws ClassNotFoundException {
        return Class.forName("com.android.launcher66.DeviceIdentity");
    }

    private static void unit(FytPlatform.Chipset chipset) throws Exception {
        ReflectionHelpers.setStaticField(identity(), "sChipset", chipset);
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private Fragment shown() {
        return activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    private LayoutSettings lockMethods() {
        LayoutSettings.open(shown(), "screen_lock_method");
        idle();
        return (LayoutSettings) shown();
    }

    private static AlertDialog dialog() {
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        return dialog != null && dialog.isShowing() ? dialog : null;
    }

    private void assertSleepWarning() {
        assertNotNull(dialog());
        assertEquals(activity.getString(R.string.lock_sleep_warning),
                ((TextView) dialog().findViewById(android.R.id.message)).getText().toString());
    }

    private static void press(int button) {
        dialog().getButton(button).performClick();
        idle();
    }

    private void choose(GestureAction action) {
        new GestureSetup(shown(), prefs).choose(com.android.launcher66.GestureInput.DOUBLE_TAP, action, () -> { });
        idle();
    }

    @Test public void thePageSaysWhatTurnsTheScreenOn() {
        LayoutSettings methods = lockMethods();
        assertNull("the setting does nothing there", methods.findPreference(Keys.DOUBLE_TAP_WAKE));
        Preference ways = methods.findPreference("screen_on_info");
        assertSame(ways, methods.getPreferenceScreen().getPreference(0) instanceof androidx.preference.PreferenceGroup group
                ? group.getPreference(1) : null);
        assertFalse(ways.isSelectable());
        assertEquals("Turning the screen on", ways.getTitle().toString());
        assertFalse(prefs.contains("screen_on_info"));
        controller.pause().resume();
        idle();
    }

    @Test public void anotherUnitKeepsItsRow() throws Exception {
        unit(FytPlatform.Chipset.FYT_7870);
        LayoutSettings methods = lockMethods();
        assertNotNull(methods.findPreference(Keys.DOUBLE_TAP_WAKE));
        assertNull(methods.findPreference("screen_on_info"));
    }

    @Test public void turnOffScreenPromisesATouchOnlyThroughTheUnitsOwnModule() throws Exception {
        choose(GestureAction.SCREEN_OFF);
        assertEquals(activity.getString(R.string.gesture_screen_off_hint), ShadowToast.getTextOfLatestToast());
        DataMain.PROXY.setRemoteModule(ReflectionHelpers.createNullProxy(IRemoteModule.class));
        choose(GestureAction.SCREEN_OFF);
        assertEquals("Touch the screen to turn it back on", ShadowToast.getTextOfLatestToast());
        unit(FytPlatform.Chipset.FYT_7870);
        choose(GestureAction.SCREEN_OFF);
        assertEquals(activity.getString(R.string.gesture_screen_off_hint), ShadowToast.getTextOfLatestToast());
    }

    /** The standard version there: it may not show the lock screen, so Android's ways are all it has. */
    @Test public void theWarningSaysWhatTheSleepDoes() {
        TwoStatePreference allow = lockMethods().findPreference(Keys.DOUBLE_TAP_LOCK_ALLOWED);
        allow.performClick();
        idle();
        assertSleepWarning();
        press(DialogInterface.BUTTON_POSITIVE);
        assertTrue(allow.isChecked());
        assertTrue(DoubleTapActions.lockAllowed(prefs));
    }

    // ---------------------------------------------------------------- the lock without a sleep: the system's uid only

    private void asSystem() {
        ShadowProcess.setUid(Process.SYSTEM_UID);
    }

    private static boolean checked(LayoutSettings page, String method) {
        PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) page.getListView().getAdapter();
        int position = adapter.getPreferenceAdapterPosition("lock_method_" + method);
        PreferenceViewHolder holder = adapter.onCreateViewHolder(page.getListView(), adapter.getItemViewType(position));
        adapter.onBindViewHolder(holder, position);
        return ((CheckBox) holder.itemView.findViewById(R.id.choice_check)).isChecked();
    }

    @Test public void itIsOfferedOnlyWhereTheLockScreenCanBeShown() throws Exception {
        assertNull(lockMethods().findPreference("lock_method_without_sleep"));
        asSystem();
        activity.getSupportFragmentManager().popBackStackImmediate();
        assertNotNull(lockMethods().findPreference("lock_method_without_sleep"));
        unit(FytPlatform.Chipset.FYT_7870);
        activity.getSupportFragmentManager().popBackStackImmediate();
        assertNull(lockMethods().findPreference("lock_method_without_sleep"));
    }

    @Test public void allowingTheLockTakesItWithoutAQuestion() {
        asSystem();
        LayoutSettings methods = lockMethods();
        TwoStatePreference allow = methods.findPreference(Keys.DOUBLE_TAP_LOCK_ALLOWED);
        allow.performClick();
        idle();
        assertNull(dialog());
        assertTrue(allow.isChecked());
        assertTrue(DoubleTapActions.lockAllowed(prefs));
        assertTrue(checked(methods, "without_sleep"));
        assertFalse(checked(methods, "accessibility"));

        // One of Android's ways then: the question comes with it
        methods.findPreference("lock_method_accessibility").performClick();
        idle();
        assertSleepWarning();
        press(DialogInterface.BUTTON_NEGATIVE);
        assertEquals(DoubleTapActions.UNIT_LOCK, DoubleTapActions.chosenLock(prefs));
        assertSame(methods, shown());
        methods.findPreference("lock_method_accessibility").performClick();
        idle();
        press(DialogInterface.BUTTON_POSITIVE);
        assertTrue("the service is off: its page", shown() instanceof SettingsFragmentFirst);
    }

    @Test public void aGestureTakesItWithoutAQuestion() {
        asSystem();
        choose(GestureAction.SCREEN_LOCK);
        assertNull(dialog());
        assertTrue(DoubleTapActions.lockAllowed(prefs));
        assertEquals(DoubleTapActions.UNIT_LOCK, prefs.getString("screen_lock_method", null));
    }

    @Test public void anEarlierChoiceStays() {
        asSystem();
        prefs.edit().putString("screen_lock_method", "admin").apply();
        lockMethods().findPreference(Keys.DOUBLE_TAP_LOCK_ALLOWED).performClick();
        idle();
        assertSleepWarning();
        press(DialogInterface.BUTTON_POSITIVE);
        assertEquals("admin", DoubleTapActions.chosenLock(prefs));

        // An install that locked before the choice existed: nothing is written for it, it locks as it did
        prefs.edit().remove("screen_lock_method").apply();
        choose(GestureAction.SCREEN_LOCK);
        assertEquals("accessibility", DoubleTapActions.chosenLock(prefs));
        assertFalse(prefs.contains("screen_lock_method"));
    }

    @Test public void aChoiceFromAnotherUnitFallsBack() throws Exception {
        prefs.edit().putString("screen_lock_method", DoubleTapActions.UNIT_LOCK).apply();
        assertEquals("accessibility", DoubleTapActions.chosenLock(prefs));
        asSystem();
        assertEquals(DoubleTapActions.UNIT_LOCK, DoubleTapActions.chosenLock(prefs));
        unit(FytPlatform.Chipset.FYT_7870);
        assertEquals("accessibility", DoubleTapActions.chosenLock(prefs));
    }
}
