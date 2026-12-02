package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.settings.WidgetMetrics;

import org.junit.jupiter.api.Test;

class MusicWidgetPlanTest {

    @Test
    void theBarShowsOneRowOnlyWhenTheUserAsksForIt() {
        // the height of the bar does not matter any more: 40 px and 120 px give the same answer
        for (int h : new int[] {40, 66, 72, 73, 91, 120}) {
            assertFalse(MusicWidgetPlan.planBar(400, h, 400, 1f, false, false).compact, "two lines " + h);
            assertTrue(MusicWidgetPlan.planBar(400, h, 400, 1f, false, true).compact, "one line " + h);
            assertFalse(MusicWidgetPlan.planBarWide(400, h, 400, 1f, false, false, false, false).compact, "wide two lines " + h);
            assertTrue(MusicWidgetPlan.planBarWide(400, h, 400, 1f, false, true, false, false).compact, "wide one line " + h);
        }
    }

    @Test
    void aLargeHomeWidgetKeepsTwoRowsAtTheMaximumTextSize() {
        MusicWidgetPlan.Plan plan = MusicWidgetPlan.planHome(338, 333, 1f, 22f);
        assertFalse(plan.compact);
        assertTrue(plan.cover);
        assertEquals(43, plan.rowPx);
        assertEquals(22f, plan.textPx, 0.001f);
    }

    @Test
    void aShortHomeWidgetGoesToOneRowWithTheCover() {
        MusicWidgetPlan.Plan plan = MusicWidgetPlan.planHome(338, 100, 1f, 22f);
        assertTrue(plan.compact);
        assertTrue(plan.cover);
        assertEquals(17, plan.rowPx);
    }

    @Test
    void aVeryShortHomeWidgetLosesTheCover() {
        MusicWidgetPlan.Plan plan = MusicWidgetPlan.planHome(338, 60, 1f, 22f);
        assertTrue(plan.compact);
        assertFalse(plan.cover);
        assertEquals(18, plan.rowPx);
    }

    @Test
    void theTextIsNeverBelowTheFloor() {
        for (int h = 1; h < 700; h += 7) {
            for (float density : new float[] {1f, 1.5f, 2f}) {
                MusicWidgetPlan.Plan plan = MusicWidgetPlan.planHome(300, h, density, 22f * density);
                assertTrue(plan.textPx >= MusicWidgetPlan.MIN_TEXT_SP_FLOOR * density);
            }
        }
    }

    @Test
    void theBarHasButtonsInBothModes() {
        assertTrue(MusicWidgetPlan.planBar(400, 72, 400, 1f, false, true).buttonSidePx > 0);
        assertTrue(MusicWidgetPlan.planBar(400, 91, 400, 1f, false, false).buttonSidePx > 0);
    }

    @Test
    void thePartsNeverAddUpToMoreThanTheHeight() {
        for (int h = 20; h < 700; h += 3) {
            for (int w : new int[] {120, 338, 800}) {
                MusicWidgetPlan.Plan home = MusicWidgetPlan.planHome(w, h, 1f, 22f);
                int homeSum = (home.cover ? home.coverPx : 0) + home.rows() * home.rowPx
                        + home.progressPx + home.buttonRowPx
                        + home.gapPx * ((home.cover ? 1 : 0) + home.rows() + 2);
                assertTrue(homeSum <= h, "home " + w + "x" + h + " " + home + " sum " + homeSum);

                for (boolean oneLine : new boolean[] {false, true}) {
                    MusicWidgetPlan.Plan bar = MusicWidgetPlan.planBar(w, h, w, 1f, false, oneLine);
                    int barSum = bar.rows() * (bar.rowTopPx + bar.rowPx) + bar.buttonsTopPx + bar.buttonsHeightPx
                            + bar.buttonsBottomPx;
                    assertTrue(barSum <= h, "bar " + w + "x" + h + " " + bar + " sum " + barSum);
                }
            }
        }
    }

    @Test
    void homePartsFitTheMinimumWidgetTheCreatorAllows() {
        int[][] screens = {{1280, 720}, {1920, 1080}, {2000, 1200}};
        float[] densities = {1.5f, 2.0f};
        for (int[] screen : screens) {
            WidgetMetrics.Metrics m = WidgetMetrics.compute(screen[0], screen[1]);
            for (float density : densities) {
                MusicWidgetPlan.Plan p = MusicWidgetPlan.planHome(m.musicMinWidth, m.musicMinHeight,
                        density, 22f * density);
                String where = screen[0] + "x" + screen[1] + " density " + density + ": " + p;
                int elements = (p.cover ? 1 : 0) + p.rows() + 2;
                int used = (p.cover ? p.coverPx : 0) + p.rows() * p.rowPx + p.progressPx
                        + p.buttonRowPx + elements * p.gapPx;
                assertTrue(used <= m.musicMinHeight, "height " + where);
                assertTrue(4 * p.buttonSidePx <= m.musicMinWidth, "buttons " + where);
                assertTrue(p.coverPx <= m.musicMinWidth, "cover " + where);
            }
        }
    }

