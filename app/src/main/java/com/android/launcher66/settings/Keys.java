package com.android.launcher66.settings;

public final class Keys {
    private Keys() { throw new AssertionError("No instances."); }

    public static final String PIP_REMOVED = "pip_removed";
    public static final String RECREATE = "recreate_view";
    public static final String ACCESIBILITY_SERVICE = "accesibility_service";
    public static final String USER_LAYOUT = "user_layout";
    public static final String USER_INIT_LAYOUT = "user_init_layout";
    public static final String SYSTEM_DIALOG_REASON_KEY = "reason";
    public static final String SYSTEM_DIALOG_REASON_RECENT_APPS = "recentapps";
    public static final String SYSTEM_DIALOG_REASON_HOME_KEY = "homekey";
    public static final String ALL_APPS = "all_apps";
    public static final String ALL_APPS_VISIBLE = "all_apps_visible";
    public static final String STATS_APP_FOREGROUND = "stats_app_foreground";
    public static final String UPDATE_USER_PAGE = "update_user_page";
    public static final String PIP_STARTED = "pip_started";
    public static final String LIST_OPEN = "list_open";
    public static final String LIST_CLOSE = "list_close";
    public static final String OVERVIEW_MODE_OPEN = "overview_mode_open";
    public static final String OVERVIEW_MODE_CLOSE = "overview_mode_close";
    public static final String NIGHT_MODE = "night_mode"; 
    public static final String NIGHT_MODE_LIGHTS = "night_mode_lights";
    public static final String DOWNLOAD_PERCENTAGE = "download_percentage";
    public static final String STATUSBAR = "transparent_statusbar"; // Legacy boolean, read only.
    public static final String STATUS_BAR_BACKGROUND = "status_bar_background";
    public static final String STATUS_BAR_ICONS = "status_bar_icons";
    public static final String CREATOR_FIRST = "launcher_creator_first";

    public static final String FAVORITE_CACHE = "favorite_cache";
    public static final String OAUTH_FOR_YOUTUBE_REVANCED = "oauth_for_youtube_revanced";
    public static final String YOUTUBE_REVANCED_KIDS = "youtube_revanced_kids";
    public static final String COPY_PATCH_URL = "copy_patch_url";
    public static final String DEVICE_CHIPSET = "device_chipset";
    public static final String DEVICE_CHIPSET_RULES = "device_chipset_rules";
    public static final String SPOTIFY_CLIENT_ID = "spotify_client_id";
    public static final String OAUTH_FOR_SPOTIFY = "oauth_for_spotify";
    public static final String SPOTIFY_LOGOUT = "spotify_logout";
    public static final String SPOTIFY_ACCESS_TOKEN = "spotify_access_token";
    public static final String SPOTIFY_REFRESH_TOKEN = "spotify_refresh_token";
    public static final String SPOTIFY_TOKEN_EXPIRY = "spotify_token_expiry";
    public static final String SPOTIFY_CODE_VERIFIER = "spotify_code_verifier";
    public static final String SPOTIFY_AUTH_STATE = "spotify_auth_state";
    public static final String SPOTIFY_COPY_URI = "spotify_copy_uri";
    public static final String SPOTIFY_INSTRUCTION = "spotify_instruction";
    public static final String FYT_DATA = "fyt_data"; 
    /** The music widget shows only the title and artist it has, a single one on one centred line (MusicWidgetText). */
    public static final String MUSIC_ONLY_KNOWN_TEXT = "music_only_known_text";
    /** The radio's RDS programme type before its RDS text on the music widget's second line (RadioLines). */
    public static final String MUSIC_RADIO_PTY = "music_radio_pty";
    /** The radio's station beside its RDS text on the music widget's first line, and where (RadioLines.StationPlace). */
    public static final String MUSIC_RADIO_STATION = "music_radio_station";
    public static final String MUSIC_RADIO_STATION_PLACE = "music_radio_station_place";

