package com.android.launcher66;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

/**
 * The icons of the apps that an icon pack does not have, in the style of the pack (the owner, 2026-12-25): a sign in one
 * colour on a ground in another, made from the app's own icon.
 *
 * <p>The rules:
 * <ul>
 *   <li>Off until the user turns it on, for the home screen and for the drawer apart (IconTarget). While it is off, an icon
 *       is found and drawn as it was before.</li>
 *   <li><b>The colours are those the pack's own icons have in the chosen style</b> (the owner, 2026-12-26): "Custom colors"
 *       gives its pair, and in every other style the pair is read from a few icons of the pack as they are shown in it
 *       ({@link #pairOf}). A pack whose icons have no two colours in common gets those of Material You, for "Light" and
 *       "Dark" the light and the dark ones. The apps chosen from the list have a pair of the user's own, and one icon can
 *       have its own from "Edit shortcut", with the switch off too.</li>
 *   <li>The app's own monochrome layer is the sign where it has one (Android 13) that is not empty. Otherwise it is found
 *       in the picture ({@link IconGlyph}), on every version of Android.</li>
 *   <li>The launcher's own "Settings" draws itself ({@link SettingsIcon}).</li>
 *   <li>An icon that cannot be made so, a plain colour or a clock that ticks, stays the app's own.</li>
 * </ul>
 * Made on the thread of the icons, once for each icon and pair (IconThemes keeps it), never while drawing.
 */
final class MissingIcons {
    /** The larger side of a free-standing logo, in parts of what is seen of the icon. */
    private static final float LOGO = 0.60f;
    private static final int LEAST_SIDE = 144, MOST_SIDE = 288;

    private MissingIcons() {
    }

    /** The icon in these colours, or null when it has no sign. Not on the main thread. */
    static Drawable make(Context c, Drawable own, IconColors colors) {
        if (own == null || IconStyle.ticking(own)) return null;
        if (own instanceof SettingsIcon) return new SettingsIcon(colors);
        if (Build.VERSION.SDK_INT >= 33 && own instanceof AdaptiveIconDrawable adaptive) {
            Drawable mono = adaptive.getMonochrome();
            if (mono != null && IconThemes.hasMaskDetail(mono)) return colors.tinted(mono);
        }
        // As large as the layer of an icon of the grid; the sign has no use for more
        int side = Math.max(LEAST_SIDE, Math.min(MOST_SIDE, Math.round(Utilities.sIconTextureWidth / IconGlyph.SEEN)));
        Bitmap layer = null;
        try {
            layer = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
            boolean free = draw(own, layer);
            int[] sign = IconGlyph.of(pixels(layer), side, free);
            if (sign == null) return null;
            for (int i = 0; i < sign.length; i++) sign[i] = sign[i] << 24 | 0xFFFFFF;
            layer.setPixels(sign, 0, side, 0, 0, side, side);
            // Only its opacity is kept, a quarter of the memory of a picture. Not every Android has setPixels() for it
            Bitmap mask = layer.extractAlpha();
            BitmapDrawable foreground = new BitmapDrawable(c.getResources(), mask);
            foreground.setFilterBitmap(true);
            return colors.tinted(foreground);
        } catch (RuntimeException | OutOfMemoryError unsupported) {
            // A picture that only the hardware can draw, or one of an app that is broken
            return null;
        } finally {
            if (layer != null) layer.recycle();
        }
    }

    /** The two colours of an icon of a pack as it is shown, {@link IconGlyph#pair}. Not on the main thread. */
    static int[] pairOf(Drawable icon) {
        if (icon == null || IconStyle.ticking(icon)) return null;
        Bitmap layer = null;
        try {
            layer = Bitmap.createBitmap(LEAST_SIDE, LEAST_SIDE, Bitmap.Config.ARGB_8888);
            boolean free = draw(icon, layer);
            return IconGlyph.pair(pixels(layer), LEAST_SIDE, free);
        } catch (RuntimeException | OutOfMemoryError unsupported) {
            return null;
        } finally {
            if (layer != null) layer.recycle();
        }
    }

    /** Draws an icon so that it fills the layer of an adaptive icon. @return whether it is a logo without a ground */
    private static boolean draw(Drawable own, Bitmap layer) {
        Canvas canvas = new Canvas(layer);
        int side = layer.getWidth();
        if (!(own instanceof AdaptiveIconDrawable adaptive)) return place(own, canvas, side);
        AdaptiveIconContrast.drawLayer(adaptive.getBackground(), canvas, side);
        AdaptiveIconContrast.drawLayer(adaptive.getForeground(), canvas, side);
        return false;
    }

    private static int[] pixels(Bitmap layer) {
        int side = layer.getWidth();
        int[] pixels = new int[side * side];
        layer.getPixels(pixels, 0, side, 0, 0, side, side);
        return pixels;
    }

    /**
     * Draws a finished picture into the layer: one with a ground of its own so that the ground is what is seen of the icon,
     * a logo without one in the middle.
     *
     * @return whether it is a logo without a ground
     */
    private static boolean place(Drawable own, Canvas canvas, int side) {
        int width = Math.min(MOST_SIDE, Math.max(1, own.getIntrinsicWidth()));
        int height = Math.min(MOST_SIDE, Math.max(1, own.getIntrinsicHeight()));
        if (width == 1 || height == 1) width = height = LEAST_SIDE;
        Bitmap picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        try {
            own.setBounds(0, 0, width, height);
            own.draw(new Canvas(picture));
            int[] pixels = new int[width * height];
            picture.getPixels(pixels, 0, width, 0, 0, width, height);
            IconShapeFit fit = IconShapeFit.of(pixels, width, height);
            float seen = side * IconGlyph.SEEN, centerX, centerY, scale;
            if (fit.filled) {
                scale = seen / fit.side;
                centerX = fit.boxLeft + fit.side / 2;
                centerY = fit.boxTop + fit.side / 2;
            } else {
                float[] bounds = VisibleBounds.of(pixels, width, height);
                float left = bounds[0] * width, top = bounds[1] * height;
                float right = bounds[2] * width, bottom = bounds[3] * height;
                scale = seen * LOGO / Math.max(right - left, bottom - top);
                centerX = (left + right) / 2;
                centerY = (top + bottom) / 2;
            }
            canvas.translate(side / 2f - centerX * scale, side / 2f - centerY * scale);
            canvas.scale(scale, scale);
            Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
            paint.setColor(Color.BLACK);
            canvas.drawBitmap(picture, 0, 0, paint);
            return !fit.filled;
        } finally {
            picture.recycle();
        }
    }
}
