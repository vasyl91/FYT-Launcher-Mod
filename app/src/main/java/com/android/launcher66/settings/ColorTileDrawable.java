package com.android.launcher66.settings;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.core.graphics.ColorUtils;

import com.android.launcher66.ThemeAccent;

/**
 * The tile of the user's own colour in a background selector, and the tile for no background.
 *
 * <p>The rule: a tile shows the choice as it will look. The colour is painted with its transparency straight
 * onto what the selector shows behind its tiles (the wallpaper, or its colours), the way the picture tiles
 * are, so a colour that is half transparent lets half of the wallpaper through. A chequered ground under the
 * colour, as it was first made, showed something that is never on the screen.
 *
 * <p>A thin line around the tile, light with a dark one inside it, keeps a very transparent colour and the
 * tile for no background findable on any wallpaper; the tile for no background also has a line across it.
 * Rounded like the other tiles.
 *
 * <p>The tile of the user's colour has a "+" in its middle, with a colour and without one: it is the only tile that can
 * be changed (the owner, 2026-12-23). The sign is a lighter or a darker shade of the tile's own colour, with enough
 * contrast to be seen on it ({@link #SIGN_CONTRAST}). It lies on a wider one, white around a dark sign and black around a
 * light one, so that one of the two contrasts also with a wallpaper that shows through.
 */
final class ColorTileDrawable extends Drawable {

    private static final int OUTER_LINE = 0xB3FFFFFF;
    private static final int INNER_LINE = 0x66000000;
    /** The contrast of the "+" with the tile: what WCAG asks of a graphical object. */
    static final double SIGN_CONTRAST = 3;
    /** Half of the "+" as a share of the tile's side. */
    private static final float PLUS_ARM = 0.18f;

    private final Paint colour = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path sign = new Path();
    private final float radius;
    private final float lineWidth;
    private final Mark mark;

    /** What the tile has over its colour: a line from corner to corner, for no background, or the "+" of the own colour. */
    enum Mark { CROSSED, PLUS }

    /**
     * @param color       the colour with its alpha
     * @param radiusPx    the rounding of the tile
     * @param lineWidthPx the width of each of the two lines around it
     * @param mark        what is drawn over it
     */
    ColorTileDrawable(int color, float radiusPx, float lineWidthPx, Mark mark) {
        colour.setColor(color);
        radius = radiusPx;
        lineWidth = Math.max(1f, lineWidthPx);
        this.mark = mark;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(lineWidth);
        line.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    public void draw(Canvas canvas) {
        rect.set(getBounds());
        if (rect.isEmpty()) {
            return;
        }
        canvas.drawRoundRect(rect, radius, radius, colour);
        outline(canvas, lineWidth / 2f, OUTER_LINE);
        outline(canvas, lineWidth * 1.5f, INNER_LINE);
        if (mark == Mark.PLUS) {
            float arm = Math.min(rect.width(), rect.height()) * PLUS_ARM;
            int sign = plusColor(colour.getColor());
            plus(canvas, arm, arm * 0.5f, lighterSign(ground(colour.getColor())) ? 0xCC000000 : 0xCCFFFFFF);
            plus(canvas, arm, arm * 0.26f, sign);
        } else {
            float inset = radius * 0.3f + lineWidth * 2f;
            line.setColor(INNER_LINE);
            line.setStrokeWidth(lineWidth * 3f);
            canvas.drawLine(rect.left + inset, rect.bottom - inset, rect.right - inset, rect.top + inset, line);
            line.setColor(OUTER_LINE);
            line.setStrokeWidth(lineWidth);
            canvas.drawLine(rect.left + inset, rect.bottom - inset, rect.right - inset, rect.top + inset, line);
        }
    }

    private void plus(Canvas canvas, float arm, float width, int color) {
        float x = rect.centerX(), y = rect.centerY();
        line.setColor(color);
        line.setStrokeWidth(width);
        sign.rewind();
        sign.moveTo(x - arm, y);
        sign.lineTo(x + arm, y);
        sign.moveTo(x, y - arm);
        sign.lineTo(x, y + arm);
        // One path, so that a translucent shade is as strong where the two lines cross
        canvas.drawPath(sign, line);
    }

    /** The tile's colour over a middle grey, for the wallpaper behind it. */
    private static int ground(int tile) {
        return ColorUtils.compositeColors(tile, 0xFF808080);
    }

    /** Towards the end of the scale that is further away, where the contrast can always be reached. */
    private static boolean lighterSign(int ground) {
        return ThemeAccent.onColor(ground) == Color.WHITE;
    }

    /** The shade of the tile's colour nearest to it that has {@link #SIGN_CONTRAST} with it: the same hue, lighter or darker. */
    static int plusColor(int tile) {
        int ground = ground(tile);
        float step = lighterSign(ground) ? 0.01f : -0.01f;
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(ground, hsl);
        int sign = ground;
        while (ColorUtils.calculateContrast(sign, ground) < SIGN_CONTRAST && hsl[2] > 0f && hsl[2] < 1f
                || sign == ground) {
            hsl[2] = Math.max(0f, Math.min(1f, hsl[2] + step));
            sign = ColorUtils.HSLToColor(hsl);
        }
        return sign;
    }

    private void outline(Canvas canvas, float inset, int color) {
        line.setColor(color);
        line.setStrokeWidth(lineWidth);
        rect.set(getBounds());
        rect.inset(inset, inset);
        float r = Math.max(0f, radius - inset);
        canvas.drawRoundRect(rect, r, r, line);
        rect.set(getBounds());
    }

    @Override
    public void setAlpha(int alpha) {
        // The tile shows the stored transparency; it has none of its own
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        // not tinted
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