    public static final String DEVICE_SETTINGS = "device_settings";
    public static final String NOTIFICATION_SETTINGS = "notification_settings";
    public static final String ACCESSIBILITY_SETTINGS = "accessibility_settings";
    public static final String WALLPAPER_PICKER = "wallpaper_picker"; 
    public static final String WALLPAPER_PICKER_SOURCE = "wallpaper_picker_source"; 
    /** An OpenWeather key of the user's own; absent or not a key = the built-in one (WeatherKey). */
    public static final String OPENWEATHER_API_KEY = "openweather_api_key";
    public static final String ALL_APPS_TEXT_SIZE = "all_apps_textSize"; 
    public static final String WORKSPACE_TEXT_SIZE = "workspace_textSize";
    /**
     * "Icon text color": the colour (an opaque int) of the names under the icons of the home screen, the folders
     * and the bars; absent = white, what the layouts give (IconTextColor). The row itself keeps nothing else.
     */
    public static final String WORKSPACE_TEXT_COLOR = "workspace_text_color";
    /** "Double tap" of "Gestures and input" (GestureInput has the key of every gesture and of the Home button). */
    public static final String GESTURE_DOUBLE_TAP = "gesture_double_tap";
    /**
     * "Swipe up to open the app drawer" and "Swipe down for notifications", off by default: what the two swipes do while
     * they have no choice of their own (GestureSettings).
     */
    public static final String SWIPE_UP_APP_DRAWER = "swipe_up_app_drawer";
    public static final String SWIPE_DOWN_NOTIFICATIONS = "swipe_down_notifications";
    /** "Double-tap action", "none" (default), "lock" or "screen_off": the double tap while it has no choice of its own. */
    public static final String DOUBLE_TAP_ACTION = "double_tap_action";
    /**
     * "Allow screen lock" ("Screen lock method"): whether a gesture may lock the screen. Off by default (a unit
     * without buttons may not turn its screen on again); unset, it is on for an install that already locks with a
     * double tap (DoubleTapActions.lockAllowed).
     */
    public static final String DOUBLE_TAP_LOCK_ALLOWED = "double_tap_lock_allowed";
    /**
     * "Double tap to wake" ("Screen lock method"): Settings.Secure double_tap_to_wake on (DoubleTapWake). Unset, it is
     * on for a FYT unit only (DoubleTapWakePlan.defaultOn).
     */
    public static final String DOUBLE_TAP_WAKE = "double_tap_wake";
    /** Set while double_tap_to_wake is the launcher's "1", so that only that value is ever put back (DoubleTapWake). */
    public static final String DOUBLE_TAP_WAKE_WRITTEN = "double_tap_wake_written";
    /** double_tap_to_wake before the launcher wrote it; absent when it was not set. */
    public static final String DOUBLE_TAP_WAKE_ORIGINAL = "double_tap_wake_original";
    /** "Follow home screen grid inside folders": the folder has the home screen's columns (FolderGrid), off by default. */
    public static final String FOLDER_FOLLOW_GRID = "folder_follow_grid";
    /** "Freeform widgets": widgets at the pixels the user puts them, not in cells (FreeformWidgets), off by default. */
    public static final String WIDGET_FREEFORM = "widget_freeform";
    /** "Allow widgets to overlap": widgets take no cells and lie over other items (FreeformWidgets.overlapOn), off by default. */
    public static final String WIDGET_OVERLAP = "widget_overlap";
    /** "App widgets: Corner radius" in dp (HomeWidgetCorners); not stored while the widgets keep their own corners. */
    public static final String WIDGET_CORNER_RADIUS = "widget_corner_radius";
    /**
     * "App drawer" (a creator setting): the cells of its pages along the long and the short edge of the screen (AppsGrid),
     * the rows and the columns of the sliders that set them, the colour of the names (IconTextColor.drawer), the search
     * bar, the scrolling direction and the row of the tabs.
     */
    public static final String ALL_APPS_GRID_LONG = "all_apps_grid_long";
    public static final String ALL_APPS_GRID_SHORT = "all_apps_grid_short";
    public static final String ALL_APPS_GRID_ROWS = "all_apps_grid_rows";
    public static final String ALL_APPS_GRID_COLUMNS = "all_apps_grid_columns";
    public static final String ALL_APPS_TEXT_COLOR = "all_apps_text_color";
    public static final String ALL_APPS_SEARCH = "all_apps_search";
    public static final String ALL_APPS_SCROLL = "all_apps_scroll";
    public static final String DRAWER_TABS = "drawer_tabs";
    public static final String DRAWER_FOLDERS = "drawer_folders";
    public static final String DRAWER_FOLDER_GRID = "drawer_folder_follow_grid";
    public static final String DRAWER_FOLDERS_BACKGROUND = "drawer_folders_selected_background";
    /** Where the drawer's strip of tabs is: "top" (the default) or "bottom" (the tab creator, DrawerTabsFragment). */
    public static final String DRAWER_TAB_BAR_POSITION = "drawer_tab_bar_position";
    /**
     * "Always open the main tab" (the tab creator, DrawerTabsFragment; off by default): the drawer opens on the main tab
     * each time; off, on the first tab of the list (DrawerTabs.openingTab, the owner, 2026-12-03).
     */
    public static final String DRAWER_OPEN_ON_MAIN = "drawer_open_on_main";
    /** Home with the drawer open goes back to the page it was opened from (DrawerHomeRule; on by default). */
    public static final String DRAWER_HOME_RETURN = "drawer_home_return";
    /** "App drawer: Infinite scroll": the pages, or the tabs, go on from the last one to the first; off by default. */
    public static final String DRAWER_INFINITE_SCROLL = "drawer_infinite_scroll";
    /** "App drawer: Scroll bar": the letters at the edge of the vertical list (AppsVerticalView), on by default. */
    public static final String DRAWER_SCROLLBAR = "drawer_scrollbar";
    /** "Update reminder" of the first settings screen, and "Turn off" in the notice itself (UpdateNotice). */
    public static final String UPDATE_NOTICE = "update_notice";
    /** "Suggest as default launcher" in "Launcher management" (HomeAppPrompt). */
    public static final String HOME_APP_PROMPT = "home_app_prompt";
    /** Home in the settings goes back to the page they were opened from (SettingsHomeReturn; on by default). */
    public static final String SETTINGS_HOME_RETURN = "settings_home_return";
    /** What the Home button does on the home screen (GestureInput.HOME_BUTTON, a GestureChoice); without it, nothing new. */
    public static final String INPUT_HOME = "input_home";
    /** "Start page comes first": Home runs its action only on the start page (HomeButtonRule; on by default). */
    public static final String HOME_START_PAGE_FIRST = "home_start_page_first";
    /**
     * "Page indicator" of "Home screen layout" (HomePageIndicator, PageIndicatorLook): the switch, off by default, and what
     * its dialog and the screen of its place store: a PageIndicatorStyle's id, per cent, the share of the way down the
     * screen (absent until it is moved), the place in the container (PageIndicatorGeometry.Align) and an ARGB colour
     * (absent until one is chosen).
     */
    public static final String PAGE_INDICATOR = "home_page_indicator";
    public static final String PAGE_INDICATOR_STYLE = "home_page_indicator_style";
    public static final String PAGE_INDICATOR_SIZE = "home_page_indicator_size";
    public static final String PAGE_INDICATOR_PLACE = "home_page_indicator_place";
    public static final String PAGE_INDICATOR_ALIGN = "home_page_indicator_align";
    public static final String PAGE_INDICATOR_COLOR = "home_page_indicator_color";
    /**
     * "Notification badges" (BadgeModel, BadgeStyle): the settings of the number of notifications on an icon. They are
     * the launcher's own, not the creator's (CreatorKeys has none of them): they work with the stock layout too.
     */
    /** The row of "Home screen layout" that opens the screen of the badges (NotificationBadgesFragment). */
    public static final String NOTIFICATION_BADGES = "notification_badges";
    /** "Apply for horizontal bar" / "Apply for vertical bar" under Icon shape: the bars' icons take the shape too */
    public static final String ICON_SHAPE_HORIZONTAL_BAR = "icon_shape_horizontal_bar";
    public static final String ICON_SHAPE_VERTICAL_BAR = "icon_shape_vertical_bar";
    /** "Reshape legacy icons" under Icon shape: legacy (not adaptive) icons take the shape too (LegacyIcons) */
    public static final String ICON_RESHAPE_LEGACY = "icon_reshape_legacy";
    public static final String BADGES_ENABLED = "badges_enabled";
    /** The rows of the badge screen that have no value of their own. */
    public static final String BADGES_PREVIEW = "badges_preview";
    public static final String BADGES_POSITION = "badges_position";
    /** The badge's height, per cent of the seen icon (15..35, 25 by default); "badges_size" (small, medium, large) before. */
    public static final String BADGES_SIZE_TITLE = "badges_size_title";
    public static final String BADGES_SIZE_PERCENT = "badges_size_percent";
    public static final String BADGES_CORNER_TITLE = "badges_corner_title";
    public static final String BADGES_CORNER = "badges_corner";
    public static final String BADGES_OFFSET_TITLE = "badges_offset_title";
    public static final String BADGES_OFFSET = "badges_offset";
    /** One colour of the badge for every place, before each had its own (BadgePlace); only read, and given to the places. */
    public static final String BADGES_COLOR = "badges_color";
    public static final String BADGES_OUTLINE = "badges_outline";
    public static final String DISPLAY_BADGES_HORIZONTAL = "display_badges_horizontal";
    public static final String DISPLAY_BADGES_VERTICAL = "display_badges_vertical";
    /**
     * "Notifications in popup menu" (round 35, on by default): the item menu of a long press shows the app's notifications.
     * Only with the badges on (the owner, 2026-12-03); BadgeModel keeps the notifications only then.
     */
    public static final String BADGES_POPUP_NOTIFICATIONS = "badges_popup_notifications";
    /** Before it was split into LAUNCHER_HOME_WAKE and LAUNCHER_HOME_COLD_START; only migrated. */
    public static final String LAUNCHER_HOME = "launcher_home";
    public static final String LAUNCHER_HOME_WAKE = "launcher_home_wake";
    public static final String LAUNCHER_HOME_COLD_START = "launcher_home_cold_start";
    public static final String COLD_START_LAST_APP_DELAY = "cold_start_last_app_delay";
    public static final String AUTOSTART_APPS = "autostart_apps";
    public static final String AUTOSTART_APPS_BY_BOOT_COMPLETED = "autostart_apps_by_boot_completed";
    /** "Start on wake": the row that opens the list of apps started after each wake. */
    public static final String WAKE_AUTOSTART_APPS = "wake_autostart_apps";
    public static final String DEFAULT_WALLPAPERS = "default_wallpapers";
    public static final String SAVE_DAY_WALLPAPER = "save_day_wallpaper";    
    public static final String SAVE_NIGHT_WALLPAPER = "save_night_wallpaper";
    public static final String BRIGHTNESS_PREF = "brightness";
    public static final String DAY_SEEK_BAR = "day_seek_bar";
    public static final String NIGHT_SEEK_BAR = "night_seek_bar";
    public static final String SUNRISE_CORRECTION = "sunrise_correction";
    public static final String SUNSET_CORRECTION = "sunset_correction";
    public static final String RESET_NIGHT_MODE = "reset_night_mode";
    public static final String LOGCAT_LOCATIONS_INFO = "logcat_locations_info";
    public static final String LOGCAT_SERVICE = "logcat_service";
    public static final String LOGCAT_FULL = "logcat_full";
    public static final String BOOT_LOGCAT = "boot_logcat";
    public static final String LOGCAT_SERVICE_WAKE = "logcat_service_wake";
    public static final String LOGCAT_SERVICE_RUN = "logcat_service_run";
    /** Where the user left the stop logcat button, see LogcatStopButton. */
    public static final String LOGCAT_STOP_X = "logcat_stop_button_x";
    public static final String LOGCAT_STOP_Y = "logcat_stop_button_y";
    public static final String LOGCAT_STOP_SAVED = "logcat_stop_button_saved";
    public static final String LOGCAT_SERVICE_TIMEOUT = "logcat_service_timeout";
    public static final String APP_VERSION_UPDATE = "app_version_update";
    public static final String SHIZUKU_DOWNLOAD = "shizuku_download";

