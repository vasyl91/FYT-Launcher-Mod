package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.util.DisplayMetrics;
import android.util.TypedValue;

public class DynamicGrid {
    private final DeviceProfile mProfile;

    public static float dpiFromPx(int size, DisplayMetrics metrics) {
        float densityRatio = metrics.densityDpi / 160.0f;
        return size / densityRatio;
    }

    public static int pxFromDp(float size, DisplayMetrics metrics) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, size, metrics));
    }

    public static int pxFromSp(float size, DisplayMetrics metrics) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, metrics));
    }

    public DynamicGrid(Context context, Resources resources, int minWidthPx, int minHeightPx, int widthPx, int heightPx, int awPx, int ahPx) {
        DisplayMetrics dm = resources.getDisplayMetrics();
        int orientation = resources.getConfiguration().orientation;
        boolean portrait = orientation == Configuration.ORIENTATION_PORTRAIT;
        boolean landscape = orientation == Configuration.ORIENTATION_LANDSCAPE;
        SharedPreferences prefs = HomePrefs.of(context);
        int textSize = Integer.parseInt(CreatorPrefs.of(prefs).getString(
                "all_apps_textSize", String.valueOf(Launcher.textSizeBasic)));
        // All three reference screens used exactly these same six values. Only
        // the display dimensions vary, so there is no interpolation to do.
        DeviceProfileQuery sizes = new DeviceProfileQuery(portrait ? 10 : landscape ? 6 : 0,
                portrait ? 6 : landscape ? 10 : 0, Launcher.workspaceIconAndFolderSize, textSize,
                resources.getInteger(R.integer.nhotseat_count),
                resources.getInteger(R.integer.hoteseatwifi_icon_size));
        mProfile = new DeviceProfile(sizes, dpiFromPx(minWidthPx, dm), dpiFromPx(minHeightPx, dm),
                widthPx, heightPx, awPx, ahPx, resources);
    }

    public DeviceProfile getDeviceProfile() {
        return this.mProfile;
    }

    public String toString() {
        return "-------- DYNAMIC GRID ------- \nWd: " + this.mProfile.minWidthDps + ", Hd: " + this.mProfile.minHeightDps + ", W: " + this.mProfile.widthPx + ", H: " + this.mProfile.heightPx + " [r: " + this.mProfile.numRows + ", c: " + this.mProfile.numColumns + ", is: " + this.mProfile.iconSizePx + ", its: " + this.mProfile.iconTextSize + ", cw: " + this.mProfile.cellWidthPx + ", ch: " + this.mProfile.cellHeightPx + ", hc: " + this.mProfile.numHotseatIcons + ", his: " + this.mProfile.hotseatIconSizePx + "]";
    }
}