    // The wide bar: the date or the weather is hidden and the music widget has their room.

    @Test
    void theTextGetsSixtyFiveAndTheButtonsThirtyFivePercentOfWhatIsLeftOfTheCover() {
        for (int w : new int[] {200, 359, 400, 560, 800}) {
            for (int h : new int[] {40, 66, 91, 120}) {
                for (boolean oneLine : new boolean[] {false, true}) {
                    MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBarWide(w, h, w, 1f, false, oneLine, false, false);
                    assertTrue(plan.wide);
                    int rest = w - plan.coverPx - plan.coverGapPx;
                    assertEquals(rest, plan.restPx);
                    assertEquals(rest * 0.35f, plan.buttonBlockPx, 2f, "buttons " + w + "x" + h);
                    assertEquals(rest * 0.65f, plan.columnPx, 2.01f, "text " + w + "x" + h);
                    assertEquals(rest, plan.columnPx + plan.buttonBlockPx);
                }
            }
        }
    }

    @Test
    void theButtonsAreAlwaysInTwoRowsOfTwo() {
        for (int h : new int[] {40, 54, 66, 72, 73, 91, 120}) {
            for (boolean oneLine : new boolean[] {false, true}) {
                for (boolean large : new boolean[] {false, true}) {
                    MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBarWide(359, h, 250, 1f, large, oneLine, false, false);
                    assertEquals(2, plan.buttonRows, "rows " + h);
                    assertEquals(h / 2, plan.buttonRowPx);
                    assertEquals(plan.buttonBlockPx / 2, plan.cellWidthPx);
                    assertEquals(Math.round(Math.min(plan.cellWidthPx, plan.buttonRowPx) * MusicWidgetPlan.BUTTON_FILL),
                            plan.buttonSidePx);
                }
            }
        }
    }

    @Test
    void theCoverAndItsGapAreTheSameWhateverTheSettingsHide() {
        // W0 is the width with nothing hidden; hiding the date and the weather widens the widget to W
        int w0 = 359;
        for (int h : new int[] {40, 66, 91, 120}) {
            MusicWidgetPlan.Plan usual = MusicWidgetPlan.planBar(w0, h, w0, 1f, false, false);
            for (int w : new int[] {w0, 430, 520, 650}) {
                for (boolean oneLine : new boolean[] {false, true}) {
                    for (boolean large : new boolean[] {false, true}) {
                        MusicWidgetPlan.Plan below = MusicWidgetPlan.planBar(w, h, w0, 1f, large, oneLine);
                        MusicWidgetPlan.Plan beside = MusicWidgetPlan.planBarWide(w, h, w0, 1f, large, oneLine, false, false);
                        String where = w + "x" + h + " large=" + large + " oneLine=" + oneLine;
                        assertEquals(usual.coverPx, below.coverPx, "cover below " + where);
                        assertEquals(usual.coverPx, beside.coverPx, "cover beside " + where);
                        assertEquals(usual.coverGapPx, below.coverGapPx, "gap below " + where);
                        assertEquals(usual.coverGapPx, beside.coverGapPx, "gap beside " + where);
                    }
                }
            }
        }
    }

    @Test
    void theUsualLayoutWithNothingHiddenIsTheTodaysPlan() {
        // W = W0: the column is what is left of the cover and a 3% gap, as before the rule changes
        MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBar(359, 66, 359, 1f, false, false);
        assertEquals(Math.min((int) (66 * 0.86f), (int) (359 * 0.25f)), plan.coverPx);
        assertEquals(359 - plan.coverPx - (int) (359 * 0.03f), plan.columnPx);
        assertEquals(16, plan.rowPx);   // 0.25 of 66
        assertEquals(16f / 1.3f, plan.textPx, 0.01f);
        assertEquals(plan.gapPx, plan.rowTopPx);
    }

    @Test
    void theUsualLayoutGetsTheWholeWidenedWidth() {
        MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBar(500, 66, 359, 1f, false, false);
        assertEquals(500 - plan.coverPx - plan.coverGapPx, plan.columnPx);
        assertEquals(Math.round(Math.min(plan.buttonRowPx, plan.columnPx / 4f) * MusicWidgetPlan.BUTTON_FILL),
                plan.buttonSidePx);
    }

