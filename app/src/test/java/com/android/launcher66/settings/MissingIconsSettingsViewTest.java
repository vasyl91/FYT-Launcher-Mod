package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Looper;
import android.text.Spanned;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.IconColors;
import com.android.launcher66.IconTarget;
import com.android.launcher66.IconThemesTest;
import com.android.launcher66.R;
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
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowPackageManager;

import java.util.Set;
import java.util.concurrent.TimeUnit;

/** The rows and the list for the apps that an icon pack does not have (LayoutSettings, MissingIconsPage). */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = IconThemesTest.TestPack.class,
        qualifiers = "w1080dp-h2340dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MissingIconsSettingsViewTest {
    private static final String PACK = "example.lines";
    private static final ComponentName KNOWN = new ComponentName("example.app", "example.app.Main"),
            OTHER = new ComponentName("other.app", "other.app.Main"), THIRD = new ComponentName("third.app", "third.app.Main");
    private static final IconColors PAIR = new IconColors(0xff102030, 0xffe0d0c0);

    private Context c;
    private SharedPreferences prefs;
    private ActivityController<SettingsActivity> controller;

    @Before public void open() throws Exception {
        c = RuntimeEnvironment.getApplication();
        prefs = PreferenceManager.getDefaultSharedPreferences(c);
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).commit();
        IconThemesTest.installPack(c, PACK, () -> icon(Color.RED, Color.YELLOW));
        ShadowPackageManager packages = shadowOf(c.getPackageManager());
        IntentFilter theme = new IntentFilter("org.adw.launcher.THEMES");
        theme.addCategory(Intent.CATEGORY_DEFAULT);
        activity(packages, new ComponentName(PACK, PACK + ".Main"), theme);
        for (ComponentName app : new ComponentName[] {KNOWN, OTHER, THIRD}) {
            IntentFilter launcher = new IntentFilter(Intent.ACTION_MAIN);
            launcher.addCategory(Intent.CATEGORY_LAUNCHER);
            activity(packages, app, launcher);
            packages.addActivityIcon(app, icon(0xff206040, Color.WHITE));
        }
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
    }

    @After public void close() {
        controller.pause().stop().destroy();
    }

    private static void activity(ShadowPackageManager packages, ComponentName name, IntentFilter filter) throws Exception {
        packages.addActivityIfNotPresent(name).exported = true;
        packages.addIntentFilterForActivity(name, filter);
    }

    private static Drawable icon(int ground, int sign) {
        return new AdaptiveIconDrawable(new ColorDrawable(ground), new InsetDrawable(new ColorDrawable(sign), .36f));
    }

    private static void settle() throws Exception {
        for (int i = 0; i < 3; i++) {
            LayoutSettings.catalogs.submit(() -> { }).get(20, TimeUnit.SECONDS);
            ShadowLooper.idleMainLooper();
        }
    }

    private LayoutSettings page(String name) throws Exception {
        LayoutSettings page = new LayoutSettings();
        page.setArguments(LayoutSettings.arguments(name));
        controller.get().getSupportFragmentManager().beginTransaction().replace(android.R.id.content, page).commitNow();
        settle();
        return page;
    }

    private LayoutSettings shown() {
        return (LayoutSettings) controller.get().getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    private static PreferenceViewHolder row(LayoutSettings page, String key) {
        PreferenceGroupAdapter rows = (PreferenceGroupAdapter) page.getListView().getAdapter();
        int row = rows.getPreferenceAdapterPosition(key);
        assertTrue(key, row >= 0);
        PreferenceViewHolder holder = rows.onCreateViewHolder(page.getListView(), rows.getItemViewType(row));
        rows.onBindViewHolder(holder, row);
        return holder;
    }

    private static boolean chosen(LayoutSettings page, String key) {
        return ((android.widget.CheckBox) row(page, key).findViewById(R.id.choice_check)).isChecked();
    }

    private static String app(IconTarget target, ComponentName app) {
        return target.missingAppsKey + ":" + app.flattenToShortString();
    }

    private static void assertSample(IconColors colors, LayoutSettings page, String key) {
        LinearLayout box = (LinearLayout) row(page, key).findViewById(R.id.icon_pack_samples);
        assertEquals(1, box.getChildCount());
        Bitmap drawn = IconThemesTest.drawIcon(((ImageView) box.getChildAt(0)).getDrawable());
        assertEquals(colors.ink(), drawn.getPixel(32, 32));
        assertEquals(colors.paper(), drawn.getPixel(32, 12));
    }

    @Test public void theRowsActOnlyWithAPackAndTheListOnlyWithTheSwitch() throws Exception {
        IconTarget home = IconTarget.HOME;
        LayoutSettings page = page("home_icons");
        Preference list = page.findPreference(home.missingAppsKey);
        androidx.preference.SwitchPreferenceCompat make = page.findPreference(home.missingKey);
        assertFalse(make.isChecked());
        assertFalse("no pack is chosen", make.isEnabled());
        assertFalse(list.isEnabled());

        home.select(prefs, PACK, false);
        home.ownColors(prefs, OTHER, true);
        page = page("home_icons");
        make = page.findPreference(home.missingKey);
        list = page.findPreference(home.missingAppsKey);
        assertTrue(make.isEnabled());
        assertFalse(list.isEnabled());
        assertEquals("1", list.getSummary());
        make.performClick();
        assertTrue(home.makesMissing(prefs));
        assertTrue(list.isEnabled());
        assertFalse("the drawer has its own", IconTarget.DRAWER.makesMissing(prefs));

        list.performClick();
        settle();
        assertEquals(c.getString(R.string.missing_icons_apps),
                ((TextView) shown().requireView().findViewById(R.id.layout_settings_title)).getText().toString());
        assertNotNull(shown().findPreference(app(home, OTHER)));
    }

    @Test public void withoutAPackIsAChoiceOfItsOwnAndListsEveryApp() throws Exception {
        IconTarget home = IconTarget.HOME;
        LayoutSettings page = page("home_icons");
        String system = home.packKey + ":", without = home.themedKey + ":without_pack";
        Preference make = page.findPreference(home.missingKey), list = page.findPreference(home.missingAppsKey);
        assertEquals(c.getString(R.string.material_without_pack), page.findPreference(without).getTitle());
        assertTrue(chosen(page, system));
        assertFalse(chosen(page, without));

        page.findPreference(without).performClick();
        assertTrue(home.withoutPack(prefs));
        assertFalse("the drawer has its own", IconTarget.DRAWER.withoutPack(prefs));
        assertTrue(chosen(page, without));
        assertFalse(chosen(page, system));
        assertFalse("every icon is made: nothing to switch", make.isVisible());
        assertTrue(list.isEnabled());

        page = page("home_icons");
        assertTrue(chosen(page, without));
        assertFalse(page.findPreference(home.missingKey).isVisible());
        page.findPreference(home.missingAppsKey).performClick();
        settle();
        for (ComponentName app : new ComponentName[] {KNOWN, OTHER, THIRD}) {
            assertNotNull(app.toString(), shown().findPreference(app(home, app)));
        }

        page = page("home_icons");
        page.findPreference(system).performClick();
        assertFalse(home.withoutPack(prefs));
        assertFalse(home.makesMissing(prefs));
        make = page.findPreference(home.missingKey);
        assertTrue(make.isVisible());
        assertFalse(make.isEnabled());
        assertFalse(page.findPreference(home.missingAppsKey).isEnabled());
    }

    @Test public void restoreDefaultsTurnsItOffAndForgetsTheAppsAndTheColors() throws Exception {
        IconTarget drawer = IconTarget.DRAWER;
        drawer.select(prefs, PACK, false);
        prefs.edit().putBoolean(drawer.missingKey, true).commit();
        drawer.ownColors(prefs, OTHER, true);
        drawer.selectMissingColors(prefs, PAIR);
        LayoutSettings page = page("drawer_icons");
        org.robolectric.util.ReflectionHelpers.callInstanceMethod(page, "resetIcons");
        assertFalse(drawer.makesMissing(prefs));
        assertEquals(Set.of(), drawer.ownColorApps(prefs));
        assertFalse(((androidx.preference.SwitchPreferenceCompat) page.findPreference(drawer.missingKey)).isChecked());
        assertNull(page.findPreference(drawer.missingAppsKey).getSummary());
    }

    @Test public void theListHasTheAppsThePackLacksEachAsItWillLook() throws Exception {
        for (IconTarget target : IconTarget.values()) {
            IconColors custom = new IconColors(0xff00ffff, 0xff000040);
            if (target == IconTarget.HOME) target.select(prefs, PACK, false);
            else target.selectColors(prefs, PACK, custom);
            prefs.edit().putBoolean(target.missingKey, true).commit();
            target.selectMissingColors(prefs, PAIR);
            LayoutSettings page = page(target == IconTarget.HOME ? "home_missing_icons" : "drawer_missing_icons");
            assertNull("the pack has it", page.findPreference(app(target, KNOWN)));
            // Those of the style: read from the pack's own icons, or the ones chosen for it
            IconColors styles = target == IconTarget.HOME ? new IconColors(Color.YELLOW, Color.RED) : custom;
            assertSample(styles, page, app(target, OTHER));
            assertSample(styles, page, app(target, THIRD));
            page.findPreference(app(target, OTHER)).performClick();
            assertEquals(Set.of(OTHER.flattenToShortString()), target.ownColorApps(prefs));
            assertSample(PAIR, page, app(target, OTHER));
            assertSample(styles, page, app(target, THIRD));
            page.findPreference(app(target, OTHER)).performClick();
            assertEquals(Set.of(), target.ownColorApps(prefs));
            assertSample(styles, page, app(target, OTHER));
        }
    }

    @Test public void thePairIsChosenInThePickerAndTheMarksAndRowsFollow() throws Exception {
        IconTarget home = IconTarget.HOME;
        home.select(prefs, PACK, false);
        prefs.edit().putBoolean(home.missingKey, true).commit();
        home.ownColors(prefs, OTHER, true);
        home.selectMissingColors(prefs, new IconColors(Color.WHITE, Color.BLACK));
        LayoutSettings page = page("home_missing_icons");
        page.findPreference(home.missingColorsKey).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        IconColorPicker picker = (IconColorPicker) page.getChildFragmentManager().findFragmentByTag(IconColorPicker.TAG);
        assertNotNull(picker);
        assertEquals(home.missingColorsKey, picker.storeKey());
        LinearLayout samples = picker.requireView().findViewById(R.id.icon_pack_samples);
        assertTrue("icons to try the colours on", samples.getChildCount() >= 2);
        page.saveIconColors(picker.storeKey(), PAIR);
        picker.dismiss();
        shadowOf(Looper.getMainLooper()).idle();

        assertEquals(PAIR, home.missingColors(c, prefs));
        assertEquals("the pack keeps its own", com.android.launcher66.IconVariant.STANDARD, home.variant(prefs));
        assertSample(PAIR, page, app(home, OTHER));
        Spanned title = (Spanned) ((TextView) row(page, home.missingColorsKey).findViewById(android.R.id.title)).getText();
        ColorMark[] marks = title.getSpans(0, title.length(), ColorMark.class);
        assertEquals(2, marks.length);
        assertEquals(PAIR.ink(), marks[0].color);
        assertEquals(PAIR.paper(), marks[1].color);
    }

    @Test public void aPackWithAnIconForEveryAppSaysSo() throws Exception {
        IconTarget home = IconTarget.HOME;
        home.select(prefs, "removed.pack", false);
        LayoutSettings page = page("home_missing_icons");
        PreferenceGroupAdapter rows = (PreferenceGroupAdapter) page.getListView().getAdapter();
        assertEquals(c.getString(R.string.missing_icons_none), rows.getItem(rows.getItemCount() - 1).getTitle());
    }
}
