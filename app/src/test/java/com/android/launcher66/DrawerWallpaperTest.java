package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.graphics.Rect;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class DrawerWallpaperTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    @Test public void wideWallpaperFollowsThePageAndNeverStretches() {
        assertEquals(new Rect(0, 0, 500, 1000), DrawerWallpaper.crop(1500, 1000, 500, 1000, 0f));
        assertEquals(new Rect(500, 0, 1000, 1000), DrawerWallpaper.crop(1500, 1000, 500, 1000, 0.5f));
        assertEquals(new Rect(1000, 0, 1500, 1000), DrawerWallpaper.crop(1500, 1000, 500, 1000, 1f));
        assertEquals(new Rect(0, 750, 1000, 1250), DrawerWallpaper.crop(1000, 2000, 1000, 500, 0f));
    }

    @Test public void statusBandsFollowTheCurrentPageAndTheAdjacentScreenRows() {
        DrawerWallpaper wallpaper = new DrawerWallpaper();
        android.graphics.Bitmap image = android.graphics.Bitmap.createBitmap(200, 200,
                android.graphics.Bitmap.Config.ARGB_8888);
        image.eraseColor(android.graphics.Color.RED);
        for (int y = 40; y < 52; y++) {
            for (int x = 100; x < 200; x++) image.setPixel(x, y, android.graphics.Color.BLUE);
        }
        org.robolectric.util.ReflectionHelpers.setField(wallpaper, "bitmap", image);
        org.robolectric.util.ReflectionHelpers.setField(wallpaper, "width", 100);
        org.robolectric.util.ReflectionHelpers.setField(wallpaper, "height", 200);
        int[] pixels = new int[StatusBarSampler.COLS * StatusBarSampler.ROWS];
        Rect band = new Rect(0, 40, 100, 52);
        wallpaper.sampleStrip(0, band, pixels);
        assertEquals(android.graphics.Color.RED, pixels[0]);
        wallpaper.sampleStrip(1, band, pixels);
        for (int pixel : pixels) assertEquals(android.graphics.Color.BLUE, pixel);
        band.offset(0, -20);
        wallpaper.sampleStrip(1, band, pixels);
        assertEquals(android.graphics.Color.RED, pixels[pixels.length - 1]);
        image.recycle();
    }

    @Test public void missingImagesUseAnOpaqueWallpaperColour() {
        DrawerWallpaper.Backdrop backdrop = new DrawerWallpaper.Backdrop(null, 0x40112233, 0f);
        assertNull(backdrop.image);
        assertEquals(0xff112233, backdrop.color);
    }
}
