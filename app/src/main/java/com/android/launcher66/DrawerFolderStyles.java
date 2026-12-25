package com.android.launcher66;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.Lifecycle;

import com.android.launcher66.settings.CrashLoopGuard;
import com.syu.util.WindowUtil;

/**
 * Puts the look chosen on the page "Folders" of the app drawer on the drawer's closed folders ({@link DrawerFolderLook}
 * has the rules).
 *
 * <p><b>The start of the launcher knows nothing of this</b> (claude/STARTUP_PROTECTION.md), as of HomePageIndicator and
 * HomeWidgetCorners: the drawer's icons are bound while the launcher starts, and that code is as it was. While nothing
 * was chosen, which is the default, nothing is made. With a choice, it is made in the work LauncherApplication puts off
 * until the start is over, or by the settings, and follows the activities from there by itself. The look comes once the
 * home is bound and its panes are up, or as soon as the user begins to open the drawer ({@link #opening}), so nobody sees
 * the folders without it.
 *
 * <p>From then on every folder gets the look right after its usual bind and before it is measured, whatever binds it: a
 * change of the tabs, of the apps or of the folders. In the vertical list that is the list's own binder
 * ({@link AppsVerticalView#setFolderStyle}), in the horizontal pages a listener of the views added to them. A change in
 * the settings binds the folders again and nothing else. All of it is undone when the last choice is taken back. Main
 * thread only.
 */
public final class DrawerFolderStyles implements Application.ActivityLifecycleCallbacks {

    private static final String TAG = "DrawerFolderStyles";

    /** The home screen stays in front this long before the look is put on the first time. */
    private static final long SETTLE_MS = 500L;
    /** After a start of the launcher or of its activity: between its home being bound and up, and the look. */
    private static final long AFTER_START_MS = 2_000L;
    /** The home is not ready: asked again after this. */
    private static final long BUSY_MS = 1_000L;

    private static DrawerFolderStyles sInstance;

    private final Application mApp;
    private final SharedPreferences mPrefs;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mBegin = this::beginWhenReady;
    private final Runnable mRestyle = this::restyle;
    /** "Stock layout" and what the names of the icons are like, which the folders' names go by until they have their own. */
    private final SharedPreferences.OnSharedPreferenceChangeListener mChanges = (prefs, key) -> {
        if (DrawerFolderLook.owns(key) || DrawerFolderLook.touchedBy(key)) restyleSoon();
    };

    /** The launcher while it is resumed. */
    private Launcher mFront;
    /** A start is going on: of the process, or of a new activity. */
    private boolean mStarting;
    private long mReadySince;
    /** The launcher whose drawer has the look; null before. */
    private Launcher mHost;
    private AppsVerticalView mList;
    private AppsCustomizePagedView mPager;
    /** The look of the last folder, kept because it knows the places of its icons. */
    private FolderLook mLook;

    private final AppsVerticalView.FolderStyle mStyle = new AppsVerticalView.FolderStyle() {
        @Override
        public void apply(PagedViewIcon folder) {
            style(folder);
        }

        @Override
        public int extraRoom(int gap) {
            Resources res = mApp.getResources();
            float icons = iconSp();
            return DrawerFolderLook.extraRoom(
                    IconLabels.shown(mPrefs, true) ? DrawerFolderLook.nameHeight(res, icons) : 0,
                    DrawerFolderLook.labelShown(mPrefs)
                            ? DrawerFolderLook.nameHeight(res, DrawerFolderLook.textSp(mPrefs, res, icons)) : 0, gap);
        }
    };

    private DrawerFolderStyles(Application app, boolean starting) {
        mApp = app;
        mPrefs = HomePrefs.of(app);
        mStarting = starting;
    }

    // ---------------------------------------------------------------- made and dropped

    /** From the work put off after the start of the process (LauncherApplication.runDeferredStartupWork). */
    static void start(Application app) {
        if (CrashLoopGuard.isSafeMode()) return;
        // As it is stored: with "Stock layout" the folders are the usual ones, until the user's layout is back
        if (DrawerFolderLook.stored(HomePrefs.of(app).getAll())) make(app, true);
    }

