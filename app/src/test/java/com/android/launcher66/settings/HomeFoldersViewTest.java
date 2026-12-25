package com.android.launcher66.settings;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.view.View;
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

/** The page "Folders" of "Home screen layout" (the owner, 2026-12-23). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w400dp-h800dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HomeFoldersViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private SharedPreferences prefs;
    private ActivityController<SettingsActivity> controller;
    private SettingsActivity activity;
    private LayoutSettings page;

    @Before public void openPage() {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).putString(Keys.WORKSPACE_TEXT_SIZE, "20").apply();
        open();
    }

    private void open() {
        controller = Robolectric.buildActivity(SettingsActivity.class,
                LayoutSettings.homeFolderIntent(RuntimeEnvironment.getApplication())).setup();
        activity = controller.get();
        idle();
        page = (LayoutSettings) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    private void close() {
        controller.pause().stop().destroy();
    }

    @After public void closeSettings() {
        close();
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private View bind(String key) {
        PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) page.getListView().getAdapter();
        int position = adapter.getPreferenceAdapterPosition(key);
        PreferenceViewHolder holder = adapter.onCreateViewHolder(page.getListView(), adapter.getItemViewType(position));
        adapter.onBindViewHolder(holder, position);
        return holder.itemView;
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

    @Test public void theMovedRowsAreUnderThePreviewWithTheirNewNames() {
        assertTrue(page.getPreferenceScreen().getPreference(0) instanceof LayoutPreview);
        Preference background = page.findPreference(Keys.FOLDERS_BACKGROUND);
        SwitchPreferenceCompat follow = page.findPreference(Keys.FOLDER_FOLLOW_GRID);
        assertEquals("Choose background", background.getTitle().toString());
        assertEquals("Follow home screen grid", follow.getTitle().toString());
        assertEquals(1, background.getOrder());
        assertEquals(2, follow.getOrder());
        assertFalse(follow.isChecked());
        String[] sections = {"Folder shape", "Icon layout", "Label"};
        for (int i = 0; i < sections.length; i++) {
            assertEquals(sections[i], page.getPreferenceScreen().getPreference(3 + i).getTitle().toString());
        }
        for (String key : FolderLookKeys.ALL) assertFalse("opening the page stores nothing: " + key, prefs.contains(key));
    }

    /** The keys of the look; kept here so that a new one is added to the reset too. */
    private static final class FolderLookKeys {
        static final String[] ALL = {FolderLook.SHAPE, FolderLook.LAYOUT, FolderLook.LABEL, FolderLook.TEXT_SIZE,
                FolderLook.TEXT_PERCENT, FolderLook.TEXT_COLOR};
    }

    @Test public void theShapesAreThoseOfTheIconsAndStoredForTheFolders() {
        List<LinearLayout> tiles = tiles(bind(FolderLook.SHAPE));
        assertEquals(6, tiles.size());
        assertTrue("the usual one", tiles.get(0).isSelected());
        tiles.get(1).performClick();
        assertEquals("Round", FolderLook.of(prefs).shape);
        assertFalse(prefs.contains(IconTarget.HOME.shapeKey));
        assertTrue(new Helpers().hasBarSettingsChanged());
        assertTrue(tiles(bind(FolderLook.SHAPE)).get(1).isSelected());
    }

    @Test public void theLayoutsAreFourAndThreeWithTheUsualOneFirst() {
        LinearLayout list = (LinearLayout) bind(FolderLook.LAYOUT);
        assertEquals(2, list.getChildCount());
        List<LinearLayout> tiles = tiles(list);
        String[] names = {"Stack", "Line", "Grid", "Grid", "Fan", "Radial", "Radial"};
        assertEquals(names.length, tiles.size());
        int accent = ThemeAccent.color(activity);
        for (int i = 0; i < names.length; i++) {
            TextView name = (TextView) tiles.get(i).getChildAt(1);
            boolean stack = i == 0;
            assertEquals(names[i], name.getText().toString());
            assertEquals("what a folder is without a choice", stack, tiles.get(i).isSelected());
            assertEquals(stack ? accent : Color.WHITE, name.getCurrentTextColor());
            assertEquals(stack, tiles.get(i).getBackground() != null);
        }
        assertNotEquals("told apart by a screen reader", tiles.get(2).getContentDescription(), tiles.get(3).getContentDescription());
        tiles.get(6).performClick();
        assertSame(FolderPreviewLayout.RADIAL_9, FolderLook.of(prefs).layout);
        assertTrue(tiles(bind(FolderLook.LAYOUT)).get(6).isSelected());
        assertTrue(new Helpers().hasBarSettingsChanged());
    }

    @Test @Config(qualifiers = "w800dp-h400dp-land-mdpi")
    public void inLandscapeTheLayoutsAreInOneRow() {
        LinearLayout list = (LinearLayout) bind(FolderLook.LAYOUT);
        assertEquals(1, list.getChildCount());
        assertEquals(7, tiles(list).size());
    }

    @Test public void theLabelFollowsTheIconsUntilItIsSetForTheFolders() {
        SwitchPreferenceCompat label = page.findPreference(FolderLook.LABEL);
        assertTrue(label.isChecked());
        assertEquals(20, FolderLook.textPx(prefs));
        close();
        prefs.edit().putBoolean(IconLabels.HOME, false).putString(Keys.WORKSPACE_TEXT_SIZE, "30").apply();
        open();
        label = page.findPreference(FolderLook.LABEL);
        assertFalse(label.isChecked());
        assertFalse(page.findPreference(FolderLook.TEXT_SIZE).isEnabled());
        assertFalse(page.findPreference(FolderLook.TEXT_COLOR).isEnabled());
        assertEquals(30, FolderLook.textPx(prefs));
        label.performClick();
        assertTrue(prefs.getBoolean(FolderLook.LABEL, false));
        assertFalse("the icons keep theirs", prefs.getBoolean(IconLabels.HOME, true));
        assertTrue(page.findPreference(FolderLook.TEXT_SIZE).isEnabled());
        View row = bind(FolderLook.TEXT_SIZE);
        android.widget.SeekBar slider = row.findViewById(R.id.seekbar);
        shadowOf(slider).getOnSeekBarChangeListener().onProgressChanged(slider, PopupMenuSize.progress(150), true);
        assertEquals(150, prefs.getInt(FolderLook.TEXT_PERCENT, 0));
        assertEquals("30", prefs.getString(Keys.WORKSPACE_TEXT_SIZE, ""));
        assertNotEquals(30, FolderLook.textPx(prefs));
        assertFalse(new Helpers().workspaceTextSizeBoolean());
    }

    @Test public void restoreDefaultsTakesEverythingOfThePageBack() {
        prefs.edit().putString(FolderLook.SHAPE, "Flower").putString(FolderLook.LAYOUT, "fan").putBoolean(FolderLook.LABEL, false)
                .putString(FolderLook.TEXT_SIZE, "44").putInt(FolderLook.TEXT_PERCENT, 120).putInt(FolderLook.TEXT_COLOR, Color.RED)
                .putString(Keys.FOLDERS_SELECTED_BACKGROUND, "none").apply();
        ((SwitchPreferenceCompat) page.findPreference(Keys.FOLDER_FOLLOW_GRID)).setChecked(true);
        View restore = page.requireView().findViewById(R.id.popup_restore);
        assertEquals(View.VISIBLE, restore.getVisibility());
        restore.performClick();
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue("asks first", prefs.contains(FolderLook.SHAPE));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        for (String key : FolderLookKeys.ALL) assertFalse(key, prefs.contains(key));
        assertFalse(prefs.contains(Keys.FOLDERS_SELECTED_BACKGROUND));
        assertFalse(prefs.getBoolean(Keys.FOLDER_FOLLOW_GRID, false));
        assertTrue(((SwitchPreferenceCompat) page.findPreference(FolderLook.LABEL)).isChecked());
        assertTrue(tiles(bind(FolderLook.LAYOUT)).get(0).isSelected());
    }

    /** The colours of nine icons in the sample: every icon of the layout can be seen, and the open folder follows the switch. */
    @Test public void thePreviewShowsTheLayoutAndTheGrid() {
        List<Drawable> icons = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            icons.add(new ColorDrawable(Color.HSVToColor(new float[] {i * 40, 1, 1})));
            names.add("App");
        }
        int[] seen = new int[2];
        for (FolderPreviewLayout layout : FolderPreviewLayout.values()) {
            for (String shape : new String[] {FolderLook.DEFAULT_SHAPE, "Round"}) {
                prefs.edit().putString(FolderLook.LAYOUT, layout.id).putString(FolderLook.SHAPE, shape).apply();
                Bitmap picture = draw(icons, names);
                java.util.Set<Integer> closed = colors(picture, 0, 0.36f);
                for (int i = 0; i < 9; i++) {
                    int color = Color.HSVToColor(new float[] {i * 40, 1, 1});
                    assertEquals(layout + " in " + shape + ", icon " + i, i < layout.count, closed.contains(color));
                }
            }
        }
        // Few rows on the home screen: its icons are further apart than a folder's own
        prefs.edit().putInt(Keys.WORKSPACE_GRID_LONG, 4).putInt(Keys.WORKSPACE_GRID_SHORT, 4).apply();
        for (int follow = 0; follow < 2; follow++) {
            prefs.edit().putBoolean(Keys.FOLDER_FOLLOW_GRID, follow == 1).apply();
            seen[follow] = distance(draw(icons, names), Color.HSVToColor(new float[] {0, 1, 1}),
                    Color.HSVToColor(new float[] {120, 1, 1}));
        }
        assertTrue("further apart on the home screen's grid: " + seen[0] + " " + seen[1], seen[1] > seen[0] + 5);
    }

    private Bitmap draw(List<Drawable> icons, List<String> names) {
        Bitmap picture = Bitmap.createBitmap(380, 220, Bitmap.Config.ARGB_8888);
        new FolderSample(activity, prefs, false).draw(new Canvas(picture), 380, 220, icons, names);
        return picture;
    }

    private static java.util.Set<Integer> colors(Bitmap picture, float from, float to) {
        java.util.Set<Integer> colors = new java.util.HashSet<>();
        for (int x = Math.round(picture.getWidth() * from); x < picture.getWidth() * to; x++) {
            for (int y = 0; y < picture.getHeight(); y++) colors.add(picture.getPixel(x, y));
        }
        return colors;
    }

    /** Between the first rows of two colours in the open folder. */
    private static int distance(Bitmap picture, int upper, int lower) {
        int[] found = {-1, -1};
        for (int y = 0; y < picture.getHeight(); y++) {
            for (int x = Math.round(picture.getWidth() * 0.37f); x < picture.getWidth(); x++) {
                int color = picture.getPixel(x, y);
                if (color == upper && found[0] < 0) found[0] = y;
                if (color == lower && found[1] < 0) found[1] = y;
            }
        }
        assertTrue(found[0] >= 0 && found[1] >= 0);
        return found[1] - found[0];
    }

    /**
     * The owner, 2026-12-25: the closed folder of the preview had the dark body of the tablets on a phone, whose settings
     * count as a wide screen (ScreenScale). It is the launcher's, on the drawer's page too.
     */
    @Test public void theClosedFolderOfThePreviewHasTheLaunchersBody() {
        android.content.Context app = activity.getApplicationContext();
        assertNotEquals("the settings of this phone have the resources of a wide screen",
                app.getColor(R.color.folder_shape_body), activity.getColor(R.color.folder_shape_body));
        List<Drawable> icons = new ArrayList<>();
        for (int i = 0; i < FolderSample.ICONS; i++) icons.add(new ColorDrawable(Color.TRANSPARENT));
        for (boolean drawer : new boolean[] {false, true}) {
            for (String shape : new String[] {FolderLook.DEFAULT_SHAPE, "Squircle"}) {
                prefs.edit().putString(drawer ? DrawerFolderLook.SHAPE : FolderLook.SHAPE, shape).apply();
                Bitmap drawn = Bitmap.createBitmap(400, 160, Bitmap.Config.ARGB_8888);
                new FolderSample(activity, prefs, drawer).draw(new Canvas(drawn), 400, 160, icons, new ArrayList<>());
                FolderLook look = drawer ? DrawerFolderLook.of(prefs) : FolderLook.of(prefs);
                assertEquals(!shape.equals(FolderLook.DEFAULT_SHAPE), look.shaped());
                Drawable body = look.shaped() ? look.body(app) : app.getDrawable(R.drawable.portal_ring_inner_holo);
                Bitmap launcher = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
                body.setBounds(0, 0, 100, 100);
                body.draw(new Canvas(launcher));
                assertEquals((drawer ? "drawer " : "home ") + shape, Integer.toHexString(launcher.getPixel(50, 50)),
                        Integer.toHexString(drawn.getPixel(72, 70)));
            }
        }
    }
}
