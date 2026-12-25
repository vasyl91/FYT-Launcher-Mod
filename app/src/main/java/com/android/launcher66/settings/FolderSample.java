package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.NinePatchDrawable;
import android.text.TextPaint;
import android.text.TextUtils;

import com.android.launcher66.BarBackground;
import com.android.launcher66.DrawerFolderLook;
import com.android.launcher66.FolderLook;
import com.android.launcher66.FolderPreviewLayout;
import com.android.launcher66.GridMargins;
import com.android.launcher66.R;

import java.util.List;

/**
 * The picture at the top of "Folders": a closed folder in the chosen shape, icon layout and label and, beside it, an
 * open one on the chosen background, with its icons as far apart as on the home screen while "Follow home screen grid"
 * is on. {@link GridSampleView} loads the icons and draws the wallpaper behind it. The page "Folders" of the drawer has
 * the same picture of its own folders.
 *
 * <p>The icons of the open folder have the same size either way, so that only the space between them changes with the
 * switch, as it does in a folder.
 */
final class FolderSample {
    /** The most icons the closed folder shows. */
    static final int ICONS = 9;
    private static final int COLUMNS = 3, ROWS = 2;

    private final Context context;
    private final SharedPreferences prefs;
    private final boolean drawer;
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private Drawable background, body;
    private String bodyOf;
    private GridPreviewGeometry grid;

    /** @param drawer the folders of the drawer, and not of the home screen */
    FolderSample(Context context, SharedPreferences prefs, boolean drawer) {
        this.context = context;
        this.drawer = drawer;
        this.prefs = prefs;
        text.setTypeface(Typeface.create("sans-serif-condensed", Typeface.NORMAL));
        text.setTextAlign(Paint.Align.CENTER);
        refresh();
    }

    /** After a change of a setting or a turn of the screen: the background and the home screen's cells are read again. */
    void refresh() {
        background = drawer ? BarBackground.drawerFolders(context, prefs) : BarBackground.folders(context, prefs);
        Point screen = HomeWallpaperSource.screenSize(context);
        grid = new GridPreviewGeometry(context, prefs, screen, drawer,
                GridMargins.sides(prefs, drawer ? GridMargins.DRAWER : GridMargins.HOME, null, 0),
                prefs.getInt(drawer ? "drawer_icon_scale" : "home_icon_scale", 100));
    }

    void draw(Canvas canvas, int width, int height, List<Drawable> icons, List<String> names) {
        if (icons.isEmpty()) return;
        boolean rtl = context.getResources().getConfiguration().getLayoutDirection() == android.view.View.LAYOUT_DIRECTION_RTL;
        float closed = width * 0.36f;
        closed(canvas, rtl ? width - closed : 0, closed, height, icons);
        open(canvas, rtl ? 0 : closed, width - closed, height, icons, names);
    }

    private void closed(Canvas canvas, float left, float width, int height, List<Drawable> icons) {
        float density = context.getResources().getDisplayMetrics().density;
        float label = !(drawer ? DrawerFolderLook.labelShown(prefs) : FolderLook.labelShown(prefs)) ? 0
                : drawer ? DrawerFolderLook.textPx(prefs, context.getApplicationContext().getResources())
                : FolderLook.textPx(prefs);
        float side = Math.min(Math.min(width * 0.86f, 100 * density), Math.max(1, height - 2 * label));
        float x = left + (width - side) / 2, y = (height - label - side) / 2;
        closed(canvas, context, drawer ? DrawerFolderLook.of(prefs) : FolderLook.of(prefs), x, y, side, icons);
        if (label <= 0) return;
        text.setTextSize(label);
        text.setColor(drawer ? DrawerFolderLook.textColor(prefs) : FolderLook.textColor(prefs, context));
        text.setShadowLayer(4, 0, 2, 0xdd000000);
        String name = TextUtils.ellipsize(context.getString(R.string.home_folders), text, width, TextUtils.TruncateAt.END).toString();
        canvas.drawText(name, left + width / 2, y + side - text.ascent(), text);
        text.clearShadowLayer();
    }

    private void closed(Canvas canvas, Context context, FolderLook look, float x, float y, float side, List<Drawable> icons) {
        if (!look.shape.equals(bodyOf)) {
            bodyOf = look.shape;
            // As the launcher draws it. The settings have a density of their own (ScreenScale), with which a phone counts as
            // a screen of 600 dp and gets the dark ring and the dark body of the tablets
            Context launcher = context.getApplicationContext();
            body = look.shaped() ? look.body(launcher) : launcher.getDrawable(R.drawable.portal_ring_inner_holo);
        }
        body.setBounds(Math.round(x), Math.round(y), Math.round(x + side), Math.round(y + side));
        body.draw(canvas);
        if (drawer) {
            float edge = side * DrawerFolderLook.inset(look);
            icons(canvas, DrawerFolderLook.places(look, ICONS), x + edge, y + edge, side - 2 * edge, icons);
        } else if (look.usual()) {
            icons(canvas, FolderPreviewLayout.usual(ICONS), x, y, side, icons);
        } else {
            float edge = side * FolderLook.INSET;
            icons(canvas, look.places(ICONS), x + edge, y + edge, side - 2 * edge, icons);
        }
    }

