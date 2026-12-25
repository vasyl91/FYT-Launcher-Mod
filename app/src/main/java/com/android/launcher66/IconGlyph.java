package com.android.launcher66;

/**
 * Makes the one-coloured sign of an icon in two colours out of an app's own picture, for an app that the icon pack does
 * not have (the owner, 2026-12-25; MissingIcons). It reads ARGB pixels and gives the opacity of the sign at each of them,
 * so it is plain Java and the two colours are not its business: the sign is drawn in one of them over the other. Which two
 * these are can be read from the icons of the pack in the same way ({@link #pair}, {@link #common}).
 *
 * <p>The rules:
 * <ul>
 *   <li>The picture is a square as large as a layer of an adaptive icon: the circle that is seen of it has two thirds of
 *       its side ({@link #SEEN}).</li>
 *   <li><b>A ground with a logo on it</b> has one colour, or one that changes evenly from side to side, all round the rim
 *       of that circle ({@link Ground}). What differs from it is the sign, whether the ground is dark or light: the
 *       icons of a pack all have the same ground.</li>
 *   <li><b>A free-standing logo</b> is the sign as it is; everything transparent is ground.</li>
 *   <li>Where a sign has clearly lighter and darker parts, those that stand out less are fainter, down to
 *       {@link #FAINTEST}, so a logo of several colours does not become a blot.</li>
 *   <li><b>A picture without such a ground</b>, a photo or a pattern, keeps its shades from the lightest to the darkest,
 *       turned over where its rim is dark, so that here too the ground is the rim.</li>
 *   <li>A picture that is one plain colour has no sign: null, and the app keeps its icon.</li>
 *   <li><b>A pack has two colours of its own when more than half of its icons that were looked at are in the same two</b>,
 *       the ground and the strongest colour of the sign. In a pack whose icons have all kinds of colours no two agree.</li>
 * </ul>
 */
final class IconGlyph {
    /** The part of the layer's side that is seen: 72 of 108 dp. */
    static final float SEEN = 72f / 108f;
    static final float FAINTEST = 0.5f;
    /** The rim of the ground is looked at here, in parts of the side from the middle: just inside of what is seen. */
    private static final float RIM = 0.30f;
    private static final int RIM_SAMPLES = 48;
    /** So many of the samples have to agree on the ground; the others may be a logo that reaches the rim. */
    private static final int RIM_AGREE = 34;
    /** A channel's difference from the ground that is still the ground, and the one from which it is wholly the sign. */
    private static final int QUIET = 14, CLEAR = 76;
    /** The least spread of brightness (0 to 1) that counts as lighter and darker parts of one sign. */
    private static final float TONES = 0.18f;
    /** The sign takes at least and at most this share of the circle that is seen. */
    private static final float LEAST = 0.008f, MOST = 0.80f;

    private IconGlyph() {
    }

    /**
     * The opacity of the sign, 0 to 255 for each pixel, or null when the picture has none.
     *
     * @param free a free-standing logo, else a picture that fills the layer
     */
    static int[] of(int[] argb, int side, boolean free) {
        if (free) return logo(argb);
        Ground ground = Ground.of(argb, side);
        if (ground != null) {
            int[] sign = onGround(argb, side, ground);
            float share = share(sign, side);
            if (share >= LEAST && share <= MOST) return sign;
            if (share < LEAST) return null;
        }
        return shades(argb, side);
    }

    /** Colours that differ by no more than this in every channel are one: a pack may shade its lines a little. */
    private static final int SAME = 28;

