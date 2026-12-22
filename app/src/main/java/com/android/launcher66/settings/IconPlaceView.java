package com.android.launcher66.settings;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;

import androidx.core.content.ContextCompat;

import com.android.launcher66.BadgePreview;
import com.android.launcher66.IconPlace;
import com.android.launcher66.R;
import com.android.launcher66.ThemeAccent;

import java.util.function.IntConsumer;

/**
 * The control "Icon position": the launcher's icon with arrows in the accent colour ("Set global theme color") towards the
 * places it can be moved to ({@link IconPlaceArrows} has the rules). A tap on an arrow moves the icon one place that way.
 */
public final class IconPlaceView extends View {

    private static final long MOVE_MS = 220;
    /**
     * In dp: the line, the two sides of a head, the space between the icon and an arrow, how far a touch reaches, and the
     * empty room round the square. A finger aims at a head on the edge of the square and lands beside it as often as on
     * it, so the view takes touches there too; its row (icon_place.xml) has that much less space round it.
     */
    private static final float LINE = 5f, HEAD = 11f, GAP = 7f, REACH = 20f, ROOM = 12f;
    /** The angle between the line and each side of the head. */
    private static final double HEAD_ANGLE = Math.toRadians(40);

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float density;
    private final Drawable icon;
    private int place = IconPlace.TOP;
    private float column = IconPlace.column(place), row = IconPlace.row(place);
    private IntConsumer listener;
    private ValueAnimator move;
    private float downX, downY;

    public IconPlaceView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        icon = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_home);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(LINE * density);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
    }

    /** Shows a place at once, without telling the listener. */
    void show(int newPlace, IntConsumer onMoved) {
        listener = onMoved;
        if (move != null) move.cancel();
        place = newPlace;
        column = IconPlace.column(place);
        row = IconPlace.row(place);
        invalidate();
    }

    int place() {
        return place;
    }

    /** The room round the square, in which the heads have half of their line too. */
    private float margin() {
        return ROOM * density;
    }

    private float side() {
        return getWidth() - 2 * margin();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int wanted = Math.round(BadgePreview.iconSizePx(getContext()) / IconPlaceArrows.ICON + 2 * margin());
        int size = resolveSize(wanted, widthSpec);
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float side = side();
        if (side <= 0) return;
        canvas.save();
        canvas.translate(margin(), margin());
        line.setColor(ThemeAccent.color(getContext()));
        int opaque = line.getAlpha();
        for (int[] direction : IconPlaceArrows.DIRECTIONS) {
            IconPlaceArrows.Arrow arrow = IconPlaceArrows.arrow(column, row, direction[0], direction[1],
                    GAP * density / side);
            if (arrow.strength() <= 0) continue;
            line.setAlpha(Math.round(opaque * arrow.strength()));
            drawArrow(canvas, arrow, side);
        }
        if (icon != null) {
            float half = IconPlaceArrows.ICON * side / 2;
            float x = IconPlaceArrows.centre(column) * side, y = IconPlaceArrows.centre(row) * side;
            icon.setBounds(Math.round(x - half), Math.round(y - half), Math.round(x + half), Math.round(y + half));
            icon.draw(canvas);
        }
        canvas.restore();
    }

    private void drawArrow(Canvas canvas, IconPlaceArrows.Arrow arrow, float side) {
        float toX = arrow.toX() * side, toY = arrow.toY() * side;
        double angle = Math.atan2(toY - arrow.fromY() * side, toX - arrow.fromX() * side);
        float head = HEAD * density;
        path.reset();
        path.moveTo(arrow.fromX() * side, arrow.fromY() * side);
        path.lineTo(toX, toY);
        path.moveTo(toX - head * (float) Math.cos(angle - HEAD_ANGLE), toY - head * (float) Math.sin(angle - HEAD_ANGLE));
        path.lineTo(toX, toY);
        path.lineTo(toX - head * (float) Math.cos(angle + HEAD_ANGLE), toY - head * (float) Math.sin(angle + HEAD_ANGLE));
        canvas.drawPath(path, line);
    }

    private int[] arrowAt(float x, float y) {
        float side = side();
        return side <= 0 ? null : IconPlaceArrows.touched(IconPlace.column(place), IconPlace.row(place),
                (x - margin()) / side, (y - margin()) / side, GAP * density / side, REACH * density / side);
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                // A touch beside the arrows stays the list's
                return isEnabled() && arrowAt(downX, downY) != null;
            case MotionEvent.ACTION_UP:
                int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
                int[] direction = arrowAt(downX, downY);
                if (direction != null && Math.hypot(event.getX() - downX, event.getY() - downY) <= 2 * slop) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    moveBy(direction[0], direction[1]);
                }
                return true;
            default:
                return true;
        }
    }

    void moveBy(int dx, int dy) {
        int next = IconPlace.moved(place, dx, dy);
        if (next == place) return;
        place = next;
        if (listener != null) listener.accept(next);
        if (move != null) move.cancel();
        final float fromColumn = column, fromRow = row;
        move = ValueAnimator.ofFloat(0f, 1f);
        move.setDuration(MOVE_MS);
        move.setInterpolator(new DecelerateInterpolator());
        move.addUpdateListener(animation -> {
            float way = animation.getAnimatedFraction();
            column = fromColumn + way * (IconPlace.column(next) - fromColumn);
            row = fromRow + way * (IconPlace.row(next) - fromRow);
            invalidate();
        });
        move.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (move != null) move.end();
        super.onDetachedFromWindow();
    }
}
