package com.android.launcher66;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

/**
 * Lies over a widget and fills the corners of its card where its app painted them rounder than the chosen radius
 * ({@link WidgetPixels#filling}). It is made from the backgrounds and pictures of the card, and made again only when one
 * of them was replaced.
 */
final class CornerFilling extends Drawable {

    /** One background or picture of the card, and its way to the pixels of the widget. */
    record Layer(View view, boolean picture, Matrix toWidget, float alpha) {
    }

    private final Bitmap[] mCorners = new Bitmap[4];
    private final Rect mCard = new Rect();
    private List<?> mMadeFrom;

    /**
     * @param madeFrom what the filling depends on: with the same as before nothing is done
     * @param side     how large a corner is looked at, px
     */
    void make(List<?> madeFrom, List<Layer> layers, Rect card, float radius, boolean cut, int side, int inside) {
        if (madeFrom.equals(mMadeFrom)) return;
        mMadeFrom = madeFrom;
        mCard.set(card);
        for (int i = 0; i < 4; i++) mCorners[i] = null;
        if (side > 0) {
            try {
                for (int i = 0; i < 4; i++) mCorners[i] = corner(i, layers, radius, cut, side, inside);
            } catch (RuntimeException e) {
                // As in WidgetPaint: what cannot be drawn here keeps its own corners
                for (int i = 0; i < 4; i++) mCorners[i] = null;
            }
        }
        invalidateSelf();
    }

    boolean isEmpty() {
        for (Bitmap corner : mCorners) if (corner != null) return false;
        return true;
    }

    private Bitmap corner(int index, List<Layer> layers, float radius, boolean cut, int side, int inside) {
        Bitmap painted = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(painted);
        canvas.scale(index % 2 == 0 ? 1 : -1, index < 2 ? 1 : -1);
        canvas.translate(-x(index), -y(index));
        for (Layer layer : layers) {
            int save = layer.alpha < 1f ? canvas.saveLayerAlpha(null, Math.round(255 * layer.alpha)) : canvas.save();
            canvas.concat(layer.toWidget);
            WidgetPaint.draw(layer.view, layer.picture, canvas);
            canvas.restoreToCount(save);
        }
        int[] pixels = new int[side * side];
        painted.getPixels(pixels, 0, side, 0, 0, side, side);
        int[] filling = WidgetPixels.filling(pixels, side, radius, cut, inside);
        if (filling == null) return null;
        painted.setPixels(filling, 0, side, 0, 0, side, side);
        return painted;
    }

    private int x(int index) {
        return index % 2 == 0 ? mCard.left : mCard.right;
    }

    private int y(int index) {
        return index < 2 ? mCard.top : mCard.bottom;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        for (int i = 0; i < 4; i++) {
            if (mCorners[i] == null) continue;
            int save = canvas.save();
            canvas.translate(x(i), y(i));
            canvas.scale(i % 2 == 0 ? 1 : -1, i < 2 ? 1 : -1);
            canvas.drawBitmap(mCorners[i], 0, 0, null);
            canvas.restoreToCount(save);
        }
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter filter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
