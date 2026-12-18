package com.android.launcher66.settings;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

import com.android.launcher66.ViewTint;

import com.android.launcher66.HomeWidgetLayout;
import com.android.launcher66.HomeWidgetLayout.Box;
import com.android.launcher66.ThemeAccent;

import static com.android.launcher66.HomeWidgetLayout.px;

/** Common hit testing, resize highlights and non-persistent guides for the two previews. */
final class HomeWidgetGuides<Part extends Enum<Part>> {
    interface Preview<P extends Enum<P>> {
        void setSourceWidth(int pixels);
        void display(HomeWidgetLayout<P> draft);
        HomeWidgetGuides<P> guides();
    }

    private final View view;
    private final Part[] parts;
    private HomeWidgetLayout<Part> layout;
    private final RectangleTouchHelper touch = new RectangleTouchHelper();
    private final RectF start = new RectF();
    private final RectF after = new RectF();
    private final Paint paint = new Paint();
    private final Path bands = new Path();
    private final int accent;
    private Box original;
    private int pointer;
    private Box content = HomeWidgetLayout.content(0, 0);
    private int inner;

    HomeWidgetGuides(View view, Part[] parts) {
        this.view = view;
        this.parts = parts;
        accent = ThemeAccent.withAlpha(ThemeAccent.color(view.getContext()), 0x99);
    }

    void display(HomeWidgetLayout<Part> draft) {
        touch.end();
        layout = draft;
    }

    void margins(Box content, int inner) {
        this.content = content;
        this.inner = inner;
        updateGaps();
        view.invalidate();
    }

    private RectF rect(Box b) {
        return new RectF(px(b.left(), view.getWidth()), px(b.top(), view.getHeight()),
                px(b.right(), view.getWidth()), px(b.bottom(), view.getHeight()));
    }

    void updateGaps() {
        bands.rewind();
        bands.setFillType(Path.FillType.WINDING);
        if (layout == null) return;
        for (Box gap : layout.gaps(inner)) bands.addRect(rect(gap), Path.Direction.CW);
    }

    boolean collision(Part part) {
        return layout != null && layout.shown(part) && layout.overlaps(part);
    }

    void styleLine(TextView line, Part part, int tint) {
        boolean overlap = collision(part);
        line.setBackgroundColor(overlap ? Color.RED : Color.TRANSPARENT);
        ViewTint.tintText(line, overlap ? Color.BLACK : tint);
    }

    /** The cover and slider can be smaller than their draggable area. Highlight the whole box. */
    void drawCollisions(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.RED);
        for (Part part : parts) {
            if (collision(part)) canvas.drawRect(rect(layout.box(part)), paint);
        }
    }

    void draw(Canvas canvas) {
        if (layout == null) return;
        RectF area = rect(content);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x99000000);
        canvas.drawRect(0, 0, view.getWidth(), area.top, paint);
        canvas.drawRect(0, area.bottom, view.getWidth(), view.getHeight(), paint);
        canvas.drawRect(0, area.top, area.left, area.bottom, paint);
        canvas.drawRect(area.right, area.top, view.getWidth(), area.bottom, paint);
        int save = canvas.save();
        canvas.clipRect(area);
        paint.setColor(accent);
        canvas.drawPath(bands, paint);
        canvas.restoreToCount(save);
        paint.setStyle(Paint.Style.STROKE);
        for (Part part : parts) {
            if (!layout.shown(part)) continue;
            RectF box = rect(layout.box(part));
            if (layout.overlaps(part)) {
                paint.setColor(Color.RED);
                paint.setStrokeWidth(6);
                canvas.drawRect(box, paint);
            }
            paint.setColor(Color.BLACK);
            paint.setStrokeWidth(3);
            canvas.drawRect(box, paint);
            paint.setColor(Color.WHITE);
            paint.setStrokeWidth(1);
            canvas.drawRect(box, paint);
        }
        if (touch.isResizing()) touch.drawHighlight(canvas, view, rect(layout.box(active())));
    }

    private Part active() {
        return Enum.valueOf(parts[0].getDeclaringClass(), touch.getActiveKey());
    }

    boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                touch.clearTargets();
                for (Part p : parts) {
                    if (layout.shown(p)) touch.addTarget(p.name(), rect(layout.box(p)), true);
                }
                if (!touch.begin(view, event.getX(), event.getY())) return false;
                pointer = event.getPointerId(0);
                original = layout.box(active());
                start.set(rect(original));
                view.getParent().requestDisallowInterceptTouchEvent(true);
            }
            case MotionEvent.ACTION_MOVE -> {
                int i = event.findPointerIndex(pointer);
                if (!touch.isActive() || i < 0) return false;
                drag(event.getX(i), event.getY(i));
            }
            case MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_UP -> {
                if (event.getActionMasked() == MotionEvent.ACTION_POINTER_UP
                        && event.getPointerId(event.getActionIndex()) != pointer) return true;
                touch.end();
                view.getParent().requestDisallowInterceptTouchEvent(false);
            }
        }
        view.invalidate();
        return true;
    }

    // Preserve ungrabbed edges exactly. A one-pixel round trip could otherwise spoil a flush fit.
    private void drag(float x, float y) {
        int w = view.getWidth(), h = view.getHeight();
        if (touch.isResizing()) {
            float min = 24 * view.getResources().getDisplayMetrics().density;
            touch.resize(x, y, start, Math.min(min, start.width()), Math.min(min, start.height()), 0, 0, w, h, after);
        } else {
            touch.move(x, y, start, 0, 0, w, h, after);
        }
        layout.place(active(), new Box(edge(start.left, after.left, original.left(), w),
                edge(start.top, after.top, original.top(), h), edge(start.right, after.right, original.right(), w),
                edge(start.bottom, after.bottom, original.bottom(), h)));
        view.requestLayout();
    }

    private static int edge(float before, float now, int was, int size) {
        return before == now ? was : Math.round(now * HomeWidgetLayout.SIZE / size);
    }
}
