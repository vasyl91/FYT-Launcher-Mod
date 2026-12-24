package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;

import java.util.HashMap;
import java.util.Map;

/**
 * "Folders" (the owner, 2026-12-23): the shape of a closed folder on the home screen, how the little icons lie in it
 * ({@link FolderPreviewLayout}) and the name under it.
 *
 * <p>The rules:
 * <ul>
 *   <li>Without a choice, and with "Stock layout" (creator settings, {@link CreatorPrefs}), a folder is what it always
 *       was: the picture of its layout, three icons one behind the other, and a name that follows "Label", "Icon text
 *       size" and "Icon text color" of the home screen's icons.</li>
 *   <li>A chosen shape has the colours of the usual picture, which is light on phones and dark on larger screens
 *       (folder_shape_body and the two rings, in values and values-sw600dp as the pictures are).</li>
 *   <li>Each part of the name ({@link #LABEL}, {@link #TEXT_SIZE}, {@link #TEXT_COLOR}) follows the icons until it is
 *       set for the folders; from then on it is the folders' own.</li>
 *   <li>The names of a page need the room of the larger of the two sizes, so that neither is cut and the pictures of the
 *       folders and the icons stay in line ({@link #nameRoomPx}).</li>
 *   <li>What is read here is the look of the folders of the home screen. Those of the drawer are chosen on a page of
 *       their own and read by {@link DrawerFolderLook}, which draws them with {@link #with}.</li>
 * </ul>
 */
public final class FolderLook {
    public static final String SHAPE = "folder_shape";
    public static final String LAYOUT = "folder_icon_layout";
    public static final String LABEL = "folder_label";
    /** The size of the name in pixels, a number as text like "workspace_textSize", and the chosen percentage. */
    public static final String TEXT_SIZE = "folder_textSize";
    public static final String TEXT_PERCENT = "folder_text_percent";
    public static final String TEXT_COLOR = "folder_text_color";
    public static final String DEFAULT_SHAPE = "Default";

    /** The body of a folder is this much smaller than its view on each side, as the picture of the usual shape is. */
    public static final float INSET = 0.07f;

    /** What a folder is without a choice. */
    static final FolderLook USUAL = new FolderLook(DEFAULT_SHAPE, FolderPreviewLayout.STACK);

    public final String shape;
    public final FolderPreviewLayout layout;

    private FolderLook(String shape, FolderPreviewLayout layout) {
        this.shape = shape;
        this.layout = layout;
    }

    public static FolderLook of(SharedPreferences prefs) {
        CreatorPrefs creator = CreatorPrefs.of(prefs);
        return new FolderLook(creator.getString(SHAPE, DEFAULT_SHAPE), FolderPreviewLayout.of(creator.getString(LAYOUT, null)));
    }

    /** A shape and a layout chosen somewhere else than for the home screen (DrawerFolderLook). */
    static FolderLook with(String shape, FolderPreviewLayout layout) {
        return new FolderLook(shape, layout);
    }

    /** Whether a key changes how a closed folder is built, so that the pages must be bound again. */
    public static boolean owns(String key) {
        return SHAPE.equals(key) || LAYOUT.equals(key) || LABEL.equals(key) || TEXT_SIZE.equals(key)
                || TEXT_PERCENT.equals(key) || TEXT_COLOR.equals(key);
    }

    public boolean shaped() {
        return !DEFAULT_SHAPE.equals(shape);
    }

    /** Whether the little icons are drawn as they always were. */
    public boolean usual() {
        return !shaped() && layout == FolderPreviewLayout.STACK;
    }

    /** The body of a closed folder in the chosen shape; only while {@link #shaped()}. */
    public Drawable body(Context context) {
        return body(context, context.getColor(R.color.folder_shape_body));
    }

    Drawable body(Context context, int color) {
        return new InsetDrawable(IconStyle.sample(context, shape, color), INSET);
    }

    /** The outline of each shape as a polygon in a square of the side 1; main thread only. */
    private static final Map<String, float[]> OUTLINES = new HashMap<>();

    private static float[] outline(String shape) {
        return OUTLINES.computeIfAbsent(shape, name -> {
            Path path = new Path();
            IconStyle.outline(path, name, 50, 50, 50);
            // Each point is {its share of the length, x, y}
            float[] points = path.approximate(0.5f);
            float[] polygon = new float[points.length / 3 * 2];
            for (int i = 0; i < points.length / 3; i++) {
                polygon[2 * i] = points[3 * i + 1] / 100;
                polygon[2 * i + 1] = points[3 * i + 2] / 100;
            }
            return polygon;
        });
    }

    private FolderPreviewLayout.Place[] mPlaces;

    /** Where the pictures of so many apps lie in the body, inside its shape. */
    public FolderPreviewLayout.Place[] places(int apps) {
        int icons = layout.shown(apps);
        if (mPlaces == null || mPlaces.length != icons) {
            FolderPreviewLayout.Place[] places = layout.places(icons);
            // The usual picture is a circle
            float[] outline = outline(shaped() ? shape : "Round");
            mPlaces = FolderPreviewLayout.scaled(places, FolderPreviewLayout.fit(places, outline));
        }
        return mPlaces;
    }

    // ---- the name

    public static boolean labelShown(SharedPreferences prefs) {
        return CreatorPrefs.of(prefs).getBoolean(LABEL, IconLabels.shown(prefs, false));
    }

    /** The size of the folders' names in pixels: their own, or that of the icons' names. */
    public static int textPx(SharedPreferences prefs) {
        String own = CreatorPrefs.of(prefs).getString(TEXT_SIZE, null);
        if (own != null) {
            try {
                return Integer.parseInt(own);
            } catch (NumberFormatException e) {
                android.util.Log.w("FolderLook", "The stored size of the folders' names is not a number: " + e);
            }
        }
        return BubbleTextView.labelTextPx(prefs);
    }

    public static int textColor(SharedPreferences prefs, Context context) {
        return hasTextColor(prefs) ? IconTextColor.resolve(CreatorPrefs.of(prefs), TEXT_COLOR, 0)
                : IconTextColor.workspace(prefs, context);
    }

    static boolean hasTextColor(SharedPreferences prefs) {
        return CreatorPrefs.of(prefs).contains(TEXT_COLOR);
    }

    /** The text size the names of a page need room for: the larger one of the icons' and the folders', 0 without any. */
    static int nameRoomPx(SharedPreferences prefs) {
        int icons = IconLabels.shown(prefs, false) ? BubbleTextView.labelTextPx(prefs) : 0;
        return Math.max(icons, labelShown(prefs) ? textPx(prefs) : 0);
    }

    /** Gives the name of a closed folder what is set for the folders; without that it keeps the look of the icons' names. */
    static void applyToName(BubbleTextView name, SharedPreferences prefs) {
        CreatorPrefs creator = CreatorPrefs.of(prefs);
        if (creator.contains(LABEL)) name.setLabelHidden(!labelShown(prefs));
        if (creator.contains(TEXT_SIZE)) name.setTextSize(0, textPx(prefs));
        if (creator.contains(TEXT_COLOR)) name.setTextColor(textColor(prefs, name.getContext()));
    }
}
