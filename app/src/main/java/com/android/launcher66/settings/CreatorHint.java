package com.android.launcher66.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * The texts in the middle of the grey screens with movable rectangles (DrawViewScreen, DrawViewAppStats): which page it
 * is, what a double tap does, and what CreatorHiddenBarHint says while the status bar is hidden.
 *
 * <p>The rule (the owner, 2026-12-25): each of them is a piece of its own, with {@link #GAP} between them, while the
 * lines of one sentence stay together. The first line of a text is the page, the others are the sentence. The page and
 * the sentence are centred on the given height as one block; what is said about the status bar follows below, so that
 * the two do not move when the bar is hidden.
 */
final class CreatorHint {

    /** From one baseline to the next inside a sentence, in text sizes. */
    static final float LINE = 1.2f;
    /** What is added to it between two pieces. */
    static final float GAP = 0.8f;

    private final CreatorHiddenBarHint hiddenBar;

    CreatorHint(Context context) {
        hiddenBar = new CreatorHiddenBarHint(context);
    }

    /** The baselines of so many lines round {@code centre}: the first one is the page, the others are one sentence. */
    static float[] baselines(int lines, float centre, float textSize) {
        float[] baselines = new float[lines];
        float height = lines < 2 ? 0f : ((lines - 1) * LINE + GAP) * textSize;
        for (int i = 0; i < lines; i++) {
            baselines[i] = centre - height / 2f + (i == 0 ? 0f : (i * LINE + GAP) * textSize);
        }
        return baselines;
    }

    /** @param room the width of the screen; {@code paint} centres its text */
    void draw(Canvas canvas, Paint paint, String text, float centre, int room) {
        String[] lines = text.trim().split("\\s*\\n\\s*");
        float[] baselines = baselines(lines.length, centre, paint.getTextSize());
        for (int i = 0; i < lines.length; i++) {
            canvas.drawText(lines[i], room / 2f, baselines[i], paint);
        }
        hiddenBar.draw(canvas, paint, baselines[lines.length - 1], room);
    }
}
