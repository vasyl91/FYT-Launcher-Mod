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

    public void getTitleAndIcon(AppInfo application, ResolveInfo info, HashMap<Object, CharSequence> labelCache) {
        synchronized (this.mCache) {
            CacheEntry entry = cacheLocked(application.componentName, info, labelCache);
            application.title = entry.title;
            application.iconBitmap = renderIcon(entry.icon, info.activityInfo);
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
        return getIcon(component, resolveInfo, labelCache, null);
    }

    Bitmap getIcon(ComponentName component, ResolveInfo resolveInfo, HashMap<Object, CharSequence> labelCache,
                   PackageInfo installed) {
        Bitmap bitmap;
        synchronized (this.mCache) {
            if (resolveInfo == null || component == null) {
                bitmap = null;
            } else {
                if (installed != null && resolveInfo.activityInfo != null && !mCache.containsKey(component)) {
                    mDiskCache.noteInstall(resolveInfo.activityInfo.applicationInfo, installed);
                }
                CacheEntry entry = cacheLocked(component, resolveInfo, labelCache);
                bitmap = renderIcon(entry.icon, resolveInfo.activityInfo);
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

    private Bitmap renderIcon(Bitmap icon, ActivityInfo activity) {
        SkinUtils.getResources();
        int resid = CustomIcons.getIcon(activity);
        return resid != 0 ? Utilities.createIconBitmap_enlarge(SkinUtils.getDrawable(resid))
                : Utilities.createIconBitmap_minify(new BitmapDrawable(mContext.getResources(), icon));
    }

    private CacheEntry cacheLocked(ComponentName componentName, ResolveInfo info, HashMap<Object, CharSequence> labelCache) {
        CacheEntry entry = this.mCache.get(componentName);
        if (entry == null) {
            entry = new CacheEntry(null);
            this.mCache.put(componentName, entry);
            // Title and icon come from the disk cache while the app's APK is unchanged; otherwise
            // (and the first time) they are read from the APK as before, and then remembered.
            ApplicationInfo appInfo = info.activityInfo != null ? info.activityInfo.applicationInfo : null;
            ComponentName key = LauncherModel.getComponentNameFromResolveInfo(info);
            if (labelCache != null && labelCache.containsKey(key)) {
                entry.title = labelCache.get(key).toString();
            } else {
                String cachedTitle = this.mDiskCache.getTitle(componentName, appInfo);
                entry.title = cachedTitle != null ? cachedTitle : info.loadLabel(this.mPackageManager).toString();
                if (labelCache != null) {
                    labelCache.put(key, entry.title);
                }
            }
            if (entry.title == null) {
                entry.title = info.activityInfo.name;
            }
            ensureDiskIconSizeLocked();
            Bitmap cachedIcon = this.mDiskCache.getIcon(componentName, appInfo);
            boolean legacy;
            if (cachedIcon != null) {
                entry.icon = cachedIcon;
                legacy = this.mDiskCache.isLegacy(componentName, appInfo, true);
            } else {
                Drawable full = getFullResIcon(info);
                // Known only here: the rendered icon of an adaptive one is a picture in the system's outline
                legacy = !(full instanceof AdaptiveIconDrawable);
                entry.icon = Utilities.createIconBitmap(full, this.mContext);
            }
            if (legacy) this.mAdaptive.remove(componentName);
            else this.mAdaptive.add(componentName);
            this.mDiskCache.putTitleAndIcon(componentName, appInfo, entry.title, entry.icon, legacy);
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

    void stopPreloadingIcons() {
        mDiskCache.stopPreloadingIcons();
    }

    void primeInstallStamps(List<ResolveInfo> apps, Map<String, PackageInfo> installed) {
        mDiskCache.primeInstallStamps(apps, installed);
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
