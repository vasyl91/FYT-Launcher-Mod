package com.android.launcher66.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.android.launcher66.BarOrder;
import com.android.launcher66.BarShares;
import com.android.launcher66.R;
import com.android.launcher66.ThemeAccent;

import java.util.ArrayList;
import java.util.List;

/**
 * The horizontal bar of "Order of the bar's elements" (BarOrderFragment) drawn to scale: a rectangle for every element
 * that is on, in the order of the list, as wide as its share of the bar's width (the whole view, edge to edge, is 1.0, the shares
 * need not add up to 1.0: what is left is an empty stretch at the right). Its height is 15% of the screen's shorter side.
 *
 * <p>At the right edge of every rectangle but the last there is a slider (colorAccent) that is dragged sideways. It is
 * the border between the element on its left and the one on its right: what one gains the other loses, and the border
 * of the next slider does not move. An element is narrowed down to a share of its default width
 * ({@link #minOfDefault}: 85% for the narrow elements, the app drawer button, the date and the weather; 70% for the
 * wide ones, the apps and the music) and widened as far as its neighbour can give. The last element has no slider at its end:
 * its width changes with the slider before it.
 *
 * <p>While a slider is dragged the bar is only drawn anew. The widths are reported ({@link OnWidthChanged}) once, when
 * the finger is lifted (or the gesture is cancelled), for every element whose width differs from what it was when the
 * finger came down ({@link #changedSince}): each report is a write of the preferences and a rebuild of the bar later,
 * which a report at every move did dozens of times a second (round 32's review).
 */
public class BarWidthsView extends View {

    /** The height of the view as a share of the screen's shorter side. */
    private static final float HEIGHT_OF_SHORT_SIDE = 0.15f;

    /**
     * The narrowest an element gets, as a share of its default width: BarShares.minOfUsual, the same minimum the bar
     * itself keeps when it narrows elements that do not fit (BarShares.fit).
     */
    static float minOfDefault(BarOrder.Element element) {
        return BarShares.minOfUsual(element);
    }

    /** An element's width has been changed to {@code width} (a share of the bar's width). */
    interface OnWidthChanged {
        void widthChanged(BarOrder.Element element, float width);
    }

    /** One rectangle of the bar. */
    static final class Segment {
        final BarOrder.Element element;
        final int color;
        final String label;
        /** The narrowest this element may be (a share of the bar's width). */
        final float min;
        /** Its width now (a share of the bar's width). */
        float width;

        Segment(BarOrder.Element element, int color, String label, float width, float min) {
            this.element = element;
            this.color = color;
            this.label = label;
            this.width = width;
            this.min = min;
        }
    }

    private final List<Segment> segments = new ArrayList<>();
    private OnWidthChanged listener;
    /** The slider being dragged (the index of its segment), -1 when none. */
    private int dragged = -1;
    /** The widths of the segments when the finger came down, in their order; null when no slider is dragged. */
    private float[] widthsAtDown;
    /** How far the finger was from the slider's centre when it touched it. */
    private float grab;

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private final float hit;

    public BarWidthsView(Context context) {
        this(context, null);
    }