    /** The user begins to open the drawer: the folders have the look at once, also while the launcher still starts. */
    static void opening(Launcher launcher) {
        if (sInstance == null) {
            if (!DrawerFolderLook.stored(HomePrefs.of(launcher).getAll())) return;
            make((Application) launcher.getApplicationContext(), true);
        }
        if (sInstance.mHost != launcher) sInstance.begin(launcher);
    }

    /** The picture a folder of the drawer has now: with the look once it was put on, else the usual one. */
    static Drawable picture(Context context, DrawerFolderItem folder) {
        if (sInstance == null || sInstance.mHost == null) return folder.preview(context);
        return DrawerFolderLook.picture(DrawerFolderLook.of(sInstance.mPrefs), folder).draw(context);
    }

    /** The look was changed in the settings; it is stored already. */
    public static void changed(Context context) {
        if (!DrawerFolderLook.stored(HomePrefs.of(context).getAll())) {
            drop();
            return;
        }
        Launcher launcher = Launcher.getLauncher();
        boolean starting = launcher == null || !Launcher.homeBound();
        make((Application) context.getApplicationContext(), starting);
        // The launcher waits behind the settings with a drawer that is made: it has the look when the user is back
        if (!starting && sInstance.mHost != launcher) sInstance.begin(launcher);
    }

    private static void make(Application app, boolean starting) {
        if (sInstance != null) return;
        DrawerFolderStyles styles = new DrawerFolderStyles(app, starting);
        sInstance = styles;
        app.registerActivityLifecycleCallbacks(styles);
        styles.mPrefs.registerOnSharedPreferenceChangeListener(styles.mChanges);
        Launcher launcher = Launcher.getLauncher();
        if (launcher != null && launcher.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
            styles.front(launcher);
        }
    }

    private static void drop() {
        DrawerFolderStyles styles = sInstance;
        if (styles == null) return;
        sInstance = null;
        styles.mApp.unregisterActivityLifecycleCallbacks(styles);
        styles.mPrefs.unregisterOnSharedPreferenceChangeListener(styles.mChanges);
        styles.mHandler.removeCallbacksAndMessages(null);
        styles.undo();
    }

    // ---------------------------------------------------------------- the launcher comes and goes

