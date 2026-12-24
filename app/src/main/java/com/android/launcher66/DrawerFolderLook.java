package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.text.TextPaint;
import android.util.Log;
import android.util.TypedValue;

import com.android.launcher66.settings.Keys;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * "Folders" of the app drawer (the owner, 2026-12-24): the shape of a closed folder in the drawer, how the little icons
 * lie in it and the name under it, the twin of {@link FolderLook} with keys of its own.
 *
 * <p>The rules:
 * <ul>
 *   <li>Without a choice, and with "Stock layout" (creator settings, {@link CreatorPrefs}), a folder is what it always
 *       was in the drawer: a ring with four icons in a grid ({@link #USUAL_LAYOUT}) and a name that follows "Label", "Icon
 *       text size" and "Icon text color" of the drawer's icons.</li>
 *   <li>With one, the shapes and the layouts are those of the home screen's folders, drawn the same way.</li>
 *   <li>Each part of the name ({@link #LABEL}, {@link #TEXT_SIZE}, {@link #TEXT_COLOR}) follows the icons until it is
 *       set for the folders; from then on it is the folders' own. The size is a number as "all_apps_textSize" is.</li>
 *   <li>The look is put on by {@link DrawerFolderStyles} after the usual bind, never by the bind itself: the drawer's
 *       icons are bound while the launcher starts, and nothing there knows of these settings
 *       (claude/STARTUP_PROTECTION.md).</li>
 * </ul>
 */
public final class DrawerFolderLook {
    public static final String SHAPE = "drawer_folder_shape";
    public static final String LAYOUT = "drawer_folder_icon_layout";
    public static final String LABEL = "drawer_folder_label";
    public static final String TEXT_SIZE = "drawer_folder_textSize";
    public static final String TEXT_PERCENT = "drawer_folder_text_percent";
    public static final String TEXT_COLOR = "drawer_folder_text_color";

    /** What a folder of the drawer shows without a choice. */
    static final FolderPreviewLayout USUAL_LAYOUT = FolderPreviewLayout.GRID_4;

    /** Where {@link DrawerFolderItem#preview} draws its icons, as shares of the picture: no choice looks as it always did. */
    private static final FolderPreviewLayout.Place[] USUAL_PLACES = {usualPlace(0), usualPlace(1), usualPlace(2), usualPlace(3)};

    private DrawerFolderLook() {
    }

    private static FolderPreviewLayout.Place usualPlace(int index) {
        float half = 0.31f / 2;
        return new FolderPreviewLayout.Place(0.18f + 0.33f * (index % 2) + half, 0.18f + 0.33f * (index / 2) + half, 0.31f);
    }

    /** The chosen shape and layout. */
    public static FolderLook of(SharedPreferences prefs) {
        CreatorPrefs creator = CreatorPrefs.of(prefs);
        String layout = creator.getString(LAYOUT, null);
        return FolderLook.with(creator.getString(SHAPE, FolderLook.DEFAULT_SHAPE),
                layout == null ? USUAL_LAYOUT : FolderPreviewLayout.of(layout));
    }

    /** Whether a key is one of this look. */
    public static boolean owns(String key) {
        return SHAPE.equals(key) || LAYOUT.equals(key) || LABEL.equals(key) || TEXT_SIZE.equals(key)
                || TEXT_PERCENT.equals(key) || TEXT_COLOR.equals(key);
    }

    /** Whether anything of the look is stored, whatever "Stock layout" says now. */
    static boolean stored(Map<String, ?> all) {
        return all.containsKey(SHAPE) || all.containsKey(LAYOUT) || all.containsKey(LABEL) || all.containsKey(TEXT_SIZE)
                || all.containsKey(TEXT_COLOR);
    }

    /** Takes every key of the look back to its default. */
    public static void remove(SharedPreferences.Editor edit) {
        edit.remove(SHAPE).remove(LAYOUT).remove(LABEL).remove(TEXT_SIZE).remove(TEXT_PERCENT).remove(TEXT_COLOR);
    }

    // ---- the picture

    /** Whether the picture is the one a folder of the drawer always had. */
    public static boolean usual(FolderLook look) {
        return !look.shaped() && look.layout == USUAL_LAYOUT;
    }

    /** How much smaller than the picture the square with the icons is, on each side. */
    public static float inset(FolderLook look) {
        return usual(look) || look.usual() ? 0 : FolderLook.INSET;
    }

    /** Where the first {@code apps} icons lie in that square; main thread only (FolderLook). */
    public static FolderPreviewLayout.Place[] places(FolderLook look, int apps) {
        if (usual(look)) return Arrays.copyOf(USUAL_PLACES, USUAL_LAYOUT.shown(apps));
        // The stack in a ring is the home screen's usual folder, which has arithmetic of its own
        return look.usual() ? FolderPreviewLayout.usual(apps) : look.places(apps);
    }

    /** What the picture of a folder is made of, worked out on the main thread and drawn on any. */
    record Picture(FolderLook look, List<AppInfo> members, FolderPreviewLayout.Place[] places) {

        Drawable draw(Context context) {
            if (usual(look)) return DrawerFolderItem.preview(context, members);
            List<Drawable> layers = new ArrayList<>();
            layers.add(look.shaped() ? look.body(context) : context.getDrawable(R.drawable.portal_ring_inner_holo));
            // The first app lies in front, so it is drawn last
            for (int i = places.length - 1; i >= 0; i--) {
                AppInfo app = members.get(i);
                layers.add(ShortcutEditor.drawable(context, app, Utilities.createIconDrawable(app.iconBitmap)));
            }
            float inset = inset(look);
            Drawable icon = new LayerDrawable(layers.toArray(new Drawable[0])) {
                @Override protected void onBoundsChange(Rect bounds) {
                    super.onBoundsChange(bounds);
                    float edge = bounds.width() * inset, side = bounds.width() - 2 * edge;
                    for (int i = 0; i < getNumberOfLayers() - 1; i++) {
                        FolderPreviewLayout.Place place = places[places.length - 1 - i];
                        float x = bounds.left + edge + place.x() * side, y = bounds.top + edge + place.y() * side;
                        float half = place.size() * side / 2;
                        getDrawable(i + 1).setBounds(Math.round(x - half), Math.round(y - half),
                                Math.round(x + half), Math.round(y + half));
                    }
                }
            };
            Utilities.resizeIconDrawable(icon);
            return icon;
        }
    }

    static Picture picture(FolderLook look, DrawerFolderItem folder) {
        List<AppInfo> members = folder.pictured(look.layout.count);
        return new Picture(look, members, places(look, members.size()));
    }

    // ---- the name

    public static boolean labelShown(SharedPreferences prefs) {
        return CreatorPrefs.of(prefs).getBoolean(LABEL, IconLabels.shown(prefs, true));
    }

    /** The chosen number behind the size of the names, 0 while they have that of the drawer's icons. */
    public static int textNumber(SharedPreferences prefs) {
        return number(prefs, TEXT_SIZE, 0);
    }

    /** The number the names have now: the folders' own, or that of the names of the drawer's icons. */
    public static int textNumberShown(SharedPreferences prefs) {
        int own = textNumber(prefs);
        return own > 0 ? own : number(prefs, Keys.ALL_APPS_TEXT_SIZE, IconTextSize.DRAWER_BASE);
    }

    private static int number(SharedPreferences prefs, String key, int fallback) {
        String stored = CreatorPrefs.of(prefs).getString(key, null);
        if (stored == null) return fallback;
        try {
            return Math.max(0, Integer.parseInt(stored));
        } catch (NumberFormatException e) {
            Log.w("DrawerFolderLook", "The stored size of " + key + " is not a number: " + e);
            return fallback;
        }
    }

    /** The size of the names on the screen in px, whether they are shown or not; {@code res} are the app's own. */
    public static float textPx(SharedPreferences prefs, Resources res) {
        return px(res, textNumberShown(prefs) * ScreenScale.textFactor(res));
    }

    private static float px(Resources res, float sp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, res.getDisplayMetrics());
    }

    /** The size of the names in sp: the folders' own, or {@code icons}, that of the names of the drawer's icons. */
    static float textSp(SharedPreferences prefs, Resources res, float icons) {
        int own = textNumber(prefs);
        return own > 0 ? own * ScreenScale.textFactor(res) : icons;
    }

    public static int textColor(SharedPreferences prefs) {
        return CreatorPrefs.of(prefs).contains(TEXT_COLOR)
                ? IconTextColor.resolve(CreatorPrefs.of(prefs), TEXT_COLOR, 0xffffffff)
                : IconTextColor.drawer(prefs, 0xffffffff);
    }

    /**
     * How much more room than the names of the icons the folders' names need below the pictures, px: 0 where they are as
     * large or smaller. {@code gap} is the space between a picture and its name.
     */
    static int extraRoom(int iconName, int folderName, int gap) {
        int icons = iconName > 0 ? iconName + gap : 0;
        int folders = folderName > 0 ? folderName + gap : 0;
        return Math.max(0, folders - icons);
    }

    /** The height of a name in the drawer at this size, px. */
    static int nameHeight(Resources res, float sp) {
        TextPaint paint = new TextPaint();
        paint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.NORMAL));
        paint.setTextSize(px(res, sp));
        Paint.FontMetricsInt metrics = paint.getFontMetricsInt();
        return metrics.bottom - metrics.top;
    }

    /** Whether a key changes the room the names need or whether this look applies at all, without being part of it. */
    static boolean touchedBy(String key) {
        return Keys.USER_LAYOUT.equals(key) || Keys.ALL_APPS_TEXT_SIZE.equals(key) || Keys.ALL_APPS_TEXT_COLOR.equals(key)
                || IconLabels.DRAWER.equals(key);
    }
}