    public BarWidthsView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public BarWidthsView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        density = context.getResources().getDisplayMetrics().density;
        hit = 28 * density;
        int accent = ThemeAccent.color(context);
        track.setColor(ContextCompat.getColor(context, R.color.gray_medium));
        track.setAlpha(64);
        text.setColor(0xFFFFFFFF);
        text.setTextSize(12 * context.getResources().getDisplayMetrics().scaledDensity);
        text.setTextAlign(Paint.Align.CENTER);
        line.setColor(accent);
        line.setStrokeWidth(3 * density);
        knob.setColor(accent);
        knobRing.setColor(0xFFFFFFFF);
    }

    void setOnWidthChanged(OnWidthChanged listener) {
        this.listener = listener;
    }

    /** The rectangles to show, in order; the widths are the ones the view changes and reports. */
    void setSegments(@NonNull List<Segment> list) {
        segments.clear();
        segments.addAll(list);
        dragged = -1;
        widthsAtDown = null;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int height = Math.round(Math.min(dm.widthPixels, dm.heightPixels) * HEIGHT_OF_SHORT_SIDE);
        setMeasuredDimension(resolveSize(dm.widthPixels, widthMeasureSpec), height);
    }

    private float barWidth() {
        return getWidth();
    }

    /** The x of the right edge of the segment {@code index}. */
    private float edge(int index) {
        float sum = 0;
        for (int i = 0; i <= index; i++) {
            sum += segments.get(i).width;
        }
        return sum * barWidth();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        float top = 0;
        float bottom = getHeight();
        canvas.drawRect(0, top, barWidth(), bottom, track);
        Paint.FontMetrics fm = text.getFontMetrics();
        float textY = (top + bottom) / 2f - (fm.ascent + fm.descent) / 2f;
        float x = 0;
        for (Segment s : segments) {
            float right = x + s.width * barWidth();
            fill.setColor(s.color);
            canvas.drawRect(x, top, right, bottom, fill);
            // the name when it fits, else its first letter, else nothing
            float room = right - x - 6 * density;
            String label = s.label;
            if (text.measureText(label) > room && !label.isEmpty()) {
                label = label.substring(0, 1);
            }
            if (text.measureText(label) <= room) {
                canvas.drawText(label, (x + right) / 2f, textY, text);
            }
            x = right;
        }
        // a slider at the end of every element but the last
        for (int i = 0; i < segments.size() - 1; i++) {
            float sx = edge(i);
            float radius = (i == dragged ? 11 : 9) * density;
            canvas.drawLine(sx, top, sx, bottom, line);
            canvas.drawCircle(sx, (top + bottom) / 2f, radius + 2 * density, knobRing);
            canvas.drawCircle(sx, (top + bottom) / 2f, radius, knob);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragged = nearestSlider(event.getX());
                if (dragged < 0) {
                    return false;
                }
                grab = event.getX() - edge(dragged);
                widthsAtDown = widths(segments);
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragged >= 0) {
                    moveSlider(event.getX() - grab);
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragged >= 0) {
                    performClick();
                }
                endDrag();
                return true;
            case MotionEvent.ACTION_CANCEL:
                endDrag();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    /** The drag is over: the widths that changed since the finger came down are reported, once each. */
    private void endDrag() {
        float[] before = widthsAtDown;
        dragged = -1;
        widthsAtDown = null;
        invalidate();
        if (before == null || listener == null) {
            return;
        }
        for (int i : changedSince(before, widths(segments))) {
            Segment s = segments.get(i);
            listener.widthChanged(s.element, s.width);
        }
    }

    private static float[] widths(List<Segment> list) {
        float[] widths = new float[list.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = list.get(i).width;
        }
        return widths;
    }

    /**
     * The indexes of the segments whose width is not what it was when the finger came down; none when the segments
     * changed meanwhile (a list of another length). Plain Java, so that it has a test.
     */
    static List<Integer> changedSince(float[] before, float[] now) {
        List<Integer> changed = new ArrayList<>();
        if (before.length != now.length) {
            return changed;
        }
        for (int i = 0; i < now.length; i++) {
            if (before[i] != now[i]) {
                changed.add(i);
            }
        }
        return changed;
    }

    private int nearestSlider(float x) {
        int best = -1;
        float bestDistance = hit;
        for (int i = 0; i < segments.size() - 1; i++) {
            float distance = Math.abs(x - edge(i));
            if (distance <= bestDistance) {
                best = i;
                bestDistance = distance;
            }
        }
        return best;
    }

    /**
     * The slider of the segment {@code dragged} (never the last one) is moved so that its centre is at {@code edgeX}:
     * the border between the segment and the next one goes there, as far as both may go. The segment is not narrower
     * than its minimum and the next one gives only what it has above its own; where the slider goes left the next
     * one takes the room.
     */
    private void moveSlider(float edgeX) {
        float barWidth = barWidth();
        if (barWidth <= 0 || dragged + 1 >= segments.size()) {
            return;
        }
        Segment a = segments.get(dragged);
        Segment b = segments.get(dragged + 1);
        float before = 0;
        for (int i = 0; i < dragged; i++) {
            before += segments.get(i).width;
        }
        float delta = edgeX / barWidth - before - a.width;
        float shrinkLimit = Math.min(a.min, a.width) - a.width;                 // <= 0
        float growLimit = Math.max(0f, b.width - Math.min(b.min, b.width));      // >= 0
        delta = Math.max(shrinkLimit, Math.min(growLimit, delta));
        float width = Math.round((a.width + delta) * 10000f) / 10000f;
        if (width == a.width) {
            return;
        }
        float moved = width - a.width;
        a.width = width;
        b.width = Math.round((b.width - moved) * 10000f) / 10000f;
        invalidate();
    }
}
