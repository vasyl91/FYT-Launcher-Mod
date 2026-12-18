package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.graphics.Rect;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class DrawerWallpaperTest {
    @Test public void wideWallpaperFollowsThePageAndNeverStretches() {
        assertEquals(new Rect(0, 0, 500, 1000), DrawerWallpaper.crop(1500, 1000, 500, 1000, 0f));
        assertEquals(new Rect(500, 0, 1000, 1000), DrawerWallpaper.crop(1500, 1000, 500, 1000, 0.5f));
        assertEquals(new Rect(1000, 0, 1500, 1000), DrawerWallpaper.crop(1500, 1000, 500, 1000, 1f));
        assertEquals(new Rect(0, 750, 1000, 1250), DrawerWallpaper.crop(1000, 2000, 1000, 500, 0f));
    }

    @Test public void missingImagesUseAnOpaqueWallpaperColour() {
        DrawerWallpaper.Backdrop backdrop = new DrawerWallpaper.Backdrop(null, 0x40112233, 0f);
        assertNull(backdrop.image);
        assertEquals(0xff112233, backdrop.color);
    }
}
