package com.android.launcher66.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import com.android.launcher66.R;

/**
 * What the screens with movable rectangles (DrawViewScreen, DrawViewAppStats, PageIndicatorCanvas) add below their hint
 * while the user hides the status bar (the owner, 2026-12-23): a rectangle at the top of the screen lies in the strip
 * from which a swipe brings the bar, and the system takes the finger away from the rectangle for that swipe. A finger
 * that was held first is no swipe, so the rectangle can be dragged from there after a long touch.
 *
 * <p>With the status bar shown the rectangles cannot lie under it, and there is nothing to say.
 */
final class CreatorHiddenBarHint {

    private final Context context;
    private StaticLayout lines;
    private int width;

    CreatorHiddenBarHint(Context context) {
        this.context = context;
    }

    /** @return the text, or null while the status bar is shown */
    static String text(Context context) {
        SettingsActivity activity = SettingsActivity.getSettingsActivity();
        return activity != null && activity.statusBarHiddenByUser()
                ? context.getString(R.string.creator_hidden_bar_hint) : null;
    }

    /**
     * Draws it, centred, below the last line of the hint and as far from it as the pieces of CreatorHint are apart.
     *
     * @param hint     the paint of the hint
     * @param baseline the baseline of its last line
     * @param room     the width of the screen
     */
    void draw(Canvas canvas, Paint hint, float baseline, int room) {
        String text = text(context);
        if (text == null || room <= 0) return;
        if (lines == null || width != room) {
            width = room;
            TextPaint paint = new TextPaint(hint);
            paint.setTextAlign(Paint.Align.LEFT);
            lines = StaticLayout.Builder.obtain(text, 0, text.length(), paint, Math.max(1, Math.round(room * 0.9f)))
                    .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.1f).build();
        }
        canvas.save();
        canvas.translate((room - lines.getWidth()) / 2f, baseline
                + (CreatorHint.LINE + CreatorHint.GAP) * hint.getTextSize() - lines.getLineBaseline(0));
        lines.draw(canvas);
        canvas.restore();
    }
}
