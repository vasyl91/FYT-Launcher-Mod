package com.android.launcher66;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * The preference keys that belong to the layout creator: every key of {@code res/xml/creator_preferences.xml}, and the
 * keys that rows of that screen store under names of their own.
 *
 * <p>With "Stock layout", the launcher reads defaults for creator keys and keeps their stored values for
 * the next switch to the user layout. {@code CreatorKeysTest} checks every row of the creator's XML.
 * Only the YouTube, Spotify and Other sections of Music widget are shared with Stock layout.
 * The music and radio editors reserve home_music_ and home_radio_ for layout, gestures and text fitting.
 *
 * <p>Some rows of the first screen ("Launcher settings") count as the creator's too ({@link #FIRST_SCREEN}, the owner,
 * 2026-12-14): "Stock layout" gets the basic look only, so those rows are hidden with it and their values are not read.
 */
public final class CreatorKeys {

    /**
     * Keys that rows of the creator's screen store under other names than their own (their own key is that of a row
     * that stores nothing, a title, a note, or a button). Each line says which row.
     */
    static final Set<String> STORED_ELSEWHERE = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            // "Rows" and "Columns": cells along the long and the short edge (GridSeekBarPreference)
            "home_margin_x", "home_margin_y", "drawer_margin_x", "drawer_margin_y", "home_icon_scale", "drawer_icon_scale",
            "home_margin_split", "home_margin_left", "home_margin_top", "home_margin_right", "home_margin_bottom",
            "home_margin_bars", "home_margin_horizontal_bar",
            "drawer_margin_split", "drawer_margin_left", "drawer_margin_top", "drawer_margin_right", "drawer_margin_bottom",
            // "System bars" (LayoutSettings), the slider of the time a status bar a swipe showed stays included
            "show_status_bar", "transparent_navigation", "transparent_statusbar", "status_bar_hide_timeout",
            "status_bar_background", "status_bar_icons",
            // Home and Drawer have separate themes. The former shared keys seed both on upgrade.
            "icon_pack", "themed_icons", "icon_shape", "icon_reshape_legacy",
            "icon_shape_horizontal_bar", "icon_shape_vertical_bar",
            "home_icon_pack", "home_themed_icons", "home_icon_variant", "home_icon_shape", "home_icon_reshape_legacy",
            "drawer_icon_pack", "drawer_themed_icons", "drawer_icon_variant", "drawer_icon_shape", "drawer_icon_reshape_legacy",
            "workspace_textSize", "all_apps_textSize", "workspace_text_color", "all_apps_text_color",
            IconTextSize.HOME_PERCENT, IconTextSize.DRAWER_PERCENT, IconLabels.HOME, IconLabels.DRAWER,
            IconPlace.HOME, IconPlace.DRAWER,
            // the closed folders of the home screen (FolderLook), on the page "Folders" (LayoutSettings)
            FolderLook.SHAPE, FolderLook.LAYOUT, FolderLook.LABEL, FolderLook.TEXT_SIZE, FolderLook.TEXT_PERCENT,
            FolderLook.TEXT_COLOR, "choose_folders_background", "folder_follow_grid",
            "workspace_grid_long", "workspace_grid_short", "all_apps_grid_long", "all_apps_grid_short",
            // the tab creator's own screen (DrawerTabsFragment): where the strip of tabs is, and whether the drawer
            // always opens on the main tab; the tabs themselves are the key of the row that opens it, drawer_tabs
            "drawer_tab_bar_position", "drawer_open_on_main",
            "drawer_folder_follow_grid", "drawer_folders_selected_background", "drawer_folders_custom_background_color",
            // the closed folders of the drawer (DrawerFolderLook), on the drawer's own page "Folders"
            DrawerFolderLook.SHAPE, DrawerFolderLook.LAYOUT, DrawerFolderLook.LABEL, DrawerFolderLook.TEXT_SIZE,
            DrawerFolderLook.TEXT_PERCENT, DrawerFolderLook.TEXT_COLOR,
            // the colour rows of "Choose background for ..." and "Set ... text and button color"
            "widgets_selected_background", "bar_selected_background", "vertical_bar_selected_background",
            "stats_selected_background",
            "widgets_custom_background_color", "bar_custom_background_color",
            "vertical_bar_custom_background_color", "stats_custom_background_color",
            "widgets_tint_color", "bar_tint_color", "folders_selected_background", "folders_custom_background_color",
            // the horizontal bar's height and the vertical bar's width, the icons on the bars, the order of the
            // horizontal bar's elements: each stored per orientation
            "bottom_bar_height_port", "bottom_bar_height_land",
            "vertical_bar_width_port", "vertical_bar_width_land",
            "horizontal_bar_icons_port", "horizontal_bar_icons_land",
            "vertical_bar_icons_port", "vertical_bar_icons_land",
            // the bar's "Music widget" (BarMusicFragment)
            "widget_bar_no_cover", "widget_bar_buttons_beside", "widget_bar_buttons_one_line", "widget_bar_line_mode",
            "bar_music_click", "bar_music_long_click", "bar_music_layout", "bar_music_outer_x", "bar_music_outer_y",
            "bar_music_split_margins", "bar_music_outer_left", "bar_music_outer_right", "bar_music_outer_top",
            "bar_music_outer_bottom", "bar_music_inner", "bar_music_fit_title", "bar_music_fit_artist",
            // the bar's "Weather widget" (BarWeatherFragment). Without the own OpenWeather key ("Stock layout" too) the
            // built-in one is used
            "bar_weather_order", "bar_weather_one_line", "bar_weather_fit_conditions", "bar_weather_fit_city",
            "bar_weather_fit_temperature", "bar_weather_click", "bar_weather_long_click", "openweather_api_key",
            // "App widgets" (LayoutSettings)
            "widget_freeform", "widget_overlap", "widget_corner_radius",
            "horizontal_bar_order_port", "horizontal_bar_order_land",
            // what each gesture and the Home button do ("Gestures and input", GestureInput)
            "gesture_swipe_up", "gesture_swipe_down", "gesture_swipe_left", "gesture_swipe_right", "gesture_double_tap",
            "gesture_double_tap_swipe_up", "gesture_double_tap_swipe_down", "gesture_two_finger_swipe_up",
            "gesture_two_finger_swipe_down", "gesture_pinch_in", "gesture_pinch_out", "gesture_rotate_counterclockwise",
            "gesture_rotate_clockwise", "input_home", "home_start_page_first",
            // what gestures did before that page, read until one has a choice of its own (GestureSettings), and the way
            // "Screen lock" locks ("Screen lock method")
            "swipe_up_app_drawer", "swipe_down_notifications", "double_tap_action", "screen_lock_method",
            // "Page indicator": what its dialog and the screen of its place store (Keys.PAGE_INDICATOR)
            "home_page_indicator_style", "home_page_indicator_size", "home_page_indicator_place",
            "home_page_indicator_align", "home_page_indicator_color",
            "home_date_click", "home_date_long_click", "home_date_fit_date", "home_date_fit_weekday", "home_date_fit_time",
            "bar_date_click", "bar_date_long_click", "bar_date_fit_date", "bar_date_fit_weekday", "bar_date_fit_time",
            "home_date_split_margins", "home_date_outer_left", "home_date_outer_right",
            "home_date_outer_top", "home_date_outer_bottom",
            "home_date_layout", "home_date_outer_x", "home_date_outer_y", "home_date_inner",
            "home_date_format", "home_weekday_format", "home_time_format",
            // Inside the bar's date widget the same lines and formats apply in either orientation.
            "bar_date_lines", "bar_date_format", "bar_weekday_format", "bar_time_format",
            // what the order screen (BarOrderFragment, "horizontal_bar_order") stores: which elements are hidden
            // (BarOrderLayout.hideKey; the date has a key of its own in portrait) and the widths the user gave the
            // elements, per orientation (BarShares.widthKey)
            "horizontal_bar_no_drawer", "widget_bar_no_apps", "widget_bar_no_music", "widget_bar_no_date",
            "widget_bar_no_date_port", "widget_bar_no_weather",
            "drawer_land_width", "drawer_port_width", "apps_land_width", "apps_port_width",
            "music_land_width", "music_port_width", "date_land_width", "date_port_width",
            "weather_land_width", "weather_port_width",
            // The page fields beside the music and radio switches belong to the user layout.
            "music_screen", "radio_screen",
            // the PiP rows (pip_dual … pip_fourth): the app each chose, how it is shown, and the page it is on
            "pip_first_package", "pip_second_package", "pip_third_package", "pip_fourth_package",
            "pip_first_mode", "pip_second_mode", "pip_third_mode", "pip_fourth_mode",
            "pip_dual_screen", "pip_first_screen", "pip_second_screen", "pip_third_screen", "pip_fourth_screen",
            "pinned_pip_screen"
    )));

    /**
     * Keys of the first screen that "Stock layout" turns off as well, with their rows hidden there (the owner,
     * 2026-12-14): "Popup menu" (its colour, corner radius
     * and actions). "Notification badges" is off
     * with the stock layout as well, but its switch is on by default, so the default cannot turn it off:
     * BadgeStyle.enabled() does.
     */
    static final Set<String> FIRST_SCREEN = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "popup_color", PopupAppearance.TEXT_COLOR, PopupMenuSize.KEY, "popup_radius",
            "popup_home_uninstall", "popup_home_store", "popup_home_close", "popup_home_relaunch", "popup_home_save",
            "popup_drawer_uninstall", "popup_drawer_store", "popup_drawer_close", "popup_drawer_relaunch",
            "popup_drawer_save"
    )));

    /**
     * Beginnings of the keys "Edit shortcut" stores for each item (ShortcutEditor: a home shortcut's name and picture by
     * its id, a drawer app's by its component). "Stock layout" shows the items' own names and pictures (the owner,
     * 2026-12-14); the edits are kept and come back with the user layout.
     */
    static final String[] ITEM_STYLE_PREFIXES = {"shortcut_style_", "drawer_style_"};

    /** The keys of the creator screen's XML, as the test finds them there (kept in step by CreatorKeysTest). */
    static final Set<String> XML_KEYS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "home_grid", "drawer_grid", "home_icons", "notification_badges", "popup_editor", "drawer_icons", "system_bars", "infinite_scroll", "home_page_indicator", "gestures_and_input",
            "start_page", "theme_accent_color", "home_folders", "app_widgets",
            "all_apps_search", "all_apps_scroll", "drawer_infinite_scroll", "drawer_scrollbar", "drawer_tabs", "drawer_folders", "drawer_home_return",
            "display_pip", "pip_dual", "pip_first", "pip_second", "pip_third", "pip_fourth",
            "restart_pip", "fab_overlay_button", "fab_overlay_button_left", "fab_overlay_button_right",
            "extended_divider", "cover_splash_mode", "swipe_detector", "user_date", "user_music", "user_radio",
            "choose_widgets_background", "choose_widgets_tint", "layout_margin", "horizontal_bar_top",
            "bottom_bar_every_page", "auto_hide_bottom_bar", "auto_hide_timeout", "edge_handle_right",
            "resizable_bottom_bar", "bottom_bar_height", "horizontal_bar_icons_title", "horizontal_bar_icons",
            "choose_bar_background", "choose_bar_tint", "horizontal_bar_order", "bar_date_widget", "bar_music_widget",
            "bar_weather_widget", "widget_bar_fit_apps", "left_bar", "vertical_bar_right", "vertical_bar_every_page",
            "resizable_vertical_bar", "vertical_bar_width", "vertical_bar_icons_title", "vertical_bar_icons",
            "choose_vertical_bar_background", "display_horizontal_bar", "user_stats", "stats_display", "stats_codes", "extra_stats_codes", "fuel_estimate",
            "main_screen_stats", "choose_stats_background", "color_picker", "app_list", "app_stats_coordinates",
            "display_canbus_reader", "codes_guide", "skip_codes", "canbus_library_import", "canbus_library_export",
            "canbus_library_reset", "code_inspector", "code_inspector_data", "skip_zero_codes",
            // the categories (app:key): they store nothing
            "home_layout_category", "widgets_category", "bars_category", "all_apps_category", "stats_category",
            "canbus_reader", "inspector_category"
    )));

    private CreatorKeys() {
    }

    /** Whether a key belongs to the layout creator. */
    public static boolean contains(String key) {
        if (key == null) return false;
        if (key.startsWith("home_music_") || key.startsWith("home_radio_")) return true;
        if (key.startsWith("home_icon_colors:") || key.startsWith("drawer_icon_colors:")) return true;
        if (key.startsWith("home_icon_missing") || key.startsWith("drawer_icon_missing")) return true;
        if (XML_KEYS.contains(key) || STORED_ELSEWHERE.contains(key) || FIRST_SCREEN.contains(key)) return true;
        for (String prefix : ITEM_STYLE_PREFIXES) {
            if (key.startsWith(prefix)) return true;
        }
        return false;
    }
}
