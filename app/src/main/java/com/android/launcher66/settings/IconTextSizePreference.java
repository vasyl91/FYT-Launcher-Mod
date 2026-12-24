package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher66.DrawerFolderLook;
import com.android.launcher66.FolderLook;
import com.android.launcher66.IconTextSize;
import com.android.launcher66.Launcher;
import com.android.launcher66.LauncherAppState;
import com.android.launcher66.PopupMenuSize;
import com.android.launcher66.R;

/**
 * The slider of the size of the names under the icons ({@link IconTextSize}), one for the home screen, one for the
 * drawer and one for the folders of each (FolderLook, DrawerFolderLook), of the same look as "Size" in "Popup menu". The
 * preview above it follows the finger, as every step is stored at once (LayoutSettings).
 */
final class IconTextSizePreference extends Preference {
    private static final String TAG = "IconTextSize";

    private final SharedPreferences prefs;
    private final Helpers helpers;
    private final boolean drawer;
    /** The names of the folders: they have the size of the icons' names until one is chosen for them. */
    private final boolean folders;
    private final int standardPx;

    IconTextSizePreference(Context context, SharedPreferences prefs, Helpers helpers, boolean drawer) {
        this(context, prefs, helpers, drawer, false);
    }

    static IconTextSizePreference folders(Context context, SharedPreferences prefs, boolean drawer) {
        return new IconTextSizePreference(context, prefs, null, drawer, true);
    }

    private IconTextSizePreference(Context context, SharedPreferences prefs, Helpers helpers, boolean drawer,
                                   boolean folders) {
        super(context);
        this.folders = folders;
        this.prefs = prefs;
        this.helpers = helpers;
        this.drawer = drawer;
        int longSide = Launcher.orientationDimension;
        if (longSide <= 0) {
            // The launcher has not measured the screen yet: the settings were opened without it
            android.graphics.Point screen = HomeWallpaperSource.screenSize(context);
            longSide = Math.max(screen.x, screen.y);
        }
        standardPx = IconTextSize.standardPx(drawer, longSide);
        setKey(folders ? drawer ? DrawerFolderLook.TEXT_SIZE : FolderLook.TEXT_SIZE : drawer ? Keys.ALL_APPS_TEXT_SIZE : Keys.WORKSPACE_TEXT_SIZE);
        setPersistent(false);
        setSelectable(false);
        setTitle(R.string.icon_text_size);
        setLayoutResource(R.layout.popup_radius_slider);
    }

    /** "Restore defaults" of the icons' pages: 100 %, with which the launcher works the size out for the screen again. */
    void restoreDefault() {
        save(PopupMenuSize.DEFAULT);
        notifyChanged();
    }

    private String percentKey() {
        return drawer ? IconTextSize.DRAWER_PERCENT : IconTextSize.HOME_PERCENT;
    }

    private String folderPercentKey() {
        return drawer ? DrawerFolderLook.TEXT_PERCENT : FolderLook.TEXT_PERCENT;
    }

    void refresh() {
        notifyChanged();
    }

    private int percent() {
        if (folders) {
            return IconTextSize.percent(drawer ? DrawerFolderLook.textNumberShown(prefs) : FolderLook.textPx(prefs), standardPx,
                    prefs.getInt(folderPercentKey(), prefs.getInt(percentKey(), 0)));
        }
        int stored = 0;
        try {
            stored = Integer.parseInt(prefs.getString(getKey(), "0"));
        } catch (NumberFormatException e) {
            Log.w(TAG, "The stored size of " + getKey() + " is not a number: " + e);
        }
        return IconTextSize.percent(stored, standardPx, prefs.getInt(percentKey(), 0));
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        SeekBar slider = (SeekBar) holder.findViewById(R.id.seekbar);
        TextView value = (TextView) holder.findViewById(R.id.seekbar_value);
        slider.setOnSeekBarChangeListener(null);
        slider.setContentDescription(getTitle());
        slider.setMax(PopupMenuSize.maxProgress());
        slider.setProgress(PopupMenuSize.progress(percent()));
        show(slider, value, percent());
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                int percent = PopupMenuSize.fromProgress(progress);
                show(slider, value, percent);
                save(percent);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
    }

    private static void show(SeekBar slider, TextView value, int percent) {
        String text = percent + "%";
        value.setText(text);
        // The slider counts steps; a screen reader is to say the size
        ViewCompat.setStateDescription(slider, text);
    }

    private void save(int percent) {
        int px = IconTextSize.px(standardPx, percent);
        if (folders) {
            prefs.edit().putInt(folderPercentKey(), percent).putString(getKey(), Integer.toString(px)).apply();
            return;
        }
        // At 100 % the size is the launcher's own again, which it works out for the screen at each start
        boolean own = percent != PopupMenuSize.DEFAULT;
        if (drawer) {
            helpers.allAppsTextSizeChanged(own);
            try {
                LauncherAppState.getInstance().getDynamicGrid().getDeviceProfile().updateIconTextSize(px);
            } catch (RuntimeException e) {
                // The stored text is what the launcher reads at its next start; this was only the running one
                Log.w(TAG, "The drawer's text size could not be applied at once: " + e);
            }
        } else {
            helpers.workspaceTextSizeChanged(own);
        }
        prefs.edit().putInt(percentKey(), percent).putString(getKey(), Integer.toString(px)).apply();
    }
}
