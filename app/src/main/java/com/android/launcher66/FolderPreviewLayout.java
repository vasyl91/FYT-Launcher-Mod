package com.android.launcher66;

/**
 * "Icon layout" of "Folders": how the little icons lie in the picture of a closed folder on the home screen (the owner,
 * 2026-12-23) and in the drawer, where {@link #GRID_4} is the usual one (DrawerFolderLook).
 *
 * <p>The rules:
 * <ul>
 *   <li>The places are shares of the folder's body, a square of the side 1: the middle of an icon and its side.
 *       Index 0 is the first app of the folder. The pictures are drawn from the last one to the first, so that the first
 *       lies in front.</li>
 *   <li>A folder with fewer apps than the layout shows keeps the places of the first ones in a grid. A ring is divided
 *       again, so that it has no gap, and what overlaps ({@link #STACK}, {@link #FAN}, {@link #LINE}) is moved to the
 *       middle.</li>
 *   <li>{@link #STACK} is the launcher's own look, and what is drawn without a choice. FolderIcon draws it with its old
 *       arithmetic while the folder has its usual shape too; here it is for the other shapes and the settings.</li>
 *   <li>No icon may cross the outline of the folder: {@link #fit} gives the share the whole group is made smaller
 *       by.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
public enum FolderPreviewLayout {
    // The order of the tiles in the settings: what a folder is without a choice comes first
    STACK("stack", 3), LINE("line", 3), GRID_4("grid_4", 4), GRID_9("grid_9", 9),
    FAN("fan", 3), RADIAL_5("radial_5", 5), RADIAL_9("radial_9", 9);

    /** An icon in the body of the folder: its middle and its side, as shares of the body's side. */
    public record Place(float x, float y, float size) {
        float left() {
            return x - size / 2;
        }

        float top() {
            return y - size / 2;
        }

        float right() {
            return x + size / 2;
        }

        float bottom() {
            return y + size / 2;
        }
    }

    /** The stored name; it stays when the constant is renamed. */
    public final String id;
    /** The most icons this layout shows. */
    public final int count;

    /** How near to the outline the icons may come, as a share of the shape. */
    private static final float INSIDE = 0.95f;
    private static final float SMALLEST = 0.4f;
    /** The points of an icon's outline that are looked at: a square with well rounded corners. */
    private static final int POINTS = 16;

    FolderPreviewLayout(String id, int count) {
        this.id = id;
        this.count = count;
    }

    /** The layout stored under this name, {@link #STACK} without one or with an unknown one. */
    public static FolderPreviewLayout of(String id) {
        for (FolderPreviewLayout layout : values()) if (layout.id.equals(id)) return layout;
        return STACK;
    }

    /** How many icons a folder with so many apps shows. */
    public int shown(int apps) {
        return Math.max(0, Math.min(count, apps));
    }

    /** Where the first {@code icons} apps lie, at most {@link #count}. */
    public Place[] places(int icons) {
        Place[] places = new Place[shown(icons)];
        for (int i = 0; i < places.length; i++) {
            places[i] = switch (this) {
                case GRID_4 -> cell(i, 2, 0.46f, 0.38f);
                case GRID_9 -> cell(i, 3, 0.295f, 0.25f);
                case RADIAL_5 -> ring(i, places.length, 0.27f, 0.30f);
                // The ninth is in the middle of the ring of eight
                case RADIAL_9 -> i == 8 ? new Place(0.5f, 0.5f, 0.225f)
                        : ring(i, Math.min(8, places.length), 0.31f, 0.225f);
                case STACK -> stacked(i);
                case FAN -> i == 0 ? new Place(0.5f, 0.5f, 0.54f) : new Place(i == 1 ? 0.71f : 0.29f, 0.5f, 0.44f);
                case LINE -> i == 0 ? new Place(0.5f, 0.66f, 0.56f)
                        : i == 1 ? new Place(0.5f, 0.455f, 0.47f) : new Place(0.5f, 0.27f, 0.42f);
            };
        }
        return this == STACK || this == FAN || this == LINE ? centred(places) : places;
    }

    private static Place cell(int index, int columns, float pitch, float size) {
        float first = 0.5f - pitch * (columns - 1) / 2;
        return new Place(first + index % columns * pitch, first + index / columns * pitch, size);
    }

    /** Clockwise from the top; a single icon is in the middle. */
    private static Place ring(int index, int icons, float radius, float size) {
        if (icons < 2) return new Place(0.5f, 0.5f, size);
        double angle = 2 * Math.PI * index / icons - Math.PI / 2;
        return new Place(0.5f + radius * (float) Math.cos(angle), 0.5f + radius * (float) Math.sin(angle), size);
    }

    /**
     * Where FolderIcon draws the icons of a folder without a choice, as shares of its view and not of the body: the same
     * places as its arithmetic gives, for the settings' preview.
     */
    public static Place[] usual(int icons) {
        Place[] places = new Place[STACK.shown(icons)];
        for (int i = 0; i < places.length; i++) places[i] = stacked(i);
        return places;
    }

    /** The first at the bottom left, each next one smaller, further up and to the right. */
    private static Place stacked(int index) {
        // FolderIcon: 0.9 of the room for an icon and its shift of 0.24
        float front = 0.9f / 1.24f, back = index / 2f;
        float size = front * (1 - 0.35f * back), away = front * 0.24f * back;
        return new Place(away + front - size / 2, 1 - away - front + size / 2, size);
    }

    private static Place[] centred(Place[] places) {
        float left = 1, top = 1, right = 0, bottom = 0;
        for (Place place : places) {
            left = Math.min(left, place.left());
            top = Math.min(top, place.top());
            right = Math.max(right, place.right());
            bottom = Math.max(bottom, place.bottom());
        }
        Place[] moved = new Place[places.length];
        for (int i = 0; i < places.length; i++) {
            moved[i] = new Place(places[i].x + 0.5f - (left + right) / 2, places[i].y + 0.5f - (top + bottom) / 2,
                    places[i].size);
        }
        return moved;
    }

    /** The places of a group made smaller towards the middle of the body. */
    static Place[] scaled(Place[] places, float share) {
        Place[] smaller = new Place[places.length];
        for (int i = 0; i < places.length; i++) {
            smaller[i] = new Place(0.5f + (places[i].x - 0.5f) * share, 0.5f + (places[i].y - 0.5f) * share,
                    places[i].size * share);
        }
        return smaller;
    }

    /**
     * The share, at most 1, by which the group must be made smaller to lie inside a shape.
     *
     * @param outline the shape as a polygon in the body, x and y in turn
     */
    static float fit(Place[] places, float[] outline) {
        if (outline.length < 6 || inside(places, outline, 1)) return 1;
        float fits = SMALLEST, crosses = 1;
        for (int step = 0; step < 8; step++) {
            float middle = (fits + crosses) / 2;
            if (inside(places, outline, middle)) fits = middle;
            else crosses = middle;
        }
        return fits;
    }

    private static boolean inside(Place[] places, float[] outline, float share) {
        for (Place place : scaled(places, share / INSIDE)) {
            for (int i = 0; i < POINTS; i++) {
                double angle = 2 * Math.PI * i / POINTS;
                if (!contains(outline, place.x + place.size / 2 * rounded(Math.cos(angle)),
                        place.y + place.size / 2 * rounded(Math.sin(angle)))) return false;
            }
        }
        return true;
    }

    /** A circle's coordinate turned into the one of a square with round corners. */
    private static float rounded(double value) {
        return (float) Math.copySign(Math.sqrt(Math.abs(value)), value);
    }

    private static boolean contains(float[] outline, float x, float y) {
        boolean in = false;
        for (int i = 0, last = outline.length - 2; i < outline.length; last = i, i += 2) {
            float xi = outline[i], yi = outline[i + 1], xl = outline[last], yl = outline[last + 1];
            if (yi > y != yl > y && x < (xl - xi) * (y - yi) / (yl - yi) + xi) in = !in;
        }
        return in;
    }
}
