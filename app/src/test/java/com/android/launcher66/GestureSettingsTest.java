package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import com.android.launcher66.settings.Keys;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** What each gesture does: its own choice, else the setting it replaced, under the rules of the drawer and of the lock. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class GestureSettingsTest {

    private SharedPreferences prefs;

    @Before public void setup() {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).commit();
    }

    private void choose(GestureInput input, GestureAction action) {
        prefs.edit().putString(input.key, GestureChoice.action(action).store()).commit();
    }

    private GestureAction active(GestureInput input) {
        return GestureSettings.active(prefs, input).action;
    }

    @Test public void nothingIsSetAtFirst() {
        for (GestureInput input : GestureInput.values()) assertEquals(input.key, GestureAction.NONE, active(input));
        assertFalse(GestureSettings.locks(prefs));
    }

    @Test public void theFormerSettingsCountUntilAGestureHasAChoiceOfItsOwn() {
        prefs.edit().putBoolean(Keys.SWIPE_UP_APP_DRAWER, true).putBoolean(Keys.SWIPE_DOWN_NOTIFICATIONS, true)
                .putString(Keys.DOUBLE_TAP_ACTION, "screen_off").commit();
        assertEquals(GestureAction.APP_DRAWER, active(GestureInput.SWIPE_UP));
        assertEquals(GestureAction.NOTIFICATIONS, active(GestureInput.SWIPE_DOWN));
        assertEquals(GestureAction.SCREEN_OFF, active(GestureInput.DOUBLE_TAP));
        assertEquals(GestureAction.NONE, active(GestureInput.PINCH_IN));

        for (GestureInput input : new GestureInput[] {GestureInput.SWIPE_UP, GestureInput.SWIPE_DOWN, GestureInput.DOUBLE_TAP}) {
            choose(input, GestureAction.NONE);
            assertEquals(input.key, GestureAction.NONE, active(input));
            choose(input, GestureAction.ASSISTANT);
            assertEquals(input.key, GestureAction.ASSISTANT, active(input));
        }
        assertTrue("the former setting stays as it was", prefs.getBoolean(Keys.SWIPE_UP_APP_DRAWER, false));
    }

    @Test public void theStockLayoutHasNoGestures() {
        prefs.edit().putBoolean(Keys.SWIPE_DOWN_NOTIFICATIONS, true).commit();
        choose(GestureInput.SWIPE_UP, GestureAction.APP_DRAWER);
        choose(GestureInput.HOME_BUTTON, GestureAction.ASSISTANT);
        // Hidden there too, but the stock layout always has its bar
        prefs.edit().putBoolean(Keys.HORIZONTAL_BAR_NO_DRAWER, true).putBoolean(Keys.USER_LAYOUT, false).commit();
        for (SharedPreferences read : new SharedPreferences[] {prefs, HomePrefs.wrap(prefs)}) {
            for (GestureChoice choice : GestureSettings.active(read).values()) assertTrue(choice.none());
        }
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).commit();
        assertEquals(GestureAction.ASSISTANT, active(GestureInput.HOME_BUTTON));
    }

    @Test public void theDrawerKeepsAWayIn() {
        // Without its button the swipe up is the way, whatever is chosen for it
        prefs.edit().putBoolean(Keys.DISPLAY_HORIZONTAL_BAR, false).commit();
        assertEquals(GestureAction.APP_DRAWER, active(GestureInput.SWIPE_UP));
        assertTrue(GestureSettings.swipeUpIsTheOnlyWay(prefs));
        choose(GestureInput.SWIPE_UP, GestureAction.ASSISTANT);
        assertEquals(GestureAction.APP_DRAWER, active(GestureInput.SWIPE_UP));
        assertEquals("the choice is kept", GestureAction.ASSISTANT, GestureSettings.stored(prefs, GestureInput.SWIPE_UP).action);

        // Any other gesture or the Home button that opens it frees the swipe up
        choose(GestureInput.HOME_BUTTON, GestureAction.APP_DRAWER);
        assertEquals(GestureAction.ASSISTANT, active(GestureInput.SWIPE_UP));
        assertFalse(GestureSettings.swipeUpIsTheOnlyWay(prefs));
        choose(GestureInput.HOME_BUTTON, GestureAction.NONE);
        choose(GestureInput.PINCH_OUT, GestureAction.APP_DRAWER);
        assertEquals(GestureAction.ASSISTANT, active(GestureInput.SWIPE_UP));
        choose(GestureInput.PINCH_OUT, GestureAction.NONE);

        // Not a swipe to the side: a second page would close the way
        choose(GestureInput.SWIPE_LEFT, GestureAction.APP_DRAWER);
        assertEquals(GestureAction.APP_DRAWER, active(GestureInput.SWIPE_UP));

        // Chosen for the swipe up itself, it is still the only way: another choice would do nothing
        choose(GestureInput.SWIPE_UP, GestureAction.APP_DRAWER);
        assertTrue(GestureSettings.swipeUpIsTheOnlyWay(prefs));

        // The bar is back, but without the button
        choose(GestureInput.SWIPE_UP, GestureAction.NONE);
        prefs.edit().putBoolean(Keys.DISPLAY_HORIZONTAL_BAR, true).commit();
        assertEquals(GestureAction.NONE, active(GestureInput.SWIPE_UP));
        assertFalse(GestureSettings.swipeUpIsTheOnlyWay(prefs));
        prefs.edit().putBoolean(Keys.HORIZONTAL_BAR_NO_DRAWER, true).commit();
        assertEquals(GestureAction.APP_DRAWER, active(GestureInput.SWIPE_UP));
    }

    @Test public void theScreenLocksOnlyWhileItIsAllowed() {
        choose(GestureInput.PINCH_IN, GestureAction.SCREEN_LOCK);
        assertEquals(GestureAction.NONE, active(GestureInput.PINCH_IN));
        prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true).commit();
        assertEquals(GestureAction.SCREEN_LOCK, active(GestureInput.PINCH_IN));
        assertTrue(GestureSettings.locks(prefs));
        prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, false).commit();
        assertEquals(GestureAction.NONE, active(GestureInput.PINCH_IN));
        assertEquals("the choice is kept", GestureAction.SCREEN_LOCK, GestureSettings.stored(prefs, GestureInput.PINCH_IN).action);
    }

    @Test public void withoutTheLockItsInputsDoNothingForGood() {
        prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true).putString(Keys.DOUBLE_TAP_ACTION, "lock").commit();
        choose(GestureInput.PINCH_IN, GestureAction.SCREEN_LOCK);
        choose(GestureInput.PINCH_OUT, GestureAction.ASSISTANT);
        SharedPreferences.Editor edit = prefs.edit();
        GestureSettings.withoutLock(prefs, edit);
        edit.commit();
        assertTrue("the former double tap too", GestureSettings.stored(prefs, GestureInput.DOUBLE_TAP).none());
        assertTrue(GestureSettings.stored(prefs, GestureInput.PINCH_IN).none());
        assertEquals(GestureAction.ASSISTANT, active(GestureInput.PINCH_OUT));
        assertFalse("nothing is written for an input without a choice", prefs.contains(GestureInput.SWIPE_UP.key));
    }

    @Test public void lockingIsOffByDefaultUnlessTheFormerDoubleTapLocks() {
        assertFalse(DoubleTapActions.lockAllowed(prefs));
        prefs.edit().putString(Keys.DOUBLE_TAP_ACTION, "screen_off").commit();
        assertFalse(DoubleTapActions.lockAllowed(prefs));
        prefs.edit().putString(Keys.DOUBLE_TAP_ACTION, "lock").commit();
        assertTrue(DoubleTapActions.lockAllowed(prefs));
        assertEquals(GestureAction.SCREEN_LOCK, active(GestureInput.DOUBLE_TAP));
        // Another action for the double tap: nothing locks any more, and the switch shows off
        choose(GestureInput.DOUBLE_TAP, GestureAction.ASSISTANT);
        assertFalse(DoubleTapActions.lockAllowed(prefs));
        // Once set, the switch is what counts
        prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true).commit();
        assertTrue(DoubleTapActions.lockAllowed(prefs));
    }

    @Test public void theServiceIsAskedForOnlyForAGestureThatLocks() {
        assertFalse(DoubleTapActions.needsAccessibility(HomePrefs.wrap(prefs)));
        prefs.edit().putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true).commit();
        assertFalse(DoubleTapActions.needsAccessibility(HomePrefs.wrap(prefs)));
        choose(GestureInput.ROTATE_CLOCKWISE, GestureAction.SCREEN_LOCK);
        assertTrue(DoubleTapActions.needsAccessibility(HomePrefs.wrap(prefs)));
        prefs.edit().putString("screen_lock_method", "admin").commit();
        assertFalse(DoubleTapActions.needsAccessibility(HomePrefs.wrap(prefs)));
        prefs.edit().remove("screen_lock_method").putBoolean(Keys.USER_LAYOUT, false).commit();
        assertFalse(DoubleTapActions.needsAccessibility(HomePrefs.wrap(prefs)));
    }
}
