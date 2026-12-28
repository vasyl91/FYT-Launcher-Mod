package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.PageIndicatorGeometry.Align;

import org.junit.jupiter.api.Test;

/** The rules in the Javadoc of PageIndicatorGeometry, at the size of the 7862 (1280 px, a standard bar of 90 px). */
class PageIndicatorGeometryTest {

    private static final int WIDTH = 1280;
    private static final int BAR = 90;
    /** A fifth of the bar: the room between two elements, and the larger element. */
    private static final float FIFTH = 18f;

    private final float[] centers = new float[200];
    private final float[] sizes = new float[200];
    private final float[] line = new float[4];

    private static PageIndicatorGeometry geometry(PageIndicatorStyle style, int size, int pages) {
        return new PageIndicatorGeometry(style, WIDTH, BAR, size, pages);
    }

    private static PageIndicatorGeometry dots(int pages) {
        return geometry(PageIndicatorStyle.DOTS_LARGER, 100, pages);
    }

    private float gap(int left) {
        return centers[left + 1] - sizes[left + 1] / 2f - centers[left] - sizes[left] / 2f;
    }

    @Test
    void thereIsOneElementForEachPageAFifthOfTheBarApart() {
        PageIndicatorGeometry dots = dots(5);
        assertEquals(5, dots.layout(1f, false, centers, sizes));
        for (int i = 0; i < 4; i++) assertEquals(FIFTH, gap(i), 0.01f, "between " + i + " and the next");
        assertEquals(WIDTH, centers[0] - sizes[0] / 2f + centers[4] + sizes[4] / 2f, 0.01f, "in the middle of the screen");
    }

    @Test
    void theElementOfThePageInFrontIsLargerOrSmaller() {
        dots(3).layout(1f, false, centers, sizes);
        assertEquals(FIFTH, sizes[1], 0.01f);
        assertEquals(FIFTH * 0.6f, sizes[0], 0.01f);
        assertEquals(sizes[0], sizes[2], 0.01f);
        geometry(PageIndicatorStyle.SQUARES_SMALLER, 100, 3).layout(1f, false, centers, sizes);
        assertEquals(FIFTH * 0.6f, sizes[1], 0.01f);
        assertEquals(FIFTH, sizes[0], 0.01f);
    }

    @Test
    void halfwayBetweenTwoPagesTheirElementsAreEquallyLarge() {
        dots(4).layout(1.5f, false, centers, sizes);
        assertEquals(sizes[1], sizes[2], 0.01f);
        assertEquals(FIFTH * 0.8f, sizes[1], 0.01f);
        assertEquals(FIFTH * 0.6f, sizes[0], 0.01f);
    }

    @Test
    void asManyAsFitBetweenTheMargins() {
        for (PageIndicatorStyle style : PageIndicatorStyle.values()) {
            if (style.isLine()) continue;
            for (int size : new int[] {50, 100, 300}) {
                PageIndicatorGeometry many = geometry(style, size, 150);
                int count = many.layout(70f, false, centers, sizes);
                assertEquals(many.shown(), count);
                float left = centers[0] - sizes[0] / 2f;
                float right = centers[count - 1] + sizes[count - 1] / 2f;
                assertTrue(left >= BAR - 0.01f && right <= WIDTH - BAR + 0.01f, style + " within the margins");
                float next = many.otherSize() + FIFTH;
                assertTrue(right - left + next > WIDTH - 2 * BAR, style + ": one more would not fit");
            }
        }
    }

    /** What the row takes is the same at every point, so nothing jumps while the elements pass through it. */
    @Test
    void theRowStaysInItsPlaceWhileItsElementsMove() {
        PageIndicatorGeometry many = dots(80);
        many.layout(40f, false, centers, sizes);
        float left = centers[0] - sizes[0] / 2f;
        for (float position = 40f; position < 42f; position += 0.05f) {
            int count = many.layout(position, false, centers, sizes);
            assertEquals(left, centers[0] - sizes[0] / 2f, 0.05f, "at " + position);
            assertEquals(WIDTH - left, centers[count - 1] + sizes[count - 1] / 2f, 0.05f, "at " + position);
        }
    }

    @Test
    void theElementsMoveByOneForEachPageAndStopAtTheEnds() {
        PageIndicatorGeometry many = dots(80);
        int middle = (many.shown() - 1) / 2;
        many.layout(0f, false, centers, sizes);
        assertEquals(FIFTH, sizes[0], 0.01f, "the first page: the first element");
        many.layout(40f, false, centers, sizes);
        assertEquals(FIFTH, sizes[middle], 0.01f, "in the middle of the way: the middle element");
        many.layout(79f, false, centers, sizes);
        assertEquals(FIFTH, sizes[many.shown() - 1], 0.01f, "the last page: the last element");
    }

