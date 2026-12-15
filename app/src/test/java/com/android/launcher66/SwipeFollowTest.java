package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The bar and the drawer follow the finger one to one and settle when it is lifted (the owner, 2026-12-15). */
class SwipeFollowTest {

    private static final float FLING = 500f;

    @Test
    void theBarFollowsTheFingerDownOneToOne() {
        SwipeFollow bar = new SwipeFollow(100f, 0L, 0f, 80f, true);
        assertEquals(0.25f, bar.move(120f, 100L), 1e-4);
        assertEquals(1f, bar.move(400f, 200L), 1e-4, "no further than shown");
    }

    @Test
    void aFingerThatGoesBackBringsItBackInTheSameGesture() {
        SwipeFollow bar = new SwipeFollow(100f, 0L, 0f, 80f, true);
        bar.move(180f, 300L);
        assertEquals(0.5f, bar.move(140f, 600L), 1e-4);
        assertEquals(0f, bar.move(20f, 900L), 1e-4, "no further than hidden");
    }

    @Test
    void theDrawerGoesTowardOpenAsTheFingerGoesUp() {
        SwipeFollow drawer = new SwipeFollow(1000f, 0L, 0f, 800f, false);
        assertEquals(0.5f, drawer.move(600f, 100L), 1e-4);
        SwipeFollow closing = new SwipeFollow(200f, 0L, 1f, 800f, false);
        assertEquals(0.75f, closing.move(400f, 100L), 1e-4, "a move down closes it");
    }

    @Test
    void withoutAFlingItSettlesInTheNearerState() {
        SwipeFollow bar = new SwipeFollow(100f, 0L, 0f, 80f, true);
        bar.move(150f, 1000L);
        bar.move(150f, 2000L); // held still, then lifted
        assertTrue(bar.settlesAtOne(FLING), "past the half way");
        bar.move(130f, 3000L);
        bar.move(130f, 4000L);
        assertFalse(bar.settlesAtOne(FLING), "short of the half way");
    }

    @Test
    void aFlingDecidesByItsDirection() {
        SwipeFollow down = new SwipeFollow(100f, 0L, 0f, 200f, true);
        down.move(110f, 1000L);
        down.move(170f, 1050L); // 1200 px/s down
        assertTrue(down.position() < 0.5f);
        assertTrue(down.settlesAtOne(FLING), "a fling down shows it short of the half way");

        SwipeFollow up = new SwipeFollow(100f, 0L, 0f, 80f, true);
        up.move(190f, 1000L);
        up.move(185f, 2000L);
        up.move(140f, 2050L); // 900 px/s up
        assertEquals(0.5f, up.position(), 1e-4);
        assertFalse(up.settlesAtOne(FLING), "a fling up hides it at the half way");
    }

    /**
     * The owner's swipe up under the bar on the A55 (2026-12-15): let go at 56 % of the way at 1180 px a second up, about
     * 420 dp a second at a density of 2.8125. The bar stayed, as that was no fling and the half way decided; a finger
     * still on its way decides by its direction now.
     */
    @Test
    void aFingerStillOnItsWayDecidesByItsDirection() {
        float direction = SwipeFollow.DIRECTION_DP_PER_S * 2.8125f;
        SwipeFollow shown = new SwipeFollow(300f, 0L, 1f, 100f, true);
        shown.move(280f, 1000L);
        shown.move(256.4f, 1020L); // 1180 px/s up
        assertEquals(0.564f, shown.position(), 1e-3);
        assertEquals(-1180f, shown.velocityPxPerS(), 1f);
        assertFalse(shown.settlesAtOne(direction), "hidden: the finger went up");

        SwipeFollow slow = new SwipeFollow(300f, 0L, 1f, 100f, true);
        slow.move(260f, 1000L);
        slow.move(259f, 1036L); // about 28 px/s, 10 dp/s: the finger stopped
        assertTrue(slow.settlesAtOne(direction), "the half way decides: shown at 59 %");

        SwipeFollow back = new SwipeFollow(100f, 0L, 0f, 100f, true);
        back.move(180f, 1000L);
        back.move(170f, 1010L); // 1000 px/s up, back toward hidden
        assertFalse(back.settlesAtOne(direction), "hidden at 70 %: the finger went back");
    }

    /**
     * The drawer's swipes have rules of their own for far enough: a finger that stopped is left to them, one still on its
     * way decides by its direction (the owner's A55 log of 2026-12-15: 5318 px a second up, "not far enough", closed).
     */
    @Test
    void aGestureReachesItsAimByTheFingersDirectionOrItsOwnRule() {
        float direction = 400f;
        assertTrue(SwipeFollow.completes(true, 0f, direction));
        assertFalse(SwipeFollow.completes(false, 0f, direction), "stopped: its own rule");
        assertTrue(SwipeFollow.completes(true, -direction + 1f, direction), "a slow move back leaves it to the rule");
        assertFalse(SwipeFollow.completes(true, -direction, direction), "on its way back");
        assertTrue(SwipeFollow.completes(false, 5318f, direction), "on its way toward the aim");
    }

    @Test
    void theFingersSpeedIsTakenFromItsLastMoves() {
        SwipeFollow bar = new SwipeFollow(0f, 0L, 0f, 80f, true);
        bar.move(500f, 50L);   // fast at first
        bar.move(500f, 400L);
        bar.move(510f, 450L);  // slow at the end
        assertEquals(200f, bar.velocityPxPerS(), 1e-3);
    }

    @Test
    void theRestOfTheWayTakesItsShareOfAStandardAnimation() {
        SwipeFollow bar = new SwipeFollow(100f, 0L, 0f, 80f, true);
        bar.move(160f, 100L);
        assertEquals(Math.round(SwipeFollow.FULL_SETTLE_MS * 0.25f), bar.settleMs(true));
        assertEquals(Math.round(SwipeFollow.FULL_SETTLE_MS * 0.75f), bar.settleMs(false));
    }
}
