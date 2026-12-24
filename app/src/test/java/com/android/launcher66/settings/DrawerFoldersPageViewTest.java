package com.android.launcher66.settings;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SwitchPreferenceCompat;

import com.android.launcher66.*;
import com.android.launcher66.R;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowDialog;

import java.util.ArrayList;
import java.util.List;

/** The page "Folders" of "App drawer", the twin of the home screen's one under the creator (the owner, 2026-12-24). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w400dp-h800dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DrawerFoldersPageViewTest {
    private static final String[] LOOK = {DrawerFolderLook.SHAPE, DrawerFolderLook.LAYOUT, DrawerFolderLook.LABEL,
            DrawerFolderLook.TEXT_SIZE, DrawerFolderLook.TEXT_PERCENT, DrawerFolderLook.TEXT_COLOR};
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private SharedPreferences prefs;
    private ActivityController<SettingsActivity> controller;
    private SettingsActivity activity;
    private DrawerFoldersFragment page;

    @Before public void openPage() {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).putString(Keys.ALL_APPS_TEXT_SIZE, "20").apply();
        DrawerFolders folders = new DrawerFolders();
        folders.add().rename("Travel");
        DrawerFolders.Entry off = folders.add();
        off.rename("Work");
        off.enabled = false;
        folders.order = DrawerFolders.Order.LAST;
        folders.save(prefs);
        open();
    }

    private void open() {
        controller = Robolectric.buildActivity(SettingsActivity.class, new Intent(RuntimeEnvironment.getApplication(),
                SettingsActivity.class).putExtra(DrawerFoldersFragment.OPEN_FOLDERS, true)).setup();
        shown();
    }

    private void shown() {
        activity = controller.get();
        idle();
        page = (DrawerFoldersFragment) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    @After public void closeSettings() {
        controller.pause().stop().destroy();
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private PreferenceGroupAdapter adapter() {
        return (PreferenceGroupAdapter) page.getListView().getAdapter();
    }

    private View bind(int position) {
        PreferenceViewHolder holder = adapter().onCreateViewHolder(page.getListView(), adapter().getItemViewType(position));
        adapter().onBindViewHolder(holder, position);
        return holder.itemView;
    }

    private View bind(String key) {
        return bind(adapter().getPreferenceAdapterPosition(key));
    }

    private static List<LinearLayout> tiles(View list) {
        List<LinearLayout> tiles = new ArrayList<>();
        for (int r = 0; r < ((LinearLayout) list).getChildCount(); r++) {
            LinearLayout row = (LinearLayout) ((LinearLayout) list).getChildAt(r);
            for (int i = 0; i < row.getChildCount(); i++) {
                if (row.getChildAt(i) instanceof LinearLayout tile) tiles.add(tile);
            }
        }
        return tiles;
    }

    private SwitchPreferenceCompat label() {
        return page.findPreference(DrawerFolderLook.LABEL);
    }

    private AlertDialog restore() {
        View restore = page.requireView().findViewById(R.id.popup_restore);
        assertEquals(View.VISIBLE, restore.getVisibility());
        restore.performClick();
        return (AlertDialog) ShadowDialog.getLatestDialog();
    }

    @Test public void theRowsBelowTheCreatorAreThoseOfTheHomeScreensFoldersWithTheOrder() {
        // The creator's title and two folders, then the preview; no "Miscellaneous"
        assertEquals("Folders creator", ((TextView) bind(0).findViewById(R.id.drawer_tabs_header_title)).getText().toString());
        assertTrue(bind(0).findViewById(R.id.drawer_tabs_add).isEnabled());
        assertTrue(page.getPreferenceScreen().getPreference(1) instanceof LayoutPreview);
        String[] rows = {"Choose background", "Follow drawer grid", "Folder order", "Folder shape", "Icon layout", "Label"};
        assertEquals(2 + rows.length, page.getPreferenceScreen().getPreferenceCount());
        for (int i = 0; i < rows.length; i++) {
            assertEquals(rows[i], page.getPreferenceScreen().getPreference(2 + i).getTitle().toString());
        }
        assertEquals("End of the list", page.getPreferenceScreen().getPreference(4).getSummary().toString());
        for (String key : LOOK) assertFalse("opening the page stores nothing: " + key, prefs.contains(key));
    }

    @Test public void aFolderThatIsOffIsDrawnSoAndItsButtonsWork() {
        View on = bind(1), off = bind(2);
        assertEquals("Travel", ((TextView) on.findViewById(R.id.tab_name)).getText().toString());
        assertEquals(1f, on.findViewById(R.id.tab_name).getAlpha(), 0);
        assertTrue(off.findViewById(R.id.tab_name).getAlpha() < 1f);
        assertTrue(off.findViewById(R.id.tab_edit).isEnabled());
        ((CheckBox) off.findViewById(R.id.folder_enabled)).performClick();
        assertEquals(1f, off.findViewById(R.id.tab_name).getAlpha(), 0);
        assertTrue(DrawerFolders.load(prefs, new DrawerTabs()).get(2).enabled);
    }

    @Test public void theChoicesAreTheDrawersAlone() {
        new Helpers().setBarSettingsChanged(false);
        List<LinearLayout> shapes = tiles(bind(DrawerFolderLook.SHAPE)), layouts = tiles(bind(DrawerFolderLook.LAYOUT));
        assertEquals(6, shapes.size());
        assertTrue(shapes.get(0).isSelected());
        assertEquals(7, layouts.size());
        for (int i = 0; i < layouts.size(); i++) {
            assertEquals("four icons in a grid, as always", i == 2, layouts.get(i).isSelected());
        }
        shapes.get(1).performClick();
        layouts.get(6).performClick();
        assertEquals("Round", DrawerFolderLook.of(prefs).shape);
        assertSame(FolderPreviewLayout.RADIAL_9, DrawerFolderLook.of(prefs).layout);
        assertTrue(tiles(bind(DrawerFolderLook.LAYOUT)).get(6).isSelected());
        ((SwitchPreferenceCompat) page.findPreference(Keys.DRAWER_FOLDER_GRID)).performClick();
        assertTrue(prefs.getBoolean(Keys.DRAWER_FOLDER_GRID, false));
        assertFalse(prefs.contains(Keys.FOLDER_FOLLOW_GRID));
        assertFalse(prefs.contains(FolderLook.SHAPE) || prefs.contains(FolderLook.LAYOUT));
        assertFalse("the home screen has nothing to build again", new Helpers().hasBarSettingsChanged());
    }

    @Test public void theLabelFollowsTheDrawersIconsUntilItIsSetForTheFolders() {
        assertTrue(label().isChecked());
        assertEquals(20, DrawerFolderLook.textNumberShown(prefs));
        closeSettings();
        prefs.edit().putBoolean(IconLabels.DRAWER, false).putString(Keys.ALL_APPS_TEXT_SIZE, "30").apply();
        open();
        assertFalse(label().isChecked());
        assertFalse(page.findPreference(DrawerFolderLook.TEXT_SIZE).isEnabled());
        assertFalse(page.findPreference(DrawerFolderLook.TEXT_COLOR).isEnabled());
        assertEquals(30, DrawerFolderLook.textNumberShown(prefs));
        label().performClick();
        assertTrue(prefs.getBoolean(DrawerFolderLook.LABEL, false));
        assertFalse("the icons keep theirs", prefs.getBoolean(IconLabels.DRAWER, true));
        assertTrue(page.findPreference(DrawerFolderLook.TEXT_SIZE).isEnabled());
        android.widget.SeekBar slider = bind(DrawerFolderLook.TEXT_SIZE).findViewById(R.id.seekbar);
        shadowOf(slider).getOnSeekBarChangeListener().onProgressChanged(slider, PopupMenuSize.progress(150), true);
        assertEquals(150, prefs.getInt(DrawerFolderLook.TEXT_PERCENT, 0));
        assertEquals("30", prefs.getString(Keys.ALL_APPS_TEXT_SIZE, ""));
        assertNotEquals(30, DrawerFolderLook.textNumberShown(prefs));
        assertFalse(new Helpers().allAppsTextSizeBoolean());
    }

    @Test public void restoreDefaultsLeavesTheCreatedFoldersAlone() {
        prefs.edit().putString(DrawerFolderLook.SHAPE, "Flower").putString(DrawerFolderLook.LAYOUT, "fan")
                .putBoolean(DrawerFolderLook.LABEL, false).putString(DrawerFolderLook.TEXT_SIZE, "44")
                .putInt(DrawerFolderLook.TEXT_PERCENT, 120).putInt(DrawerFolderLook.TEXT_COLOR, Color.RED)
                .putString(Keys.DRAWER_FOLDERS_BACKGROUND, "none").putInt("drawer_folders_custom_background_color", Color.RED)
                .putString(FolderLook.SHAPE, "Round").putString(Keys.FOLDERS_SELECTED_BACKGROUND, "none").apply();
        ((SwitchPreferenceCompat) page.findPreference(Keys.DRAWER_FOLDER_GRID)).setChecked(true);
        AlertDialog dialog = restore();
        String message = ((TextView) dialog.findViewById(android.R.id.message)).getText().toString();
        assertTrue(message, message.contains("Only the settings below the preview change"));
        assertTrue(message, message.contains("The folders you created stay as they are"));
        assertTrue("asks first", prefs.contains(DrawerFolderLook.SHAPE));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        for (String key : LOOK) assertFalse(key, prefs.contains(key));
        assertFalse(prefs.contains(Keys.DRAWER_FOLDERS_BACKGROUND));
        assertFalse(prefs.contains("drawer_folders_custom_background_color"));
        assertFalse(prefs.getBoolean(Keys.DRAWER_FOLDER_GRID, true));
        assertTrue(label().isChecked());
        assertTrue(tiles(bind(DrawerFolderLook.LAYOUT)).get(2).isSelected());
        DrawerFolders folders = DrawerFolders.load(prefs, new DrawerTabs());
        assertEquals(DrawerFolders.Order.ALPHABETICAL, folders.order);
        assertEquals("Alphabetically with apps", page.findPreference("drawer_folder_order").getSummary().toString());
        assertEquals("Travel", folders.get(1).name);
        assertTrue(folders.get(1).enabled);
        assertEquals("Work", folders.get(2).name);
        assertFalse(folders.get(2).enabled);
        assertEquals("the home screen's folders keep theirs", "Round", FolderLook.of(prefs).shape);
        assertTrue(prefs.contains(Keys.FOLDERS_SELECTED_BACKGROUND));
    }

    @Test public void cancelChangesNothing() {
        prefs.edit().putString(DrawerFolderLook.SHAPE, "Flower").apply();
        restore().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        idle();
        assertEquals("Flower", DrawerFolderLook.of(prefs).shape);
        assertEquals(DrawerFolders.Order.LAST, DrawerFolders.load(prefs, new DrawerTabs()).order);
    }

    @Test public void thePageComesBackAfterATurn() {
        page.findPreference("drawer_folder_order").performClick();
        assertTrue(ShadowDialog.getLatestDialog().isShowing());
        controller.recreate();
        shown();
        assertEquals("Follow drawer grid", page.findPreference(Keys.DRAWER_FOLDER_GRID).getTitle().toString());
        ((AlertDialog) ShadowDialog.getLatestDialog()).getListView().performItemClick(null, 1, 1);
        idle();
        assertEquals(DrawerFolders.Order.FIRST, DrawerFolders.load(prefs, new DrawerTabs()).order);
        Preference order = page.findPreference("drawer_folder_order");
        assertEquals("Beginning of the list", order.getSummary().toString());
    }

    /** The sample shows what the drawer's settings say, and not those of the home screen. */
    @Test public void thePreviewShowsTheDrawersFolder() {
        List<Drawable> icons = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            icons.add(new ColorDrawable(Color.HSVToColor(new float[] {i * 40, 1, 1})));
            names.add("App");
        }
        prefs.edit().putString(FolderLook.LAYOUT, "line").apply();
        assertEquals("the usual folder", 4, closedIcons(icons, names));
        for (FolderPreviewLayout layout : FolderPreviewLayout.values()) {
            for (String shape : new String[] {FolderLook.DEFAULT_SHAPE, "Round"}) {
                prefs.edit().putString(DrawerFolderLook.LAYOUT, layout.id).putString(DrawerFolderLook.SHAPE, shape).apply();
                assertEquals(layout + " in " + shape, layout.count, closedIcons(icons, names));
            }
        }
    }

    private int closedIcons(List<Drawable> icons, List<String> names) {
        Bitmap picture = Bitmap.createBitmap(380, 220, Bitmap.Config.ARGB_8888);
        new FolderSample(activity, prefs, true).draw(new Canvas(picture), 380, 220, icons, names);
        java.util.Set<Integer> colors = new java.util.HashSet<>();
        for (int x = 0; x < 380 * 0.36f; x++) {
            for (int y = 0; y < 220; y++) colors.add(picture.getPixel(x, y));
        }
        int shown = 0;
        for (int i = 0; i < 9; i++) if (colors.contains(Color.HSVToColor(new float[] {i * 40, 1, 1}))) shown++;
        return shown;
    }
}