    @Test
    void nothingJumpsAnywhereOnTheWay() {
        for (int pages : new int[] {1, 2, 5, 30, 80}) {
            for (boolean ring : new boolean[] {false, true}) {
                PageIndicatorGeometry geometry = dots(pages);
                float from = ring ? -1f : 0f;
                float to = ring ? pages : pages - 1f;
                float last = Float.NaN;
                for (float position = from; position <= to; position += 0.01f) {
                    int count = geometry.layout(position, ring, centers, sizes);
                    assertTrue(count <= geometry.capacity());
                    // The place of the current element, by the weight of each
                    float sum = 0f;
                    for (int i = 0; i < count; i++) sum += sizes[i];
                    if (!Float.isNaN(last)) assertEquals(last, sum, 0.05f, pages + " pages, ring " + ring + ", " + position);
                    last = sum;
                }
            }
        }
    }

    /** With "Infinite scroll" the place past the last page is the first page, and the one before the first the last. */
    @Test
    void theRingComesBackToWhereItBegan() {
        for (int pages : new int[] {2, 3, 7, 80}) {
            PageIndicatorGeometry geometry = dots(pages);
            float[] atFirst = new float[200];
            int count = geometry.layout(0f, true, centers, atFirst);
            assertEquals(count, geometry.layout(pages, true, centers, sizes));
            for (int i = 0; i < count; i++) assertEquals(atFirst[i], sizes[i], 0.01f);
            geometry.layout(pages - 1f, true, centers, atFirst);
            geometry.layout(-1f, true, centers, sizes);
            for (int i = 0; i < count; i++) assertEquals(atFirst[i], sizes[i], 0.01f);
        }
    }

    @Test
    void onTheRingTheSizePassesFromTheLastToTheFirst() {
        dots(4).layout(3.5f, true, centers, sizes);
        assertEquals(FIFTH * 0.8f, sizes[3], 0.01f);
        assertEquals(FIFTH * 0.8f, sizes[0], 0.01f);
        assertEquals(FIFTH * 0.6f, sizes[1], 0.01f);
        dots(4).layout(-0.5f, true, centers, sizes);
        assertEquals(FIFTH * 0.8f, sizes[3], 0.01f, "the other way round");
    }

    @Test
    void theLineHasThePartOfThePageAndNoMargins() {
        PageIndicatorGeometry geometry = geometry(PageIndicatorStyle.LINE, 100, 4);
        assertEquals(1, geometry.line(0f, false, line));
        assertEquals(0f, line[0], 0.01f);
        assertEquals(320f, line[1], 0.01f);
        assertEquals(1, geometry.line(3f, false, line));
        assertEquals(960f, line[0], 0.01f);
        assertEquals(1280f, line[1], 0.01f);
        assertEquals(1, geometry.line(1.5f, false, line));
        assertEquals(480f, line[0], 0.01f);
    }

    @Test
    void onTheRingTheLineLeavesAtOneEndAndEntersAtTheOther() {
        PageIndicatorGeometry geometry = geometry(PageIndicatorStyle.LINE, 100, 4);
        assertEquals(2, geometry.line(3.25f, true, line));
        assertEquals(1040f, line[0], 0.01f);
        assertEquals(1280f, line[1], 0.01f);
        assertEquals(0f, line[2], 0.01f);
        assertEquals(80f, line[3], 0.01f);
        assertEquals(2, geometry.line(-0.25f, true, line), "back from the first page");
        assertEquals(1200f, line[0], 0.01f);
        assertEquals(240f, line[3], 0.01f);
        for (int pages = 1; pages <= 13; pages++) {
            for (int page = 0; page < pages; page++) {
                assertEquals(1, geometry(PageIndicatorStyle.LINE, 100, pages).line(page, true, line),
                        "at rest there is one bar, page " + page + " of " + pages);
            }
        }
    }

    @Test
    void onePageHasOneElementAndTheWholeLine() {
        assertEquals(1, dots(1).layout(0f, true, centers, sizes));
        assertEquals(WIDTH / 2f, centers[0], 0.01f);
        assertEquals(1, geometry(PageIndicatorStyle.LINE, 100, 1).line(0f, true, line));
        assertEquals(WIDTH, line[1], 0.01f);
        assertEquals(0, dots(0).layout(0f, true, centers, sizes));
    }

    @Test
    void thePositionIsHeldToThePagesOnlyWithoutTheRing() {
        assertEquals(1.5f, PageIndicatorGeometry.position(1920, WIDTH, 4, false), 0.001f);
        assertEquals(0f, PageIndicatorGeometry.position(-300, WIDTH, 4, false), 0.001f);
        assertEquals(3f, PageIndicatorGeometry.position(5000, WIDTH, 4, false), 0.001f);
        assertEquals(-0.25f, PageIndicatorGeometry.position(-320, WIDTH, 4, true), 0.001f);
        assertEquals(0f, PageIndicatorGeometry.position(500, 0, 4, true), 0.001f);
        assertEquals(0f, PageIndicatorGeometry.position(500, WIDTH, 1, true), 0.001f);
    }

