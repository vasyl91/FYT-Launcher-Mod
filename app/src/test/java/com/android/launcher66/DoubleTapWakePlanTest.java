package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.DoubleTapWakePlan.Action;
import com.android.launcher66.DoubleTapWakePlan.Route;
import com.android.launcher66.DoubleTapWakePlan.Row;

import org.junit.jupiter.api.Test;

class DoubleTapWakePlanTest {

    @Test
    void onByDefaultOnlyOnAFytUnit() {
        assertTrue(DoubleTapWakePlan.defaultOn(true));
        assertFalse(DoubleTapWakePlan.defaultOn(false));
    }

    @Test
    void theOwnPermissionComesFirstThenRootThenShizuku() {
        assertEquals(Route.SYSTEM, DoubleTapWakePlan.route(true, true, true));
        assertEquals(Route.ROOT, DoubleTapWakePlan.route(false, true, true));
        assertEquals(Route.SHIZUKU, DoubleTapWakePlan.route(false, false, true));
        assertEquals(Route.UNAVAILABLE, DoubleTapWakePlan.route(false, false, false));
    }

    @Test
    void turnedOnItIsWrittenUnlessItIsOnAlready() {
        assertEquals(Action.ENABLE, DoubleTapWakePlan.action(true, false, null, false));
        assertEquals(Action.ENABLE, DoubleTapWakePlan.action(true, false, "0", false));
        assertEquals(Action.NOTHING, DoubleTapWakePlan.action(true, false, "1", false));
        assertEquals(Action.NOTHING, DoubleTapWakePlan.action(true, true, "1", false));
    }

    @Test
    void turnedOffSomeoneElsesValueIsLeftAlone() {
        assertEquals(Action.NOTHING, DoubleTapWakePlan.action(false, false, "1", false));
        assertEquals(Action.NOTHING, DoubleTapWakePlan.action(false, false, null, true));
        assertEquals(Action.RESTORE, DoubleTapWakePlan.action(false, true, "1", false));
        // Changed after the launcher wrote it: only forgotten
        assertEquals(Action.FORGET, DoubleTapWakePlan.action(false, true, "0", false));
    }

    @Test
    void aValueTurnedOffBySomeoneElseIsWrittenAgainOnlyOnAFytUnit() {
        assertEquals(Action.DISOWN, DoubleTapWakePlan.action(true, true, "0", false));
        assertEquals(Action.DISOWN, DoubleTapWakePlan.action(true, true, null, false));
        assertEquals(Action.ENABLE, DoubleTapWakePlan.action(true, true, "0", true));
    }

    @Test
    void theRowSaysWhatIsMissing() {
        assertEquals(Row.UNSUPPORTED, DoubleTapWakePlan.row(false, true, Route.SYSTEM, false));
        assertEquals(Row.NO_PERMISSION, DoubleTapWakePlan.row(true, false, Route.UNAVAILABLE, true));
        assertEquals(Row.GRANT_FOR_GOOD, DoubleTapWakePlan.row(true, false, Route.SHIZUKU, true));
        assertEquals(Row.GRANT_FOR_GOOD, DoubleTapWakePlan.row(true, false, Route.ROOT, true));
        assertEquals(Row.READY, DoubleTapWakePlan.row(true, true, Route.SYSTEM, true));
        assertEquals(Row.READY, DoubleTapWakePlan.row(true, false, Route.ROOT, false));
    }

    @Test
    void theSwitchShowsOnOnlyWhereItCanTakeEffect() {
        assertTrue(DoubleTapWakePlan.shownOn(Row.READY, true));
        assertTrue(DoubleTapWakePlan.shownOn(Row.GRANT_FOR_GOOD, true));
        assertFalse(DoubleTapWakePlan.shownOn(Row.NO_PERMISSION, true));
        assertFalse(DoubleTapWakePlan.shownOn(Row.UNSUPPORTED, true));
        assertFalse(DoubleTapWakePlan.shownOn(Row.READY, false));
    }
}
