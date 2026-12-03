package com.android.launcher66;

/**
 * The colour of the music widget's heart (the like button), on the home widget and on the widget bar.
 *
 * <p>The rule (the owner, 2026-12-03, replacing the one of 2026-11-27): "Widget text and button color" and "Horizontal
 * bar text and button color" colour the heart's outline as they colour the other buttons, liked or not; <b>the inside
 * of a liked track's heart stays its own red</b>. The heart not liked is an outline only and is tinted whole (the
 * view's tint, {@link #viewTint}); the liked one (music_favorite_p) is a layer-list of its red inside (heart_fill) and
 * the outline (heart_outline), and only the outline takes the colour ({@link #outlineTint}, ViewTint.tintBackgroundLayer).
 * Before, a liked heart kept the white outline whatever the colour chosen. Pure Java, so that it has a test.
 */
final class HeartTint {

    private HeartTint() {
    }

    /** The tint of the whole heart: none when liked (its inside keeps its red), the buttons' tint otherwise. */
    static int viewTint(boolean liked, int buttonsTint) {
        return liked ? ViewTint.NONE : buttonsTint;
    }

    /** The colour of a liked heart's outline layer: the buttons' tint; none when not liked (there is no layer then). */
    static int outlineTint(boolean liked, int buttonsTint) {
        return liked ? buttonsTint : ViewTint.NONE;
    }
}
