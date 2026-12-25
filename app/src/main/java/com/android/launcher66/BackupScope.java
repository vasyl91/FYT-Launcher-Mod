package com.android.launcher66;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * What a backup of the settings and the layout holds. Plain Java, so that the rule has a test.
 *
 * <p>The rule: everything the user set up belongs in it, and what is left out keeps the value of the device it is restored
 * on. Left out are
 * <ul>
 *   <li>what must not lie in a file that other apps can read: the sign-in of Spotify, keys and tokens, and where the user
 *       is. Any key that is named like a secret is left out, so that one added later is too ({@link #SECRET});</li>
 *   <li>what is true of one device only: its chipset, system settings that the launcher changed and their values from
 *       before, measurements, the wallpaper that is set now;</li>
 *   <li>what the launcher only remembers while it runs, the song that plays among it, and the capture of logs.</li>
 * </ul>
 */
public final class BackupScope {

    /** The default preferences, whose own name has the package in it. */
    static final String SETTINGS = "settings";
    /** The other preference files the user sets up; each belongs in the backup as a whole. */
    static final List<String> LISTS = List.of("AppStatsPrefs", "AppCachePrefs", "AppAutostartPrefs",
            "pip_window_host_prefs");

    /** Not in a key with the name of an app in it, which has a dot: a password manager's icon is no secret. */
    private static final Pattern SECRET = Pattern.compile("\\w*(token|secret|password|api_?key|verifier|auth_state)\\w*");
    private static final Set<String> LEFT_OUT = Set.of(
            "spotify_granted_scope",
            // Where the user is, and what follows from it
            "latiude", "longitude", "inChina", "sunrise", "sunset",
            // This device: found out about it, or changed in its system
            "device_chipset", "device_chipset_rules", "canbus_class", "vehicleidentify", "double_tap_wake",
            "double_tap_wake_written", "double_tap_wake_original", "stats_obscuring_raised", "stats_obscuring_original",
            "hidden_api_probe_reported", "bar_root_box_portrait", "bar_root_box_landscape",
            "wallpaperState", "wallpaperSource", "wallpaperSignature", "wallpaperId", "mAppWallPaper", "mWallPaperUpdate",
            // The state of now
            "update_user_page", "recreate_view", "sleep_timestamp", "boot_logcat", "update_notice_cycles",
            "home_app_prompt_openings", "wallpaperWindow", "songPrev", "prevState", "last_album_art_bitmap",
            "last_album_path", "last_album_title", "music_title_pref", "artist_pref", "last_music_player",
            "last_track_player");
    private static final List<String> LEFT_OUT_PREFIXES = List.of("sunApi", "unisoc_original:", "canbus_auto_check_",
            "pip_placeholder_", "logcat_");

    /** A picture of "Edit shortcut" (LegacyIcons.savedName). */
    private static final Pattern PICTURE = Pattern.compile("icon-[A-Za-z0-9-]{1,80}\\.png");
    /** The pictures of the day and night wallpapers, and the imported CAN bus library; each unit reads only its own. */
    private static final Set<String> FILES = Set.of("wallpaper_img/Day.webp", "wallpaper_img/Night.webp",
            "canbus_library_user.txt", "canbus_library_user_7870.txt");

    private BackupScope() {
    }

    /** Whether this key of the default preferences belongs in the backup. */
    public static boolean setting(String key) {
        if (LEFT_OUT.contains(key) || SECRET.matcher(key.toLowerCase(Locale.ROOT)).matches()) return false;
        for (String prefix : LEFT_OUT_PREFIXES) if (key.startsWith(prefix)) return false;
        return true;
    }

    /** Whether this file of the launcher's folder belongs in the backup. */
    public static boolean file(String name) {
        return FILES.contains(name) || picture(name);
    }

    static boolean picture(Object name) {
        return name instanceof String && PICTURE.matcher((String) name).matches();
    }

    /** The files besides the pictures, which only the settings know. */
    static Set<String> files() {
        return FILES;
    }

    /** What a preference file needs to become the saved one: keys to take away, and values to put. */
    record Change(Set<String> remove, Map<String, Object> put) {
    }

    /**
     * The change from what is stored now to what was saved. A key that the backup does not have goes back to its default.
     * A value whose type is not the one stored now is not taken: the launcher would end when it reads it.
     *
     * @param all whether the whole file belongs in the backup; otherwise {@link #setting} says it for each key
     */
    static Change change(Map<String, ?> now, Map<String, Object> saved, boolean all) {
        Set<String> remove = new LinkedHashSet<>();
        Map<String, Object> put = new LinkedHashMap<>();
        for (String key : now.keySet()) {
            if ((all || setting(key)) && !saved.containsKey(key)) remove.add(key);
        }
        for (Map.Entry<String, Object> value : saved.entrySet()) {
            Object stored = now.get(value.getKey());
            if ((all || setting(value.getKey())) && (stored == null || type(stored) == type(value.getValue()))) {
                put.put(value.getKey(), value.getValue());
            }
        }
        return new Change(Collections.unmodifiableSet(remove), Collections.unmodifiableMap(put));
    }

    private static Class<?> type(Object value) {
        return value instanceof Set ? Set.class : value.getClass();
    }
}
