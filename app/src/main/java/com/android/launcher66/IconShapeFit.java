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
 *   <li>Any other picture is a free-standing logo. The shape is drawn in white, nearly as large as the picture,
 *       and the logo sits in its middle at {@link #LOGO} of its side, as the system shows such icons.</li>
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
    /** The colour that fills the shape under the picture: the rim's median, or white under a logo. */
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
        return new IconShapeFit(boxLeft, boxTop, side, scale, dx, dy, WHITE, false, null, width / 2f, height / 2f);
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
        if (rims == null) return out;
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
