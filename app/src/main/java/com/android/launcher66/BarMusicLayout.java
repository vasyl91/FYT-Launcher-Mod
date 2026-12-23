package com.android.launcher66;

import com.android.launcher66.MusicWidgetPlan.Plan;

/**
 * Where the user put the elements of the bar's music widget ("Bars: Music widget", the owner, 2026-12-23), in the
 * coordinates of the home widgets' editors. The rules:
 * <ul>
 *   <li>Nothing is stored until the user changes something. Until then the bar is arranged by {@link MusicWidgetPlan}, as
 *       it always was, and the editor starts from the same arrangement ({@link #of}).</li>
 *   <li>The size of a text comes from the height of its row, by the shares MusicWidgetPlan uses for the bar, so that a
 *       text keeps its size when the arrangement is stored for the first time.</li>
 *   <li>The buttons stand in one row of four, or in two rows of two; which, is the user's switch.</li>
 * </ul>
 * Plain Java, so that it has a test.
 */
public final class BarMusicLayout extends HomeWidgetLayout<BarMusicLayout.Part> {
    public enum Part { COVER, TRACK, BUTTONS }

    /** What is stored; where it cannot be read, a cover on the left with the texts and the buttons beside it. */
    public BarMusicLayout(String stored) {
        super(Part.class);
        place(Part.COVER, new Box(0, 0, 2500, SIZE));
        place(Part.TRACK, new Box(2800, 0, SIZE, 5500));
        place(Part.BUTTONS, new Box(2800, 5500, SIZE, SIZE));
        restore(stored);
    }

    /**
     * The arrangement of a plan of the bar, for a widget of {@code w} x {@code h} px.
     *
     * @param coverPx the side of the cover, also where the plan has none: its place is kept for when it is shown again
     */
    static BarMusicLayout of(Plan plan, int coverPx, int w, int h) {
        BarMusicLayout layout = new BarMusicLayout(null);
        layout.place(Part.COVER, box(0, (h - coverPx) / 2f, coverPx, (h + coverPx) / 2f, w, h));
        float left = plan.coverPx + plan.coverGapPx;
        float buttonsTop = h;
        if (plan.wide) {
            layout.place(Part.BUTTONS, box(left + plan.columnPx, 0, w, h, w, h));
        } else {
            // The buttons are centred in their row; with one line of text the row itself is only as high as they are
            float middle = h - plan.buttonsBottomPx - plan.buttonsHeightPx / 2f;
            if (!plan.oneLine) middle -= (h - content(plan)) / 2f;
            // No higher than their size needs, so that the texts above keep theirs
            float row = Math.min(plan.buttonRowPx, plan.buttonSidePx / MusicWidgetPlan.BUTTON_FILL) / 2f;
            buttonsTop = middle - row;
            layout.place(Part.BUTTONS, box(left, buttonsTop, w, middle + row, w, h));
        }
        float middle = plan.oneLine ? plan.rowPx / 2f
                : (h - content(plan)) / 2f + plan.gapPx + plan.rowPx + plan.gapPx / 2f;
        float half = textHeight(plan.textPx, plan.oneLine, plan.largeText) / 2f;
        layout.place(Part.TRACK, box(left, middle - half, left + plan.columnPx, Math.min(buttonsTop, middle + half), w, h));
        layout.show(Part.COVER, plan.cover);
        return layout;
    }

    /** The height of the column of two texts, and of the buttons where they are below them. */
    private static int content(Plan plan) {
        int texts = 2 * (plan.gapPx + plan.rowPx);
        return plan.wide ? texts : texts + plan.buttonsTopPx + plan.buttonsHeightPx + plan.buttonsBottomPx;
    }

    private static Box box(float left, float top, float right, float bottom, int w, int h) {
        return new Box(part(left, w), part(top, h), part(right, w), part(bottom, h));
    }

    private static int part(float px, int size) {
        return Math.max(0, Math.min(SIZE, Math.round(px * SIZE / size)));
    }

    /** The size of the texts in an area {@code height} px high, one line or two. */
    static float textPx(float height, boolean oneLine, boolean large) {
        return oneLine
                ? height * (large ? MusicWidgetPlan.ONE_LINE_BOX_LARGE : MusicWidgetPlan.ONE_LINE_BOX)
                        / MusicWidgetPlan.DEFAULT_FONT_RATIO
                : height / 2f / (large ? MusicWidgetPlan.LINE_FACTOR_LARGE : MusicWidgetPlan.LINE_FACTOR);
    }

    /** The height the texts of this size need, the other way round. */
    static float textHeight(float textPx, boolean oneLine, boolean large) {
        return textPx / textPx(1f, oneLine, large);
    }

    /** With "Large text" the row below the texts is lower, and the usual buttons nearly fill it (MusicWidgetPlan.planBar). */
    private static final float BUTTON_FILL_LOW_ROW = 0.95f;

    /** The side of a button in its cell. */
    static int buttonSide(int cellWidth, int cellHeight, boolean oneRow, boolean large) {
        float fill = !oneRow ? MusicWidgetPlan.BUTTON_FILL
                : cellWidth < cellHeight ? MusicWidgetPlan.BUTTON_FILL_ONE_ROW
                : large ? BUTTON_FILL_LOW_ROW : MusicWidgetPlan.BUTTON_FILL;
        return Math.max(1, Math.round(Math.min(cellWidth, cellHeight) * fill));
    }
}
