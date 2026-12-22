package com.android.launcher66;

import static com.android.launcher66.DrawerHomeRule.Signal.DIALOGS;
import static com.android.launcher66.DrawerHomeRule.Signal.HOME_KEY;
import static com.android.launcher66.DrawerHomeRule.Signal.INTENT;
import static com.android.launcher66.DrawerHomeRule.Signal.RESUME;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Home from the app drawer stays on the page the drawer was opened from; the next Home goes to the start page. */
class DrawerHomeRuleTest {

    private final DrawerHomeRule rule = new DrawerHomeRule();

    @Test
    void theSignalsOfThePressThatClosesTheDrawerLeaveThePageInAnyOrder() {
        DrawerHomeRule.Signal[][] orders = {{HOME_KEY, DIALOGS, INTENT, RESUME}, {INTENT, RESUME, HOME_KEY, DIALOGS},
                {DIALOGS, HOME_KEY, INTENT, RESUME}, {INTENT, RESUME}};
        long now = 0;
        for (DrawerHomeRule.Signal[] order : orders) {
            for (int i = 0; i < order.length; i++) {
                assertTrue(rule.keepsPage(order[i], i == 0, true, now += 40), order[0] + " first, " + order[i]);
            }
        }
    }

    @Test
    void twoSignalsCanFindTheDrawerStillOpen() {
        assertTrue(rule.keepsPage(DIALOGS, true, true, 0));
        assertTrue(rule.keepsPage(HOME_KEY, true, true, 5));
        assertTrue(rule.keepsPage(INTENT, false, true, 60));
        assertFalse(rule.keepsPage(DIALOGS, false, true, 400), "the next press");
    }

    @Test
    void theNextPressGoesToTheStartPageWithAllItsSignals() {
        assertTrue(rule.keepsPage(HOME_KEY, true, true, 0));
        assertTrue(rule.keepsPage(DIALOGS, false, true, 5));
        assertTrue(rule.keepsPage(INTENT, false, true, 50));
        assertFalse(rule.keepsPage(HOME_KEY, false, true, 500));
        assertFalse(rule.keepsPage(DIALOGS, false, true, 505));
        assertFalse(rule.keepsPage(INTENT, false, true, 550));
        assertFalse(rule.keepsPage(RESUME, false, true, 560), "not left over from the first press");
    }

    @Test
    void aLateSignalIsAnotherPress() {
        assertTrue(rule.keepsPage(INTENT, true, true, 0));
        assertFalse(rule.keepsPage(DIALOGS, false, true, DrawerHomeRule.PRESS_MS + 1));
        assertTrue(rule.keepsPage(INTENT, true, true, 10_000), "the drawer opened again");
        assertTrue(rule.keepsPage(RESUME, false, true, 10_000 + DrawerHomeRule.PRESS_MS));
    }

    @Test
    void homeOnTheHomeScreenAndWithTheSwitchOffGoesToTheStartPage() {
        assertFalse(rule.keepsPage(INTENT, false, true, 0));
        assertFalse(rule.keepsPage(INTENT, true, false, 100));
        assertFalse(rule.keepsPage(DIALOGS, false, false, 110));
    }
}
