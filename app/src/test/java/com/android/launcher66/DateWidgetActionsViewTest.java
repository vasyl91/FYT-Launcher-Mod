package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Looper;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;
import androidx.preference.SwitchPreferenceCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.BarDate.Part;
import com.android.launcher66.settings.BarDateFragment;
import com.android.launcher66.settings.HomeDateFragment;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.MusicWidgetFragment;
import com.android.launcher66.settings.SettingsActivity;
import com.fyt.widget.BarDateWidget;
import com.fyt.widget.HomeDateWidget;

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
import org.robolectric.shadows.ShadowToast;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "en-w1200dp-h800dp-land-mdpi")
public class DateWidgetActionsViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private ActivityController<SettingsActivity> controller;
    private SharedPreferences prefs;
    private static final String PKG = "test.maps";

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
    }

    @Before public void open() {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).apply();
        AppInfo app = new AppInfo();
        app.title = "Maps";
        app.intent = new Intent().setComponent(new ComponentName(PKG, PKG + ".Main"));
        AllAppsList.data = new ArrayList<>();
        AllAppsList.data.add(app);
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        idle();
    }

    @After public void close() {
        AllAppsList.data = new ArrayList<>();
        controller.pause().stop().destroy();
    }

    private PreferenceFragmentCompat editor(DateWidgetOptions options) {
        PreferenceFragmentCompat screen = options == DateWidgetOptions.HOME
                ? new HomeDateFragment() : new BarDateFragment();
        controller.get().getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, screen).commitNow();
        idle();
        return screen;
    }

    private AlertDialog dialog() {
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(dialog.isShowing());
        return dialog;
    }

    private void choose(int index) {
        dialog().getListView().performItemClick(null, index, index);
        idle();
    }

    @Test public void allFourGesturesReturnFromSingleSelectionWithAnAppNameAndNeverEditTabs() {
        Set<String> keys = new HashSet<>();
        for (DateWidgetOptions options : DateWidgetOptions.values()) {
            PreferenceFragmentCompat screen = editor(options);
            for (String key : new String[]{options.click, options.longClick}) {
                assertTrue(keys.add(key));
                assertTrue(CreatorKeys.contains(key));
                Preference action = screen.findPreference(key);
                action.performClick();
                idle();
                assertEquals(5, dialog().getListView().getCount());
                assertEquals(key.equals(options.click) ? 0 : 4, dialog().getListView().getCheckedItemPosition());
                choose(3);
                RecyclerView list = controller.get().findViewById(R.id.drawer_apps_list);
                assertEquals(1, list.getAdapter().getItemCount());
                list.findViewHolderForAdapterPosition(0).itemView.performClick();
                idle();
                assertSame(screen, controller.get().getSupportFragmentManager().findFragmentById(android.R.id.content));
                assertEquals(3, dialog().getListView().getCheckedItemPosition());
                assertEquals("Maps", dialog().getListView().getItemAtPosition(3));
                assertEquals("Maps", action.getSummary());
                assertEquals(DateWidgetOptions.APP + PKG, prefs.getString(key, null));
                choose(3);
                controller.get().getOnBackPressedDispatcher().onBackPressed();
                idle();
                assertEquals(3, dialog().getListView().getCheckedItemPosition());
                choose(2);
                assertEquals(DateWidgetOptions.ALARM, prefs.getString(key, null));
            }
        }
        assertFalse(prefs.contains("drawer_tabs"));
    }

    @Test public void defaultLongClickAndOptionalTapOpenTheMatchingEditorAndBackReturnsToTheWidget() {
        for (DateWidgetOptions options : DateWidgetOptions.values()) {
            Activity activity = controller.get();
            View widget = options == DateWidgetOptions.HOME
                    ? new HomeDateWidget(activity, null) : new BarDateWidget(activity, null);
            activity.addContentView(widget, new LinearLayout.LayoutParams(500, 200));
            idle();
            assertTrue(widget.performLongClick());
            Intent intent = shadowOf(activity).getNextStartedActivity();
            assertEquals(SettingsActivity.class.getName(), intent.getComponent().getClassName());
            var direct = Robolectric.buildActivity(SettingsActivity.class, intent).setup();
            idle();
            var page = direct.get().getSupportFragmentManager().findFragmentById(android.R.id.content);
            assertEquals(options == DateWidgetOptions.HOME ? HomeDateFragment.class : BarDateFragment.class,
                    page.getClass());
            Preference click = ((PreferenceFragmentCompat) page).findPreference(options.click);
            click.performClick();
            idle();
            choose(4);
            assertEquals(direct.get().getString(R.string.date_edit_widget), click.getSummary());
            direct.get().getOnBackPressedDispatcher().onBackPressed();
            idle();
            assertTrue(direct.get().isFinishing());
            direct.pause().stop().destroy();
            widget.performClick();
            Intent tap = shadowOf(activity).getNextStartedActivity();
            assertEquals(intent.getComponent(), tap.getComponent());
            for (String key : intent.getExtras().keySet()) {
                assertEquals(intent.getStringExtra(key), tap.getStringExtra(key));
            }
        }
    }

    @Test public void independentAutoFitSwitchesResetOnlyTheirOwnWidget() {
        Set<String> keys = new HashSet<>();
        for (DateWidgetOptions options : DateWidgetOptions.values()) {
            PreferenceFragmentCompat screen = editor(options);
            for (Part part : Part.values()) {
                String key = options.fitKey(part);
                assertTrue(keys.add(key));
                assertTrue(CreatorKeys.contains(key));
                SwitchPreferenceCompat fit = screen.findPreference(key);
                assertTrue(fit.isChecked());
                fit.performClick();
                idle();
                assertFalse(prefs.getBoolean(key, true));
            }
            screen.findPreference(options.longClick).performClick();
            idle();
            choose(2);
        }
        controller.get().findViewById(R.id.bar_order_default).performClick();
        idle();
        dialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        assertFalse(prefs.contains(DateWidgetOptions.BAR.longClick));
        PreferenceFragmentCompat bar = (PreferenceFragmentCompat) controller.get()
                .getSupportFragmentManager().findFragmentById(android.R.id.content);
        assertEquals(bar.getString(R.string.date_edit_widget), bar.findPreference(DateWidgetOptions.BAR.longClick).getSummary());
        assertEquals(bar.getString(R.string.double_tap_none), bar.findPreference(DateWidgetOptions.BAR.click).getSummary());
        assertEquals(DateWidgetOptions.ALARM, prefs.getString(DateWidgetOptions.HOME.longClick, null));
        for (Part part : Part.values()) {
            assertFalse(prefs.contains(DateWidgetOptions.BAR.fitKey(part)));
            assertFalse(prefs.getBoolean(DateWidgetOptions.HOME.fitKey(part), true));
        }
    }

    @Test public void attachedWidgetsHonorEachGestureAndFitOnlyTheEnabledLines() {
        Activity activity = controller.get();
        LinearLayout row = new LinearLayout(activity);
        HomeDateWidget home = new HomeDateWidget(activity, null);
        BarDateWidget bar = new BarDateWidget(activity, null);
        row.addView(home, 500, 200);
        row.addView(bar, 300, 180);
        activity.addContentView(row, new LinearLayout.LayoutParams(800, 200));
        idle();
        home.performClick();
        bar.performClick();
        assertNull(shadowOf(activity).getNextStartedActivity());
        prefs.edit().putString(DateWidgetOptions.HOME.click, DateWidgetOptions.NONE)
                .putString(DateWidgetOptions.HOME.longClick, DateWidgetOptions.ALARM)
                .putString(DateWidgetOptions.BAR.click, DateWidgetOptions.ALARM)
                .putString(DateWidgetOptions.BAR.longClick, DateWidgetOptions.SETTINGS).apply();
        home.performClick();
        assertNull(shadowOf(activity).getNextStartedActivity());
        assertTrue(home.performLongClick());
        assertEquals(AlarmClock.ACTION_SHOW_ALARMS, shadowOf(activity).getNextStartedActivity().getAction());
        bar.performClick();
        assertEquals(AlarmClock.ACTION_SHOW_ALARMS, shadowOf(activity).getNextStartedActivity().getAction());
        assertTrue(bar.performLongClick());
        assertEquals(Settings.ACTION_DATE_SETTINGS, shadowOf(activity).getNextStartedActivity().getAction());
        float dateSize = ((TextView) bar.findViewById(R.id.date)).getTextSize();
        float weekSize = ((TextView) bar.findViewById(R.id.curWeek)).getTextSize();
        prefs.edit().putBoolean(DateWidgetOptions.BAR.fitKey(Part.DATE), false).apply();
        idle();
        assertNotEquals(dateSize, ((TextView) bar.findViewById(R.id.date)).getTextSize(), .1f);
        assertEquals(weekSize, ((TextView) bar.findViewById(R.id.curWeek)).getTextSize(), .1f);
    }

    @Test public void packageIsCheckedAgainAfterUninstallEvenWithAStaleDrawerEntry() throws Exception {
        Activity activity = controller.get();
        ComponentName target = new ComponentName(PKG, PKG + ".Main");
        org.robolectric.shadows.ShadowPackageManager packages = shadowOf(activity.getPackageManager());
        packages.addActivityIfNotPresent(target).exported = true;
        android.content.IntentFilter filter = new android.content.IntentFilter(Intent.ACTION_MAIN);
        filter.addCategory(Intent.CATEGORY_LAUNCHER);
        packages.addIntentFilterForActivity(target, filter);
        HomeDateWidget home = new HomeDateWidget(activity, null);
        activity.addContentView(home, new LinearLayout.LayoutParams(500, 200));
        prefs.edit().putString(DateWidgetOptions.HOME.click, DateWidgetOptions.APP + PKG).apply();
        idle();
        home.performClick();
        waitForLookup();
        Intent started = shadowOf(activity).getNextStartedActivity();
        assertNotNull(started);
        assertEquals(target, started.getComponent());
        packages.removePackage(PKG);
        home.performClick();
        waitForLookup();
        assertNull(shadowOf(activity).getNextStartedActivity());
        assertEquals(activity.getString(R.string.activity_not_found), ShadowToast.getTextOfLatestToast());
    }

    private void waitForLookup() throws Exception {
        // Queue behind the actual package lookup and drain its main-thread callback.
        java.util.concurrent.CompletableFuture<Void> done = new java.util.concurrent.CompletableFuture<>();
        DateWidgetActions.LOOKUP.execute(() -> done.complete(null));
        done.get(5, java.util.concurrent.TimeUnit.SECONDS);
        idle();
    }

    @Test public void missingAlarmShowsAToast() {
        Activity activity = controller.get();
        View view = new View(activity);
        DateWidgetActions.bind(view, prefs, DateWidgetOptions.HOME);
        prefs.edit().putString(DateWidgetOptions.HOME.click, DateWidgetOptions.ALARM).apply();
        shadowOf(activity.getApplication()).checkActivities(true);
        view.performClick();
        assertEquals(activity.getString(R.string.date_alarm_missing), ShadowToast.getTextOfLatestToast());
        shadowOf(activity.getApplication()).checkActivities(false);
    }

    @Test public void musicGesturesKeepThePlayerAndEditorDefaultsAndAllowAnIndependentApp() {
        Activity activity = controller.get();
        View root = activity.getLayoutInflater().inflate(R.layout.absolute_music, null);
        HomeMusicWidget widget = root.findViewById(R.id.rl_music);
        activity.addContentView(root, new LinearLayout.LayoutParams(400, 500));
        int[] launches = {0};
        widget.bind(v -> launches[0]++, () -> {});
        idle();
        widget.performClick();
        assertEquals(1, launches[0]);
        assertTrue(widget.performLongClick());
        var direct = Robolectric.buildActivity(SettingsActivity.class, shadowOf(activity).getNextStartedActivity()).setup();
        idle();
        MusicWidgetFragment page = (MusicWidgetFragment) direct.get().getSupportFragmentManager()
                .findFragmentById(android.R.id.content);
        for (String key : new String[]{Keys.HOME_MUSIC_CLICK, Keys.HOME_MUSIC_LONG_CLICK}) {
            assertTrue(CreatorKeys.contains(key));
            Preference row = page.findPreference(key);
            row.performClick();
            idle();
            var list = dialog().getListView();
            assertEquals(4, list.getCount());
            assertEquals("None", list.getItemAtPosition(0));
            assertEquals("Last music app", list.getItemAtPosition(1));
            assertEquals("Choose app", list.getItemAtPosition(2));
            assertEquals("Widget settings", list.getItemAtPosition(3));
            assertEquals(key.equals(Keys.HOME_MUSIC_CLICK) ? 1 : 3, list.getCheckedItemPosition());
            choose(2);
            RecyclerView apps = direct.get().findViewById(R.id.drawer_apps_list);
            apps.findViewHolderForAdapterPosition(0).itemView.performClick();
            idle();
            assertEquals("Maps", row.getSummary());
            assertEquals(DateWidgetOptions.APP + PKG, prefs.getString(key, null));
            choose(key.equals(Keys.HOME_MUSIC_CLICK) ? 0 : 1);
        }
        direct.get().getOnBackPressedDispatcher().onBackPressed();
        idle();
        assertTrue(direct.get().isFinishing());
        direct.pause().stop().destroy();
        widget.performClick();
        assertEquals(1, launches[0]);
        widget.performLongClick();
        assertEquals(2, launches[0]);

        // During layout replacement even the outgoing view must stop dispatching custom actions.
        prefs.edit().putBoolean(Keys.USER_LAYOUT, false).apply();
        widget.performClick();
        assertEquals(3, launches[0]);
        widget.performLongClick();
        assertEquals(3, launches[0]);
        assertNull(shadowOf(activity).getNextStartedActivity());
    }
}
