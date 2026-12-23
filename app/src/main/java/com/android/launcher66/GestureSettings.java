package com.android.launcher66;

import android.content.SharedPreferences;

import com.android.launcher66.settings.Keys;

import java.util.EnumMap;
import java.util.Map;

/**
 * What each gesture of the home screen and the Home button do, read from the preferences.
 *
 * <p>The rules (the owner's plan of "Gestures and input", 2026-12-23):
 * <ul>
 *   <li>One choice is one key ({@link GestureInput#key}). While it has none, the setting it replaced counts, so nothing
 *       is migrated: "Swipe up to open the app drawer", "Swipe down for notifications" and "Double-tap action". The first
 *       change on the page writes the new key and leaves the old one as it is. An input without either does
 *       nothing.</li>
 *   <li>With "Stock layout" nothing has an action, as for every setting of the creator (CreatorPrefs).</li>
 *   <li>"Screen lock" acts only while "Allow screen lock" is on ({@link DoubleTapActions#lockAllowed}).</li>
 *   <li>The app drawer always has a way in ({@link DrawerAccess}): its button on the horizontal bar, or an input that
 *       opens it. A swipe to the side is no such input, it works on a home screen with a single page only. When
 *       nothing else is left, "Swipe up" opens the drawer whatever is chosen for it, and the choice is kept.</li>
 * </ul>
 * It only reads, from preferences that are in memory: TouchSettings keeps the answers for the touches.
 */
public final class GestureSettings {

    private GestureSettings() {
    }

    /** What is stored for an input, whether it can act now or not. */
    public static GestureChoice stored(SharedPreferences prefs, GestureInput input) {
        String own = prefs.getString(input.key, null);
        return own != null ? GestureChoice.parse(own) : replaced(prefs, input);
    }

    private static GestureChoice replaced(SharedPreferences prefs, GestureInput input) {
        switch (input) {
            case SWIPE_UP:
                return choice(prefs.getBoolean(Keys.SWIPE_UP_APP_DRAWER, false), GestureAction.APP_DRAWER);
            case SWIPE_DOWN:
                return choice(prefs.getBoolean(Keys.SWIPE_DOWN_NOTIFICATIONS, false), GestureAction.NOTIFICATIONS);
            case DOUBLE_TAP:
                String action = prefs.getString(Keys.DOUBLE_TAP_ACTION, DoubleTapActions.NONE);
                return DoubleTapActions.LOCK.equals(action) ? GestureChoice.action(GestureAction.SCREEN_LOCK)
                        : choice(DoubleTapActions.SCREEN_OFF.equals(action), GestureAction.SCREEN_OFF);
            default:
                return GestureChoice.NONE;
        }
    }

    private static GestureChoice choice(boolean on, GestureAction action) {
        return on ? GestureChoice.action(action) : GestureChoice.NONE;
    }

    /** The choice after the rules of the lock and of the drawer: what the row of the input shows. */
    public static GestureChoice chosen(SharedPreferences prefs, GestureInput input) {
        if (input == GestureInput.SWIPE_UP && swipeUpIsTheOnlyWay(prefs)) return GestureChoice.action(GestureAction.APP_DRAWER);
        GestureChoice choice = stored(prefs, input);
        return choice.is(GestureAction.SCREEN_LOCK) && !DoubleTapActions.lockAllowed(prefs) ? GestureChoice.NONE : choice;
    }

    /** What an input does on the home screen now. */
    static GestureChoice active(SharedPreferences prefs, GestureInput input) {
        return CreatorPrefs.of(prefs).creatorOn() ? chosen(prefs, input) : GestureChoice.NONE;
    }

    /** {@link #active} of every input. */
    static Map<GestureInput, GestureChoice> active(SharedPreferences prefs) {
        Map<GestureInput, GestureChoice> all = new EnumMap<>(GestureInput.class);
        for (GestureInput input : GestureInput.values()) all.put(input, active(prefs, input));
        return all;
    }

    /** Whether nothing but "Swipe up" opens the drawer: it does then, whatever is chosen for it. */
    public static boolean swipeUpIsTheOnlyWay(SharedPreferences prefs) {
        if (!DrawerAccess.swipeUpRequired(prefs.getBoolean(Keys.DISPLAY_HORIZONTAL_BAR, true),
                prefs.getBoolean(Keys.HORIZONTAL_BAR_NO_DRAWER, false))) return false;
        for (GestureInput input : GestureInput.values()) {
            if (DrawerAccess.isWayIn(input) && stored(prefs, input).is(GestureAction.APP_DRAWER)) return false;
        }
        return true;
    }

    /** "Allow screen lock" was turned off: every input that locked the screen does nothing from now on. */
    public static void withoutLock(SharedPreferences prefs, SharedPreferences.Editor edit) {
        for (GestureInput input : GestureInput.values()) {
            if (stored(prefs, input).is(GestureAction.SCREEN_LOCK)) edit.putString(input.key, GestureChoice.NONE.store());
        }
    }

    /** Whether "Screen lock" is chosen for an input. */
    static boolean locks(SharedPreferences prefs) {
        if (!CreatorPrefs.of(prefs).creatorOn()) return false;
        for (GestureInput input : GestureInput.values()) {
            if (stored(prefs, input).is(GestureAction.SCREEN_LOCK)) return true;
        }
        return false;
    }
}
