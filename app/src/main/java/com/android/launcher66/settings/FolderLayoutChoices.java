package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.DrawerFolderLook;
import com.android.launcher66.FolderLook;
import com.android.launcher66.FolderPreviewLayout;
import com.android.launcher66.R;
import com.android.launcher66.ThemeAccent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * "Icon layout" of "Folders" (the owner's picture, 2026-12-23): a tile for each {@link FolderPreviewLayout} with real
 * icons in it, in their order there: four in the first row and three in the middle of the second, or all in one row in
 * landscape. The usual one comes first (the owner asked for another order than the picture's). The chosen one has a
 * frame, its name in the accent and its icons in colour; the others are grey. The drawer's page has the same tiles in the
 * same order for its own folders (DrawerFolderLook).
 */
final class FolderLayoutChoices extends Preference {
    private final SharedPreferences prefs;
    private final boolean drawer;
    private List<Drawable> icons = new ArrayList<>();

    FolderLayoutChoices(Context context, SharedPreferences prefs, boolean drawer) {
        super(context);
        this.prefs = prefs;
        this.drawer = drawer;
        setKey(drawer ? DrawerFolderLook.LAYOUT : FolderLook.LAYOUT);
        setSelectable(false);
        setLayoutResource(R.layout.shape_choices);
    }

    /** The icons of the preview above, once they are loaded. */
    void icons(List<Drawable> loaded) {
        icons = loaded;
        notifyChanged();
    }

    void refresh() {
        notifyChanged();
    }

    @Override public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        LinearLayout list = (LinearLayout) holder.itemView;
        list.removeAllViews();
        FolderPreviewLayout[] all = FolderPreviewLayout.values();
        boolean landscape = getContext().getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int columns = landscape ? all.length : 4;
        for (int first = 0; first < all.length; first += columns) {
            LinearLayout row = new LinearLayout(list.getContext());
            row.setGravity(Gravity.CENTER_HORIZONTAL);
            list.addView(row, -1, -2);
            int count = Math.min(columns, all.length - first);
            row.setWeightSum(columns);
            float space = (columns - count) / 2f;
            if (space > 0) row.addView(new Space(list.getContext()), new LinearLayout.LayoutParams(0, 1, space));
            for (FolderPreviewLayout layout : Arrays.asList(all).subList(first, first + count)) {
                row.addView(tile(list.getContext(), layout), new LinearLayout.LayoutParams(0, -2, 1));
            }
            if (space > 0) row.addView(new Space(list.getContext()), new LinearLayout.LayoutParams(0, 1, space));
        }
    }

    private View tile(Context context, FolderPreviewLayout layout) {
        float density = context.getResources().getDisplayMetrics().density;
        boolean selected = (drawer ? DrawerFolderLook.of(prefs) : FolderLook.of(prefs)).layout == layout;
        int accent = ThemeAccent.color(context);
        LinearLayout tile = new LinearLayout(context);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = Math.round(8 * density);
        tile.setPadding(pad / 2, pad, pad / 2, pad);
        if (selected) {
            GradientDrawable frame = new GradientDrawable();
            frame.setCornerRadius(16 * density);
            frame.setStroke(Math.max(1, Math.round(2 * density)), accent);
            tile.setBackground(frame);
        }
        int size = Math.round(54.6f * density);
        tile.addView(new Sample(context, layout, icons, selected), size, size);
        TextView label = new TextView(context);
        label.setText(name(layout));
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, pad, 0, 0);
        label.setMaxLines(2);
        label.setAutoSizeTextTypeUniformWithConfiguration(9, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        label.setTextColor(selected ? accent : Color.WHITE);
        if (selected) label.setTypeface(label.getTypeface(), Typeface.BOLD);
        tile.addView(label, -1, -2);
        tile.setSelected(selected);
        tile.setFocusable(true);
        // Two grids and two rings have the same name; the number of icons tells them apart
        tile.setContentDescription(label.getText() + " (" + layout.count + ")");
        tile.setOnClickListener(v -> {
            prefs.edit().putString(getKey(), layout.id).apply();
            notifyChanged();
        });
        return tile;
    }

    private static int name(FolderPreviewLayout layout) {
        return switch (layout) {
            case GRID_4, GRID_9 -> R.string.folder_layout_grid;
            case RADIAL_5, RADIAL_9 -> R.string.folder_layout_radial;
            case STACK -> R.string.folder_layout_stack;
            case FAN -> R.string.folder_layout_fan;
            case LINE -> R.string.folder_layout_line;
        };
    }

    /** The icons of one layout as large as its square allows, without the folder round them. */
    private static final class Sample extends View {
        private final FolderPreviewLayout.Place[] places;
        private final List<Drawable> icons;
        private final Paint grey;
        private final float share;

        Sample(Context context, FolderPreviewLayout layout, List<Drawable> icons, boolean colored) {
            super(context);
            this.places = layout.places(layout.count);
            this.icons = icons;
            float left = 1, right = 0, top = 1, bottom = 0;
            for (FolderPreviewLayout.Place place : places) {
                left = Math.min(left, place.x() - place.size() / 2);
                right = Math.max(right, place.x() + place.size() / 2);
                top = Math.min(top, place.y() - place.size() / 2);
                bottom = Math.max(bottom, place.y() + place.size() / 2);
            }
            share = Math.max(right - left, bottom - top);
            grey = colored ? null : new Paint();
            if (grey != null) {
                ColorMatrix matrix = new ColorMatrix();
                matrix.setSaturation(0);
                grey.setColorFilter(new ColorMatrixColorFilter(matrix));
            }
        }

        @Override protected void onDraw(Canvas canvas) {
            if (icons.isEmpty()) return;
            float side = Math.min(getWidth(), getHeight()) / share;
            // The filter is on a layer, as the icons are drawables of every kind
            int save = grey == null ? canvas.save() : canvas.saveLayer(0, 0, getWidth(), getHeight(), grey);
            FolderSample.icons(canvas, places, (getWidth() - side) / 2, (getHeight() - side) / 2, side, icons);
            canvas.restoreToCount(save);
        }
    }
}