    /**
     * The colours of an icon that is a sign in one colour: that of the sign and that of the ground, only the first when
     * there is no ground, or null when it is a picture of another kind.
     */
    static int[] pair(int[] argb, int side, boolean free) {
        Ground ground = free ? null : Ground.of(argb, side);
        if (ground == null && !(free |= bare(argb, side))) return null;
        int[] away = new int[argb.length];
        int count = 0, middle = side / 2;
        int[] distances = new int[256];
        for (int i = 0; i < argb.length; i++) {
            if ((argb[i] >>> 24) < 200) continue;
            // A logo without a ground has nothing to stand out from: all of it counts
            away[i] = free ? 255 : distance(argb[i], ground.at(i % side, i / side));
            if (away[i] < CLEAR) continue;
            distances[away[i]]++;
            count++;
        }
        if (count < argb.length * LEAST / 4) return null;
        // The edges of thin lines are mixed with the ground: only what stands out the most is the colour itself
        int most = 255;
        for (int left = count / 20; most > CLEAR && left >= distances[most]; most--) left -= distances[most];
        int least = Math.max(CLEAR, most * 85 / 100), strong = 0, best = -1;
        java.util.HashMap<Integer, Integer> bins = new java.util.HashMap<>();
        for (int i = 0; i < argb.length; i++) {
            if (away[i] < least) continue;
            strong++;
            int bin = argb[i] >> 3 & 0x1F1F1F;
            if (bins.merge(bin, 1, Integer::sum) > (best < 0 ? 0 : bins.get(best))) best = bin;
        }
        int near = best << 3 | 0x040404, like = 0, red = 0, green = 0, blue = 0;
        for (int i = 0; i < argb.length; i++) {
            if (away[i] < least || distance(argb[i], near) > SAME / 2) continue;
            like++;
            red += (argb[i] >> 16) & 0xFF;
            green += (argb[i] >> 8) & 0xFF;
            blue += argb[i] & 0xFF;
        }
        if (like * 5 < strong * 3) return null;
        int ink = 0xFF << 24 | (red + like / 2) / like << 16 | (green + like / 2) / like << 8 | (blue + like / 2) / like;
        return free ? new int[] {ink} : new int[] {ink, ground.at(middle, middle)};
    }

    /** Whether there is nothing round the rim of what is seen: the ground of an adaptive icon can be transparent. */
    private static boolean bare(int[] argb, int side) {
        int empty = 0;
        for (int i = 0; i < RIM_SAMPLES; i++) {
            double angle = 2 * Math.PI * i / RIM_SAMPLES;
            int x = (int) (side * (0.5 + RIM * Math.cos(angle))), y = (int) (side * (0.5 + RIM * Math.sin(angle)));
            if ((argb[y * side + x] >>> 24) < 16) empty++;
        }
        return empty >= RIM_AGREE;
    }

    /** The pair that more than half of these have, null for an icon without one; else null. The first of them wins a tie. */
    static int[] common(java.util.List<int[]> pairs) {
        int[] best = null;
        int most = pairs.size() / 2;
        for (int[] pair : pairs) {
            if (pair == null) continue;
            int like = 0;
            for (int[] other : pairs) {
                if (other != null && other.length == pair.length && distance(pair[0], other[0]) <= SAME
                        && (pair.length == 1 || distance(pair[1], other[1]) <= SAME)) like++;
            }
            if (like > most) {
                most = like;
                best = pair;
            }
        }
        return best;
    }

    /** What differs from the ground. */
    private static int[] onGround(int[] argb, int side, Ground ground) {
        int[] sign = new int[argb.length];
        float[] stands = new float[argb.length];
        Spread spread = new Spread();
        // Against the middle of the ground: a sign of one colour is one shade over a gradient too
        float middle = brightness(ground.at(side / 2, side / 2));
        for (int i = 0; i < argb.length; i++) {
            int pixel = argb[i], opaque = pixel >>> 24;
            if (opaque == 0) continue;
            int under = ground.at(i % side, i / side);
            int cover = Math.min(255, Math.max(0, distance(pixel, under) - ground.quiet) * 255 / (CLEAR - QUIET));
            sign[i] = cover * opaque / 255;
            if (sign[i] == 0) continue;
            stands[i] = Math.abs(brightness(pixel) - middle);
            if (sign[i] >= 128) spread.add(stands[i]);
        }
        fade(sign, stands, spread);
        return sign;
    }

    /** The parts that most of the logo is like are the strongest, be they the light or the dark ones. */
    private static int[] logo(int[] argb) {
        int[] sign = new int[argb.length];
        float[] stands = new float[argb.length];
        Spread spread = new Spread();
        for (int i = 0; i < argb.length; i++) {
            sign[i] = argb[i] >>> 24;
            stands[i] = brightness(argb[i]);
            if (sign[i] >= 128) spread.add(stands[i]);
        }
        if (spread.count == 0) return null;
        float low = spread.at(0.05f), high = spread.at(0.95f);
        if (spread.at(0.5f) < (low + high) / 2) {
            spread = new Spread();
            for (int i = 0; i < argb.length; i++) {
                stands[i] = 1 - stands[i];
                if (sign[i] >= 128) spread.add(stands[i]);
            }
        }
        fade(sign, stands, spread);
        return sign;
    }

