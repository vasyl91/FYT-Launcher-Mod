package com.android.launcher66;

import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.constraintlayout.widget.ConstraintSet;

import com.android.launcher66.settings.Keys;

/**
 * Builds the widget bar from the user's settings: the elements that are hidden are out of the way, and every other one
 * has the width the user gave it (BarShares; nothing is worked out for a hidden element, the order screen gave its
 * width to the neighbours when it was hidden). The apps list fitted to its icons gives the room it does not need to
 * the other visible elements (WidgetBarPlan). Where the user arranged the inside of the music widget, his arrangement
 * replaces the usual one (BarMusicBox). One piece of code for the four layouts (custom_layout_two_user and
 * custom_layout_two_user_vertical, in layout-land and layout-port), for the bar of the first page and
 * for the overlay of the auto-hide bar.
 *
 * <p>It runs on a freshly inflated bar, before any view of the music widget is looked up and
 * bound: when the buttons go beside the text the music widget is replaced by its wide variant
 * (music_bar_content_wide), whose views have the same ids. A change of the settings rebuilds the
 * bar anyway. Main thread only.
 */
public final class WidgetBarLayout {

    private WidgetBarLayout() {
    }

    /**
     * Whether the user hid the element ("hide" check box of the order screen; a creator setting, so it counts only
     * in the user layout). The drawer's button stays VISIBLE at no width, since the auto-hide bar tells by it whether
     * the bar is shown, and the order of the bar ties the elements to it.
     */
    static boolean hidden(SharedPreferences prefs, BarOrder.Element element, boolean portrait) {
        return prefs != null && prefs.getBoolean(Keys.USER_LAYOUT, false)
                && CreatorPrefs.of(prefs).getBoolean(BarOrderLayout.hideKey(element, portrait),
                BarShares.hiddenByDefault(element, portrait));
    }

    // The orientation counts only for the date (off by default in portrait); the others' options are the same in both.

    static boolean drawerHidden(SharedPreferences prefs) {
        return hidden(prefs, BarOrder.Element.DRAWER, false);
    }

    static boolean musicHidden(SharedPreferences prefs) {
        return hidden(prefs, BarOrder.Element.MUSIC, false);
    }

    static boolean dateHidden(SharedPreferences prefs, boolean portrait) {
        return hidden(prefs, BarOrder.Element.DATE, portrait);
    }

    static boolean weatherHidden(SharedPreferences prefs) {
        return hidden(prefs, BarOrder.Element.WEATHER, false);
    }

    /**
     * The width the user gave an element in this orientation (BarWidthsView); where nothing usable is stored its
     * initial width (BarShares.initial: the usual one, the date's neighbours having its width in portrait while it is
     * off), and in the stock layout, where the creator's settings do not apply, its usual width.
     */
    public static float storedWidth(SharedPreferences prefs, BarOrder.Element element, boolean portrait) {
        float usual = BarShares.usual(element, portrait);
        if (prefs == null || !prefs.getBoolean(Keys.USER_LAYOUT, false)) {
            return usual;
        }
        float initial = BarShares.initial(element, portrait, dateHidden(prefs, portrait));
        try {
            float stored = prefs.getFloat(BarShares.widthKey(element, portrait), initial);
            return stored > 0f ? stored : initial;
        } catch (ClassCastException e) {
            return initial;
        }
    }

