package com.fyt.widget;

import android.graphics.Paint;
import android.os.Build;
import android.text.Layout;
import android.text.TextPaint;
import android.widget.TextView;

/**
 * Finds the largest text size that fits by halving the range down to {@link #STEP}.
 * {@link BarDateLine} measures in pixels and rejects sizes that exceed the available width.
 *
 * <p>Rule: the result is never below the floor, and never above the upper end the search arrived at; while no tried
 * size fits, the start size is kept (within those bounds).
 */
public final class TextSizeSearch {

    public static float fit(TextView line, int width, int height, float heightShare) {
        TextPaint paint = new TextPaint(line.getPaint());
        Paint.FontMetricsInt metrics = new Paint.FontMetricsInt();
        int target = Math.max(1, (int) (height * heightShare));
        return largest(0f, height, 0f, target, px -> {
            paint.setTextSize(px);
            if (Layout.getDesiredWidth(line.getText(), paint) > width - 1) return Integer.MAX_VALUE;
            paint.getFontMetricsInt(metrics);
            return metrics.bottom - metrics.top;
        }, 1f);
    }

    /**
     * The size at which a line of text, from the top of its letters to the bottom, is {@code height} px high, whatever
     * its width. For a view without extra font padding ({@link #tight}).
     */
    public static float byHeight(TextPaint paint, float height) {
        Paint.FontMetrics metrics = metrics(paint);
        return size(height, metrics.descent - metrics.ascent);
    }

    /** The same for a view with font padding: {@code height} is that of the whole line, with the room above and below. */
    public static float byLine(TextPaint paint, float height) {
        Paint.FontMetrics metrics = metrics(paint);
        return size(height, metrics.bottom - metrics.top);
    }

    private static Paint.FontMetrics metrics(TextPaint paint) {
        TextPaint sample = new TextPaint(paint);
        sample.setTextSize(SAMPLE);
        return sample.getFontMetrics();
    }

    private static float size(float height, float line) {
        return Math.max(1f, line > 0f ? height * SAMPLE / line : height);
    }

    private static final float SAMPLE = 100f;

    /** A line as high as {@link #byHeight} says, also where a letter comes from a font with taller lines. */
    public static void tight(TextView view, boolean tight) {
        view.setIncludeFontPadding(!tight);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) view.setFallbackLineSpacing(!tight);
    }

    /** The search stops when the range is this narrow. */
    static final float STEP = 0.25f;

    /** The height in px a text of the given size needs. */
    interface Height {
        int at(float size);
    }

    private TextSizeSearch() {
    }

    /**
     * @param lower the lower end of the search
     * @param upper the upper end of the search
     * @param start the size kept while no tried size fits
     * @param targetHeight the height in px the text may take
     * @param floor the smallest size the result may have
     */
    static float largest(float lower, float upper, float start, int targetHeight, Height height, float floor) {
        float min = lower;
        float max = upper;
        float best = start;
        while (max - min > STEP) {
            float test = (min + max) / 2f;
            if (height.at(test) <= targetHeight) {
                best = test;
                min = test;
            } else {
                max = test;
            }
        }
        return Math.max(floor, Math.min(best, max));
    }
}
