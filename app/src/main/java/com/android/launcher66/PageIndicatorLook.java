package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Point;

import com.android.launcher66.PageIndicatorGeometry.Align;
import com.android.launcher66.settings.BarLayouts;
import com.android.launcher66.settings.HorizontalBarDimensions;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.VerticalBarDimensions;

/**
 * What the user set for the page indicator, read once: the home screen reads it through {@link HomePrefs}, the settings
 * from what is stored. The place and the lengths are worked out for a screen here, so that the settings show the indicator
 * where and how the home screen does.
 */
public final class PageIndicatorLook {

    public final PageIndicatorStyle style;
    public final int size;
    public final Align align;
    public final int color;
    /** The share of the way down the container's top is at, negative while the user has not moved it. */
    private final float place;

    private PageIndicatorLook(PageIndicatorStyle style, int size, Align align, int color, float place) {
        this.style = style;
        this.size = size;
        this.align = align;
        this.color = color;
        this.place = place;
    }

    public static PageIndicatorLook of(Context context, SharedPreferences prefs) {
        PageIndicatorStyle style = PageIndicatorStyle.of(prefs.getString(Keys.PAGE_INDICATOR_STYLE, null));
        return new PageIndicatorLook(style,
                PageIndicatorGeometry.size(prefs.getInt(Keys.PAGE_INDICATOR_SIZE, PageIndicatorGeometry.DEFAULT_SIZE)),
                Align.of(prefs.getInt(Keys.PAGE_INDICATOR_ALIGN, Align.CENTER.ordinal())),
                color(context, prefs), prefs.getFloat(Keys.PAGE_INDICATOR_PLACE, -1f));
    }

    /**
     * The colour the user chose, with its transparency. Without one, and after "Default" in the picker, every look has the
     * global colour of the theme and follows it (the owner, 2026-12-23).
     */
    private static int color(Context context, SharedPreferences prefs) {
        return prefs.getInt(Keys.PAGE_INDICATOR_COLOR, ThemeAccent.color(context));
    }

    /** The same look with another style, for the samples of the dialog. */
    public PageIndicatorLook with(PageIndicatorStyle other) {
        return new PageIndicatorLook(other, size, align, color, place);
    }

    /** The width the vertical bar has as standard on a screen of this size. */
    public static int standardBar(Point screen) {
        return VerticalBarDimensions.legacyWidth(screen.y > screen.x, Math.max(screen.x, screen.y));
    }

    public PageIndicatorGeometry geometry(Point screen, int pages) {
        return new PageIndicatorGeometry(style, screen.x, standardBar(screen), size, pages);
    }

    public int containerHeight(Point screen) {
        return PageIndicatorGeometry.containerHeight(standardBar(screen), size);
    }

    /**
     * The container's top on the screen. Until the user moves it, it stands right above the horizontal bar, or at the
     * bottom of the screen where that bar is not.
     */
    public int top(Context context, SharedPreferences prefs, Point screen) {
        int height = containerHeight(screen);
        BarLayouts.BarPrefs bars = BarLayouts.prefs(prefs);
        boolean aboveBar = bars.horizontalDisplayed() && !bars.bool(Keys.HORIZONTAL_BAR_TOP);
        int bottom = screen.y - (aboveBar ? HorizontalBarDimensions.boxBarHeight(context, prefs) : 0);
        return PageIndicatorGeometry.top(place, screen.y, height, bottom - height);
    }
}
