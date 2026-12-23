package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import android.content.SharedPreferences;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The margins of the grids: per axis or per edge, and beside the bars or in their place. */
class GridMarginsTest {

    private final Map<String, Object> stored = new HashMap<>();
    private final List<String> read = new ArrayList<>();
    private final SharedPreferences prefs = (SharedPreferences) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[] {SharedPreferences.class}, (proxy, method, args) -> {
                read.add((String) args[0]);
                return stored.getOrDefault((String) args[0], args[1]);
            });

    @Test void withoutAMarginThePageIsMeasuredAsBefore() {
        assertSame(GridMargins.Sides.NONE, GridMargins.sides(prefs, GridMargins.HOME));
        assertEquals(List.of("home_margin_split", "home_margin_x", "home_margin_y"), read,
                "one switch more than the two values of old");
        assertArrayEquals(new int[] {142, 0, 0, 158},
                GridMargins.edges(1080, 2340, new int[] {142, 0, 0, 158}, GridMargins.Sides.NONE));
    }

    @Test void theAxesCountUntilTheMarginsAreSplit() {
        stored.putAll(Map.of("home_margin_x", 5, "home_margin_y", 2, "home_margin_left", 1, "home_margin_top", 3,
                "home_margin_right", 7, "home_margin_bottom", 0));
        assertEquals(new GridMargins.Sides(5, 2, 5, 2, false, false), GridMargins.sides(prefs, GridMargins.HOME));
        stored.put("home_margin_split", true);
        assertEquals(new GridMargins.Sides(1, 3, 7, 0, false, false), GridMargins.sides(prefs, GridMargins.HOME));
        assertSame(GridMargins.Sides.NONE, GridMargins.sides(prefs, GridMargins.DRAWER), "the drawer has its own");
    }

    @Test void theSliderInMotionCountsBeforeItIsStored() {
        stored.putAll(Map.of("drawer_margin_split", true, "drawer_margin_left", 1));
        assertEquals(new GridMargins.Sides(1, 0, 4, 0, false, false),
                GridMargins.sides(prefs, GridMargins.DRAWER, "drawer_margin_right", 4));
    }

    @Test void aBarReplacesTheMarginUnlessSwitchedOff() {
        int[] bars = {100, 0, 0, 200};
        stored.putAll(Map.of("home_margin_x", 5, "home_margin_y", 5));
        // 5 % of what the bars leave: 1000 across and 2000 down
        assertArrayEquals(new int[] {100, 100, 50, 200},
                GridMargins.edges(1100, 2200, bars, GridMargins.sides(prefs, GridMargins.HOME)));
        stored.put("home_margin_bars", false);
        assertArrayEquals(new int[] {150, 100, 50, 200},
                GridMargins.edges(1100, 2200, bars, GridMargins.sides(prefs, GridMargins.HOME)), "beside the vertical one");
        stored.put("home_margin_horizontal_bar", false);
        assertArrayEquals(new int[] {150, 100, 50, 300},
                GridMargins.edges(1100, 2200, bars, GridMargins.sides(prefs, GridMargins.HOME)), "beside both");
        stored.put("home_margin_bars", true);
        assertArrayEquals(new int[] {100, 100, 50, 300},
                GridMargins.edges(1100, 2200, bars, GridMargins.sides(prefs, GridMargins.HOME)), "beside the horizontal one");
    }

    @Test void theKeysOfTheDrawerAreThoseItsPagesAreMadeAnewFor() {
        for (String key : new String[] {"drawer_margin_x", "drawer_margin_y", "drawer_margin_split", "drawer_margin_left",
                "drawer_margin_top", "drawer_margin_right", "drawer_margin_bottom"}) {
            assertTrue(GridMargins.DRAWER.owns(key), key);
            assertTrue(CreatorKeys.contains(key), key);
            assertTrue(CreatorKeys.contains(key.replace("drawer", "home")), key);
        }
        for (String key : new String[] {"home_margin_bars", "home_margin_horizontal_bar"}) {
            assertTrue(GridMargins.HOME.owns(key), key);
            assertTrue(CreatorKeys.contains(key), key);
        }
        assertFalse(GridMargins.DRAWER.owns("home_margin_x"));
        assertFalse(GridMargins.DRAWER.owns(null));
    }
}