    public static final String DISPLAY_PIP = "display_pip";
    public static final String USER_DATE = "user_date";
    public static final String HOME_MUSIC_LAYOUT = "home_music_layout";
    public static final String HOME_MUSIC_OUTER_X = "home_music_outer_x";
    public static final String HOME_MUSIC_OUTER_Y = "home_music_outer_y";
    public static final String HOME_MUSIC_SPLIT_MARGINS = "home_music_split_margins";
    public static final String HOME_MUSIC_OUTER_LEFT = "home_music_outer_left";
    public static final String HOME_MUSIC_OUTER_RIGHT = "home_music_outer_right";
    public static final String HOME_MUSIC_OUTER_TOP = "home_music_outer_top";
    public static final String HOME_MUSIC_OUTER_BOTTOM = "home_music_outer_bottom";
    public static final String HOME_MUSIC_INNER = "home_music_inner";
    public static final String HOME_MUSIC_LINE_MODE = "home_music_line_mode";
    public static final String HOME_MUSIC_CLICK = "home_music_click";
    public static final String HOME_MUSIC_LONG_CLICK = "home_music_long_click";
    public static final String HOME_MUSIC_FIT_TITLE = "home_music_fit_title";
    public static final String HOME_MUSIC_FIT_ARTIST = "home_music_fit_artist";

