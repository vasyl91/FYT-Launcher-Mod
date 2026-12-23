package com.android.launcher66;

import java.util.List;

/**
 * "Corner radius" of "App widgets" (the owner, 2026-12-23): one radius for every widget of the home screen's grid, the
 * launcher's own date, music and radio among them. What is rounded, without Android; HomeWidgetCorners does it.
 *
 * <p>The rules:
 * <ul>
 *   <li>While the user has not chosen a radius, the widgets keep their own corners and nothing is done to them.</li>
 *   <li>The radius is the one seen on the screen, whatever scale the widget is drawn at ({@link #inside}).</li>
 *   <li>A widget is rounded at its card: the area its backgrounds and pictures fill. Only when all it draws lies in the
 *       card is the whole widget cut to it; otherwise what is beside the card would be cut off, and only the largest
 *       card is rounded, if it is at least half of what is drawn.</li>
 *   <li>A widget without a card, such as a clock with no background, has no corners. It is left as it is, for a cut
 *       would only take pieces of its text or icons.</li>
 * </ul>
 */
public final class WidgetCorners {

    /** The largest radius, in dp, as in the pop-up menu's editor. */
    public static final int MAX_DP = 32;
    /** Where the slider stands while no radius was chosen, in dp. */
    public static final int START_DP = 16;

    /** Edges this near to each other, in pixels, are the same edge. */
    static final int NEAR_PX = 3;
    /** The cards have to fill this share of the area they span, or they are single buttons and not one card. */
    private static final float CARD_FILLS = 0.6f;
    /** A rounded corner moved out of a cut by this share of the difference of the radii is not seen in it. */
    private static final float SPILL = 0.3f;

    private WidgetCorners() {
    }

    /** What a view draws. */
    enum Kind {
        /** A background or a picture with straight edges (WidgetPixels). */
        CARD,
        /** A picture whose pixels could not be read: a card only when it lies behind everything else. */
        PICTURE,
        /** Text, a round dial, an icon and everything else. */
        CONTENT
    }

    /** One thing the widget draws, in the widget's own pixels. */
    record Piece(int left, int top, int right, int bottom, Kind kind) {
        long area() {
            return (long) Math.max(0, right - left) * Math.max(0, bottom - top);
        }

        boolean contains(Piece other) {
            return left <= other.left + NEAR_PX && top <= other.top + NEAR_PX
                    && right >= other.right - NEAR_PX && bottom >= other.bottom - NEAR_PX;
        }

        /** The same rectangle, as far as an eye can tell. */
        boolean near(Piece other) {
            return contains(other) && other.contains(this);
        }

        private Piece with(Piece other) {
            return other == null ? this : new Piece(Math.min(left, other.left), Math.min(top, other.top),
                    Math.max(right, other.right), Math.max(bottom, other.bottom), kind);
        }
    }

    /** The area to round, and the piece it belongs to; {@link #WHOLE} where the whole widget is cut to it. */
    record Card(Piece area, int piece) {
    }

    static final int WHOLE = -1;

    /** The card of a widget that draws these pieces, in the order they are drawn; null where it has none. */
    static Card card(List<Piece> pieces) {
        Piece drawn = null;
        for (Piece piece : pieces) {
            if (piece.area() > 0) drawn = piece.with(drawn);
        }
        if (drawn == null) return null;
        Piece cards = null;
        long filled = 0;
        int largest = -1;
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            boolean card = piece.kind() == Kind.CARD || piece.kind() == Kind.PICTURE && piece.contains(drawn);
            if (!card || piece.area() == 0) continue;
            cards = piece.with(cards);
            filled += piece.area();
            if (largest < 0 || piece.area() > pieces.get(largest).area()) largest = i;
        }
        if (cards == null) return null;
        if (cards.contains(drawn) && filled >= CARD_FILLS * cards.area()) return new Card(cards, WHOLE);
        Piece one = pieces.get(largest);
        return one.area() * 2 >= drawn.area() ? new Card(one, largest) : null;
    }

    /** The radius to cut with inside a view that is drawn this much larger. */
    static float inside(int radiusPx, float scale) {
        return scale > 0f ? radiusPx / scale : radiusPx;
    }

    /**
     * How far a background with corners of its own has to go past the widget on every side, so that a smaller radius is
     * seen: a cut can only take away, never fill a corner.
     *
     * @param ownRadius the radius of the background's own corners, in pixels
     */
    static int spill(float ownRadius, int radiusPx) {
        return ownRadius <= radiusPx ? 0 : (int) Math.ceil(SPILL * (ownRadius - radiusPx));
    }
}