    /** The icons at their places in a square, the first one in front. */
    static void icons(Canvas canvas, FolderPreviewLayout.Place[] places, float left, float top, float side,
                      List<Drawable> icons) {
        for (int i = places.length - 1; i >= 0; i--) {
            float half = places[i].size() * side / 2;
            float x = left + places[i].x() * side, y = top + places[i].y() * side;
            icon(canvas, icons.get(i % icons.size()), x, y, half);
        }
    }

    private static void icon(Canvas canvas, Drawable icon, float x, float y, float half) {
        icon.setBounds(Math.round(x - half), Math.round(y - half), Math.round(x + half), Math.round(y + half));
        icon.draw(canvas);
    }

    private void open(Canvas canvas, float left, float width, int height, List<Drawable> icons, List<String> names) {
        float density = context.getResources().getDisplayMetrics().density;
        boolean follow = prefs.getBoolean(drawer ? Keys.DRAWER_FOLDER_GRID : Keys.FOLDER_FOLLOW_GRID, false);
        // Shares of an icon's side: a cell of the home screen (or of the drawer), and one of the folder's own grid, where a gap of 12 dp is
        // round an icon and its name (Folder.applyGridSpacing)
        float gap = 12 * context.getApplicationContext().getResources().getDisplayMetrics().density / grid.iconSize;
        float name = 1.35f * grid.label / grid.iconSize;
        float homeX = Math.min(2.4f, Math.max(1, grid.cellWidth / grid.iconSize));
        float homeY = Math.min(2.6f, Math.max(1 + name, grid.cellHeight / grid.iconSize));
        float ownX = 1 + gap, ownY = 1 + Math.max(gap, name + gap / 2), frame = 0.45f;
        float room = 24 * density;
        float side = Math.min((width - room) / (COLUMNS * Math.max(homeX, ownX) + frame),
                (height - room) / (ROWS * Math.max(homeY, ownY) + frame));
        side = Math.min(side, 48 * density);
        float cellX = side * (follow ? homeX : ownX), cellY = side * (follow ? homeY : ownY);
        float panelWidth = COLUMNS * cellX + side * frame, panelHeight = ROWS * cellY + side * frame;
        RectF panel = new RectF(0, 0, panelWidth, panelHeight);
        panel.offset(left + (width - panelWidth) / 2, (height - panelHeight) / 2);
        if (background != null) {
            // The usual picture has a clear frame round its panel, as Folder.applyGridSpacing says; the others have none
            float clear = background instanceof NinePatchDrawable ? density : 0;
            background.setBounds(Math.round(panel.left - 8 * clear), Math.round(panel.top - 6 * clear),
                    Math.round(panel.right + 8 * clear), Math.round(panel.bottom + 10 * clear));
            background.draw(canvas);
        }
        boolean named = grid.label > 0;
        if (named) {
            text.setTextSize(Math.max(6 * density, grid.label * side / grid.iconSize));
            if (follow) text.setShadowLayer(4, 0, 2, 0xdd000000);
            boolean own = drawer ? BarBackground.drawerFoldersOwn(prefs) : BarBackground.foldersOwn(prefs);
            text.setColor(follow || own
                    ? prefs.getInt(drawer ? Keys.ALL_APPS_TEXT_COLOR : Keys.WORKSPACE_TEXT_COLOR, Color.WHITE)
                    : context.getColor(R.color.folder_items_text_color));
        }
        float line = named ? text.descent() - text.ascent() : 0;
        for (int i = 0; i < COLUMNS * ROWS; i++) {
            float x = panel.left + side * frame / 2 + (i % COLUMNS + 0.5f) * cellX;
            float y = panel.top + side * frame / 2 + (i / COLUMNS + 0.5f) * cellY;
            icon(canvas, icons.get(i % icons.size()), x, y - line / 2, side / 2);
            if (!named || names.isEmpty()) continue;
            String title = TextUtils.ellipsize(names.get(i % names.size()), text, cellX, TextUtils.TruncateAt.END).toString();
            canvas.drawText(title, x, y - line / 2 + side / 2 - text.ascent(), text);
        }
        text.clearShadowLayer();
    }
}