    public static final String HOME_RADIO_LAYOUT = "home_radio_layout";
    public static final String HOME_RADIO_OUTER_X = "home_radio_outer_x";
    public static final String HOME_RADIO_OUTER_Y = "home_radio_outer_y";
    public static final String HOME_RADIO_SPLIT_MARGINS = "home_radio_split_margins";
    public static final String HOME_RADIO_OUTER_LEFT = "home_radio_outer_left";
    public static final String HOME_RADIO_OUTER_RIGHT = "home_radio_outer_right";
    public static final String HOME_RADIO_OUTER_TOP = "home_radio_outer_top";
    public static final String HOME_RADIO_OUTER_BOTTOM = "home_radio_outer_bottom";
    public static final String HOME_RADIO_INNER = "home_radio_inner";
    public static final String HOME_RADIO_CLICK = "home_radio_click";
    public static final String HOME_RADIO_LONG_CLICK = "home_radio_long_click";
    public static final String HOME_RADIO_FIT_BAND = "home_radio_fit_band";
    public static final String HOME_RADIO_FIT_FREQUENCY = "home_radio_fit_frequency";
    public static final String HOME_RADIO_FIT_UNIT = "home_radio_fit_unit";
    public static final String HOME_DATE_LAYOUT = "home_date_layout";
    public static final String HOME_DATE_OUTER_X = "home_date_outer_x";
    public static final String HOME_DATE_OUTER_Y = "home_date_outer_y";
    public static final String HOME_DATE_SPLIT_MARGINS = "home_date_split_margins";
    public static final String HOME_DATE_OUTER_LEFT = "home_date_outer_left";
    public static final String HOME_DATE_OUTER_RIGHT = "home_date_outer_right";
    public static final String HOME_DATE_OUTER_TOP = "home_date_outer_top";
    public static final String HOME_DATE_OUTER_BOTTOM = "home_date_outer_bottom";
    public static final String HOME_DATE_INNER = "home_date_inner";
    public static final String HOME_DATE_FORMAT = "home_date_format";
    public static final String HOME_WEEKDAY_FORMAT = "home_weekday_format";
    public static final String HOME_TIME_FORMAT = "home_time_format";
    public static final String USER_MUSIC = "user_music";
    public static final String USER_RADIO = "user_radio";
    /** "Estimate below the car's threshold" (Fuel statistics, a creator setting, off by default): FuelModel.setEstimateOn. */
    public static final String FUEL_ESTIMATE = "fuel_estimate";
    public static final String USER_STATS = "user_stats";
    public static final String STATS_DISPLAY = "stats_display";
    public static final String DATE_SCREEN = "date_screen";
    public static final String MUSIC_SCREEN = "music_screen";
    public static final String RADIO_SCREEN = "radio_screen";
    public static final String STATS_SCREEN = "stats_screen";
    public static final String STATS_WIDTH = "stats_width";
    /** The text size (px, float) of the statistics window, the same in its three sizes, worked out once. */
    public static final String STATS_FONT_PX = "stats_font_px";
    /** The width (px, int) of the large and the medium statistics window, worked out once. */
    public static final String STATS_WIDTH_LARGE_PX = "stats_width_large_px";
    public static final String STATS_WIDTH_MEDIUM_PX = "stats_width_medium_px";
    /** What the three values above were worked out for (language, screen, font scale); they change with it. */
    public static final String STATS_GEOMETRY_TAG = "stats_geometry_tag";
    public static final String STATS_WIDTH_SELECTOR = "stats_width_selector";
    public static final String STATS_CODES = "stats_codes";
    /** The canbus code of the speed for the fuel estimate; "0" or none = the code reader's, else the GPS. */
    public static final String SPEED_CODE = "speed_code_int";
    public static final String MAIN_SCREEN_STATS = "main_screen_stats";
    /** The row "Statistics text color"; the colour is stored as text under "stats_color". */
    public static final String COLOR_PICKER = "color_picker";
    /** The row "Choose background for statistics"; it stores nothing itself. */
    public static final String STATS_BACKGROUND = "choose_stats_background";
    /**
     * The background of the statistics window: BackgroundChoice.NONE (also when nothing is stored), a picture,
     * or BackgroundChoice.CUSTOM with the colour below (an int, ARGB), as for the widgets and the bars.
     */
    public static final String STATS_SELECTED_BACKGROUND = "stats_selected_background";
    public static final String STATS_CUSTOM_BACKGROUND_COLOR = "stats_custom_background_color";
    /**
     * The old settings of that background (three switches, a colour and its transparency). Read only once, at
     * the start, to become the choice above (StatsBackgroundMigration); nothing else may read them.
     */
    public static final String STATS_BG = "stats_bg";
    /** boolean: we raised maximum_obscuring_opacity_for_touch for the stats window (StatsOverlayAlpha) */
    public static final String STATS_OBSCURING_RAISED = "stats_obscuring_raised";
    /** String: the limit before we raised it; no key = the setting did not exist */
    public static final String STATS_OBSCURING_ORIGINAL = "stats_obscuring_original";
    public static final String BG_DRAWABLE = "bg_drawable";
    public static final String BG_COLOR = "bg_color";
    public static final String BG_STATS_COLOR = "bg_stats_color";
    public static final String ALPHA_SEEK_BAR = "alpha_seek_bar";
    public static final String APP_LIST = "app_list";
    public static final String APP_STATS_WIDTH = "app_stats_width";
    public static final String APP_STATS_WIDTH_SELECTOR = "app_stats_width_selector";
    public static final String APP_STATS_COORDINATES = "app_stats_coordinates";
    public static final String DISPLAY_CANBUS_READER = "display_canbus_reader";
    public static final String CODES_GUIDE = "codes_guide";
    public static final String SKIP_CODES = "skip_codes";
    public static final String CANBUS_LIBRARY_IMPORT = "canbus_library_import";
    public static final String CANBUS_LIBRARY_EXPORT = "canbus_library_export";
    public static final String CANBUS_LIBRARY_RESET = "canbus_library_reset";
    public static final String EXTRA_STATS_CODES = "extra_stats_codes";
    /** The car's mass (kg) and engine displacement (cm³) for the estimate of the consumption; the names of their fields. */
    public static final String VEHICLE_MASS = "vehicle_mass_code_int";
    public static final String ENGINE_DISPLACEMENT = "engine_displacement_code_int";
    public static final String CMD_INT = "cmdInt_code_int";
    public static final String CMD_ARR = "cmdArr_code_int";
    public static final String CODE_INSPECTOR = "code_inspector";
    public static final String CODE_INSPECTOR_DATA = "code_inspector_data";
    public static final String SKIP_ZERO_CODES = "skip_zero_codes";
    public static final String CODE_INSPECTOR_TIMEOUT = "code_inspector_timeout";
    /** Per car (+ car id): the state of the automatic code check, see CanbusAutoCheckPolicy. */
    public static final String CANBUS_AUTO_CHECK_PREFIX = "canbus_auto_check_";
    /** Per car (+ car id): the fuel and range codes the automatic check found, see AutoCodes. */
    public static final String AUTO_CODES_PREFIX = "auto_codes_";
    // The horizontal and vertical bars were the bottom bar and the left bar: the stored values of their
    // preferences are those former names (users' data), only the names in the code changed.
    public static final String VERTICAL_BAR = "left_bar";
    /** The album cover is not shown in the widget bar and the title, artist and buttons take its room. */
    public static final String WIDGET_BAR_NO_COVER = "widget_bar_no_cover";
    /** The date is not shown in the widget bar (the check box of the order screen, BarOrderFragment). */
    public static final String WIDGET_BAR_NO_DATE = "widget_bar_no_date";
    /** The weather is not shown in the widget bar (the check box of the order screen). */
    public static final String WIDGET_BAR_NO_WEATHER = "widget_bar_no_weather";
    /** The widget bar shows no apps list, its room to the widgets; only with the widget bar (WidgetBarPlan). */
    public static final String WIDGET_BAR_NO_APPS = "widget_bar_no_apps";
    /** The widget bar's apps list as wide as its icons, its room to the widgets (WidgetBarPlan). */
    public static final String WIDGET_BAR_FIT_APPS = "widget_bar_fit_apps";
    /**
     * The buttons of the bar's music widget are beside the title and artist (on), or below them as usual (off). Nothing
     * sets it any more: it counts until the user arranges the widget (BAR_MUSIC_LAYOUT).
     */
    public static final String WIDGET_BAR_BUTTONS_BESIDE = "widget_bar_buttons_beside";
    /**
     * Old boolean (one line "artist - title"); migrated to WIDGET_BAR_LINE_MODE, once, by
     * LauncherApplication.
     */
    public static final String WIDGET_BAR_ONE_LINE = "widget_bar_one_line";
    /**
     * How the music widget of the bar writes the title and the artist: "two" (the title above the
     * artist), "artist_title" or "title_artist" (one line); see WidgetBarLines.
     */
    public static final String WIDGET_BAR_LINE_MODE = "widget_bar_line_mode";
    /** The buttons of the bar's music widget are in one row of four, or in two rows of two (BarMusicBox.oneRow). */
    public static final String WIDGET_BAR_BUTTONS_ONE_LINE = "widget_bar_buttons_one_line";
    public static final String WIDGETS_BACKGROUND = "choose_widgets_background";
    public static final String BAR_BACKGROUND = "choose_bar_background";
    public static final String WIDGETS_SELECTED_BACKGROUND = "widgets_selected_background";
    public static final String BAR_SELECTED_BACKGROUND = "bar_selected_background";
    public static final String VERTICAL_BAR_BACKGROUND = "choose_vertical_bar_background";
    public static final String VERTICAL_BAR_SELECTED_BACKGROUND = "vertical_bar_selected_background";
    /** "Choose background for folders": the open folder's own background (BarBackground.folders). */
    public static final String FOLDERS_BACKGROUND = "choose_folders_background";
    public static final String FOLDERS_SELECTED_BACKGROUND = "folders_selected_background";
    /**
     * The user's own background colour of each component, with its transparency (an int, ARGB). Stored beside the
     * choice and never shared: BackgroundChoice.colorKey() gives exactly these names from the keys above.
     */
    public static final String WIDGETS_CUSTOM_BACKGROUND_COLOR = "widgets_custom_background_color";
    public static final String BAR_CUSTOM_BACKGROUND_COLOR = "bar_custom_background_color";
    public static final String VERTICAL_BAR_CUSTOM_BACKGROUND_COLOR = "vertical_bar_custom_background_color";
    public static final String FOLDERS_CUSTOM_BACKGROUND_COLOR = "folders_custom_background_color";
    /**
     * The old on/off settings of the text and button colour ("Black" / "White"). Read only once, at the start,
     * to become the colours below (LauncherApplication); nothing else may read them.
     */
    public static final String BLACK_BAR = "black_bar";
    public static final String BLACK_WIDGETS = "black_widgets";
    /**
     * "Widget text and button color" and "Horizontal bar text and button color": an opaque colour (an int, ARGB).
     * No value means no tint, the look the views have by themselves (WidgetStyler.widgetsTint / barTint).
     */
    public static final String WIDGETS_TINT_COLOR = "widgets_tint_color";
    public static final String BAR_TINT_COLOR = "bar_tint_color";
    /** The rows of the settings that open the colour picker for the two colours above; they store nothing. */
    public static final String WIDGETS_TINT = "choose_widgets_tint";
    public static final String BAR_TINT = "choose_bar_tint";
    public static final String START_PAGE = "start_page";
    /** Cells along the long and the short edge of the screen (WorkspaceGrid); absent = ten by six. */
    public static final String WORKSPACE_GRID_LONG = "workspace_grid_long";
    public static final String WORKSPACE_GRID_SHORT = "workspace_grid_short";
    /** The grids the items of the home screen were last arranged for, per orientation (WorkspaceGrid.arrangedFor). */
    public static final String WORKSPACE_GRID_ARRANGED_LANDSCAPE = "workspace_grid_arranged_landscape";
    public static final String WORKSPACE_GRID_ARRANGED_PORTRAIT = "workspace_grid_arranged_portrait";
    public static final String LAYOUT_MARGIN = "layout_margin";
    /** The horizontal bar is on every page of the home screen, not only on the first (HorizontalBarPlacement). */
    /** The horizontal bar is at the top of the screen (the stored key is new, it has no former name). */
    public static final String HORIZONTAL_BAR_TOP = "horizontal_bar_top";
    /** The auto-hide handle is on the right edge of the screen (opened with a swipe to the left). */
    public static final String EDGE_HANDLE_RIGHT = "edge_handle_right";
    /** The vertical bar is at the right edge of the screen. */
    public static final String VERTICAL_BAR_RIGHT = "vertical_bar_right";
    /** The vertical bar is on every page of the home screen, not only on the first (VerticalBarPlacement). */
    public static final String VERTICAL_BAR_EVERY_PAGE = "vertical_bar_every_page";
    /** "Display horizontal bar" (a creator setting, true by default): off, the user layout has no horizontal bar. */
    public static final String DISPLAY_HORIZONTAL_BAR = "display_horizontal_bar";
    /** The app drawer button is not shown (the check box of the order screen; WidgetBarLayout.hidden). */
    public static final String HORIZONTAL_BAR_NO_DRAWER = "horizontal_bar_no_drawer";
    /** The music widget is not shown in the widget bar (the check box of the order screen). */
    public static final String WIDGET_BAR_NO_MUSIC = "widget_bar_no_music";
    public static final String HORIZONTAL_BAR_EVERY_PAGE = "bottom_bar_every_page";
    /** The box of the first page last measured, "WIDTHxHEIGHT", per orientation (HorizontalBarDimensions). */
    public static final String BAR_ROOT_BOX_PORTRAIT = "bar_root_box_portrait";
    public static final String BAR_ROOT_BOX_LANDSCAPE = "bar_root_box_landscape";
    public static final String AUTO_HIDE_HORIZONTAL_BAR = "auto_hide_bottom_bar";
    public static final String AUTO_HIDE_TIMEOUT = "auto_hide_timeout";
    /**
     * "System bars", under "Show notification bar" switched off: how long a status bar a swipe showed stays, in seconds
     * (SystemBarRules.hideDelayMs), from the slider of the same range as {@link #AUTO_HIDE_TIMEOUT}.
     */
    public static final String STATUS_BAR_HIDE_TIMEOUT = "status_bar_hide_timeout";
    /** The time {@link #STATUS_BAR_HIDE_TIMEOUT} has before the user moves the slider: the 3 s it always was. */
    public static final int STATUS_BAR_HIDE_TIMEOUT_DEFAULT = 3;
    public static final String RESIZABLE_HORIZONTAL_BAR = "resizable_bottom_bar";
    public static final String HORIZONTAL_BAR_HEIGHT = "bottom_bar_height"; 
    public static final String HORIZONTAL_BAR_HEIGHT_PORT = "bottom_bar_height_port";
    public static final String HORIZONTAL_BAR_HEIGHT_LAND = "bottom_bar_height_land";
    /** "Resizable vertical bar": the width of the vertical bar follows the slider (VerticalBarDimensions). */
    public static final String RESIZABLE_VERTICAL_BAR = "resizable_vertical_bar";
    /** The slider's own key; nothing is stored under it, the share goes to the per-orientation keys. */
    public static final String VERTICAL_BAR_WIDTH = "vertical_bar_width";
    /** The width of the vertical bar as a share of the screen's longer edge, per orientation. */
    public static final String VERTICAL_BAR_WIDTH_PORT = "vertical_bar_width_port";
    public static final String VERTICAL_BAR_WIDTH_LAND = "vertical_bar_width_land";
    /** The sliders of the number of app icons on the bars; nothing is stored under these two (BarIconCount). */
    public static final String HORIZONTAL_BAR_ICONS = "horizontal_bar_icons";
    public static final String VERTICAL_BAR_ICONS = "vertical_bar_icons";
    /** The number of app icons the user chose for a bar, per orientation; absent = as many as fit. */
    public static final String HORIZONTAL_BAR_ICONS_PORT = "horizontal_bar_icons_port";
    public static final String HORIZONTAL_BAR_ICONS_LAND = "horizontal_bar_icons_land";
    public static final String VERTICAL_BAR_ICONS_PORT = "vertical_bar_icons_port";
    public static final String VERTICAL_BAR_ICONS_LAND = "vertical_bar_icons_land";
    /** The row that opens the dialog of the horizontal bar's order; nothing is stored under it (BarOrderDialog). */
    public static final String HORIZONTAL_BAR_ORDER = "horizontal_bar_order";
    public static final String BAR_DATE_WIDGET = "bar_date_widget";
    /** The row that opens the page of the bar's music widget (BarMusicFragment); nothing is stored under it. */
    public static final String BAR_MUSIC_WIDGET = "bar_music_widget";
    /** The gestures of the bar's music widget (BarMusicActions). */
    public static final String BAR_MUSIC_CLICK = "bar_music_click";
    public static final String BAR_MUSIC_LONG_CLICK = "bar_music_long_click";
    /** Where its elements are (BarMusicLayout); absent = the usual arrangement (MusicWidgetPlan). */
    public static final String BAR_MUSIC_LAYOUT = "bar_music_layout";
    /** The margins of its editor, as of the home widgets' (HomeWidgetFragment.KeysForLayout). */
    public static final String BAR_MUSIC_OUTER_X = "bar_music_outer_x";
    public static final String BAR_MUSIC_OUTER_Y = "bar_music_outer_y";
    public static final String BAR_MUSIC_SPLIT_MARGINS = "bar_music_split_margins";
    public static final String BAR_MUSIC_OUTER_LEFT = "bar_music_outer_left";
    public static final String BAR_MUSIC_OUTER_RIGHT = "bar_music_outer_right";
    public static final String BAR_MUSIC_OUTER_TOP = "bar_music_outer_top";
    public static final String BAR_MUSIC_OUTER_BOTTOM = "bar_music_outer_bottom";
    public static final String BAR_MUSIC_INNER = "bar_music_inner";
    /** Its texts as large as shows them whole; off, they have the usual size and scroll. */
    public static final String BAR_MUSIC_FIT_TITLE = "bar_music_fit_title";
    public static final String BAR_MUSIC_FIT_ARTIST = "bar_music_fit_artist";
    /** The row that opens the bar's "Weather widget" (BarWeatherFragment); what its page stores follows. */
    public static final String BAR_WEATHER_WIDGET = "bar_weather_widget";
    /** The elements of the bar's weather widget from top to bottom, a hidden one with a minus (BarWeather). */
    public static final String BAR_WEATHER_ORDER = "bar_weather_order";
    /** "City and temperature in one line", on by default. */
    public static final String BAR_WEATHER_ONE_LINE = "bar_weather_one_line";
    public static final String BAR_WEATHER_FIT_CONDITIONS = "bar_weather_fit_conditions";
    public static final String BAR_WEATHER_FIT_CITY = "bar_weather_fit_city";
    public static final String BAR_WEATHER_FIT_TEMPERATURE = "bar_weather_fit_temperature";
    public static final String BAR_WEATHER_CLICK = "bar_weather_click";
    public static final String BAR_WEATHER_LONG_CLICK = "bar_weather_long_click";
    public static final String BAR_DATE_LINES = "bar_date_lines";
    public static final String BAR_DATE_FORMAT = "bar_date_format";
    public static final String BAR_WEEKDAY_FORMAT = "bar_weekday_format";
    public static final String BAR_TIME_FORMAT = "bar_time_format";
    /** The order of the horizontal bar's elements, per orientation (BarOrder.format); absent = the default order. */
    public static final String HORIZONTAL_BAR_ORDER_PORT = "horizontal_bar_order_port";
    public static final String HORIZONTAL_BAR_ORDER_LAND = "horizontal_bar_order_land";
    /**
     * The date's "hide" option in portrait. The date is off by default in portrait only (BarShares.hiddenByDefault),
     * so its option is stored apart for the two orientations: Keys.WIDGET_BAR_NO_DATE is the landscape one.
     */
    public static final String NO_DATE_PORT = "widget_bar_no_date_port";
    /** Keys for elements of the bar whose widths have been manually changed. */
    public static final String DRAWER_LAND_WIDTH = "drawer_land_width";
    public static final String DRAWER_PORT_WIDTH = "drawer_port_width";
    public static final String APPS_LAND_WIDTH = "apps_land_width";
    public static final String APPS_PORT_WIDTH = "apps_port_width";
    public static final String MUSIC_LAND_WIDTH = "music_land_width";
    public static final String MUSIC_PORT_WIDTH = "music_port_width";
    public static final String DATE_LAND_WIDTH = "date_land_width";
    public static final String DATE_PORT_WIDTH = "date_port_width";
    public static final String WEATHER_LAND_WIDTH = "weather_land_width";
    public static final String WEATHER_PORT_WIDTH = "weather_port_width";