    @Test
    void theUsualWidthIsWorkedOutFromTheWidthTheUserGaveTheWidget() {
        // the list fitted to its icons gave the widget room: 0.45 of the bar instead of the 0.28 the user gave it
        assertEquals(359, MusicWidgetPlan.usualWidth(577, 0.28f, 0.45f), 1);
        // nothing given: the width itself
        assertEquals(359, MusicWidgetPlan.usualWidth(359, 0.28f, 0.28f));
        assertEquals(400, MusicWidgetPlan.usualWidth(400, 0f, 0.5f));
    }

    @Test
    void thePartsOfTheWideBarFitTheWidgetInBothDirections() {
        for (int w : new int[]{200, 359, 400, 560, 800}) {
            for (int h : new int[]{40, 54, 66, 72, 73, 91, 120}) {
                for (boolean oneLine : new boolean[] {false, true}) {
                    MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBarWide(w, h, w, 1f, false, oneLine, false, false);
                    assertTrue(plan.coverPx + plan.coverGapPx + plan.columnPx + plan.buttonBlockPx <= w,
                            "width " + w + "x" + h);
                    assertTrue(plan.buttonRows * plan.buttonRowPx <= h, "buttons " + w + "x" + h);
                    assertTrue(plan.rows() * (plan.rowPx + plan.gapPx) <= h, "rows " + w + "x" + h);
                    assertTrue(plan.buttonSidePx <= plan.cellWidthPx && plan.buttonSidePx <= plan.buttonRowPx);
                }
            }
        }
    }

    // 'Large text' of the widget bar.

    @Test
    void largeTextIsNeverSmallerThanTheUsualTextInTheUsualBar() {
        for (int h : new int[]{40, 54, 66, 72, 73, 91, 120}) {
            for (boolean oneLine : new boolean[] {false, true}) {
                MusicWidgetPlan.Plan usual = MusicWidgetPlan.planBar(359, h, 359, 1f, false, oneLine);
                MusicWidgetPlan.Plan large = MusicWidgetPlan.planBar(359, h, 359, 1f, true, oneLine);
                assertTrue(large.textPx >= usual.textPx, "text " + h);
                assertTrue(large.rowPx >= usual.rowPx, "row " + h);
            }
        }
    }

    @Test
    void largeTextIsNeverSmallerThanTheUsualTextInTheWideBar() {
        for (int h : new int[]{40, 54, 66, 72, 73, 91, 120}) {
            for (boolean oneLine : new boolean[] {false, true}) {
                MusicWidgetPlan.Plan usual = MusicWidgetPlan.planBarWide(359, h, 359, 1f, false, oneLine, false, false);
                MusicWidgetPlan.Plan large = MusicWidgetPlan.planBarWide(359, h, 359, 1f, true, oneLine, false, false);
                assertTrue(large.textPx >= usual.textPx, "text " + h);
                // the block of buttons keeps its width
                assertEquals(usual.buttonBlockPx, large.buttonBlockPx);
                assertEquals(usual.buttonRows, large.buttonRows);
            }
        }
    }

    @Test
    void largeTextKeepsTheButtonsAsBigAsTheirRowAllows() {
        for (int h : new int[]{40, 54, 66, 72, 73, 91, 120}) {
            for (boolean oneLine : new boolean[] {false, true}) {
                MusicWidgetPlan.Plan usual = MusicWidgetPlan.planBar(359, h, 359, 1f, false, oneLine);
                MusicWidgetPlan.Plan large = MusicWidgetPlan.planBar(359, h, 359, 1f, true, oneLine);
                assertTrue(large.buttonSidePx >= Math.min(usual.buttonSidePx, large.buttonRowPx), "buttons " + h);
                assertTrue(large.buttonSidePx <= large.buttonRowPx + 1, "row " + h);
            }
        }
    }

    @Test
    void theSharesOfTheLargePlansAddUpToNoMoreThanTheHeight() {
        float standard = 0f;
        for (float share : MusicWidgetPlan.BAR_STANDARD_LARGE) standard += share;
        float compact = 0f;
        for (float share : MusicWidgetPlan.BAR_COMPACT_LARGE) compact += share;
        assertTrue(standard <= 1.0001f);
        assertTrue(compact <= 1.0001f);
        for (int h : new int[]{40, 66, 91, 120}) {
            for (boolean oneLine : new boolean[] {false, true}) {
                MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBar(359, h, 359, 1f, true, oneLine);
                assertTrue(plan.rows() * (plan.rowTopPx + plan.rowPx) + plan.buttonsTopPx + plan.buttonsHeightPx
                        + plan.buttonsBottomPx <= h, "bar " + h);
                MusicWidgetPlan.Plan wideLarge = MusicWidgetPlan.planBarWide(359, h, 359, 1f, true, oneLine, false, false);
                assertTrue(wideLarge.rows() * (wideLarge.rowPx + wideLarge.gapPx) <= h, "wide " + h);
            }
        }
    }

