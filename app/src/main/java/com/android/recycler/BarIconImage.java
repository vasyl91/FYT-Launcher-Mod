package com.android.recycler;

import android.content.ComponentName;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.widget.ImageView;
import com.android.launcher66.IconStyle;
import com.android.launcher66.IconThemes;
import com.android.launcher66.LegacyIcons;
import com.android.launcher66.settings.Keys;

/**
 * Puts an app's icon into a row of the bars' lists. The icons are loaded off the main thread and the rows are
 * bound before they arrive: such a row shows nothing until its icon is there (the list binds it again then).
 * ImageView.setImageBitmap(null) made a BitmapDrawable of no bitmap for that, which the system logs every time
 * ("BitmapDrawable created with null Bitmap", 14 times at the A55's start, 2026-11-19); no drawable shows the
 * same nothing.
 *
 * <p>With "Apply for horizontal bar" or "Apply for vertical bar" under Icon shape the bar's icons take the chosen
 * shape (IconStyle.reshape, kept for each picture, so a rebind costs nothing); a legacy icon only with "Reshape
 * legacy icons" on ({@link #shapeOf}, LegacyIcons). Each adapter adds {@link #signature} to its data signature, so a
 * change of the shape or of a switch binds the bar again.
 */
final class BarIconImage {

    private BarIconImage() {
    }

    static void show(ImageView view, Bitmap icon) {
        show(view, icon, null);
    }

    /** Shows {@code icon} in {@code shape}, or as it is when {@code shape} is null. */
    static void show(ImageView view, Bitmap icon, String shape) {
        if (icon == null) {
            view.setImageDrawable(null);
        } else {
            view.setImageBitmap(shape == null ? icon : IconStyle.reshape(icon, shape));
        }
    }

    /** The shape for the icons of one bar: the chosen icon shape while the bar's switch is on, otherwise null. */
    static String shape(SharedPreferences prefs, boolean horizontal) {
        if (prefs == null || !prefs.getBoolean(
                horizontal ? Keys.ICON_SHAPE_HORIZONTAL_BAR : Keys.ICON_SHAPE_VERTICAL_BAR, false)) {
            return null;
        }
        String shape = prefs.getString("icon_shape", "Default");
        return "Default".equals(shape) ? null : shape;
    }

    /** The shape of one app's icon on a bar whose shape is {@code barShape}: null for none. */
    static String shapeOf(SharedPreferences prefs, String barShape, String packageName, String className) {
        if (barShape == null) return null;
        ComponentName component = packageName == null || className == null ? null
                : new ComponentName(packageName, className);
        String shape = IconThemes.shape(prefs, IconThemes.cachedLegacy(component));
        return LegacyIcons.NONE.equals(shape) ? null : barShape;
    }

    /** What the bar's icons depend on beyond the icons themselves, for the adapters' data signatures. */
    static String signature(SharedPreferences prefs, boolean horizontal) {
        return shape(prefs, horizontal) + ":" + (prefs != null && prefs.getBoolean(Keys.ICON_RESHAPE_LEGACY,
                LegacyIcons.RESHAPE_BY_DEFAULT));
    }
}
