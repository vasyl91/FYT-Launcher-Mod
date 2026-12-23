package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Looper;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;

import androidx.preference.PreferenceManager;

import com.android.launcher66.BackgroundChoice;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** The tiles of "Choose background for …": the chosen one is first and framed, the own colour always has its "+". */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestLauncherApplication.class, qualifiers = "w1280dp-h720dp-land-mdpi")
public class BackgroundSelectorTilesViewTest {

    private SharedPreferences prefs;
    private ActivityController<SettingsActivity> controller;

    @Before public void open() {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        // With "Stock layout" the choice reads as never made (CreatorPrefs)
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).apply();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        idle();
    }

    @After public void close() {
        controller.pause().stop().destroy();
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private GridLayout tiles(String selector, int grid) {
        BackgroundSelectorDialog dialog = BackgroundSelectorDialog.create(selector, "bg_custom");
        dialog.setPreloadedBackground(Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888));
        controller.get().getSupportFragmentManager().beginTransaction().add(dialog, selector).commitNow();
        idle();
        GridLayout tiles = dialog.requireDialog().findViewById(grid);
        assertTrue(tiles.getChildCount() > 3);
        return tiles;
    }

    private static int framed(GridLayout tiles) {
        int framed = -1;
        for (int i = 0; i < tiles.getChildCount(); i++) {
            if (!(((FrameLayout) tiles.getChildAt(i)).getForeground() instanceof SelectedFrameDrawable)) continue;
            assertEquals("one only", -1, framed);
            framed = i;
        }
        return framed;
    }

    private static boolean ownColour(GridLayout tiles, int index) {
        return ((ImageView) ((ViewGroup) tiles.getChildAt(index)).getChildAt(0)).getDrawable() instanceof ColorTileDrawable;
    }

    @Test public void theChosenPictureIsFirstAndTheOthersKeepTheirOrder() {
        GridLayout before = tiles("widgets", R.id.widgets_background_grid);
        int count = before.getChildCount();
        ((BackgroundSelectorDialog) controller.get().getSupportFragmentManager().findFragmentByTag("widgets")).dismissNow();
        prefs.edit().putString(Keys.WIDGETS_SELECTED_BACKGROUND, "bg_custom_3").apply();
        assertTrue("the picture of the test is there", BackgroundSelectorDialog.getResId("bg_custom_3", R.drawable.class) > 0);
        GridLayout tiles = tiles("widgets", R.id.widgets_background_grid);
        assertEquals(count, tiles.getChildCount());
        assertEquals(0, framed(tiles));
        assertTrue("the own colour follows", ownColour(tiles, 1));
        assertTrue(!ownColour(tiles, 0) && !ownColour(tiles, 2));
    }

    @Test public void theOwnColourAndNoBackgroundAreFirstWhenChosen() {
        prefs.edit().putInt(BackgroundChoice.colorKey(Keys.WIDGETS_SELECTED_BACKGROUND), 0xFF336699)
                .putString(Keys.WIDGETS_SELECTED_BACKGROUND, BackgroundChoice.CUSTOM)
                .putString(Keys.STATS_SELECTED_BACKGROUND, BackgroundChoice.NONE).apply();
        GridLayout widgets = tiles("widgets", R.id.widgets_background_grid);
        assertEquals(0, framed(widgets));
        assertTrue(ownColour(widgets, 0));
        GridLayout stats = tiles("stats", R.id.stats_background_grid);
        assertEquals(0, framed(stats));
        assertTrue("then the own colour", ownColour(stats, 1));
    }

    @Test public void theSignIsSeenOnEveryColour() {
        for (int colour : new int[] {0x66000000, 0xFFFFFFFF, 0xFF000000, 0xFF808080, 0xFF4285F4, 0xFFFFEB3B, 0x10FFFFFF}) {
            for (int wallpaper : new int[] {Color.WHITE, Color.BLACK, 0xFF7F7F7F}) {
                Bitmap drawn = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(drawn);
                canvas.drawColor(wallpaper);
                ColorTileDrawable tile = new ColorTileDrawable(colour, 12f, 1f, ColorTileDrawable.Mark.PLUS);
                tile.setBounds(0, 0, 200, 200);
                tile.draw(canvas);
                double sign = luminance(drawn.getPixel(100, 100));
                double rim = luminance(drawn.getPixel(120, 91));
                double ground = luminance(drawn.getPixel(150, 60));
                String name = String.format("%08X on %08X", colour, wallpaper);
                assertTrue(name + ": the sign on its rim", contrast(sign, rim) >= 2);
                assertTrue(name + ": the sign or its rim on the tile",
                        Math.max(contrast(sign, ground), contrast(rim, ground)) >= 3);
            }
        }
    }

    @Test public void theSignIsAShadeOfItsTile() {
        for (int colour : new int[] {0xFF336699, 0xFF4285F4, 0xFFFFEB3B, 0xFFB71C1C, 0xFFA5D6A7, 0xFF1B5E20}) {
            int sign = ColorTileDrawable.plusColor(colour);
            String name = String.format("%08X on %08X", sign, colour);
            assertTrue(name, contrast(luminance(sign), luminance(colour)) >= ColorTileDrawable.SIGN_CONTRAST);
            assertTrue(name + ": near its colour", contrast(luminance(sign), luminance(colour)) < 3.4);
            float[] tile = new float[3], plus = new float[3];
            androidx.core.graphics.ColorUtils.colorToHSL(colour, tile);
            androidx.core.graphics.ColorUtils.colorToHSL(sign, plus);
            assertEquals(name + ": the same hue", tile[0], plus[0], 4f);
        }
        assertTrue("a grey on white and on black", contrast(luminance(ColorTileDrawable.plusColor(Color.WHITE)), 1) >= 3
                && contrast(luminance(ColorTileDrawable.plusColor(Color.BLACK)), 0) >= 3);
    }

    private static double luminance(int pixel) {
        return androidx.core.graphics.ColorUtils.calculateLuminance(pixel | 0xFF000000);
    }

    private static double contrast(double a, double b) {
        return (Math.max(a, b) + .05) / (Math.min(a, b) + .05);
    }

    @Test public void theFrameIsWide() {
        prefs.edit().putInt(BackgroundChoice.colorKey(Keys.WIDGETS_SELECTED_BACKGROUND), 0xFF336699)
                .putString(Keys.WIDGETS_SELECTED_BACKGROUND, BackgroundChoice.CUSTOM).apply();
        FrameLayout chosen = (FrameLayout) tiles("widgets", R.id.widgets_background_grid).getChildAt(0);
        assertNotNull(chosen.getForeground());
        Bitmap drawn = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888);
        chosen.getForeground().setBounds(0, 0, 200, 200);
        chosen.getForeground().draw(new Canvas(drawn));
        int wide = 0;
        while (Color.alpha(drawn.getPixel(wide, 100)) > 100) wide++;
        assertEquals("a band of 9 dp between two lines of 2 dp", 13,
                wide / chosen.getResources().getDisplayMetrics().density, 0.8f);
    }
}
