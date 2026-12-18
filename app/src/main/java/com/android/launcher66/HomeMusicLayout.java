package com.android.launcher66;

import android.content.SharedPreferences;

import com.android.launcher66.settings.Keys;

/** Keep the two labels in one draggable area so changing their order never moves other controls. */
public final class HomeMusicLayout extends HomeWidgetLayout<HomeMusicLayout.Part> {
    public enum Part { COVER, TRACK, POSITION, BUTTONS }

    public HomeMusicLayout(String value) {
        super(Part.class);
        place(Part.COVER, new Box(0, 0, SIZE, 3900));
        place(Part.TRACK, new Box(0, 3900, SIZE, 6500));
        place(Part.POSITION, new Box(0, 6500, SIZE, 7600));
        place(Part.BUTTONS, new Box(0, 7600, SIZE, SIZE));
        restore(value);
    }

    public static WidgetBarLines.Text lines(SharedPreferences prefs) {
        return WidgetBarLines.parse(prefs.getString(Keys.HOME_MUSIC_LINE_MODE, null), false);
    }
}