    /**
     * The elements' widths now: the user's, none for a hidden element, fitted to the bar (BarShares.fit: the last
     * elements of the order narrowed where together they are wider than the bar), and, with "Fit the apps to their
     * icons", the apps list as wide as its tiles and the room it gives up shared by the other visible elements (WidgetBarPlan).
     */
    static BarShares.Result barShares(SharedPreferences prefs, boolean portrait) {
        boolean[] hidden = hiddenElements(prefs, portrait);
        float[] stored = new float[hidden.length];
        for (BarOrder.Element e : BarOrder.Element.values()) {
            stored[e.ordinal()] = storedWidth(prefs, e, portrait);
        }
        float[] widths = BarShares.fit(BarOrderLayout.order(prefs, portrait), stored, hidden, portrait);
        int tile = fittedTilePx(prefs, portrait, hidden);
        if (tile > 0) {
            int apps = BarOrder.Element.APPS.ordinal();
            float fitted = WidgetBarPlan.fittedAppsShare(widths[apps], appIcons(prefs, portrait)[0], tile,
                    Launcher.screenWidth);
            WidgetBarPlan.giveUpAppsRoom(widths, hidden, fitted);
        }
        return BarShares.of(widths, hidden);
    }

    /** Which elements the bar does not show, by {@code Element.ordinal()} (see hidden). */
    private static boolean[] hiddenElements(SharedPreferences prefs, boolean portrait) {
        BarOrder.Element[] elements = BarOrder.Element.values();
        boolean[] hidden = new boolean[elements.length];
        for (BarOrder.Element e : elements) {
            hidden[e.ordinal()] = hidden(prefs, e, portrait);
        }
        return hidden;
    }

    /**
     * The width of a tile of the widget bar's apps list in px when "Fit the apps to their icons" fits it
     * (WidgetBarPlan.fittedTilePx), or 0 where it does not: the switch off, not the user layout, the list hidden, or no
     * other element shown to take the room it gives up. AppListAdapter makes its tiles this wide, and barShares makes the
     * list as wide as they are, from the same count of icons.
     */
    public static int fittedTilePx(SharedPreferences prefs, boolean portrait) {
        return prefs == null ? 0 : fittedTilePx(prefs, portrait, hiddenElements(prefs, portrait));
    }

    private static int fittedTilePx(SharedPreferences prefs, boolean portrait, boolean[] hidden) {
        if (!prefs.getBoolean(Keys.USER_LAYOUT, false) || !fitApps(prefs)
                || hidden[BarOrder.Element.APPS.ordinal()] || !WidgetBarPlan.fitHasTaker(hidden)) {
            return 0;
        }
        return WidgetBarPlan.fittedTilePx(BarCapacity.bottomIconSize(prefs, portrait, true),
                BarCapacity.bottomRecyclerWidth(prefs, portrait, true), appIcons(prefs, portrait)[0]);
    }

    /** The drawer button out of the way: no width, no tap (see hidden). */
    private static void hideDrawer(ConstraintLayout root, ConstraintSet set) {
        View drawer = root.findViewById(R.id.rl_allapps);
        if (drawer == null) {
            return;
        }
        // setOnClickListener() makes a view clickable, even with null: first, then not clickable
        drawer.setOnClickListener(null);
        drawer.setClickable(false);
        drawer.setFocusable(false);
        set.constrainPercentWidth(R.id.rl_allapps, 0f);
        set.constrainWidth(R.id.rl_allapps, 0);
    }

    /**
     * The bar's widgets out of sight while the first page's bar is collapsed (auto-hide): the music widget, the weather
     * and the date become INVISIBLE, keeping their places; one hidden in the settings (GONE) stays GONE. In both
     * orientations: the portrait bar has its date too since 9a102cb, and the date stayed over the collapsed bar there
     * (the owner on the A55, 2026-12-03).
     *
     * @return {music, weather, date}, each null where the page has none
     */
    static View[] hideWidgetsForCollapse(View page) {
        View[] widgets = {
                page.findViewById(R.id.rl_music_two),
                page.findViewById(R.id.bar_widget_weather),
                page.findViewById(R.id.bar_widget_date)};
        for (View widget : widgets) {
            if (widget != null && widget.getVisibility() == View.VISIBLE) {
                widget.setVisibility(View.INVISIBLE);
            }
        }
        return widgets;
    }

