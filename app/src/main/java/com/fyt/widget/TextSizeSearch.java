package com.fyt.widget;

import android.graphics.Paint;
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
