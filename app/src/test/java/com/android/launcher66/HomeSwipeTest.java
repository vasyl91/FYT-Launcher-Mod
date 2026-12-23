package com.android.launcher66;

import static com.android.launcher66.HomeSwipe.Step.DOWN;
import static com.android.launcher66.HomeSwipe.Step.LEFT;
import static com.android.launcher66.HomeSwipe.Step.NONE;
import static com.android.launcher66.HomeSwipe.Step.RIGHT;
import static com.android.launcher66.HomeSwipe.Step.TAKE;
import static com.android.launcher66.HomeSwipe.Step.UP;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HomeSwipeTest {

    // a slop of 16 px, the long press after 400 ms, a 1200 px short side: 12 % is 144 px
    private static final int SLOP = 16;
    private static final long LONG_PRESS = 400;
    private static final int SHORT = 1200;

    private static HomeSwipe armed(HomeSwipe.Step... on) {
        HomeSwipe swipe = new HomeSwipe(SLOP, LONG_PRESS);
        down(swipe, 1000, on);
        return swipe;
    }

    private static void down(HomeSwipe swipe, long time, HomeSwipe.Step... on) {
        int directions = 0;
        for (HomeSwipe.Step direction : on) directions |= direction.bit;
        swipe.down(time, 500f, 600f, directions, SHORT);
    }

    @Test
    void theDrawerOpensOnTheMoveThatIsLongEnoughNotWhenTheFingerIsLifted() {
        HomeSwipe swipe = armed(UP, DOWN);
        assertEquals(TAKE, swipe.move(1050, 502f, 570f));
        assertTrue(swipe.taking());
        assertEquals(NONE, swipe.move(1080, 503f, 500f));
        assertEquals(UP, swipe.move(1100, 504f, 456f), "144 px up");
        // once per touch, and the lift does not fire it again
        assertEquals(NONE, swipe.move(1120, 504f, 300f));
        assertEquals(NONE, swipe.up(504f, 300f, 3000f));
    }

    @Test
    void aSwipeDownFiresAtTheSameDistance() {
        HomeSwipe swipe = armed(DOWN);
        assertEquals(TAKE, swipe.move(1050, 500f, 640f));
        assertEquals(NONE, swipe.move(1070, 500f, 743f));
        assertEquals(DOWN, swipe.move(1090, 500f, 744f));
    }

    @Test
    void aFastMoveLongEnoughAtOnceFiresOnTheMoveThatTakesIt() {
        HomeSwipe swipe = armed(UP);
        assertEquals(UP, swipe.move(1030, 500f, 400f));
        assertTrue(swipe.taking());
    }

    @Test
    void aShortFastFlickFiresWhenTheFingerIsLifted() {
        HomeSwipe swipe = armed(UP, DOWN);
        assertEquals(TAKE, swipe.move(1030, 500f, 560f));
        assertEquals(UP, swipe.up(500f, 540f, -1500f));
        HomeSwipe slow = armed(UP, DOWN);
        slow.move(1030, 500f, 560f);
        assertEquals(NONE, slow.up(500f, 540f, -300f));
    }

    @Test
    void aMoveAfterTheLongPressTimeoutIsNoSwipeForTheRestOfTheTouch() {
        HomeSwipe swipe = armed(UP, DOWN);
        assertEquals(NONE, swipe.move(1200, 501f, 605f), "within the slop");
        // the finger has rested for the long press timeout: an icon is dragged or the overview opens
        assertEquals(NONE, swipe.move(1400, 500f, 900f));
        assertFalse(swipe.armed());
        assertFalse(swipe.taking());
        assertEquals(NONE, swipe.move(1420, 500f, 1000f));
        assertEquals(NONE, swipe.up(500f, 1000f, 5000f));
    }

    @Test
    void aDragThatBeganDisarmsTheTouch() {
        HomeSwipe swipe = armed(UP, DOWN);
        swipe.cancel();
        assertEquals(NONE, swipe.move(1050, 500f, 300f));
        assertFalse(swipe.taking());
    }

    @Test
    void aDirectionWhoseSettingIsOffStaysWithTheWidget() {
        HomeSwipe swipe = armed(UP);
        assertEquals(NONE, swipe.move(1050, 500f, 640f));
        assertFalse(swipe.taking());
        assertFalse(swipe.armed());
        assertEquals(NONE, swipe.move(1080, 500f, 900f));
        assertEquals(NONE, swipe.up(500f, 900f, 4000f));
    }

    @Test
    void aPageSwipeCannotTurnIntoADrawerDrag() {
        HomeSwipe swipe = armed(UP, DOWN);
        assertEquals(NONE, swipe.move(1010, 550f, 602f));
        assertEquals(NONE, swipe.move(1030, 550f, 230f));
        assertFalse(swipe.taking());
    }

    @Test
    void theRisingDrawerTakesTheFirstDownwardMoveWithoutFiringNotifications() {
        HomeSwipe swipe = new HomeSwipe(SLOP, LONG_PRESS);
        swipe.downOnDrawer(1000, 500f, 600f);
        assertEquals(NONE, swipe.move(1010, 500f, 616f));
        assertEquals(TAKE, swipe.move(1020, 500f, 617f));
        assertEquals(NONE, swipe.move(1030, 500f, 800f));
        assertEquals(NONE, swipe.up(500f, 900f, 4000f));
        swipe.downOnDrawer(2000, 500f, 600f);
        assertEquals(NONE, swipe.move(2010, 500f, 560f));
        assertFalse(swipe.armed());
    }

    @Test
    void aSidewaysMoveStaysThePagesAndATouchNotArmedIsNothing() {
        HomeSwipe swipe = armed(UP, DOWN);
        assertEquals(NONE, swipe.move(1050, 700f, 640f));
        assertFalse(swipe.taking());
        HomeSwipe off = armed();
        assertFalse(off.armed(), "no gesture is on");
        assertEquals(NONE, off.move(1050, 500f, 300f));
    }

    @Test
    void aSwipeToTheSideFiresByTheSameRules() {
        HomeSwipe swipe = armed(LEFT, RIGHT);
        assertEquals(TAKE, swipe.move(1050, 470f, 602f));
        assertTrue(swipe.taking() && swipe.sideways());
        assertEquals(NONE, swipe.move(1080, 357f, 603f));
        assertEquals(LEFT, swipe.move(1100, 356f, 604f), "144 px to the left");
        assertEquals(NONE, swipe.move(1120, 100f, 604f), "once per touch");
        HomeSwipe flick = armed(LEFT, RIGHT);
        assertEquals(TAKE, flick.move(1030, 540f, 600f));
        assertEquals(RIGHT, flick.up(560f, 600f, 1500f));
        HomeSwipe slow = armed(LEFT, RIGHT);
        assertEquals(TAKE, slow.move(1050, 540f, 600f));
        assertEquals(NONE, slow.up(560f, 600f, 300f));
    }

    @Test
    void aSideWithoutAnActionStaysThePages() {
        HomeSwipe swipe = armed(UP, DOWN, LEFT);
        assertEquals(NONE, swipe.move(1050, 540f, 600f));
        assertFalse(swipe.taking() || swipe.armed());
        assertEquals(NONE, swipe.move(1080, 200f, 600f));
    }

    @Test
    void aSwipeUpThatTurnsAsideIsNoSwipeToTheSide() {
        HomeSwipe swipe = armed(UP, DOWN, LEFT, RIGHT);
        assertEquals(TAKE, swipe.move(1030, 500f, 570f));
        assertFalse(swipe.sideways());
        assertEquals(NONE, swipe.move(1060, 300f, 560f));
        assertEquals(NONE, swipe.up(200f, 560f, 0f));
        down(swipe, 2000, UP, DOWN, LEFT, RIGHT);
        assertEquals(TAKE, swipe.move(2030, 530f, 600f));
        assertEquals(NONE, swipe.move(2060, 540f, 300f), "nor the other way round");
        assertEquals(RIGHT, swipe.move(2090, 900f, 580f));
    }

    @Test
    void aNewTouchStartsAfresh() {
        HomeSwipe swipe = armed(UP, DOWN);
        swipe.move(1030, 500f, 400f);
        assertTrue(swipe.fired());
        swipe.up(500f, 400f, 0f);
        down(swipe, 5000, UP, DOWN);
        assertFalse(swipe.fired());
        assertEquals(UP, swipe.move(5030, 500f, 400f));
    }
}
