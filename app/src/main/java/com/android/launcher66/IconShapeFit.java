package com.android.launcher66;

import java.util.Arrays;

/**
 * Decides how an app's picture fills an icon shape (IconStyle.reshape). It reads ARGB pixels only, so it is plain
 * Java and tested on the JVM.
 *
 * <p>Clipping the picture with the shape is not enough (the owner, 2026-12-14): most pictures already carry the
 * system's own outline, a circle or a squircle, so a Teardrop clipped out of a circle is still a circle where the
 * Teardrop has its sharp corner. So the picture is measured first:
 * <ul>
 *   <li>A <b>filled</b> picture is a background with a logo on it: its opaque pixels cover most of a roughly square
 *       box. The shape takes that box and is filled with the colours at the rim of the background, each carried
 *       outward in its own direction from the centre ({@link #backdrop}), so a gradient goes on without a seam;
 *       the picture stays where it is on top, cut by the shape. Where the shape reaches past the old outline, the
 *       rim continues the background; where it is smaller, the shape cuts the picture.</li>
 *   <li>Any other picture is a free-standing logo. The shape is drawn nearly as large as the picture, in a colour
 *       that matches the logo ({@link #matching}: its main hue, very light, or dark under a light logo), and the logo
 *       sits in its middle at {@link #LOGO} of its side, as the system shows such icons. Until 2026-12-14 the shape
 *       was white; the owner asked for "a background that matches" the legacy icons.</li>
 * </ul>
 * A picture is never enlarged by more than {@link #MOST_ENLARGED}, so a small logo does not turn blurred.
 */
final class IconShapeFit {
    /** The alpha from which a pixel counts as part of the picture: lighter pixels are shadows and soft edges. */
    static final int OPAQUE = 128;
    /** How much of its box a filled picture covers at least; a circle covers 0.785 of its box. */
    static final float FILLED_COVERAGE = 0.70f;
    /** The side of a free-standing logo against the shape's side. */
    static final float LOGO = 0.70f;
    /** The shape of a free-standing logo takes at least this much of the picture's shorter side. */
    static final float FREE_SIDE = 0.90f;
    static final float MOST_ENLARGED = 1.25f;
    /** The rim colour is sampled on this many rays from the centre ... */
    static final int RAYS = 72;
    /** ... at this part of the distance from the centre to the edge of the picture on the ray. */
    static final float RIM = 0.88f;
    static final int WHITE = 0xFFFFFFFF;

    /** The square of the shape in the picture's pixels. */
    final float boxLeft, boxTop, side;
    /** Maps the picture into the result: x' = x * scale + dx. */
    final float scale, dx, dy;
    /** The colour that fills the shape under the picture: the rim's median, or {@link #matching} under a logo. */
    final int background;
    final boolean filled;
    /** The rim's colour on each of the {@link #RAYS} rays, smoothed; null under a free-standing logo. */
    final int[] rims;
    private final float centerX, centerY;

    private IconShapeFit(float boxLeft, float boxTop, float side, float scale, float dx, float dy, int background,
            boolean filled, int[] rims, float centerX, float centerY) {
        this.boxLeft = boxLeft;
        this.boxTop = boxTop;
        this.side = side;
        this.scale = scale;
        this.dx = dx;
        this.dy = dy;
        this.background = background;
        this.filled = filled;
        this.rims = rims;
        this.centerX = centerX;
        this.centerY = centerY;
    }

