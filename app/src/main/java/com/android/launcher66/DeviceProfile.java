package com.android.launcher66;

import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.syu.util.PackageManagers;

import java.util.HashMap;

import share.ResValue;

public class DeviceProfile {
    int allAppsNumCols;
    int allAppsNumRows;
    int availableHeightPx;
    int availableWidthPx;
    int cellHeightPx;
    int cellWidthPx;
    int desiredWorkspaceLeftRightMarginPx;
    int edgeMarginPx;
    int folderBackgroundOffset;
    int folderCellHeightPx;
    int folderCellWidthPx;
    int folderIconSizePx;
    int heightPx;
    int hotseatAllAppsRank;
    int hotseatBarHeightPx;
    int hotseatCellHeightPx;
    int hotseatCellWidthPx;
    float hotseatIconSize;
    int hotseatIconSizePx;
    float iconSize;
    int iconSizePx;
    float iconTextSize;
    int iconTextSizePx;
    boolean isLandscape;
    boolean isLargeTablet;
    boolean isTablet;
    float minHeightDps;
    float minWidthDps;
    float numColumns;
    float numHotseatIcons;
    float numRows;
    int pageIndicatorHeightPx;
    int searchBarHeightPx;
    int searchBarSpaceHeightPx;
    int searchBarSpaceMaxWidthPx;
    int searchBarSpaceWidthPx;
    boolean transposeLayoutWithOrientation;
    int widthPx;
    HashMap<Integer, HashMap<String, Integer>> mDefualtIcons = new HashMap<>();
    String[] nameArray = {PackageManagers.NAVI, "com.syu.radio", "com.syu.bt"};
    int[] drawableArray = {ResValue.getInstance().car_navi_icon, ResValue.getInstance().car_radio_icon, ResValue.getInstance().car_bt_icon};

    DeviceProfile(DeviceProfileQuery sizes, float minWidth, float minHeight,
                  int wPx, int hPx, int awPx, int ahPx, Resources resources) {
        if (!AppsCustomizePagedView.DISABLE_ALL_APPS && sizes.hotseatCount() % 2 == 0) {
            throw new IllegalArgumentException("All Device Profiles must have an odd number of hotseat spaces");
        }
        DisplayMetrics dm = resources.getDisplayMetrics();
        this.transposeLayoutWithOrientation = resources.getBoolean(R.bool.hotseat_transpose_layout_with_orientation);
        this.minWidthDps = minWidth;
        this.minHeightDps = minHeight;
        this.edgeMarginPx = resources.getDimensionPixelSize(R.dimen.dynamic_grid_edge_margin);
        this.desiredWorkspaceLeftRightMarginPx = this.edgeMarginPx * 2;
        this.pageIndicatorHeightPx = resources.getDimensionPixelSize(R.dimen.dynamic_grid_page_indicator_height);
        this.numRows = sizes.rows();
        this.numColumns = sizes.columns();
        this.iconSize = sizes.iconSize();
        this.iconSizePx = DynamicGrid.pxFromDp(this.iconSize, dm);
        this.iconTextSize = sizes.textSize();
        this.iconTextSizePx = DynamicGrid.pxFromSp(this.iconTextSize * ScreenScale.textFactor(resources), dm);
        this.numHotseatIcons = sizes.hotseatCount();
        this.hotseatIconSize = sizes.hotseatIconSize();
        this.hotseatIconSizePx = DynamicGrid.pxFromDp(this.hotseatIconSize, dm);
        this.hotseatAllAppsRank = (int) (this.numHotseatIcons / 2.0f);
        updateFromConfiguration(resources, wPx, hPx, awPx, ahPx);
        this.searchBarSpaceMaxWidthPx = resources.getDimensionPixelSize(R.dimen.dynamic_grid_search_bar_max_width);
        this.searchBarHeightPx = resources.getDimensionPixelSize(R.dimen.dynamic_grid_search_bar_height);
        this.searchBarSpaceWidthPx = Math.min(this.searchBarSpaceMaxWidthPx, this.widthPx);
        this.searchBarSpaceHeightPx = this.searchBarHeightPx + (this.edgeMarginPx * 2);
        this.cellWidthPx = this.iconSizePx;
        if (resources.getBoolean(R.bool.istextPaint_abroad)) {
            Paint textPaint = new Paint();
            textPaint.setTextSize(this.iconTextSizePx);
            Paint.FontMetrics fontMetrics = textPaint.getFontMetrics();
            this.cellHeightPx = (this.iconSizePx + ((int) Math.ceil(fontMetrics.bottom - fontMetrics.top))) - LauncherApplication.sApp.getResources().getDimensionPixelSize(R.dimen.istextPaint_abroad);
        } else {
            this.cellHeightPx = this.iconSizePx;
        }
        if (LauncherApplication.sApp.getResources().getBoolean(R.bool.hotseat_layout)) {
            this.hotseatBarHeightPx = this.edgeMarginPx * 4;
        } else {
            this.hotseatBarHeightPx = (int) (this.hotseatIconSize + (this.edgeMarginPx * 4));
        }
        this.hotseatCellWidthPx = ((int) this.hotseatIconSize) + this.edgeMarginPx;
        this.hotseatCellHeightPx = (int) this.hotseatIconSize;
        this.folderCellWidthPx = this.cellWidthPx + (this.edgeMarginPx * 3);
        this.folderCellHeightPx = this.cellHeightPx + ((int) (1.5f * this.edgeMarginPx));
        this.folderBackgroundOffset = -this.edgeMarginPx;
        this.folderIconSizePx = this.iconSizePx + ((-this.folderBackgroundOffset) * 2);
        if (!resources.getBoolean(R.bool.hotseat_load_defualt_workspace)) {
            for (int i = 0; i < this.nameArray.length; i++) {
                HashMap<String, Integer> mDefaultIcon = new HashMap<>();
                mDefaultIcon.put(this.nameArray[i], Integer.valueOf(this.drawableArray[i]));
                this.mDefualtIcons.put(Integer.valueOf(i), mDefaultIcon);
            }
        }
    }

