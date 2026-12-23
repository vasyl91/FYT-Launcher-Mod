package com.android.launcher66;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.ImageView;

import com.android.launcher66.WidgetCorners.Kind;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Where the backgrounds and pictures of the widgets paint, read from a few lines of their pixels ({@link WidgetPixels}).
 * Each is drawn for it once, and again only after its size, place or transparency changed. Main thread only.
 */
final class WidgetPaint {

    /** The painted area in the pixels of the view, and what it is. */
    record Area(Rect rect, Kind kind) {
    }

    private record Known(int width, int height, int alpha, Object tint, Matrix place, Area area) {
    }

    private final Map<Drawable, Known> mKnown = new WeakHashMap<>();

    void clear() {
        mKnown.clear();
    }

    /** What the view's background paints; null where nothing of it is seen, as of a ripple alone. */
    Area background(View view) {
        Drawable background = view.getBackground();
        if (background == null || background.getAlpha() == 0) return null;
        Rect all = new Rect(0, 0, view.getWidth(), view.getHeight());
        if (background instanceof ColorDrawable color) {
            return color.getColor() >>> 24 < WidgetPixels.SEEN ? null : new Area(all, Kind.CARD);
        }
        // As the view does when it is drawn next
        if (!background.getBounds().equals(all)) background.setBounds(all);
        return area(view, background, view.getBackgroundTintList(), new Matrix(), all, Kind.CARD);
    }

    /** What the view's picture paints; null where nothing of it is seen. */
    Area picture(ImageView view) {
        Drawable picture = view.getDrawable();
        if (picture == null || picture.getAlpha() == 0 || view.getImageAlpha() == 0) return null;
        Rect area = pictureArea(view, picture);
        if (area.isEmpty()) return null;
        if (picture.getOpacity() == PixelFormat.OPAQUE) return new Area(area, Kind.CARD);
        return area(view, picture, view.getImageTintList(), place(view), area, Kind.PICTURE);
    }

    private Area area(View view, Drawable drawable, Object tint, Matrix place, Rect room, Kind otherwise) {
        int width = view.getWidth(), height = view.getHeight();
        // A selector shows another drawable in another state
        Drawable shown = drawable.getCurrent() == null ? drawable : drawable.getCurrent();
        Known known = mKnown.get(shown);
        if (known != null && known.width == width && known.height == height && known.alpha == drawable.getAlpha()
                && known.tint == tint && known.place.equals(place)) {
            return known.area;
        }
        Area area;
        try {
            WidgetPixels.Painted painted = WidgetPixels.painted(lines(drawable, place, width, height, true), width,
                    lines(drawable, place, width, height, false), height);
            Rect rect = painted == null ? null : new Rect(painted.left(), painted.top(), painted.right(), painted.bottom());
            area = rect == null ? null : new Area(rect, painted.card() ? Kind.CARD : Kind.CONTENT);
        } catch (RuntimeException e) {
            // A picture in the memory of the GPU cannot be drawn here, and an app's drawable may be broken
            area = new Area(room, otherwise);
        }
        mKnown.put(shown, new Known(width, height, drawable.getAlpha(), tint, place, area));
        return area;
    }

    /** Three rows or three columns of what the drawable paints. */
    private static int[] lines(Drawable drawable, Matrix place, int width, int height, boolean rows) {
        int w = rows ? width : 3, h = rows ? 3 : height;
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        for (int i = 0; i < 3; i++) {
            int save = canvas.save();
            if (rows) {
                canvas.clipRect(0, i, width, i + 1);
                canvas.translate(0, i - (int) (height * WidgetPixels.LINES[i]));
            } else {
                canvas.clipRect(i, 0, i + 1, height);
                canvas.translate(i - (int) (width * WidgetPixels.LINES[i]), 0);
            }
            canvas.concat(place);
            drawable.draw(canvas);
            canvas.restoreToCount(save);
        }
        int[] pixels = new int[w * h];
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h);
        bitmap.recycle();
        return pixels;
    }

    /** Draws the view's background or its picture alone, in the pixels of the view. */
    static void draw(View view, boolean picture, Canvas canvas) {
        canvas.clipRect(0, 0, view.getWidth(), view.getHeight());
        if (picture) {
            canvas.concat(place((ImageView) view));
            ((ImageView) view).getDrawable().draw(canvas);
        } else {
            view.getBackground().draw(canvas);
        }
    }

    /** From the picture's pixels to those of its view: it may be fitted into it. */
    private static Matrix place(ImageView view) {
        Matrix place = new Matrix(view.getImageMatrix());
        place.postTranslate(view.getPaddingLeft() - view.getScrollX(), view.getPaddingTop() - view.getScrollY());
        return place;
    }

    private static Rect pictureArea(ImageView view, Drawable picture) {
        RectF area = new RectF(picture.getBounds());
        if (area.isEmpty()) area.set(0, 0, view.getWidth(), view.getHeight());
        else place(view).mapRect(area);
        Rect seen = new Rect();
        area.round(seen);
        return seen.intersect(0, 0, view.getWidth(), view.getHeight()) ? seen : new Rect();
    }
}
