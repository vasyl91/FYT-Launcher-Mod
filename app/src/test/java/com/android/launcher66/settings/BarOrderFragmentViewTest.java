package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.widget.CompoundButtonCompat;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.BarOrder;
import com.android.launcher66.BarOrderLayout;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.util.Arrays;
import java.util.List;

/**
 * The row "Order of the bar's elements" and its screen: the row names the elements in their order, the screen 
 * lists those the settings leave, a move is stored for this orientation as the screen is left (Back), 
 * and "Default" asks first and then puts everything back: the old order, every element on (the date off in portrait),
 * nothing stored.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "w2000dp-h1200dp-land-mdpi")
public class BarOrderFragmentViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @org.junit.After
    public void forget() {
        SettingsDialogMemory.forget();
    }

    private static String names(SettingsActivity activity, List<BarOrder.Element> order) {
        StringBuilder out = new StringBuilder();
        for (BarOrder.Element e : order) {
            if (out.length() > 0) {
                out.append(" \u00b7 ");
            }
            out.append(activity.getString(BarOrderFragment.nameOf(e)));
        }
        return out.toString();
    }

    private static Fragment current(SettingsActivity activity) {
        shadowOf(Looper.getMainLooper()).idle();
        return activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    private static BarOrderFragment.Adapter upper(Fragment screen) {
        RecyclerView list = screen.requireView().findViewById(R.id.bar_order_list);
        return (BarOrderFragment.Adapter) list.getAdapter();
    }

    /** Back: the screen stores the order of its upper list as it is left and goes back to "Bars". */
    private static void back(SettingsActivity activity) {
        activity.getOnBackPressedDispatcher().onBackPressed();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static BarOrderFragment.Adapter lower(Fragment screen) {
        RecyclerView list = screen.requireView().findViewById(R.id.bar_order_disabled_list);
        return (BarOrderFragment.Adapter) list.getAdapter();
    }

    private static void click(Fragment screen, int id) {
        View button = screen.requireView().findViewById(id);
        button.performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void aMoveAndOkStoreTheOrderAndDefaultPutsTheOldOneBack() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true)
                .putBoolean(Keys.WIDGET_BAR_NO_WEATHER, true).remove(Keys.HORIZONTAL_BAR_ORDER_LAND).apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity activity = controller.get();
        activity.getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new SettingsFragmentSecond()).commitNow();
        shadowOf(Looper.getMainLooper()).idle();

        SettingsFragmentSecond bars = (SettingsFragmentSecond) current(activity);
        Preference row = bars.findPreference(Keys.HORIZONTAL_BAR_ORDER);
        assertNotNull(row);
        // Landscape, the weather hidden: four elements, in the old order
        List<BarOrder.Element> shown = Arrays.asList(BarOrder.Element.DRAWER, BarOrder.Element.APPS,
                BarOrder.Element.MUSIC, BarOrder.Element.DATE);
        assertEquals(names(activity, shown), String.valueOf(row.getSummary()));

        row.performClick();
        Fragment screen = current(activity);
        assertTrue(screen instanceof BarOrderFragment);
        assertEquals(shown, upper(screen).items());

        // The drawer button to the right end, then back to "Bars": the order is stored as the screen is left
        upper(screen).move(0, 3);
        back(activity);
        // The hidden weather keeps its place, the last of the five
        assertEquals("apps,music,date,drawer,weather", prefs.getString(Keys.HORIZONTAL_BAR_ORDER_LAND, null));
        SettingsFragmentSecond back = (SettingsFragmentSecond) current(activity);
        Preference backRow = back.findPreference(Keys.HORIZONTAL_BAR_ORDER);
        assertEquals(names(activity, BarOrderLayout.shown(prefs, false)), String.valueOf(backRow.getSummary()));
        assertEquals(BarOrder.Element.DRAWER, BarOrderLayout.shown(prefs, false).get(3));

        // "Default" asks first: Cancel changes nothing
        backRow.performClick();
        Fragment again = current(activity);
        List<BarOrder.Element> moved = upper(again).items();
        click(again, R.id.bar_order_default);
        AlertDialog question = (AlertDialog) ShadowDialog.getLatestDialog();
        assertNotNull(question);
        assertTrue(question.isShowing());
        // In the settings' colours (D-78): on the 7862 the system's light dialog had white text on white
        TypedValue surface = new TypedValue();
        question.getContext().getTheme().resolveAttribute(android.R.attr.colorBackgroundFloating, surface, true);
        assertEquals(ContextCompat.getColor(activity, R.color.dark_surface), surface.data);
        TextView message = question.findViewById(android.R.id.message);
        assertNotNull(message);
        assertEquals(ContextCompat.getColor(activity, R.color.white), message.getCurrentTextColor());
        assertEquals(ContextCompat.getColor(activity, R.color.colorAccent),
                question.getButton(DialogInterface.BUTTON_POSITIVE).getCurrentTextColor());
        question.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(moved, upper(again).items());
        assertTrue(prefs.getBoolean(Keys.WIDGET_BAR_NO_WEATHER, false));

        // ... and the confirmation puts everything back: the old order, every element on again, nothing stored
        click(again, R.id.bar_order_default);
        question = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(question.isShowing());
        question.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(BarOrder.DEFAULT, upper(again).items());
        assertTrue(lower(again).items().isEmpty());
        back(activity);
        assertFalse(prefs.contains(Keys.HORIZONTAL_BAR_ORDER_LAND));
        assertFalse(prefs.contains(Keys.WIDGET_BAR_NO_WEATHER));
        SettingsFragmentSecond last = (SettingsFragmentSecond) current(activity);
        assertEquals(names(activity, BarOrder.DEFAULT),
                String.valueOf(last.findPreference(Keys.HORIZONTAL_BAR_ORDER).getSummary()));

        controller.pause().stop().destroy();
    }

    /**
     * The width each element of one orientation's bar has now, added up for those the user sees on it (a hidden drawer
     * button keeps its stored width but the bar gives it none).
     */
    private static float shownTotal(SharedPreferences prefs, boolean portrait) {
        float sum = 0f;
        for (BarOrder.Element e : BarOrderLayout.seen(prefs, portrait)) {
            sum += com.android.launcher66.WidgetBarLayout.storedWidth(prefs, e, portrait);
        }
        return sum;
    }

    /** The check box of an element of the upper list, clicked. */
    private static void turnOff(Fragment screen, BarOrder.Element element) {
        RecyclerView list = screen.requireView().findViewById(R.id.bar_order_list);
        list.measure(View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.AT_MOST));
        list.layout(0, 0, list.getMeasuredWidth(), list.getMeasuredHeight());
        RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(upper(screen).indexOf(element));
        assertNotNull(holder);
        holder.itemView.findViewById(R.id.bar_order_check).performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void fourHiddenRowsLeaveRoomForTheRemainingRowAndRestoreButton() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true)
                .putBoolean(Keys.WIDGET_BAR_NO_DATE, true).putBoolean(Keys.WIDGET_BAR_NO_MUSIC, true)
                .putBoolean(Keys.WIDGET_BAR_NO_WEATHER, true).putBoolean(Keys.WIDGET_BAR_NO_APPS, true).apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity activity = controller.get();
        activity.getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new BarOrderFragment()).commitNow();
        View root = current(activity).requireView();
        root.measure(View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 2000, 1000);
        RecyclerView active = root.findViewById(R.id.bar_order_list);
        RecyclerView off = root.findViewById(R.id.bar_order_disabled_list);
        View restore = root.findViewById(R.id.bar_order_default);
        assertTrue("the active list has room", active.getHeight() >=
                root.getResources().getDimensionPixelSize(R.dimen.settings_row_handle));
        assertTrue("hidden rows are accessible", off.getHeight() > 0);
        assertTrue("restore stays on screen", restore.getHeight() > 0
                && ((View) restore.getParent()).getBottom() <= root.getHeight());
        controller.pause().stop().destroy();
    }

    /** The checkbox is 55 % of its handle and the two outside margins match. */
    @Test
    public void theCheckBoxIsFiftyFivePercentOfTheHandle() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        SharedPreferences.Editor clean = prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true);
        clean.apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity activity = controller.get();
        activity.getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new BarOrderFragment()).commitNow();
        Fragment screen = current(activity);
        RecyclerView list = screen.requireView().findViewById(R.id.bar_order_list);
        screen.requireView().measure(View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY));
        screen.requireView().layout(0, 0, 2000, 1200);
        assertEquals("all rows enabled", ((View) list.getParent()).getHeight(), list.getHeight());
        list.measure(View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.AT_MOST));
        list.layout(0, 0, list.getMeasuredWidth(), list.getMeasuredHeight());
        RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
        assertNotNull(holder);
        View handle = holder.itemView.findViewById(R.id.bar_order_handle);
        CompoundButton check = holder.itemView.findViewById(R.id.bar_order_check);
        assertTrue(handle.getWidth() > 0);
        View area = holder.itemView.findViewById(R.id.bar_order_check_area);
        assertEquals(handle.getLeft(), list.getWidth() - area.getLeft() - check.getRight(), 1);
        assertEquals(24 * handle.getResources().getDisplayMetrics().density,
                holder.itemView.getHeight() - handle.getHeight(), 2);
        assertTrue(check.isChecked());
        android.graphics.drawable.Drawable box = CompoundButtonCompat.getButtonDrawable(check);
        assertNotNull(box);
        assertEquals("checked, wide", 0.55f * handle.getWidth(), box.getIntrinsicWidth(), 1f);
        assertEquals("checked, high", 0.55f * handle.getHeight(), box.getIntrinsicHeight(), 1f);
        box.setState(new int[0]);
        assertEquals("not checked, wide", 0.55f * handle.getWidth(), box.getIntrinsicWidth(), 1f);
        assertTrue("the whole box can be seen", check.getHeight() >= box.getIntrinsicHeight());

        controller.pause().stop().destroy();
    }

    /**
     * The owner, 2026-12-03 (A55 and 7862): the check box was hard to hit. It sits in the middle of an area a finger hits,
     * at least 48 dp each way, and a tap in that area beside the box turns the element off as a tap on the box does.
     */
    @Test
    public void aTapBesideTheCheckBoxTurnsTheElementOff() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        SharedPreferences.Editor clean = prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true);
        clean.apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity activity = controller.get();
        activity.getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new BarOrderFragment()).commitNow();
        Fragment screen = current(activity);
        RecyclerView list = screen.requireView().findViewById(R.id.bar_order_list);
        list.measure(View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.AT_MOST));
        list.layout(0, 0, list.getMeasuredWidth(), list.getMeasuredHeight());
        BarOrder.Element weather = BarOrder.Element.WEATHER;
        RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(upper(screen).indexOf(weather));
        assertNotNull(holder);
        View area = holder.itemView.findViewById(R.id.bar_order_check_area);
        CompoundButton check = holder.itemView.findViewById(R.id.bar_order_check);
        float density = activity.getResources().getDisplayMetrics().density;
        assertTrue("wide enough for a finger", area.getWidth() >= 48 * density);
        assertTrue("high enough for a finger", area.getHeight() >= 48 * density);
        assertTrue("the box inside it", check.getWidth() < area.getWidth() && check.getLeft() > 0);

        // A corner of the area, beside the box
        long now = android.os.SystemClock.uptimeMillis();
        float x = 2f;
        float y = 2f;
        assertTrue(x < check.getLeft() && y < check.getTop());
        area.dispatchTouchEvent(android.view.MotionEvent.obtain(now, now, android.view.MotionEvent.ACTION_DOWN, x, y, 0));
        area.dispatchTouchEvent(android.view.MotionEvent.obtain(now, now + 50, android.view.MotionEvent.ACTION_UP, x, y, 0));
        shadowOf(Looper.getMainLooper()).idle();

        assertFalse(upper(screen).items().contains(weather));
        assertTrue(lower(screen).items().contains(weather));
        assertTrue(prefs.getBoolean(Keys.WIDGET_BAR_NO_WEATHER, false));

        controller.pause().stop().destroy();
    }

    /**
     * The owner, 2026-12-03: the row's summary named "App drawer button" even with its check box off. The hidden drawer
     * button stays in the bar's chain of anchors, so BarOrder.shown keeps it; the summary names only what is seen. Nor is
     * it a neighbour that gets width in the other orientation: the apps turned off after it give all their portrait
     * width to the music, and the portrait bar stays whole.
     */
    @Test
    public void aHiddenDrawerButtonIsNotInTheSummaryNorGivenWidth() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        SharedPreferences.Editor clean = prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true);
        clean.apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity activity = controller.get();
        activity.getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new BarOrderFragment()).commitNow();
        Fragment screen = current(activity);
        String drawer = activity.getString(BarOrderFragment.nameOf(BarOrder.Element.DRAWER));
        assertTrue(BarOrderFragment.summary(activity, prefs).contains(drawer));

        turnOff(screen, BarOrder.Element.DRAWER);
        assertTrue("still an anchor", BarOrderLayout.shown(prefs, false).contains(BarOrder.Element.DRAWER));
        assertFalse(BarOrderFragment.summary(activity, prefs).contains(drawer));
        assertEquals(names(activity, BarOrderLayout.seen(prefs, false)), BarOrderFragment.summary(activity, prefs));

        float portraitMusic = com.android.launcher66.WidgetBarLayout.storedWidth(prefs, BarOrder.Element.MUSIC, true);
        float portraitApps = com.android.launcher66.WidgetBarLayout.storedWidth(prefs, BarOrder.Element.APPS, true);
        turnOff(screen, BarOrder.Element.APPS);
        assertEquals("the music, the apps' only neighbour seen in portrait",
                portraitMusic + portraitApps,
                com.android.launcher66.WidgetBarLayout.storedWidth(prefs, BarOrder.Element.MUSIC, true), 0.0002f);
        assertEquals("landscape", 1f, shownTotal(prefs, false), 0.0002f);
        assertEquals("portrait", 1f, shownTotal(prefs, true), 0.0002f);

        controller.pause().stop().destroy();
    }

    /**
     * Round 32's review: the "hide ..." options but the date's are the same in both orientations, so an element turned
     * off in landscape leaves the portrait bar too; its width goes to its neighbours there as well, and "Default" in
     * landscape, which turns it on again in both, puts the portrait widths back too. The portrait bar's elements add up
     * to the whole bar all along, with no gap and no element past its end.
     */
    @Test
    public void hideAndDefaultInOneOrientationKeepTheOtherBarWhole() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        SharedPreferences.Editor clean = prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true);
        clean.apply();
        assertEquals(1f, shownTotal(prefs, true), 0.0002f);
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity activity = controller.get();
        activity.getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new BarOrderFragment()).commitNow();
        Fragment screen = current(activity);

        turnOff(screen, BarOrder.Element.WEATHER);
        assertTrue(prefs.getBoolean(Keys.WIDGET_BAR_NO_WEATHER, false));
        assertEquals("landscape", 1f, shownTotal(prefs, false), 0.0002f);
        assertEquals("portrait, the weather gone there too", 1f, shownTotal(prefs, true), 0.0002f);

        click(screen, R.id.bar_order_default);
        AlertDialog question = (AlertDialog) ShadowDialog.getLatestDialog();
        question.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(prefs.contains(Keys.WIDGET_BAR_NO_WEATHER));
        assertEquals("landscape", 1f, shownTotal(prefs, false), 0.0002f);
        assertEquals("portrait, the weather back there too", 1f, shownTotal(prefs, true), 0.0002f);

        controller.pause().stop().destroy();
    }

    @Test
    public void oneRowOpensTheListOfTheOrientationTheScreenIsInAlsoAfterATurn() {
        // One row, the list of the orientation the screen is in now
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true)
                .putBoolean(Keys.WIDGET_BAR_NO_WEATHER, false).putBoolean(Keys.WIDGET_BAR_NO_DATE, false)
                .remove(Keys.HORIZONTAL_BAR_ORDER_LAND).remove(Keys.HORIZONTAL_BAR_ORDER_PORT).apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity activity = controller.get();
        activity.getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new SettingsFragmentSecond()).commitNow();
        shadowOf(Looper.getMainLooper()).idle();

        ((SettingsFragmentSecond) current(activity)).findPreference(Keys.HORIZONTAL_BAR_ORDER).performClick();
        Fragment landscape = current(activity);
        assertEquals("landscape: the five, the date among them", 5, upper(landscape).getItemCount());

        // The screen turns with the screen open. On a phone the settings are created again for the other density
        // (SettingsActivity.onConfigurationChanged calls recreate()), and the fragment manager brings the screen back
        RuntimeEnvironment.setQualifiers("w1200dp-h2000dp-port-mdpi");
        controller.recreate();
        shadowOf(Looper.getMainLooper()).idle();
        SettingsActivity turned = controller.get();
        Fragment portrait = current(turned);
        assertTrue("the screen is open again", portrait instanceof BarOrderFragment);
        // The date is off by default in portrait: in the lower list, nothing stored for it
        assertEquals("portrait: four, the date is off by default", 4, upper(portrait).getItemCount());
        assertFalse(upper(portrait).items().contains(BarOrder.Element.DATE));
        assertEquals(Arrays.asList(BarOrder.Element.DATE), lower(portrait).items());
        assertFalse(prefs.contains(Keys.NO_DATE_PORT));

        // Leaving the screen stores the portrait order only
        upper(portrait).move(0, 3);
        back(turned);
        assertNotNull(prefs.getString(Keys.HORIZONTAL_BAR_ORDER_PORT, null));
        assertFalse(prefs.contains(Keys.HORIZONTAL_BAR_ORDER_LAND));
        SettingsFragmentSecond back = (SettingsFragmentSecond) current(turned);
        assertEquals(names(turned, BarOrderLayout.shown(prefs, true)),
                String.valueOf(back.findPreference(Keys.HORIZONTAL_BAR_ORDER).getSummary()));

        controller.pause().stop().destroy();
    }
}
