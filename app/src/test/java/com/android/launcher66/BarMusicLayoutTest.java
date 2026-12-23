package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.BarMusicLayout.Part;
import com.android.launcher66.HomeWidgetLayout.Box;
import com.android.launcher66.MusicWidgetPlan.Plan;

import org.junit.jupiter.api.Test;

class BarMusicLayoutTest {
    private static final int[][] SIZES = {{600, 100}, {480, 118}, {219, 102}, {360, 153}, {900, 90}, {260, 60}};

    private static int width(Box box, int w) {
        return HomeWidgetLayout.px(box.right(), w) - HomeWidgetLayout.px(box.left(), w);
    }

    private static int height(Box box, int h) {
        return HomeWidgetLayout.px(box.bottom(), h) - HomeWidgetLayout.px(box.top(), h);
    }

    /** What the bar shows now is what the editor starts from: nothing overlaps, and the sizes are the plan's. */
    @Test void theUsualArrangementIsThatOfThePlan() {
        boolean[] both = {false, true};
        for (int[] size : SIZES) for (boolean large : both) for (boolean oneLine : both) for (boolean noCover : both) {
            int w = size[0], h = size[1];
            for (int kind = 0; kind < 3; kind++) {
                boolean oneRow = kind != 1;
                Plan plan = kind == 0 ? MusicWidgetPlan.planBar(w, h, w, 1f, large, oneLine, noCover)
                        : MusicWidgetPlan.planBarWide(w, h, w, 1f, large, oneLine, oneRow, false, noCover);
                String name = w + "x" + h + " large=" + large + " " + plan;
                BarMusicLayout layout = BarMusicLayout.of(plan, MusicWidgetPlan.barCover(h, w), w, h);
                assertTrue(layout.valid(0, 0, 0), name);
                assertEquals(!noCover, layout.shown(Part.COVER), name);
                assertEquals(layout.encode(), new BarMusicLayout(layout.encode()).encode(), name);
                Box cover = layout.box(Part.COVER);
                assertEquals(0, cover.left(), "no margin in front of the cover, " + name);
                assertEquals(MusicWidgetPlan.barCover(h, w), width(cover, w), 1, name);
                assertEquals(width(cover, w), height(cover, h), 1, name);

                Box track = layout.box(Part.TRACK);
                assertEquals(plan.columnPx, width(track, w), 1, name);
                float text = BarMusicLayout.textPx(height(track, h), oneLine, large);
                assertTrue(text <= plan.textPx * 1.06f, text + " of " + name);
                assertTrue(text >= plan.textPx * .85f, text + " of " + name);

                Box buttons = layout.box(Part.BUTTONS);
                int columns = oneRow ? 4 : 2, rows = oneRow ? 1 : 2;
                int side = BarMusicLayout.buttonSide(width(buttons, w) / columns, height(buttons, h) / rows, oneRow,
                        large);
                assertEquals(plan.buttonSidePx, side, Math.max(2f, plan.buttonSidePx * .2f), name);
            }
        }
    }

    @Test void theTextFollowsTheHeightOfItsArea() {
        for (boolean oneLine : new boolean[] {false, true}) for (boolean large : new boolean[] {false, true}) {
            float text = BarMusicLayout.textPx(80f, oneLine, large);
            assertEquals(2f * text, BarMusicLayout.textPx(160f, oneLine, large), .01f);
            assertEquals(80f, BarMusicLayout.textHeight(text, oneLine, large), .01f);
        }
        assertTrue(BarMusicLayout.textPx(80f, true, false) > BarMusicLayout.textPx(80f, false, false));
        assertTrue(BarMusicLayout.textPx(80f, false, true) > BarMusicLayout.textPx(80f, false, false));
    }

    @Test void aButtonNeverLeavesItsCell() {
        assertEquals(80, BarMusicLayout.buttonSide(100, 200, false, true));
        assertEquals(80, BarMusicLayout.buttonSide(200, 100, true, false));
        assertEquals(95, BarMusicLayout.buttonSide(200, 100, true, true));
        assertEquals(88, BarMusicLayout.buttonSide(100, 200, true, true));
        assertEquals(1, BarMusicLayout.buttonSide(0, 0, true, true));
    }

    @Test void whatCannotBeReadIsAnArrangementWithoutOverlaps() {
        String usual = new BarMusicLayout(null).encode();
        for (String stored : new String[] {"", "7", "9,0,0,1,1", "7,0,0,1,1,0,0,1,1,0,0,0,0", "7,a,0,1,1,0,0,1,1,0,0,1,1"}) {
            assertEquals(usual, new BarMusicLayout(stored).encode(), stored);
        }
        assertTrue(new BarMusicLayout(null).valid(0, 0, 0));
        BarMusicLayout texts = new BarMusicLayout("2,0,0,2500,10000,0,0,10000,10000,0,0,10000,10000");
        assertTrue(texts.shown(Part.TRACK));
        assertFalse(texts.shown(Part.COVER) || texts.shown(Part.BUTTONS));
        assertTrue(texts.valid(0, 0, 0));
    }
}
