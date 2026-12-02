package com.android.launcher66;

import com.android.launcher66.BarOrder.Element;
import com.android.launcher66.settings.Keys;

/**
 * The widths of the widget bar's elements: the app drawer's button {@code DRAWER}, the apps list {@code APPS}, the
 * music widget {@code MUSIC}, the date {@code DATE} and the weather {@code WEATHER}, each a share of the bar's width.
 *
 * <p>The rule (the owner, 2026-12-01, replacing the sharing of D-87): <b>the user sets every width</b>, per
 * orientation, with the sliders under "Order of the bar's elements" (BarOrderFragment, BarWidthsView), and it is
 * stored under {@link #widthKey}. Nothing is worked out for an element that is not there: a hidden element has no
 * width, and the screen that hides it has given its width to its neighbours already. Where nothing is stored an
 * element has its {@linkplain #usual usual} width, the {@code constraintWidth_percent} of custom_layout_two_user in
 * layout-land and layout-port. The usual widths of an orientation add up to exactly 1.0 (BarSharesTest).
 *
 * <p>The date is off by default in portrait ({@link #hiddenByDefault}). Where it is off and nothing is stored, its
 * neighbours in the default order have its usual width between them, half each, as if the order screen had turned it
 * off ({@link #initial}).
 *
 * <p>The widths always fit the bar ({@link #fit}, round 32): together the elements shown are never wider than the bar.
 * Where the stored widths add up to more (an element turned on again, or the widths of one orientation stored while
 * the other one hid an element, since the "hide ..." options but the date's are the same in both), the last elements
 * of the order are narrowed, none below its {@linkplain #minimum minimum}, exactly as the order screen narrows them.
 * An element turned off gives its width to its neighbours in the bar ({@link #withoutElement}), in every orientation
 * whose bar it leaves. Pure Java, so that it has a test.
 */
public final class BarShares {

    // The usual shares are the constraintWidth_percent of custom_layout_two_user in layout-land and layout-port; they
    // are repeated here so that this class needs no other (BarSharesUsualTest holds them to BarCapacity and the layouts'
    // sizes in Workspace). Landscape and portrait each add up to 1.0: the room the owner's first figures left over
    // went to the music (landscape) and the date (portrait), 2026-12-01.
    static final float DRAWER_LAND = 0.09f;
    static final float DRAWER_PORT = 0.08f;
    static final float APPS_LAND = 0.4395f;
    static final float APPS_PORT = 0.438f;
    static final float MUSIC_LAND = 0.3005f;
    static final float MUSIC_PORT = 0.29f;
    static final float DATE_LAND = 0.05f;
    static final float DATE_PORT = 0.062f;
    static final float WEATHER_LAND = 0.12f;
    static final float WEATHER_PORT = 0.13f;

    /** The narrowest a narrow element (the app drawer button, the date, the weather) gets, as a share of its usual width. */
    public static final float MIN_OF_USUAL_NARROW = 0.85f;
    /** The narrowest a wide element (the apps, the music) gets, as a share of its usual width. */
    public static final float MIN_OF_USUAL_WIDE = 0.7f;

    private static final int COUNT = Element.values().length;

    /** The widths of the elements; 0 for one that is not shown. */
    static final class Result {
        private final float[] mShare = new float[COUNT];
        private final boolean[] mShown = new boolean[COUNT];

        float share(Element element) {
            return mShare[element.ordinal()];
        }

        boolean shown(Element element) {
            return mShown[element.ordinal()];
        }

        int shownCount() {
            int n = 0;
            for (boolean shown : mShown) {
                n += shown ? 1 : 0;
            }
            return n;
        }

        /** No element is left: the bar has nothing to show. */
        boolean empty() {
            return shownCount() == 0;
        }

        float total() {
            float sum = 0f;
            for (float s : mShare) {
                sum += s;
            }
            return sum;
        }
    }

    private BarShares() {
    }