    // One line: centred, and sized from the box of the font.

    @Test
    void theOneLineHasNoMarginOnTopAndTheWholeRoomAboveTheButtons() {
        for (int h : new int[] {40, 66, 91, 120}) {
            for (boolean large : new boolean[] {false, true}) {
                MusicWidgetPlan.Plan beside = MusicWidgetPlan.planBarWide(359, h, 359, 1f, large, true, false, false);
                assertEquals(0, beside.rowTopPx, "beside top " + h);
                assertEquals(h, beside.rowPx, "beside row " + h);
                MusicWidgetPlan.Plan below = MusicWidgetPlan.planBar(359, h, 359, 1f, large, true);
                assertEquals(0, below.rowTopPx, "below top " + h);
                // the text row, the row of buttons and the room left under them are the whole height
                assertEquals(h, below.rowPx + below.buttonsHeightPx + below.buttonsBottomPx, "below " + h);
                assertEquals(below.yButtonsPx, below.rowPx, "text row ends at the buttons " + h);
            }
        }
    }

    @Test
    void twoLinesKeepTheirMarginsAndHeights() {
        MusicWidgetPlan.Plan beside = MusicWidgetPlan.planBarWide(359, 66, 359, 1f, false, false, false, false);
        assertEquals(beside.gapPx, beside.rowTopPx);
        assertEquals((int) (66 * MusicWidgetPlan.BAR_WIDE_STANDARD[0]), beside.rowPx);
        // 'Large text' changes the size of the text, not the rows
        MusicWidgetPlan.Plan large = MusicWidgetPlan.planBarWide(359, 66, 359, 1f, true, false, false, false);
        assertEquals(beside.rowPx, large.rowPx);
        assertEquals(beside.gapPx, large.gapPx);
        assertEquals(large.gapPx, large.rowTopPx);
    }

    @Test
    void theBoxOfTheLargeOneLineIsBiggerThanTheUsualAndNeverBiggerThanTheRow() {
        for (int h : new int[] {40, 66, 91, 120}) {
            for (boolean beside : new boolean[] {false, true}) {
                MusicWidgetPlan.Plan usual = beside
                        ? MusicWidgetPlan.planBarWide(359, h, 359, 1f, false, true, false, false)
                        : MusicWidgetPlan.planBar(359, h, 359, 1f, false, true);
                MusicWidgetPlan.Plan large = beside
                        ? MusicWidgetPlan.planBarWide(359, h, 359, 1f, true, true, false, false)
                        : MusicWidgetPlan.planBar(359, h, 359, 1f, true, true);
                assertTrue(large.fontBoxPx > usual.fontBoxPx, "box " + h + " beside=" + beside);
                assertTrue(large.fontBoxPx <= large.rowPx, "box in row " + h);
                assertTrue(usual.fontBoxPx <= usual.rowPx);
                if (!beside) {
                    assertEquals(MusicWidgetPlan.ONE_LINE_BOX * usual.rowPx, usual.fontBoxPx, 0.01f);
                    assertEquals(MusicWidgetPlan.ONE_LINE_BOX_LARGE * large.rowPx, large.fontBoxPx, 0.01f);
                }
                assertTrue(large.textPx > usual.textPx, "text " + h + " beside=" + beside);
            }
        }
    }

    @Test
    void theOneLineIsSizedFromTheMetricsOfTheFont() {
        MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBarWide(359, 66, 359, 1f, true, true, false, false);
        // a font whose box is 1.4 times its size gets a smaller size than one with 1.0
        float tall = plan.withFont(new MusicWidgetPlan.FontShape(1.4f, 0.7f, 1.1f), 1f).textPx;
        float flat = plan.withFont(new MusicWidgetPlan.FontShape(1.0f, 0.7f, 0.8f), 1f).textPx;
        assertEquals(plan.fontBoxPx / 1.4f, tall, 0.01f);
        assertEquals(plan.fontBoxPx / 1.0f, flat, 0.01f);
        assertTrue(flat > tall);
        // the box of the text fills the box it was given
        assertEquals(plan.fontBoxPx, flat * 1.0f, 0.01f);
        // two lines keep their size whatever the metrics say
        MusicWidgetPlan.Plan two = MusicWidgetPlan.planBarWide(359, 66, 359, 1f, true, false, false, false);
        float before = two.textPx;
        assertEquals(before, two.withFont(new MusicWidgetPlan.FontShape(1.4f, 0.7f, 1.1f), 1f).textPx, 0f);
        // never under the floor
        assertEquals(MusicWidgetPlan.MIN_TEXT_SP_FLOOR * 2f, MusicWidgetPlan.textForBox(1f, 1.2f, 2f), 0f);
    }