    static IconShapeFit of(int[] argb, int width, int height) {
        int left = width, top = height, right = -1, bottom = -1, count = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if ((argb[y * width + x] >>> 24) < OPAQUE) continue;
                count++;
                if (x < left) left = x;
                if (x > right) right = x;
                if (y < top) top = y;
                if (y > bottom) bottom = y;
            }
        }
        float shorter = Math.min(width, height);
        if (count == 0) {
            float side = shorter * FREE_SIDE;
            return new IconShapeFit((width - side) / 2f, (height - side) / 2f, side, 1f, 0f, 0f, WHITE, false, null,
                    width / 2f, height / 2f);
        }
        int boxWidth = right - left + 1, boxHeight = bottom - top + 1;
        float centerX = (left + right + 1) / 2f, centerY = (top + bottom + 1) / 2f;
        float aspect = boxWidth / (float) boxHeight;
        float coverage = count / (float) (boxWidth * boxHeight);
        int bigger = Math.max(boxWidth, boxHeight);
        if (coverage >= FILLED_COVERAGE && aspect >= 0.8f && aspect <= 1.25f && bigger >= shorter / 2f) {
            int[] rays = rays(argb, width, height, centerX, centerY, bigger / 2f);
            int rim = median(rays);
            if (rim != 0) {
                return new IconShapeFit(centerX - bigger / 2f, centerY - bigger / 2f, bigger, 1f, 0f, 0f, rim,
                        true, smooth(rays, rim), centerX, centerY);
            }
        }
        float side = Math.min(shorter, Math.max(bigger, shorter * FREE_SIDE));
        float scale = Math.min(MOST_ENLARGED, side * LOGO / bigger);
        float boxLeft = (width - side) / 2f, boxTop = (height - side) / 2f;
        float dx = width / 2f - centerX * scale, dy = height / 2f - centerY * scale;
        return new IconShapeFit(boxLeft, boxTop, side, scale, dx, dy, matching(argb, width, height), false, null,
                width / 2f, height / 2f);
    }

    /** Hues are counted in bins of this many degrees. */
    private static final int HUE_BIN = 10;
    /** The lightness (HSL) of the light background and of the dark one. */
    static final float LIGHT = 0.88f, DARK = 0.28f;
    /** The least contrast (WCAG ratio) a logo needs on the light background; below it the dark one is taken. */
    static final double LEAST_CONTRAST = 1.45;

    /**
     * The background of a free-standing logo, in a colour that matches it: the logo's main hue (the three neighbouring
     * bins of {@link #HUE_BIN} degrees that hold the most colourful pixels, weighted by their saturation) at nine
     * tenths of its saturation and the lightness {@link #LIGHT}, a pastel. A logo too light to be seen on that (a white or a yellow one, less
     * than {@link #LEAST_CONTRAST} against it) gets the same hue dark instead ({@link #DARK}). A logo with little
     * colour (black, grey, white: fewer than a tenth of its pixels colourful) gets a light or a dark grey.
     */
    static int matching(int[] argb, int width, int height) {
        int bins = 360 / HUE_BIN;
        float[] weight = new float[bins];
        int[] counted = new int[bins];
        int opaque = 0, colourful = 0;
        double luminance = 0;
        for (int i = 0; i < width * height; i++) {
            int c = argb[i];
            if ((c >>> 24) < OPAQUE) continue;
            opaque++;
            float r = ((c >> 16) & 0xFF) / 255f, g = ((c >> 8) & 0xFF) / 255f, b = (c & 0xFF) / 255f;
            luminance += luminance(c);
            float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
            float lightness = (max + min) / 2, chroma = max - min;
            float saturation = chroma == 0 ? 0 : chroma / (1 - Math.abs(2 * lightness - 1));
            // Nearly black, nearly white and greyish pixels say nothing of the logo's colour
            if (saturation < 0.25f || lightness < 0.12f || lightness > 0.92f) continue;
            int bin = Math.min(bins - 1, (int) (hue(r, g, b, max, chroma) / HUE_BIN));
            weight[bin] += saturation;
            counted[bin]++;
            colourful++;
        }
        if (opaque == 0) return WHITE;
        float hue = 0, saturation = 0;
        if (colourful > 0 && colourful * 10 >= opaque) {
            int best = 0;
            float most = -1;
            for (int i = 0; i < bins; i++) {
                float around = weight[Math.floorMod(i - 1, bins)] + weight[i] + weight[(i + 1) % bins];
                if (around > most) {
                    most = around;
                    best = i;
                }
            }
            double x = 0, y = 0, sum = 0;
            int pixels = 0;
            for (int k = -1; k <= 1; k++) {
                int i = Math.floorMod(best + k, bins);
                double angle = Math.toRadians((i + 0.5) * HUE_BIN);
                x += weight[i] * Math.cos(angle);
                y += weight[i] * Math.sin(angle);
                sum += weight[i];
                pixels += counted[i];
            }
            hue = (float) Math.toDegrees(Math.atan2(y, x));
            if (hue < 0) hue += 360;
            saturation = (float) (sum / pixels);
        }
        double logo = luminance / opaque;
        int light = hsl(hue, Math.min(1f, saturation * 0.9f), LIGHT);
        if (contrast(luminance(light), logo) >= LEAST_CONTRAST) return light;
        return hsl(hue, Math.min(saturation, 0.8f), DARK);
    }

    /** The hue in degrees, 0 to 360, of a colour whose channels are 0 to 1. */
    private static float hue(float r, float g, float b, float max, float chroma) {
        if (chroma == 0) return 0;
        float h;
        if (max == r) h = ((g - b) / chroma) % 6;
        else if (max == g) h = (b - r) / chroma + 2;
        else h = (r - g) / chroma + 4;
        h *= 60;
        return h < 0 ? h + 360 : h;
    }

    /** An opaque colour from its hue (degrees), saturation and lightness (0 to 1). */
    static int hsl(float hue, float saturation, float lightness) {
        float chroma = (1 - Math.abs(2 * lightness - 1)) * saturation;
        float part = chroma * (1 - Math.abs((hue / 60f) % 2 - 1));
        float m = lightness - chroma / 2;
        float r, g, b;
        int sector = (int) (hue / 60f) % 6;
        switch (sector) {
            case 0: r = chroma; g = part; b = 0; break;
            case 1: r = part; g = chroma; b = 0; break;
            case 2: r = 0; g = chroma; b = part; break;
            case 3: r = 0; g = part; b = chroma; break;
            case 4: r = part; g = 0; b = chroma; break;
            default: r = chroma; g = 0; b = part; break;
        }
        return 0xFF000000 | channel(r + m) << 16 | channel(g + m) << 8 | channel(b + m);
    }

    private static int channel(float value) {
        return Math.max(0, Math.min(255, Math.round(value * 255)));
    }

    /** The relative luminance (WCAG) of an opaque colour. */
    static double luminance(int color) {
        double[] linear = Channels.LINEAR;
        return 0.2126 * linear[(color >> 16) & 0xFF] + 0.7152 * linear[(color >> 8) & 0xFF]
                + 0.0722 * linear[color & 0xFF];
    }

    // Only logos need luminance. Preserve the float division used for each
    // 8-bit channel, but do the power calculation once per value, not per pixel.
    private static final class Channels {
        static final double[] LINEAR = new double[256];
        static {
            for (int i = 0; i < LINEAR.length; i++) {
                float c = i / 255f;
                LINEAR[i] = c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
            }
        }
    }

    boolean needsRimBlending() {
        if (rims != null) {
            for (int rim : rims) if (rim != background) return true;
        }
        return false;
    }

    /** The contrast ratio (WCAG) of two luminances. */
    static double contrast(double a, double b) {
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    /**
     * What fills the shape under the picture, one ARGB value for each of its pixels: under a filled picture each
     * pixel takes the rim's colour in its direction from the centre, blended between the two nearest rays; under a
     * logo it is white. Where the picture is opaque it hides the backdrop, so those pixels take the median and the
     * work, a few angles per icon, is spent on the rest.
     */
    int[] backdrop(int[] argb, int width, int height) {
        int[] out = new int[width * height];
        Arrays.fill(out, background);
        // Keep the same bitmap shader and edge antialiasing. A uniform rim
        // needs no per-pixel angles or interpolation after filling the array.
        if (!needsRimBlending()) return out;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if ((argb[y * width + x] >>> 24) == 0xFF) continue;
                double angle = Math.atan2(y + .5 - centerY, x + .5 - centerX);
                if (angle < 0) angle += 2 * Math.PI;
                double at = angle / (2 * Math.PI) * RAYS;
                int first = (int) Math.floor(at) % RAYS;
                int second = (first + 1) % RAYS;
                out[y * width + x] = blend(rims[first], rims[second], (float) (at - Math.floor(at)));
            }
        }
        return out;
    }

    private static int blend(int a, int b, float t) {
        int red = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int green = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int blue = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    /** Rays to each side whose median replaces a ray's colour: 15 degrees, wider than a logo's thin part. */
    static final int WINDOW = 3;

    /**
     * The median of each channel over the rays around each ray, so a logo that reaches the rim on a few rays does
     * not streak into the background, while a gradient, which changes slowly around the rim, stays. A ray that
     * found no rim takes {@code fallback}.
     */
    static int[] smooth(int[] rays, int fallback) {
        int[] out = new int[RAYS];
        int[] red = new int[2 * WINDOW + 1], green = new int[2 * WINDOW + 1], blue = new int[2 * WINDOW + 1];
        for (int i = 0; i < RAYS; i++) {
            int n = 0;
            for (int k = -WINDOW; k <= WINDOW; k++) {
                int c = rays[Math.floorMod(i + k, RAYS)];
                if (c == 0) continue;
                red[n] = (c >> 16) & 0xFF;
                green[n] = (c >> 8) & 0xFF;
                blue[n] = c & 0xFF;
                n++;
            }
            out[i] = n == 0 ? fallback
                    : 0xFF000000 | median(red, n) << 16 | median(green, n) << 8 | median(blue, n);
        }
        return out;
    }

    /**
     * The colour at the rim of a filled picture on each ray from the centre (0 where a ray finds none): the pixel
     * at {@link #RIM} of the distance to the last opaque pixel on the ray.
     */
    static int[] rays(int[] argb, int width, int height, float centerX, float centerY, float reach) {
        int[] out = new int[RAYS];
        for (int i = 0; i < RAYS; i++) {
            double angle = 2 * Math.PI * i / RAYS;
            double cos = Math.cos(angle), sin = Math.sin(angle);
            float edge = 0;
            for (float d = 0; d <= reach * 1.5f; d += 1f) {
                int x = (int) Math.floor(centerX + cos * d), y = (int) Math.floor(centerY + sin * d);
                if (x < 0 || y < 0 || x >= width || y >= height) break;
                if ((argb[y * width + x] >>> 24) >= OPAQUE) edge = d;
            }
            if (edge <= 0) continue;
            int x = (int) Math.floor(centerX + cos * edge * RIM), y = (int) Math.floor(centerY + sin * edge * RIM);
            if (x < 0 || y < 0 || x >= width || y >= height) continue;
            int pixel = argb[y * width + x];
            if ((pixel >>> 24) < 200) continue;
            out[i] = 0xFF000000 | (pixel & 0xFFFFFF);
        }
        return out;
    }

    /** The median of each channel over the rays that found a rim, or 0 when none did. */
    static int median(int[] rays) {
        int[] red = new int[RAYS], green = new int[RAYS], blue = new int[RAYS];
        int n = 0;
        for (int c : rays) {
            if (c == 0) continue;
            red[n] = (c >> 16) & 0xFF;
            green[n] = (c >> 8) & 0xFF;
            blue[n] = c & 0xFF;
            n++;
        }
        if (n == 0) return 0;
        return 0xFF000000 | median(red, n) << 16 | median(green, n) << 8 | median(blue, n);
    }

    private static int median(int[] values, int n) {
        int[] sorted = Arrays.copyOf(values, n);
        Arrays.sort(sorted);
        return sorted[n / 2];
    }
}
