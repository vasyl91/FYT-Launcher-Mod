package com.android.launcher66;

/**
 * Which icons take the chosen icon shape (the owner, 2026-12-14).
 *
 * <p>An adaptive icon (an AdaptiveIconDrawable, Android 8 and newer) is made to be cut by any outline, so it always
 * takes the shape. A legacy icon is a finished picture: a logo on a transparent ground, or a logo on a background of
 * the app's own outline. It takes the shape only with "Reshape legacy icons" on: then IconShapeFit fills the shape with
 * the picture's own background, or puts the logo on a background in a colour that matches it. With the switch off it
 * is drawn as it is. The switch is on by default, so that a chosen shape reaches every icon, the pictures of "Edit
 * shortcut" included, as the owner asked ("the icon shape is not applied after they are changed").
 *
 * <p>Which icons are legacy: an icon the launcher drew from an adaptive one is not (IconCache keeps that, its icons
 * being pictures); a picture saved by "Edit shortcut" is, unless it was made from an adaptive icon ({@link
 * #savedName}); every other picture is. Plain Java, so the rule has a test.
 */
public final class LegacyIcons {

    /** What the shape is called when no shape is put on the icon (IconStyle keeps the icon as it is). */
    public static final String NONE = "Default";
    /** "Reshape legacy icons" is on until the user turns it off. */
    public static final boolean RESHAPE_BY_DEFAULT = true;

    /** The beginning of the file name of a picture of "Edit shortcut" that was made from an adaptive icon. */
    static final String ADAPTIVE_PICTURE = "icon-adaptive-";
    private static final String PICTURE = "icon-";

    private LegacyIcons() {
    }

    /** The shape an icon takes: {@code chosen}, or {@link #NONE} for a legacy icon while reshaping them is off. */
    public static String shape(String chosen, boolean legacy, boolean reshapeLegacy) {
        if (chosen == null || (legacy && !reshapeLegacy)) return NONE;
        return chosen;
    }

    /** The file name for a new picture of "Edit shortcut"; {@code id} makes it unique. */
    static String savedName(String id, boolean fromAdaptive) {
        return (fromAdaptive ? ADAPTIVE_PICTURE : PICTURE) + id + ".png";
    }

    /** Whether a picture saved by "Edit shortcut" (its mode, the file name) counts as a legacy icon. */
    static boolean savedLegacy(String name) {
        return name == null || !name.startsWith(ADAPTIVE_PICTURE);
    }
}