    void updateFromConfiguration(Resources resources, int wPx, int hPx, int awPx, int ahPx) {
        this.isLandscape = resources.getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        this.isTablet = resources.getBoolean(R.bool.is_tablet);
        this.isLargeTablet = resources.getBoolean(R.bool.is_large_tablet);
        this.widthPx = wPx;
        this.heightPx = hPx;
        this.availableWidthPx = awPx;
        this.availableHeightPx = ahPx;
        updateAllAppsGrid(resources);
    }

    /**
     * The rows and columns of the app drawer's pages from the settings ("Rows" and "Columns" of "App drawer", AppsGrid): 7 by 4
     * upright and 4 by 7 across unless the user chose others, and always those with "Stock layout" (CreatorPrefs).
     */
    void updateAllAppsGrid(Resources resources) {
        boolean landscape = resources.getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int longCells = AppsGrid.DEFAULT_LONG;
        int shortCells = AppsGrid.DEFAULT_SHORT;
        android.content.Context app = LauncherApplication.sApp;
        if (app != null) {
            CreatorPrefs prefs = CreatorPrefs.of(HomePrefs.of(app));
            longCells = prefs.getInt(com.android.launcher66.settings.Keys.ALL_APPS_GRID_LONG, AppsGrid.DEFAULT_LONG);
            shortCells = prefs.getInt(com.android.launcher66.settings.Keys.ALL_APPS_GRID_SHORT, AppsGrid.DEFAULT_SHORT);
        }
        this.allAppsNumRows = AppsGrid.rows(landscape, longCells, shortCells);
        this.allAppsNumCols = AppsGrid.columns(landscape, longCells, shortCells);
    }

    public void updateIconTextSize(int iSize) {
        this.iconTextSize = iSize;
    }

    /**
     * The drawer labels' size in sp: iconTextSize (the setting) as the same share of the screen
     * on every device. In sp alone it was twice as large a share on a phone as on an FYT unit.
     */
    public float labelTextSizeSp() {
        return this.iconTextSize * ScreenScale.textFactor(LauncherApplication.sApp.getResources());
    }

