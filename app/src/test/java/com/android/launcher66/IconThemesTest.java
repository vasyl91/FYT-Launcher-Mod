package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class IconThemesTest {
    @Test public void defaultAndFlowerPreviewsHaveVisibleSilhouettesAtTileSize() {
        Context context = RuntimeEnvironment.getApplication();
        for (String shape : new String[]{"Default", "Flower"}) {
            Drawable sample = IconStyle.sample(context, shape, Color.GREEN);
            Bitmap rendered = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
            sample.setBounds(0, 0, 128, 128);
            sample.draw(new Canvas(rendered));
            assertEquals(Color.GREEN, rendered.getPixel(64, 64));
            if ("Flower".equals(shape)) {
                assertEquals(Color.GREEN, rendered.getPixel(64, 2));
                assertEquals(Color.GREEN, rendered.getPixel(125, 64));
                assertEquals(0, Color.alpha(rendered.getPixel(22, 22)));
                assertEquals(Color.GREEN, rendered.getPixel(28, 28));
            }
        }
    }

    @Test public void switchingBetweenSystemAndMarshmallowKeepsMappedAndOrdinaryIconsVisible() {
        Context context = RuntimeEnvironment.getApplication();
        Bitmap original = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        original.eraseColor(Color.RED);
        Bitmap rendered = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        for (String shape : new String[]{"Default", "Round"}) {
            for (String pack : new String[]{"", MarshmallowIcons.PACK, ""}) {
                HomePrefs.of(context).edit().putString("icon_pack", pack).putString("icon_shape", shape).apply();
                for (String pkg : new String[]{"com.android.settings", "example.unmapped"}) {
                    Drawable source = Utilities.createIconDrawable(original);
                    source.setBounds(0, 0, 64, 64);
                    Drawable result = IconThemes.resolve(context, new ComponentName(pkg, "Main"), source);
                    assertEquals(new Rect(0, 0, 64, 64), result.getBounds());
                    rendered.eraseColor(Color.TRANSPARENT);
                    result.draw(new Canvas(rendered));
                    int[] pixels = new int[64 * 64];
                    rendered.getPixels(pixels, 0, 64, 0, 0, 64, 64);
                    int visible = 0;
                    for (int pixel : pixels) if (Color.alpha(pixel) != 0) visible++;
                    assertTrue(pack + " / " + shape + " / " + pkg, visible > 100);
                    if (pack.isEmpty() || pkg.equals("example.unmapped")) {
                        assertEquals(Color.RED, rendered.getPixel(32, 32));
                    }
                }
            }
        }
    }
}
