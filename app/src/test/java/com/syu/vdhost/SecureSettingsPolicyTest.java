package com.syu.vdhost;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class SecureSettingsPolicyTest {

    @Test
    void doubleTapToWakeIsOnlyEverOneOrZeroOrDeleted() {
        assertArrayEquals(new String[]{"/system/bin/settings", "put", "secure", "double_tap_to_wake", "1"},
                SecureSettingsPolicy.doubleTapWakeCommand("1"));
        assertArrayEquals(new String[]{"/system/bin/settings", "put", "secure", "double_tap_to_wake", "0"},
                SecureSettingsPolicy.doubleTapWakeCommand("0"));
        assertArrayEquals(new String[]{"/system/bin/settings", "delete", "secure", "double_tap_to_wake"},
                SecureSettingsPolicy.doubleTapWakeCommand(null));
    }

    @Test
    void anyOtherValueIsRefused() {
        for (String value : new String[]{"", "2", "true", "1; reboot", " 1", "-1"}) {
            assertThrows(IllegalArgumentException.class, () -> SecureSettingsPolicy.doubleTapWakeCommand(value), value);
        }
    }

    @Test
    void onlyWriteSecureSettingsIsGrantedAndOnlyToAPackageName() {
        assertArrayEquals(new String[]{"/system/bin/pm", "grant", "com.android.launcher66",
                        "android.permission.WRITE_SECURE_SETTINGS"},
                SecureSettingsPolicy.grantCommand("com.android.launcher66"));
        for (String pkg : new String[]{null, "", "launcher", "com.x;reboot", "com.x y", ".com.x", "com..x", "1com.x"}) {
            assertThrows(IllegalArgumentException.class, () -> SecureSettingsPolicy.grantCommand(pkg), pkg);
        }
    }

    @Test
    void theSuLineIsTheCommandItself() {
        assertEquals("/system/bin/settings put secure double_tap_to_wake 1",
                SecureSettingsPolicy.shellLine(SecureSettingsPolicy.doubleTapWakeCommand("1")));
    }
}
