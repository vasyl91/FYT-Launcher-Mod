package com.android.launcher66;

import com.android.launcher66.BarDate.Part;

/** Namespaces shared by the two editors and their views. A package is stored independently of its label. */
public enum DateWidgetOptions {
    HOME("home_date_"), BAR("bar_date_");

    public static final String NONE = "none";
    public static final String SETTINGS = "settings";
    public static final String ALARM = "alarm";
    public static final String APP = "app:";
    public static final String EDIT = "edit";

    public final String click, longClick;
    private final String fit;

    DateWidgetOptions(String prefix) {
        click = prefix + "click";
        longClick = prefix + "long_click";
        fit = prefix + "fit_";
    }

    public String fitKey(Part part) {
        return fit + switch (part) {
            case DATE -> "date";
            case WEEKDAY -> "weekday";
            case TIME -> "time";
        };
    }

    public boolean isFitKey(String key) {
        return key != null && key.startsWith(fit);
    }

    public String defaultAction(String key) {
        return longClick.equals(key) ? EDIT : NONE;
    }
}