    @Test
    void theOneLineIsCentredInItsRoom() {
        // the room is the row's own height, so the free space above and below the line is equal
        for (int h : new int[] {40, 66, 91, 120}) {
            MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBarWide(359, h, 359, 1f, false, true, false, false);
            int free = plan.rowPx - Math.round(plan.fontBoxPx);
            int above = plan.rowTopPx + free / 2;
            int below = h - above - Math.round(plan.fontBoxPx);
            assertEquals(above, below, 1, "centred " + h);
        }
    }

    @Test
    void theBlockIsWholeCellsWideSoTheFlexboxNeverWrapsToOneButtonPerRow() {
        for (int w = 150; w < 900; w++) {
            for (boolean oneLine : new boolean[] {false, true}) {
                MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBarWide(w, 66, w * 28 / 45, 1f, false, oneLine, false, false);
                assertEquals(2 * plan.cellWidthPx, plan.buttonBlockPx, "block " + w);
                assertEquals(plan.restPx, plan.columnPx + plan.buttonBlockPx, "rest " + w);
            }
        }
    }

    // 'Buttons in one line': one row of four, 40% of what is left, the text 60%.

    @Test
    void buttonsInOneRowTakeHalfInPortraitAndFortyPercentInLandscape() {
        for (boolean portrait : new boolean[] {false, true}) {
            float buttons = portrait ? 0.50f : 0.40f;
            for (int w : new int[] {200, 359, 400, 560, 800}) {
                for (int h : new int[] {40, 66, 91, 120}) {
                    for (boolean oneLine : new boolean[] {false, true}) {
                        MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBarWide(w, h, w, 1f, false, oneLine, true,
                                portrait);
                        int rest = plan.restPx;
                        String where = (portrait ? "portrait " : "landscape ") + w + "x" + h;
                        assertEquals(1, plan.buttonRows);
                        assertEquals(rest * buttons, plan.buttonBlockPx, 4f, "buttons " + where);
                        assertEquals(rest * (1f - buttons), plan.columnPx, 4.01f, "text " + where);
                        assertEquals(4 * plan.cellWidthPx, plan.buttonBlockPx);
                        assertEquals(rest, plan.columnPx + plan.buttonBlockPx);
                        assertEquals(h, plan.buttonRowPx);
                        assertTrue(plan.coverPx + plan.coverGapPx + plan.columnPx + plan.buttonBlockPx <= w, where);
                    }
                }
            }
        }
    }

    @Test
    void buttonsInOneRowAreTenPercentLargerThanTheyWereAndFitTheirCell() {
        for (boolean portrait : new boolean[] {false, true}) {
            for (int w : new int[] {300, 359, 500, 800}) {
                for (int h : new int[] {40, 66, 91, 120}) {
                    MusicWidgetPlan.Plan row = MusicWidgetPlan.planBarWide(w, h, w, 1f, false, false, true, portrait);
                    int small = Math.round(Math.min(row.cellWidthPx, row.buttonRowPx) * MusicWidgetPlan.BUTTON_FILL);
                    int expected = Math.round(Math.min(row.cellWidthPx, row.buttonRowPx)
                            * MusicWidgetPlan.BUTTON_FILL_ONE_ROW);
                    assertEquals(expected, row.buttonSidePx, "side " + w + "x" + h);
                    assertEquals(small * 1.1f, row.buttonSidePx, 1.0f, "ten percent " + w + "x" + h);
                    assertTrue(row.buttonSidePx <= row.cellWidthPx, "in the cell " + w + "x" + h);
                    assertTrue(row.buttonSidePx <= row.buttonRowPx, "in the row " + w + "x" + h);
                }
            }
        }
        // two rows of two keep 0.8
        MusicWidgetPlan.Plan two = MusicWidgetPlan.planBarWide(359, 66, 359, 1f, false, false, false, false);
        assertEquals(Math.round(Math.min(two.cellWidthPx, two.buttonRowPx) * MusicWidgetPlan.BUTTON_FILL),
                two.buttonSidePx);
    }

    @Test
    void buttonsInOneRowKeepTheCoverAndTheTextHeights() {
        MusicWidgetPlan.Plan two = MusicWidgetPlan.planBarWide(359, 66, 223, 1f, false, false, false, false);
        MusicWidgetPlan.Plan row = MusicWidgetPlan.planBarWide(359, 66, 223, 1f, false, false, true, false);
        assertEquals(two.coverPx, row.coverPx);
        assertEquals(two.coverGapPx, row.coverGapPx);
        assertEquals(two.rowPx, row.rowPx);
        assertEquals(two.textPx, row.textPx, 0f);
        assertTrue(row.columnPx > two.columnPx - 1 - two.restPx * 0.06f && row.columnPx < two.columnPx);
    }

