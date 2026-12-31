package com.android.launcher66;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.PackageInfo;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import androidx.appcompat.view.ContextThemeWrapper;
import androidx.core.content.ContextCompat;

import com.fyt.skin.SkinUtils;
import com.syu.ipc.data.FinalCanbus;
import com.syu.util.CustomIcons;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class IconCache {
    private static final int INITIAL_ICON_CACHE_CAPACITY = 50;
    private static final String TAG = "Launcher.IconCache";
    private final HashMap<ComponentName, CacheEntry> mCache = new HashMap<>(50);
    /**
     * The activities whose own icon is an adaptive one, for {@link #isLegacy}: read while icons are bound on the main
     * thread, so apart from mCache, whose lock the loader holds while it reads an app's icon.
     */
    private final java.util.Set<ComponentName> mAdaptive = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final Context mContext;
    private final Bitmap mDefaultIcon;
    private int mIconDpi;
    private final PackageManager mPackageManager;
    /** Titles and icons kept between process starts; see AppIconDiskCache. */
    private final AppIconDiskCache mDiskCache;
    /** Whether mDiskCache knows the size icons are rendered at (see ensureDiskIconSizeLocked()). */
    private boolean mDiskIconSizeKnown;

    private static class CacheEntry {
        public Bitmap icon;
        public String title;

        private CacheEntry() {
        }

        /* synthetic */ CacheEntry(CacheEntry cacheEntry) {
            this();
        }
    }

    public IconCache(Context context) {
        this.mContext = context;
        this.mPackageManager = context.getPackageManager();
        this.mIconDpi = FinalCanbus.CAR_WeiChi2_ChangChengH2;
        this.mDefaultIcon = makeDefaultIcon();
        this.mDiskCache = AppIconDiskCache.get(context);
    }

    public Drawable getFullResDefaultActivityIcon() {
        return getFullResIcon(Resources.getSystem(), android.R.mipmap.sym_def_app_icon);
    }

    public Drawable getFullResIcon(Resources resources, int iconId) {
        Drawable d;
        try {
            d = resources.getDrawableForDensity(iconId, this.mIconDpi, new ContextThemeWrapper(this.mContext, R.style.AppTheme).getTheme());
        } catch (Resources.NotFoundException e) {
            d = null;
        }
        if (d != null) {
            return d;
        }
        Drawable d2 = getFullResDefaultActivityIcon();
        return d2;
    }

    public Drawable getFullResIcon(String packageName, int iconId) {
        Resources resources;
        try {
            resources = this.mPackageManager.getResourcesForApplication(packageName);
        } catch (PackageManager.NameNotFoundException e) {
            resources = null;
        }
        if (resources != null && iconId != 0) {
            return getFullResIcon(resources, iconId);
        }
        return getFullResDefaultActivityIcon();
    }

    public Drawable getFullResIcon(ResolveInfo info) {
        return getFullResIcon(info.activityInfo);
    }

    public Drawable getFullResIcon(ActivityInfo info) {
        Resources resources;
        int iconId;
        int resid = CustomIcons.getIcon(info);
        if (resid > 0) {
            return ContextCompat.getDrawable(this.mContext, resid);
        }
        try {
            resources = this.mPackageManager.getResourcesForApplication(info.applicationInfo);
        } catch (PackageManager.NameNotFoundException e) {
            resources = null;
        }
        if (resources != null && (iconId = info.getIconResource()) != 0) {
            return getFullResIcon(resources, iconId);
        }
        return getFullResDefaultActivityIcon();
    }

    private Bitmap makeDefaultIcon() {
        Drawable d = getFullResDefaultActivityIcon();
        Bitmap b = Bitmap.createBitmap(Math.max(d.getIntrinsicWidth(), 1), Math.max(d.getIntrinsicHeight(), 1), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        d.setBounds(0, 0, b.getWidth(), b.getHeight());
        d.draw(c);
        c.setBitmap(null);
        return b;
    }

    public void remove(ComponentName componentName) {
        synchronized (this.mCache) {
            this.mCache.remove(componentName);
        }
        if (componentName != null) this.mAdaptive.remove(componentName);
        this.mDiskCache.remove(componentName);
    }

    public void flush() {
        synchronized (this.mCache) {
            this.mCache.clear();
        }
        this.mDiskCache.clear();
    }

    public void flushInvalidIcons(DeviceProfile grid) {
        synchronized (this.mCache) {
            // The icon size may have changed with the grid: measure it again before the disk
            // cache hands out another icon.
            this.mDiskIconSizeKnown = false;
            Iterator<Map.Entry<ComponentName, CacheEntry>> it = this.mCache.entrySet().iterator();
            while (it.hasNext()) {
                CacheEntry e = it.next().getValue();
                // Icons are made at Utilities' texture size (Launcher.app_icon_size), not at
                // grid.iconSizePx: compared with that, every icon was thrown away each time the
                // launcher was created again.
                if (e.icon.getWidth() != Utilities.sIconTextureWidth
                        || e.icon.getHeight() != Utilities.sIconTextureHeight) {
                    it.remove();
                }
            }
        }
    }

    // Owned by one large cold load. Read offsets once for the pass and keep
    // instrumentation out of the map and allocator while drawing each icon.
    static final class DrawerPass {
        final IconLookupTimes lookupTimes = BuildConfig.DEBUG ? new IconLookupTimes() : null;
        private Canvas canvas;
        final Utilities.IconOffsets offsets = Utilities.IconOffsets.read(LauncherApplication.sApp.getResources());
        WorkspaceIcons shortcuts;
        int reused;
        int prepared;
        long metadata, lookup, render, insert;
        private long last = android.os.SystemClock.uptimeMillis();

        long elapsed() {
            long now = android.os.SystemClock.uptimeMillis();
            long duration = now - last;
            last = now;
            return duration;
        }

        void report(LoadTimes times) {
            times.put("appMetadata", metadata);
            times.put("iconLookup", lookup);
            times.put("iconRender", render);
            times.put("iconInsert", insert);
            if (lookupTimes != null) {
                lookupTimes.report(times, "icon");
                lookupTimes.reportRender(times);
            }
        }

        Bitmap render(Resources resources, Bitmap source) {
            // Same bounds, filter and offsets as the speculative worker. Check the
            // current grid on every use. The per-load canvas never retains the output.
            if (source.getWidth() == source.getHeight() && source.getDensity() != 0
                    && Utilities.usesFullSquare(source.getWidth()) && SkinUtils.getSkinResources().isDefaultRes()) {
                if (canvas == null) canvas = Utilities.iconCanvas();
                return Utilities.prepareSquareIcon(canvas, resources, source, offsets, lookupTimes);
            }
            return Utilities.createIconBitmap_minify(new BitmapDrawable(resources, source), offsets, lookupTimes);
        }
    }

    public void getTitleAndIcon(AppInfo application, ResolveInfo info, HashMap<Object, CharSequence> labelCache) {
        getTitleAndIcon(application, info, labelCache, null);
    }

    void getTitleAndIcon(AppInfo application, ResolveInfo info,
                         HashMap<Object, CharSequence> labelCache, DrawerPass pass) {
        IconLookupTimes trace = pass == null ? null : pass.lookupTimes;
        long start = trace == null ? 0 : System.nanoTime();
        synchronized (this.mCache) {
            if (trace != null) trace.memoryLock += System.nanoTime() - start;
            CacheEntry entry = cacheLocked(application.componentName, info, labelCache, null, trace);
            application.title = entry.title;
            int resource = CustomIcons.getIcon(info.activityInfo);
            application.setIconResid(resource);
            long reuseStart = trace == null ? 0 : System.nanoTime();
            Bitmap reusable = pass == null || pass.shortcuts == null ? null
                    : pass.shortcuts.take(application.componentName, info.activityInfo.applicationInfo,
                            entry.icon, resource, mDiskCache);
            if (reusable != null) {
                pass.reused++;
            } else if (pass != null) {
                reusable = preparedIcon(application.componentName, info.activityInfo, entry.icon, resource, pass.offsets);
                if (reusable != null) pass.prepared++;
            }
            if (trace != null) trace.reuse += System.nanoTime() - reuseStart;
            if (pass != null) pass.lookup += pass.elapsed();
            if (reusable != null) {
                application.iconBitmap = reusable;
            } else if (pass != null && resource == 0) {
                application.iconBitmap = pass.render(mContext.getResources(), entry.icon);
            } else {
                long customStart = trace == null ? 0 : System.nanoTime();
                application.iconBitmap = renderIcon(entry.icon, resource, null);
                if (trace != null) trace.custom += System.nanoTime() - customStart;
            }
            if (pass != null) pass.render += pass.elapsed();
        }
    }

    /**
     * The title this launcher already has for the activity (in memory, no disk, no package
     * manager), or null if the app list has not been loaded with it.
     */
    public String getCachedTitle(ComponentName componentName) {
        synchronized (this.mCache) {
            CacheEntry entry = this.mCache.get(componentName);
            return entry != null ? entry.title : null;
        }
    }

    /**
     * Whether the app's own icon is a legacy picture, from memory only (any thread); true for an activity whose icon
     * this cache has not loaded, such as a shortcut's own picture: it is not an adaptive icon the launcher drew.
     */
    public boolean isLegacy(ComponentName componentName) {
        return componentName == null || !this.mAdaptive.contains(componentName);
    }

    public Bitmap getIcon(Intent intent) {
        Bitmap bitmap;
        synchronized (this.mCache) {
            ResolveInfo resolveInfo = getReolveInfo(intent);
            ComponentName component = intent.getComponent();
            if (resolveInfo == null || component == null) {
                bitmap = this.mDefaultIcon;
            } else {
                CacheEntry entry = cacheLocked(component, resolveInfo, null);
                bitmap = renderIcon(entry.icon, resolveInfo.activityInfo);
            }
        }
        return bitmap;
    }

    public ResolveInfo getReolveInfo(Intent intent) {
        return this.mPackageManager.resolveActivity(intent, 0);
    }

    public Bitmap getIcon(ComponentName component, ResolveInfo resolveInfo, HashMap<Object, CharSequence> labelCache) {
        return getIcon(component, resolveInfo, labelCache, null, null);
    }

    Bitmap getIcon(ComponentName component, ResolveInfo resolveInfo, HashMap<Object, CharSequence> labelCache,
                   PackageInfo installed, WorkspaceIcons pass) {
        Bitmap bitmap;
        IconLookupTimes trace = pass == null ? null : pass.lookupTimes;
        long start = trace == null ? 0 : System.nanoTime();
        synchronized (this.mCache) {
            if (trace != null) trace.memoryLock += System.nanoTime() - start;
            if (resolveInfo == null || component == null) {
                bitmap = null;
            } else {
                if (installed != null && resolveInfo.activityInfo != null && !mCache.containsKey(component)) {
                    mDiskCache.noteInstall(resolveInfo.activityInfo.applicationInfo, installed);
                }
                if (pass != null) pass.mark("shortcutPackage");
                CacheEntry entry = cacheLocked(component, resolveInfo, labelCache, pass, trace);
                int resource = CustomIcons.getIcon(resolveInfo.activityInfo);
                long reuseStart = trace == null ? 0 : System.nanoTime();
                Utilities.IconOffsets offsets = pass == null ? null : pass.currentOffsets();
                bitmap = offsets == null ? null : preparedIcon(component, resolveInfo.activityInfo, entry.icon,
                        resource, offsets);
                if (trace != null) trace.reuse += System.nanoTime() - reuseStart;
                if (pass != null) {
                    if (bitmap != null) pass.prepared++;
                    pass.mark("shortcutLookup");
                }
                long cpu = trace == null ? -1 : StartupTiming.cpuMillis();
                if (bitmap == null) bitmap = renderIcon(entry.icon, resource, offsets);
                if (pass != null) {
                    if (offsets != null) pass.remember(component, entry.icon, bitmap, resource);
                    if (trace != null) trace.shortcutRenderCpu += StartupTiming.cpuMillis() - cpu;
                    pass.mark("shortcutRender");
                }
            }
        }
        return bitmap;
    }

    public boolean isDefaultIcon(Bitmap icon) {
        return this.mDefaultIcon == icon;
    }

    /** Bar worker only. A hit avoids opening the other app's resources before the drawer is bound. */
    Bitmap cachedBarIcon(ComponentName component, ActivityInfo activity) {
        Bitmap icon = mDiskCache.getIcon(component, activity.applicationInfo);
        return icon == null ? null : renderIcon(icon, activity);
    }

    private Bitmap preparedIcon(ComponentName name, ActivityInfo activity, Bitmap source, int resource,
                                Utilities.IconOffsets offsets) {
        if (resource != 0 || activity == null) return null;
        Bitmap prepared = mDiskCache.takePrepared(name, activity.applicationInfo, source, offsets);
        return prepared != null && SkinUtils.getSkinResources().isDefaultRes() ? prepared : null;
    }

    private Bitmap renderIcon(Bitmap icon, ActivityInfo activity) {
        return renderIcon(icon, CustomIcons.getIcon(activity), null);
    }

    private Bitmap renderIcon(Bitmap icon, int resid, Utilities.IconOffsets offsets) {
        return resid != 0 ? Utilities.createIconBitmap_enlarge(SkinUtils.getDrawable(resid))
                : Utilities.createIconBitmap_minify(new BitmapDrawable(mContext.getResources(), icon), offsets);
    }

    private CacheEntry cacheLocked(ComponentName componentName, ResolveInfo info, HashMap<Object, CharSequence> labelCache) {
        return cacheLocked(componentName, info, labelCache, null, null);
    }

    private CacheEntry cacheLocked(ComponentName componentName, ResolveInfo info,
                                   HashMap<Object, CharSequence> labelCache, WorkspaceIcons pass,
                                   IconLookupTimes trace) {
        CacheEntry entry = this.mCache.get(componentName);
        if (entry == null) {
            entry = new CacheEntry(null);
            this.mCache.put(componentName, entry);
            // Title and icon come from the disk cache while the app's APK is unchanged; otherwise
            // (and the first time) they are read from the APK as before, and then remembered.
            ApplicationInfo appInfo = info.activityInfo != null ? info.activityInfo.applicationInfo : null;
            ensureDiskIconSizeLocked();
            long diskStart = trace == null ? 0 : System.nanoTime();
            AppIconDiskCache.CachedIcon cached = mDiskCache.getCachedIcon(componentName, appInfo, trace);
            if (trace != null) trace.disk += System.nanoTime() - diskStart;
            if (pass != null) pass.mark("shortcutLookup");
            ComponentName key = LauncherModel.getComponentNameFromResolveInfo(info);
            CharSequence known = labelCache == null ? null : labelCache.get(key);
            // The icon read already validated the install and locale. A title
            // can still be valid on its own after the grid size changed.
            String title = known != null ? known.toString()
                    : cached != null ? cached.title() : mDiskCache.getTitle(componentName, appInfo);
            if (pass != null) pass.mark("shortcutLabelCache");
            if (title == null) {
                CharSequence loaded = info.loadLabel(mPackageManager);
                title = loaded == null ? info.activityInfo.name : loaded.toString();
                if (pass != null) pass.mark("shortcutLabelPm");
            }
            entry.title = title;
            if (labelCache != null && known == null) labelCache.put(key, entry.title);
            if (pass != null) pass.mark("shortcutLabel");
            boolean legacy;
            if (cached != null) {
                entry.icon = cached.bitmap();
                legacy = cached.legacy();
            } else {
                Drawable full = getFullResIcon(info);
                // Known only here: the rendered icon of an adaptive one is a picture in the system's outline
                legacy = !(full instanceof AdaptiveIconDrawable);
                entry.icon = Utilities.createIconBitmap(full, this.mContext);
            }
            if (legacy) this.mAdaptive.remove(componentName);
            else this.mAdaptive.add(componentName);
            if (cached == null || !entry.title.equals(cached.title())) {
                mDiskCache.putTitleAndIcon(componentName, appInfo, entry.title, entry.icon, legacy);
            }
        } else if (pass != null && labelCache != null && entry.title != null) {
            // A previous bind may already have populated memory. Keep the
            // loader from reopening the APK for that same activity label.
            labelCache.putIfAbsent(LauncherModel.getComponentNameFromResolveInfo(info), entry.title);
        }
        return entry;
    }

    /**
     * Tells the disk cache the size icons are rendered at, measured on the default icon, so an icon
     * of another size (after a grid change) is never taken from disk. Called under mCache.
     */
    private void ensureDiskIconSizeLocked() {
        if (this.mDiskIconSizeKnown) {
            return;
        }
        this.mDiskIconSizeKnown = true;
        try {
            Bitmap probe = Utilities.createIconBitmap(getFullResDefaultActivityIcon(), this.mContext);
            this.mDiskCache.setIconSize(probe.getWidth(), probe.getHeight());
        } catch (RuntimeException e) {
            this.mDiskCache.setIconSize(0, 0); // size unknown: no icon from disk
        }
    }

    /**
     * Puts the titles the disk cache still has for these activities into labelCache, keyed as
     * LauncherModel.ShortcutNameComparator reads it, so sorting the app list does not open every
     * APK for its label: 1.4-2.4 s at a cold start, 12.6 s during the boot-time freeze.
     */
    public void prefillLabels(List<ResolveInfo> infos, HashMap<Object, CharSequence> labelCache) {
        if (infos == null || labelCache == null) {
            return;
        }
        for (ResolveInfo info : infos) {
            if (info == null || info.activityInfo == null) {
                continue;
            }
            ComponentName key = LauncherModel.getComponentNameFromResolveInfo(info);
            if (labelCache.containsKey(key)) {
                continue;
            }
            String title = this.mDiskCache.getTitle(key, info.activityInfo.applicationInfo);
            if (title != null) {
                labelCache.put(key, title.trim());
            }
        }
    }

    /** Install time kept for this activity's app, or -1 if the disk cache does not know it. */
    public long getCachedFirstInstallTime(ComponentName componentName, ApplicationInfo appInfo) {
        return this.mDiskCache.getFirstInstallTime(componentName, appInfo);
    }

    public void putFirstInstallTime(ComponentName componentName, ApplicationInfo appInfo, long firstInstallTime) {
        this.mDiskCache.putFirstInstallTime(componentName, appInfo, firstInstallTime);
    }

    /** A load of the app list starts: the disk cache asks the package manager afresh. */
    public void beginLoad() {
        this.mDiskCache.beginLoad();
    }

    void preferWorkspaceIcons(List<ComponentName> reversed) {
        mDiskCache.preferWorkspaceIcons(reversed);
    }

    void readingWorkspace(boolean reading) {
        mDiskCache.readingWorkspace(reading);
    }

    void startDrawerReaderBeforeSort() {
        Runnable assist = mDiskCache.assistBeforeSort(true, Runtime.getRuntime().availableProcessors());
        if (assist != null) {
            startDrawerReader(assist);
            if (com.android.launcher66.BuildConfig.DEBUG) android.util.Log.d(TAG, "Drawer PNG helper before sort");
        }
    }

    private static void startDrawerReader(Runnable assist) {
        try {
            Thread worker = new Thread(assist, "DrawerPngDecode");
            worker.setPriority(Thread.NORM_PRIORITY - 1);
            worker.start();
        } catch (RuntimeException unavailable) {
            android.util.Log.w(TAG, "Continuing with the existing icon decoder", unavailable);
        }
    }

    AppIconDiskCache.DrawerTail warmDrawerFromEnd(List<ResolveInfo> sorted, boolean frameSeen) {
        Runnable assist = mDiskCache.warmDrawerFromEnd(sorted, frameSeen,
                Runtime.getRuntime().availableProcessors());
        if (assist != null) startDrawerReader(assist);
        return mDiskCache.scheduleDrawerTail(sorted, frameSeen);
    }

    DrawerLabelKeys takeLabelKeys() {
        return mDiskCache.takeLabelKeys();
    }

    void stopPreloadingIcons() {
        mDiskCache.stopPreloadingIcons();
    }

    void primeInstallStamps(List<ResolveInfo> apps, Map<String, PackageInfo> installed, int iconGeneration) {
        mDiskCache.primeInstallStamps(apps, installed, iconGeneration);
    }

    /** Forgets disk entries of activities that are no longer in the app list. */
    public void retainDiskEntries(List<ResolveInfo> infos) {
        if (infos == null) {
            return;
        }
        List<ComponentName> components = new ArrayList<>(infos.size());
        for (ResolveInfo info : infos) {
            if (info != null && info.activityInfo != null) {
                components.add(LauncherModel.getComponentNameFromResolveInfo(info));
            }
        }
        this.mDiskCache.retainOnly(components);
    }

    /** Why the disk cache missed and was written since the last call, for the log; empty for nothing. */
    public String takeDiskCacheNotes() {
        return mDiskCache.takeNotes();
    }

    public HashMap<ComponentName, Bitmap> getAllIcons() {
        HashMap<ComponentName, Bitmap> set;
        synchronized (this.mCache) {
            set = new HashMap<>();
            for (ComponentName cn2 : this.mCache.keySet()) {
                CacheEntry e = this.mCache.get(cn2);
                set.put(cn2, e.icon);
            }
        }
        return set;
    }
}