    private static void fade(int[] sign, float[] stands, Spread spread) {
        if (spread.count == 0) return;
        float low = spread.at(0.05f), high = spread.at(0.90f);
        if (high - low < TONES) return;
        for (int i = 0; i < sign.length; i++) {
            if (sign[i] == 0) continue;
            float part = Math.max(0, Math.min(1, (stands[i] - low) / (high - low)));
            sign[i] = Math.round(sign[i] * (FAINTEST + (1 - FAINTEST) * part));
        }
    }

    /** Every shade of a picture without a ground of its own. */
    private static int[] shades(int[] argb, int side) {
        Spread seen = new Spread(), rim = new Spread();
        float middle = (side - 1) / 2f, radius = side * SEEN / 2;
        for (int i = 0; i < argb.length; i++) {
            if ((argb[i] >>> 24) < 128) continue;
            float x = i % side - middle, y = i / side - middle;
            float away = (float) Math.sqrt(x * x + y * y);
            if (away > radius) continue;
            float bright = brightness(argb[i]);
            seen.add(bright);
            if (away > radius * 0.8f) rim.add(bright);
        }
        if (seen.count == 0) return null;
        float low = seen.at(0.03f), high = seen.at(0.97f);
        if (high - low < TONES / 2) return null;
        boolean dark = rim.count > 0 && rim.at(0.5f) < (low + high) / 2;
        int[] sign = new int[argb.length];
        for (int i = 0; i < argb.length; i++) {
            float part = Math.max(0, Math.min(1, (brightness(argb[i]) - low) / (high - low)));
            sign[i] = Math.round((argb[i] >>> 24) * (dark ? part : 1 - part));
        }
        return sign;
    }

    /** How much of the circle that is seen the sign takes. */
    private static float share(int[] sign, int side) {
        float middle = (side - 1) / 2f, radius = side * SEEN / 2;
        int seen = 0, taken = 0;
        for (int i = 0; i < sign.length; i++) {
            float x = i % side - middle, y = i / side - middle;
            if (x * x + y * y > radius * radius) continue;
            seen++;
            if (sign[i] >= 96) taken++;
        }
        return seen == 0 ? 0 : taken / (float) seen;
    }

    /** How bright a colour looks, 0 to 1; without gamma, as only the order and the spread count. */
    private static float brightness(int color) {
        return (0.299f * ((color >> 16) & 0xFF) + 0.587f * ((color >> 8) & 0xFF) + 0.114f * (color & 0xFF)) / 255f;
    }