    // One line in the usual layout: centred between the top and the visible buttons, by the letters.

    @Test
    void theVisibleButtonsStayWhereTheyWere() {
        for (int h : new int[] {40, 66, 91, 110, 120}) {
            for (boolean large : new boolean[] {false, true}) {
                MusicWidgetPlan.Plan one = MusicWidgetPlan.planBar(359, h, 359, 1f, large, true);
                // their row ended at h and they stood in its middle: the top edge is the same
                int topBefore = h - (one.buttonRowPx + one.buttonSidePx) / 2;
                assertEquals(topBefore, one.yButtonsPx, 1, "top " + h + " large=" + large);
                assertEquals(one.buttonSidePx, one.buttonsHeightPx);
                assertEquals(0, one.buttonsTopPx);
                assertEquals(h, one.rowPx + one.buttonsHeightPx + one.buttonsBottomPx);
                // the font box is taken from the new, taller, row
                assertEquals((large ? MusicWidgetPlan.ONE_LINE_BOX_LARGE : MusicWidgetPlan.ONE_LINE_BOX)
                        * one.rowPx, one.fontBoxPx, 0.01f);
            }
        }
    }

    @Test
    void theLettersAreAsFarFromTheTopAsFromTheButtons() {
        MusicWidgetPlan.FontShape font = MusicWidgetPlan.DEFAULT_FONT;
        for (int h : new int[] {66, 110}) {
            for (boolean large : new boolean[] {false, true}) {
                MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBar(359, h, 359, 1f, large, true)
                        .withFont(font, 1f);
                float capH = font.capRatio * plan.textPx;
                float baseline = plan.textTopPaddingPx + font.ascentRatio * plan.textPx;
                float aboveCaps = baseline - capH;
                float belowBaseline = plan.yButtonsPx - baseline;
                assertEquals(aboveCaps, belowBaseline, 1f, "gaps " + h + " large=" + large);
                assertEquals(aboveCaps, plan.capTopPx, 1f, "capTop " + h + " large=" + large);
                assertTrue(aboveCaps > 0, "room " + h);
            }
        }
    }

    @Test
    void theLettersOfTheLineBesideTheButtonsAreCentredToo() {
        MusicWidgetPlan.FontShape font = MusicWidgetPlan.DEFAULT_FONT;
        for (int h : new int[] {66, 110}) {
            MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBarWide(359, h, 359, 1f, false, true, false, false)
                    .withFont(font, 1f);
            float baseline = plan.textTopPaddingPx + font.ascentRatio * plan.textPx;
            assertEquals(baseline - font.capRatio * plan.textPx, plan.rowPx - baseline, 1f, "beside " + h);
        }
    }

    @Test
    void theTopPaddingPutsTheBaselineBelowTheMiddleByHalfTheCapitals() {
        // a row of 40, capitals of 20, ascent 30: the baseline is at 30, so no padding is needed
        assertEquals(0, MusicWidgetPlan.oneLineTopPadding(40f, 20f, 30f));
        // a row of 100, capitals of 40, ascent 50: baseline 70, padding 20
        assertEquals(20, MusicWidgetPlan.oneLineTopPadding(100f, 40f, 50f));
        // never negative
        assertEquals(0, MusicWidgetPlan.oneLineTopPadding(40f, 10f, 60f));
    }

    @Test
    void twoLinesInTheUsualLayoutKeepTheButtonsRow() {
        MusicWidgetPlan.Plan two = MusicWidgetPlan.planBar(359, 66, 359, 1f, false, false);
        assertEquals(two.gapPx, two.buttonsTopPx);
        assertEquals(two.buttonRowPx, two.buttonsHeightPx);
        assertEquals(0, two.buttonsBottomPx);
    }

    // The text beside the buttons: smaller, with 'Large text' as the usual text used to be.

    private static final MusicWidgetPlan.FontShape TALL = new MusicWidgetPlan.FontShape(1.3f, 0.75f, 1.0f);

    @Test
    void theUsualTextBesideTheButtonsIsTheOneLineOfTheUsualLayout() {
        for (int h : new int[] {40, 66, 91, 110, 120}) {
            for (MusicWidgetPlan.FontShape font : new MusicWidgetPlan.FontShape[] {
                    MusicWidgetPlan.DEFAULT_FONT, TALL}) {
                float below = MusicWidgetPlan.planBar(359, h, 359, 1f, false, true)
                        .withFont(font, 1f).textPx;
                for (boolean oneLine : new boolean[] {false, true}) {
                    for (boolean row : new boolean[] {false, true}) {
                        float beside = MusicWidgetPlan.planBarWide(359, h, 359, 1f, false, oneLine, row, false)
                                .withFont(font, 1f).textPx;
                        assertEquals(below, beside, 0.001f, "h=" + h + " oneLine=" + oneLine + " row=" + row);
                    }
                }
            }
        }
    }

