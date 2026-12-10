package com.android.launcher66;

/** Space around drawer icons, in physical pixels. Counts may change without reflowing the grid. */
final class DrawerBadgeRoom {
    final int firstRowTop;
    final int labelGap;
    final int rowGap;

    DrawerBadgeRoom(int iconHeight, boolean enabled, BadgeGeometry.Position position, float density,
                    int normalLabelGap, int normalRowGap) {
        boolean top = position == BadgeGeometry.Position.TOP_LEFT || position == BadgeGeometry.Position.TOP_RIGHT;
        // The outline is a centred 1 dp stroke. Round the outside edge and the clear space outwards.
        int reach = enabled && iconHeight > 0 ? (int) Math.ceil(
                BadgeGeometry.maxOutside(iconHeight, BadgeGeometry.MAX_OUTSIDE_SHARE) + density / 2f) : 0;
        int clearance = reach == 0 ? 0 : reach + (int) Math.ceil(2f * density);
        firstRowTop = top ? reach : 0;
        labelGap = top ? normalLabelGap : Math.max(normalLabelGap, clearance);
        rowGap = top ? Math.max(normalRowGap, clearance) : normalRowGap;
    }
}
