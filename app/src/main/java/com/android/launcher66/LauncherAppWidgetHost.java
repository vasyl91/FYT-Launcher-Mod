package com.android.launcher66;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;

/**
 * Specific {@link AppWidgetHost} that creates our {@link LauncherAppWidgetHostView}
 * which correctly captures all long-press events. This ensures that users can
 * always pick up and move widgets.
 */
public class LauncherAppWidgetHost extends AppWidgetHost {

    private Launcher mLauncher;
    private Context mContext;
    private OnWidgetClickListener listener;
    /** The widgets the launcher shows (ShownWidgetIds): the system's own list names only those the host owns. */
    private final ShownWidgetIds mShownIds = new ShownWidgetIds();
    /** One widget list at a time waits to be made after the system's providers changed (onProvidersChanged). */
    private final OnePending mProvidersPending = new OnePending();

    public LauncherAppWidgetHost(Context context, Launcher launcher, int hostId) {
        super(context, hostId);
        mLauncher = launcher;
        mContext = context;
    }

    public void setOnWidgetClickListener(OnWidgetClickListener listener) {
        this.listener = listener;
    }

    /**
     * Listens again (startListening()) and returns how many widget contents that brought: the updates the system
     * had kept back for this host. Rules:
     * <ul>
     *   <li>Why: the system stops sending a host its widgets' updates after one it could not deliver (it sets the
     *       host's callbacks to null, AppWidgetServiceImpl), and keeps the newest of each widget until the host
     *       listens again. A widget then shows what its app drew before, "not signed in" after a restart, until
     *       the launcher starts again (the owner, 2026-12-18; KI-75).</li>
     *   <li>When: at every return to the home screen (Launcher.onStart(), but its first, which follows the
     *       listening in onCreate()), as Launcher3 does, and once after a boot (WidgetBootRefresh).</li>
     *   <li>Cheap: one binder call; the system keeps the host's state in memory and returns only the updates this
     *       host has not been given. They are applied at once, on this thread, the main one, as every update is.</li>
     *   <li>Counted by the contents the launcher's widgets were given during the call
     *       (LauncherAppWidgetHostView.contentsGiven()): updates the system sends on its own wait for the main
     *       thread, which this call holds, so they are not counted.</li>
     * </ul>
     */
    int listenAgain() {
        int before = LauncherAppWidgetHostView.contentsGiven();
        startListening();
        return LauncherAppWidgetHostView.contentsGiven() - before;
    }

    @Override
    protected AppWidgetHostView onCreateView(Context context, int appWidgetId,
            AppWidgetProviderInfo appWidget) {

        LauncherAppWidgetHostView hostView = new LauncherAppWidgetHostView(context.getApplicationContext(), mLauncher);
        hostView.setOnWidgetClickListener(listener);
        mShownIds.shown(appWidgetId);
        return hostView;
    }

    @Override
    public void deleteAppWidgetId(int appWidgetId) {
        mShownIds.deleted(appWidgetId);
        super.deleteAppWidgetId(appWidgetId);
    }

    @Override
    public void clearViews() {
        mShownIds.clear();
        super.clearViews();
    }

    /** The ids of the widgets the launcher shows (a view made, not deleted), in the order their views were made. */
    int[] shownIds() {
        return mShownIds.toArray();
    }

    /**
     * The system's widgets changed (an app came, went or became available): the widget picker gets the new list.
     * The list is made on the loader's thread, as PackageUpdatedTask makes it, and handed to the main one: made here,
     * on the main thread, it waited 2.4 s for system_server in getInstalledProviders() during the A55's restart
     * (2026-12-19 19:37). At a boot the message comes again and again; one list waiting covers them all (OnePending).
     */
    @Override
    protected void onProvidersChanged() {
        super.onProvidersChanged();
        if (mLauncher == null || !mProvidersPending.request()) {
            return;
        }
        final Launcher launcher = mLauncher;
        final Context context = mContext;
        LauncherModel.runOnWorkerThread(() -> {
            mProvidersPending.starting();
            final java.util.ArrayList<Object> sorted = LauncherModel.getSortedWidgetsAndShortcuts(context);
            launcher.runOnUiThread(() -> {
                if (!launcher.isDestroyed()) {
                    launcher.bindPackagesUpdated(sorted);
                }
            });
        });
    }

    public interface OnWidgetClickListener {
        void onWidgetClicked(int appWidgetId);
    }
}
