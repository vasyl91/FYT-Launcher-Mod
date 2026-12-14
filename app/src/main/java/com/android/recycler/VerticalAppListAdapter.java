package com.android.recycler;

import com.android.launcher66.BadgeViews;
import com.android.launcher66.HomePrefs;
import com.android.launcher66.SysCalls;
import static android.content.Context.MODE_PRIVATE;

import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.Launcher;
import com.android.launcher66.R;
import com.android.launcher66.settings.Helpers;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.SettingsActivity;
import com.syu.util.WindowUtil;


import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The vertical bar: the apps opened last, each opened again by a tap. Choosing its apps (the app
 * picker) is the horizontal bar's alone (AppListAdapter).
 */
public class VerticalAppListAdapter extends RecyclerView.Adapter<LeftAppListHolder> {

    private static final String RECYCLER_APP = "recycler.app";
    private static final String RECYCLER_APP_MAP = "recycler.app.map";

    private List<AppListBean> mData;
    private final Launcher mLauncher;
    private final Helpers helpers = new Helpers();
    private SharedPreferences mPrefs;
    private long mDataSignature;
    private boolean userLayout;

    public VerticalAppListAdapter(Launcher launcher, List<AppListBean> data) {
        this.mData = data;
        this.mLauncher = launcher;
        this.mPrefs = HomePrefs.of(launcher);
        this.mDataSignature = calculateDataSignature(data);
        setHasStableIds(true);
    }

    // =====================================================================================
    // ADAPTER
    // =====================================================================================

    public void notifyDataSetChanged(final List<AppListBean> data) {
        this.mLauncher.runOnUiThread(() -> {
            long newSignature = calculateDataSignature(data);
            if (VerticalAppListAdapter.this.mDataSignature == newSignature) {
                VerticalAppListAdapter.this.mData = data;
                return;
            }
            VerticalAppListAdapter.this.mData = data;
            VerticalAppListAdapter.this.mDataSignature = newSignature;
            VerticalAppListAdapter.this.notifyDataSetChanged();
        });
    }

    /** Binds the rows again when the icons' shape or the bar's "Apply for … bar" changed (BarIconImage). */
    public void refreshShape() {
        long signature = calculateDataSignature(mData);
        if (signature == mDataSignature) {
            return;
        }
        mDataSignature = signature;
        notifyDataSetChanged();
    }

    private long calculateDataSignature(List<AppListBean> data) {
        long signature = 1125899906842597L;
        if (data == null) {
            return signature;
        }
        signature = (signature * 31L) + data.size();
        for (int i = 0; i < data.size(); i++) {
            AppListBean bean = data.get(i);
            signature = (signature * 31L) + (bean == null ? 0L : bean.contentSignature(i));
        }
        // The icons' shape: a change of it binds the bar again (BarIconImage)
        signature = (signature * 31L) + BarIconImage.signature(mPrefs, false).hashCode();
        return signature;
    }

    @Override
    public int getItemCount() {
        return this.mData == null ? 0 : this.mData.size();
    }

    @Override
    public long getItemId(int position) {
        if (mData == null || position < 0 || position >= this.mData.size()) {
            return RecyclerView.NO_ID;
        }
        return this.mData.get(position).stableId(position);
    }

