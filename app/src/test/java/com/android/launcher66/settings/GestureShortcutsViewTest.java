package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageInfo;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager.widget.ViewPager;

import com.android.launcher66.AppSearchBar;
import com.android.launcher66.GestureChoice;
import com.android.launcher66.GestureInput;
import com.android.launcher66.GestureSettings;
import com.android.launcher66.R;
import com.android.launcher66.ShadowPublishedShortcuts;
import com.android.launcher66.TestLauncherApplication;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLauncherApps;
import org.robolectric.shadows.ShadowPackageManager;
import org.robolectric.shadows.ShadowToast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** "Shortcuts" of the choice screen: the apps with theirs, one that is published, and one the app makes when asked. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = ShadowPublishedShortcuts.class,
        qualifiers = "w1080dp-h2340dp-port-mdpi")
public class GestureShortcutsViewTest {

    private static final String MAKER = "p.maps/p.maps.Create";

    private ActivityController<SettingsActivity> controller;
    private SettingsActivity activity;
    private SharedPreferences prefs;
    private ShadowPackageManager packages;

    @Before public void openPage() {
        ShadowPublishedShortcuts.reset();
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).commit();
        packages = shadowOf(RuntimeEnvironment.getApplication().getPackageManager());
        for (String pkg : new String[] {"p.drive", "p.maps", "p.bank"}) {
            PackageInfo info = new PackageInfo();
            info.packageName = pkg;
            info.applicationInfo = new android.content.pm.ApplicationInfo();
            info.applicationInfo.packageName = pkg;
            info.applicationInfo.nonLocalizedLabel = pkg.substring(2);
            packages.installPackage(info);
        }
        activity("p.maps.Create", "p.maps", true, null);
        ShadowPublishedShortcuts.publish("p.drive", "scan", "Scan");
        ShadowPublishedShortcuts.publish("p.drive", "upload", "Upload");
        isDefault(true);
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        activity = controller.get();
        idle();
        LayoutSettings.open(shown(), LayoutSettings.GESTURES);
        idle();
    }

    @After public void closeSettings() {
        controller.pause().stop().destroy();
    }

    /** An activity of another app; "Create" is one that makes shortcuts, "Directions". */
    private void activity(String name, String pkg, boolean exported, String permission) {
        ActivityInfo info = new ActivityInfo();
        info.name = name;
        info.packageName = pkg;
        info.exported = exported;
        info.permission = permission;
        info.nonLocalizedLabel = "Directions";
        info.applicationInfo = new android.content.pm.ApplicationInfo();
        info.applicationInfo.packageName = pkg;
        info.applicationInfo.nonLocalizedLabel = pkg.substring(2);
        packages.addOrUpdateActivity(info);
        // Android finds an activity by its name alone, Robolectric looks at its filters then too
        IntentFilter filter = new IntentFilter(name.endsWith("Create") ? Intent.ACTION_CREATE_SHORTCUT : Intent.ACTION_VIEW);
        filter.addCategory(Intent.CATEGORY_DEFAULT);
        packages.addIntentFilterForActivity(new ComponentName(pkg, name), filter);
    }

    private static void isDefault(boolean launcher) {
        ((ShadowLauncherApps) shadowOf(RuntimeEnvironment.getApplication().getSystemService(LauncherApps.class)))
                .setHasShortcutHostPermission(launcher);
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    /** Lets the settings' worker finish, and what it posts. */
    private static void worker() {
        try {
            LayoutSettings.catalogs.submit(() -> { }).get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        idle();
    }

    private Fragment shown() {
        return activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    private <T extends View> T find(int id) {
        return shown().requireView().findViewById(id);
    }

    private void open(GestureInput input) {
        ((LayoutSettings) shown()).findPreference(input.key).performClick();
        idle();
        worker();
        assertTrue(shown() instanceof GestureChoiceFragment);
    }

    private void openTab() {
        ((ViewGroup) find(R.id.gesture_tabs)).getChildAt(2).performClick();
        idle();
        worker();
    }

    @SuppressWarnings("unchecked")
    private RecyclerView.Adapter<RecyclerView.ViewHolder> list() {
        return (RecyclerView.Adapter<RecyclerView.ViewHolder>) ((RecyclerView) find(R.id.gesture_shortcuts)).getAdapter();
    }

    /** A row as the list draws it. */
    private View row(int position) {
        RecyclerView.ViewHolder holder = list().createViewHolder(find(R.id.gesture_shortcuts), list().getItemViewType(position));
        list().bindViewHolder(holder, position);
        return holder.itemView;
    }

    private static String text(View row, int id) {
        TextView text = row.findViewById(id);
        return text.getVisibility() == View.VISIBLE ? text.getText().toString() : null;
    }

    private List<String> rows() {
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < list().getItemCount(); i++) {
            View row = row(i);
            String count = text(row, android.R.id.summary);
            rows.add((count == null ? "- " : "") + text(row, android.R.id.title) + (count == null ? "" : ", " + count));
        }
        return rows;
    }

    private void tap(int position) {
        row(position).findViewById(R.id.gesture_app).performClick();
        idle();
    }

    private GestureChoice stored(GestureInput input) {
        return GestureSettings.stored(prefs, input);
    }

    private String summary(GestureInput input) {
        return ((LayoutSettings) shown()).findPreference(input.key).getSummary().toString();
    }

    @Test public void theAppsAreCountedAndOneIsOpenAtATime() {
        open(GestureInput.DOUBLE_TAP);
        assertEquals("nothing is read before the page is seen", View.VISIBLE, find(R.id.gesture_shortcuts_wait).getVisibility());
        assertEquals(0, list().getItemCount());
        openTab();
        assertEquals(View.GONE, find(R.id.gesture_shortcuts_wait).getVisibility());
        assertEquals(View.GONE, find(R.id.gesture_shortcuts_note).getVisibility());
        assertEquals(List.of("drive, 2 shortcuts", "maps, 1 shortcut"), rows());
        assertEquals(0f, row(0).findViewById(R.id.gesture_app_arrow).getRotation(), 0f);

        tap(0);
        assertEquals(List.of("drive, 2 shortcuts", "- Scan", "- Upload", "maps, 1 shortcut"), rows());
        assertEquals(180f, row(0).findViewById(R.id.gesture_app_arrow).getRotation(), 0f);
        worker();
        assertNotNull("read when it is seen", ((ImageView) row(1).findViewById(android.R.id.icon)).getDrawable());
        assertTrue("under the name of its app", row(1).findViewById(R.id.gesture_app).getPaddingStart()
                > row(0).findViewById(R.id.gesture_app).getPaddingStart());
        tap(3);
        assertEquals(List.of("drive, 2 shortcuts", "maps, 1 shortcut", "- Directions"), rows());

        ((AppSearchBar) find(R.id.gesture_shortcuts_search)).type("UPL");
        assertEquals(List.of("drive, 1 shortcut", "- Upload"), rows());
    }

    /** What is seen of the rows now, each as "name from-to" in pixels from the upper edge of the first one. */
    private List<String> seen() {
        RecyclerView list = find(R.id.gesture_shortcuts);
        List<View> views = new ArrayList<>();
        for (int i = 0; i < list.getChildCount(); i++) views.add(list.getChildAt(i));
        views.sort(java.util.Comparator.comparingDouble(View::getY));
        List<String> seen = new ArrayList<>();
        float end = views.get(0).getY();
        for (View view : views) {
            int height = view.getClipBounds() == null ? view.getHeight() : view.getClipBounds().bottom;
            if (height == 0 || view.getAlpha() == 0) continue;
            // Neither over the row before it nor away from it
            assertEquals(text(view, android.R.id.title) + " follows " + seen, end, view.getY(), 1f);
            end = view.getY() + height;
            seen.add(text(view, android.R.id.title) + " " + height);
        }
        return seen;
    }

    /** Runs the movement that a tap begins, frame by frame. @return how many different pictures there were */
    private int watch(int app) {
        RecyclerView list = find(R.id.gesture_shortcuts);
        list.findViewHolderForAdapterPosition(app).itemView.findViewById(R.id.gesture_app).performClick();
        java.util.Set<List<String>> pictures = new java.util.LinkedHashSet<>();
        for (int frame = 0; frame < 40; frame++) {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(16));
            pictures.add(seen());
            // The icons are read meanwhile, and do not end it
            if (frame == 3) try {
                LayoutSettings.catalogs.submit(() -> { }).get(10, TimeUnit.SECONDS);
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        }
        assertFalse(list.isAnimating());
        for (int i = 0; i < list.getChildCount(); i++) {
            assertEquals(0, list.getChildAt(i).getTranslationY(), 0);
            assertEquals(1, list.getChildAt(i).getAlpha(), 0);
            assertEquals(null, list.getChildAt(i).getClipBounds());
        }
        return pictures.size();
    }

    /** The owner, 2026-12-26: the shortcuts came up behind the next apps, and only then those made room. */
    @Test public void theShortcutsAreUncoveredAsTheRowsBelowMakeRoom() {
        for (int i = 0; i < 3; i++) ShadowPublishedShortcuts.publish("p.maps", "place" + i, "Place " + i);
        open(GestureInput.DOUBLE_TAP);
        openTab();
        RecyclerView list = find(R.id.gesture_shortcuts);
        // Frame by frame, not all of them at once
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        assertTrue("opens in many steps", watch(0) > 8);
        assertEquals(List.of("drive, 2 shortcuts", "- Scan", "- Upload", "maps, 4 shortcuts"), rows());
        assertNotNull("without a new bind", ((ImageView) list.findViewHolderForAdapterPosition(1).itemView
                .findViewById(android.R.id.icon)).getDrawable());
        assertEquals(180f, list.getChildAt(0).findViewById(R.id.gesture_app_arrow).getRotation(), 0f);

        assertTrue("one closes above the one that opens", watch(3) > 8);
        assertEquals(6, rows().size());
        assertTrue("and below it", watch(0) > 8);
        assertEquals(4, rows().size());
        assertTrue("closes", watch(0) > 8);
        assertEquals(2, rows().size());
        assertEquals(0f, list.getChildAt(0).findViewById(R.id.gesture_app_arrow).getRotation(), 0f);

        // A second tap in the middle of it
        list.getChildAt(0).findViewById(R.id.gesture_app).performClick();
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(100));
        assertTrue(list.isAnimating());
        watch(0);
        assertEquals(2, rows().size());
    }

    @Test public void aPublishedShortcutIsPinnedForAsLongAsAGestureHasIt() {
        open(GestureInput.DOUBLE_TAP);
        openTab();
        tap(0);
        tap(2);
        worker();
        assertEquals("shortcut:id:p.drive:Upload:upload", stored(GestureInput.DOUBLE_TAP).store());
        assertEquals("Upload", summary(GestureInput.DOUBLE_TAP));
        assertEquals(List.of("upload"), ShadowPublishedShortcuts.pinned.get("p.drive"));

        open(GestureInput.SWIPE_UP);
        openTab();
        tap(0);
        tap(1);
        worker();
        assertEquals(List.of("scan", "upload"), ShadowPublishedShortcuts.pinned.get("p.drive"));

        // The screen opens on it: its app is open and stands out
        open(GestureInput.DOUBLE_TAP);
        assertEquals(2, ((ViewPager) find(R.id.gesture_pages)).getCurrentItem());
        assertEquals(List.of("drive, 2 shortcuts", "- Scan", "- Upload", "maps, 1 shortcut"), rows());
        assertTrue(row(0).findViewById(R.id.gesture_app).isSelected());
        assertFalse(row(1).findViewById(R.id.gesture_app).isSelected());
        assertTrue(row(2).findViewById(R.id.gesture_app).isSelected());
        assertFalse(row(3).findViewById(R.id.gesture_app).isSelected());

        RecyclerView actions = find(R.id.gesture_actions);
        @SuppressWarnings("unchecked")
        RecyclerView.Adapter<RecyclerView.ViewHolder> adapter = (RecyclerView.Adapter<RecyclerView.ViewHolder>) actions.getAdapter();
        RecyclerView.ViewHolder none = adapter.createViewHolder(actions, 0);
        adapter.bindViewHolder(none, 0);
        none.itemView.performClick();
        idle();
        worker();
        assertTrue(stored(GestureInput.DOUBLE_TAP).none());
        assertEquals("the other gesture keeps its own", List.of("scan"), ShadowPublishedShortcuts.pinned.get("p.drive"));

        packages.deletePackage("p.drive");
        controller.pause().resume();
        assertEquals(activity.getString(R.string.activity_not_found), summary(GestureInput.SWIPE_UP));
    }

    @Test public void onlyTheDefaultLauncherIsShownWhatTheAppsPublish() {
        isDefault(false);
        open(GestureInput.DOUBLE_TAP);
        openTab();
        assertEquals(activity.getString(R.string.gesture_shortcuts_default_only), text(shown().requireView(), R.id.gesture_shortcuts_note));
        assertEquals(List.of("maps, 1 shortcut"), rows());
    }

    /** Asks "Directions" of the maps for a shortcut and gives its answer. */
    private void make(Intent answer) {
        for (int i = 0; i < list().getItemCount(); i++) {
            if (!"Directions".equals(text(row(i), android.R.id.title))) continue;
            tap(i);
            Intent asked = shadowOf(activity).getNextStartedActivityForResult().intent;
            assertEquals(Intent.ACTION_CREATE_SHORTCUT, asked.getAction());
            assertEquals(ComponentName.unflattenFromString(MAKER), asked.getComponent());
            shadowOf(activity).receiveResult(asked, answer == null ? Activity.RESULT_CANCELED : Activity.RESULT_OK, answer);
            idle();
            worker();
            return;
        }
        throw new AssertionError(rows().toString());
    }

    private static Intent answer(String component, String name) {
        Intent target = new Intent(Intent.ACTION_VIEW).setComponent(ComponentName.unflattenFromString(component))
                .putExtra("to", "home").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return new Intent().putExtra(Intent.EXTRA_SHORTCUT_INTENT, target).putExtra(Intent.EXTRA_SHORTCUT_NAME, name);
    }

    @Test public void anAppMakesAShortcutWhenItIsAsked() throws Exception {
        activity("p.maps.Route", "p.maps", false, null);
        open(GestureInput.SWIPE_DOWN);
        openTab();
        tap(1);
        make(null);
        assertTrue("a cancelled answer changes nothing", shown() instanceof GestureChoiceFragment);
        assertTrue(stored(GestureInput.SWIPE_DOWN).none());

        make(answer("p.maps/p.maps.Route", "Way home"));
        assertEquals("Way home", summary(GestureInput.SWIPE_DOWN));
        GestureChoice choice = stored(GestureInput.SWIPE_DOWN);
        assertEquals(GestureChoice.Kind.SHORTCUT_INTENT, choice.kind);
        assertEquals("p.maps", choice.owner);
        Intent intent = Intent.parseUri(choice.target, Intent.URI_INTENT_SCHEME);
        assertEquals("p.maps.Route", intent.getComponent().getClassName());
        assertEquals("home", intent.getStringExtra("to"));
        assertEquals("no access to data comes with it", 0, intent.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION);

        open(GestureInput.SWIPE_DOWN);
        assertEquals("its app is open", List.of("drive, 2 shortcuts", "maps, 1 shortcut", "- Directions"), rows());
        ShadowPublishedShortcuts.offered = ShadowPublishedShortcuts.publish("p.maps", "work", "Way to work");
        make(new Intent());
        assertTrue("the way Android offers since version 8", ShadowPublishedShortcuts.accepted);
        assertEquals("shortcut:id:p.maps:Way+to+work:work", stored(GestureInput.SWIPE_DOWN).store());
    }

    @Test public void anAppGetsNothingOpenedThatItCouldNotOpenItself() {
        activity("p.bank.Secret", "p.bank", false, null);
        activity("p.bank.Guarded", "p.bank", true, "p.bank.OPEN");
        activity("p.bank.Main", "p.bank", true, null);
        open(GestureInput.SWIPE_DOWN);
        openTab();
        tap(1);
        for (String target : new String[] {"p.bank/p.bank.Secret", "p.bank/p.bank.Guarded", "p.bank/p.bank.Missing"}) {
            ShadowToast.reset();
            make(answer(target, "Way home"));
            assertTrue(target, stored(GestureInput.SWIPE_DOWN).none());
            assertTrue(shown() instanceof GestureChoiceFragment);
            assertEquals(activity.getString(R.string.action_unavailable), ShadowToast.getTextOfLatestToast());
        }
        make(answer("p.bank/p.bank.Main", null));
        assertEquals("without a name of its own it has that of its maker", "Directions", summary(GestureInput.SWIPE_DOWN));

        PackageInfo maps = packages.getInternalMutablePackageInfo("p.maps");
        maps.requestedPermissions = new String[] {"p.bank.OPEN"};
        maps.requestedPermissionsFlags = new int[] {PackageInfo.REQUESTED_PERMISSION_GRANTED};
        open(GestureInput.SWIPE_DOWN);
        make(answer("p.bank/p.bank.Guarded", "Account"));
        assertEquals("Account", summary(GestureInput.SWIPE_DOWN));
    }
}