    @Test
    void theUsualTextBesideTheButtonsDoesNotDependOnTheWidth() {
        for (int h : new int[] {66, 110}) {
            float at359 = MusicWidgetPlan.planBarWide(359, h, 359, 1f, false, true, false, false).textPx;
            for (int w : new int[] {300, 430, 577, 900}) {
                assertEquals(at359, MusicWidgetPlan.planBarWide(w, h, w * 28 / 45, 1f, false, true, false, false).textPx,
                        0.001f, "w=" + w + " h=" + h);
            }
        }
    }

    @Test
    void largeTextBesideTheButtonsIsTheOldUsualText() {
        for (int h : new int[] {40, 66, 91, 110, 120}) {
            // two lines: a row of 0.45 of the height over the line factor of 1.3
            MusicWidgetPlan.Plan two = MusicWidgetPlan.planBarWide(359, h, 359, 1f, true, false, false, false);
            float oldTwo = Math.max((int) (h * 0.45f) / 1.3f, MusicWidgetPlan.MIN_TEXT_SP_FLOOR);
            assertEquals(oldTwo, two.textPx, 0.001f, "two lines " + h);
            assertEquals((int) (h * 0.45f), two.rowPx);
            // one line: the box of the font is 0.60 of the height
            MusicWidgetPlan.Plan one = MusicWidgetPlan.planBarWide(359, h, 359, 1f, true, true, false, false)
                    .withFont(MusicWidgetPlan.DEFAULT_FONT, 1f);
            float oldOne = Math.max(0.60f * h / MusicWidgetPlan.DEFAULT_FONT.boxRatio,
                    MusicWidgetPlan.MIN_TEXT_SP_FLOOR);
            assertEquals(oldOne, one.textPx, 0.001f, "one line " + h);
        }
    }

    @Test
    void largeTextBesideTheButtonsIsNotSmallerThanTheUsual() {
        for (int h : new int[] {40, 66, 91, 110, 120}) {
            for (boolean oneLine : new boolean[] {false, true}) {
                float usual = MusicWidgetPlan.planBarWide(359, h, 359, 1f, false, oneLine, false, false)
                        .withFont(MusicWidgetPlan.DEFAULT_FONT, 1f).textPx;
                float large = MusicWidgetPlan.planBarWide(359, h, 359, 1f, true, oneLine, false, false)
                        .withFont(MusicWidgetPlan.DEFAULT_FONT, 1f).textPx;
                assertTrue(large >= usual, "h=" + h + " oneLine=" + oneLine);
            }
        }
    }

    @Test
    void theTextBesideTheButtonsFitsItsRow() {
        for (int h : new int[] {40, 66, 91, 110, 120}) {
            for (boolean oneLine : new boolean[] {false, true}) {
                for (boolean large : new boolean[] {false, true}) {
                    MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBarWide(359, h, 359, 1f, large, oneLine, false, false)
                            .withFont(MusicWidgetPlan.DEFAULT_FONT, 1f);
                    // the line factor is the height of a row over the size: 1.3 at most is in the row
                    assertTrue(plan.textPx * MusicWidgetPlan.DEFAULT_FONT.boxRatio <= plan.rowPx + 0.5f
                            || plan.textPx == MusicWidgetPlan.MIN_TEXT_SP_FLOOR, "h=" + h + " " + plan);
                }
            }
        }
    }

    // A hidden cover: its room goes to the text and the buttons.

    @Test
    void withoutTheCoverRIsTheWholeWidgetButTheGap() {
        for (int w : new int[] {300, 359, 577}) {
            int w0 = w * 28 / 45;
            for (int h : new int[] {40, 66, 110}) {
                MusicWidgetPlan.Plan below = MusicWidgetPlan.planBar(w, h, w0, 1f, false, false, true);
                MusicWidgetPlan.Plan beside = MusicWidgetPlan.planBarWide(w, h, w0, 1f, false, false, false, false, true);
                MusicWidgetPlan.Plan withCover = MusicWidgetPlan.planBarWide(w, h, w0, 1f, false, false, false, false);
                int gap = (int) (w0 * MusicWidgetPlan.BAR_COLUMN_GAP);
                assertFalse(below.cover);
                assertFalse(beside.cover);
                assertEquals(0, below.coverPx);
                assertEquals(0, beside.coverPx);
                assertEquals(gap, below.coverGapPx);
                assertEquals(gap, beside.coverGapPx);
                assertEquals(w - gap, below.restPx);
                assertEquals(w - gap, beside.restPx);
                assertEquals(below.restPx, below.columnPx);
                assertTrue(beside.restPx > withCover.restPx, "more room " + w + "x" + h);
                assertEquals(beside.restPx, beside.columnPx + beside.buttonBlockPx);
            }
        }
    }