    private static int distance(int a, int b) {
        return Math.max(Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF)),
                Math.max(Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF)), Math.abs((a & 0xFF) - (b & 0xFF))));
    }

    /** How values from 0 to 1 are spread, without keeping them. */
    private static final class Spread {
        private final int[] bins = new int[64];
        int count;

        void add(float value) {
            bins[Math.max(0, Math.min(63, (int) (value * 64)))]++;
            count++;
        }

        /** The value that this part of all is below. */
        float at(float part) {
            int left = Math.round(part * count);
            for (int i = 0; i < 64; i++) {
                left -= bins[i];
                if (left <= 0) return (i + 0.5f) / 64;
            }
            return 1;
        }
    }

    /**
     * The colour under a logo: a plane for each channel over the picture, laid through the samples at the rim, so that a
     * plain colour and a gradient from side to side are one thing. Samples that do not fit are left out, as long as
     * enough of them agree.
     */
    private static final class Ground {
        private final float[] base = new float[3], across = new float[3], down = new float[3];
        private final float middle;
        /** The difference that is still the ground: larger where the samples fit less well. */
        int quiet;

        private Ground(int side) {
            middle = (side - 1) / 2f;
        }

        static Ground of(int[] argb, int side) {
            Ground ground = new Ground(side);
            int[] colors = new int[RIM_SAMPLES];
            float[] xs = new float[RIM_SAMPLES], ys = new float[RIM_SAMPLES];
            boolean[] fits = new boolean[RIM_SAMPLES];
            int count = 0;
            for (int i = 0; i < RIM_SAMPLES; i++) {
                double angle = 2 * Math.PI * i / RIM_SAMPLES;
                int x = (int) Math.round(ground.middle + side * RIM * Math.cos(angle));
                int y = (int) Math.round(ground.middle + side * RIM * Math.sin(angle));
                int pixel = argb[y * side + x];
                if ((pixel >>> 24) < 200) continue;
                colors[count] = pixel;
                xs[count] = x - ground.middle;
                ys[count] = y - ground.middle;
                fits[count++] = true;
            }
            if (count < RIM_AGREE) return null;
            // First what most samples have in common, so that a logo at the rim does not tilt the plane
            int common = common(colors, count);
            boolean plain = common >= 0;
            if (plain) {
                for (int i = 0; i < count; i++) fits[i] = distance(colors[i], colors[common]) <= QUIET;
            }
            for (int round = 0; round < 4; round++) {
                if (!ground.lay(colors, xs, ys, fits, count, plain)) return null;
                float limit = plain ? QUIET : round == 0 ? 60 : round == 1 ? 32 : 18;
                int agree = 0;
                float worst = 0;
                for (int i = 0; i < count; i++) {
                    float off = ground.off(colors[i], xs[i], ys[i]);
                    fits[i] = off <= limit;
                    if (!fits[i]) continue;
                    agree++;
                    worst = Math.max(worst, off);
                }
                if (agree < RIM_AGREE) return null;
                ground.quiet = QUIET + Math.round(plain ? 0 : worst / 2 + 6);
            }
            return ground;
        }

        /** The sample that at least {@link #RIM_AGREE} samples are like; -1 for none. */
        private static int common(int[] colors, int count) {
            int best = -1, most = RIM_AGREE - 1;
            for (int i = 0; i < count; i++) {
                int like = 0;
                for (int k = 0; k < count; k++) if (distance(colors[i], colors[k]) <= QUIET / 2) like++;
                if (like > most) {
                    most = like;
                    best = i;
                }
            }
            return best;
        }

        /** Least squares for the samples that fit; false when they do not surround the middle. */
        private boolean lay(int[] colors, float[] xs, float[] ys, boolean[] fits, int count, boolean plain) {
            double n = 0, x = 0, y = 0, xx = 0, yy = 0, xy = 0;
            for (int i = 0; i < count; i++) {
                if (!fits[i]) continue;
                n++;
                x += xs[i];
                y += ys[i];
                xx += xs[i] * xs[i];
                yy += ys[i] * ys[i];
                xy += xs[i] * ys[i];
            }
            if (n < 3) return false;
            double sxx = xx - x * x / n, syy = yy - y * y / n, sxy = xy - x * y / n;
            double det = sxx * syy - sxy * sxy;
            if (!plain && det < 1e-3 * sxx * syy) return false;
            for (int channel = 0; channel < 3; channel++) {
                int shift = 16 - 8 * channel;
                double c = 0, cx = 0, cy = 0;
                for (int i = 0; i < count; i++) {
                    if (!fits[i]) continue;
                    int value = (colors[i] >> shift) & 0xFF;
                    c += value;
                    cx += value * xs[i];
                    cy += value * ys[i];
                }
                double scx = cx - c * x / n, scy = cy - c * y / n;
                double a = plain ? 0 : (scx * syy - scy * sxy) / det, b = plain ? 0 : (scy * sxx - scx * sxy) / det;
                across[channel] = (float) a;
                down[channel] = (float) b;
                base[channel] = (float) ((c - a * x - b * y) / n);
            }
            return true;
        }

        private float channel(int channel, float x, float y) {
            return base[channel] + across[channel] * x + down[channel] * y;
        }

        private float off(int color, float x, float y) {
            float most = 0;
            for (int channel = 0; channel < 3; channel++) {
                most = Math.max(most, Math.abs(((color >> (16 - 8 * channel)) & 0xFF) - channel(channel, x, y)));
            }
            return most;
        }

        int at(int x, int y) {
            int color = 0xFF;
            for (int channel = 0; channel < 3; channel++) {
                int value = Math.max(0, Math.min(255, Math.round(channel(channel, x - middle, y - middle))));
                color = color << 8 | value;
            }
            return color;
        }
    }
}
