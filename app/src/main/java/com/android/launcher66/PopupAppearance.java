package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

public final class PopupAppearance {
    public static final String TEXT_COLOR = "popup_text_color";

    private PopupAppearance() {}

    public static int defaultRadiusDp(Context context) {
        return Math.round(ItemMenuSize.RADIUS);
    }

    static int radius(Context context) {
        SharedPreferences prefs = HomePrefs.of(context);
        return ItemMenuContent.dp(context, prefs.getInt("popup_radius", defaultRadiusDp(context)));
    }

    static ItemMenuPanelDrawable panel(Context context) {
        int fill = HomePrefs.of(context).getInt("popup_color", context.getColor(R.color.dark_surface));
        return new ItemMenuPanelDrawable(fill, context.getColor(R.color.gray_medium),
                Math.max(1, ItemMenuContent.dp(context, 1)), radius(context));
    }

    static void applyContrast(View view) {
        SharedPreferences prefs = HomePrefs.of(view.getContext());
        if (prefs.contains(TEXT_COLOR) || prefs.contains("popup_color")) {
            tint(view, textColor(prefs));
        }
    }

    public static int textColor(SharedPreferences prefs) {
        int fill = prefs.getInt("popup_color", Color.BLACK);
        return prefs.getInt(TEXT_COLOR, Color.luminance(fill) > 0.179f ? Color.BLACK : Color.WHITE);
    }

    private static void tint(View view, int ink) {
        if (view instanceof TextView) ((TextView) view).setTextColor(ink);
        else if (view instanceof ImageView) ((ImageView) view).setColorFilter(ink);
        else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) tint(group.getChildAt(i), ink);
        }
    }

    public static View preview(Context context, boolean drawer) {
        float size = ItemMenuContent.menuTextPx(context, ItemMenuSize.ACTION_TEXT);
        List<ItemMenuRows.Action> actions = ItemMenuRows.actions(
                drawer ? ItemMenuRows.Kind.ICON_DRAWER : ItemMenuRows.Kind.ICON,
                "example.app", context.getPackageName(), drawer);
        HomePrefs prefs = HomePrefs.of(context);
        if (drawer && !prefs.creatorOn()) actions.remove(ItemMenuRows.Action.HIDE);
        PopupAction.configure(actions, prefs, drawer);
        if (!drawer) actions.add(ItemMenuRows.Action.EDIT);
        LinearLayout rows = ItemMenuContent.actions(context, actions.subList(0, Math.min(3, actions.size())),
                size, action -> {});
        int stroke = Math.max(1, ItemMenuContent.dp(context, 1));
        rows.setPadding(stroke, stroke, stroke, 0);
        updatePreviewRadius(rows);
        applyContrast(rows);
        return rows;
    }

    public static int previewWidth(Context context, int width, int height) {
        return ItemMenuSize.menuWidth(width, height, ItemMenuContent.menuFactor(context));
    }

    /** The size the menu has now, per cent ({@link PopupMenuSize}). */
    public static int size(Context context) {
        return PopupMenuSize.percent(HomePrefs.of(context).getInt(PopupMenuSize.KEY, PopupMenuSize.DEFAULT));
    }

    public static void updatePreviewRadius(View rows) {
        // The strip ends after row three, inside the real panel. Keep its lower corners below the crop.
        Context context = rows.getContext();
        ItemMenuPanelDrawable panel = panel(context);
        panel.setContinuesBelow();
        rows.setBackground(panel);
    }
}