    /** "Hide the apps": the bar shows no apps list (only in the user layout). */
    static boolean appsHidden(SharedPreferences prefs) {
        return hidden(prefs, BarOrder.Element.APPS, false);
    }

    /**
     * What the bar's apps list is when it is shown: VISIBLE, or GONE while it is hidden. Every place that shows the
     * list again (its setup, the end of the auto-hide, the return to the home screen) asks this, so a hidden list
     * stays hidden.
     */
    static int appsListVisibility(SharedPreferences prefs) {
        return appsHidden(prefs) || !horizontalDisplayed(prefs) ? View.GONE : View.VISIBLE;
    }

    /**
     * "Display horizontal bar" (a creator setting, on by default): off, nothing of the bar is shown, its apps list
     * neither, which the bars' set-up and the home screen's recovery showed again (the owner on the A55, 2026-11-27).
     */
    static boolean horizontalDisplayed(SharedPreferences prefs) {
        return prefs == null || CreatorPrefs.of(prefs).getBoolean(Keys.DISPLAY_HORIZONTAL_BAR, true);
    }

    /** "Fit the apps to their icons" (only with the widget bar, where this class is used). */
    static boolean fitApps(SharedPreferences prefs) {
        return prefs.getBoolean(Keys.WIDGET_BAR_FIT_APPS, false);
    }

    /** The apps list's icons now: {shown, room}, as the launcher counts them (BarCapacity, BarIconCount). */
    static int[] appIcons(SharedPreferences prefs, boolean portrait) {
        int room = BarCapacity.bottomCapacity(prefs,
                portrait ? Configuration.ORIENTATION_PORTRAIT : Configuration.ORIENTATION_LANDSCAPE, true);
        int shown = BarIconCount.shown(BarCapacity.chosen(prefs, true, portrait), room);
        return new int[] {shown, room};
    }

    static boolean buttonsBeside(SharedPreferences prefs, boolean portrait) {
        return prefs.getBoolean(Keys.WIDGET_BAR_BUTTONS_BESIDE, false);
    }

    /** The title and artist as the user arranged them, in whichever layout the bar has. */
    static WidgetBarLines.Text lineText(SharedPreferences prefs) {
        return WidgetBarLines.parse(prefs.getString(Keys.WIDGET_BAR_LINE_MODE, null),
                prefs.getBoolean(Keys.WIDGET_BAR_ONE_LINE, false));
    }

    /**
     * Puts the two lines of the bar's music widget in the order the user chose (WidgetBarLines): the artist's
     * line above the title's, or back below it. The views themselves change places, so each text keeps its
     * own color and everything bound to it. In one line the second view is hidden and the order does not
     * show. Called after {@link #apply}, which may have replaced the music widget by its wide variant.
     */
    static void arrangeLines(View bar, SharedPreferences prefs) {
        if (bar == null) {
            return;
        }
        View title = bar.findViewById(R.id.tv_musicName_two);
        View artist = bar.findViewById(R.id.tv_artist_two);
        if (title == null || artist == null || title.getParent() != artist.getParent()
                || !(title.getParent() instanceof ViewGroup)) {
            return;
        }
        ViewGroup column = (ViewGroup) title.getParent();
        boolean artistAbove = lineText(prefs).artistAbove();
        boolean artistIsAbove = column.indexOfChild(artist) < column.indexOfChild(title);
        if (artistAbove == artistIsAbove) {
            return;
        }
        View upper = artistAbove ? artist : title;
        View lower = artistAbove ? title : artist;
        int at = column.indexOfChild(lower);
        column.removeView(upper);
        column.addView(upper, at);
    }

    static boolean buttonsInOneRow(SharedPreferences prefs, boolean portrait) {
        return WidgetBarLines.buttonsInOneRow(prefs.getBoolean(Keys.WIDGET_BAR_BUTTONS_ONE_LINE, false),
                buttonsBeside(prefs, portrait));
    }