    /**
     * Whether the widget bar has nothing left to show with these hidden (the order screen then turns "Display
     * horizontal bar" off and says so).
     */
    public static boolean empty(boolean drawerHidden, boolean appsHidden, boolean musicHidden, boolean dateHidden,
                                boolean weatherHidden) {
        return drawerHidden && appsHidden && musicHidden && dateHidden && weatherHidden;
    }

    /** The share an element has when the user has not changed it. */
    public static float usual(Element element, boolean portrait) {
        switch (element) {
            case DRAWER:
                return portrait ? DRAWER_PORT : DRAWER_LAND;
            case APPS:
                return portrait ? APPS_PORT : APPS_LAND;
            case MUSIC:
                return portrait ? MUSIC_PORT : MUSIC_LAND;
            case DATE:
                return portrait ? DATE_PORT : DATE_LAND;
            default:
                return portrait ? WEATHER_PORT : WEATHER_LAND;
        }
    }

    /** The narrowest an element gets, as a share of its usual width (the sliders of BarWidthsView, {@link #fit}). */
    public static float minOfUsual(Element element) {
        return element == Element.APPS || element == Element.MUSIC ? MIN_OF_USUAL_WIDE : MIN_OF_USUAL_NARROW;
    }

    /** The narrowest an element gets, as a share of the bar's width. */
    public static float minimum(Element element, boolean portrait) {
        return usual(element, portrait) * minOfUsual(element);
    }

    /**
     * The widths so that the elements shown fit the bar: where together they are wider than the bar, the last ones of
     * {@code order} are narrowed, from the last towards the first, none below its {@linkplain #minimum minimum}. The
     * widths that fit are given back as they are. A hidden element, or one that {@code order} does not hold, is left as
     * it is and counts for nothing. Widths are rounded to 1/10000 as the order screen stores them.
     *
     * @param order   the elements from the bar's left to its right (the whole stored order, or only those shown)
     * @param widths  the width of every element, indexed by {@code Element.ordinal()}; not changed
     * @param hidden  whether the element is hidden, indexed the same way
     * @return a new array of the widths, indexed the same way
     */
    public static float[] fit(java.util.List<Element> order, float[] widths, boolean[] hidden, boolean portrait) {
        float[] fitted = widths.clone();
        float total = 0f;
        for (Element e : order) {
            if (!hidden[e.ordinal()]) {
                total += Math.max(0f, fitted[e.ordinal()]);
            }
        }
        float overflow = total - 1f;
        for (int i = order.size() - 1; i >= 0 && overflow > 0.0001f; i--) {
            Element e = order.get(i);
            int at = e.ordinal();
            if (hidden[at]) {
                continue;
            }
            float width = Math.max(0f, fitted[at]);
            float take = Math.min(Math.max(0f, width - minimum(e, portrait)), overflow);
            if (take > 0f) {
                fitted[at] = round(width - take);
                overflow -= take;
            }
        }
        return fitted;
    }

    /**
     * The widths after {@code element} is turned off: its width goes to its neighbours among {@code shown}, half to
     * each (all to the only one there is), so that the rest of the bar does not move and no empty stretch grows. The
     * element keeps its own width, for the time it is turned on again. Nothing changes where {@code shown} does not
     * hold it.
     *
     * @param shown  the elements the bar shows now, from left to right, the element still among them
     * @param widths the width of every element, indexed by {@code Element.ordinal()}; not changed
     * @return a new array of the widths, indexed the same way
     */
    public static float[] withoutElement(java.util.List<Element> shown, Element element, float[] widths) {
        float[] result = widths.clone();
        int index = shown.indexOf(element);
        if (index < 0) {
            return result;
        }
        float width = Math.max(0f, widths[element.ordinal()]);
        Element before = index > 0 ? shown.get(index - 1) : null;
        Element after = index + 1 < shown.size() ? shown.get(index + 1) : null;
        float toBefore = 0f;
        float toAfter = 0f;
        if (before != null && after != null) {
            toBefore = round(width / 2f);
            toAfter = width - toBefore;
        } else if (before != null) {
            toBefore = width;
        } else if (after != null) {
            toAfter = width;
        }
        if (before != null) {
            result[before.ordinal()] = round(widths[before.ordinal()] + toBefore);
        }
        if (after != null) {
            result[after.ordinal()] = round(widths[after.ordinal()] + toAfter);
        }
        return result;
    }

