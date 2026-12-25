package com.android.launcher66;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

import java.nio.IntBuffer;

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
 * Made on the thread of the icons, once for each icon and pair (IconThemes keeps it), never while drawing. The sign of an app
 * and its finished pictures are kept for the next start (IconSet), which then neither opens the app nor looks for the sign.
 */
final class MissingIcons {
    /** The larger side of a free-standing logo, in parts of what is seen of the icon. */
    private static final float LOGO = 0.60f;
    private static final int LEAST_SIDE = 144, MOST_SIDE = 288;
    /** A sign is kept as large as it is shown: that of the app itself is not made from a picture and is sharp at any size. */
    private static final int MOST_KEPT = 432;

    private MissingIcons() {
    }

    /**
     * The icon of an app in these colours, or null when it has no sign: with the sign that was found the last time, as long
     * as the app is the same. Not on the main thread.
     */
    static Drawable of(Context c, ComponentName app, IconColors colors) {
        if (SettingsIcon.is(app)) return new SettingsIcon(colors);
        String key = "sign:" + Utilities.sIconTextureWidth + ":" + IconSet.night(c) + app.flattenToShortString();
        String stamp = IconSet.stamp(c, app.getPackageName());
        try {
            int[] kept = IconSet.HOME.get(c, key, stamp);
            if (kept != null) return kept.length == 0 ? null : colors.tinted(unpack(c, kept));
            Drawable own = IconThemes.ownIcon(c, app);
            if (own == null || IconStyle.ticking(own)) return null;
            Drawable sign = sign(c, own);
            if (stamp != null) IconSet.HOME.put(key, stamp, sign == null ? new int[0] : pack(sign));
            return sign == null ? null : colors.tinted(sign);
        } catch (RuntimeException | OutOfMemoryError unsupported) {
            // A picture that only the hardware can draw, or one of an app that is broken
            return null;
        }
    }

    /** Where the finished pictures of such an icon are kept; null when it needs none. Not on the main thread. */
    static IconFrame frame(Context c, ComponentName app, Drawable made, IconColors colors, String shape) {
        // Without a shape the system draws the two layers as they are, and the launcher's own icon draws itself
        if (!(made instanceof AdaptiveIconDrawable) || LegacyIcons.NONE.equals(shape)) return null;
        return IconSet.HOME.frame(c, Long.toHexString(colors.packed()) + ":" + IconSet.night(c) + app.flattenToShortString(),
                shape, IconSet.stamp(c, app.getPackageName()));
    }

    /** The opacity of the sign, four pixels in each number. */
    private static int[] pack(Drawable sign) {
        int side = side(MOST_KEPT);
        Bitmap layer = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        try {
            AdaptiveIconContrast.drawLayer(sign, new Canvas(layer), side);
            int[] pixels = pixels(layer), four = new int[pixels.length / 4];
            for (int i = 0; i < pixels.length; i++) four[i / 4] |= (pixels[i] >>> 24) << 8 * (i % 4);
            return four;
        } finally {
            layer.recycle();
        }
    }

    private static Drawable unpack(Context c, int[] four) {
        int side = (int) Math.round(Math.sqrt(4.0 * four.length));
        Bitmap mask = Bitmap.createBitmap(side, side, Bitmap.Config.ALPHA_8);
        mask.copyPixelsFromBuffer(IntBuffer.wrap(four));
        return drawable(c, mask);
    }

    /** As large as the layer of an icon of the grid, in whole groups of four pixels. */
    private static int side(int most) {
        return Math.max(LEAST_SIDE, Math.min(most, Math.round(Utilities.sIconTextureWidth / IconGlyph.SEEN) + 3 & ~3));
    }

    /** The icon in these colours, or null when it has no sign. Not on the main thread. */
    static Drawable make(Context c, Drawable own, IconColors colors) {
        if (own == null || IconStyle.ticking(own)) return null;
        if (own instanceof SettingsIcon) return new SettingsIcon(colors);
        try {
            Drawable sign = sign(c, own);
            return sign == null ? null : colors.tinted(sign);
        } catch (RuntimeException | OutOfMemoryError unsupported) {
            return null;
        }
    }

    private static Drawable sign(Context c, Drawable own) {
        if (Build.VERSION.SDK_INT >= 33 && own instanceof AdaptiveIconDrawable adaptive) {
            Drawable mono = adaptive.getMonochrome();
            if (mono != null && IconThemes.hasMaskDetail(mono)) return mono;
        }
        // The sign has no use for more
        int side = side(MOST_SIDE);
        Bitmap layer = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        try {
            boolean free = draw(own, layer);
            int[] sign = IconGlyph.of(pixels(layer), side, free);
            if (sign == null) return null;
            for (int i = 0; i < sign.length; i++) sign[i] = sign[i] << 24 | 0xFFFFFF;
            layer.setPixels(sign, 0, side, 0, 0, side, side);
            // Only its opacity is kept, a quarter of the memory of a picture. Not every Android has setPixels() for it
            return drawable(c, layer.extractAlpha());
        } finally {
            layer.recycle();
        }
    }

    private static Drawable drawable(Context c, Bitmap mask) {
        BitmapDrawable sign = new BitmapDrawable(c.getResources(), mask);
        sign.setFilterBitmap(true);
        return sign;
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
