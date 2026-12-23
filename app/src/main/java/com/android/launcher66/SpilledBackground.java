package com.android.launcher66;

import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;

import androidx.annotation.NonNull;

/**
 * The background of one of the launcher's own widgets, drawn a little past the widget on every side, so that its own
 * corners are outside the cut of a smaller "Corner radius" ({@link WidgetCorners#spill}). It reports no padding of its
 * own: the widget's content stays where it was.
 */
final class SpilledBackground extends DrawableWrapper {

    /** The corners of the widgets' pictures, at most: 36 px of 457. */
    private static final float PICTURE_CORNERS = 0.08f;

    private final int mRadiusPx;

    SpilledBackground(Drawable background, int radiusPx) {
        super(background);
        mRadiusPx = radiusPx;
    }

    int radiusPx() {
        return mRadiusPx;
    }

    /** How far this background has to go past a widget of this size. */
    static int spill(Drawable background, int width, int height, int radiusPx) {
        float corners = background instanceof RoundedColorDrawable ? RoundedColorDrawable.WIDGET_CORNERS : PICTURE_CORNERS;
        return WidgetCorners.spill(corners * Math.min(width, height), radiusPx);
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        Drawable background = getDrawable();
        if (background == null) return;
        int spill = spill(background, bounds.width(), bounds.height(), mRadiusPx);
        background.setBounds(bounds.left - spill, bounds.top - spill, bounds.right + spill, bounds.bottom + spill);
    }

    @Override
    public boolean getPadding(@NonNull Rect padding) {
        padding.setEmpty();
        return false;
    }
}
