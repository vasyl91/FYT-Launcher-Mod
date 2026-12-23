package com.android.launcher66;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import com.android.launcher66.PageIndicatorGeometry.Align;

/**
 * Draws the page indicator into its container: the one on the home screen, the one in the screen that places it, and the
 * samples of the dialog, so that all of them look the same. The container itself is never drawn here.
 */
public final class PageIndicatorPainter {

    /** The height of the bar under the drawer's open tab (DrawerTabStrip), which the line has at 100 per cent. */
    private static final float LINE_DP = 2f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path diamond = new Path();
    private final float density;
    private float[] centers = new float[0];
    private float[] sizes = new float[0];
    private final float[] line = new float[4];

    public PageIndicatorPainter(Context context) {
        // The screen's own density: the settings are drawn to one of their own on some devices
        density = context.getApplicationContext().getResources().getDisplayMetrics().density;
    }

    /** The thickness of the line at this size. */
    private float thickness(int size) {
        return Math.max(1f, LINE_DP * density * size / 100f);
    }

    /**
     * @param height the container's height, from 0 of the canvas
     * @param align  where the indicator is in it
     */
    public void draw(Canvas canvas, PageIndicatorLook look, PageIndicatorGeometry geometry, float position, boolean ring,
                     float height, Align align) {
        paint.setColor(look.color);
        if (look.style.isLine()) {
            float thick = thickness(look.size);
            float middle = PageIndicatorGeometry.centerY(align, height, thick);
            int bars = geometry.line(position, ring, line);
            for (int i = 0; i < bars; i++) {
                canvas.drawRect(line[2 * i], middle - thick / 2f, line[2 * i + 1], middle + thick / 2f, paint);
            }
            return;
        }
        if (centers.length < geometry.capacity()) {
            centers = new float[geometry.capacity()];
            sizes = new float[geometry.capacity()];
        }
        float middle = PageIndicatorGeometry.centerY(align, height, Math.max(geometry.currentSize(), geometry.otherSize()));
        int count = geometry.layout(position, ring, centers, sizes);
        for (int i = 0; i < count; i++) element(canvas, look.style.shape, centers[i], middle, sizes[i] / 2f);
    }

    private void element(Canvas canvas, PageIndicatorStyle.Shape shape, float x, float y, float half) {
        switch (shape) {
            case DOT:
                canvas.drawCircle(x, y, half, paint);
                break;
            case SQUARE:
                canvas.drawRect(x - half, y - half, x + half, y + half, paint);
                break;
            case DIAMOND:
                diamond.rewind();
                diamond.moveTo(x, y - half);
                diamond.lineTo(x + half, y);
                diamond.lineTo(x, y + half);
                diamond.lineTo(x - half, y);
                diamond.close();
                canvas.drawPath(diamond, paint);
                break;
            default:
                break;
        }
    }
}
