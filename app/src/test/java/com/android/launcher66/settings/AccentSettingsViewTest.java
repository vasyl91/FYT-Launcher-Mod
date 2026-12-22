package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.FragmentManager;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.ThemeAccent;
import com.android.launcher66.colorpicker.ColorPicker;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * The accent of the settings reaches the creator's screen: every switch of its rows has it for the thumb when on, the
 * row "Set global theme color" is there, and with "Stock layout" the default blue is back. The buttons the PiP and
 * widget rows draw for themselves ("Page", "Adjust", "Reset") take the colour when they are sized, after the painter
 * has been over the row: they read it there too, or the default blue wins the race (the owner on the A55, 2026-11-27).
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "w1080dp-h2340dp-port-mdpi")
public class AccentSettingsViewTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final int RED = 0xffd32f2f;

    private static SharedPreferences prefs() {
        return PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
    }

    private static SettingsFragmentSecond open(ActivityController<SettingsActivity> controller) {
        FragmentManager manager = controller.get().getSupportFragmentManager();
        SettingsFragmentSecond screen = new SettingsFragmentSecond();
        manager.beginTransaction().replace(android.R.id.content, screen).commitNow();
        ShadowLooper.idleMainLooper();
        RecyclerView list = screen.getListView();
        list.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, 1080, 2000);
        ShadowLooper.idleMainLooper();
        return screen;
    }

    private static void switchesIn(View view, List<SwitchCompat> found) {
        if (view instanceof SwitchCompat) {
            found.add((SwitchCompat) view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                switchesIn(group.getChildAt(i), found);
            }
        }
    }

    /** The view of the row of this key, brought onto the list and laid out, its posted sizing done. */
    private static View row(SettingsFragmentSecond screen, String key) {
        RecyclerView list = screen.getListView();
        int position = ((PreferenceGroup.PreferencePositionCallback) list.getAdapter())
                .getPreferenceAdapterPosition(key);
        assertTrue("the row " + key + " is on the screen", position >= 0);
        list.scrollToPosition(position);
        list.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, 1080, 2000);
        ShadowLooper.idleMainLooper();
        RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(position);
        assertNotNull("the row " + key + " is shown", holder);
        return holder.itemView;
    }

    /** The colour a button of a row is filled with. */
    private static int fill(View row, int id) {
        View button = row.findViewById(id);
        assertNotNull(button);
        Drawable background = button.getBackground();
        if (background instanceof RippleDrawable ripple) background = ripple.getDrawable(0);
        assertTrue(background instanceof GradientDrawable);
        return ((GradientDrawable) background).getColor().getDefaultColor();
    }

    private static int checkedThumb(SwitchCompat toggle) {
        ColorStateList thumb = toggle.getThumbTintList();
        return thumb.getColorForState(new int[] {android.R.attr.state_checked}, thumb.getDefaultColor());
    }

    @Test
    public void aButtonHasBlackTextOnlyOnAReallyLightColour() {
        int white = 0xffffffff, black = 0xff000000;
        assertEquals("ADJUST and PAGE on the default blue", white, ThemeAccent.onButton(ThemeAccent.DEFAULT));
        assertEquals("the badge and the letter bubble keep their rule", black, ThemeAccent.onColor(ThemeAccent.DEFAULT));
        for (int dark : new int[]{black, 0xffff0000, 0xff0000ff, 0xff2e7d32, 0xff777777, 0xff4caf50, 0xff03a9f4}) {
            assertEquals(Integer.toHexString(dark), white, ThemeAccent.onButton(dark));
        }
        for (int light : new int[]{white, 0xffffff00, 0xffffc107, 0xff00ff00, 0xffcce0ff}) {
            assertEquals(Integer.toHexString(light), black, ThemeAccent.onButton(light));
        }
    }

    @Test
    public void versionDetailsMatchTheHeadingOnEveryBind() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putInt(ThemeAccent.KEY, RED).apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        ShadowLooper.idleMainLooper();
        SettingsFragmentFirst first = (SettingsFragmentFirst) controller.get().getSupportFragmentManager()
                .findFragmentById(android.R.id.content);
        RecyclerView list = first.getListView();
        DimmingPreferenceAdapter adapter = (DimmingPreferenceAdapter) list.getAdapter();
        int position = adapter.getPreferenceAdapterPosition("app_version");
        var holder = adapter.onCreateViewHolder(list, adapter.getItemViewType(position));
        for (int color : new int[]{RED, 0xff2e7d32}) {
            prefs().edit().putInt(ThemeAccent.KEY, color).apply();
            adapter.onBindViewHolder(holder, position);
            assertEquals(color, ((TextView) holder.findViewById(android.R.id.title)).getCurrentTextColor());
            assertEquals(color, ((TextView) holder.findViewById(android.R.id.summary)).getCurrentTextColor());
        }
        controller.pause().stop().destroy();
    }

    @Test
    public void bothBarEditorsDimTheSelectedAccentWhenARowIsUnchecked() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putInt(ThemeAccent.KEY, RED)
                .putBoolean(Keys.NO_DATE_PORT, false).putString(Keys.BAR_DATE_LINES, "date,weekday,time").apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        for (androidx.fragment.app.Fragment editor : new androidx.fragment.app.Fragment[]{
                new BarDateFragment(), new BarOrderFragment()}) {
            controller.get().getSupportFragmentManager().beginTransaction()
                    .replace(android.R.id.content, editor).commitNow();
            ShadowLooper.idleMainLooper();
            RecyclerView active = editor.requireView().findViewById(R.id.bar_order_list);
            RecyclerView off = editor.requireView().findViewById(R.id.bar_order_disabled_list);
            View divider = editor.requireView().findViewById(R.id.bar_order_divider);
            assertEquals(View.GONE, divider.getVisibility());
            assertEquals(RED, fill(active, R.id.bar_order_handle));
            active.findViewById(R.id.bar_order_check).performClick();
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
            assertEquals(View.VISIBLE, divider.getVisibility());
            assertEquals(RED, fill(off, R.id.bar_order_handle));
            assertEquals(0.38f, off.findViewById(R.id.bar_order_handle).getAlpha(), 0.001f);
            assertEquals(1f, active.findViewById(R.id.bar_order_handle).getAlpha(), 0f);
            off.findViewById(R.id.bar_order_check).performClick();
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
            assertEquals(View.GONE, divider.getVisibility());
            assertEquals(RED, fill(active, R.id.bar_order_handle));
        }
        controller.pause().stop().destroy();
    }

    @Test
    public void bothBarEditorsUseTheAccentForRestoreDefault() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putInt(ThemeAccent.KEY, RED).apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        for (androidx.fragment.app.Fragment editor : new androidx.fragment.app.Fragment[]{
                new BarDateFragment(), new BarOrderFragment()}) {
            controller.get().getSupportFragmentManager().beginTransaction()
                    .replace(android.R.id.content, editor).commitNow();
            TextView restore = editor.requireView().findViewById(R.id.bar_order_default);
            assertEquals(RED, restore.getCurrentTextColor());
        }
        controller.pause().stop().destroy();
    }

    @Test
    public void layoutTypeRepaintsTheSameVisibleControlsBeforeTheClickReturns() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, false).putInt(ThemeAccent.KEY, RED).apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        ShadowLooper.idleMainLooper();
        SettingsFragmentFirst first = (SettingsFragmentFirst) controller.get().getSupportFragmentManager()
                .findFragmentById(android.R.id.content);
        RecyclerView list = first.getListView();
        SeekBar scale = list.findViewById(R.id.autohide_seekbar);
        int index = ((PreferenceGroup.PreferencePositionCallback) list.getAdapter())
                .getPreferenceAdapterPosition("layout_category");
        TextView heading = list.findViewHolderForAdapterPosition(index).itemView.findViewById(android.R.id.title);
        for (int color : new int[]{RED, ThemeAccent.DEFAULT, RED}) {
            first.findPreference(Keys.USER_LAYOUT).performClick();
            assertEquals(color, heading.getCurrentTextColor());
            assertEquals(color, scale.getProgressTintList().getDefaultColor());
            ShadowLooper.idleMainLooper();
            assertEquals(color, heading.getCurrentTextColor());
        }
        controller.pause().stop().destroy();
    }

    @Test
    public void selectAndDefaultRepaintTheSameRowsBeforeThePickerCloses() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putInt(ThemeAccent.KEY, RED).apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = open(controller);
        List<SwitchCompat> switches = new ArrayList<>();
        switchesIn(screen.getListView(), switches);
        assertFalse(switches.isEmpty());
        for (int color : new int[]{0xff2e7d32, ThemeAccent.DEFAULT}) {
            screen.findPreference(ThemeAccent.KEY).performClick();
            ShadowLooper.idleMainLooper();
            ColorPicker picker = ColorPickerTargets.find(screen.getParentFragmentManager(), ColorPickerTargets.TAG_ACCENT);
            assertNotNull(picker);
            assertEquals(ThemeAccent.color(controller.get()), picker.requireView().findViewById(R.id.hexCode)
                    .getBackgroundTintList().getDefaultColor());
            for (int id : new int[]{R.id.defaultColorButton, R.id.okColorButton}) {
                TextView button = picker.requireView().findViewById(id);
                assertEquals(ThemeAccent.onButton(ThemeAccent.color(controller.get())), button.getCurrentTextColor());
            }
            picker.setColor(color);
            picker.requireView().findViewById(color == ThemeAccent.DEFAULT
                    ? R.id.defaultColorButton : R.id.okColorButton).performClick();
            for (SwitchCompat toggle : switches) assertEquals(color, checkedThumb(toggle));
            ShadowLooper.idleMainLooper();
            for (SwitchCompat toggle : switches) assertEquals(color, checkedThumb(toggle));
        }
        controller.pause().stop().destroy();
    }

    @Test
    public void everySwitchOfTheCreatorsScreenHasTheChosenAccentWhenOn() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putInt(ThemeAccent.KEY, RED).apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = open(controller);
        assertTrue("the row of the colour is on the screen", screen.findPreference(ThemeAccent.KEY) != null);
        List<SwitchCompat> switches = new ArrayList<>();
        switchesIn(screen.getListView(), switches);
        assertFalse("the list shows switches", switches.isEmpty());
        for (SwitchCompat toggle : switches) {
            assertEquals(RED, checkedThumb(toggle));
        }
        controller.pause().stop().destroy();
    }

    @Test
    public void aChangeOfTheColourReachesTheRowsAtOnceAndTheStockLayoutGivesTheDefaultBack() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putInt(ThemeAccent.KEY, RED).apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = open(controller);
        prefs().edit().putInt(ThemeAccent.KEY, 0xff2e7d32).apply();
        ShadowLooper.idleMainLooper();
        List<SwitchCompat> switches = new ArrayList<>();
        switchesIn(screen.getListView(), switches);
        assertFalse(switches.isEmpty());
        assertEquals(0xff2e7d32, checkedThumb(switches.get(0)));

        prefs().edit().putBoolean(Keys.USER_LAYOUT, false).apply();
        ShadowLooper.idleMainLooper();
        switches.clear();
        switchesIn(screen.getListView(), switches);
        assertEquals(ThemeAccent.DEFAULT, checkedThumb(switches.get(0)));
        controller.pause().stop().destroy();
    }

    @Test public void backgroundChooserTitleAndTintedButtonFollowLightAndDarkAccents() {
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        View chooser = controller.get().getLayoutInflater().inflate(R.layout.bar_background_selector, null);
        for (int accent : new int[]{0xffffffff, 0xff000000, 0xff00ff00, 0xff0000ff}) {
            com.android.launcher66.AccentPainter.paint(chooser, accent);
            for (int id : new int[]{R.id.bar_background_dialog_title, R.id.bar_background_cancel_button}) {
                assertEquals(ThemeAccent.onButton(accent), ((TextView) chooser.findViewById(id)).getCurrentTextColor());
            }
        }
        controller.pause().stop().destroy();
    }

    @Test
    public void restartRepaintsTheActiveButtonAndKeepsTheOthersGrey() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putInt(ThemeAccent.KEY, RED)
                .putBoolean(Keys.PIP_FIRST, true).putString(Keys.PIP_FIRST_PACKAGE, "example.maps").apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = open(controller);
        View restart = row(screen, Keys.RESTART_PIP);
        TextView first = restart.findViewById(R.id.btnRestartFirst);
        assertEquals(RED, fill(restart, R.id.btnRestartFirst));
        for (int color : new int[]{android.graphics.Color.WHITE, 0xff2e7d32}) {
            prefs().edit().putInt(ThemeAccent.KEY, color).apply();
            assertEquals(color, fill(restart, R.id.btnRestartFirst));
            assertEquals(ThemeAccent.onButton(color), first.getCurrentTextColor());
            assertEquals(android.graphics.Color.GRAY, fill(restart, R.id.btnRestartSecond));
        }
        controller.pause().stop().destroy();
    }

    @Test
    public void theButtonsOfThePipAndWidgetRowsHaveTheChosenColourAlsoAfterAChange() {
        prefs().edit().clear().putBoolean(Keys.USER_LAYOUT, true).putInt(ThemeAccent.KEY, RED).apply();
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentSecond screen = open(controller);
        assertEquals("the PiP's page button", RED, fill(row(screen, Keys.PIP_FIRST), R.id.btnScreenContainer));
        View music = row(screen, Keys.USER_MUSIC);
        assertEquals("the music widget's page button", RED, fill(music, R.id.btnScreenContainer));
        for (int background : new int[]{0xffffffff, 0xff000000, 0xffffff00, 0xff0000ff, 0xff777777}) {
            prefs().edit().putInt(ThemeAccent.KEY, background).apply();
            for (int id : new int[]{R.id.tvScreenLabel, R.id.etScreenNumber, R.id.btnPositionPip}) {
                int ink = ((TextView) music.findViewById(id)).getCurrentTextColor();
                assertEquals(ThemeAccent.onButton(background), ink);
                assertTrue(androidx.core.graphics.ColorUtils.calculateContrast(ink, background) >= 2.3);
            }
        }

        prefs().edit().putInt(ThemeAccent.KEY, 0xff2e7d32).apply();
        assertEquals(0xff2e7d32, fill(music, R.id.btnScreenContainer));
        assertEquals(0xff2e7d32, fill(music, R.id.btnPositionPip));
        ShadowLooper.idleMainLooper();
        assertEquals(0xff2e7d32, fill(row(screen, Keys.PIP_FIRST), R.id.btnScreenContainer));
        assertEquals(0xff2e7d32, fill(row(screen, Keys.USER_MUSIC), R.id.btnScreenContainer));
        controller.pause().stop().destroy();
    }
}
