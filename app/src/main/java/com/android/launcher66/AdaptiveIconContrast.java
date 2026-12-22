package com.android.launcher66;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;

/** Recover a logo on a solid field when the app supplies a blank monochrome layer. */
final class AdaptiveIconContrast {
    private AdaptiveIconContrast() {}

    static Drawable recover(Context context, AdaptiveIconDrawable icon, int ink, int paper) {
        if (icon.getForeground() == null || IconStyle.ticking(icon)) return null;
        // Keep the entire adaptive layer, including the overscan used by IconStyle.
        // This runs once on a picture cache miss, never in the view's draw loop.
        int side = Math.max(144, Math.min(288, icon.getIntrinsicWidth()));
        Bitmap image = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        boolean retained = false;
        try {
            Canvas canvas = new Canvas(image);
            drawLayer(icon.getBackground(), canvas, side);
            drawLayer(icon.getForeground(), canvas, side);
            int background = borderColor(image, side);
            if (background == Color.TRANSPARENT) return null;
            boolean dark = Color.red(background) * 3 + Color.green(background) * 6
                    + Color.blue(background) < 1280;
            int base = dark ? ink : paper;
            int logo = dark ? paper : ink;
            int[] pixels = new int[side * side];
            image.getPixels(pixels, 0, side, 0, 0, side, side);
            boolean detail = false;
            for (int i = 0; i < pixels.length; i++) {
                int pixel = pixels[i];
                // Saturated accents can have the same luminance as the field.
                // Keep antialiasing while giving distinct hues full contrast.
                int delta = distance(pixel, background);
                int alpha = Math.min(255, Math.max(0, delta - 8) * 3) * Color.alpha(pixel) / 255;
                pixels[i] = (logo & 0x00ffffff) | (alpha << 24);
                if (alpha >= 128 && !detail) {
                    int x = i % side, y = i / side;
                    detail = x >= side / 6 && x < side - side / 6
                            && y >= side / 6 && y < side - side / 6;
                }
            }
            if (!detail) return null;
            image.setPixels(pixels, 0, side, 0, 0, side, side);
            BitmapDrawable foreground = new BitmapDrawable(context.getResources(), image);
            foreground.setFilterBitmap(true);
            retained = true;
            return new AdaptiveIconDrawable(new ColorDrawable(base), foreground);
        } catch (RuntimeException unsupported) {
            // A hardware-only drawable can still use the normal colour filter.
            return null;
        } finally {
            if (!retained) image.recycle();
        }
    }

    private static void drawLayer(Drawable layer, Canvas canvas, int side) {
        if (layer == null) return;
        Rect old = layer.copyBounds();
        try {
            layer.setBounds(0, 0, side, side);
            layer.draw(canvas);
        } finally {
            layer.setBounds(old);
        }
    }

    // Sample just inside the visible adaptive circle. Ignore outer padding and
    // require agreement around the rim, so gradients and photos keep their tones.
    private static int borderColor(Bitmap image, int side) {
        int[] samples = new int[32];
        for (int i = 0; i < samples.length; i++) {
            double angle = i * (2 * Math.PI / samples.length);
            int x = (int) (side * (.5 + .31 * Math.cos(angle)));
            int y = (int) (side * (.5 + .31 * Math.sin(angle)));
            samples[i] = image.getPixel(x, y);
        }
        for (int candidate : samples) {
            if (Color.alpha(candidate) < 250) continue;
            int matches = 0;
            for (int pixel : samples) {
                if (Color.alpha(pixel) >= 250 && distance(candidate, pixel) <= 8) matches++;
            }
            if (matches >= 26) return candidate;
        }
        return Color.TRANSPARENT;
    }

    private static int distance(int a, int b) {
        return Math.max(Math.abs(Color.red(a) - Color.red(b)),
                Math.max(Math.abs(Color.green(a) - Color.green(b)), Math.abs(Color.blue(a) - Color.blue(b))));
    }
}
