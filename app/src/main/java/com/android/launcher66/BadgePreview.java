package com.android.launcher66;

import android.content.Context;
import android.widget.ImageView;

/**
 * What the badge settings' preview needs of the launcher: its icon's size, from that of the icons of the home screen (the
 * grid's icon size in pixels, a plain size where the launcher has not made its grid yet), the margin round it, and the badge over the
 * preview icon, made with {@link BadgeStyle} like the real ones. Public, as the settings are another package.
 */
public final class BadgePreview {

    /** The number the preview shows. */
    static final int NUMBER = 4;

    private BadgePreview() {
    }

    /** The previews of "Notification badges" and "Icon position" are a fifth smaller than the icons (the owner, 2026-12-22). */
    private static final float SHARE = 0.8f;

    /** The size of the launcher's icon in the previews of the settings, in pixels. */
    public static int iconSizePx(Context context) {
        return Math.round(gridIconPx(context) * SHARE);
    }

    /** The size of an icon of the home screen, in pixels. */
    private static int gridIconPx(Context context) {
        LauncherAppState state = LauncherAppState.getInstanceNoCreate();
        try {
            if (state != null && state.getDynamicGrid() != null) {
                int px = (int) state.getDynamicGrid().getDeviceProfile().iconSizePx;
                if (px > 0) {
                    return px;
                }
            }
        } catch (RuntimeException e) {
            // no grid yet: the plain size below
        }
        return Math.round(56f * context.getResources().getDisplayMetrics().density);
    }

    /**
     * The room the preview leaves round its icon of this size, in pixels: the farthest a badge stands past the icon
     * (BadgeGeometry.maxOutside at the largest offset the slider gives) and 1 dp for its outline, so that the largest
     * badge is drawn whole at every offset (rounds 32 and 36) and the preview keeps its size while the slider moves.
     */
    public static int marginPx(Context context, int sizePx) {
        return (int) Math.ceil(BadgeGeometry.maxOutside(sizePx, BadgeGeometry.MAX_OUTSIDE_SHARE)
                + context.getResources().getDisplayMetrics().density);
    }

    /** The colour the badges have at a place now, chosen or not: of their number and outline, else of their inside. */
    public static int color(Context context, BadgePlace place, boolean number) {
        BadgeStyle style = BadgeStyle.load(context);
        return number ? style.number(place, iconText(context, place)) : style.fill(place);
    }

    private static int iconText(Context context, BadgePlace place) {
        return place != BadgePlace.DRAWER ? BadgeModel.iconTextColor(context)
                : IconTextColor.drawer(HomePrefs.of(context), android.graphics.Color.WHITE);
    }

    /**
     * Puts the badge of "4" over an icon image of the preview, in the colours the badges have at that place. The view
     * is the icon's size and {@code marginPx} more on each side, its padding: the badge may stand past the icon into it.
     */
    public static void show(ImageView icon, int sizePx, int marginPx, BadgePlace place) {
        Context context = icon.getContext();
        Object old = icon.getTag(R.id.badge_host);
        if (old instanceof BadgeDrawable) {
            icon.getOverlay().remove((BadgeDrawable) old);
        }
        BadgeDrawable drawable = new BadgeDrawable(context);
        drawable.setBounds(marginPx, marginPx, marginPx + sizePx, marginPx + sizePx);
        drawable.setRoom(0, 0, sizePx + 2 * marginPx, sizePx + 2 * marginPx);
        // sized by the picture as it is seen, as on the home screen
        drawable.setVisible(IconBounds.of(icon.getDrawable()));
        drawable.set(NUMBER, BadgeStyle.load(context), place, iconText(context, place));
        icon.getOverlay().add(drawable);
        icon.setTag(R.id.badge_host, drawable);
    }
}
