package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;

import androidx.preference.PreferenceManager;

import com.android.launcher66.settings.Keys;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** The two colours of the notification badges at each place (BadgePlace, the owner, 2026-12-25). */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class BadgePlaceTest {
    private static final int NAMES = 0xffc0c0c0;

    private final Context context = RuntimeEnvironment.getApplication();
    private SharedPreferences prefs;

    @Before public void creatorOn() {
        prefs = PreferenceManager.getDefaultSharedPreferences(context);
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).commit();
    }

    @Test public void withoutColoursTheBadgeIsTheAccentAndItsNumberIsReadOnIt() {
        BadgeStyle style = BadgeStyle.load(context);
        int accent = ThemeAccent.color(context);
        for (BadgePlace place : BadgePlace.values()) {
            assertEquals(place.name(), accent, style.fill(place));
            assertEquals(place.name(), ThemeAccent.onColor(accent), style.number(place, NAMES));
        }
    }

    @Test public void everyPlaceHasItsOwnTwoColours() {
        SharedPreferences.Editor edit = prefs.edit();
        for (BadgePlace place : BadgePlace.values()) {
            edit.putInt(place.fillKey, 0x101010 * (place.ordinal() + 1)).putInt(place.numberKey, 0x010203 * (place.ordinal() + 1));
        }
        edit.commit();
        BadgeStyle style = BadgeStyle.load(context);
        for (BadgePlace place : BadgePlace.values()) {
            assertEquals(place.name(), 0xff000000 | 0x101010 * (place.ordinal() + 1), style.fill(place));
            assertEquals(place.name(), 0xff000000 | 0x010203 * (place.ordinal() + 1), style.number(place, NAMES));
        }
        prefs.edit().remove(BadgePlace.DRAWER.numberKey).remove(BadgePlace.VERTICAL_BAR.fillKey).commit();
        style = BadgeStyle.load(context);
        assertEquals("the colour of the names on a chosen colour", NAMES, style.number(BadgePlace.DRAWER, NAMES));
        assertEquals("not that of another place", ThemeAccent.color(context), style.fill(BadgePlace.VERTICAL_BAR));
    }

    @Test public void theColourThatWasCommonStaysAndIsThenEachPlacesOwn() {
        prefs.edit().putInt(Keys.BADGES_COLOR, 0xffaa0000).putInt(BadgePlace.DRAWER.fillKey, 0xff00aa00).commit();
        for (int pass = 0; pass < 2; pass++) {
            BadgeStyle style = BadgeStyle.load(context);
            for (BadgePlace place : BadgePlace.values()) {
                assertEquals(place.name(), place == BadgePlace.DRAWER ? 0xff00aa00 : 0xffaa0000, style.fill(place));
                assertEquals(place.name(), NAMES, style.number(place, NAMES));
            }
            BadgePlace.split(prefs);
        }
        assertFalse(prefs.contains(Keys.BADGES_COLOR));
        prefs.edit().remove(BadgePlace.HOME.fillKey).commit();
        assertEquals("Default is the accent", ThemeAccent.color(context), BadgeStyle.load(context).fill(BadgePlace.HOME));
    }

    @Test public void aChangeOfAnyColourMakesTheLookAgain() {
        for (BadgePlace place : BadgePlace.values()) {
            assertTrue(BadgeStyle.isBadgeSetting(place.fillKey));
            assertTrue(BadgeStyle.isBadgeSetting(place.numberKey));
            assertFalse(CreatorKeys.contains(place.fillKey));
        }
    }

    @Test public void theBadgeIsDrawnInTheTwoColoursOfItsPlace() {
        prefs.edit().putInt(BadgePlace.DRAWER.fillKey, Color.BLUE).putInt(BadgePlace.DRAWER.numberKey, Color.GREEN)
                .putBoolean(Keys.BADGES_OUTLINE, true).commit();
        BadgeDrawable badge = new BadgeDrawable(context);
        badge.setBounds(50, 50, 250, 250);
        badge.set(4, BadgeStyle.load(context), BadgePlace.DRAWER, Color.WHITE);
        Bitmap drawn = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888);
        badge.draw(new Canvas(drawn));
        float[] rect = badge.badgeRect();
        int middle = Math.round((rect[1] + rect[3]) / 2f);
        int number = 0;
        for (int x = Math.round(rect[0]) + 4; x < rect[2] - 4; x++) {
            for (int y = Math.round(rect[1]) + 4; y < rect[3] - 4; y++) {
                if (drawn.getPixel(x, y) == Color.GREEN) number++;
            }
        }
        assertTrue("the number", number > 0);
        assertEquals("the inside", Color.BLUE, drawn.getPixel(Math.round(rect[0]) + 5, middle));
        int edge = drawn.getPixel(Math.round(rect[0]), middle);
        assertTrue("the outline " + Integer.toHexString(edge), Color.green(edge) > Color.blue(edge));
    }
}