    @Override
    public LeftAppListHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        return new LeftAppListHolder(
                LayoutInflater.from(this.mLauncher).inflate(R.layout.item_left_app_list, parent, false));
    }

    @Override
    public void onBindViewHolder(final LeftAppListHolder appListHolder, int position) {
        final AppListBean appListBean = this.mData.get(position);
        if (mPrefs == null) {
            mPrefs = HomePrefs.of(this.mLauncher);
        }
        BarIconImage.show(appListHolder.mAppIcon, appListBean.icon, BarIconImage.shapeOf(mPrefs,
                BarIconImage.shape(mPrefs, false), appListBean.packageName, appListBean.className));

        userLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        // The number of notifications of the app, over its icon (H1), at every bind: the badge follows the bar's
        // switch ("display_badges_vertical", with the creator on) itself, and a recycled row drops the badge it had
        BadgeViews.bindBarIcon(appListHolder.mAppIcon, appListBean.packageName, false);

        appListHolder.itemView.setOnClickListener(view -> {
            final String packageName = appListBean.packageName;
            if ("net.easyconn".equals(packageName)
                    || "com.nng.igo.primong.igoworld".equals(packageName)
                    || "com.google.android.googlequicksearchbox".equals(packageName)) {
                WindowUtil.removePip();
            }

            if (TextUtils.isEmpty(appListBean.packageName) || TextUtils.isEmpty(appListBean.className)) {
                // An empty slot: nothing opened there yet.
                return;

            } else if ("com.android.launcher66".equals(appListBean.packageName)
                    && !"com.android.launcher66.settings.SettingsActivity".equals(appListBean.className)) {
                VerticalAppListAdapter.this.mLauncher.onClickAllAppsButton();

            } else if ("com.android.launcher66.settings.SettingsActivity".equals(appListBean.className)) {
                WindowUtil.removePip();
                VerticalAppListAdapter.this.mLauncher.refreshLeftCycle(appListBean);
                Intent settingsIntent = new Intent(VerticalAppListAdapter.this.mLauncher, SettingsActivity.class);
                settingsIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                VerticalAppListAdapter.this.mLauncher.startActivity(settingsIntent);
                onClickIcon(appListBean);

            } else if (appListBean.className.contains("com.syu.radio")) {
                VerticalAppListAdapter.this.mLauncher.stopMusic();
                final Intent intent = new Intent();
                intent.setComponent(new ComponentName(appListBean.packageName, appListBean.className));
                VerticalAppListAdapter.this.mLauncher.startActivitySafely(view, intent, "");
                VerticalAppListAdapter.this.mLauncher.refreshLeftCycle(appListBean);
                onClickIcon(appListBean);

            } else {
                final Intent intent = new Intent();
                intent.setComponent(new ComponentName(appListBean.packageName, appListBean.className));
                VerticalAppListAdapter.this.mLauncher.startActivitySafely(view, intent, "");
                VerticalAppListAdapter.this.mLauncher.refreshLeftCycle(appListBean);
                onClickIcon(appListBean);
            }
        });

        boolean occupied = !TextUtils.isEmpty(appListBean.packageName) && !TextUtils.isEmpty(appListBean.className);
        appListHolder.itemView.setOnLongClickListener(occupied
                ? view -> mLauncher.showBarItemMenu(appListHolder.mAppIcon, appListBean, null)
                : null);
        appListHolder.itemView.setLongClickable(occupied);
    }

    private void onClickIcon(AppListBean appListBean) {
        WindowUtil.removePip();
        helpers.setInOverviewMode(false);
        helpers.setListOpen(false);
        if (mPrefs == null) {
            mPrefs = HomePrefs.of(this.mLauncher);
        }
        userLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        if (userLayout) {
            helpers.setForegroundAppOpened(true);
            helpers.setInAllApps(false);
            helpers.setInWidgets(false);
            helpers.setInRecent(false);
            boolean autoHideHorizontalBar = mPrefs.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false);
            if (autoHideHorizontalBar) {
                VerticalAppListAdapter.this.mLauncher.getWorkspace().hideHorizontalBar();
            }
            boolean userStats = mPrefs.getBoolean(Keys.USER_STATS, false);
            if (userStats) {
                SharedPreferences statsPrefs =
                        VerticalAppListAdapter.this.mLauncher.getSharedPreferences("AppStatsPrefs", MODE_PRIVATE);
                Set<String> apps = new HashSet<>(statsPrefs.getStringSet("stats_apps", new HashSet<String>()));
                if (apps.contains(appListBean.packageName)) {
                    SysCalls.sendBroadcast(VerticalAppListAdapter.this.mLauncher, new Intent(RECYCLER_APP_MAP));
                } else {
                    SysCalls.sendBroadcast(VerticalAppListAdapter.this.mLauncher, new Intent(RECYCLER_APP));
                }
            }
        }
    }
}
