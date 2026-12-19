package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * IconStyle.prepare: the picture in its shape is made before the main thread draws it. Made at the first draw, the
 * fit (IconShapeFit.of) was in most of the main thread's stalls of 1.5 to 2.4 s at the A55's restarts (2026-12-19).
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class IconStylePrepareTest {

    private static Bitmap picture() {
        Bitmap bitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
        new Canvas(bitmap).drawColor(Color.rgb(200, 40, 40));
        return bitmap;
    }

    /** A picture that is not a bitmap, which counts how often it is drawn. */
    private static final class Counting extends Drawable {
        int draws;

        @Override public void draw(Canvas canvas) {
            draws++;
            canvas.drawColor(Color.BLUE);
        }

        @Override public void setAlpha(int alpha) {
        }

        @Override public void setColorFilter(ColorFilter colorFilter) {
        }

        @Override public int getOpacity() {
            return PixelFormat.OPAQUE;
        }
    }

    @Test
    public void aBitmapPictureIsShapedBeforeItIsDrawn() {
        Bitmap bitmap = picture();
        Drawable shaped = IconStyle.mask(new BitmapDrawable(RuntimeEnvironment.getApplication().getResources(), bitmap),
                "Round");
        Rect bounds = new Rect(0, 0, 48, 48);
        shaped.setBounds(bounds);
        assertFalse(IconStyle.reshaped(bitmap, "Round"));

        IconStyle.prepare(shaped, bounds, false);
        assertTrue("ready for the first draw", IconStyle.reshaped(bitmap, "Round"));
        Bitmap ready = IconStyle.reshape(bitmap, "Round");
        // The draw takes what is ready
        shaped.draw(new Canvas(Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)));
        assertSame(ready, IconStyle.reshape(bitmap, "Round"));
    }

    @Test
    public void aPictureSharedWithTheScreenIsNeverDrawnOffTheMainThread() {
        Counting picture = new Counting();
        Drawable shaped = IconStyle.mask(picture, "Squircle");
        Rect bounds = new Rect(0, 0, 48, 48);
        shaped.setBounds(bounds);

        IconStyle.prepare(shaped, bounds, false);
        assertEquals("only read, not drawn", 0, picture.draws);

        // Its own copy, made for this icon: drawn once into the picture the shape is cut from
        IconStyle.prepare(shaped, bounds, true);
        assertEquals(1, picture.draws);
        shaped.draw(new Canvas(Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)));
        assertEquals("the draw uses the picture made before", 1, picture.draws);
    }

    @Test
    public void anythingButAShapedIconIsLeftAsItIs() {
        Counting picture = new Counting();
        Drawable same = IconStyle.mask(picture, "Default");
        assertSame(picture, same);
        IconStyle.prepare(same, new Rect(0, 0, 48, 48), true);
        IconStyle.prepare(null, new Rect(0, 0, 48, 48), true);
        assertEquals(0, picture.draws);
    }
}
