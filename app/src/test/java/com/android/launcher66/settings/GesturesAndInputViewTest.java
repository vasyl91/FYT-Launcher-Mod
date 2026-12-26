package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Looper;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckedTextView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SwitchPreferenceCompat;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager.widget.ViewPager;

import com.android.launcher66.AllAppsList;
import com.android.launcher66.AppInfo;
import com.android.launcher66.AppSearchBar;
import com.android.launcher66.GestureAction;
import com.android.launcher66.GestureChoice;
import com.android.launcher66.GestureInput;
import com.android.launcher66.GestureSettings;
import com.android.launcher66.LauncherModel;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.ThemeAccent;
import com.android.launcher66.WorkspaceScreenPlan;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.util.ReflectionHelpers;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

/** "Gestures and input": the rows, the list of the actions, what an action asks for first, and the gears. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, qualifiers = "w1080dp-h2340dp-port-mdpi")
public class GesturesAndInputViewTest {

    private ActivityController<SettingsActivity> controller;
    private SettingsActivity activity;
    private SharedPreferences prefs;
    private WorkspaceScreenPlan.Snapshot screens;

    @Before public void openPage() {
        screens = LauncherModel.getScreenSnapshot();
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).commit();
        shadowOf(RuntimeEnvironment.getApplication().getSystemService(android.os.Vibrator.class)).setHasVibrator(true);
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        activity = controller.get();
        idle();
        LayoutSettings.open(shown(), LayoutSettings.GESTURES);
        idle();
    }

    @After public void closeSettings() {
        AllAppsList.data = new ArrayList<>();
        ReflectionHelpers.setStaticField(LauncherModel.class, "sScreenSnapshot", screens);
        controller.pause().stop().destroy();
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private Fragment shown() {
        return activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    private LayoutSettings page() {
        return (LayoutSettings) shown();
    }

    private Preference row(GestureInput input) {
        return page().findPreference(input.key);
    }

    private String title() {
        return ((TextView) shown().requireView().findViewById(R.id.layout_settings_title)).getText().toString();
    }

    /** The row of a gesture as the page draws it. */
    private View drawn(GestureInput input) {
        PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) page().getListView().getAdapter();
        int position = adapter.getPreferenceAdapterPosition(input.key);
        PreferenceViewHolder holder = adapter.onCreateViewHolder(page().getListView(), adapter.getItemViewType(position));
        adapter.onBindViewHolder(holder, position);
        return holder.itemView;
    }

    private void open(GestureInput input) {
        row(input).performClick();
        idle();
        assertTrue(shown() instanceof GestureChoiceFragment);
    }

    /** The row of an action as the list draws it. */
    private View action(GestureAction action) {
        RecyclerView list = shown().requireView().findViewById(R.id.gesture_actions);
        @SuppressWarnings("unchecked")
        RecyclerView.Adapter<RecyclerView.ViewHolder> adapter = (RecyclerView.Adapter<RecyclerView.ViewHolder>) list.getAdapter();
        RecyclerView.ViewHolder holder = adapter.createViewHolder(list, 0);
        adapter.bindViewHolder(holder, action.ordinal());
        return holder.itemView;
    }

    private static TextView text(View row, int id) {
        return row.findViewById(id);
    }

    private static View gear(View row) {
        return row.findViewById(R.id.gesture_options);
    }

    private void choose(GestureInput input, GestureAction action) {
        open(input);
        action(action).performClick();
        idle();
    }

    private static AlertDialog dialog() {
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(dialog.isShowing());
        return dialog;
    }

    private static void press(int button) {
        dialog().getButton(button).performClick();
        idle();
    }

    /** A tap on an entry of the dialog's list. */
    private static void pick(int item) {
        ListView list = dialog().getListView();
        list.performItemClick(list.getChildAt(item), item, item);
    }

    private GestureChoice stored(GestureInput input) {
        return GestureSettings.stored(prefs, input);
    }

    @Test public void aRowSaysWhatItsGestureDoesAndOpensTheListOfTheActions() {
        assertEquals("Gestures and input", title());
        List<String> gestures = new ArrayList<>();
        PreferenceGroup category = row(GestureInput.SWIPE_UP).getParent();
        for (int i = 0; i < category.getPreferenceCount(); i++) {
            Preference row = category.getPreference(i);
            gestures.add(row.getTitle().toString());
            assertEquals("None", row.getSummary().toString());
            assertNotNull(row.getIcon());
            assertEquals(View.GONE, gear(drawn(GestureInput.of(row.getKey()))).getVisibility());
        }
        assertEquals(List.of("Swipe up", "Swipe down", "Swipe left", "Swipe right", "Double tap", "Double tap + swipe up",
                "Double tap + swipe down", "Two finger swipe up", "Two finger swipe down", "Pinch in", "Pinch out",
                "Two finger rotation (counterclockwise)", "Two finger rotation (clockwise)"), gestures);
        open(GestureInput.DOUBLE_TAP);
        assertEquals("Double tap", title());
        RecyclerView list = shown().requireView().findViewById(R.id.gesture_actions);
        assertEquals(GestureAction.values().length, list.getAdapter().getItemCount());
        View none = action(GestureAction.NONE);
        assertTrue("the current choice stands out", none.isSelected());
        assertNotNull(none.getBackground());
        assertEquals(ThemeAccent.color(activity), text(none, android.R.id.title).getCurrentTextColor());

        View assistant = action(GestureAction.ASSISTANT);
        assertFalse(assistant.isSelected());
        assertNull(assistant.getBackground());
        assertEquals("Assistant", text(assistant, android.R.id.title).getText().toString());
        assistant.performClick();
        idle();
        assertEquals("Gestures and input", title());
        assertEquals("action:assistant", prefs.getString(Keys.GESTURE_DOUBLE_TAP, null));
        assertEquals("Assistant", row(GestureInput.DOUBLE_TAP).getSummary().toString());
    }

    /** The home screen has these pages beside its first one. */
    private static void morePages(Long... screens) {
        ReflectionHelpers.setStaticField(LauncherModel.class, "sScreenSnapshot",
                new WorkspaceScreenPlan.Snapshot(List.of(screens), null, null));
    }

    @Test public void theSwipesToTheSideCountOnASinglePageOnly() {
        prefs.edit().putString(GestureInput.SWIPE_LEFT.key, "action:notifications").commit();
        morePages(5L);
        openAgain();
        for (GestureInput side : List.of(GestureInput.SWIPE_LEFT, GestureInput.SWIPE_RIGHT)) {
            assertFalse(row(side).isEnabled());
            assertTrue(row(side).getSummary().toString().endsWith("\nOnly while the home screen has a single page"));
        }
        assertTrue(row(GestureInput.SWIPE_LEFT).getSummary().toString().startsWith("Expand notifications\n"));
        assertEquals("no settings of what does not count", View.GONE, gear(drawn(GestureInput.SWIPE_LEFT)).getVisibility());
        assertTrue(row(GestureInput.SWIPE_DOWN).isEnabled());

        morePages();
        openAgain();
        assertTrue(row(GestureInput.SWIPE_LEFT).isEnabled());
        assertEquals("Expand notifications", row(GestureInput.SWIPE_LEFT).getSummary().toString());
        assertEquals(View.VISIBLE, gear(drawn(GestureInput.SWIPE_LEFT)).getVisibility());
        choose(GestureInput.SWIPE_RIGHT, GestureAction.APP_DRAWER);
        assertEquals("App drawer", row(GestureInput.SWIPE_RIGHT).getSummary().toString());
    }

    private void openAgain() {
        activity.getSupportFragmentManager().popBackStackImmediate();
        LayoutSettings.open(shown(), LayoutSettings.GESTURES);
        idle();
    }

    @Test public void theHomeButtonHasTheSameChoiceAndASwitchForTheStartPage() {
        PreferenceGroup category = row(GestureInput.HOME_BUTTON).getParent();
        assertEquals("Input", category.getTitle().toString());
        assertEquals(2, category.getPreferenceCount());
        assertEquals("Home button", row(GestureInput.HOME_BUTTON).getTitle().toString());
        assertEquals("None", row(GestureInput.HOME_BUTTON).getSummary().toString());
        assertNotNull(row(GestureInput.HOME_BUTTON).getIcon());
        assertFalse("nothing to put second", startPage().isEnabled());
        assertTrue(startPage().isChecked());

        choose(GestureInput.HOME_BUTTON, GestureAction.APP_DRAWER);
        assertEquals("App drawer", row(GestureInput.HOME_BUTTON).getSummary().toString());
        assertTrue(startPage().isEnabled());
        startPage().performClick();
        idle();
        assertFalse(prefs.getBoolean(Keys.HOME_START_PAGE_FIRST, true));
        assertNotEquals(startPage().getSummaryOn(), startPage().getSummaryOff());

        choose(GestureInput.HOME_BUTTON, GestureAction.NONE);
        assertFalse(startPage().isEnabled());
    }

    private SwitchPreferenceCompat startPage() {
        return page().findPreference(Keys.HOME_START_PAGE_FIRST);
    }

    @Test public void backLeavesTheChoiceAsItIs() {
        prefs.edit().putBoolean(Keys.SWIPE_DOWN_NOTIFICATIONS, true).commit();
        open(GestureInput.SWIPE_DOWN);
        assertTrue("the former switch counts", action(GestureAction.NOTIFICATIONS).isSelected());
        activity.getOnBackPressedDispatcher().onBackPressed();
        idle();
        assertEquals("Expand notifications", row(GestureInput.SWIPE_DOWN).getSummary().toString());
        assertFalse(prefs.contains(GestureInput.SWIPE_DOWN.key));
    }

    @Test public void lockingIsWarnedAboutOnceAndOpensNoOtherPage() {
        int pages = activity.getSupportFragmentManager().getBackStackEntryCount();
        choose(GestureInput.DOUBLE_TAP, GestureAction.SCREEN_LOCK);
        assertEquals(activity.getString(R.string.double_tap_lock_warning),
                ((TextView) dialog().findViewById(android.R.id.message)).getText().toString());
        press(DialogInterface.BUTTON_NEGATIVE);
        assertTrue(stored(GestureInput.DOUBLE_TAP).none());
        assertFalse(prefs.getBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, false));
        assertTrue("the list stays", shown() instanceof GestureChoiceFragment);

        action(GestureAction.SCREEN_LOCK).performClick();
        idle();
        press(DialogInterface.BUTTON_POSITIVE);
        assertTrue(prefs.getBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, false));
        assertEquals("Screen lock", row(GestureInput.DOUBLE_TAP).getSummary().toString());
        assertEquals("back on the page, with no other one over it", pages,
                activity.getSupportFragmentManager().getBackStackEntryCount());

        // Allowed, another gesture gets it without a question
        AlertDialog last = (AlertDialog) ShadowDialog.getLatestDialog();
        choose(GestureInput.SWIPE_DOWN, GestureAction.SCREEN_LOCK);
        assertSame(last, ShadowDialog.getLatestDialog());
        assertTrue(stored(GestureInput.SWIPE_DOWN).is(GestureAction.SCREEN_LOCK));
    }

    @Test public void theGearOfScreenLockOpensItsPage() {
        open(GestureInput.DOUBLE_TAP);
        gear(action(GestureAction.SCREEN_LOCK)).performClick();
        idle();
        assertEquals("Screen lock method", title());
        assertNotNull(page().findPreference(Keys.DOUBLE_TAP_WAKE));
        activity.getOnBackPressedDispatcher().onBackPressed();
        idle();
        assertTrue(shown() instanceof GestureChoiceFragment);
        activity.getOnBackPressedDispatcher().onBackPressed();
        idle();

        prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true).putString(Keys.GESTURE_DOUBLE_TAP, "action:screen_lock").commit();
        activity.getSupportFragmentManager().popBackStackImmediate();
        LayoutSettings.open(shown(), LayoutSettings.GESTURES);
        idle();
        gear(drawn(GestureInput.DOUBLE_TAP)).performClick();
        idle();
        assertEquals("Screen lock method", title());
        // Locking turned off there: the row says so at the return
        ((androidx.preference.TwoStatePreference) page().findPreference(Keys.DOUBLE_TAP_LOCK_ALLOWED)).performClick();
        idle();
        activity.getOnBackPressedDispatcher().onBackPressed();
        idle();
        assertEquals("None", row(GestureInput.DOUBLE_TAP).getSummary().toString());
    }

    @Test public void jumpToPageAsksForThePage() {
        choose(GestureInput.SWIPE_UP, GestureAction.JUMP_TO_PAGE);
        assertTrue("nothing is stored before the answer", stored(GestureInput.SWIPE_UP).none());
        pick(0);
        idle();
        assertEquals(1, stored(GestureInput.SWIPE_UP).page);
        assertEquals("Jump to page: 1", row(GestureInput.SWIPE_UP).getSummary().toString());

        prefs.edit().putString(GestureInput.SWIPE_UP.key, "action:jump_to_page:3").commit();
        gear(drawn(GestureInput.SWIPE_UP)).performClick();
        idle();
        assertEquals("a page that is not there now stays in the list", 3, dialog().getListView().getAdapter().getCount());
        pick(1);
        idle();
        assertEquals("Jump to page: 2", row(GestureInput.SWIPE_UP).getSummary().toString());
    }

    @Test public void theHapticFeedbackOfThePanelsIsBehindTheirGear() {
        choose(GestureInput.SWIPE_DOWN, GestureAction.NOTIFICATIONS);
        assertEquals("action:notifications", prefs.getString(GestureInput.SWIPE_DOWN.key, null));
        View gear = gear(drawn(GestureInput.SWIPE_DOWN));
        assertEquals(View.VISIBLE, gear.getVisibility());
        assertEquals("Settings: Swipe down", gear.getContentDescription().toString());
        gear.performClick();
        idle();
        pick(0);
        press(DialogInterface.BUTTON_NEGATIVE);
        assertFalse(stored(GestureInput.SWIPE_DOWN).haptic);
        gear.performClick();
        idle();
        pick(0);
        press(DialogInterface.BUTTON_POSITIVE);
        assertTrue(stored(GestureInput.SWIPE_DOWN).haptic);

        // The same action chosen again keeps it
        choose(GestureInput.SWIPE_DOWN, GestureAction.NOTIFICATIONS);
        assertTrue(stored(GestureInput.SWIPE_DOWN).haptic);
    }

    /** The list had the gear of "Screen lock" only (the owner, 2026-12-26). */
    @Test public void theListHasTheGearsTheRowsOfTheGesturesHave() {
        for (GestureAction action : GestureAction.values()) {
            prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true)
                    .putString(GestureInput.DOUBLE_TAP.key, GestureChoice.action(action).store()).commit();
            controller.pause().resume();
            idle();
            int onTheRow = gear(drawn(GestureInput.DOUBLE_TAP)).getVisibility();
            open(GestureInput.DOUBLE_TAP);
            assertEquals(action + ", chosen", onTheRow, gear(action(action)).getVisibility());
            activity.getOnBackPressedDispatcher().onBackPressed();
            idle();
            open(GestureInput.PINCH_IN);
            assertEquals(action + ", not chosen", onTheRow, gear(action(action)).getVisibility());
            activity.getOnBackPressedDispatcher().onBackPressed();
            idle();
        }
        open(GestureInput.PINCH_IN);
        for (GestureAction action : List.of(GestureAction.SCREEN_LOCK, GestureAction.JUMP_TO_PAGE,
                GestureAction.NOTIFICATIONS, GestureAction.QUICK_SETTINGS)) {
            assertEquals(action.id, View.VISIBLE, gear(action(action)).getVisibility());
        }
        assertEquals(View.GONE, gear(action(GestureAction.ASSISTANT)).getVisibility());
    }

    @Test public void withoutAVibratorNoGearOffersHapticFeedback() {
        shadowOf(RuntimeEnvironment.getApplication().getSystemService(android.os.Vibrator.class)).setHasVibrator(false);
        open(GestureInput.SWIPE_DOWN);
        assertEquals(View.GONE, gear(action(GestureAction.NOTIFICATIONS)).getVisibility());
        assertEquals(View.GONE, gear(action(GestureAction.QUICK_SETTINGS)).getVisibility());
        assertEquals(View.VISIBLE, gear(action(GestureAction.JUMP_TO_PAGE)).getVisibility());
    }

    @Test public void aGearInTheListStoresItsActionOnceItIsConfirmed() {
        open(GestureInput.SWIPE_DOWN);
        gear(action(GestureAction.NOTIFICATIONS)).performClick();
        idle();
        pick(0);
        press(DialogInterface.BUTTON_NEGATIVE);
        assertTrue("a cancelled dialog changes nothing", stored(GestureInput.SWIPE_DOWN).none());
        assertTrue("the list stays", shown() instanceof GestureChoiceFragment);
        gear(action(GestureAction.NOTIFICATIONS)).performClick();
        idle();
        pick(0);
        press(DialogInterface.BUTTON_POSITIVE);
        assertEquals("action:notifications:haptic", prefs.getString(GestureInput.SWIPE_DOWN.key, null));
        assertEquals("Expand notifications", row(GestureInput.SWIPE_DOWN).getSummary().toString());

        // The gear of the choice shows what it is set to
        open(GestureInput.SWIPE_DOWN);
        gear(action(GestureAction.NOTIFICATIONS)).performClick();
        idle();
        assertTrue(dialog().getListView().isItemChecked(0));
        assertTrue(((CheckedTextView) dialog().getListView().getChildAt(0)).isChecked());
        pick(0);
        press(DialogInterface.BUTTON_POSITIVE);
        assertEquals("action:notifications", prefs.getString(GestureInput.SWIPE_DOWN.key, null));

        open(GestureInput.SWIPE_DOWN);
        gear(action(GestureAction.JUMP_TO_PAGE)).performClick();
        idle();
        pick(0);
        idle();
        assertEquals("Jump to page: 1", row(GestureInput.SWIPE_DOWN).getSummary().toString());
    }

    /** What the window of this view asks the system to vibrate for from now on; Robolectric keeps only the calls without flags. */
    private static List<Object> vibrations(View view) throws ClassNotFoundException {
        List<Object> asked = new ArrayList<>();
        Class<?> window = Class.forName("android.view.View$AttachInfo$Callbacks");
        ReflectionHelpers.setField((Object) ReflectionHelpers.getField(view, "mAttachInfo"), "mRootCallbacks",
                Proxy.newProxyInstance(window.getClassLoader(), new Class<?>[] {window}, (proxy, method, args) -> {
                    if (!method.getName().equals("performHapticFeedback")) return null;
                    assertEquals("the setting of the system stands", false, args[1]);
                    return asked.add(args[0]);
                }));
        return asked;
    }

    @Test public void theBoxVibratesOnceWhenItIsTickedAndSaysWhatItDependsOn() throws ClassNotFoundException {
        choose(GestureInput.SWIPE_DOWN, GestureAction.NOTIFICATIONS);
        gear(drawn(GestureInput.SWIPE_DOWN)).performClick();
        idle();
        ListView list = dialog().getListView();
        assertEquals(1, list.getFooterViewsCount());
        View note = list.getAdapter().getView(1, null, list);
        assertEquals(activity.getString(R.string.gesture_haptic_note), ((TextView) note).getText().toString());
        assertFalse("the note is no entry", list.getAdapter().isEnabled(1));
        List<Object> vibrations = vibrations(list);
        pick(0);
        assertEquals(List.of(HapticFeedbackConstants.LONG_PRESS), vibrations);
        assertTrue("the box is drawn ticked", ((CheckedTextView) list.getChildAt(0)).isChecked());

        // The settings of the system open over the dialog, which waits with what was ticked
        press(DialogInterface.BUTTON_NEUTRAL);
        assertEquals(Settings.ACTION_SOUND_SETTINGS, shadowOf(activity).getNextStartedActivity().getAction());
        press(DialogInterface.BUTTON_POSITIVE);
        assertTrue(stored(GestureInput.SWIPE_DOWN).haptic);

        gear(drawn(GestureInput.SWIPE_DOWN)).performClick();
        idle();
        vibrations = vibrations(dialog().getListView());
        pick(0);
        assertEquals("no vibration for a box that is cleared", List.of(), vibrations);
    }

    @Test public void theRecentAppsAreStoredOnlyWithAWayToTheirService() {
        choose(GestureInput.SWIPE_UP, GestureAction.RECENT_APPS);
        press(DialogInterface.BUTTON_NEGATIVE);
        assertTrue(stored(GestureInput.SWIPE_UP).none());
        action(GestureAction.RECENT_APPS).performClick();
        idle();
        press(DialogInterface.BUTTON_POSITIVE);
        assertTrue(stored(GestureInput.SWIPE_UP).is(GestureAction.RECENT_APPS));
        Intent page = shadowOf(activity).getNextStartedActivity();
        assertEquals("android.settings.ACCESSIBILITY_DETAILS_SETTINGS", page.getAction());
        assertEquals("Recent apps", row(GestureInput.SWIPE_UP).getSummary().toString());
    }

    @Test public void anActionThatCannotWorkIsGreyAndSaysWhy() {
        open(GestureInput.DOUBLE_TAP);
        View bar = action(GestureAction.TOGGLE_STATUS_BAR);
        assertEquals("Only while “" + activity.getString(R.string.status_visible) + "” is off",
                text(bar, android.R.id.summary).getText().toString());
        assertEquals(SettingsRowDim.DIMMED, ((ViewGroup) bar).getChildAt(0).getAlpha(), 0.001f);
        bar.performClick();
        action(GestureAction.TOGGLE_DOCK).performClick();
        idle();
        assertTrue(shown() instanceof GestureChoiceFragment);
        assertTrue(stored(GestureInput.DOUBLE_TAP).none());

        prefs.edit().putBoolean("show_status_bar", false).putBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, true).commit();
        assertEquals(View.GONE, text(action(GestureAction.TOGGLE_STATUS_BAR), android.R.id.summary).getVisibility());
        action(GestureAction.TOGGLE_DOCK).performClick();
        idle();
        assertEquals("Toggle dock", row(GestureInput.DOUBLE_TAP).getSummary().toString());
        // The bar stays in sight again: the row says why nothing happens
        prefs.edit().putBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false).commit();
        controller.pause().resume();
        idle();
        assertTrue(row(GestureInput.DOUBLE_TAP).getSummary().toString()
                .contains(activity.getString(R.string.auto_hide_horizontal_bar)));
    }

    @Test public void theOnlyWayToTheDrawerCannotBeTakenAway() {
        prefs.edit().putBoolean(Keys.DISPLAY_HORIZONTAL_BAR, false).putString(GestureInput.SWIPE_UP.key, "action:assistant").commit();
        controller.pause().resume();
        idle();
        Preference up = row(GestureInput.SWIPE_UP);
        assertFalse(up.isEnabled());
        assertEquals("App drawer\n" + activity.getString(R.string.gesture_drawer_only_way), up.getSummary().toString());
        // Another gesture opens the drawer: the swipe up has its own choice again
        choose(GestureInput.DOUBLE_TAP, GestureAction.APP_DRAWER);
        assertTrue(row(GestureInput.SWIPE_UP).isEnabled());
        assertEquals("Assistant", row(GestureInput.SWIPE_UP).getSummary().toString());
    }

    private static AppInfo app(String title, String component) {
        AppInfo app = ReflectionHelpers.callConstructor(AppInfo.class);
        app.title = title;
        app.intent = new Intent().setComponent(ComponentName.unflattenFromString(component));
        return app;
    }

    private ViewPager pages() {
        return shown().requireView().findViewById(R.id.gesture_pages);
    }

    private RecyclerView apps() {
        return shown().requireView().findViewById(R.id.gesture_apps);
    }

    /** The row of the list of apps as it draws it. */
    private View app(int position) {
        @SuppressWarnings("unchecked")
        RecyclerView.Adapter<RecyclerView.ViewHolder> adapter = (RecyclerView.Adapter<RecyclerView.ViewHolder>) apps().getAdapter();
        RecyclerView.ViewHolder holder = adapter.createViewHolder(apps(), 0);
        adapter.bindViewHolder(holder, position);
        return holder.itemView;
    }

    private static String name(View row) {
        return text(row, android.R.id.title).getText().toString();
    }

    @Test public void anAppIsFoundOnItsOwnPageAndTheScreenOpensThereAgain() {
        AllAppsList.data = new ArrayList<>(List.of(app("Maps", "p.maps/p.maps.Main"), app("Camera", "p.camera/p.camera.Main"),
                app("Maps to go", "p.maps/p.maps.Go")));
        open(GestureInput.DOUBLE_TAP);
        assertEquals("nothing is chosen: the actions", 0, pages().getCurrentItem());
        ViewGroup tabs = shown().requireView().findViewById(R.id.gesture_tabs);
        assertEquals("Apps", ((TextView) tabs.getChildAt(1)).getText().toString());
        tabs.getChildAt(1).performClick();
        idle();
        assertEquals(1, pages().getCurrentItem());
        assertTrue(tabs.getChildAt(1).isSelected());
        assertFalse(tabs.getChildAt(0).isSelected());

        assertEquals("a row for every icon", 3, apps().getAdapter().getItemCount());
        assertEquals("Camera", name(app(0)));
        assertEquals("C", text(app(0), R.id.drawer_app_letter).getText().toString());
        assertEquals(View.VISIBLE, app(1).findViewById(R.id.drawer_app_letter).getVisibility());
        assertEquals("only over the first of a letter", View.GONE, app(2).findViewById(R.id.drawer_app_letter).getVisibility());

        AppSearchBar search = shown().requireView().findViewById(R.id.gesture_apps_search);
        search.type("to GO");
        assertEquals(1, apps().getAdapter().getItemCount());
        app(0).findViewById(R.id.gesture_app).performClick();
        idle();
        assertEquals("Gestures and input", title());
        assertEquals("app:p.maps/p.maps.Go", prefs.getString(Keys.GESTURE_DOUBLE_TAP, null));
        assertEquals("Maps to go", row(GestureInput.DOUBLE_TAP).getSummary().toString());
        assertEquals(View.GONE, gear(drawn(GestureInput.DOUBLE_TAP)).getVisibility());

        open(GestureInput.DOUBLE_TAP);
        assertEquals(1, pages().getCurrentItem());
        assertTrue(app(2).findViewById(R.id.gesture_app).isSelected());
        assertFalse("the other icon of the same app", app(1).findViewById(R.id.gesture_app).isSelected());
        assertFalse(action(GestureAction.NONE).isSelected());
    }

    @Test public void anAppThatWentAwaySaysSoAndStaysChosen() {
        AllAppsList.data = new ArrayList<>(List.of(app("Maps", "p.maps/p.maps.Main")));
        prefs.edit().putString(Keys.GESTURE_DOUBLE_TAP, "app:p.gone/p.gone.Main").commit();
        controller.pause().resume();
        assertEquals(activity.getString(R.string.activity_not_found), row(GestureInput.DOUBLE_TAP).getSummary().toString());
        AllAppsList.data = new ArrayList<>();
        controller.pause().resume();
        assertEquals("no list of apps to look in", "p.gone", row(GestureInput.DOUBLE_TAP).getSummary().toString());
        assertEquals("app:p.gone/p.gone.Main", stored(GestureInput.DOUBLE_TAP).store());
    }
}
