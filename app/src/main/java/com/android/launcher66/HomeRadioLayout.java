package com.android.launcher66;

/** The two tuning buttons start below the band and unit, either side of the frequency. */
public final class HomeRadioLayout extends HomeWidgetLayout<HomeRadioLayout.Part> {
    public enum Part { BAND, FREQUENCY, UNIT, PREVIOUS, NEXT }

    public HomeRadioLayout(String value) {
        super(Part.class);
        place(Part.BAND, new Box(0, 0, 2200, 4000));
        place(Part.FREQUENCY, new Box(2200, 0, 7800, SIZE));
        place(Part.UNIT, new Box(7800, 0, SIZE, 4000));
        place(Part.PREVIOUS, new Box(0, 4000, 2200, SIZE));
        place(Part.NEXT, new Box(7800, 4000, SIZE, SIZE));
        restore(value);
    }
}
