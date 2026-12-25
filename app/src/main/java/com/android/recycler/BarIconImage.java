package com.android.recycler;

import android.content.ComponentName;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.widget.ImageView;
import com.android.launcher66.IconStyle;
import com.android.launcher66.IconTarget;
import com.android.launcher66.IconThemes;
import com.android.launcher66.LegacyIcons;
import com.android.launcher66.settings.Keys;

/**
 * Puts an app's icon into a row of the bars' lists. The icons are loaded off the main thread and the rows are
 * bound before they arrive. A themed row can already show its pack icon while the base bitmap loads.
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
        if (icon == null || icon.isRecycled()) {
            view.setImageDrawable(null);
        } else if (shape == null) {
            view.setImageBitmap(icon);
        } else {
            // Use the same draw path as pack icons so a cold fit can run off the UI thread.
            view.setImageDrawable(IconStyle.mask(new BitmapDrawable(view.getResources(), icon), shape));
        }
    }

    static void bind(ImageView view, Bitmap icon, SharedPreferences prefs, boolean horizontal, AppListBean app) {
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        boolean hasBase = icon != null && !icon.isRecycled();
        if (enabled(prefs, horizontal) && app.packageName != null && !app.packageName.isEmpty()
                && (hasBase || (app.className != null && !app.className.isEmpty()))
                && (!IconTarget.HOME.pack(prefs).isEmpty() || IconTarget.HOME.themed(prefs))) {
            ComponentName name = new ComponentName(app.packageName, app.className == null ? "" : app.className);
            // LauncherAppBars already loads the base. A transparent fallback avoids a second
            // request for it and uses the same pack cache entry as a fully bound home shortcut.
            Drawable base = hasBase ? new BitmapDrawable(view.getResources(), icon)
                    : new ColorDrawable(Color.TRANSPARENT);
            if (hasBase) base.setBounds(0, 0, icon.getWidth(), icon.getHeight());
            view.setImageDrawable(new BarDrawable(IconThemes.forView(view.getContext(), name, base, IconTarget.HOME)));
        } else {
            String shape = shapeOf(prefs, shape(prefs, horizontal), app.packageName, app.className);
            Drawable settings = shape == null || !hasBase ? null
                    : IconThemes.ownSettings(app.packageName, app.className, shape);
            if (settings != null) view.setImageDrawable(settings);
            else show(view, icon, shape);
        }
    }

    /**
     * The portrait side bar has 1:1.7 cells. ImageView must not fit a transparent placeholder, then
     * keep that matrix for a pack drawable or a fallback bitmap with different intrinsic dimensions.
     * Let it give us the whole cell and fit the icon to its shorter side on every layout.
     */
    private static final class BarDrawable extends DrawableWrapper {
        BarDrawable(Drawable icon) { super(icon); }
        @Override public int getIntrinsicWidth() { return -1; }
        @Override public int getIntrinsicHeight() { return -1; }

        @Override protected void onBoundsChange(Rect bounds) {
            int side = Math.min(bounds.width(), bounds.height());
            int x = bounds.left + (bounds.width() - side) / 2;
            int y = bounds.top + (bounds.height() - side) / 2;
            getDrawable().setBounds(x, y, x + side, y + side);
        }
    }

    private static boolean enabled(SharedPreferences prefs, boolean horizontal) {
        return prefs != null && prefs.getBoolean(
                horizontal ? Keys.ICON_SHAPE_HORIZONTAL_BAR : Keys.ICON_SHAPE_VERTICAL_BAR, false);
    }

    /** The shape for the icons of one bar: the chosen icon shape while the bar's switch is on, otherwise null. */
    static String shape(SharedPreferences prefs, boolean horizontal) {
        if (!enabled(prefs, horizontal)) return null;
        String shape = IconTarget.HOME.shape(prefs);
        return "Default".equals(shape) ? null : shape;
    }

    /** The shape of one app's icon on a bar whose shape is {@code barShape}: null for none. */
    static String shapeOf(SharedPreferences prefs, String barShape, String packageName, String className) {
        if (barShape == null) return null;
        ComponentName component = packageName == null || className == null ? null
                : new ComponentName(packageName, className);
        String shape = IconThemes.shape(prefs, IconThemes.cachedLegacy(component), IconTarget.HOME);
        return LegacyIcons.NONE.equals(shape) ? null : barShape;
    }

    /** What the bar's icons depend on beyond the icons themselves, for the adapters' data signatures. */
    static String signature(SharedPreferences prefs, boolean horizontal) {
        return enabled(prefs, horizontal) ? IconTarget.HOME.signature(prefs) : "";
    }
}
