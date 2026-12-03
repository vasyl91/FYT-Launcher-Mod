package com.android.launcher66;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.DisplayMetrics;

import androidx.core.content.ContextCompat;

/**
 * The scroll bar of the item menu ({@code ItemMenu}) and of the notifications dialog ({@code NotificationsDialog}).
 *
 * <p>The rules (the owner, 2026-12-03, round 35): drawn like the letter scroller of the app drawer
 * ({@link LetterScroller}: the sizes of {@link ScrollerSize}, a thin track and a rounded handle, its place from
 * {@link ScrollFraction}), but the handle in the grey of the search field's outline ({@code gray_medium}), not in the
 * accent. Only a list that scrolls has one. It only shows the place; it takes no touches.
 */
final class MenuScrollbar {

    private final Paint mTrack = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mHandle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();
    private final float mUnit;

    MenuScrollbar(Context context) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        mUnit = ScrollerSize.unit(Math.min(metrics.widthPixels, metrics.heightPixels), metrics.density);
        mTrack.setColor(0x66ffffff);
        mTrack.setStyle(Paint.Style.FILL);
        mHandle.setColor(ContextCompat.getColor(context, R.color.gray_medium));
        mHandle.setStyle(Paint.Style.FILL);
    }

    /**
     * Draws the bar on the right of a box of the canvas for a list scrolled to {@code offset} of {@code range} pixels
     * with {@code extent} in view; nothing for a list that does not scroll.
     */
    void draw(Canvas canvas, float left, float top, float right, float bottom, int offset, int range, int extent) {
        if (!ScrollFraction.scrolls(range, extent) || bottom <= top) {
            return;
        }
        float fraction = ScrollFraction.of(offset, range, extent);
        float x = right - ScrollerSize.TRACK_INSET * mUnit;
        float track = ScrollerSize.TRACK * mUnit;
        mRect.set(x - track, top, x, bottom);
        canvas.drawRoundRect(mRect, track / 2f, track / 2f, mTrack);
        float handleHeight = Math.min(bottom - top, ScrollerSize.HANDLE_HEIGHT * mUnit);
        float handleWidth = ScrollerSize.HANDLE_WIDTH * mUnit;
        float cy = top + handleHeight / 2f + fraction * (bottom - top - handleHeight);
        mRect.set(x - handleWidth + track / 2f, cy - handleHeight / 2f, x + track / 2f, cy + handleHeight / 2f);
        canvas.drawRoundRect(mRect, handleWidth / 2f, handleWidth / 2f, mHandle);
    }
}
