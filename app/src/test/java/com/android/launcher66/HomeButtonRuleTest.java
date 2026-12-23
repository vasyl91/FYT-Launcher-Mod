package com.android.launcher66;

import static com.android.launcher66.DrawerHomeRule.PRESS_MS;
import static com.android.launcher66.DrawerHomeRule.Signal.DIALOGS;
import static com.android.launcher66.DrawerHomeRule.Signal.HOME_KEY;
import static com.android.launcher66.DrawerHomeRule.Signal.INTENT;
import static com.android.launcher66.DrawerHomeRule.Signal.RESUME;
import static com.android.launcher66.HomeButtonRule.Found.AWAY;
import static com.android.launcher66.HomeButtonRule.Found.COVERED;
import static com.android.launcher66.HomeButtonRule.Found.OTHER_PAGE;
import static com.android.launcher66.HomeButtonRule.Found.START_PAGE;
import static com.android.launcher66.HomeButtonRule.Found.UNIT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.DrawerHomeRule.Signal;
import com.android.launcher66.HomeButtonRule.Found;

import org.junit.jupiter.api.Test;

/** The Home button's own action: once for a press on the home screen, never for one that brought or closed something. */
class HomeButtonRuleTest {

    private static final Signal[][] ORDERS = {{HOME_KEY, DIALOGS, INTENT, RESUME}, {INTENT, RESUME, HOME_KEY, DIALOGS},
            {HOME_KEY, INTENT, RESUME, DIALOGS}, {INTENT, RESUME}, {INTENT}};

    private final HomeButtonRule rule = new HomeButtonRule(100);
    private int asked;

    private boolean acts(Signal signal, Found found, boolean startPageFirst, long now) {
        return rule.acts(signal, () -> {
            asked++;
            return found;
        }, startPageFirst, now);
    }

    @Test
    void whatTheFirstSignalFindsCountsForThePressInAnyOrder() {
        long now = 0;
        for (Signal[] order : ORDERS) {
            now += 10_000;
            asked = 0;
            for (int i = 0; i < order.length; i++) {
                // After the first signal the launcher is busy with the press: what it finds then counts no more
                assertTrue(acts(order[i], i == 0 ? START_PAGE : COVERED, true, now += 40), order[0] + " first, " + order[i]);
            }
            assertEquals(1, asked, order[0] + " first");
        }
    }

    @Test
    void homeInAnAppAndHomeThatClosesSomethingAreUsedUp() {
        long now = 0;
        for (Found found : new Found[] {AWAY, UNIT, COVERED}) {
            for (Signal[] order : ORDERS) {
                now += 10_000;
                for (Signal signal : order) {
                    assertFalse(acts(signal, signal == order[0] ? found : START_PAGE, false, now += 40), found + " " + signal);
                    assertFalse(rule.done(signal, now));
                }
                assertTrue(acts(INTENT, START_PAGE, false, now += 300), "the next press, after " + found);
            }
        }
    }

    @Test
    void theStartPageComesFirstWithTheSwitchOn() {
        for (Signal signal : new Signal[] {HOME_KEY, DIALOGS, INTENT, RESUME}) {
            assertFalse(acts(signal, OTHER_PAGE, true, 10), "goes to the start page");
        }
        assertTrue(acts(HOME_KEY, START_PAGE, true, 250), "the next press, with the pages still on their way");
        assertTrue(acts(INTENT, START_PAGE, true, 290));
    }

    @Test
    void everyPageHasTheActionWithTheSwitchOff() {
        assertTrue(acts(HOME_KEY, OTHER_PAGE, false, 0));
        assertTrue(acts(DIALOGS, OTHER_PAGE, false, 5), "the pages stay");
        assertTrue(acts(INTENT, OTHER_PAGE, false, 50));
        assertTrue(acts(HOME_KEY, START_PAGE, false, 900));
    }

    @Test
    void theActionIsDoneWithTheIntentAndLateSignalsDoNothing() {
        acts(HOME_KEY, START_PAGE, true, 0);
        assertFalse(rule.done(DIALOGS, 5), "the intent is still to come");
        assertFalse(rule.done(INTENT, 40), "it brings the action");
        acts(INTENT, START_PAGE, true, 40);
        assertTrue(rule.done(DIALOGS, 60));
        assertFalse(rule.done(HOME_KEY, 500), "the next press");

        acts(INTENT, START_PAGE, true, 10_000);
        assertTrue(rule.done(HOME_KEY, 10_200), "the key's broadcast after the intent");
        assertFalse(rule.done(HOME_KEY, 10_000 + PRESS_MS + 1), "too late for this press");
    }

    @Test
    void theNextPressIsJudgedAnew() {
        acts(HOME_KEY, START_PAGE, true, 0);
        acts(INTENT, START_PAGE, true, 40);
        assertFalse(acts(HOME_KEY, COVERED, true, 600), "it closes the drawer the action opened");
        assertFalse(acts(INTENT, START_PAGE, true, 640));
        assertTrue(acts(HOME_KEY, START_PAGE, true, 1200));
    }

    @Test
    void aSignalToldTwiceIsOnePress() {
        assertFalse(acts(HOME_KEY, OTHER_PAGE, true, 0));
        assertFalse(acts(DIALOGS, START_PAGE, true, 5), "the pages set off for the start page");
        assertFalse(acts(HOME_KEY, START_PAGE, true, 10), "still the press that goes there");
        assertFalse(acts(INTENT, START_PAGE, true, 40));

        assertTrue(acts(INTENT, START_PAGE, true, 5000));
        assertTrue(rule.done(INTENT, 5100), "the action has come");
        assertFalse(rule.done(INTENT, 5101), "the next press");
    }

    @Test
    void theSystemsDialogsAndAResumeBeginNoPress() {
        assertFalse(acts(DIALOGS, START_PAGE, false, 0));
        assertFalse(acts(RESUME, START_PAGE, false, 10));
        assertEquals(0, asked);
        assertTrue(acts(INTENT, START_PAGE, false, 20));
        assertFalse(acts(RESUME, START_PAGE, false, 20 + PRESS_MS + 1), "a resume of its own");
        assertFalse(rule.done(HOME_KEY, 3000));
    }

    @Test
    void repeatedDialogsDoNotKeepAPressAlive() {
        acts(INTENT, START_PAGE, true, 0);
        for (long now = 1000; now <= 3000; now += 1000) acts(DIALOGS, START_PAGE, true, now);
        assertFalse(rule.done(HOME_KEY, 3100));
    }
}