    @Test
    void theSplitsAreCountedFromTheNewRoom() {
        for (boolean portrait : new boolean[] {false, true}) {
            for (boolean oneRow : new boolean[] {false, true}) {
                MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBarWide(400, 66, 400, 1f, false, false, oneRow,
                        portrait, true);
                float share = WidgetBarPlan.besideButtonsShare(portrait, oneRow);
                assertEquals(plan.restPx * share, plan.buttonBlockPx, 4f, "buttons " + portrait + oneRow);
                assertEquals(plan.restPx * (1f - share), plan.columnPx, 4.01f, "text " + portrait + oneRow);
                assertEquals(oneRow ? 1 : 2, plan.buttonRows);
            }
        }
    }

    @Test
    void theTextSizeDoesNotDependOnTheCover() {
        for (int h : new int[] {66, 110}) {
            float with = MusicWidgetPlan.planBarWide(359, h, 223, 1f, false, true, false, false, false).textPx;
            float without = MusicWidgetPlan.planBarWide(359, h, 223, 1f, false, true, false, false, true).textPx;
            assertEquals(with, without, 0.001f, "h=" + h);
        }
    }

    @Test
    void theShownCoverIsTheOneItWas() {
        MusicWidgetPlan.Plan plan = MusicWidgetPlan.planBar(359, 66, 359, 1f, false, false, false);
        assertTrue(plan.cover);
        assertTrue(plan.coverPx > 0);
    }

    @Test
    void theSliderSharesAddUpToOneAndItsRowIsHigher() {
        for (float[] set : new float[][] {MusicWidgetPlan.HOME_STANDARD_SLIDER, MusicWidgetPlan.HOME_COMPACT_SLIDER,
                MusicWidgetPlan.HOME_NO_COVER_SLIDER}) {
            float sum = 0f;
            for (float share : set) {
                sum += share;
            }
            assertEquals(1f, sum, 0.0001f);
        }
        MusicWidgetPlan.Plan bar = MusicWidgetPlan.planHome(338, 333, 1f, 22f);
        MusicWidgetPlan.Plan slider = MusicWidgetPlan.planHome(338, 333, 1f, 22f, true);
        assertTrue(slider.progressPx > bar.progressPx, slider.progressPx + " > " + bar.progressPx);
        for (int h = 20; h < 700; h += 3) {
            for (int w : new int[] {120, 338, 800}) {
                MusicWidgetPlan.Plan home = MusicWidgetPlan.planHome(w, h, 1f, 22f, true);
                int homeSum = (home.cover ? home.coverPx : 0) + home.rows() * home.rowPx
                        + home.progressPx + home.buttonRowPx
                        + home.gapPx * ((home.cover ? 1 : 0) + home.rows() + 2);
                assertTrue(homeSum <= h, "slider " + w + "x" + h + " " + home + " sum " + homeSum);
            }
        }
    }

    /** Round 32: the bar's cover at the screen's left edge gets the gap behind it in front of it as well. */
    @Test
    void theCoverAtTheScreensLeftEdgeHasTheGapInFrontOfIt() {
        MusicWidgetPlan.Plan inside = MusicWidgetPlan.planBar(600, 100, 600, 2f, false, false, false, false);
        MusicWidgetPlan.Plan edge = MusicWidgetPlan.planBar(600, 100, 600, 2f, false, false, false, true);
        assertEquals(0, inside.coverLeftPx);
        assertEquals(edge.coverGapPx, edge.coverLeftPx);
        assertEquals(inside.coverPx, edge.coverPx, "the cover keeps its size");
        assertEquals(inside.restPx - edge.coverGapPx, edge.restPx, "taken from the text and the buttons");
        assertEquals(600, edge.coverLeftPx + edge.coverPx + edge.coverGapPx + edge.restPx);

        MusicWidgetPlan.Plan wide = MusicWidgetPlan.planBarWide(800, 100, 800, 2f, false, false, false, false, false,
                true);
        assertEquals(wide.coverGapPx, wide.coverLeftPx);
        assertEquals(800, wide.coverLeftPx + wide.coverPx + wide.coverGapPx + wide.restPx);
        assertEquals(wide.restPx, wide.columnPx + wide.buttonBlockPx);
    }

    @Test
    void aHiddenCoverNeedsNoMarginAtTheEdge() {
        MusicWidgetPlan.Plan edge = MusicWidgetPlan.planBar(600, 100, 600, 2f, false, false, true, true);
        assertEquals(0, edge.coverLeftPx);
        assertEquals(MusicWidgetPlan.planBar(600, 100, 600, 2f, false, false, true, false).restPx, edge.restPx);
    }
}
