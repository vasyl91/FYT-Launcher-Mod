package com.android.launcher66;

import com.android.launcher66.settings.Keys;

/**
 * What can have an action of its own on the page "Gestures and input": the gestures of the home screen and the Home
 * button, in the order of the page.
 *
 * <p>The rule: one choice is one preference ({@link #key}), written as {@link GestureChoice#store} writes it. A value
 * stays under its key for good, so a constant can be renamed but not its key. Pure Java.
 */
public enum GestureInput {

    SWIPE_UP("gesture_swipe_up"),
    SWIPE_DOWN("gesture_swipe_down"),
    SWIPE_LEFT("gesture_swipe_left"),
    SWIPE_RIGHT("gesture_swipe_right"),
    DOUBLE_TAP(Keys.GESTURE_DOUBLE_TAP),
    DOUBLE_TAP_SWIPE_UP("gesture_double_tap_swipe_up"),
    DOUBLE_TAP_SWIPE_DOWN("gesture_double_tap_swipe_down"),
    TWO_FINGER_SWIPE_UP("gesture_two_finger_swipe_up"),
    TWO_FINGER_SWIPE_DOWN("gesture_two_finger_swipe_down"),
    PINCH_IN("gesture_pinch_in"),
    PINCH_OUT("gesture_pinch_out"),
    ROTATE_COUNTERCLOCKWISE("gesture_rotate_counterclockwise"),
    ROTATE_CLOCKWISE("gesture_rotate_clockwise"),
    HOME_BUTTON(Keys.INPUT_HOME);

    /** The preference that holds the choice. */
    public final String key;

    GestureInput(String key) {
        this.key = key;
    }

    /** The input of a key, null for any other key. */
    public static GestureInput of(String key) {
        for (GestureInput input : values()) {
            if (input.key.equals(key)) return input;
        }
        return null;
    }
}
