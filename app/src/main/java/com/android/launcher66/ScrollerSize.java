package com.android.launcher66;

/**
 * How large the letter scroller of the app drawer and of the list of widgets is drawn (LetterScroller): its handle, its
 * track, the strip it is touched in and its bubble.
 *
 * <p>The rule (the owner on the 7862, 2026-11-27: the scroller was too thin there): its sizes are given in dp, and each dp
 * is at least the same share of the screen's shorter side as on the A55 ({@link #REFERENCE_SHORT_SIDE_DP}), where the
 * owner finds it right. A screen with few pixels per dp for its size (the 7862: 1.5 for 800 dp) gets the scroller as thick
 * against the screen as the A55 has it; a larger one never gets it thinner than its dp.
 *
 * <p>The scroller's own dp ({@link #TRACK_INSET} … {@link #TOUCH_STRIP}) are here, so that what a list keeps free of it
 * comes from the sizes it is drawn with. The rule (the owner, 2026-12-03, on the A55 and the 7862: the scroller lay on the
 * names of the icons): a list under the scroller keeps {@link #BAND} free on its right, the handle's reach from the edge
 * and a gap, and the same on its left, so that its grid stays in the middle ({@link #sidePadding}). Pure Java, so that it
 * has a test.
 */
public final class ScrollerSize {

    /** The A55's shorter side in dp (1080 px at 2.8125 px per dp). */
    static final float REFERENCE_SHORT_SIDE_DP = 384f;

    /** The track's right side, from the right edge. */
    static final float TRACK_INSET = 6f;
    /** The track's width. */
    static final float TRACK = 2f;
    /** The handle's width; it stands half a track out to the right of the track's line. */
    static final float HANDLE_WIDTH = 6f;
    /** The handle's height. */
    static final float HANDLE_HEIGHT = 36f;
    /** The strip at the right edge that takes touches. */
    static final float TOUCH_STRIP = 32f;
    /** The gap between the handle and what the list shows. */
    static final float GAP = 4f;
    /** What a list keeps free on its right: the handle's left side from the edge (6 + 6 - 1 = 11) and the gap. */
    static final float BAND = TRACK_INSET + HANDLE_WIDTH - TRACK / 2f + GAP;

    private ScrollerSize() {
    }

    /** Minimum inset on both sides of the drawer. */
    public static int drawerBand(int width, int height, float density) {
        return bandPx(unit(Math.min(width, height), density));
    }

    static int bandPx(float unit) {
        return Math.round(BAND * unit);
    }

    /**
     * The padding of each side of a list under the scroller: the larger of its own two sides and the band, on both sides,
     * so that the names of its last column stay clear of the handle and its grid in the middle.
     */
    static int sidePadding(int left, int right, int bandPx) {
        return Math.max(Math.max(left, right), Math.max(0, bandPx));
    }

    /** The pixels a dp of the scroller is drawn with on a screen of this shorter side and density. */
    static float unit(int shortSidePx, float density) {
        float d = density > 0f ? density : 1f;
        if (shortSidePx <= 0) {
            return d;
        }
        return Math.max(d, shortSidePx / REFERENCE_SHORT_SIDE_DP);
    }
}