    @Override
    public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle state) {
        if (!(activity instanceof Launcher)) return;
        mStarting = true;
        mReadySince = 0L;
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
        if (activity instanceof Launcher launcher) front(launcher);
    }

    private void front(Launcher launcher) {
        mFront = launcher;
        if (mHost != launcher) beginIn(SETTLE_MS);
    }

    @Override
    public void onActivityPaused(@NonNull Activity activity) {
        if (mFront != activity) return;
        mFront = null;
        mHandler.removeCallbacks(mBegin);
    }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
        if (mHost != activity) return;
        // Its views go with it
        mHost = null;
        mList = null;
        mPager = null;
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
    }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle state) {
    }

    private void beginIn(long delayMs) {
        mHandler.removeCallbacks(mBegin);
        mHandler.postDelayed(mBegin, delayMs);
    }

    private void beginWhenReady() {
        Launcher launcher = mFront;
        if (launcher == null || mHost == launcher) return;
        if (!Launcher.homeBound() || (mStarting && WindowUtil.isPipRebuildInProgress())) {
            mReadySince = 0L;
            beginIn(BUSY_MS);
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (mReadySince == 0L) mReadySince = now;
        long left = mStarting ? AFTER_START_MS - (now - mReadySince) : 0L;
        if (left > 0L) {
            beginIn(Math.min(left, BUSY_MS));
            return;
        }
        Looper.myQueue().addIdleHandler(() -> {
            // Anything may have happened since: another app in front, the look taken back
            if (sInstance == this && mFront == launcher && mHost != launcher) begin(launcher);
            return false;
        });
    }

    // ---------------------------------------------------------------- the drawer

    private void begin(Launcher launcher) {
        View drawer = launcher.mAppsCustomizeTabHost;
        if (drawer == null) return;
        mStarting = false;
        mHost = launcher;
        mList = drawer.findViewById(R.id.apps_vertical);
        mPager = drawer.findViewById(R.id.apps_customize_pane_content);
        if (mList != null) mList.setFolderStyle(mStyle);
        if (mPager != null) followPager(mPager);
        Log.i(TAG, "The drawer's folders have the chosen look");
    }

    private void undo() {
        AppsVerticalView list = mList;
        AppsCustomizePagedView pager = mPager;
        mHost = null;
        mList = null;
        mPager = null;
        if (list != null) list.setFolderStyle(null);
        if (pager == null) return;
        // As PagedView sets it itself
        pager.setOnHierarchyChangeListener(pager);
        for (int i = 0; i < pager.getChildCount(); i++) {
            ViewGroup icons = icons(pager.getChildAt(i));
            if (icons == null) continue;
            icons.setOnHierarchyChangeListener(null);
            // Nothing is stored any more: this is the usual look
            styleAll(icons);
        }
    }

    private void restyleSoon() {
        mHandler.removeCallbacks(mRestyle);
        mHandler.post(mRestyle);
    }

    private void restyle() {
        if (mList != null) mList.setFolderStyle(mStyle);
        if (mPager == null) return;
        for (int i = 0; i < mPager.getChildCount(); i++) {
            ViewGroup icons = icons(mPager.getChildAt(i));
            if (icons != null) styleAll(icons);
        }
    }

    /** The pager makes its pages and their icons anew after every change: each is looked at as it is added. */
    private void followPager(AppsCustomizePagedView pager) {
        pager.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override
            public void onChildViewAdded(View parent, View child) {
                pager.onChildViewAdded(parent, child);
                followPage(child);
            }

            @Override
            public void onChildViewRemoved(View parent, View child) {
                pager.onChildViewRemoved(parent, child);
            }
        });
        for (int i = 0; i < pager.getChildCount(); i++) followPage(pager.getChildAt(i));
    }

    private void followPage(View page) {
        ViewGroup icons = icons(page);
        if (icons == null) return;
        icons.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override
            public void onChildViewAdded(View parent, View child) {
                if (child instanceof PagedViewIcon icon) style(icon);
            }

            @Override
            public void onChildViewRemoved(View parent, View child) {
            }
        });
        styleAll(icons);
    }

    /** The views of the icons on a page of the pager, null for a page of widgets. */
    @Nullable
    private static ViewGroup icons(View page) {
        return page instanceof AppsCustomizeCellLayout cells ? cells.getShortcutsAndWidgets() : null;
    }

    private void styleAll(ViewGroup icons) {
        for (int i = 0; i < icons.getChildCount(); i++) {
            if (icons.getChildAt(i) instanceof PagedViewIcon icon) style(icon);
        }
    }

    // ---------------------------------------------------------------- one folder

    private void style(PagedViewIcon icon) {
        if (!(icon.getTag() instanceof DrawerFolderItem folder)) return;
        FolderLook look = DrawerFolderLook.of(mPrefs);
        if (mLook == null || mLook.layout != look.layout || !mLook.shape.equals(look.shape)) mLook = look;
        put(icon, folder, DrawerFolderLook.picture(mLook, folder).draw(icon.getContext()));
    }

    /** Gives a folder of the drawer this picture and the name as it is set; without a choice that is the usual name. */
    static void put(PagedViewIcon icon, DrawerFolderItem folder, Drawable picture) {
        SharedPreferences prefs = HomePrefs.of(icon.getContext());
        float icons = iconSp();
        icon.applyFolderLook(picture, folder.title, IconLabels.shown(prefs, true), icons, DrawerFolderLook.labelShown(prefs),
                DrawerFolderLook.textSp(prefs, icon.getResources(), icons), DrawerFolderLook.textColor(prefs));
    }

    /** The size of the names of the drawer's icons, whether they are shown or not. */
    private static float iconSp() {
        return LauncherAppState.getInstance().getDynamicGrid().getDeviceProfile().labelTextSizeSp();
    }
}
