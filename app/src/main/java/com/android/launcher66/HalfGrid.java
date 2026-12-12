package com.android.launcher66;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;

/** Workspace drop geometry. Rectangles here are measured in half cells, including their spans. */
final class HalfGrid {
    static final int X = 1;
    static final int Y = 2;

    static int flags(int x, int y) {
        return (x & 1) * X + (y & 1) * Y;
    }

    static int x(int flags) { return flags & X; }
    static int y(int flags) { return (flags & Y) >> 1; }

    static int offset(int half, int pitch) {
        return half * ((pitch + 1) / 2);
    }

    static int nearest(float center, int origin, int pitch, int gap, int span, int count) {
        if (pitch <= 0 || span <= 0 || span > count) return -1;
        int start = Math.round(((center - origin) * 2 + gap) / pitch - span);
        return Math.max(0, Math.min(start, 2 * (count - span)));
    }

    static Rect bounds(int cellX, int cellY, int spanX, int spanY, int flags) {
        int left = 2 * cellX + x(flags);
        int top = 2 * cellY + y(flags);
        return new Rect(left, top, left + 2 * spanX, top + 2 * spanY);
    }

    // Sample the perimeter and its outward normals only at original grid intersections.
    static int markerAlpha(Rect slot, int column, int row) {
        int x = 2 * column, y = 2 * row;
        int dx = Math.max(slot.left - x, x - slot.right);
        int dy = Math.max(slot.top - y, y - slot.bottom);
        if (slot.width() == 2 && slot.height() == 2) {
            dx = Math.abs(dx);
            dy = Math.abs(dy);
        }
        if (dx < 0 && dy < 0) return 0;
        if (dx > 0 && dy > 0 && Math.min(dx, dy) > 1) return 0;
        int distance = Math.max(dx, 0) + Math.max(dy, 0);
        if (distance == 0) return 255;
        if (distance <= 2) return 153;
        return distance <= 4 ? 77 : 0;
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path star = new Path();

    HalfGrid(float density) {
        float r = 6 * density;
        star.moveTo(0, -r);
        star.quadTo(0, 0, r, 0);
        star.quadTo(0, 0, 0, r);
        star.quadTo(0, 0, -r, 0);
        star.quadTo(0, 0, 0, -r);
        star.close();
        paint.setColor(android.graphics.Color.WHITE);
    }

    void draw(Canvas canvas, Rect slot, int left, int top, int pitchX, int pitchY,
              int columns, int rows) {
        for (int y = Math.max(0, slot.top / 2 - 2); y <= Math.min(rows, slot.bottom / 2 + 2); y++) {
            for (int x = Math.max(0, slot.left / 2 - 2); x <= Math.min(columns, slot.right / 2 + 2); x++) {
                int alpha = markerAlpha(slot, x, y);
                if (alpha == 0) continue;
                paint.setAlpha(alpha);
                canvas.save();
                canvas.translate(left + x * pitchX, top + y * pitchY);
                canvas.drawPath(star, paint);
                canvas.restore();
            }
        }
    }
}
