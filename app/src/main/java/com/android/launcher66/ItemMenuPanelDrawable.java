package com.android.launcher66;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * The panel of the item menu ({@code ItemMenu}) and of the notifications dialog ({@code NotificationsDialog}): the look of
 * the search field of the app drawer (fill {@code dark_surface}, a stroke of one dp in {@code gray_medium}) with squarer
 * corners, and for the menu an arrow on the edge that faces the item.
 *
 * <p>The rule (round 35): the body and the arrow are one outline, so the stroke runs round both without a line between
 * them, and the stroke lies inside the bounds, so nothing of it is cut off at the window's edges.
 */
final class ItemMenuPanelDrawable extends Drawable {

    private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mPath = new Path();
    private final RectF mArc = new RectF();
    private final float mRadius;
    private final float mStrokeWidth;

    private ItemMenuPlacement.Side mSide;
    private final Rect mBody = new Rect();
    private int mArrowAt;
    private boolean continuesBelow;

    void setContinuesBelow() {
        continuesBelow = true;
        buildPath();
        invalidateSelf();
    }

    private int mArrowLength;
    private int mArrowBase;

    ItemMenuPanelDrawable(int fill, int stroke, float strokeWidth, float radius) {
        mFill.setStyle(Paint.Style.FILL);
        mFill.setColor(fill);
        mStroke.setStyle(Paint.Style.STROKE);
        mStroke.setColor(stroke);
        mStroke.setStrokeWidth(strokeWidth);
        mStroke.setStrokeJoin(Paint.Join.ROUND);
        mStrokeWidth = strokeWidth;
        mRadius = radius;
    }

    /** The body in the bounds and the arrow (no side: a panel without an arrow, the whole bounds). */
    void setShape(ItemMenuPlacement.Side side, Rect body, int arrowAt, int arrowLength, int arrowBase) {
        mSide = side;
        if (body != null) {
            mBody.set(body);
        } else {
            mBody.setEmpty();
        }
        mArrowAt = arrowAt;
        mArrowLength = arrowLength;
        mArrowBase = arrowBase;
        buildPath();
        invalidateSelf();
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        buildPath();
    }

    private void buildPath() {
        mPath.reset();
        Rect bounds = getBounds();
        float half = mStrokeWidth / 2f;
        float l;
        float t;
        float r;
        float b;
        if (mSide == null || mBody.isEmpty()) {
            l = bounds.left + half;
            t = bounds.top + half;
            r = bounds.right - half;
            b = bounds.bottom - half + (continuesBelow ? mRadius + mStrokeWidth : 0);
        } else {
            l = bounds.left + mBody.left + half;
            t = bounds.top + mBody.top + half;
            r = bounds.left + mBody.right - half;
            b = bounds.top + mBody.bottom - half;
        }
        if (r <= l || b <= t) {
            return;
        }
        float radius = Math.min(mRadius, Math.min((r - l) / 2f, (b - t) / 2f));
        float base = mArrowBase / 2f;
        float length = Math.max(0f, mArrowLength - half);
        float along = mSide == null ? 0f
                : (mSide.onTopOrBottom() ? bounds.left : bounds.top) + mArrowAt;
        mPath.moveTo(l + radius, t);
        if (mSide == ItemMenuPlacement.Side.BELOW) {
            mPath.lineTo(along - base, t);
            mPath.lineTo(along, t - length);
            mPath.lineTo(along + base, t);
        }
        mPath.lineTo(r - radius, t);
        arc(r - 2 * radius, t, r, t + 2 * radius, 270f);
        if (mSide == ItemMenuPlacement.Side.LEFT) {
            mPath.lineTo(r, along - base);
            mPath.lineTo(r + length, along);
            mPath.lineTo(r, along + base);
        }
        mPath.lineTo(r, b - radius);
        arc(r - 2 * radius, b - 2 * radius, r, b, 0f);
        if (mSide == ItemMenuPlacement.Side.ABOVE) {
            mPath.lineTo(along + base, b);
            mPath.lineTo(along, b + length);
            mPath.lineTo(along - base, b);
        }
        mPath.lineTo(l + radius, b);
        arc(l, b - 2 * radius, l + 2 * radius, b, 90f);
        if (mSide == ItemMenuPlacement.Side.RIGHT) {
            mPath.lineTo(l, along + base);
            mPath.lineTo(l - length, along);
            mPath.lineTo(l, along - base);
        }
        mPath.lineTo(l, t + radius);
        arc(l, t, l + 2 * radius, t + 2 * radius, 180f);
        mPath.close();
    }

    private void arc(float left, float top, float right, float bottom, float start) {
        if (right - left <= 0f) {
            return;
        }
        mArc.set(left, top, right, bottom);
        mPath.arcTo(mArc, start, 90f, false);
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.drawPath(mPath, mFill);
        canvas.drawPath(mPath, mStroke);
    }

    @Override
    public void setAlpha(int alpha) {
        mFill.setAlpha(alpha);
        mStroke.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        mFill.setColorFilter(colorFilter);
        mStroke.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
