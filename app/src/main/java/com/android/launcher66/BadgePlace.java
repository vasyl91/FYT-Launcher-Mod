package com.android.launcher66;

import android.content.SharedPreferences;

import com.android.launcher66.settings.Keys;

/**
 * Where an icon with a notification badge is, and the two colours the badges have there (the owner, 2026-12-25): the
 * inside of the badge, and its number with its outline, which always have the same colour.
 *
 * <p>The rules:
 * <ul>
 *   <li>every place has its own two colours, under its own two keys, and none of them follows another place;</li>
 *   <li>a colour that was not chosen is the one the badges always had: the inside is the settings' accent, and the
 *       number the colour of the icons' names at that place, or the one that is read best on the accent while the inside
 *       is the accent (BadgeStyle);</li>
 *   <li>before 2026-12-25 one colour of the inside was stored for every place ({@link Keys#BADGES_COLOR}). A place
 *       without a colour of its own has that one until the settings of the badges are opened, which give it to each place
 *       ({@link #split}). Only then does "Default" at one place mean the accent and not the old common colour.</li>
 * </ul>
 */
public enum BadgePlace {
    HOME("home"), DRAWER("drawer"), HORIZONTAL_BAR("horizontal"), VERTICAL_BAR("vertical");

    /** The colour of the badge's inside, an opaque int. */
    public final String fillKey;
    /** The colour of the badge's number and outline, an opaque int. */
    public final String numberKey;

    BadgePlace(String name) {
        fillKey = Keys.BADGES_COLOR + "_" + name;
        numberKey = "badges_number_color_" + name;
    }

    /** Whether a key is a colour of the badges. */
    public static boolean owns(String key) {
        if (Keys.BADGES_COLOR.equals(key)) return true;
        for (BadgePlace place : values()) {
            if (place.fillKey.equals(key) || place.numberKey.equals(key)) return true;
        }
        return false;
    }

    /** Gives every place without a colour of its own the one that was common to all, which is then no longer stored. */
    public static void split(SharedPreferences prefs) {
        if (!prefs.contains(Keys.BADGES_COLOR)) return;
        int common = prefs.getInt(Keys.BADGES_COLOR, 0);
        SharedPreferences.Editor edit = prefs.edit().remove(Keys.BADGES_COLOR);
        for (BadgePlace place : values()) {
            if (!prefs.contains(place.fillKey)) edit.putInt(place.fillKey, common);
        }
        edit.apply();
    }

    /** Forgets every colour of the badges. */
    public static void remove(SharedPreferences.Editor edit) {
        edit.remove(Keys.BADGES_COLOR);
        for (BadgePlace place : values()) edit.remove(place.fillKey).remove(place.numberKey);
    }
}
