package com.android.launcher66.settings;

import com.android.launcher66.Launcher;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.GestureInput;
import com.android.launcher66.GestureSettings;
import com.android.launcher66.GridMargins;
import com.android.launcher66.IconColors;
import com.android.launcher66.IconLabels;
import com.android.launcher66.IconPlace;
import com.android.launcher66.IconTarget;
import com.android.launcher66.IconTextSize;
import com.android.launcher66.IconVariant;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Point;
import android.os.Looper;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SeekBarPreference;
import com.android.launcher66.PopupAction;
import com.android.launcher66.PopupAppearance;
import com.android.launcher66.PopupMenuSize;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.ThemeAccent;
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
import org.robolectric.shadows.ShadowDialog;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class, qualifiers = "w400dp-h800dp-port-mdpi")
public class PopupSettingsViewTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private ActivityController<SettingsActivity> controller;
    private SettingsActivity activity;
    private SharedPreferences prefs;
    private SettingsFragmentFirst parent;

    @Before public void openSettings() {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).apply();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        activity = controller.get();
        idle();
        parent = (SettingsFragmentFirst) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    @After public void closeSettings() {
        controller.pause().stop().destroy();
    }

    private void back() {
        activity.getOnBackPressedDispatcher().onBackPressed();
        idle();
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private LayoutSettings grid(String key) {
        LayoutSettings.open(parent, key);
        idle();
        return (LayoutSettings) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    private LayoutSettings open(String key) {
        if (key.equals("home_icons") || key.equals("drawer_icons") || key.equals("popup_editor")) {
            assertNull(parent.findPreference("icon_appearance"));
            if (parent.isAdded()) {
                parent.findPreference(Keys.CREATOR_FIRST).performClick();
                idle();
            }
            SettingsFragmentSecond creator = (SettingsFragmentSecond) activity.getSupportFragmentManager()
                    .findFragmentById(android.R.id.content);
            androidx.preference.PreferenceCategory category = creator.findPreference(
                    key.equals("drawer_icons") ? "all_apps_category" : "home_layout_category");
            Preference row = category.findPreference(key);
            assertSame(category, row.getParent());
            row.performClick();
        } else {
            parent.findPreference(key).performClick();
        }
        idle();
        return (LayoutSettings) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    @Test public void editorsShowTheirLocalizedTitleAboveTheList() {
        String[] pages = {"system_bars", "screen_lock_method", "home_grid", "drawer_grid",
                "popup_editor", "app_widgets", "drawer_icons", "home_icons", "home_folders", "gestures_and_input"};
        int[] titles = {R.string.system_bars_editor, R.string.screen_lock_method,
                R.string.home_grid_title, R.string.drawer_grid_title, R.string.popup_editor,
                R.string.app_widgets, R.string.drawer_icons, R.string.home_icons, R.string.home_folders,
                R.string.gestures_and_input};
        android.widget.TextView heading = null;
        for (int i = 0; i < pages.length; i++) {
            LayoutSettings.open(parent, pages[i]);
            idle();
            LayoutSettings page = (LayoutSettings) activity.getSupportFragmentManager()
                    .findFragmentById(android.R.id.content);
            LinearLayout screen = (LinearLayout) page.requireView();
            heading = screen.findViewById(R.id.layout_settings_title);
            assertSame(pages[i], heading.getParent(), screen.getChildAt(0));
            assertEquals(pages[i], activity.getString(titles[i]), heading.getText().toString());
            assertEquals(pages[i], View.VISIBLE, heading.getVisibility());
            assertFalse(activity.getSupportActionBar().isShowing());
            activity.getSupportFragmentManager().popBackStackImmediate();
            assertMainTitle(parent, R.string.launcher_settings, heading);
        }
        parent.findPreference(Keys.CREATOR_FIRST).performClick();
        idle();
        assertMainTitle((SettingsFragmentSecond) activity.getSupportFragmentManager()
                .findFragmentById(android.R.id.content), R.string.launcher_creator, heading);
    }

    /** The two main lists have the very title the pages opened from them have: its size, its style and its place. */
    private void assertMainTitle(androidx.preference.PreferenceFragmentCompat main, int title,
                                 android.widget.TextView subpage) {
        assertFalse(activity.getSupportActionBar().isShowing());
        View screen = main.requireView();
        android.widget.TextView heading = screen.findViewById(R.id.layout_settings_title);
        assertEquals(activity.getString(title), heading.getText().toString());
        assertEquals(activity.statusBarRoom(), screen.getPaddingTop());
        assertEquals(0, main.getListView().getPaddingTop());
        assertEquals(subpage.getTextSize(), heading.getTextSize(), 0);
        assertEquals(subpage.getTypeface(), heading.getTypeface());
        assertEquals(subpage.getPaddingTop(), heading.getPaddingTop());
        assertEquals(subpage.getPaddingLeft(), heading.getPaddingLeft());
        assertEquals(subpage.getCurrentTextColor(), heading.getCurrentTextColor());
    }

    private View bind(LayoutSettings page, Class<? extends Preference> type) {
        PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) page.getListView().getAdapter();
        for (int i = 0; i < adapter.getItemCount(); i++) {
            if (type.isInstance(adapter.getItem(i))) {
                PreferenceViewHolder holder = adapter.onCreateViewHolder(page.getListView(), adapter.getItemViewType(i));
                adapter.onBindViewHolder(holder, i);
                return holder.itemView;
            }
        }
        throw new AssertionError(type.getName());
    }

    @Test public void iconHeadingsKeepTheirAccentWhenTheSameHolderIsRebound() {
        prefs.edit().putInt(ThemeAccent.KEY, 0xff912375).apply();
        LayoutSettings page = open("home_icons");
        PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) page.getListView().getAdapter();
        int[] titles = {R.string.theme_editor, R.string.shape_editor, R.string.icon_label};
        int headings = 0;
        for (int i = 0; i < adapter.getItemCount(); i++) {
            if (!(adapter.getItem(i) instanceof androidx.preference.PreferenceCategory)) continue;
            PreferenceViewHolder holder = adapter.onCreateViewHolder(page.getListView(), adapter.getItemViewType(i));
            adapter.onBindViewHolder(holder, i);
            adapter.onBindViewHolder(holder, i);
            android.widget.TextView title = holder.itemView.findViewById(android.R.id.title);
            assertEquals(activity.getString(titles[headings++]), title.getText().toString());
            assertEquals(0xff912375, title.getCurrentTextColor());
        }
        assertEquals(titles.length, headings);
    }

    @Test public void androidXChoiceDialogsUseTheSameAccentAsTheSettings() {
        prefs.edit().putInt(ThemeAccent.KEY, 0xff912375).putBoolean("show_status_bar", true).apply();
        LayoutSettings.open(parent, "system_bars");
        idle();
        LayoutSettings page = (LayoutSettings) activity.getSupportFragmentManager()
                .findFragmentById(android.R.id.content);
        page.findPreference(Keys.STATUS_BAR_BACKGROUND).performClick();
        idle();
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        android.widget.CheckedTextView item = (android.widget.CheckedTextView) dialog.getListView().getChildAt(0);
        assertEquals(0xff912375, item.getCheckMarkTintList().getColorForState(
                new int[]{android.R.attr.state_checked}, 0));
        assertEquals(0xff912375, dialog.getButton(AlertDialog.BUTTON_NEGATIVE).getCurrentTextColor());
        dialog.dismiss();
    }

    @Test public void backFromPopupKeepsNavigationAndTheGridSampleBindsThroughAndroidX() {
        open("popup_editor");
        activity.getOnBackPressedDispatcher().onBackPressed();
        idle();
        SettingsFragmentSecond creator = (SettingsFragmentSecond) activity.getSupportFragmentManager()
                .findFragmentById(android.R.id.content);
        Preference badges = creator.findPreference(Keys.NOTIFICATION_BADGES);
        assertSame(creator.findPreference("home_layout_category"), badges.getParent());
        assertEquals(creator.findPreference("home_icons").getOrder() + 1, creator.findPreference("home_folders").getOrder());
        assertEquals(creator.findPreference("home_folders").getOrder() + 1, badges.getOrder());
        assertEquals(badges.getOrder() + 1, creator.findPreference("popup_editor").getOrder());
        badges.performClick();
        idle();
        assertTrue(activity.getSupportFragmentManager().findFragmentById(android.R.id.content)
                instanceof NotificationBadgesFragment);
        activity.getOnBackPressedDispatcher().onBackPressed();
        idle();
        assertSame(creator, activity.getSupportFragmentManager().findFragmentById(android.R.id.content));
        assertTrue(bind(open("home_icons"), LayoutPreview.class) instanceof GridSampleView);
        activity.getOnBackPressedDispatcher().onBackPressed();
        idle();
        assertTrue(activity.getSupportFragmentManager().findFragmentById(android.R.id.content)
                instanceof SettingsFragmentSecond);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void drawerPreviewUsesRealSearchAndBothStripPositions() {
        checkDrawerPreviewNames("Tools");
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w800dp-h400dp-land-mdpi")
    public void landscapeDrawerPreviewShowsLongTabNames() {
        checkDrawerPreviewNames("Narzędzia i aplikacje do nawigacji samochodowej");
    }

    private void checkDrawerPreviewNames(String name) {
        var tabs = com.android.launcher66.DrawerTabsStore.load(prefs, null);
        tabs.add(name, false);
        com.android.launcher66.DrawerTabsStore.save(prefs, tabs);
        prefs.edit().putBoolean(Keys.ALL_APPS_SEARCH, true).putInt(ThemeAccent.KEY, Color.GREEN).apply();
        GridSampleView preview = new GridSampleView(activity, null);
        preview.configure(true, false);
        android.graphics.Point screen = HomeWallpaperSource.screenSize(activity);
        int w = screen.x / 2, h = screen.y / 2;
        preview.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        preview.layout(0, 0, w, h);
        for (String position : new String[]{"top", "bottom"}) {
            prefs.edit().putString(Keys.DRAWER_TAB_BAR_POSITION, position).apply();
            GridPreviewGeometry grid = new GridPreviewGeometry(activity, prefs, screen, true, GridMargins.Sides.NONE, 100);
            preview.setGeometry(grid);
            com.android.launcher66.AppSearchBar search =
                    org.robolectric.util.ReflectionHelpers.getField(preview, "searchBar");
            com.android.launcher66.DrawerTabStrip strip =
                    org.robolectric.util.ReflectionHelpers.getField(preview, "tabStrip");
            assertEquals(screen.x, search.getWidth());
            assertEquals(2, strip.count());
            assertEquals(position.equals("top"), strip.isBarOnTop());
            Bitmap rendered = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            preview.draw(new Canvas(rendered));
            // At half scale, sample only the names, away from the divider and underline.
            int y = ((grid.tabsAbove ? grid.top : screen.y) - grid.header.gap() - grid.stripHeight) / 2;
            int height = grid.stripHeight / 2;
            int selected = 0, other = 0;
            for (int row = y + height / 4; row < y + 3 * height / 4; row++) {
                for (int x = 0; x < w / 2; x++) {
                    int pixel = rendered.getPixel(x, row);
                    if (Color.green(pixel) - Color.red(pixel) > 60) selected++;
                    if (Color.red(rendered.getPixel(x + w / 2, row)) > 150) other++;
                }
            }
            assertTrue(position + " selected name: " + selected, selected > 5);
            assertTrue(position + " " + name + ": " + other, other > 5);
        }
    }

    private Preference materialRow(LayoutSettings page, String prefix) throws Exception {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
        Preference initial = page.findPreference(prefix + "_themed_icons");
        assertNotNull(initial);
        Preference system = page.findPreference(prefix + "_icon_pack:");
        Preference marshmallow = page.findPreference(prefix + "_icon_pack:builtin:marshmallow");
        assertNotNull(system);
        assertNotNull(marshmallow);
        while (!initial.isEnabled() && System.nanoTime() < deadline) {
            Thread.sleep(10);
            idle();
        }
        Preference material = page.findPreference(prefix + "_themed_icons");
        assertSame(initial, material);
        assertTrue(material.isEnabled());
        assertSame(system, page.findPreference(prefix + "_icon_pack:"));
        assertSame(marshmallow, page.findPreference(prefix + "_icon_pack:builtin:marshmallow"));
        androidx.preference.PreferenceGroup group = material.getParent();
        // The four choices, and what is done for the apps a pack does not have (MissingIconsSettingsViewTest)
        assertEquals(6, group.getPreferenceCount());
        assertEquals(activity.getString(R.string.system_icons), group.getPreference(0).getTitle());
        assertEquals("Marshmallow", group.getPreference(1).getTitle());
        assertSame(material, group.getPreference(2));
        assertEquals(prefix + "_themed_icons:without_pack", group.getPreference(3).getKey());
        assertEquals(prefix + "_icon_missing", group.getPreference(4).getKey());
        assertEquals(prefix + "_icon_missing_own_colors", group.getPreference(5).getKey());
        return material;
    }

    private void assertMarketOpened() {
        android.content.Intent started = shadowOf(activity).getNextStartedActivity();
        assertNotNull(started);
        assertTrue(com.android.launcher66.IconThemes.market().filterEquals(started));
    }

    @Test public void noInstalledPacksOpensTheStoreDirectly() throws Exception {
        Preference material = materialRow(open("home_icons"), "home");
        material.performClick();
        assertMarketOpened();
        assertFalse(prefs.contains("home_icon_pack"));
    }

    @org.robolectric.annotation.Implements(value = IconVariant.class, isInAndroidSdk = false)
    public static class PackPictures {
        @org.robolectric.annotation.Implementation
        public static java.util.Map<IconVariant, java.util.List<android.graphics.drawable.Drawable>>
        previews(android.content.Context c, String pkg) {
            org.robolectric.util.ReflectionHelpers.callStaticMethod(android.os.StrictMode.class, "noteDiskRead");
            var result = new java.util.EnumMap<IconVariant, java.util.List<android.graphics.drawable.Drawable>>(IconVariant.class);
            for (IconVariant style : new IconVariant[]{IconVariant.STANDARD, IconVariant.DARK, IconVariant.MATERIAL}) {
                var pictures = new java.util.ArrayList<android.graphics.drawable.Drawable>();
                for (int id : new int[]{R.drawable.mm_mail, R.drawable.mm_camera, R.drawable.mm_clock}) {
                    var icon = c.getDrawable(id).mutate();
                    if (pkg.equals("example.colors") && style == IconVariant.STANDARD) {
                        icon = new android.graphics.drawable.AdaptiveIconDrawable(
                                new android.graphics.drawable.ColorDrawable(Color.WHITE),
                                new android.graphics.drawable.InsetDrawable(
                                        new android.graphics.drawable.ColorDrawable(Color.BLACK), .3f));
                    }
                    if (style == IconVariant.MATERIAL) icon.setColorFilter(new android.graphics.ColorMatrixColorFilter(
                            new android.graphics.ColorMatrix()));
                    pictures.add(icon);
                }
                result.put(style, pictures);
            }
            return result;
        }
    }

    private void addPack(android.content.Intent intent, String id, String label) {
        android.content.pm.ResolveInfo pack = new android.content.pm.ResolveInfo();
        pack.activityInfo = new android.content.pm.ActivityInfo();
        pack.activityInfo.packageName = id;
        pack.activityInfo.name = id + ".Picker";
        pack.nonLocalizedLabel = label;
        shadowOf(activity.getPackageManager()).addResolveInfoForIntent(intent, pack);
    }

    private static void assertMaterialPreview(View row) {
        LinearLayout samples = row.findViewById(R.id.icon_pack_samples);
        assertEquals(3, samples.getChildCount());
        for (int i = 0; i < samples.getChildCount(); i++) {
            android.widget.ImageView icon = (android.widget.ImageView) samples.getChildAt(i);
            assertTrue("Pack sample " + i + " should already use Material You",
                    icon.getDrawable().getColorFilter() instanceof android.graphics.ColorMatrixColorFilter);
            if (i > 0) assertTrue(((LinearLayout.LayoutParams) icon.getLayoutParams()).getMarginStart() > 0);
        }
    }

    private android.app.Dialog openColors(Preference material) {
        material.performClick();
        android.widget.ListView list = ((AlertDialog) ShadowDialog.getLatestDialog()).getListView();
        int index = list.getCount() - 1;
        assertEquals(activity.getString(R.string.icon_style_custom_colors), list.getItemAtPosition(index));
        list.performItemClick(list.getAdapter().getView(index, null, list), index, index);
        idle();
        return ShadowDialog.getLatestDialog();
    }

    private void chooseLayer(android.app.Dialog dialog, int label) {
        java.util.ArrayList<View> buttons = new java.util.ArrayList<>();
        dialog.getWindow().getDecorView().findViewsWithText(buttons, activity.getString(label), View.FIND_VIEWS_WITH_TEXT);
        assertEquals(1, buttons.size());
        buttons.get(0).performClick();
    }

    private static Bitmap palettePreview(android.app.Dialog dialog) {
        shadowOf(Looper.getMainLooper()).idleFor(40, java.util.concurrent.TimeUnit.MILLISECONDS);
        LinearLayout row = dialog.findViewById(R.id.icon_pack_samples);
        assertEquals(3, row.getChildCount());
        View icon = row.getChildAt(0);
        assertTrue(icon.getWidth() > 0 && icon.getHeight() > 0);
        Bitmap result = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        canvas.scale(64f / icon.getWidth(), 64f / icon.getHeight());
        icon.draw(canvas);
        return result;
    }

    @Test @Config(shadows = {LauncherStrictMode.Screens.class, PackPictures.class})
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void paletteSlidersAndHexPreviewTheDraftUntilConfirmed() throws Exception {
        android.content.Intent intent = new android.content.Intent("app.lawnchair.icons.THEMED_ICON");
        String pack = "example.colors";
        addPack(intent, pack, "Examples");
        try {
            Preference material = materialRow(open("home_icons"), "home");
            IconColors drawer = new IconColors(Color.YELLOW, Color.BLUE);
            IconTarget.DRAWER.selectColors(prefs, pack, drawer);
            android.app.Dialog dialog = openColors(material);
            android.widget.EditText hex = dialog.findViewById(R.id.hexCode);
            hex.setText("AAB");
            assertFalse(dialog.findViewById(R.id.okColorButton).isEnabled());
            hex.setText("BB3344");
            chooseLayer(dialog, R.string.popup_background);
            hex.setText("123456");
            assertTrue(dialog.findViewById(R.id.okColorButton).isEnabled());
            Bitmap painted = palettePreview(dialog);
            assertEquals(0xffbb3344, painted.getPixel(32, 32));
            assertEquals(0xff123456, painted.getPixel(9, 32));
            RuntimeEnvironment.setQualifiers("w800dp-h380dp-land-mdpi");
            controller.recreate();
            activity = controller.get();
            idle();
            LayoutSettings restored = (LayoutSettings) activity.getSupportFragmentManager()
                    .findFragmentById(android.R.id.content);
            material = materialRow(restored, "home");
            dialog = ShadowDialog.getLatestDialog();
            assertTrue(dialog.isShowing());
            assertEquals(0xffbb3344, palettePreview(dialog).getPixel(32, 32));
            android.widget.SeekBar red = dialog.findViewById(R.id.redSeekBar);
            red.setProgress(0x66);
            assertEquals(0xff663456, palettePreview(dialog).getPixel(9, 32));
            chooseLayer(dialog, R.string.icon_foreground_color);
            red.setProgress(0x77);
            assertEquals(0xff773344, palettePreview(dialog).getPixel(32, 32));
            assertFalse(prefs.contains(IconTarget.HOME.packKey));
            dialog.findViewById(R.id.okColorButton).performClick();
            idle();
            IconColors saved = new IconColors(0xff773344, 0xff663456);
            assertEquals(IconVariant.CUSTOM, IconTarget.HOME.variant(prefs));
            assertEquals(saved, IconTarget.HOME.colors(activity, prefs, pack));
            assertEquals(drawer, IconTarget.DRAWER.colors(activity, prefs, pack));
            dialog = openColors(material);
            assertEquals(saved.ink(), palettePreview(dialog).getPixel(32, 32));
            dialog.findViewById(R.id.defaultColorButton).performClick();
            assertEquals(IconColors.defaults(activity).ink(), palettePreview(dialog).getPixel(32, 32));
            dialog.cancel();
            idle();
            assertEquals(saved, IconTarget.HOME.colors(activity, prefs, pack));
        } finally {
            shadowOf(activity.getPackageManager()).removeResolveInfosForIntent(intent, pack);
        }
    }

    @Test @Config(shadows = {LauncherStrictMode.Screens.class, PackPictures.class})
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void drawerPickerRecolorsTheSameShapedSamplesWithoutChangingHome() throws Exception {
        android.content.Intent intent = new android.content.Intent("app.lawnchair.icons.THEMED_ICON");
        String pack = "example.colors";
        addPack(intent, pack, "Examples");
        try {
            IconColors home = new IconColors(Color.GREEN, Color.BLUE);
            IconTarget.HOME.selectColors(prefs, pack, home);
            prefs.edit().putString(IconTarget.DRAWER.shapeKey, "Round").apply();
            android.app.Dialog dialog = openColors(materialRow(open("drawer_icons"), "drawer"));
            LinearLayout samples = dialog.findViewById(R.id.icon_pack_samples);
            android.widget.ImageView first = (android.widget.ImageView) samples.getChildAt(0);
            var picture = first.getDrawable();
            android.widget.EditText hex = dialog.findViewById(R.id.hexCode);
            hex.setText("FF4488");
            assertEquals(0xffff4488, palettePreview(dialog).getPixel(32, 32));
            chooseLayer(dialog, R.string.popup_background);
            hex.setText("142738");
            Bitmap result = palettePreview(dialog);
            assertEquals(0xff142738, result.getPixel(9, 32));
            assertEquals(0, Color.alpha(result.getPixel(10, 10)));
            assertSame(picture, first.getDrawable());
            dialog.findViewById(R.id.okColorButton).performClick();
            idle();
            assertEquals(IconVariant.CUSTOM, IconTarget.DRAWER.variant(prefs));
            assertEquals(new IconColors(0xffff4488, 0xff142738), IconTarget.DRAWER.colors(activity, prefs, pack));
            assertEquals(home, IconTarget.HOME.colors(activity, prefs, pack));
        } finally {
            shadowOf(activity.getPackageManager()).removeResolveInfosForIntent(intent, pack);
        }
    }

    @Test @Config(shadows = {LauncherStrictMode.Screens.class, PackPictures.class})
    public void materialPickerUsesAnInstalledPackOnlyForTheOpenPage() throws Exception {
        android.content.Intent intent = new android.content.Intent("app.lawnchair.icons.THEMED_ICON");
        addPack(intent, "example.arc", "Arcticons Material You");
        addPack(intent, "example.lawn", "Lawnicons");
        try {
            LayoutSettings page = open("drawer_icons");
            Preference material = materialRow(page, "drawer");
            assertNull(page.findPreference("drawer_icon_pack:example.arc"));
            assertNull(page.findPreference("drawer_icon_pack:example.lawn"));
            material.performClick();
            AlertDialog picker = (AlertDialog) ShadowDialog.getLatestDialog();
            android.widget.ListView choices = picker.getListView();
            assertEquals(8, choices.getCount());
            assertEquals("Arcticons Material You", choices.getItemAtPosition(0));
            assertEquals("Lawnicons", choices.getItemAtPosition(4));
            assertEquals(activity.getString(R.string.status_bar_standard), choices.getItemAtPosition(1));
            assertEquals(activity.getString(R.string.status_bar_dark), choices.getItemAtPosition(2));
            assertFalse(choices.getAdapter().isEnabled(0));
            assertTrue(choices.getAdapter().isEnabled(1));
            assertTrue(choices.getPaddingBottom() >= Math.round(20 * choices.getResources().getDisplayMetrics().density));
            View row = choices.getAdapter().getView(0, null, choices);
            assertEquals("Arcticons Material You", ((android.widget.TextView) row.findViewById(android.R.id.title)).getText());
            assertEquals(View.GONE, row.findViewById(R.id.choice_check).getVisibility());
            assertEquals(View.GONE, row.findViewById(R.id.icon_pack_samples).getVisibility());
            int headerStart = row.getPaddingStart();
            row = choices.getAdapter().getView(3, row, choices);
            assertTrue(row.getPaddingStart() > headerStart);
            assertEquals(View.VISIBLE, row.findViewById(R.id.choice_check).getVisibility());
            assertMaterialPreview(row);
            assertMaterialPreview(choices.getAdapter().getView(7, null, choices));
            float density = row.getResources().getDisplayMetrics().density;
            row.measure(View.MeasureSpec.makeMeasureSpec(Math.round(280 * density), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            assertTrue(row.findViewById(android.R.id.title).getMeasuredWidth() >= Math.round(80 * density));
            assertFalse(((CheckBox) row.findViewById(R.id.choice_check)).isChecked());
            choices.performItemClick(row, 3, 3);
            idle();
            assertFalse(picker.isShowing());
            assertEquals("example.arc", prefs.getString("drawer_icon_pack", ""));
            assertTrue(prefs.getBoolean("drawer_themed_icons", false));
            assertFalse(prefs.contains("home_icon_pack"));
            assertFalse(prefs.contains("home_themed_icons"));
            material.performClick();
            picker = (AlertDialog) ShadowDialog.getLatestDialog();
            choices = picker.getListView();
            row = choices.getAdapter().getView(3, null, choices);
            assertMaterialPreview(row);
            assertTrue(((CheckBox) row.findViewById(R.id.choice_check)).isChecked());
            assertTrue(row.createAccessibilityNodeInfo().isChecked());
            row = choices.getAdapter().getView(2, row, choices);
            assertFalse(((CheckBox) row.findViewById(R.id.choice_check)).isChecked());
            assertFalse(row.createAccessibilityNodeInfo().isChecked());
            choices.performItemClick(row, 2, 2);
            idle();
            assertEquals("DARK", prefs.getString("drawer_icon_variant", ""));
            assertFalse(prefs.getBoolean("drawer_themed_icons", true));
            assertFalse(prefs.contains("home_icon_variant"));
            material.performClick();
            picker = (AlertDialog) ShadowDialog.getLatestDialog();
            choices = picker.getListView();
            row = choices.getAdapter().getView(2, null, choices);
            assertTrue(((CheckBox) row.findViewById(R.id.choice_check)).isChecked());
            row = choices.getAdapter().getView(4, row, choices);
            assertEquals(View.GONE, row.findViewById(R.id.choice_check).getVisibility());
            assertFalse(row.createAccessibilityNodeInfo().isCheckable());
            picker.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
            idle();
            assertMarketOpened();
            page.findPreference("drawer_icon_pack:builtin:marshmallow").performClick();
            assertFalse(prefs.getBoolean("drawer_themed_icons", true));
            assertEquals("builtin:marshmallow", prefs.getString("drawer_icon_pack", ""));
            assertFalse(prefs.contains("drawer_icon_variant"));
        } finally {
            shadowOf(activity.getPackageManager()).removeResolveInfosForIntent(intent, "example.arc");
            shadowOf(activity.getPackageManager()).removeResolveInfosForIntent(intent, "example.lawn");
        }
    }

    @Test public void drawerIconsHaveOnlyTheirOwnTextAndShapeControls() {
        LayoutSettings page = open("drawer_icons");
        assertNotNull(page.findPreference(Keys.ALL_APPS_TEXT_SIZE));
        assertNotNull(page.findPreference(Keys.ALL_APPS_TEXT_COLOR));
        assertNull(page.findPreference(Keys.WORKSPACE_TEXT_SIZE));
        assertNull(page.findPreference(Keys.WORKSPACE_TEXT_COLOR));
        assertNull(page.findPreference(Keys.ICON_SHAPE_HORIZONTAL_BAR));
        assertNull(page.findPreference(Keys.ICON_SHAPE_VERTICAL_BAR));
        assertSame(page.findPreference(IconLabels.DRAWER).getParent(), page.findPreference(Keys.ALL_APPS_TEXT_COLOR).getParent());
        LinearLayout grid = (LinearLayout) bind(page, ShapeChoices.class);
        ((LinearLayout) grid.getChildAt(0)).getChildAt(1).performClick();
        assertEquals("Round", prefs.getString("drawer_icon_shape", ""));
        assertFalse(prefs.contains("home_icon_shape"));
    }

    @Test public void homeIconsHaveBothBarSwitchesAndOnlyHomeText() {
        LayoutSettings page = open("home_icons");
        assertNotNull(page.findPreference(Keys.WORKSPACE_TEXT_SIZE));
        assertNotNull(page.findPreference(Keys.WORKSPACE_TEXT_COLOR));
        assertNull(page.findPreference(Keys.ALL_APPS_TEXT_SIZE));
        assertNull(page.findPreference(Keys.ALL_APPS_TEXT_COLOR));
        assertNotNull(page.findPreference(Keys.ICON_SHAPE_HORIZONTAL_BAR));
        assertNotNull(page.findPreference(Keys.ICON_SHAPE_VERTICAL_BAR));
        assertSame(page.findPreference(IconLabels.HOME).getParent(), page.findPreference(Keys.WORKSPACE_TEXT_SIZE).getParent());
    }

    @Test public void theTextSizeOfTheHomeScreenIsASliderFromItsStandard() {
        checkTextSizeSlider(false);
    }

    @Test public void theTextSizeOfTheDrawerIsASliderFromItsOwnStandard() {
        checkTextSizeSlider(true);
    }

    private void checkTextSizeSlider(boolean drawer) {
        String key = drawer ? Keys.ALL_APPS_TEXT_SIZE : Keys.WORKSPACE_TEXT_SIZE;
        String percentKey = drawer ? IconTextSize.DRAWER_PERCENT : IconTextSize.HOME_PERCENT;
        Point screen = HomeWallpaperSource.screenSize(activity);
        int side = Launcher.orientationDimension > 0 ? Launcher.orientationDimension : Math.max(screen.x, screen.y);
        int standard = IconTextSize.standardPx(drawer, side);
        prefs.edit().putString(key, Integer.toString(standard)).apply();
        LayoutSettings page = open(drawer ? "drawer_icons" : "home_icons");
        assertEquals(activity.getString(R.string.icon_text_size), page.findPreference(key).getTitle().toString());
        View row = bind(page, IconTextSizePreference.class);
        android.widget.SeekBar slider = row.findViewById(R.id.seekbar);
        android.widget.TextView value = row.findViewById(R.id.seekbar_value);
        assertEquals("100%", value.getText().toString());
        Helpers helpers = new Helpers();
        for (int percent : new int[]{70, 150, 100}) {
            shadowOf(slider).getOnSeekBarChangeListener()
                    .onProgressChanged(slider, PopupMenuSize.progress(percent), true);
            idle();
            assertEquals(percent + "%", value.getText().toString());
            assertEquals(percent, prefs.getInt(percentKey, 0));
            // What the launcher reads stays a whole number of pixels as text
            assertEquals(Integer.toString(IconTextSize.px(standard, percent)), prefs.getString(key, ""));
            assertEquals("the standard follows the screen again", percent != 100,
                    drawer ? helpers.allAppsTextSizeBoolean() : helpers.workspaceTextSizeBoolean());
        }
    }

    @Test public void withoutLabelsOnHomeTheirSizeAndColourAreLocked() {
        checkLabelSwitch(false);
    }

    @Test public void withoutLabelsInTheDrawerTheirSizeAndColourAreLocked() {
        checkLabelSwitch(true);
    }

    private void checkLabelSwitch(boolean drawer) {
        LayoutSettings page = open(drawer ? "drawer_icons" : "home_icons");
        androidx.preference.SwitchPreferenceCompat label = page.findPreference(
                drawer ? IconLabels.DRAWER : IconLabels.HOME);
        Preference size = page.findPreference(drawer ? Keys.ALL_APPS_TEXT_SIZE : Keys.WORKSPACE_TEXT_SIZE);
        Preference color = page.findPreference(drawer ? Keys.ALL_APPS_TEXT_COLOR : Keys.WORKSPACE_TEXT_COLOR);
        assertTrue(label.isChecked());
        // A category as the others of the page, without a line above it (the owner, 2026-12-23)
        assertEquals("Label", label.getParent().getTitle().toString());
        assertEquals("Display label", label.getTitle().toString());
        androidx.preference.PreferenceGroup screen = page.getPreferenceScreen();
        for (int i = 0; i < screen.getPreferenceCount(); i++) {
            assertNotEquals(R.layout.preference_separator_within, screen.getPreference(i).getLayoutResource());
        }
        assertSame(label, label.getParent().getPreference(0));
        assertEquals(label.getOrder() + 1, size.getOrder());
        assertEquals(label.getOrder() + 2, color.getOrder());
        assertTrue(size.isEnabled() && color.isEnabled());
        label.performClick();
        idle();
        assertFalse(prefs.getBoolean(label.getKey(), true));
        assertFalse(size.isEnabled() || color.isEnabled());
        View row = bind(page, IconTextSizePreference.class);
        assertFalse(row.findViewById(R.id.seekbar).isEnabled());
        assertFalse("the other place keeps its names", prefs.contains(drawer ? IconLabels.HOME : IconLabels.DRAWER));
        label.performClick();
        idle();
        assertTrue(size.isEnabled() && color.isEnabled());
    }

    @Test public void restoreDefaultsOfTheHomeIconsLeavesTheDrawersAlone() {
        checkRestoredIcons(IconTarget.HOME);
    }

    @Test public void restoreDefaultsOfTheDrawerIconsLeavesThoseOfHomeAlone() {
        checkRestoredIcons(IconTarget.DRAWER);
    }

    private void checkRestoredIcons(IconTarget target) {
        boolean drawer = target == IconTarget.DRAWER;
        IconTarget other = drawer ? IconTarget.HOME : IconTarget.DRAWER;
        // The settings both places once shared: they would show through where only this place's value is removed
        prefs.edit().putString("icon_shape", "Square").putString("icon_pack", "old.pack").putBoolean("themed_icons", true)
                .putBoolean(Keys.ICON_RESHAPE_LEGACY, false).apply();
        for (IconTarget each : IconTarget.values()) {
            each.selectColors(prefs, "a.pack", new IconColors(Color.RED, Color.BLUE));
            prefs.edit().putString(each.shapeKey, "Flower").putBoolean(each.reshapeKey, false).apply();
        }
        prefs.edit().putBoolean(IconLabels.HOME, false).putBoolean(IconLabels.DRAWER, false)
                .putInt(Keys.WORKSPACE_TEXT_COLOR, Color.RED).putInt(Keys.ALL_APPS_TEXT_COLOR, Color.RED)
                .putBoolean(Keys.ICON_SHAPE_HORIZONTAL_BAR, true).putBoolean(Keys.ICON_SHAPE_VERTICAL_BAR, true)
                .putInt(IconTextSize.HOME_PERCENT, 150).putString(Keys.WORKSPACE_TEXT_SIZE, "77")
                .putInt(IconTextSize.DRAWER_PERCENT, 150).putString(Keys.ALL_APPS_TEXT_SIZE, "77").apply();
        String kept = other.signature(prefs);
        LayoutSettings page = open(drawer ? "drawer_icons" : "home_icons");
        View restore = page.requireView().findViewById(R.id.popup_restore);
        assertEquals(View.VISIBLE, restore.getVisibility());
        restore.performClick();
        AlertDialog question = (AlertDialog) ShadowDialog.getLatestDialog();
        assertEquals("asks first", "Flower", target.shape(prefs));
        question.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();

        assertEquals("", target.pack(prefs));
        assertFalse(target.themed(prefs));
        assertEquals(IconVariant.STANDARD, target.variant(prefs));
        assertEquals("Default", target.shape(prefs));
        assertTrue(target.reshape(prefs));
        assertEquals("the colours of a pack are forgotten", IconColors.defaults(activity),
                target.colors(activity, prefs, "a.pack"));
        assertTrue(prefs.getBoolean(drawer ? IconLabels.DRAWER : IconLabels.HOME, true));
        assertFalse(prefs.contains(drawer ? Keys.ALL_APPS_TEXT_COLOR : Keys.WORKSPACE_TEXT_COLOR));
        assertEquals(100, prefs.getInt(drawer ? IconTextSize.DRAWER_PERCENT : IconTextSize.HOME_PERCENT, 0));
        assertNotEquals("77", prefs.getString(drawer ? Keys.ALL_APPS_TEXT_SIZE : Keys.WORKSPACE_TEXT_SIZE, ""));
        assertTrue(page.findPreference(drawer ? Keys.ALL_APPS_TEXT_SIZE : Keys.WORKSPACE_TEXT_SIZE).isEnabled());
        assertTrue(page.findPreference(drawer ? Keys.ALL_APPS_TEXT_COLOR : Keys.WORKSPACE_TEXT_COLOR).isEnabled());
        assertEquals("the bars' switches are on the home page", drawer, prefs.getBoolean(Keys.ICON_SHAPE_HORIZONTAL_BAR, false));
        assertEquals(drawer, prefs.getBoolean(Keys.ICON_SHAPE_VERTICAL_BAR, false));

        assertEquals("the other place", kept, other.signature(prefs));
        assertFalse(prefs.getBoolean(drawer ? IconLabels.HOME : IconLabels.DRAWER, true));
        assertEquals("77", prefs.getString(drawer ? Keys.WORKSPACE_TEXT_SIZE : Keys.ALL_APPS_TEXT_SIZE, ""));
        assertTrue(prefs.contains(drawer ? Keys.WORKSPACE_TEXT_COLOR : Keys.ALL_APPS_TEXT_COLOR));
    }

    @Test public void theIconPositionIsUnderTheMarginsOfTheGridAndStoresOnlyAnArrow() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().remove(IconPlace.HOME).apply();
        LayoutSettings page = grid("home_grid");
        assertTrue(page.findPreference("home_icon_scale").getOrder()
                < page.findPreference(IconPlace.HOME).getParent().getOrder());
        Preference row = page.findPreference(IconPlace.HOME);
        assertNotNull(row);
        assertEquals(activity.getString(R.string.icon_place), row.getParent().getTitle());
        View bound = bind(page, IconPlacePreference.class);
        IconPlaceView view = bound.findViewById(R.id.icon_place);
        assertEquals("as the icons stand without a choice", IconPlace.TOP, view.place());
        assertFalse(prefs.contains(IconPlace.HOME));
        view.moveBy(0, 1);
        assertEquals(4, prefs.getInt(IconPlace.HOME, -1));
        prefs.edit().remove(IconPlace.HOME).apply();
        activity.getSupportFragmentManager().popBackStackImmediate();
        assertNull("moved to the grid (the owner, 2026-12-23)", open("home_icons").findPreference(IconPlace.HOME));
    }
    @Test public void theSuggestionOfTheDefaultLauncherIsUnderItsChoice() {
        LayoutSettings page = open("launcher_management");
        assertEquals("default_home_info", page.getPreferenceScreen().getPreference(0).getKey());
        assertEquals(Keys.HOME_APP_PROMPT, page.getPreferenceScreen().getPreference(1).getKey());
        assertTrue(((androidx.preference.SwitchPreferenceCompat) page.getPreferenceScreen().getPreference(1)).isChecked());
    }
    @Test public void homeGoesBackToTheLastScreenUnlessSwitchedOff() {
        androidx.preference.SwitchPreferenceCompat row =
                open("launcher_management").findPreference(Keys.SETTINGS_HOME_RETURN);
        assertTrue(row.isChecked());
        assertEquals("the twin of the drawer's switch", activity.getString(R.string.drawer_home_return), row.getTitle());
        assertEquals(activity.getString(R.string.settings_home_return_on), row.getSummaryOn());
        assertEquals(activity.getString(R.string.drawer_home_return_off), row.getSummaryOff());
    }
    @Test public void popupShowsSeparatorsImmediatelyAboveActionsAndBackgroundColor() {
        LayoutSettings page = open("popup_editor");
        PreferenceGroupAdapter rows = (PreferenceGroupAdapter) page.getListView().getAdapter();
        int actions = rows.getPreferenceAdapterPosition("popup_radius") + 2;
        assertEquals(R.layout.popup_action_header, rows.getItem(actions).getLayoutResource());
        int background = rows.getPreferenceAdapterPosition("popup_color");
        for (int position : new int[]{actions, background}) {
            assertTrue(position > 0);
            Preference separator = rows.getItem(position - 1);
            assertEquals(R.layout.preference_separator_within, separator.getLayoutResource());
            assertFalse(separator.isSelectable());
        }
    }

    @Test public void theSizeSliderAboveTheRadiusChangesThePreviewAtOnce() {
        LayoutSettings page = open("popup_editor");
        PreferenceGroupAdapter rows = (PreferenceGroupAdapter) page.getListView().getAdapter();
        int radius = rows.getPreferenceAdapterPosition("popup_radius");
        assertEquals(radius - 1, rows.getPreferenceAdapterPosition(PopupMenuSize.KEY));
        PopupPreviewView preview = page.getListView().findViewById(R.id.popup_preview);
        View row = bind(page, PopupSizePreference.class);
        android.widget.SeekBar slider = row.findViewById(R.id.seekbar);
        android.widget.TextView value = row.findViewById(R.id.seekbar_value);
        assertEquals("100%", value.getText().toString());
        assertEquals(activity.getString(R.string.popup_size), slider.getContentDescription());
        int height = preview.getMeasuredHeight();
        float width = 0f;
        for (int percent : new int[]{70, 100, 150}) {
            shadowOf(slider).getOnSeekBarChangeListener()
                    .onProgressChanged(slider, PopupMenuSize.progress(percent), true);
            idle();
            assertEquals(percent, prefs.getInt(PopupMenuSize.KEY, -1));
            assertEquals(percent + "%", value.getText().toString());
            preview.measure(View.MeasureSpec.makeMeasureSpec(preview.getWidth(), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            View menu = org.robolectric.util.ReflectionHelpers.getField(preview, "rows");
            assertTrue(menu.getWidth() > width);
            width = menu.getWidth();
            assertEquals("the sliders stay where they are", height, preview.getMeasuredHeight());
        }
    }

    @Test public void headersStayOnOneLineAboveTheCentersOfBothChecks() {
        LayoutSettings page = open("popup_editor");
        androidx.preference.PreferenceScreen settings = page.getPreferenceScreen();
        assertEquals("popup_color", settings.getPreference(settings.getPreferenceCount() - 2).getKey());
        assertEquals(PopupAppearance.TEXT_COLOR, settings.getPreference(settings.getPreferenceCount() - 1).getKey());
        LinearLayout row = (LinearLayout) bind(page, PopupChoices.class);
        LinearLayout header = (LinearLayout) activity.getLayoutInflater().inflate(
                R.layout.popup_action_header, page.getListView(), false);
        for (int width : new int[]{320, 800}) {
            for (View view : new View[]{row, header}) {
                view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                view.layout(0, 0, width, view.getMeasuredHeight());
            }
            for (int i = 0; i < 2; i++) {
                android.widget.TextView label = (android.widget.TextView) header.getChildAt(i + 1);
                View cell = row.getChildAt(i + 2);
                View check = cell.findViewById(R.id.popup_check);
                assertEquals(1, label.getLineCount());
                assertEquals(label.getLeft() + label.getWidth() / 2f,
                        cell.getLeft() + check.getLeft() + check.getWidth() / 2f, 1f);
            }
        }
    }

    /**
     * Away from FYT units the settings, the editors among them, run at a density that is the same share of the shorter
     * side on every screen: here the A55 and a 2000 x 1200 tablet. A FYT unit of that size keeps its own density, as
     * all its settings do (ScreenScale).
     */
    @Test public void theScaledDensityIsTheSameShareOfTheShortSideOnEveryScreen() {
        android.util.DisplayMetrics phone = new android.util.DisplayMetrics();
        android.util.DisplayMetrics radio = new android.util.DisplayMetrics();
        phone.widthPixels = 2340;
        phone.heightPixels = 1080;
        radio.widthPixels = 2000;
        radio.heightPixels = 1200;
        for (boolean portrait : new boolean[]{false, true}) {
            int phoneDpi = com.android.launcher66.ScreenScale.densityDpi(phone, portrait);
            int radioDpi = com.android.launcher66.ScreenScale.densityDpi(radio, portrait);
            assertEquals(phoneDpi * 1200f / 1080, radioDpi, 1f);
        }
    }

    @Test public void portraitShowsTwoRowsAndOpensExtraShapesInADialog() {
        LayoutSettings page = open("home_icons");
        LinearLayout grid = (LinearLayout) bind(page, ShapeChoices.class);
        assertEquals(2, grid.getChildCount());
        LinearLayout second = (LinearLayout) grid.getChildAt(1);
        second.getChildAt(2).performClick();
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(dialog.isShowing());
        java.util.ArrayList<View> labels = new java.util.ArrayList<>();
        dialog.getWindow().getDecorView().findViewsWithText(labels, activity.getString(R.string.shape_hexagon_flat),
                View.FIND_VIEWS_WITH_TEXT);
        assertEquals(1, labels.size());
        labels.clear();
        dialog.getWindow().getDecorView().findViewsWithText(labels, activity.getString(R.string.shape_hexagon_point),
                View.FIND_VIEWS_WITH_TEXT);
        assertEquals(1, labels.size());
        assertNotEquals(activity.getString(R.string.shape_hexagon_flat), activity.getString(R.string.shape_hexagon_point));
        assertSame(page, activity.getSupportFragmentManager().findFragmentById(android.R.id.content));
        dialog.dismiss();
    }

    @Test public void aShapesNameHasTheColourOfTheShapeAboveIt() {
        int accent = 0xff912375, grey = activity.getColor(R.color.gray_medium);
        prefs.edit().putInt(ThemeAccent.KEY, accent).putString(IconTarget.HOME.shapeKey, "Round").apply();
        LinearLayout grid = (LinearLayout) bind(open("home_icons"), ShapeChoices.class);
        assertNamesColoured(grid, accent, grey, 1);
        ((LinearLayout) grid.getChildAt(1)).getChildAt(2).performClick();
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        java.util.ArrayList<View> names = new java.util.ArrayList<>();
        dialog.getWindow().getDecorView().findViewsWithText(names, activity.getString(R.string.shape_octagon),
                View.FIND_VIEWS_WITH_TEXT);
        assertNamesColoured((LinearLayout) names.get(0).getParent().getParent().getParent(), accent, grey, 0);
        dialog.dismiss();
    }

    /** By day the theme's own text colours are for a light page; the settings are always dark. */
    @Test @Config(qualifiers = "w400dp-h800dp-port-notnight-mdpi")
    public void noTextOfTheEditorsIsBlackByDay() {
        for (String key : new String[]{"home_icons", "popup_editor"}) {
            LayoutSettings.open(parent, key);
            idle();
            LayoutSettings page = (LayoutSettings) activity.getSupportFragmentManager()
                    .findFragmentById(android.R.id.content);
            PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) page.getListView().getAdapter();
            int texts = 0;
            for (int i = 0; i < adapter.getItemCount(); i++) {
                if (adapter.getItem(i) instanceof LayoutPreview
                        || adapter.getItem(i).getLayoutResource() == R.layout.popup_preview) continue;
                PreferenceViewHolder holder = adapter.onCreateViewHolder(page.getListView(), adapter.getItemViewType(i));
                adapter.onBindViewHolder(holder, i);
                java.util.ArrayDeque<View> views = new java.util.ArrayDeque<>(java.util.List.of(holder.itemView));
                while (!views.isEmpty()) {
                    View view = views.pop();
                    if (view instanceof android.view.ViewGroup group) {
                        for (int c = 0; c < group.getChildCount(); c++) views.push(group.getChildAt(c));
                    } else if (view instanceof android.widget.TextView text && text.getText().length() > 0) {
                        texts++;
                        int color = text.getCurrentTextColor();
                        assertTrue(key + ": " + text.getText() + " " + Integer.toHexString(color),
                                androidx.core.graphics.ColorUtils.calculateLuminance(color | 0xff000000) > 0.15);
                    }
                }
            }
            assertTrue(key, texts > 8);
            activity.getSupportFragmentManager().popBackStackImmediate();
        }
    }

    private static void assertNamesColoured(LinearLayout grid, int accent, int grey, int chosen) {
        int selected = 0, all = 0;
        for (int r = 0; r < grid.getChildCount(); r++) {
            LinearLayout row = (LinearLayout) grid.getChildAt(r);
            for (int i = 0; i < row.getChildCount(); i++) {
                if (!(row.getChildAt(i) instanceof LinearLayout tile)) continue;
                all++;
                if (tile.isSelected()) selected++;
                assertEquals(tile.isSelected() ? accent : grey,
                        ((android.widget.TextView) tile.getChildAt(1)).getCurrentTextColor());
            }
        }
        assertTrue(all >= 6);
        assertEquals(chosen, selected);
    }

    @Test @Config(qualifiers = "w800dp-h400dp-land-mdpi")
    public void landscapeShowsAllBasicShapesInOneRow() {
        LinearLayout grid = (LinearLayout) bind(open("home_icons"), ShapeChoices.class);
        assertEquals(1, grid.getChildCount());
        assertEquals(6, ((LinearLayout) grid.getChildAt(0)).getChildCount());
    }

    @Test public void gridOnlyReservesEdgesForBarsOnEveryPage() {
        prefs.edit().putBoolean(Keys.VERTICAL_BAR, true).putBoolean(Keys.DISPLAY_HORIZONTAL_BAR, true)
                .putBoolean(Keys.HORIZONTAL_BAR_EVERY_PAGE, false)
                .putBoolean(Keys.VERTICAL_BAR_EVERY_PAGE, false).apply();
        android.graphics.Point screen = new android.graphics.Point(1080, 2340);
        GridPreviewGeometry regular = new GridPreviewGeometry(activity, prefs, screen, false, GridMargins.Sides.NONE, 100);
        assertArrayEquals(new int[4], regular.edges);
        prefs.edit().putBoolean(Keys.HORIZONTAL_BAR_EVERY_PAGE, true).putBoolean(Keys.VERTICAL_BAR_EVERY_PAGE, true)
                .putBoolean(Keys.HORIZONTAL_BAR_TOP, true).putBoolean(Keys.VERTICAL_BAR_RIGHT, true)
                .putBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false).apply();
        GridPreviewGeometry fixed = new GridPreviewGeometry(activity, prefs, screen, false,
                new GridMargins.Sides(5, 5, 5, 5, false, false), 100);
        assertTrue(fixed.bars[1] > 0 && fixed.bars[2] > 0);
        assertEquals(fixed.bars[1], fixed.edges[1]);
        assertEquals(fixed.bars[2], fixed.edges[2]);
        assertTrue(fixed.edges[0] > 0 && fixed.edges[3] > 0);
    }

    @Test public void splitMarginsBeginWithTheAxesAndBothSetsAreKept() {
        for (GridMargins.Keys keys : new GridMargins.Keys[]{GridMargins.HOME, GridMargins.DRAWER}) {
            boolean home = keys == GridMargins.HOME;
            prefs.edit().putInt(keys.x(), 4).putInt(keys.y(), 2).apply();
            LayoutSettings page = grid(home ? "home_grid" : "drawer_grid");
            String[] axes = {keys.x(), keys.y()};
            String[] edges = {keys.left(), keys.right(), keys.top(), keys.bottom()};
            for (String key : axes) assertTrue(page.findPreference(key).isVisible());
            for (String key : edges) assertFalse(page.findPreference(key).isVisible());
            page.findPreference(keys.split()).performClick();
            for (String key : axes) assertFalse(page.findPreference(key).isVisible());
            for (String key : edges) assertTrue(page.findPreference(key).isVisible());
            assertEquals(new GridMargins.Sides(4, 2, 4, 2, false, false), GridMargins.sides(prefs, keys));
            prefs.edit().putInt(keys.left(), 7).apply();
            page.findPreference(keys.split()).performClick();
            assertEquals(new GridMargins.Sides(4, 2, 4, 2, false, false), GridMargins.sides(prefs, keys));
            page.findPreference(keys.split()).performClick();
            assertEquals("not seeded again", new GridMargins.Sides(7, 2, 4, 2, false, false), GridMargins.sides(prefs, keys));
            prefs.edit().remove(keys.split()).apply();
            back();
        }
    }

    @Test public void eachBarReplacesTheMarginsOfHomeUntilSwitchedOff() {
        LayoutSettings page = grid("home_grid");
        androidx.preference.SwitchPreferenceCompat vertical = page.findPreference("home_margin_bars");
        androidx.preference.SwitchPreferenceCompat horizontal = page.findPreference("home_margin_horizontal_bar");
        for (var bar : java.util.List.of(vertical, horizontal)) {
            assertTrue(bar.isChecked());
            assertEquals(activity.getString(R.string.grid_margin_hint), bar.getSummaryOn());
            assertEquals(activity.getString(R.string.grid_margin_bars_off), bar.getSummaryOff());
        }
        String[] rows = {"home_margin_x", "home_margin_right", "home_margin_bars", "home_margin_y",
                "home_margin_bottom", "home_margin_horizontal_bar", "home_icon_scale"};
        for (int i = 1; i < rows.length; i++) {
            assertTrue(rows[i], page.findPreference(rows[i]).getOrder() > page.findPreference(rows[i - 1]).getOrder());
        }
        prefs.edit().putInt("home_margin_x", 3).apply();
        vertical.performClick();
        assertEquals(new GridMargins.Sides(3, 0, 3, 0, true, false), GridMargins.sides(prefs, GridMargins.HOME));
        horizontal.performClick();
        assertEquals(new GridMargins.Sides(3, 0, 3, 0, true, true), GridMargins.sides(prefs, GridMargins.HOME));
        back();
        page = grid("drawer_grid");
        assertNull("no bar lies beside the drawer's grid", page.findPreference("drawer_margin_vertical_bar"));
        assertNull(page.findPreference("drawer_margin_horizontal_bar"));
    }

    @Test public void sizeHintTracksTheLimitWithoutNeedingThePreviewOnScreen() {
        prefs.edit().putInt("home_icon_scale", 120).apply();
        Preference caption = new Preference(activity);
        Preference note = new Preference(activity);
        GridValueRow row = new GridValueRow(activity, "home_icon_scale", R.string.scale_icons,
                70, 150, 100, (key, value) -> {}, caption, note);
        row.limit(120);
        assertFalse(note.isVisible());
        row.limit(119);
        assertTrue(note.isVisible());
        row.limit(130);
        assertFalse(note.isVisible());
        assertEquals(120, prefs.getInt("home_icon_scale", 0));
    }

    @Test public void bindingGridSlidersDoesNotNotifyTheRecyclerDuringLayout() {
        for (String page : new String[]{"home_grid", "drawer_grid"}) {
            LayoutSettings.open(parent, page);
            idle();
            LayoutSettings grid = (LayoutSettings) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
            PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) grid.getListView().getAdapter();
            androidx.recyclerview.widget.RecyclerView.AdapterDataObserver observer =
                    new androidx.recyclerview.widget.RecyclerView.AdapterDataObserver() {
                        @Override public void onItemRangeChanged(int start, int count, Object payload) {
                            fail("Binding a slider refreshed another row");
                        }
                    };
            adapter.registerAdapterDataObserver(observer);
            int sliders = 0;
            for (int i = 0; i < adapter.getItemCount(); i++) {
                if (!(adapter.getItem(i) instanceof GridValueRow)) continue;
                PreferenceViewHolder holder = adapter.onCreateViewHolder(grid.getListView(), adapter.getItemViewType(i));
                adapter.onBindViewHolder(holder, i);
                sliders++;
            }
            adapter.unregisterAdapterDataObserver(observer);
            assertEquals(3, sliders);
            activity.getOnBackPressedDispatcher().onBackPressed();
            idle();
        }
    }

    private LayoutSettings openLockMethods() {
        LayoutSettings.open(parent, "screen_lock_method");
        idle();
        return (LayoutSettings) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    @Test public void lockingIsAllowedOnlyAfterTheWarningAndItsMethodsAreGreyedWithout() {
        prefs.edit().putString(Keys.DOUBLE_TAP_ACTION, "none").apply();
        LayoutSettings methods = openLockMethods();
        androidx.preference.SwitchPreferenceCompat allow = methods.findPreference(Keys.DOUBLE_TAP_LOCK_ALLOWED);
        assertSame(allow.getParent(), methods.getPreferenceScreen().getPreference(0));
        assertEquals("Lock / Wake", allow.getParent().getTitle());
        assertSame(allow, allow.getParent().getPreference(0));
        assertFalse(allow.isChecked());
        Preference accessibility = methods.findPreference("lock_method_accessibility");
        // A category always reads as disabled itself; what matters is that it greys its rows
        assertTrue(accessibility.getParent() instanceof androidx.preference.PreferenceCategory);
        assertFalse(accessibility.isEnabled());

        // The warning first; cancelled, nothing changes
        allow.performClick();
        idle();
        AlertDialog warning = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(warning.isShowing());
        warning.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();
        idle();
        assertFalse(allow.isChecked());
        assertFalse(prefs.getBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, false));

        // Confirmed, locking is allowed and its methods can be chosen
        allow.performClick();
        idle();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(android.content.DialogInterface.BUTTON_POSITIVE)
                .performClick();
        idle();
        assertTrue(allow.isChecked());
        assertTrue(prefs.getBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, false));
        assertTrue(accessibility.isEnabled());
    }

    /** The row of a key as the list draws it. */
    private static View bindKey(LayoutSettings page, String key) {
        PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) page.getListView().getAdapter();
        for (int i = 0; i < adapter.getItemCount(); i++) {
            if (key.equals(adapter.getItem(i).getKey())) {
                PreferenceViewHolder holder = adapter.onCreateViewHolder(page.getListView(), adapter.getItemViewType(i));
                adapter.onBindViewHolder(holder, i);
                return holder.itemView;
            }
        }
        throw new AssertionError(key);
    }

    private static float firstChildAlpha(View row) {
        return ((android.view.ViewGroup) row).getChildAt(0).getAlpha();
    }

    @Test public void theLockMethodsAreDrawnDimmedWholeWhileLockingIsNotAllowed() {
        prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, false).putString(Keys.DOUBLE_TAP_ACTION, "none").apply();
        LayoutSettings methods = openLockMethods();
        assertTrue(methods.getListView().getAdapter() instanceof DimmingPreferenceAdapter);
        for (String key : new String[]{"lock_method_accessibility", "lock_method_admin"}) {
            if (methods.findPreference(key) == null) continue;
            assertEquals(key, SettingsRowDim.DIMMED, firstChildAlpha(bindKey(methods, key)), 0.001f);
        }
        assertEquals(1f, firstChildAlpha(bindKey(methods, Keys.DOUBLE_TAP_LOCK_ALLOWED)), 0.001f);

        prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true).apply();
        activity.getSupportFragmentManager().popBackStackImmediate();
        LayoutSettings allowed = openLockMethods();
        assertEquals(1f, firstChildAlpha(bindKey(allowed, "lock_method_accessibility")), 0.001f);
    }

    @Test public void systemBarsHasTwoCategoriesAndTheTimeOfTheShownBarUnderAHiddenOne() {
        prefs.edit().putBoolean("show_status_bar", true).remove(Keys.STATUS_BAR_HIDE_TIMEOUT).apply();
        LayoutSettings.open(parent, "system_bars");
        idle();
        LayoutSettings bars = (LayoutSettings) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        androidx.preference.PreferenceScreen screen = bars.getPreferenceScreen();
        assertEquals("the status bar's and the navigation bar's", 2, screen.getPreferenceCount());
        androidx.preference.PreferenceGroup status = (androidx.preference.PreferenceGroup) screen.getPreference(0);
        androidx.preference.PreferenceGroup navigation = (androidx.preference.PreferenceGroup) screen.getPreference(1);
        assertEquals("show_status_bar", status.getPreference(0).getKey());
        assertEquals(Keys.STATUS_BAR_HIDE_TIMEOUT, status.getPreference(1).getKey());
        androidx.preference.ListPreference background = (androidx.preference.ListPreference) status.getPreference(2);
        androidx.preference.ListPreference icons = (androidx.preference.ListPreference) status.getPreference(3);
        assertEquals(Keys.STATUS_BAR_BACKGROUND, background.getKey());
        assertEquals(Keys.STATUS_BAR_ICONS, icons.getKey());
        assertEquals(5, background.getEntries().length);
        assertEquals("Match theme (Standard)", background.getEntries()[2]);
        assertEquals("Match theme (Dark)", background.getEntries()[3]);
        assertEquals("Match theme (Light)", background.getEntries()[4]);
        assertEquals(3, icons.getEntries().length);
        background.setValue("theme");
        icons.setValue("dark");
        assertEquals("theme", prefs.getString(Keys.STATUS_BAR_BACKGROUND, ""));
        assertEquals("dark", prefs.getString(Keys.STATUS_BAR_ICONS, ""));
        assertEquals("transparent_navigation", navigation.getPreference(0).getKey());
        boolean contrast = activity.getWindow().isNavigationBarContrastEnforced();
        navigation.getPreference(0).performClick();
        idle();
        assertFalse(activity.getWindow().isNavigationBarContrastEnforced());
        assertEquals(android.graphics.Color.TRANSPARENT, activity.getWindow().getNavigationBarColor());
        navigation.getPreference(0).performClick();
        idle();
        assertEquals(contrast, activity.getWindow().isNavigationBarContrastEnforced());
        assertTrue(bars.getListView().getAdapter() instanceof DimmingPreferenceAdapter);

        androidx.preference.SwitchPreferenceCompat show = bars.findPreference("show_status_bar");
        AutoHideSeekBarPreference time = bars.findPreference(Keys.STATUS_BAR_HIDE_TIMEOUT);
        assertFalse("only under a hidden bar", time.isVisible());
        assertEquals("3 s unless moved", 3, time.getValue());
        assertTrue(String.valueOf(show.getSummaryOff()).contains("3"));

        show.performClick();
        idle();
        assertFalse(show.isChecked());
        assertTrue(time.isVisible());
        show.performClick();
        idle();
        assertFalse(time.isVisible());
    }

    @Test public void turningLockingOffMakesTheDoubleTapDoNothing() {
        prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true).putString(Keys.DOUBLE_TAP_ACTION, "lock").apply();
        LayoutSettings methods = openLockMethods();
        androidx.preference.SwitchPreferenceCompat allow = methods.findPreference(Keys.DOUBLE_TAP_LOCK_ALLOWED);
        assertTrue(allow.isChecked());
        allow.performClick();
        idle();
        assertFalse(allow.isChecked());
        assertFalse(prefs.getBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true));
        assertTrue(GestureSettings.chosen(prefs, GestureInput.DOUBLE_TAP).none());
        assertEquals("also once locking is allowed again", "action:none", prefs.getString(Keys.GESTURE_DOUBLE_TAP, null));
        assertFalse(methods.findPreference("lock_method_admin").isEnabled());
    }

    @Test public void theWakeRowSitsBetweenTheLockSwitchAndItsPermissions() {
        LayoutSettings methods = openLockMethods();
        Preference wake = methods.findPreference(Keys.DOUBLE_TAP_WAKE);
        assertTrue(wake instanceof DoubleTapWakePreference);
        assertSame(wake.getParent(), methods.getPreferenceScreen().getPreference(0));
        assertSame(wake, wake.getParent().getPreference(1));
        assertSame(methods.findPreference("lock_method_accessibility").getParent(),
                methods.getPreferenceScreen().getPreference(1));
        // The test framework's resources do not wake on a double tap: greyed with its note, and nothing is stored
        assertFalse(wake.isEnabled());
        assertFalse(((DoubleTapWakePreference) wake).isChecked());
        assertEquals(activity.getString(R.string.double_tap_wake_unsupported), wake.getSummary().toString());
        assertFalse(prefs.contains(Keys.DOUBLE_TAP_WAKE));
    }

    @Test public void theGrantPageCopiesTheAdbCommandAndSaysWhenItIsGranted() {
        LayoutSettings methods = openLockMethods();
        LayoutSettings.open(methods, "double_tap_wake_grant");
        idle();
        LayoutSettings grant = (LayoutSettings) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        assertEquals(activity.getString(R.string.double_tap_wake),
                ((android.widget.TextView) grant.requireView().findViewById(R.id.layout_settings_title)).getText());
        Preference status = grant.findPreference("wake_grant_status");
        assertEquals(activity.getString(R.string.double_tap_wake_not_granted), status.getTitle().toString());
        // No host is attached in a test
        assertFalse(grant.findPreference("wake_grant_shizuku").isEnabled());

        String command = "adb shell pm grant " + activity.getPackageName() + " android.permission.WRITE_SECURE_SETTINGS";
        Preference adb = grant.findPreference("wake_grant_adb");
        assertTrue(adb.getSummary().toString().startsWith(command + "\n"));
        adb.performClick();
        android.content.ClipboardManager clipboard = activity.getSystemService(android.content.ClipboardManager.class);
        assertEquals(command, clipboard.getPrimaryClip().getItemAt(0).getText().toString());

        // Granted from a computer: the page says so when it is shown again
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions("android.permission.WRITE_SECURE_SETTINGS");
        controller.pause().resume();
        idle();
        assertEquals(activity.getString(R.string.double_tap_wake_granted), status.getTitle().toString());
        assertFalse(grant.findPreference("wake_grant_root").isEnabled());
    }

    @Test public void decliningAccessibilityKeepsThePreviousLockMethod() {
        prefs.edit().putString("screen_lock_method", "admin").putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true).apply();
        LayoutSettings methods = openLockMethods();
        methods.findPreference("lock_method_accessibility").performClick();
        idle();
        SettingsFragmentFirst settings = (SettingsFragmentFirst) activity.getSupportFragmentManager()
                .findFragmentById(android.R.id.content);
        assertTrue(settings.findPreference(Keys.ACCESSIBILITY_SETTINGS).isVisible());
        activity.getOnBackPressedDispatcher().onBackPressed();
        idle();
        assertSame(methods, activity.getSupportFragmentManager().findFragmentById(android.R.id.content));
        assertEquals("admin", com.android.launcher66.DoubleTapActions.lockMethod(prefs));
    }

    @Test public void theTwoCheckboxesAreIndependentAndOnlyConfirmationResetsTheMenu() {
        prefs.edit().putInt(ThemeAccent.KEY, 0xff912375)
                .putInt("popup_radius", 29).putInt("popup_color", 0xffabcdef)
                .putInt(PopupMenuSize.KEY, 130)
                .putInt(PopupAppearance.TEXT_COLOR, 0xff121234)
                .putBoolean("popup_home_save", true).apply();
        LayoutSettings page = open("popup_editor");
        androidx.preference.PreferenceScreen settings = page.getPreferenceScreen();
        assertEquals("popup_color", settings.getPreference(settings.getPreferenceCount() - 2).getKey());
        assertEquals(PopupAppearance.TEXT_COLOR, settings.getPreference(settings.getPreferenceCount() - 1).getKey());
        LinearLayout row = (LinearLayout) bind(page, PopupChoices.class);
        assertEquals(LinearLayout.HORIZONTAL, row.getOrientation());
        CheckBox home = row.findViewById(R.id.popup_home_cell).findViewById(R.id.popup_check);
        CheckBox drawer = row.findViewById(R.id.popup_drawer_cell).findViewById(R.id.popup_check);
        assertFalse(home.isChecked());
        assertTrue(drawer.isChecked());
        home.performClick();
        assertTrue(drawer.isChecked());
        drawer.performClick();
        assertTrue(prefs.getBoolean("popup_home_uninstall", false));
        assertFalse(prefs.getBoolean("popup_drawer_uninstall", true));

        View reset = page.requireView().findViewById(R.id.popup_restore);
        assertEquals(0xff912375, ((android.widget.TextView) reset).getCurrentTextColor());
        LinearLayout screen = (LinearLayout) page.requireView();
        assertSame(reset, screen.getChildAt(screen.getChildCount() - 1));
        reset.performClick();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        idle();
        assertEquals(29, prefs.getInt("popup_radius", -1));
        assertEquals(130, prefs.getInt(PopupMenuSize.KEY, -1));
        assertTrue(prefs.getBoolean("popup_home_save", false));
        assertEquals(0xffabcdef, prefs.getInt("popup_color", 0));

        reset.performClick();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        for (PopupAction action : PopupAction.values()) {
            assertFalse(action.enabled(prefs, false));
            assertEquals(action == PopupAction.UNINSTALL, action.enabled(prefs, true));
        }
        assertFalse(prefs.contains("popup_color"));
        assertFalse(prefs.contains(PopupAppearance.TEXT_COLOR));
        assertFalse(prefs.contains("popup_radius"));
        assertFalse(prefs.contains(PopupMenuSize.KEY));
        assertTrue(prefs.getBoolean(Keys.USER_LAYOUT, false));
        SeekBarPreference radius = page.findPreference("popup_radius");
        assertEquals(PopupAppearance.defaultRadiusDp(activity.getApplicationContext()), radius.getValue());
    }
}
