package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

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
    public void solidRimMatchesTheBitmapBackdropPixelForPixel() {
        Bitmap source = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(source);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.rgb(19, 47, 205));
        canvas.drawCircle(32, 32, 27, paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(32, 32, 9, paint);
        int[] pixels = new int[64 * 64];
        source.getPixels(pixels, 0, 64, 0, 0, 64, 64);
        IconShapeFit fit = IconShapeFit.of(pixels, 64, 64);
        assertTrue(fit.filled);
        assertFalse(fit.needsRimBlending());
        int[] solid = new int[64 * 64];
        java.util.Arrays.fill(solid, Color.rgb(19, 47, 205));
        Bitmap backdrop = Bitmap.createBitmap(solid, 64, 64, Bitmap.Config.ARGB_8888);
        for (String shape : new String[] {"Teardrop", "Round", "Square"}) {
            Path outline = new Path();
            IconStyle.outline(outline, shape, 32, 32, fit.side / 2f);
            Bitmap expected = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
            Canvas target = new Canvas(expected);
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            fill.setShader(new BitmapShader(backdrop, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            target.drawPath(outline, fill);
            Paint picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            picture.setShader(new BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            target.drawPath(outline, picture);
            assertTrue(shape, expected.sameAs(IconStyle.reshape(source, shape)));
        }
    }

    @Test
    public void aBitmapPictureIsShapedBeforeItIsDrawn() {
        Bitmap bitmap = picture();
        Drawable shaped = IconStyle.mask(new BitmapDrawable(RuntimeEnvironment.getApplication().getResources(), bitmap),
                "Round");
        assertFalse(IconStyle.reshaped(bitmap, "Round"));

        IconStyle.prepare(shaped);
        assertTrue("ready for the first draw", IconStyle.reshaped(bitmap, "Round"));
        Bitmap ready = IconStyle.reshape(bitmap, "Round");
        // The draw takes what is ready, at whatever size it is drawn
        shaped.setBounds(new Rect(0, 0, 96, 96));
        shaped.draw(new Canvas(Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)));
        assertSame(ready, IconStyle.reshape(bitmap, "Round"));
    }

    @Test
    public void aPictureDrawnAtTheSizeShownIsLeftToTheDraw() {
        // A pack's vector: only the view knows the size it is drawn at, and it may be shared with the screen
        Counting picture = new Counting();
        Drawable shaped = IconStyle.mask(picture, "Squircle");
        IconStyle.prepare(shaped);
        assertEquals("not drawn ahead", 0, picture.draws);
        shaped.setBounds(new Rect(0, 0, 48, 48));
        shaped.draw(new Canvas(Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)));
        assertEquals(1, picture.draws);
    }

    @Test
    public void aViewDoesNotFitPixelsOnTheMainThreadEvenOnACacheMiss() throws Exception {
        Bitmap bitmap = picture();
        ImageView view = new ImageView(RuntimeEnvironment.getApplication());
        Drawable shaped = IconStyle.mask(new BitmapDrawable(view.getResources(), bitmap), "Round");
        view.setImageDrawable(shaped);
        shaped.setBounds(0, 0, 48, 48);
        Bitmap drawn = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
        Canvas screen = new Canvas(drawn) {
            @Override public boolean isHardwareAccelerated() { return true; }
        };
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        ShortcutEditor.later(() -> {
            try {
                release.await(5, java.util.concurrent.TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        });
        try {
            shaped.draw(screen);
            shaped.draw(screen);
            assertFalse(IconStyle.reshaped(bitmap, "Round"));
            assertEquals(Color.TRANSPARENT, drawn.getPixel(24, 24));
        } finally {
            release.countDown();
        }
        IconThemesTest.drainIconLoader();
        assertTrue(IconStyle.reshaped(bitmap, "Round"));
        // A different target can use the same picture with another shape before the next frame.
        IconStyle.reshape(bitmap, "Square");
        shaped.draw(screen);
        assertEquals(Color.rgb(200, 40, 40), drawn.getPixel(24, 24));
        assertEquals(Color.TRANSPARENT, drawn.getPixel(0, 0));
        assertTrue(IconStyle.reshaped(bitmap, "Square"));
    }

    @Test
    public void anythingButAShapedIconIsLeftAsItIs() {
        Counting picture = new Counting();
        Drawable same = IconStyle.mask(picture, "Default");
        assertSame(picture, same);
        IconStyle.prepare(same);
        IconStyle.prepare(null);
        assertEquals(0, picture.draws);
    }
}