    private static float round(float share) {
        return Math.round(share * 10000f) / 10000f;
    }

    /** Whether an element's "hide" option is true where nothing is stored: the date in portrait. */
    public static boolean hiddenByDefault(Element element, boolean portrait) {
        return portrait && element == Element.DATE;
    }

    /**
     * The width an element has where the user has stored none. It is the usual one, except in portrait while the date
     * is off: the date's usual width then goes to its neighbours in the default order, half to each (all to the only
     * one there is), the way the order screen does it when the date is turned off. The date itself keeps its usual
     * width, for the time it is turned on again.
     *
     * @param dateHidden whether the date is off now (its option as stored, else {@link #hiddenByDefault})
     */
    public static float initial(Element element, boolean portrait, boolean dateHidden) {
        float usual = usual(element, portrait);
        if (!portrait || !dateHidden || element == Element.DATE) {
            return usual;
        }
        java.util.List<Element> order = BarOrder.DEFAULT;
        int at = order.indexOf(Element.DATE);
        Element before = at > 0 ? order.get(at - 1) : null;
        Element after = at + 1 < order.size() ? order.get(at + 1) : null;
        float date = usual(Element.DATE, true);
        float toBefore = 0f;
        float toAfter = 0f;
        if (before != null && after != null) {
            toBefore = Math.round(date / 2f * 10000f) / 10000f;
            toAfter = date - toBefore;
        } else if (before != null) {
            toBefore = date;
        } else if (after != null) {
            toAfter = date;
        }
        if (element == before) {
            return Math.round((usual + toBefore) * 10000f) / 10000f;
        }
        if (element == after) {
            return Math.round((usual + toAfter) * 10000f) / 10000f;
        }
        return usual;
    }

    /** The key under which the user's width of an element is stored, for the orientation. */
    public static String widthKey(Element element, boolean portrait) {
        switch (element) {
            case DRAWER:
                return portrait ? Keys.DRAWER_PORT_WIDTH : Keys.DRAWER_LAND_WIDTH;
            case APPS:
                return portrait ? Keys.APPS_PORT_WIDTH : Keys.APPS_LAND_WIDTH;
            case MUSIC:
                return portrait ? Keys.MUSIC_PORT_WIDTH : Keys.MUSIC_LAND_WIDTH;
            case DATE:
                return portrait ? Keys.DATE_PORT_WIDTH : Keys.DATE_LAND_WIDTH;
            default:
                return portrait ? Keys.WEATHER_PORT_WIDTH : Keys.WEATHER_LAND_WIDTH;
        }
    }

    /**
     * The elements' widths in the bar: the given ones, fitted to the bar ({@link #fit}).
     *
     * @param widths the width of every element, indexed by {@code Element.ordinal()}; ignored for a hidden one
     * @param hidden whether the element is hidden, indexed the same way
     * @param order  the elements from the bar's left to its right
     */
    static Result of(float[] widths, boolean[] hidden, java.util.List<Element> order, boolean portrait) {
        return of(fit(order, widths, hidden, portrait), hidden);
    }

    /**
     * As {@link #of(float[], boolean[], java.util.List, boolean)}, the widths taken as they are (they fit already).
     *
     * @param widths the width of every element, indexed by {@code Element.ordinal()}; ignored for a hidden one
     * @param hidden whether the element is hidden, indexed the same way
     */
    static Result of(float[] widths, boolean[] hidden) {
        Result result = new Result();
        for (Element e : Element.values()) {
            int i = e.ordinal();
            result.mShown[i] = !hidden[i];
            result.mShare[i] = hidden[i] ? 0f : Math.max(0f, widths[i]);
        }
        return result;
    }
}
