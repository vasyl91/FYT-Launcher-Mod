package com.android.launcher66;

/**
 * The shape and the place of a notification badge on an icon.
 *
 * <p>The rules (the owner's, 2026-11-25 and 2026-11-27):
 * <ul>
 *   <li>The badge's height is a share of the icon's height as it is seen ({@link VisibleBounds}: not the picture's whole
 *       square), set with a slider from {@link #MIN_PERCENT} to {@link #MAX_PERCENT} per cent, {@link #DEFAULT_PERCENT} by
 *       default. The bars have other icon sizes than the home screen; the share is the same.</li>
 *   <li>The number's height is {@link #TEXT_SHARE} of the badge's.</li>
 *   <li>Its width is the height, or the width of its text and its padding when that is more, so that "99+" is not
 *       squeezed: a wider badge grows from its corner towards the icon's middle, and the number is in its middle.</li>
 *   <li>The corner radius follows its slider, 0 a square and 100 a circle (a radius of half the height).</li>
 *   <li>The badge lies on a corner of the seen icon and stands a share of its own height past both of the corner's
 *       edges, so that it sits on the icon's edge, not wholly within it: {@link #OUTSIDE_SHARE} by default (the owner,
 *       2026-11-28), set with a slider from {@link #MIN_OUTSIDE_SHARE} to {@link #MAX_OUTSIDE_SHARE} (956e5ae).</li>
 *   <li>The badge is drawn whole (round 32): what stands past the room its view can draw in would be cut off by the
 *       view's parent, so the badge moves inside that room as little as it takes ({@link #within}). Where the room
 *       reaches past the icon (a cell wider than its icon, a bar's tile with clipping off, the settings' preview with
 *       its margin of {@link #maxOutside}) it keeps its place past the edges.</li>
 *   <li>A view that gives its badge room above or beside the icon gives it {@link #maxOutside} at the share chosen
 *       now (the style's), not at the default one: else a share past the default is cut back to it by
 *       {@link #within} (round 36). The settings' preview gives the room of the largest share, so that every value of
 *       the slider is shown as it will be and the preview keeps its size.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
public final class BadgeGeometry {

    public static final int MIN_PERCENT = 20;
    public static final int MAX_PERCENT = 40;
    public static final int DEFAULT_PERCENT = 30;
    /** The number's text size, as a share of the badge's height. */
    static final float TEXT_SHARE = 0.80f;
    /** The room each side of the number, as a share of the badge's height. */
    static final float PADDING_SHARE = 0.2f;
    /** How far the badge stands past the icon's edges, as a share of its own height, in both directions. */
    public static final float OUTSIDE_SHARE = 0.25f;
    public static final float MIN_OUTSIDE_SHARE = 0.05f;
    public static final float MAX_OUTSIDE_SHARE = 0.5f;

    /** The slider's value held to its range. */
    public static int percent(int value) {
        return Math.max(MIN_PERCENT, Math.min(MAX_PERCENT, value));
    }

    enum Position {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT;

        static Position parse(String value) {
            if ("top_left".equals(value)) {
                return TOP_LEFT;
            }
            if ("bottom_left".equals(value)) {
                return BOTTOM_LEFT;
            }
            if ("bottom_right".equals(value)) {
                return BOTTOM_RIGHT;
            }
            return TOP_RIGHT;
        }
    }

    private BadgeGeometry() {
    }

    /** The badge's height for an icon seen this high, at a size of {@code percent} per cent (held to its range). */
    static float height(int percent, float iconHeightPx) {
        return Math.max(1f, percent(percent) / 100f * iconHeightPx);
    }

    /** The badge's width: its height, or its text and padding when they need more. */
    static float width(float heightPx, float textWidthPx, float paddingPx) {
        return Math.max(heightPx, textWidthPx + 2f * paddingPx);
    }

    /** The corner radius: 0 gives a square, 100 a circle (half the height). The slider is held to 0..100. */
    static float radius(int slider, float heightPx) {
        int s = Math.max(0, Math.min(100, slider));
        return heightPx / 2f * s / 100f;
    }

    /**
     * The badge's rectangle {left, top, right, bottom} on a corner of the icon's rectangle: its outer edges
     * {@link #OUTSIDE_SHARE} of its height past the corner's, so a wider badge reaches towards the icon's middle. A badge
     * wider or higher than the icon is cut to the icon's size first.
     */
    static float[] place(Position position, float iconLeft, float iconTop, float iconRight, float iconBottom,
                         float widthPx, float heightPx) {
        return place(position, iconLeft, iconTop, iconRight, iconBottom, widthPx, heightPx, OUTSIDE_SHARE);
    }

    static float[] place(Position position, float iconLeft, float iconTop, float iconRight, float iconBottom,
                         float widthPx, float heightPx, float outsideShare) {
        float w = Math.min(widthPx, Math.max(0f, iconRight - iconLeft));
        float h = Math.min(heightPx, Math.max(0f, iconBottom - iconTop));
        boolean left = position == Position.TOP_LEFT || position == Position.BOTTOM_LEFT;
        boolean top = position == Position.TOP_LEFT || position == Position.TOP_RIGHT;
        float out = h * outsideShare(outsideShare);
        float l = left ? iconLeft - out : iconRight - w + out;
        float t = top ? iconTop - out : iconBottom - h + out;
        return new float[] {l, t, l + w, t + h};
    }

    /** The share the owner chose, held to its range. */
    static float outsideShare(float value) {
        return Math.max(MIN_OUTSIDE_SHARE, Math.min(MAX_OUTSIDE_SHARE, value));
    }

    static float maxOutside(float iconHeightPx) {
        return maxOutside(iconHeightPx, OUTSIDE_SHARE);
    }

    static float maxOutside(float iconHeightPx, float outsideShare) {
        return height(MAX_PERCENT, iconHeightPx) * outsideShare(outsideShare);
    }

    /**
     * The badge's rectangle {left, top, right, bottom} moved, as little as it takes, into the room {@code [roomLeft,
     * roomRight] x [roomTop, roomBottom]} its view can draw in. A badge inside the room keeps its place; one wider or
     * higher than the room starts at the room's left or top edge.
     */
    static float[] within(float[] badge, float roomLeft, float roomTop, float roomRight, float roomBottom) {
        float dx = shift(badge[0], badge[2], roomLeft, roomRight);
        float dy = shift(badge[1], badge[3], roomTop, roomBottom);
        return new float[] {badge[0] + dx, badge[1] + dy, badge[2] + dx, badge[3] + dy};
    }

    private static float shift(float start, float end, float roomStart, float roomEnd) {
        if (start < roomStart || end - start > roomEnd - roomStart) {
            return roomStart - start;
        }
        if (end > roomEnd) {
            return roomEnd - end;
        }
        return 0f;
    }
}
