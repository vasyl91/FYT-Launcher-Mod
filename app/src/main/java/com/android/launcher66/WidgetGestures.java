package com.android.launcher66;

import com.android.launcher66.settings.Keys;

import static com.android.launcher66.DateWidgetOptions.*;

/** Ordered choices are shared by both gestures. An app choice carries a package after the prefix. */
public record WidgetGestures(String click, String longClick, String... choices) {
    public static final String OPEN_RADIO = "radio";
    public static final WidgetGestures RADIO = new WidgetGestures(Keys.HOME_RADIO_CLICK,
            Keys.HOME_RADIO_LONG_CLICK, NONE, OPEN_RADIO, APP, EDIT);
    public static final String LAST = "last";
    public static final WidgetGestures MUSIC = new WidgetGestures(Keys.HOME_MUSIC_CLICK,
            Keys.HOME_MUSIC_LONG_CLICK, NONE, LAST, APP, EDIT);

    /** The bar's weather widget (BarWeatherLayout). */
    public static final WidgetGestures WEATHER = new WidgetGestures(Keys.BAR_WEATHER_CLICK,
            Keys.BAR_WEATHER_LONG_CLICK, NONE, APP, EDIT);

    public static WidgetGestures date(DateWidgetOptions options) {
        return new WidgetGestures(options.click, options.longClick, NONE, SETTINGS, ALARM, APP, EDIT);
    }

    public String defaultAction(String key) {
        if (longClick.equals(key)) return EDIT;
        if (this == RADIO) return OPEN_RADIO;
        return java.util.Arrays.asList(choices).contains(LAST) ? LAST : NONE;
    }

    public int selected(String value) {
        for (int i = 0; i < choices.length; i++) {
            if (choices[i].equals(value) || (APP.equals(choices[i]) && value.startsWith(APP))) return i;
        }
        return 0;
    }
}