    Rect getWorkspacePadding(int orientation) {
        Rect padding = new Rect();
        int width = orientation == 0 ? Math.max(this.widthPx, this.heightPx) : Math.min(this.widthPx, this.heightPx);
        if (LauncherApplication.sApp.getResources().getBoolean(R.bool.isHotseatHeight)) {
            int hotseatHeightPx = LauncherApplication.sApp.getResources().getDimensionPixelSize(R.dimen.hotseat_btn_height);
            padding.set(LauncherApplication.sApp.getResources().getDimensionPixelSize(R.dimen.workspace_paddingLeft), LauncherApplication.sApp.getResources().getDimensionPixelSize(R.dimen.workspace_paddingTop), LauncherApplication.sApp.getResources().getDimensionPixelSize(R.dimen.workspace_paddingRight), LauncherApplication.sApp.getResources().getDimensionPixelSize(R.dimen.workspace_paddingBottom) + hotseatHeightPx);
        } else {
            padding.set(LauncherApplication.sApp.getResources().getDimensionPixelSize(R.dimen.workspace_paddingLeft), LauncherApplication.sApp.getResources().getDimensionPixelSize(R.dimen.workspace_paddingTop), LauncherApplication.sApp.getResources().getDimensionPixelSize(R.dimen.workspace_paddingRight), LauncherApplication.sApp.getResources().getDimensionPixelSize(R.dimen.workspace_paddingBottom));
        }
        return padding;
    }

    Rect getHotseatRect() {
        return new Rect(0, this.availableHeightPx - this.hotseatBarHeightPx, this.availableWidthPx, Integer.MAX_VALUE);
    }

    int calculateCellWidth(int width, int countX) {
        return width / countX;
    }

    int calculateCellHeight(int height, int countY) {
        return height / countY;
    }

    boolean isPhone() {
        return (this.isTablet || this.isLargeTablet) ? false : true;
    }

    boolean isTablet() {
        return this.isTablet;
    }

    boolean isLargeTablet() {
        return this.isLargeTablet;
    }

    boolean isVerticalBarLayout() {
        return false;
    }

    public void layout(Launcher launcher) {
        View qsbBar = launcher.getQsbBar();
        if (qsbBar != null) {
            ViewGroup.LayoutParams vglp = qsbBar.getLayoutParams();
            vglp.width = -1;
            vglp.height = -1;
            qsbBar.setLayoutParams(vglp);
        }
        View voiceButtonProxy = launcher.findViewById(R.id.voice_button_proxy);
        if (voiceButtonProxy != null) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) voiceButtonProxy.getLayoutParams();
            lp.gravity = 8388661;
            lp.width = ((this.widthPx - this.searchBarSpaceWidthPx) / 2) + (this.iconSizePx * 2);
            lp.height = this.searchBarSpaceHeightPx;
        }
        View workspace = launcher.findViewById(R.id.workspace);
        if (workspace != null) {
            FrameLayout.LayoutParams lp2 = (FrameLayout.LayoutParams) workspace.getLayoutParams();
            lp2.gravity = 17;
            Rect padding = getWorkspacePadding(this.isLandscape ? 0 : 1);
            workspace.setPadding(padding.left, padding.top, padding.right, padding.bottom);
            workspace.setLayoutParams(lp2);
        }
        View pageIndicator = launcher.findViewById(R.id.page_indicator);
        if (pageIndicator != null) {
            FrameLayout.LayoutParams lp3 = (FrameLayout.LayoutParams) pageIndicator.getLayoutParams();
            lp3.gravity = 81;
            lp3.width = -2;
            lp3.height = -2;
            lp3.bottomMargin = this.hotseatBarHeightPx + LauncherApplication.sApp.getResources().getDimensionPixelSize(R.dimen.pageindicator_mariginBottom);
            pageIndicator.setLayoutParams(lp3);
        }
    }
}
