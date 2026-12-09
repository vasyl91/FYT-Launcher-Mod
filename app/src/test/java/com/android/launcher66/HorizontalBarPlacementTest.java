package com.android.launcher66;

import static com.android.launcher66.HorizontalBarPlacement.Bar.BUTTON;
import static com.android.launcher66.HorizontalBarPlacement.Bar.EMBEDDED;
import static com.android.launcher66.HorizontalBarPlacement.Bar.HANDLE;
import static com.android.launcher66.HorizontalBarPlacement.Bar.NONE;
import static com.android.launcher66.HorizontalBarPlacement.Bar.PERSISTENT_OVERLAY;
import static com.android.launcher66.HorizontalBarPlacement.Reserve.CELL;
import static com.android.launcher66.HorizontalBarPlacement.Reserve.ROW;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HorizontalBarPlacementTest {

    private static HorizontalBarPlacement.Bar bar(int page, boolean every, boolean autoHide, boolean left,
                                              boolean moving) {
        return HorizontalBarPlacement.bar(page, every, autoHide, left && page == 0, true, moving, true);
    }

    @Test
    void withTheOptionOffTheBarIsOnTheFirstPageOnly() {
        assertEquals(EMBEDDED, bar(0, false, false, false, false));
        assertEquals(EMBEDDED, bar(0, false, false, true, false));
        assertEquals(NONE, bar(1, false, false, false, false));
        assertEquals(NONE, bar(3, false, false, true, false));
        // the page moves and takes its own bar along
        assertEquals(EMBEDDED, bar(0, false, false, false, true));
    }

    @Test
    void withTheOptionOffAutoHideHasTheHandleOrTheButtonOnTheFirstPageOnly() {
        assertEquals(HANDLE, bar(0, false, true, false, false));
        assertEquals(BUTTON, bar(0, false, true, true, false));
        assertEquals(NONE, bar(1, false, true, false, false));
        assertEquals(NONE, bar(1, false, true, true, false));
        assertEquals(NONE, bar(0, false, true, false, true));
    }

    @Test
    void withTheOptionOffTheReservationIsTheFirstPagesOnly() {
        assertEquals(ROW, HorizontalBarPlacement.reserve(0, false, false, true));
        assertEquals(HorizontalBarPlacement.Reserve.NONE, HorizontalBarPlacement.reserve(1, false, false, true));
        assertEquals(CELL, HorizontalBarPlacement.reserve(0, false, true, true));
        assertEquals(HorizontalBarPlacement.Reserve.NONE, HorizontalBarPlacement.reserve(2, false, true, true));
    }

    @Test
    void everyPageWithoutAutoHideHasTheOverlayOnTheFirstPageAtRestToo() {
        assertEquals(PERSISTENT_OVERLAY, bar(0, true, false, false, false));
        assertEquals(PERSISTENT_OVERLAY, bar(0, true, false, true, false));
    }

    @Test
    void everyPageWithoutAutoHideHasTheOverlayOnTheFirstPageWhileThePagesMove() {
        assertEquals(PERSISTENT_OVERLAY, bar(0, true, false, false, true));
        assertEquals(PERSISTENT_OVERLAY, bar(0, true, false, true, true));
    }

    @Test
    void everyPageWithoutAutoHideNeverChangesTheBarWhenThePagesStartOrStopMoving() {
        for (int page = 0; page < 5; page++) {
            for (boolean left : new boolean[] {false, true}) {
                assertEquals(bar(page, true, false, left, false), bar(page, true, false, left, true),
                        "page " + page);
            }
        }
    }

    @Test
    void everyPageWithoutAutoHideKeepsTheOverlayOnTheOtherPagesAndWhileTheyMove() {
        assertEquals(PERSISTENT_OVERLAY, bar(1, true, false, false, false));
        assertEquals(PERSISTENT_OVERLAY, bar(2, true, false, true, false));
        assertEquals(PERSISTENT_OVERLAY, bar(1, true, false, false, true));
        assertEquals(PERSISTENT_OVERLAY, bar(2, true, false, false, true));
    }

    @Test
    void everyPageWithAutoHideHasTheHandleOnEveryPageAndTheButtonOnTheFirstWithTheVerticalBar() {
        assertEquals(HANDLE, bar(0, true, true, false, false));
        assertEquals(BUTTON, bar(0, true, true, true, false));
        assertEquals(HANDLE, bar(1, true, true, false, false));
        assertEquals(HANDLE, bar(1, true, true, true, false));
        assertEquals(HANDLE, bar(4, true, true, true, false));
        assertEquals(NONE, bar(1, true, true, false, true));
    }

    @Test
    void everyPageTakesTheRowOrTheCellOnEveryPage() {
        for (int page = 0; page < 4; page++) {
            assertEquals(ROW, HorizontalBarPlacement.reserve(page, true, false, true));
            assertEquals(CELL, HorizontalBarPlacement.reserve(page, true, true, true));
        }
    }

    @Test
    void withoutTheUserLayoutTheOtherPagesHaveNoBarAndNoReservation() {
        // the switch was left on, but the persistent overlay and the handles exist only in the user layout
        assertEquals(NONE, HorizontalBarPlacement.bar(1, true, false, false, true, false, false));
        assertEquals(NONE, HorizontalBarPlacement.bar(2, true, true, false, true, false, false));
        assertEquals(NONE, HorizontalBarPlacement.bar(1, true, false, false, true, true, false));
        assertEquals(HorizontalBarPlacement.Reserve.NONE, HorizontalBarPlacement.reserve(1, true, false, false));
        assertEquals(HorizontalBarPlacement.Reserve.NONE, HorizontalBarPlacement.reserve(3, true, true, false));
    }

    @Test
    void withoutTheUserLayoutTheFirstPageIsAsToday() {
        assertEquals(EMBEDDED, HorizontalBarPlacement.bar(0, true, false, false, true, false, false));
        assertEquals(ROW, HorizontalBarPlacement.reserve(0, true, false, false));
    }

    @Test
    void theCreatorsAutoHideLeavesTheStockLayoutsBarAsItIs() {
        // round 36: auto-hide left on in the creator hid the stock bar's apps; it is the creator's setting (D-85)
        assertEquals(EMBEDDED, HorizontalBarPlacement.bar(0, true, true, false, true, false, false));
        assertEquals(EMBEDDED, HorizontalBarPlacement.bar(0, false, true, true, true, false, false));
        assertEquals(EMBEDDED, HorizontalBarPlacement.bar(0, false, true, true, true, true, false));
        assertEquals(ROW, HorizontalBarPlacement.reserve(0, true, true, false));
        assertEquals(ROW, HorizontalBarPlacement.reserve(0, false, true, false));
    }

    @Test
    void theButtonIsOnlyOnTheHandlesSideAndTheHandleStandsForTheBarOnTheOther() {
        for (int page = 0; page < 3; page++) {
            for (boolean moving : new boolean[] {false, true}) {
                // the vertical bar on the other side than the handle: never a button
                HorizontalBarPlacement.Bar other = HorizontalBarPlacement.bar(page, true, true, true && page == 0, false, moving, true);
                assertEquals(moving ? NONE : HANDLE, other);
                // the same side: the button on the first page only
                HorizontalBarPlacement.Bar same = HorizontalBarPlacement.bar(page, true, true, true && page == 0, true, moving, true);
                assertEquals(moving ? NONE : page == 0 ? BUTTON : HANDLE, same);
                // without the vertical bar the sides do not matter
                assertEquals(moving ? NONE : HANDLE,
                        HorizontalBarPlacement.bar(page, true, true, false, true, moving, true));
                assertEquals(moving ? NONE : HANDLE,
                        HorizontalBarPlacement.bar(page, true, true, false, false, moving, true));
            }
        }
        // the first page with the option off
        assertEquals(HANDLE, HorizontalBarPlacement.bar(0, false, true, true, false, false, true));
        assertEquals(BUTTON, HorizontalBarPlacement.bar(0, false, true, true, true, false, true));
        assertEquals(NONE, HorizontalBarPlacement.bar(1, false, true, false, true, false, true));
    }

    @Test
    void withTheVerticalBarOnEveryPageTheOtherPagesHaveTheButtonToo() {
        // verticalOnPage is true on page 2: the button on the handle's side, the handle on the other
        assertEquals(BUTTON, HorizontalBarPlacement.bar(2, true, true, true, true, false, true));
        assertEquals(HANDLE, HorizontalBarPlacement.bar(2, true, true, true, false, false, true));
        assertEquals(NONE, HorizontalBarPlacement.bar(2, true, true, true, true, true, true));
        // the horizontal bar is only on the first page: nothing on page 2, the vertical bar or not
        assertEquals(NONE, HorizontalBarPlacement.bar(2, false, true, true, true, false, true));
    }

    @Test
    void withoutTheHorizontalBarNoPageHasItAndNoCellIsKeptForIt() {
        // "Display horizontal bar" off, the user layout on: nothing anywhere, whatever the other settings say
        for (int page = 0; page < 3; page++) {
            for (boolean everyPage : new boolean[] {false, true}) {
                for (boolean autoHide : new boolean[] {false, true}) {
                    assertEquals(NONE, HorizontalBarPlacement.bar(page, everyPage, autoHide, true, true, false, true, false));
                    assertEquals(HorizontalBarPlacement.Reserve.NONE,
                            HorizontalBarPlacement.reserve(page, everyPage, autoHide, true, false));
                }
            }
        }
        // the stock layout always has its bar on the first page
        assertEquals(EMBEDDED, HorizontalBarPlacement.bar(0, false, false, true, true, false, false, false));
        assertEquals(ROW, HorizontalBarPlacement.reserve(0, false, false, false, false));
        // on, as before
        assertEquals(PERSISTENT_OVERLAY, HorizontalBarPlacement.bar(1, true, false, true, true, false, true, true));
    }

    @Test
    void oneCollapsedBarForTheHiddenBar() {
        assertEquals(true, HorizontalBarPlacement.pageCollapsedShown(true, false, true), "no window: the page's own");
        assertEquals(false, HorizontalBarPlacement.pageCollapsedShown(true, true, true),
                "the window draws the button: not the page's, on any page");
        assertEquals(true, HorizontalBarPlacement.pageCollapsedShown(true, true, false),
                "the first page's bar is no button (the handle): the window draws none");
        assertEquals(false, HorizontalBarPlacement.pageCollapsedShown(false, false, true), "the bar is shown: none");
        assertEquals(false, HorizontalBarPlacement.pageCollapsedShown(false, true, true));
    }

    @Test
    void theButtonOnTheFirstPageIsTheSameOnEveryPage() {
        // with the horizontal bar on the first page only the window's corner is set for page 0 alone, but the rule
        // asks for page 0 whatever page is shown, so nothing changes in a swipe
        assertEquals(BUTTON, HorizontalBarPlacement.bar(0, false, true, true, true, false, true, true));
        assertEquals(NONE, HorizontalBarPlacement.bar(1, false, true, true, true, false, true, true));
    }
}