    /**
     * The bar with the user's settings: the hidden elements out of the way, every other one at the width the user gave
     * it (and, in portrait, as high as its width at the usual share says), the music widget in its wide variant where
     * the buttons go beside the text.
     *
     * @return whether the bar was changed
     */
    static boolean apply(View bar, LayoutInflater inflater, SharedPreferences prefs, boolean portrait) {
        if (!(bar instanceof ConstraintLayout)) {
            return false;
        }
        ConstraintLayout root = (ConstraintLayout) bar;
        BarShares.Result r = barShares(prefs, portrait);
        View date = root.findViewById(R.id.bar_widget_date);
        View weather = root.findViewById(R.id.bar_widget_weather);
        View apps = root.findViewById(R.id.recycler_view);
        ViewGroup music = root.findViewById(R.id.rl_music_two);
        if (!r.shown(BarOrder.Element.DATE) && date != null) {
            date.setVisibility(View.GONE);
        }
        if (!r.shown(BarOrder.Element.WEATHER) && weather != null) {
            weather.setVisibility(View.GONE);
        } else if (weather instanceof BarWeatherLayout tile) {
            tile.arrange(prefs);
        }
        if (!r.shown(BarOrder.Element.APPS) && apps != null) {
            apps.setVisibility(View.GONE);
        }
        if (music != null) {
            if (!r.shown(BarOrder.Element.MUSIC)) {
                music.setVisibility(View.GONE);
            } else if (!BarMusicBox.replace(music, prefs)) {
                // With the buttons beside the text the wide variant of the music widget replaces the usual one
                if (buttonsBeside(prefs, portrait)) {
                    music.removeAllViews();
                    inflater.inflate(R.layout.music_bar_content_wide, music, true);
                }
                View cover = music.findViewById(R.id.iv_album_bg_two);
                if (prefs.getBoolean(Keys.WIDGET_BAR_NO_COVER, false) && cover != null) {
                    cover.setVisibility(View.GONE);
                }
            }
        }
        ConstraintSet set = new ConstraintSet();
        set.clone(root);
        if (r.shown(BarOrder.Element.DRAWER)) {
            set.constrainPercentWidth(R.id.rl_allapps, r.share(BarOrder.Element.DRAWER));
        } else {
            hideDrawer(root, set);
        }
        if (apps != null && r.shown(BarOrder.Element.APPS)) {
            set.constrainPercentWidth(R.id.recycler_view, r.share(BarOrder.Element.APPS));
        }
        if (music != null && r.shown(BarOrder.Element.MUSIC)) {
            set.constrainPercentWidth(R.id.rl_music_two, r.share(BarOrder.Element.MUSIC));
        }
        if (date != null && r.shown(BarOrder.Element.DATE)) {
            set.constrainPercentWidth(R.id.bar_widget_date, r.share(BarOrder.Element.DATE));
        }
        if (weather != null && r.shown(BarOrder.Element.WEATHER)) {
            set.constrainPercentWidth(R.id.bar_widget_weather, r.share(BarOrder.Element.WEATHER));
        }
        if (portrait) {
            // As high as at their usual width ("H,"), so the bar and the icons keep their height
            if (apps != null && r.shown(BarOrder.Element.APPS)) {
                set.setDimensionRatio(R.id.recycler_view, "H," + WidgetBarPlan.keptRatio(
                        WidgetBarPlan.APPS_RATIO_PORT, BarShares.usual(BarOrder.Element.APPS, true),
                        r.share(BarOrder.Element.APPS)));
            }
            if (weather != null && r.shown(BarOrder.Element.WEATHER)) {
                set.setDimensionRatio(R.id.bar_widget_weather, "H," + WidgetBarPlan.keptRatio(
                        WidgetBarPlan.WEATHER_RATIO_PORT, BarShares.usual(BarOrder.Element.WEATHER, true),
                        r.share(BarOrder.Element.WEATHER)));
            }
        }
        set.applyTo(root);
        return true;
    }
}
