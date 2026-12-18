package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;


import com.android.launcher66.settings.Keys;

/**
 * How the notification badges look now: whether they are shown, the corner, the size, the radius, the colour of the
 * badge (the settings' accent while none was chosen) and whether it has an outline. Read from the preferences
 * ({@link BadgeModel} keeps one and makes it again when a setting changes). These are the launcher's own settings, not the
 * creator's, so "Stock layout" does not turn them off.
 *
 * <p>The badges of the bars' icons follow their two switches ("Show notification badges in horizontal / vertical
 * bar") and are shown only with the layout creator on (the owner's choice, 868a48b): {@link #inBar}. A bar's icon asks
 * here at every refresh, so a switch turned off takes the badges off icons already bound, and an icon bound again
 * for another app never keeps the badge of the one before (round 36).
 */
final class BadgeStyle {

    static final int DEFAULT_CORNER = 50;

    final boolean enabled;
    final BadgeGeometry.Position position;
    /** The badge's height as a share of the seen icon's, per cent (BadgeGeometry). */
    final int sizePercent;
    final int corner;
    final int color;
    final int accentText;
    final boolean outline;
    final float outsideShare;
    /** Whether the icons of the horizontal bar show their badges ({@link #inBar}). */
    final boolean horizontalBar;
    /** Whether the icons of the vertical bar show their badges ({@link #inBar}). */
    final boolean verticalBar;

    BadgeStyle(boolean enabled, BadgeGeometry.Position position, int sizePercent, int corner, int color,
               boolean outline) {
        this(enabled, position, sizePercent, corner, color, outline, BadgeGeometry.OUTSIDE_SHARE);
    }

    BadgeStyle(boolean enabled, BadgeGeometry.Position position, int sizePercent, int corner, int color,
               boolean outline, float outsideShare) {
        this(enabled, position, sizePercent, corner, color, outline, outsideShare, false, false);
    }

    BadgeStyle(boolean enabled, BadgeGeometry.Position position, int sizePercent, int corner, int color,
               boolean outline, float outsideShare, boolean horizontalBar, boolean verticalBar) {
        this(enabled, position, sizePercent, corner, color, outline, outsideShare, horizontalBar, verticalBar, 0);
    }

    private BadgeStyle(boolean enabled, BadgeGeometry.Position position, int sizePercent, int corner, int color,
                       boolean outline, float outsideShare, boolean horizontalBar, boolean verticalBar, int accentText) {
        this.accentText = accentText;
        this.enabled = enabled;
        this.position = position;
        this.sizePercent = BadgeGeometry.percent(sizePercent);
        this.corner = Math.max(0, Math.min(100, corner));
        this.color = color;
        this.outline = outline;
        this.outsideShare = BadgeGeometry.outsideShare(outsideShare);
        this.horizontalBar = horizontalBar;
        this.verticalBar = verticalBar;
    }

    /** Whether the icons of a bar (the horizontal one, else the vertical one) show their badges. */
    boolean inBar(boolean horizontal) {
        return horizontal ? horizontalBar : verticalBar;
    }

    /**
     * Whether the badges are shown at all: their switch, and only with the layout creator on (the owner, 2026-12-14:
     * "Stock layout" gets the basic look only, and the row "Notification badges" is hidden with it). The switch is on
     * by default, so the stock layout's defaults (CreatorKeys) cannot turn the badges off: this rule does.
     */
    static boolean enabled(boolean switchOn, boolean userLayout) {
        return switchOn && userLayout;
    }

    /** {@link #enabled(boolean, boolean)} from the preferences. */
    static boolean enabled(SharedPreferences prefs) {
        return enabled(prefs.getBoolean(Keys.BADGES_ENABLED, true), prefs.getBoolean(Keys.USER_LAYOUT, false));
    }

    /** The rule of the bars' switches: a switch counts only with the layout creator on. */
    static boolean barShows(boolean switchOn, boolean userLayout) {
        return switchOn && userLayout;
    }

    static BadgeStyle load(Context context) {
        SharedPreferences prefs = HomePrefs.of(context);
        boolean userLayout = prefs.getBoolean(Keys.USER_LAYOUT, false);
        int color = prefs.contains(Keys.BADGES_COLOR) ? (0xff000000 | prefs.getInt(Keys.BADGES_COLOR, 0))
                : ThemeAccent.color(context);
        return new BadgeStyle(enabled(prefs),
                BadgeGeometry.Position.parse(prefs.getString(Keys.BADGES_POSITION, "top_right")),
                prefs.getInt(Keys.BADGES_SIZE_PERCENT, BadgeGeometry.DEFAULT_PERCENT),
                prefs.getInt(Keys.BADGES_CORNER, DEFAULT_CORNER), color, prefs.getBoolean(Keys.BADGES_OUTLINE, false),
                prefs.getFloat(Keys.BADGES_OFFSET, BadgeGeometry.OUTSIDE_SHARE),
                barShows(prefs.getBoolean(Keys.DISPLAY_BADGES_HORIZONTAL, false), userLayout),
                barShows(prefs.getBoolean(Keys.DISPLAY_BADGES_VERTICAL, false), userLayout),
                prefs.contains(Keys.BADGES_COLOR) ? 0 : ThemeAccent.onColor(color));
    }

    /** Whether a key is one of the badge settings. */
    static boolean isBadgeSetting(String key) {
        return Keys.BADGES_ENABLED.equals(key) || Keys.BADGES_POSITION.equals(key) || Keys.BADGES_SIZE_PERCENT.equals(key)
                || Keys.BADGES_CORNER.equals(key) || Keys.BADGES_OFFSET.equals(key) || Keys.BADGES_COLOR.equals(key)
                || Keys.BADGES_OUTLINE.equals(key) || ThemeAccent.KEY.equals(key) || Keys.USER_LAYOUT.equals(key)
                || Keys.DISPLAY_BADGES_HORIZONTAL.equals(key) || Keys.DISPLAY_BADGES_VERTICAL.equals(key);
    }
}
