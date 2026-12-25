package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.settings.Keys;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

class BackupScopeTest {

    @Test void secretsAndThePlaceOfTheUserStayOut() {
        for (String key : new String[] {Keys.SPOTIFY_ACCESS_TOKEN, Keys.SPOTIFY_REFRESH_TOKEN, Keys.SPOTIFY_TOKEN_EXPIRY,
                Keys.SPOTIFY_CODE_VERIFIER, Keys.SPOTIFY_AUTH_STATE, "spotify_granted_scope", Keys.OPENWEATHER_API_KEY,
                "latiude", "longitude", "inChina", "sunrise", "sunset", "sunApiCacheKey", "sunApiSunriseMs",
                "some_new_api_key", "other_service_token", "wifi_password", "clientSecret"}) {
            assertFalse(BackupScope.setting(key), key);
        }
    }

    @Test void whatIsTrueOfOneDeviceOrOneMomentStaysOut() {
        for (String key : new String[] {Keys.DEVICE_CHIPSET, Keys.DEVICE_CHIPSET_RULES, Keys.DOUBLE_TAP_WAKE,
                Keys.DOUBLE_TAP_WAKE_WRITTEN, Keys.DOUBLE_TAP_WAKE_ORIGINAL, Keys.STATS_OBSCURING_RAISED,
                Keys.STATS_OBSCURING_ORIGINAL, Keys.BAR_ROOT_BOX_PORTRAIT, Keys.BAR_ROOT_BOX_LANDSCAPE,
                Keys.UPDATE_USER_PAGE, Keys.RECREATE, Keys.BOOT_LOGCAT, Keys.LOGCAT_SERVICE, Keys.LOGCAT_FULL,
                Keys.CANBUS_AUTO_CHECK_PREFIX + "12", UnisocPowerWhitelist.ORIGINAL_PREFIX + "a.b", "wallpaperState",
                "songPrev", "music_title_pref", "sleep_timestamp"}) {
            assertFalse(BackupScope.setting(key), key);
        }
    }

    @Test void whatTheUserSetUpBelongsInIt() {
        for (String key : new String[] {Keys.USER_LAYOUT, Keys.DRAWER_FOLDERS, Keys.DRAWER_TABS, Keys.WORKSPACE_GRID_LONG,
                Keys.SPOTIFY_CLIENT_ID, Keys.OAUTH_FOR_SPOTIFY, Keys.SUNRISE_CORRECTION, Keys.UPDATE_NOTICE,
                "home_icon_pack", "home_icon_missing", "shortcut_style_12_mode",
                // An app may well be called so
                "drawer_style_com.secret.password/com.secret.password.Token_mode"}) {
            assertTrue(BackupScope.setting(key), key);
        }
    }

    @Test void onlyTheUsersOwnFiles() {
        for (String name : new String[] {LegacyIcons.savedName("6f1c-2b", false), LegacyIcons.savedName("6f1c-2b", true),
                "wallpaper_img/Day.webp", "wallpaper_img/Night.webp", "canbus_library_user.txt"}) {
            assertTrue(BackupScope.file(name), name);
        }
        for (String name : new String[] {"wallpaper_img/current.img", "wallpaper_img/../Day.webp", "icon-a/b.png",
                "icon-..png", "icon-1.png/", "../icon-1.png", "icon-1.png\n", "original", "", "crash.txt"}) {
            assertFalse(BackupScope.file(name), name);
        }
    }

    @Test void theChangeGivesTheSavedSettingsAndLeavesTheOthersAlone() {
        Map<String, Object> now = Map.of("a", 1, "gone", "x", "count", 5, "apps", new TreeSet<>(Set.of("q")),
                "device_chipset", "here", "spotify_access_token", "mine");
        Map<String, Object> saved = Map.of("a", 2, "count", "five", "apps", new HashSet<>(Set.of("p")), "new", true,
                "device_chipset", "there", "spotify_access_token", "theirs");
        BackupScope.Change change = BackupScope.change(now, saved, false);
        assertEquals(Set.of("gone"), change.remove());
        assertEquals(Map.of("a", 2, "apps", Set.of("p"), "new", true), change.put());
        assertEquals(Set.of("device_chipset"),
                BackupScope.change(Map.of("device_chipset", "here"), Map.of(), true).remove());
    }
}
