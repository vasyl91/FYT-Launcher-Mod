package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.view.Gravity;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;
import com.android.launcher66.DrawerFolderLook;
import com.android.launcher66.FolderLook;
import com.android.launcher66.IconStyle;
import com.android.launcher66.IconTarget;
import com.android.launcher66.R;
import com.android.launcher66.ThemeAccent;
import java.util.Arrays;
import java.util.function.Supplier;

/** The shapes of {@link IconStyle} as tiles: for the icons of the home screen or the drawer, and for the folders. */
final class ShapeChoices extends Preference {
    private static final String MORE = "more";
    private final SharedPreferences prefs;
    private final Supplier<String> chosen;
    /** What the tile "Default" shows; the icons' own default is the system's outline. */
    private final String defaultSample;
    private AlertDialog dialog;

    ShapeChoices(Context context, SharedPreferences prefs, IconTarget target) {
        this(context, prefs, target.shapeKey, () -> target.shape(prefs), "Default");
    }

    private ShapeChoices(Context context, SharedPreferences prefs, String key, Supplier<String> chosen, String defaultSample) {
        super(context);
        this.prefs = prefs;
        this.chosen = chosen;
        this.defaultSample = defaultSample;
        setKey(key);
        setSelectable(false);
        setLayoutResource(R.layout.shape_choices);
    }

    /** "Folder shape": the usual picture of a folder is a circle. */
    static ShapeChoices folders(Context context, SharedPreferences prefs, boolean drawer) {
        return drawer ? new ShapeChoices(context, prefs, DrawerFolderLook.SHAPE, () -> DrawerFolderLook.of(prefs).shape, "Round")
                : new ShapeChoices(context, prefs, FolderLook.SHAPE, () -> FolderLook.of(prefs).shape, "Round");
    }

    @Override public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        String[] main = Arrays.copyOf(IconStyle.BASIC, IconStyle.BASIC.length + 1);
        main[main.length - 1] = MORE;
        LinearLayout grid = (LinearLayout) holder.itemView;
        grid.removeAllViews();
        boolean landscape = getContext().getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        fill(grid, main, landscape ? main.length : 4);
    }

    private void fill(LinearLayout grid, String[] names, int columns) {
        Context c = grid.getContext();
        String current = chosen.get();
        float density = c.getResources().getDisplayMetrics().density;
        for (int first=0; first<names.length; first+=columns) {
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.CENTER_HORIZONTAL);
            row.setBaselineAligned(false);
            grid.addView(row,-1,-2);
            int count = Math.min(columns,names.length-first);
            row.setWeightSum(columns);
            // Equal weighted spacers centre a short final row without stretching its tiles.
            float space = (columns-count)/2f;
            if (space>0) row.addView(new Space(c),new LinearLayout.LayoutParams(0,1,space));
            for (int i=first;i<first+count;i++) {
                String name = names[i];
                boolean more = MORE.equals(name);
                boolean selected = current.equals(name) || (more && Arrays.asList(IconStyle.MORE).contains(current));
                int ink = selected ? ThemeAccent.color(c) : c.getColor(R.color.gray_medium);
                LinearLayout tile = new LinearLayout(c);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setGravity(Gravity.CENTER_HORIZONTAL);
                int pad = Math.round(8*density);
                tile.setPadding(0,pad,0,pad);
                ImageView icon = new ImageView(c);
                if (more) {
                    icon.setImageResource(R.drawable.ic_more_shapes);
                    icon.setColorFilter(ink);
                } else icon.setImageDrawable(IconStyle.sample(c,FolderLook.DEFAULT_SHAPE.equals(name) ? defaultSample : name,ink));
                icon.setScaleType(ImageView.ScaleType.FIT_XY);
                int size = Math.round(54.6f*density);
                tile.addView(icon,size,size);
                TextView label = new TextView(c);
                label.setText(more ? c.getString(R.string.more_shapes) : shapeLabel(c, name));
                label.setGravity(Gravity.CENTER);
                label.setPadding(0,pad,0,0);
                label.setMaxLines(2);
                label.setAutoSizeTextTypeUniformWithConfiguration(9, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
                // In the shape's own colour. Without one the text has the DayNight theme's, black by day on the dark page
                label.setTextColor(ink);
                if (selected) label.setTypeface(label.getTypeface(), android.graphics.Typeface.BOLD);
                tile.addView(label,-1,-2);
                tile.setSelected(selected);
                tile.setFocusable(true);
                tile.setContentDescription(name.startsWith("Hexagon") ? c.getString(
                        name.equals("Hexagon (flat)") ? R.string.hexagon_flat : R.string.hexagon_point)
                        : label.getText());
                tile.setOnClickListener(v -> {
                    if (more) showMore();
                    else {
                        prefs.edit().putString(getKey(),name).apply();
                        dismiss();
                        notifyChanged();
                    }
                });
                row.addView(tile,new LinearLayout.LayoutParams(0,-2,1));
            }
            if (space>0) row.addView(new Space(c),new LinearLayout.LayoutParams(0,1,space));
        }
    }

    private static String shapeLabel(Context context, String name) {
        int resource = switch (name) {
            case "Default" -> R.string.shape_default;
            case "Round" -> R.string.shape_round;
            case "Squircle" -> R.string.shape_squircle;
            case "Rounded square" -> R.string.shape_rounded_square;
            case "Flower" -> R.string.shape_flower;
            case "Square" -> R.string.shape_square;
            case "Crop" -> R.string.shape_crop;
            case "Pentagon" -> R.string.shape_pentagon;
            case "Hexagon (flat)" -> R.string.shape_hexagon_flat;
            case "Hexagon (point)" -> R.string.shape_hexagon_point;
            case "Heptagon" -> R.string.shape_heptagon;
            case "Octagon" -> R.string.shape_octagon;
            case "Teardrop" -> R.string.shape_teardrop;
            case "Pebble" -> R.string.shape_pebble;
            case "Vessel" -> R.string.shape_vessel;
            default -> 0;
        };
        return resource == 0 ? name : context.getString(resource);
    }

    void showMore() {
        if (dialog != null && dialog.isShowing()) return;
        AlertDialog.Builder builder = SettingsDialogs.builder(getContext());
        Context c = builder.getContext();
        LinearLayout grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        fill(grid,IconStyle.MORE,4);
        ScrollView scroll = new ScrollView(c);
        scroll.addView(grid);
        TextView title = new TextView(c, null, android.R.attr.windowTitleStyle);
        title.setText(R.string.more_shapes);
        title.setGravity(Gravity.CENTER);
        int gap = c.getResources().getDimensionPixelSize(R.dimen.popup_gap);
        title.setPadding(gap, gap, gap, gap);
        dialog = builder.setCustomTitle(title).setView(scroll)
                .setNegativeButton(android.R.string.cancel,null).show();
    }

    void refresh() { notifyChanged(); }
    void dismiss() {
        if (dialog != null) dialog.dismiss();
        dialog = null;
    }
}
