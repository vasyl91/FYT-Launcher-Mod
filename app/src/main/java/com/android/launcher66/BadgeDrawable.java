package com.android.launcher66;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * The badge of an icon: a small rounded rectangle with the number of notifications, in a corner of the icon's rectangle (the
 * bounds of this drawable). The size, the corner, the radius and the colours are {@link BadgeStyle}'s, the sizes and the place
 * are {@link BadgeGeometry}'s, the text is {@link BadgeCounts#label}. It draws nothing for no notifications, and nothing while
 * the badges are off. One drawable serves one icon view: the view sets the count, the style, the place and the colour of the
 * icon's own text (the home screen's, the drawer's), which the number has while none was chosen for it, and draws it over its content (or adds it to its overlay).
 * The view also gives the room it can draw in ({@link #setRoom}), so that the badge is drawn whole. Main thread.
 */
final class BadgeDrawable extends Drawable {

    private final float mDensity;
    private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();
    private int mCount;
    private BadgeStyle mStyle;
    private BadgePlace mPlace;
    private int mTextColor = 0xffffffff;
    /** The seen part of the icon's picture (VisibleBounds); null for the whole bounds. */
    private float[] mVisible;
    /** The room the view can draw the badge in, {left, top, right, bottom} in the bounds' coordinates; null: no limit. */
    private float[] mRoom;
    /** A factor for the badge's size, 1 for an icon seen as large as it is. */
    private float mSizeScale = 1f;

    void setSizeScale(float scale) {
        mSizeScale = scale > 0f ? scale : 1f;
    }

    BadgeDrawable(Context context) {
        mDensity = context.getResources().getDisplayMetrics().density;
        mFill.setStyle(Paint.Style.FILL);
        mStroke.setStyle(Paint.Style.STROKE);
        mStroke.setStrokeWidth(mDensity);   // 1 dp
        mText.setTextAlign(Paint.Align.CENTER);
        mText.setFakeBoldText(true);
    }

    /** The number, the look, where the icon is and the colour of its text; true when anything changed. */
    boolean set(int count, BadgeStyle style, BadgePlace place, int iconText) {
        int textColor = style == null ? iconText : style.number(place, iconText);
        if (count == mCount && style == mStyle && place == mPlace && textColor == mTextColor) {
            return false;
        }
        mPlace = place;
        mCount = count;
        mStyle = style;
        mTextColor = textColor;
        invalidateSelf();
        return true;
    }

    /**
     * The part of the bounds the icon is seen in, as fractions {left, top, right, bottom} (IconBounds); null for all of
     * them. The badge is sized by that part's height and lies in its corner.
     */
    void setVisible(float[] fractions) {
        mVisible = fractions;
    }

    /**
     * The room the view can draw in without its parent cutting it off, in the coordinates of the bounds (BadgeGeometry's
     * rule: the badge moves inside it as little as it takes).
     */
    void setRoom(float left, float top, float right, float bottom) {
        if (mRoom == null) {
            mRoom = new float[4];
        }
        mRoom[0] = left;
        mRoom[1] = top;
        mRoom[2] = right;
        mRoom[3] = bottom;
    }

    /** Whether it draws anything now. */
    boolean isShown() {
        return mCount > 0 && mStyle != null && mStyle.enabled && !getBounds().isEmpty();
    }

    /**
     * The rectangle {left, top, right, bottom} of the badge for the number and the bounds it has, or null when it draws
     * nothing (the text width is measured with the paint of the drawable's own text size).
     */
    float[] badgeRect() {
        if (!isShown()) {
            return null;
        }
        float[] seen = VisibleBounds.in(getBounds().left, getBounds().top, getBounds().right, getBounds().bottom,
                mVisible);
        float height = BadgeGeometry.height(mStyle.sizePercent, (seen[3] - seen[1]) * mSizeScale);
        mText.setTextSize(height * BadgeGeometry.TEXT_SHARE);
        float width = BadgeGeometry.width(height, mText.measureText(BadgeCounts.label(mCount)),
                height * BadgeGeometry.PADDING_SHARE);
        float[] rect = BadgeGeometry.place(mStyle.position, seen[0], seen[1], seen[2], seen[3], width, height, mStyle.outsideShare);
        if (mRoom == null) {
            return rect;
        }
        // the outline is drawn on the edge: half of its 1 dp lies outside the rectangle
        float stroke = mStyle.outline ? mDensity / 2f : 0f;
        return BadgeGeometry.within(rect, mRoom[0] + stroke, mRoom[1] + stroke, mRoom[2] - stroke, mRoom[3] - stroke);
    }

    @Override
    public void draw(Canvas canvas) {
        float[] r = badgeRect();
        if (r == null) {
            return;
        }
        float height = r[3] - r[1];
        float radius = BadgeGeometry.radius(mStyle.corner, height);
        mRect.set(r[0], r[1], r[2], r[3]);
        mFill.setColor(mStyle.fill(mPlace));
        canvas.drawRoundRect(mRect, radius, radius, mFill);
        if (mStyle.outline) {
            mStroke.setColor(mTextColor);
            canvas.drawRoundRect(mRect, radius, radius, mStroke);
        }
        mText.setColor(mTextColor);
        mText.setTextSize(height * BadgeGeometry.TEXT_SHARE);
        Paint.FontMetrics metrics = mText.getFontMetrics();
        canvas.drawText(BadgeCounts.label(mCount), mRect.centerX(), mRect.centerY() - (metrics.ascent + metrics.descent) / 2f, mText);
    }

    @Override
    public void setAlpha(int alpha) {
        mFill.setAlpha(alpha);
        mText.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        mFill.setColorFilter(colorFilter);
        mText.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
