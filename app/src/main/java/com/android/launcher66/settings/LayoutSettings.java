package com.android.launcher66.settings;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import androidx.preference.*;
import com.android.launcher66.*;
import com.android.launcher66.R;
import com.android.launcher66.StatusBarStyle;
import com.android.launcher66.colorpicker.ColorPicker;

/**
 * Subpages of the creator and the main settings. Keys also identify independent scroll positions.
 *
 * <p>They are drawn in the settings' own context, so they are the size of every other screen of the settings: the
 * scaled density away from FYT units, the unit's own density on them (ScreenScale, SettingsActivity). They had a
 * context at the reference phone's proportions on FYT units too, and came out half again as large as the rest on the
 * 7862 (the owner, 2026-12-14).
 */
public class LayoutSettings extends PreferenceFragmentCompat implements IconColorPicker.Page {
    private static final String MARSHMALLOW = "builtin:marshmallow";
    /** The page "Folders" and the key of the row that opens it. */
    static final String HOME_FOLDERS = "home_folders";
    /** The page "Gestures and input" and the key of the row that opens it. */
    static final String GESTURES = "gestures_and_input";
    /** The apps an icon pack does not have, for the icons of one place. */
    static final String HOME_MISSING_ICONS = "home_missing_icons", DRAWER_MISSING_ICONS = "drawer_missing_icons";
    static final String OPEN_HOME_FOLDER = "com.android.launcher66.OPEN_HOME_FOLDER";
    static final java.util.concurrent.ExecutorService catalogs=java.util.concurrent.Executors.newSingleThreadExecutor();
    private int catalogGeneration;
    private int homeGeneration;
    private String page;
    private SharedPreferences prefs;
    private PreferenceCategory themes;
    private InlineChoice systemChoice, marshmallowChoice, materialChoice, withoutPackChoice;
    private final Map<String, CharSequence> installedPacks = new LinkedHashMap<>();
    private final Map<String, Map<IconVariant, List<Drawable>>> packSamples = new LinkedHashMap<>();
    private List<Drawable> systemSamples = java.util.Collections.emptyList();
    private IconTarget target;
    private androidx.appcompat.app.AlertDialog materialDialog;
    private ShapeChoices shapes;
    /** The rows of "Folders" that show what is stored; null on the other pages. */
    private FolderLayoutChoices folderLayouts;
    /** The rows of "Gestures and input"; null on the other pages. */
    private GestureRows gestures;
    private SwitchPreferenceCompat folderLabel;
    private IconTextSizePreference folderLabelSize;
    private Preference folderLabelColor;
    private final androidx.activity.result.ActivityResultLauncher<String[]> wallpaperPermission =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts
                    .RequestMultiplePermissions(), result -> showFolderBackground());
    private boolean iconsChanged;
    private SwitchPreferenceCompat makeMissing;
    private Preference missingApps;
    private MissingIconsPage missingIcons;
    private boolean awaitingAccessibility;
    private LayoutPreview preview;
    private PopupPreviewView popupSample;
    private WidgetCornerPreview widgetSample;
    private boolean previewDrawer = true;
    private androidx.appcompat.app.AlertDialog resetDialog;
    private androidx.appcompat.app.AlertDialog restartDialog;
    private androidx.appcompat.app.AlertDialog lockDialog;
    private PreferenceCategory lockMethods;
    private DoubleTapWakePreference wake;
    private GridValueRow iconScale;
    private final Helpers helpers = new Helpers();
    private final SharedPreferences.OnSharedPreferenceChangeListener changes = (p, key) -> {
        if (preview != null) preview.changed(key);
        if (popupSample != null && "popup_radius".equals(key)) popupSample.updateRadius();
        if (popupSample != null && ("popup_color".equals(key) || PopupAppearance.TEXT_COLOR.equals(key)
                || PopupMenuSize.KEY.equals(key))) popupSample.showMenu(previewDrawer);
        if ("screen_lock_method".equals(key) && "screen_lock_method".equals(page))
            refreshChecks(getPreferenceScreen());
        if (DrawerFolderLook.owns(key)) {
            DrawerFolderStyles.changed(requireContext());
            return;
        }
        if (target != null && target.owns(key)) {
            iconsChanged = true;
            if (themes != null) refreshChecks(themes);
            return;
        }
        if (Keys.STATUS_BAR_HIDE_TIMEOUT.equals(key)) {
            // Read again when the launcher comes back from the settings (Launcher.applySystemBarSettings); it moves
            // nothing on the pages, so it is no change of the bars
            return;
        }
        if (page.endsWith("_grid") || target == IconTarget.HOME || page.equals("system_bars") || FolderLook.owns(key)) {
            helpers.setBarSettingsChanged(true);
        }
    };

    static void bind(PreferenceFragmentCompat parent) {
        for (String id : new String[]{"home_grid","drawer_grid","home_icons","drawer_icons","popup_editor","app_widgets",HOME_FOLDERS,
                "system_bars",GESTURES,"launcher_management"}) {
            Preference entry = parent.findPreference(id);
            if (entry == null) continue;
            if (id.endsWith("_grid")) {
                int[] counts = counts(parent.requireContext(),id.equals("drawer_grid"));
                entry.setSummary(counts[0] + "x" + counts[1]);
            }
            entry.setOnPreferenceClickListener(p -> { open(parent,id); return true; });
        }
        NotDefaultBanner.bind(parent);
    }

    static void open(androidx.fragment.app.Fragment parent, String page) {
        parent.getParentFragmentManager().beginTransaction().replace(android.R.id.content, of(page))
                .addToBackStack(page).commit();
    }

    private static LayoutSettings of(String page) {
        LayoutSettings child = new LayoutSettings();
        child.setArguments(arguments(page));
        return child;
    }

    static Bundle arguments(String page) {
        Bundle args = new Bundle();
        args.putString("page", page);
        return args;
    }

    /**
     * "Edit" in the menu of a folder on the home screen opens the page "Folders" alone, so that Back leaves the settings
     * (SettingsActivity).
     */
    public static Intent homeFolderIntent(Context context) {
        return new Intent(context, SettingsActivity.class).putExtra(OPEN_HOME_FOLDER, true);
    }

    static LayoutSettings forHomeFolder() {
        return of(HOME_FOLDERS);
    }

    static int[] counts(Context context, boolean drawer) {
        SharedPreferences p = PreferenceManager.getDefaultSharedPreferences(context);
        boolean land = WorkspaceGrids.landscape(context);
        if (!drawer) return new int[]{WorkspaceGrids.rows(p,land), WorkspaceGrids.columns(p,land)};
        CreatorPrefs cp = CreatorPrefs.of(p);
        int longer = cp.getInt(Keys.ALL_APPS_GRID_LONG, AppsGrid.DEFAULT_LONG);
        int shorter = cp.getInt(Keys.ALL_APPS_GRID_SHORT, AppsGrid.DEFAULT_SHORT);
        return new int[]{AppsGrid.rows(land,longer,shorter), AppsGrid.columns(land,longer,shorter)};
    }

    @Override public void onCreatePreferences(Bundle state, String rootKey) {
        page = requireArguments().getString("page");
        previewDrawer = state == null || state.getBoolean("preview_drawer", true);
        awaitingAccessibility = state != null && state.getBoolean("awaiting_accessibility");
        prefs = PreferenceManager.getDefaultSharedPreferences(requireContext());
        setPreferenceScreen(getPreferenceManager().createPreferenceScreen(requireContext()));
        switch (page) {
            case "home_grid": case "drawer_grid": grid(page.equals("drawer_grid")); break;
            case "home_icons": appearance(IconTarget.HOME); break;
            case "drawer_icons": appearance(IconTarget.DRAWER); break;
            case HOME_MISSING_ICONS: missingIcons(IconTarget.HOME); break;
            case DRAWER_MISSING_ICONS: missingIcons(IconTarget.DRAWER); break;
            case "system_bars": systemBars(); break;
            case "screen_lock_method": lockMethod(); break;
            case "double_tap_wake_grant": wakeGrant(); break;
            case "popup_editor": popup(); break;
            case "app_widgets": appWidgets(); break;
            case HOME_FOLDERS: folders(false); break;
            case Keys.DRAWER_FOLDERS:
                addAboveFolders();
                folders(true);
                break;
            case GESTURES: gestures(); break;
            case "launcher_management":
                action(R.string.default_launcher_setting, () -> launch(new Intent(Settings.ACTION_HOME_SETTINGS)))
                    .setKey("default_home_info");
                homePrompt();
                SwitchPreferenceCompat back = toggle(Keys.SETTINGS_HOME_RETURN, R.string.drawer_home_return, true);
                back.setSummaryOn(R.string.settings_home_return_on);
                back.setSummaryOff(R.string.drawer_home_return_off);
                Preference save = action(R.string.backup_save, () -> BackupWork.of(this).save());
                save.setKey("backup_save");
                save.setSummary(R.string.backup_save_summary);
                action(R.string.backup_restore, () -> BackupWork.of(this).choose()).setKey("backup_restore");
                action(R.string.restart_launcher_setting, this::confirmRestart);
                break;

        }
    }

    private void grid(boolean drawer) {
        addPreferencesFromResource(drawer ? R.xml.drawer_grid : R.xml.home_grid);
        String prefix = drawer ? "all_apps_grid_" : "workspace_grid_";
        for (String axis : new String[]{"rows","columns"}) {
            Preference title = findPreference(prefix+axis+"_title");
            int label = axis.equals("rows") ? R.string.workspace_grid_rows : R.string.workspace_grid_columns;
            if (drawer) {
                AppsGridSeekBarPreference slider = findPreference(prefix+axis);
                title.setTitle(getString(label,slider.getValue()));
                slider.setOnValueChangeListener(value -> title.setTitle(getString(label,value)));
            } else {
                GridSeekBarPreference slider = findPreference(prefix+axis);
                title.setTitle(getString(label,slider.getValue()));
                slider.setOnValueChangeListener(value -> title.setTitle(getString(label,value)));
            }
        }
        if (drawer) findPreference("all_apps_grid_rows_note").setVisible(
                "horizontal".equals(prefs.getString(Keys.ALL_APPS_SCROLL,"vertical")));
        separator();
        addPreview(drawer,false);
        separator();
        margins(drawer ? GridMargins.DRAWER : GridMargins.HOME);
        iconScale = gridValue(drawer ? "drawer_icon_scale" : "home_icon_scale", R.string.scale_icons, 70, 150, 100);
        preview.onLimit(iconScale::limit);
        separator();
        // Beside the margins and the scale it acts with; the grid above shows the place at once
        category(R.string.icon_place).addPreference(new IconPlacePreference(requireContext(), prefs, drawer));
    }

    /**
     * The margins of a grid: one for each axis or, with "Split margins", one for each edge, as in the widgets' editors. The
     * edges begin with the values of their axes the first time; both sets are kept. Under the margins at the sides stands
     * the switch of the vertical bar, and under those at the top and the bottom that of the horizontal one.
     */
    private void margins(GridMargins.Keys keys) {
        SwitchPreferenceCompat split = toggle(keys.split(), R.string.home_split_margins, false);
        GridValueRow x = margin(keys.x(), R.string.home_margin_x);
        GridValueRow left = margin(keys.left(), R.string.home_margin_left);
        GridValueRow right = margin(keys.right(), R.string.home_margin_right);
        barReplacesMargin(keys.verticalBar(), R.string.grid_margin_vertical_bar);
        GridValueRow y = margin(keys.y(), R.string.home_margin_y);
        GridValueRow top = margin(keys.top(), R.string.home_margin_top);
        GridValueRow bottom = margin(keys.bottom(), R.string.home_margin_bottom);
        barReplacesMargin(keys.horizontalBar(), R.string.grid_margin_horizontal_bar);
        GridValueRow[] axes = {x, y};
        GridValueRow[] edges = {left, right, top, bottom};
        showMargins(axes, edges, split.isChecked());
        split.setOnPreferenceChangeListener((row, value) -> {
            boolean on = Boolean.TRUE.equals(value);
            if (on && !prefs.contains(keys.left())) {
                int across = prefs.getInt(keys.x(), 0), down = prefs.getInt(keys.y(), 0);
                prefs.edit().putInt(keys.left(), across).putInt(keys.right(), across)
                        .putInt(keys.top(), down).putInt(keys.bottom(), down).apply();
            }
            showMargins(axes, edges, on);
            return true;
        });
    }

    private GridValueRow margin(String key, int title) {
        return gridValue(key, title, 0, GridMargins.MAX, 0);
    }

    private void barReplacesMargin(String key, int title) {
        if (key == null) return;
        SwitchPreferenceCompat bar = toggle(key, title, true);
        bar.setSummaryOn(R.string.grid_margin_hint);
        bar.setSummaryOff(R.string.grid_margin_bars_off);
    }

    private static void showMargins(GridValueRow[] axes, GridValueRow[] edges, boolean split) {
        for (GridValueRow row : axes) row.show(!split);
        for (GridValueRow row : edges) row.show(split);
    }

    /** "Suggest as default launcher": Android's question on the home screen while another launcher is the default (HomeAppPrompt). */
    private void homePrompt() {
        toggle(Keys.HOME_APP_PROMPT, R.string.home_app_prompt, true).setSummary(R.string.home_app_prompt_summary);
    }

    private void separator() {
        Preference separator = new Preference(requireContext());
        separator.setLayoutResource(R.layout.preference_separator_within);
        separator.setSelectable(false);
        getPreferenceScreen().addPreference(separator);
    }

    private GridValueRow gridValue(String key, int title, int min, int max, int initial) {
        Context c = requireContext();
        Preference caption = new Preference(c);
        caption.setSelectable(false);
        getPreferenceScreen().addPreference(caption);
        boolean scale = key.endsWith("icon_scale");
        Preference note = scale ? new Preference(c) : null;
        GridValueRow row = new GridValueRow(c,key,title,min,max,initial,preview::show,caption,note);
        getPreferenceScreen().addPreference(row);
        if (note != null) {
            note.setSelectable(false);
            note.setSummary(R.string.grid_limit_hint);
            getPreferenceScreen().addPreference(note);
        }
        row.initializeCaption();
        return row;
    }

    private void appearance(IconTarget target) {
        this.target = target;
        boolean drawer = target == IconTarget.DRAWER;
        addPreview(drawer, true);
        themes = category(R.string.theme_editor);
        materialChoice = new InlineChoice(requireContext(), getString(R.string.themed_icons),
                () -> installedPacks.containsKey(target.pack(prefs)),
                this::chooseMaterialSource);
        materialChoice.reserveSamples();
        materialChoice.setKey(target.themedKey);
        materialChoice.setSummary(R.string.themed_icons_source);
        materialChoice.setEnabled(false);
        systemChoice = builtInChoice("", getString(R.string.system_icons));
        marshmallowChoice = builtInChoice(MARSHMALLOW, "Marshmallow");
        themes.addPreference(materialChoice);
        withoutPackChoice = new InlineChoice(requireContext(), getString(R.string.material_without_pack),
                () -> target.withoutPack(prefs), () -> {
            target.selectWithoutPack(prefs);
            updateMaterialRow();
        });
        withoutPackChoice.reserveSamples();
        withoutPackChoice.setKey(target.themedKey + ":without_pack");
        themes.addPreference(withoutPackChoice);
        makeMissing = toggle(themes, target.missingKey, R.string.missing_icons, false);
        makeMissing.setSummary(R.string.missing_icons_style);
        missingApps = action(themes, getString(R.string.missing_icons_apps),
                () -> open(this, drawer ? DRAWER_MISSING_ICONS : HOME_MISSING_ICONS));
        missingApps.setKey(target.missingAppsKey);
        makeMissing.setOnPreferenceChangeListener((p, value) -> {
            missingApps.setEnabled(Boolean.TRUE.equals(value));
            return true;
        });
        showMissing();
        PreferenceCategory shapeSection = category(R.string.shape_editor);
        shapes = new ShapeChoices(requireContext(), prefs, target);
        shapeSection.addPreference(shapes);
        if (!drawer) {
            toggle(shapeSection, Keys.ICON_SHAPE_HORIZONTAL_BAR, R.string.icon_shape_horizontal_bar, false);
            toggle(shapeSection, Keys.ICON_SHAPE_VERTICAL_BAR, R.string.icon_shape_vertical_bar, false);
        }
        toggle(shapeSection, target.reshapeKey, R.string.icon_reshape_legacy, target.reshape(prefs))
                .setSummary(R.string.icon_reshape_legacy_summary);

        PreferenceCategory labels = category(R.string.icon_label);
        SwitchPreferenceCompat label = toggle(labels, drawer ? IconLabels.DRAWER : IconLabels.HOME,
                R.string.icon_label_display, true);
        Preference size = new IconTextSizePreference(requireContext(), prefs, helpers, drawer);
        labels.addPreference(size);
        String key = drawer ? Keys.ALL_APPS_TEXT_COLOR : Keys.WORKSPACE_TEXT_COLOR;
        Preference color = action(labels, getString(R.string.icon_text_color), () -> pickColor(key, Color.WHITE));
        color.setKey(key);
        // Without names their size and colour have nothing to act on
        size.setEnabled(label.isChecked());
        color.setEnabled(label.isChecked());
        label.setOnPreferenceChangeListener((p, value) -> {
            size.setEnabled(Boolean.TRUE.equals(value));
            color.setEnabled(Boolean.TRUE.equals(value));
            return true;
        });
    }

    /**
     * Only an installed icon pack can miss an app: without one these rows have nothing to act on. In Material You without a
     * pack every icon is made, so there is no switch, and the list has all apps.
     */
    private void showMissing() {
        boolean pack = installedPacks.containsKey(target.pack(prefs)), every = target.withoutPack(prefs);
        makeMissing.setChecked(target.makesMissing(prefs));
        makeMissing.setVisible(!every);
        makeMissing.setEnabled(pack);
        missingApps.setEnabled(every || pack && makeMissing.isChecked());
        int chosen = target.ownColorApps(prefs).size();
        missingApps.setSummary(chosen == 0 ? null : String.valueOf(chosen));
    }

    /** "Custom colors for selected apps": the pair of colours, and the apps the pack does not have (MissingIconsPage). */
    private void missingIcons(IconTarget target) {
        this.target = target;
        action(getString(R.string.icon_style_custom_colors), () -> IconColorPicker.create(target.missingColorsKey,
                target.missingColors(requireContext(), prefs)).show(getChildFragmentManager(), IconColorPicker.TAG))
                .setKey(target.missingColorsKey);
        missingIcons = new MissingIconsPage(requireContext(), target, prefs, category(R.string.select_apps),
                this::bindRestoredPicker);
        missingIcons.load();
    }

    /** A picker that came back with the page can be on the screen before the worker has its icons again. */
    private void bindRestoredPicker() {
        if (isAdded() && ColorPickerTargets.find(getChildFragmentManager(), IconColorPicker.TAG)
                instanceof IconColorPicker picker && picker.getView() != null) bindIconSamples(picker);
    }

    /** "Restore defaults" of "Home icons" and "Drawer icons": every row of the page, and nothing of the other one's. */
    private void resetIcons() {
        boolean drawer = target == IconTarget.DRAWER;
        target.restoreDefaults(prefs);
        setChecked(target.reshapeKey, LegacyIcons.RESHAPE_BY_DEFAULT);
        setChecked(target.missingKey, false);
        if (!drawer) {
            setChecked(Keys.ICON_SHAPE_HORIZONTAL_BAR, false);
            setChecked(Keys.ICON_SHAPE_VERTICAL_BAR, false);
        }
        setChecked(drawer ? IconLabels.DRAWER : IconLabels.HOME, true);
        IconTextSizePreference size = findPreference(drawer ? Keys.ALL_APPS_TEXT_SIZE : Keys.WORKSPACE_TEXT_SIZE);
        size.setEnabled(true);
        size.restoreDefault();
        String color = drawer ? Keys.ALL_APPS_TEXT_COLOR : Keys.WORKSPACE_TEXT_COLOR;
        prefs.edit().remove(color).apply();
        findPreference(color).setEnabled(true);
        updateMaterialRow();
        refreshChecks(themes);
        shapes.refresh();
    }

    private void setChecked(String key, boolean on) {
        ((SwitchPreferenceCompat) findPreference(key)).setChecked(on);
    }

    /**
     * "Folders" (the owner, 2026-12-23): how the folders of the home screen look, with a closed and an open one at the
     * top. The closed one has a shape, a layout of its icons and a label (FolderLook), the open one a background and its
     * grid. "Edit" in the menu of a folder opens this page too.
     *
     * <p>The app drawer has the same page for its own folders (the owner, 2026-12-24; DrawerFolderLook), with the
     * creator of the folders above the preview and their order in the list below the grid (DrawerFoldersFragment).
     */
    private void folders(boolean drawer) {
        Context context = requireContext();
        folderLayouts = new FolderLayoutChoices(context, prefs, drawer);
        preview = LayoutPreview.folder(context, drawer, folderLayouts::icons);
        getPreferenceScreen().addPreference(preview);
        action(R.string.folder_background, () -> {
            java.util.List<String> missing = SettingsFragmentSecond.getMissingReadWallpaperPermissions(requireContext());
            if (missing.isEmpty()) showFolderBackground();
            else wallpaperPermission.launch(missing.toArray(new String[0]));
        }).setKey(drawer ? Keys.DRAWER_FOLDERS_BACKGROUND : Keys.FOLDERS_BACKGROUND);
        SwitchPreferenceCompat follow = drawer ? toggle(Keys.DRAWER_FOLDER_GRID, R.string.folder_follow_drawer_grid, false)
                : toggle(Keys.FOLDER_FOLLOW_GRID, R.string.folder_follow_home_grid, false);
        follow.setSummaryOn(drawer ? R.string.drawer_folder_grid_on : R.string.folder_follow_grid_on);
        follow.setSummaryOff(R.string.folder_follow_grid_off);
        if (drawer) addBelowFolderGrid();
        shapes = ShapeChoices.folders(context, prefs, drawer);
        category(R.string.folder_shape).addPreference(shapes);
        category(R.string.folder_icon_layout).addPreference(folderLayouts);

        PreferenceCategory labels = category(R.string.icon_label);
        // Not a persistent switch: that one stores its default as soon as it is shown, and the names would no longer
        // follow those of the icons
        folderLabel = new SwitchPreferenceCompat(context);
        String labelKey = drawer ? DrawerFolderLook.LABEL : FolderLook.LABEL;
        folderLabel.setKey(labelKey);
        folderLabel.setPersistent(false);
        folderLabel.setTitle(R.string.icon_label_display);
        folderLabel.setSingleLineTitle(false);
        labels.addPreference(folderLabel);
        folderLabelSize = IconTextSizePreference.folders(context, prefs, drawer);
        labels.addPreference(folderLabelSize);
        String colorKey = drawer ? DrawerFolderLook.TEXT_COLOR : FolderLook.TEXT_COLOR;
        folderLabelColor = action(labels, getString(R.string.icon_text_color), () -> pickColor(colorKey,
                drawer ? DrawerFolderLook.textColor(prefs) : FolderLook.textColor(prefs, requireContext())));
        folderLabelColor.setKey(colorKey);
        folderLabel.setOnPreferenceChangeListener((row, value) -> {
            prefs.edit().putBoolean(labelKey, (Boolean) value).apply();
            folderLabelShown((Boolean) value);
            return true;
        });
        folderLabelShown(drawer ? DrawerFolderLook.labelShown(prefs) : FolderLook.labelShown(prefs));
    }

    /** The drawer's page "Folders": the rows above the preview (DrawerFoldersFragment). */
    void addAboveFolders() {
    }

    /** The drawer's page "Folders": the row under "Follow drawer grid" (DrawerFoldersFragment). */
    void addBelowFolderGrid() {
    }

    /** "Gestures and input" (the owner, 2026-12-23): what the gestures of the home screen and the Home button do. */
    private void gestures() {
        gestures = new GestureRows(this, prefs);
        gestures.add(category(R.string.gestures_category), GestureInput.SWIPE_UP, GestureInput.SWIPE_DOWN,
                GestureInput.SWIPE_LEFT, GestureInput.SWIPE_RIGHT, GestureInput.DOUBLE_TAP,
                GestureInput.DOUBLE_TAP_SWIPE_UP, GestureInput.DOUBLE_TAP_SWIPE_DOWN, GestureInput.TWO_FINGER_SWIPE_UP,
                GestureInput.TWO_FINGER_SWIPE_DOWN, GestureInput.PINCH_IN, GestureInput.PINCH_OUT,
                GestureInput.ROTATE_COUNTERCLOCKWISE, GestureInput.ROTATE_CLOCKWISE);
        PreferenceGroup input = category(R.string.input_category);
        gestures.add(input, GestureInput.HOME_BUTTON);
        SwitchPreferenceCompat startPage = toggle(input, Keys.HOME_START_PAGE_FIRST, R.string.home_start_page_first, true);
        startPage.setSummaryOn(R.string.home_start_page_first_on);
        startPage.setSummaryOff(R.string.home_start_page_first_off);
        gestures.refresh();
    }

    private void folderLabelShown(boolean shown) {
        folderLabel.setChecked(shown);
        folderLabelSize.setEnabled(shown);
        folderLabelColor.setEnabled(shown);
    }

    private void showFolderBackground() {
        if (isAdded()) {
            BackgroundSelectorDialog.showWithLoadedBackground(getParentFragmentManager(), requireContext(),
                    Keys.DRAWER_FOLDERS.equals(page) ? Keys.DRAWER_FOLDERS : "folders", "bg_custom");
        }
    }

    private void resetFolders() {
        prefs.edit().remove(FolderLook.SHAPE).remove(FolderLook.LAYOUT).remove(FolderLook.LABEL).remove(FolderLook.TEXT_SIZE)
                .remove(FolderLook.TEXT_PERCENT).remove(FolderLook.TEXT_COLOR).remove(Keys.FOLDERS_SELECTED_BACKGROUND)
                .remove(Keys.FOLDERS_CUSTOM_BACKGROUND_COLOR).apply();
        setChecked(Keys.FOLDER_FOLLOW_GRID, false);
        refreshFolders(FolderLook.labelShown(prefs));
    }

    /**
     * "Restore defaults" of the drawer's "Folders": what stands below the preview and nothing of the creator above it
     * (the owner, 2026-12-24). The folders and their order are stored together, so their page puts the order back itself
     * (DrawerFoldersFragment).
     */
    void resetDrawerFolders() {
        SharedPreferences.Editor edit = prefs.edit().remove(Keys.DRAWER_FOLDERS_BACKGROUND)
                .remove(BackgroundChoice.colorKey(Keys.DRAWER_FOLDERS_BACKGROUND));
        DrawerFolderLook.remove(edit);
        edit.apply();
        setChecked(Keys.DRAWER_FOLDER_GRID, false);
        refreshFolders(DrawerFolderLook.labelShown(prefs));
    }

    private void refreshFolders(boolean labelShown) {
        shapes.refresh();
        folderLayouts.refresh();
        folderLabelShown(labelShown);
        folderLabelSize.refresh();
    }

    private void showPopupSurface(boolean drawer) {
        previewDrawer = drawer;
        if (popupSample != null) popupSample.showMenu(drawer);
    }

    private void popup() {
        Context context = requireContext();
        Preference sample = new Preference(requireContext()) {
            @Override public void onBindViewHolder(PreferenceViewHolder holder) {
                super.onBindViewHolder(holder);
                popupSample = (PopupPreviewView) holder.findViewById(R.id.popup_preview);
                popupSample.showMenu(previewDrawer);
            }
        };
        sample.setLayoutResource(R.layout.popup_preview);
        sample.setSelectable(false);
        getPreferenceScreen().addPreference(sample);
        getPreferenceScreen().addPreference(new PopupSizePreference(context, prefs));
        SeekBarPreference radius = new SeekBarPreference(context);
        radius.setKey("popup_radius");
        radius.setPersistent(false);
        radius.setTitle(R.string.popup_radius);
        radius.setSummary(R.string.popup_radius_hint);
        radius.setLayoutResource(R.layout.popup_radius_slider);
        radius.setMax(32);
        radius.setValue(prefs.getInt("popup_radius", PopupAppearance.defaultRadiusDp(context.getApplicationContext())));
        radius.setShowSeekBarValue(true);
        radius.setUpdatesContinuously(true);
        radius.setOnPreferenceChangeListener((p, value) -> {
            prefs.edit().putInt("popup_radius", (Integer) value).apply();
            return true;
        });
        getPreferenceScreen().addPreference(radius);

        separator();
        Preference header = new Preference(context);
        header.setLayoutResource(R.layout.popup_action_header);
        header.setSelectable(false);
        getPreferenceScreen().addPreference(header);
        for (PopupAction option : PopupAction.values()) {
            getPreferenceScreen().addPreference(new PopupChoices(context, option, prefs, this::showPopupSurface));
        }
        separator();
        action(R.string.popup_background, () -> pickColor("popup_color", context.getColor(R.color.dark_surface)))
                .setKey("popup_color");
        action(R.string.popup_text_icons_color,
                () -> pickColor(PopupAppearance.TEXT_COLOR, PopupAppearance.textColor(prefs)))
                .setKey(PopupAppearance.TEXT_COLOR);
    }

    /**
     * "App widgets" (the owner, 2026-12-23): the corners of every widget on the home screen with a sample of them, in the
     * form of the pop-up menu's editor, and below them the two switches of where widgets may be.
     */
    private void appWidgets() {
        Context context = requireContext();
        Preference sample = new Preference(context) {
            @Override public void onBindViewHolder(PreferenceViewHolder holder) {
                super.onBindViewHolder(holder);
                widgetSample = (WidgetCornerPreview) holder.findViewById(R.id.widget_corner_preview);
                widgetSample.show(cornerRadius());
            }
        };
        sample.setLayoutResource(R.layout.widget_corner_preview);
        sample.setSelectable(false);
        getPreferenceScreen().addPreference(sample);
        SeekBarPreference radius = new SeekBarPreference(context) {
            @Override public void onBindViewHolder(PreferenceViewHolder holder) {
                super.onBindViewHolder(holder);
                android.widget.TextView value = (android.widget.TextView) holder.findViewById(R.id.seekbar_value);
                if (!prefs.contains(Keys.WIDGET_CORNER_RADIUS)) value.setText(R.string.color_picker_default);
            }
        };
        radius.setKey(Keys.WIDGET_CORNER_RADIUS);
        radius.setPersistent(false);
        radius.setTitle(R.string.popup_radius);
        radius.setSummary(R.string.widget_corner_hint);
        radius.setLayoutResource(R.layout.popup_radius_slider);
        radius.setMax(WidgetCorners.MAX_DP);
        radius.setValue(cornerRadius());
        radius.setShowSeekBarValue(true);
        radius.setUpdatesContinuously(true);
        getPreferenceScreen().addPreference(radius);
        radius.setOnPreferenceChangeListener((p, value) -> {
            prefs.edit().putInt(Keys.WIDGET_CORNER_RADIUS, (Integer) value).apply();
            HomeWidgetCorners.changed(requireContext());
            if (widgetSample != null) widgetSample.show((Integer) value);
            return true;
        });

        separator();
        SwitchPreferenceCompat freeform = toggle(Keys.WIDGET_FREEFORM, R.string.widget_freeform, false);
        freeform.setSummaryOn(R.string.widget_freeform_on);
        freeform.setSummaryOff(R.string.widget_freeform_off);
        SwitchPreferenceCompat overlap = toggle(Keys.WIDGET_OVERLAP, R.string.widget_overlap, false);
        overlap.setSummaryOn(R.string.widget_overlap_on);
        overlap.setSummaryOff(R.string.widget_overlap_off);
        overlap.setOnPreferenceChangeListener((p, value) -> {
            if (Boolean.TRUE.equals(value) || !overlap.isChecked()) return true;
            confirmNoOverlap(overlap);
            return false;
        });
    }

    private int cornerRadius() {
        return prefs.getInt(Keys.WIDGET_CORNER_RADIUS, WidgetCorners.START_DP);
    }

    /**
     * "Restore defaults" of "App widgets": the corners alone, as it always was. The two switches decide where widgets may
     * be, and turning "Allow widgets to overlap" off moves widgets and can remove some, so it keeps its own question
     * ({@link #confirmNoOverlap}).
     */
    private void resetCorners() {
        prefs.edit().remove(Keys.WIDGET_CORNER_RADIUS).apply();
        HomeWidgetCorners.changed(requireContext());
        SeekBarPreference radius = findPreference(Keys.WIDGET_CORNER_RADIUS);
        radius.setValue(cornerRadius());
        // Its value says "Default" again, also where the slider stood at that place already
        if (getListView().getAdapter() instanceof PreferenceGroupAdapter rows) {
            rows.notifyItemChanged(rows.getPreferenceAdapterPosition(radius));
        }
        if (widgetSample != null) widgetSample.show(cornerRadius());
    }

    /**
     * "Allow widgets to overlap": turning it on is as any switch; turning it off asks first, because the widgets that
     * overlap other items are put on the grid again and the ones with no room are removed (Workspace.refitWidgetsToGrid,
     * done by the launcher when the setting changes). Cancel leaves the switch on.
     */
    private void confirmNoOverlap(SwitchPreferenceCompat overlap) {
        if (resetDialog != null && resetDialog.isShowing()) return;
        resetDialog = SettingsDialogs.builder(requireContext())
                .setTitle(R.string.widget_overlap_off_title)
                .setMessage(R.string.widget_overlap_off_message)
                .setNegativeButton(R.string.cancel_btn, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> overlap.setChecked(false))
                .show();
    }

    private void confirmDefaults(int message, Runnable reset) {
        if (resetDialog != null && resetDialog.isShowing()) return;
        resetDialog = RestoreDefaults.ask(requireContext(), message, reset);
    }

    /** "Restart launcher" ends the launcher's process (LauncherRestart): only once the user confirmed it. */
    private void confirmRestart() {
        if (restartDialog != null && restartDialog.isShowing()) return;
        restartDialog = SettingsDialogs.builder(requireContext())
                .setTitle(R.string.restart_launcher_setting)
                .setMessage(R.string.restart_launcher_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.restart_launcher_confirm,
                        (dialog, which) -> LauncherRestart.request(requireActivity()))
                .show();
    }

    private void resetPopup() {
        SharedPreferences.Editor edit = prefs.edit().remove("popup_color").remove(PopupAppearance.TEXT_COLOR).remove("popup_radius")
                .remove(PopupMenuSize.KEY);
        for (PopupAction action : PopupAction.values()) {
            edit.remove(action.key(false)).remove(action.key(true));
        }
        edit.apply();
        SeekBarPreference radius = findPreference("popup_radius");
        radius.setValue(PopupAppearance.defaultRadiusDp(requireContext().getApplicationContext()));
        for (int i = 0; i < getPreferenceScreen().getPreferenceCount(); i++) {
            Preference row = getPreferenceScreen().getPreference(i);
            if (row instanceof PopupChoices) ((PopupChoices) row).refresh();
            if (row instanceof PopupSizePreference) ((PopupSizePreference) row).refresh();
        }
        showPopupSurface(true);
    }

    private void pickColor(String key,int fallback) {
        ColorPicker picker = ColorPicker.newTextInstance(prefs.getInt(key,fallback),true);
        picker.enableAutoClose();
        ColorPickerTargets.bindTint(picker,prefs,key);
        picker.show(getChildFragmentManager(),ColorPickerTargets.TAG_TINT);
    }

    private void addPreview(boolean drawer, boolean samples) {
        preview = new LayoutPreview(requireContext(),drawer,samples);
        getPreferenceScreen().addPreference(preview);
    }

    private PreferenceCategory category(int title) {
        PreferenceCategory category = new PreferenceCategory(requireContext());
        category.setTitle(title);
        getPreferenceScreen().addPreference(category);
        return category;
    }

    private static void refreshChecks(PreferenceGroup group) {
        for (int i=0;i<group.getPreferenceCount();i++) {
            Preference row = group.getPreference(i);
            if (row instanceof InlineChoice) ((InlineChoice) row).refresh();
            else if (row instanceof PreferenceGroup) refreshChecks((PreferenceGroup) row);
        }
    }

    private void theme() {
        Context c = requireContext().getApplicationContext();
        IconTarget surface = target;
        SharedPreferences settings = prefs;
        int generation = ++catalogGeneration;
        catalogs.execute(() -> {
            Map<String, CharSequence> packs = new LinkedHashMap<>();
            Map<String, Map<IconVariant, List<Drawable>>> samples = new LinkedHashMap<>();
            for (ResolveInfo pack : IconThemes.packs(c)) {
                String id = pack.activityInfo.packageName;
                Map<IconVariant, List<Drawable>> variants = IconVariant.previews(c, id);
                if (variants.isEmpty()) continue;
                var custom = surface.colors(c, settings, id).samples(variants.get(IconVariant.STANDARD));
                if (!custom.isEmpty()) variants.put(IconVariant.CUSTOM, new ArrayList<>(custom));
                packs.put(id, pack.loadLabel(c.getPackageManager()));
                samples.put(id, variants);
            }
            List<Drawable> fallback = IconThemes.themedSamples(c, "");
            List<Drawable> system = IconThemes.samples(c, "");
            List<Drawable> marshmallow = IconThemes.samples(c, MARSHMALLOW);
            List<Drawable> withoutPack = IconThemes.samplesWithoutPack(c);
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                if (!isAdded() || getView() == null || generation != catalogGeneration) return;
                installedPacks.clear();
                installedPacks.putAll(packs);
                packSamples.clear();
                packSamples.putAll(samples);
                systemSamples = fallback;
                systemChoice.samples(system);
                marshmallowChoice.samples(marshmallow);
                withoutPackChoice.samples(withoutPack);
                materialChoice.setEnabled(true);
                updateMaterialRow();
                materialChoice.refresh();
                bindRestoredPicker();
            });
        });
    }

    private InlineChoice builtInChoice(String id, CharSequence title) {
        InlineChoice row = new InlineChoice(requireContext(), title, () -> {
            String selected = target.pack(prefs);
            // An uninstalled pack falls back to system icons without erasing the saved choice.
            return id.isEmpty() ? !MARSHMALLOW.equals(selected) && !installedPacks.containsKey(selected)
                    && !target.withoutPack(prefs) : id.equals(selected);
        }, () -> {
            target.select(prefs, id, false);
            updateMaterialRow();
        });
        row.reserveSamples();
        row.setKey(target.packKey + ":" + id);
        themes.addPreference(row);
        return row;
    }

    private IconVariant selectedVariant(String pack) {
        IconVariant variant = target.variant(prefs);
        // Existing Material You selections on self-coloured packs already used their native artwork.
        var choices = packSamples.get(pack);
        return choices != null && choices.containsKey(variant) ? variant : IconVariant.STANDARD;
    }

    private void updateMaterialRow() {
        showMissing();
        String pack = target.pack(prefs);
        if (!installedPacks.containsKey(pack)) {
            materialChoice.setSummary(installedPacks.isEmpty() ? R.string.more_packs : R.string.themed_icons_source);
            materialChoice.samples(systemSamples);
            return;
        }
        IconVariant variant = selectedVariant(pack);
        // A restored picker can save while the worker is still preparing the catalog.
        var choices = packSamples.get(pack);
        if (variant == IconVariant.CUSTOM) {
            IconColors colors = target.colors(requireContext(), prefs, pack);
            choices.put(variant, new ArrayList<>(colors.samples(choices.get(IconVariant.STANDARD))));
        }
        materialChoice.setSummary(installedPacks.get(pack) + " · " + variant.label(requireContext()));
        materialChoice.samples(choices.get(variant));
    }

    private record StyleRow(String pack, IconVariant variant, List<Drawable> pictures) {}

    @Override public void bindIconSamples(IconColorPicker picker) {
        if (missingIcons != null) {
            picker.showSamples(missingIcons.samples(), target.shape(prefs));
            return;
        }
        var choices = packSamples.get(picker.storeKey());
        if (choices != null) picker.showSamples(choices.get(IconVariant.STANDARD), target.shape(prefs));
    }

    @Override public void saveIconColors(String id, IconColors colors) {
        if (missingIcons != null) {
            target.selectMissingColors(prefs, colors);
            missingIcons.recolor();
            return;
        }
        target.selectColors(prefs, id, colors);
        updateMaterialRow();
    }

    private void chooseMaterialSource() {
        if (installedPacks.isEmpty()) {
            launch(IconThemes.market());
            return;
        }
        List<StyleRow> rows = new ArrayList<>();
        List<CharSequence> labels = new ArrayList<>();
        for (String id : installedPacks.keySet()) {
            rows.add(new StyleRow(id, null, java.util.Collections.emptyList()));
            labels.add(installedPacks.get(id));
            for (var entry : packSamples.get(id).entrySet()) {
                rows.add(new StyleRow(id, entry.getKey(), entry.getValue()));
                labels.add(entry.getKey().label(requireContext()));
            }
        }
        var builder = SettingsDialogs.builder(requireContext());
        var adapter = new ArrayAdapter<CharSequence>(builder.getContext(), R.layout.inline_choice,
                android.R.id.title, labels) {
            @Override public boolean areAllItemsEnabled() { return false; }
            @Override public boolean isEnabled(int position) { return rows.get(position).variant != null; }

            @Override public View getView(int position, View recycled, android.view.ViewGroup parent) {
                View row = super.getView(position, recycled, parent);
                StyleRow item = rows.get(position);
                boolean selected = item.pack.equals(target.pack(prefs)) && item.variant == selectedVariant(item.pack);
                InlineChoice.bindPack(row, item.pictures, item.variant == null, selected);
                return row;
            }
        };
        materialDialog = builder.setTitle(R.string.themed_icons)
                .setAdapter(adapter, (dialog, index) -> {
                    StyleRow item = rows.get(index);
                    if (item.variant == null) return;
                    if (item.variant == IconVariant.CUSTOM) {
                        IconColorPicker.create(item.pack, target.colors(requireContext(), prefs, item.pack))
                                .show(getChildFragmentManager(), IconColorPicker.TAG);
                        return;
                    }
                    target.select(prefs, item.pack, item.variant);
                    updateMaterialRow();
                })
                .setNeutralButton(R.string.more_packs, (dialog, which) -> launch(IconThemes.market()))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
        ListView list = materialDialog.getListView();
        int gap = Math.round(20 * list.getResources().getDisplayMetrics().density);
        list.setPaddingRelative(list.getPaddingStart(), list.getPaddingTop(), list.getPaddingEnd(),
                list.getPaddingBottom() + gap);
    }

    private InlineChoice lockChoice(PreferenceGroup group, int label, String method, Runnable click) {
        InlineChoice row = new InlineChoice(requireContext(), getString(label),
                () -> method.equals(DoubleTapActions.chosenLock(prefs)), click);
        row.setKey("lock_method_" + method);
        group.addPreference(row);
        return row;
    }

    /**
     * "Screen lock method", opened by the gear of "Screen lock": "Allow screen lock" on top (GestureSettings), then the
     * ways to lock in their own category, greyed while locking is not allowed. Where the FYT 7862 cannot wake on
     * a double tap, the row for it gives way to one that says what turns that unit's screen on.
     */
    private void lockMethod() {
        PreferenceCategory lockWake = category(R.string.lock_wake_category);
        SwitchPreferenceCompat allow = new SwitchPreferenceCompat(requireContext());
        allow.setKey(Keys.DOUBLE_TAP_LOCK_ALLOWED);
        // Stored here, after the warning was confirmed, not by the switch itself
        allow.setPersistent(false);
        allow.setTitle(R.string.double_tap_lock_allowed);
        allow.setSummary(R.string.screen_lock_allowed_summary);
        allow.setChecked(DoubleTapActions.lockAllowed(prefs));
        allow.setOnPreferenceChangeListener((p, value) -> {
            if (Boolean.TRUE.equals(value) && !DoubleTapActions.unitLockFirst(prefs)) {
                confirmLockAllowed(allow);
                return false;
            }
            setLockAllowed(Boolean.TRUE.equals(value));
            return true;
        });
        lockWake.addPreference(allow);
        if (DoubleTapActions.onFyt7862() && !DoubleTapWake.supported(requireContext())) {
            // The setting does nothing on the FYT 7862: its screen has other ways to come on, and the row says which
            Preference ways = new Preference(requireContext());
            ways.setKey("screen_on_info");
            ways.setPersistent(false);
            ways.setSelectable(false);
            ways.setTitle(R.string.screen_on_info);
            ways.setSummary(R.string.screen_on_info_summary);
            lockWake.addPreference(ways);
        } else {
            lockWake.addPreference(wakeRow());
            refreshWake();
        }
        lockMethods = category(R.string.lock_permission_category);
        if (UnitLock.available()) {
            lockChoice(lockMethods, R.string.lock_without_sleep, DoubleTapActions.UNIT_LOCK,
                    () -> prefs.edit().putString("screen_lock_method", DoubleTapActions.UNIT_LOCK).apply())
                    .setSummary(R.string.lock_without_sleep_summary);
        }
        lockChoice(lockMethods, R.string.lock_access,"accessibility", () -> warnOfSleep(() -> {
            if (android.os.Build.VERSION.SDK_INT < 28) { unavailable(); return; }
            if (StateAccessibilityService.isRunning()) selectAccessibility();
            else {
                awaitingAccessibility = true;
                SettingsFragmentFirst main = new SettingsFragmentFirst();
                Bundle args = new Bundle();
                args.putBoolean(Keys.ACCESSIBILITY_SETTINGS,true);
                main.setArguments(args);
                getParentFragmentManager().beginTransaction().replace(android.R.id.content,main)
                        .addToBackStack(Keys.ACCESSIBILITY_SETTINGS).commit();
            }
        })).setEnabled(DoubleTapActions.lockAvailable());
        Preference admin = lockChoice(lockMethods, R.string.lock_admin,"admin", () -> warnOfSleep(() -> {
            ComponentName receiver = new ComponentName(requireContext(),LauncherAdmin.class);
            DevicePolicyManager manager = requireContext().getSystemService(DevicePolicyManager.class);
            if (manager != null && manager.isAdminActive(receiver)) {
                prefs.edit().putString("screen_lock_method","admin").apply();
            } else {
                Intent request = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN,receiver)
                        .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,getString(R.string.lock_warning));
                try { startActivityForResult(request, 67); }
                catch (RuntimeException e) { unavailable(); }
            }
        }));
        admin.setSummary(R.string.lock_warning);
        admin.setEnabled(DoubleTapActions.adminAvailable(requireContext()));
        lockMethods.setEnabled(allow.isChecked());
    }

    private DoubleTapWakePreference wakeRow() {
        wake = new DoubleTapWakePreference(requireContext());
        wake.setKey(Keys.DOUBLE_TAP_WAKE);
        wake.setTitle(R.string.double_tap_wake);
        wake.setOnPreferenceChangeListener((p, value) -> {
            boolean on = Boolean.TRUE.equals(value);
            prefs.edit().putBoolean(Keys.DOUBLE_TAP_WAKE, on).apply();
            android.util.Log.i("LayoutSettings", "Double tap to wake: " + on + " (row " + wake.row() + ")");
            DoubleTapWake.sync(requireContext(), "switch");
            return true;
        });
        return wake;
    }

    /**
     * "Double tap to wake" as things are now (DoubleTapWakePlan.row). Again at every return: the permission may have
     * been granted since, on the page this row opens or from a computer.
     */
    private void refreshWake() {
        if (wake == null) return;
        Context c = requireContext();
        DoubleTapWakePlan.Row row = DoubleTapWakePlan.row(DoubleTapWake.supported(c), DoubleTapWake.granted(c),
                DoubleTapWake.route(c), com.syu.util.WindowHostVdClient.isShizukuInstalled(c));
        wake.show(row, DoubleTapWake.wanted(prefs), () -> open(this, "double_tap_wake_grant"));
    }

    /**
     * The page that grants WRITE_SECURE_SETTINGS for good, so that "Double tap to wake" needs neither root nor Shizuku
     * later: with Shizuku while it runs (the grant stays after it stops), with root, or from a computer with the ADB
     * command shown (a tap copies it).
     */
    private void wakeGrant() {
        Context c = requireContext();
        Preference status = new Preference(c);
        status.setKey("wake_grant_status");
        status.setSelectable(false);
        getPreferenceScreen().addPreference(status);
        Preference shizuku = action(R.string.double_tap_wake_grant_shizuku, () -> grantWake(true));
        shizuku.setKey("wake_grant_shizuku");
        shizuku.setSummary(R.string.double_tap_wake_grant_shizuku_summary);
        action(R.string.double_tap_wake_grant_root, () -> grantWake(false)).setKey("wake_grant_root");
        String command = "adb shell pm grant " + c.getPackageName() + " "
                + com.syu.vdhost.SecureSettingsPolicy.WRITE_SECURE_SETTINGS;
        Preference adb = action(R.string.double_tap_wake_grant_adb, () -> copyCommand(command));
        adb.setKey("wake_grant_adb");
        adb.setSummary(getString(R.string.double_tap_wake_grant_adb_summary, command));
        refreshWakeGrant();
    }

    private void refreshWakeGrant() {
        Preference status = findPreference("wake_grant_status");
        if (status == null) return;
        boolean granted = DoubleTapWake.granted(requireContext());
        status.setTitle(granted ? R.string.double_tap_wake_granted : R.string.double_tap_wake_not_granted);
        findPreference("wake_grant_shizuku").setEnabled(!granted
                && "shizuku".equals(com.syu.util.WindowHostVdClient.hostSourceName()));
        findPreference("wake_grant_root").setEnabled(!granted && com.syu.util.WindowHostVdClient.hasRoot());
    }

    private void grantWake(boolean shizuku) {
        DoubleTapWake.grant(requireContext(), shizuku, ok -> {
            if (!isAdded()) return;
            Toast.makeText(requireContext(), ok ? R.string.double_tap_wake_grant_done
                    : R.string.double_tap_wake_grant_failed, Toast.LENGTH_LONG).show();
            refreshWakeGrant();
        });
    }

    private void copyCommand(String command) {
        android.content.ClipboardManager clipboard = requireContext().getSystemService(android.content.ClipboardManager.class);
        if (clipboard == null) return;
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("adb", command));
        Toast.makeText(requireContext(), R.string.double_tap_wake_command_copied, Toast.LENGTH_SHORT).show();
    }

    /** From the lock without a sleep to one that has it: the switch was turned on without the question about that. */
    private void warnOfSleep(Runnable choose) {
        if (!DoubleTapActions.unitLock(prefs)) choose.run();
        else if (lockDialog == null || !lockDialog.isShowing()) {
            lockDialog = GestureSetup.lockWarning(requireContext(), choose).show();
        }
    }

    /** Every time locking is allowed: a unit without buttons may not turn its screen on again after a lock. */
    private void confirmLockAllowed(SwitchPreferenceCompat allow) {
        if (lockDialog != null && lockDialog.isShowing()) return;
        lockDialog = GestureSetup.lockWarning(requireContext(), () -> {
            setLockAllowed(true);
            allow.setChecked(true);
        }).show();
    }

    /** Stores the switch; off, "Screen lock" becomes "None" wherever it was chosen (GestureSettings.withoutLock). */
    private void setLockAllowed(boolean allowed) {
        SharedPreferences.Editor edit = prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, allowed);
        if (!allowed) GestureSettings.withoutLock(prefs, edit);
        edit.apply();
        android.util.Log.i("LayoutSettings", "Allow screen lock: " + allowed);
        if (lockMethods != null) lockMethods.setEnabled(allowed);
    }

    private void selectAccessibility() {
        prefs.edit().putString("screen_lock_method","accessibility").apply();
    }

    @Override public void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request == 67 && result == android.app.Activity.RESULT_OK) {
            DevicePolicyManager manager = requireContext().getSystemService(DevicePolicyManager.class);
            if (manager != null && manager.isAdminActive(new ComponentName(requireContext(),LauncherAdmin.class)))
                prefs.edit().putString("screen_lock_method","admin").apply();
        }
    }

    private Preference action(int title,Runnable run) { return action(getString(title),run); }
    private Preference action(CharSequence title,Runnable run) { return action(getPreferenceScreen(), title, run); }
    private Preference action(PreferenceGroup group, CharSequence title, Runnable run) {
        Preference p = new Preference(requireContext());
        p.setTitle(title);
        group.addPreference(p);
        p.setOnPreferenceClickListener(row -> { run.run(); return true; });
        return p;
    }
    private SwitchPreferenceCompat toggle(String key,int title,boolean initial) {
        return toggle(getPreferenceScreen(), key, title, initial);
    }
    private SwitchPreferenceCompat toggle(PreferenceGroup group,String key,int title,boolean initial) {
        SwitchPreferenceCompat p = new SwitchPreferenceCompat(requireContext());
        p.setKey(key); p.setTitle(title); p.setDefaultValue(initial);
        p.setSingleLineTitle(false);
        group.addPreference(p);
        return p;
    }

    private void barChoice(PreferenceGroup group, String key, int title, String initial,
                           String[] values, String... labels) {
        androidx.preference.ListPreference row = new androidx.preference.ListPreference(requireContext());
        row.setKey(key);
        row.setTitle(title);
        row.setDialogTitle(title);
        row.setEntries(labels);
        row.setEntryValues(values);
        row.setDefaultValue(initial);
        row.setSummaryProvider(androidx.preference.ListPreference.SimpleSummaryProvider.getInstance());
        row.setSingleLineTitle(false);
        group.addPreference(row);
    }

    private String themeLabel(int shade) {
        return getString(R.string.status_bar_theme) + " (" + getString(shade) + ")";
    }

    private void systemBars() {
        PreferenceCategory status = category(R.string.system_bars_status_category);
        SwitchPreferenceCompat show = toggle(status, "show_status_bar", R.string.status_visible, true);
        AutoHideSeekBarPreference time = new AutoHideSeekBarPreference(requireContext());
        time.setKey(Keys.STATUS_BAR_HIDE_TIMEOUT);
        time.setDefaultValue(Keys.STATUS_BAR_HIDE_TIMEOUT_DEFAULT);
        status.addPreference(time);
        show.setSummaryOff(hideTimeSummary(time.getValue()));
        time.setVisible(!show.isChecked());
        show.setOnPreferenceChangeListener((p, value) -> {
            time.setVisible(!Boolean.TRUE.equals(value));
            return true;
        });
        // Posted: the slider reports a value while its row is bound too, and the list may not change then
        time.setOnSeekBarProgressChangeListener(value -> {
            View list = getListView();
            if (list != null) list.post(() -> { if (isAdded()) show.setSummaryOff(hideTimeSummary(value)); });
        });
        String background = !prefs.contains(Keys.STATUSBAR) ? StatusBarStyle.SYSTEM
                : prefs.getBoolean(Keys.STATUSBAR, false) ? StatusBarStyle.TRANSPARENT : StatusBarStyle.THEME;
        barChoice(status, Keys.STATUS_BAR_BACKGROUND, R.string.status_bar_background, background,
                new String[]{StatusBarStyle.TRANSPARENT, StatusBarStyle.SYSTEM, StatusBarStyle.THEME,
                        StatusBarStyle.THEME_DARK, StatusBarStyle.THEME_LIGHT},
                getString(R.string.status_bar_transparent), getString(R.string.status_bar_system),
                themeLabel(R.string.status_bar_standard), themeLabel(R.string.status_bar_dark),
                themeLabel(R.string.status_bar_light));
        barChoice(status, Keys.STATUS_BAR_ICONS, R.string.status_bar_icons, StatusBarStyle.AUTO,
                new String[]{StatusBarStyle.LIGHT, StatusBarStyle.DARK, StatusBarStyle.AUTO},
                getString(R.string.status_bar_light), getString(R.string.status_bar_dark), getString(R.string.status_bar_auto));
        PreferenceCategory navigation = category(R.string.system_bars_navigation_category);
        toggle(navigation, "transparent_navigation", R.string.navigation_transparent, false);
    }

    private String hideTimeSummary(int seconds) {
        return getString(R.string.auto_hide_timeout, String.valueOf(seconds));
    }
    private void launch(Intent intent) {
        try { startActivity(intent); } catch (RuntimeException e) { unavailable(); }
    }
    private void unavailable() {
        Toast.makeText(requireContext(),R.string.action_unavailable,Toast.LENGTH_LONG).show();
    }
    /**
     * The rows of every page are drawn dimmed while they are off, as on the other screens of the settings
     * (SettingsRowDim): the theme's titles have a plain colour, so without it only a row's summary went grey, and
     * "Accessibility" and "Device administrator" looked on under "Allow screen lock" switched off (the owner, 2026-12-14).
     */
    @Override protected androidx.recyclerview.widget.RecyclerView.Adapter<?> onCreateAdapter(
            @androidx.annotation.NonNull PreferenceScreen preferenceScreen) {
        return new DimmingPreferenceAdapter(preferenceScreen);
    }

    @Override public View onCreateView(android.view.LayoutInflater inflater, android.view.ViewGroup container, Bundle state) {
        View list = super.onCreateView(inflater, container, state);
        android.widget.LinearLayout screen = (android.widget.LinearLayout)
                inflater.inflate(R.layout.layout_settings_screen, container, false);
        ((android.widget.TextView) screen.findViewById(R.id.layout_settings_title)).setText(title());
        screen.addView(list, 1, new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        switch (page) {
            case "home_icons": restorable(screen, R.string.home_icons_reset_message, this::resetIcons); break;
            case "drawer_icons": restorable(screen, R.string.drawer_icons_reset_message, this::resetIcons); break;
            case "popup_editor": restorable(screen, R.string.popup_reset_message, this::resetPopup); break;
            case "app_widgets": restorable(screen, R.string.widget_corner_reset_message, this::resetCorners); break;
            case HOME_FOLDERS: restorable(screen, R.string.folder_reset_message, this::resetFolders); break;
            case Keys.DRAWER_FOLDERS:
                restorable(screen, R.string.drawer_folder_reset_message, this::resetDrawerFolders);
                break;
        }
        return screen;
    }

    private void restorable(View screen, int message, Runnable reset) {
        RestoreDefaults.show(screen, () -> confirmDefaults(message, reset));
    }

    @Override public void onViewCreated(View view,Bundle state) {
        super.onViewCreated(view,state);
        setDivider(null);
        SettingsSystemBars.subpage(this, view);
        SettingsScroll.restore(this,page.hashCode());
        AccentPainter.attach(getListView());
        ColorPickerTargets.rebind(getChildFragmentManager(),prefs,requireContext());
        ColorPickerTargets.rebind(getParentFragmentManager(),prefs,requireContext());
    }
    private int title() {
        switch(page) {
            case "home_grid":return R.string.home_grid_title;
            case "drawer_grid":return R.string.drawer_grid_title;
            case "system_bars":return R.string.system_bars_editor;
            case "screen_lock_method":return R.string.screen_lock_method;
            case "double_tap_wake_grant":return R.string.double_tap_wake;
            case "popup_editor":return R.string.popup_editor;
            case "app_widgets":return R.string.app_widgets;
            case "launcher_management":return R.string.launcher_management;
            case "drawer_icons":return R.string.drawer_icons;
            case "home_icons":return R.string.home_icons;
            case HOME_MISSING_ICONS: case DRAWER_MISSING_ICONS:return R.string.missing_icons_apps;
            case HOME_FOLDERS:return R.string.home_folders;
            case Keys.DRAWER_FOLDERS:return R.string.drawer_folders;
            case GESTURES:return R.string.gestures_and_input;
            default:throw new IllegalArgumentException(page);
        }
    }
    @Override public void onResume() {
        super.onResume();
        SettingsScroll.restore(this, page.hashCode());
        prefs.registerOnSharedPreferenceChangeListener(changes);
        if (themes != null) theme();
        if (awaitingAccessibility) {
            awaitingAccessibility = false;
            if (StateAccessibilityService.isRunning()) selectAccessibility();
        }
        // The system can deliver the administrator result while our preference listener is paused.
        if ("screen_lock_method".equals(page)) {
            refreshChecks(getPreferenceScreen());
            refreshWake();
            // A grant from a computer is seen only here: the setting follows the switch then
            DoubleTapWake.sync(requireContext(), "settings shown");
        }
        if ("double_tap_wake_grant".equals(page)) refreshWakeGrant();
        if (gestures != null) gestures.refresh();
        if (preview != null) preview.refresh();
        Preference home = findPreference("default_home_info");
        if (home != null) {
            int generation = ++homeGeneration;
            android.content.pm.PackageManager pm = requireContext().getApplicationContext().getPackageManager();
            catalogs.execute(() -> {
                ResolveInfo info = pm.resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
                CharSequence label = info == null ? "" : info.loadLabel(pm);
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                    if (generation == homeGeneration && isResumed()) home.setSummary(label);
                });
            });
        }
    }
    @Override public void onPause() {
        ++homeGeneration;
        SettingsScroll.keep(this, page.hashCode());
        prefs.unregisterOnSharedPreferenceChangeListener(changes);
        if (iconsChanged) {
            iconsChanged = false;
            Launcher launcher = Launcher.getLauncher();
            if (launcher != null && launcher.getModel() != null) launcher.getModel().forceReload("icon appearance changed");
        }
        super.onPause();
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        if (preview != null) preview.refresh();
        if (shapes != null) shapes.refresh();
        if (folderLayouts != null) folderLayouts.refresh();
    }

    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("preview_drawer", previewDrawer);
        state.putBoolean("awaiting_accessibility",awaitingAccessibility);
    }
    @Override public void onDestroyView() {
        ++catalogGeneration;
        if (missingIcons != null) missingIcons.close();
        if (shapes != null) shapes.dismiss();
        if (materialDialog != null) materialDialog.dismiss();
        materialDialog = null;
        popupSample = null;
        widgetSample = null;
        if (resetDialog != null) resetDialog.dismiss();
        resetDialog = null;
        if (restartDialog != null) restartDialog.dismiss();
        restartDialog = null;
        if (lockDialog != null) lockDialog.dismiss();
        lockDialog = null;
        if (gestures != null) gestures.dismiss();
        super.onDestroyView();
    }
}
