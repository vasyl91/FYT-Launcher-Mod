package com.android.launcher66;

import com.android.launcher66.BarDate.Part;
import com.android.launcher66.settings.Keys;

public final class HomeDateLayout extends HomeWidgetLayout<Part> {
    public static String key(Part part) {
        return switch (part) {
            case DATE -> Keys.HOME_DATE_FORMAT;
            case WEEKDAY -> Keys.HOME_WEEKDAY_FORMAT;
            case TIME -> Keys.HOME_TIME_FORMAT;
        };
    }

    public static String pattern(Part part, String stored) {
        if (part.patterns.contains(stored)) return stored;
        return switch (part) {
            case DATE -> "yyyy/MM/dd";
            case WEEKDAY -> "EEEE";
            case TIME -> "HH:mm";
        };
    }

    private HomeDateLayout() {
        super(Part.class);
        place(Part.TIME, new Box(0, 0, 7000, SIZE));
        place(Part.DATE, new Box(7000, 0, SIZE, 5000));
        place(Part.WEEKDAY, new Box(7000, 5000, SIZE, SIZE));
    }

    public static HomeDateLayout decode(String value) {
        HomeDateLayout result = new HomeDateLayout();
        result.restore(value);
        return result;
    }
}