    @Test
    void theLineGrowsFasterAboveItsOrdinarySize() {
        assertEquals(1f, PageIndicatorGeometry.lineDp(50), 0.001f);
        assertEquals(2f, PageIndicatorGeometry.lineDp(100), 0.001f);
        assertEquals(7f, PageIndicatorGeometry.lineDp(200), 0.001f);
        assertEquals(12f, PageIndicatorGeometry.lineDp(300), 0.001f);
        assertEquals(12f, PageIndicatorGeometry.lineDp(900), 0.001f, "a size out of the range is held to it");
        for (int size = PageIndicatorGeometry.MIN_SIZE; size < PageIndicatorGeometry.MAX_SIZE; size += PageIndicatorGeometry.SIZE_STEP) {
            assertTrue(PageIndicatorGeometry.lineDp(size + PageIndicatorGeometry.SIZE_STEP) > PageIndicatorGeometry.lineDp(size),
                    "each step of the slider shows, at " + size);
        }
    }

    @Test
    void theContainerIsThreeLargerElementsHigh() {
        assertEquals(54, PageIndicatorGeometry.containerHeight(BAR, 100));
        assertEquals(108, PageIndicatorGeometry.containerHeight(BAR, 200));
        assertTrue(PageIndicatorGeometry.containerHeight(0, 100) > 0);
    }

    @Test
    void aDoubleTapGoesFromTheMiddleToTheTopToTheBottom() {
        assertEquals(Align.TOP, Align.CENTER.next());
        assertEquals(Align.BOTTOM, Align.TOP.next());
        assertEquals(Align.CENTER, Align.BOTTOM.next());
        assertEquals(Align.CENTER, Align.of(-1));
        assertEquals(Align.CENTER, Align.of(9));
        assertEquals(27f, PageIndicatorGeometry.centerY(Align.CENTER, 54f, FIFTH), 0.01f);
        assertEquals(9f, PageIndicatorGeometry.centerY(Align.TOP, 54f, FIFTH), 0.01f);
        assertEquals(45f, PageIndicatorGeometry.centerY(Align.BOTTOM, 54f, FIFTH), 0.01f);
    }

    @Test
    void thePlaceIsAShareOfTheWay() {
        assertEquals(500, PageIndicatorGeometry.top(-1f, 720, 54, 500), "nothing stored");
        assertEquals(666, PageIndicatorGeometry.top(-1f, 720, 54, 5000), "never outside the screen");
        assertEquals(666, PageIndicatorGeometry.top(1f, 720, 54, 0));
        assertEquals(0, PageIndicatorGeometry.top(0f, 720, 54, 300));
        for (int top = 0; top <= 666; top++) {
            assertEquals(top, PageIndicatorGeometry.top(PageIndicatorGeometry.share(top, 720, 54), 720, 54, 0));
        }
        assertEquals(0f, PageIndicatorGeometry.share(10, 50, 54), 0f);
    }

    @Test
    void theSizeStaysOnItsSteps() {
        assertEquals(50, PageIndicatorGeometry.size(0));
        assertEquals(300, PageIndicatorGeometry.size(999));
        assertEquals(105, PageIndicatorGeometry.size(104));
        assertEquals(100, PageIndicatorGeometry.size(PageIndicatorGeometry.DEFAULT_SIZE));
    }

    @Test
    void aStyleIsFoundByWhatIsStored() {
        for (PageIndicatorStyle style : PageIndicatorStyle.values()) assertEquals(style, PageIndicatorStyle.of(style.id));
        assertEquals(PageIndicatorStyle.DOTS_LARGER, PageIndicatorStyle.of(null));
        assertEquals(PageIndicatorStyle.DOTS_LARGER, PageIndicatorStyle.of("unknown"));
    }

    @Test
    void aSampleHasTheSameElementsWithoutTheMargins() {
        PageIndicatorGeometry home = new PageIndicatorGeometry(PageIndicatorStyle.DOTS_LARGER, 1280, 90, 100, 3);
        // Narrower than the two margins: on the home screen there would be room for one element only
        PageIndicatorGeometry sample = PageIndicatorGeometry.sample(PageIndicatorStyle.DOTS_LARGER, 170, 90, 100, 3);
        assertEquals(home.currentSize(), sample.currentSize());
        assertEquals(3, sample.shown());
        for (PageIndicatorStyle style : PageIndicatorStyle.values()) {
            if (style.isLine()) continue;
            int width = PageIndicatorGeometry.sampleWidth(90, 3);
            assertEquals(3, PageIndicatorGeometry.sample(style, width, 90, PageIndicatorGeometry.MAX_SIZE, 3).shown(),
                    style + " at the largest size");
        }
    }
}