    public static final String PIP_DUAL = "pip_dual";
    public static final String PIP_FIRST = "pip_first";
    public static final String PIP_SECOND = "pip_second";
    public static final String PIP_THIRD = "pip_third";
    public static final String PIP_FOURTH = "pip_fourth";
    public static final String RESTART_PIP = "restart_pip";
    public static final String PIP_DUAL_KEY = "pipDual";
    public static final String PIP_FIRST_KEY = "pipFirst";
    public static final String PIP_SECOND_KEY = "pipSecond";
    public static final String PIP_THIRD_KEY = "pipThird";
    public static final String PIP_FOURTH_KEY = "pipFourth";
    public static final String PIP_FIRST_MODE  = "pip_first_mode";
    public static final String PIP_SECOND_MODE = "pip_second_mode";
    public static final String PIP_THIRD_MODE  = "pip_third_mode";
    public static final String PIP_FOURTH_MODE = "pip_fourth_mode";
    public static final String PIP_DUAL_SCREEN = "pip_dual_screen"; 
    public static final String PIP_FIRST_SCREEN = "pip_first_screen"; 
    public static final String PIP_SECOND_SCREEN = "pip_second_screen"; 
    public static final String PIP_THIRD_SCREEN = "pip_third_screen"; 
    public static final String PIP_FOURTH_SCREEN = "pip_fourth_screen"; 
    public static final String PINNED_PIP_SCREEN = "pinned_pip_screen";
    public static final String PIP_FIRST_PACKAGE = "pip_first_package";
    public static final String PIP_SECOND_PACKAGE = "pip_second_package";
    public static final String PIP_THIRD_PACKAGE = "pip_third_package";
    public static final String PIP_FOURTH_PACKAGE = "pip_fourth_package";
    public static final String FAB_OVERLAY_BUTTON = "fab_overlay_button";
    public static final String FAB_OVERLAY_BUTTON_LEFT = "fab_overlay_button_left";
    public static final String FAB_OVERLAY_BUTTON_RIGHT = "fab_overlay_button_right";
    public static final String BLOCK_FLOATING_BUTTON = "block_floating_button";
    public static final String EXTENDED_DIVIDER = "extended_divider";
    /** Old boolean (true = icon colour, false = night mode); migrated to COVER_SPLASH_MODE. */
    public static final String COVER_SPLASH = "cover_splash";
    public static final String COVER_SPLASH_MODE = "cover_splash_mode";
    public static final String COVER_SPLASH_ICON = "icon";
    public static final String COVER_SPLASH_NIGHT_MODE = "night_mode";
    public static final String COVER_SPLASH_BLACK = "black";
    public static final String COVER_SPLASH_TRANSPARENT = "transparent";
    public static final String SWIPE_DETECTOR = "swipe_detector";

    public static final String RECYCLER_APP = "recycler_app";
    public static final String RECYCLER_APP_MAP = "recycler_app_map";
    public static final String ALLAPPS = "ALLAPPS";
    public static final String FUELSTATS = "FUELSTATS";

    public static final String KEY_FAB_X = "fab_x";
    public static final String KEY_FAB_Y = "fab_y";
    public static final String KEY_POSITION_SAVED = "position_saved";
    public static final String KEY_FAB_X_LEFT = "fab_x_left";
    public static final String KEY_FAB_Y_LEFT = "fab_y_left";
    public static final String KEY_POSITION_SAVED_LEFT = "position_saved_left";
    public static final String KEY_FAB_X_RIGHT = "fab_x_right";
    public static final String KEY_FAB_Y_RIGHT = "fab_y_right";
    public static final String KEY_POSITION_SAVED_RIGHT = "position_saved_right";
    /** The note about com.syu.media's screen (syu_media_favorite_note) has been shown once, ever. */
    public static final String SYU_MEDIA_FAVORITE_NOTE_SHOWN = "syu_media_favorite_note_shown";
    public static final String SHOW_FAB = "show_fab";
    public static final String HIDE_FAB = "hide_fab";
}
