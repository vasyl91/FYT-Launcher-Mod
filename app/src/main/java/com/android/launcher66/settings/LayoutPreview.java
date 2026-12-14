package com.android.launcher66.settings;

import android.content.Context;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;
import com.android.launcher66.R;

final class LayoutPreview extends Preference {
    private final boolean drawer,samples;
    private GridSampleView view;
    private java.util.function.IntConsumer limit;
    private GridPreviewGeometry geometry;
    private android.graphics.Point screen;

    void onLimit(java.util.function.IntConsumer listener) {
        limit = listener;
        refreshGeometry(null, 0);
    }

    void show(String key, int value) {
        refreshGeometry(key, value);
    }

    void changed(String key) {
        if (!samples) refreshGeometry(null, 0);
        else if (view != null) view.changed(key);
    }

    private void refreshGeometry(String key, int value) {
        if (samples) return;
        if (screen == null) screen = HomeWallpaperSource.screenSize(getContext());
        String prefix = drawer ? "drawer_" : "home_";
        android.content.SharedPreferences prefs = getSharedPreferences();
        int x = (prefix + "margin_x").equals(key) ? value : prefs.getInt(prefix + "margin_x", 0);
        int y = (prefix + "margin_y").equals(key) ? value : prefs.getInt(prefix + "margin_y", 0);
        int scale = (prefix + "icon_scale").equals(key) ? value : prefs.getInt(prefix + "icon_scale", 100);
        geometry = new GridPreviewGeometry(getContext(), prefs, screen, drawer, x, y, scale);
        if (limit != null) limit.accept(geometry.limit);
        if (view != null) view.setGeometry(geometry);
    }

    LayoutPreview(Context c,boolean drawer,boolean samples) {
        super(c); this.drawer=drawer; this.samples=samples;
        setLayoutResource(R.layout.layout_grid_sample); setSelectable(false);
    }
    @Override public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        view=(GridSampleView)holder.itemView;
        view.setGeometry(geometry);
        view.configure(drawer,samples);
    }
    void refresh() {
        screen = null;
        refreshGeometry(null, 0);
        if (view != null) view.refresh();
    }
}
