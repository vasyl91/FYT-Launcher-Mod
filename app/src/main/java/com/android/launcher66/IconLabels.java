package com.android.launcher66;

import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
import android.widget.TextView;

/**
 * "Label": whether the names are shown under the icons, for the home screen and for the app drawer separately (the
 * owner, 2026-12-22).
 *
 * <p>The rules:
 * <ul>
 *   <li>On by default, and with "Stock layout" (a creator setting, {@link CreatorPrefs}). On, nothing of an icon is
 *       measured or drawn differently from before.</li>
 *   <li>Off, the name takes no room either: an icon on the home screen can use the height of its cell, a row of the
 *       drawer is as high as its icon, and an open folder's cells end under the icons.</li>
 *   <li>The items of a folder follow the place the folder is in, as their text size does.</li>
 *   <li>A screen reader still says the name: it is the icon's content description then.</li>
 * </ul>
 */
public final class IconLabels {

    public static final String HOME = "home_icon_label";
    public static final String DRAWER = "drawer_icon_label";

    private IconLabels() {
    }

    public static boolean shown(SharedPreferences prefs, boolean drawer) {
        return CreatorPrefs.of(prefs).getBoolean(drawer ? DRAWER : HOME, true);
    }

    /** Whether the name of this icon, of the home screen or of the drawer, is hidden by the setting. */
    static boolean hiddenOn(TextView icon) {
        if (icon instanceof BubbleTextView) return ((BubbleTextView) icon).labelHidden();
        return icon instanceof PagedViewIcon && ((PagedViewIcon) icon).labelHidden();
    }

    /** The bottom of the picture of an icon without its name, in the icon's own pixels. */
    static int pictureBottom(TextView icon) {
        Drawable picture = icon.getCompoundDrawables()[1];
        return icon.getPaddingTop() + (picture == null ? 0 : picture.getBounds().height());
    }
}
