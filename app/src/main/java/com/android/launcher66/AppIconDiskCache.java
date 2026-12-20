package com.android.launcher66;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.Looper;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Titles, launcher-rendered icons and install times of launcher activities, kept on disk between
 * process starts.
 *
 * Building the all-apps list opens every app's APK twice, once for the label (the sort) and once
 * for the icon: 3-5 s at a cold start, and 12-14 s when that start overlaps the boot-time freeze,
 * during which system_server hashes the APEX files and the disk is saturated (captures
 * 29-09-2026 20:51 and 21:40). With this cache a start only reads what changed.
 *
 * An entry is used only while its app is the same install (the package manager's last update
 * time, version code and APK path, so the launcher never touches another app's APK to know; the
 * launcher's own APK is stamped by its size and modification time), and only while the header
 * matches: the
 * launcher's own APK (icon code and resources) and the locale (titles). An icon is also used only
 * at the current icon size. Anything else is a miss, and a miss runs the old code.
 *
 * Thread-safe. The file is read on first use and written from a background thread, a few seconds
 * after the last change.
 */
final class AppIconDiskCache {

    private static final String TAG = "Launcher.IconDiskCache";
    private static final String FILE_NAME = "app_icon_cache.bin";
    private static final int MAGIC = 0x4C364943; // "L6IC"
    /** 3 since 2026-12-14: each icon says whether the app's own icon was a legacy (not adaptive) one. */
    private static final int FORMAT = 3;
    private static final long SAVE_DELAY_MS = 3000L;

    private static AppIconDiskCache sInstance;

    static synchronized AppIconDiskCache get(Context context) {
        if (sInstance == null) {
            sInstance = new AppIconDiskCache(context.getApplicationContext() != null
                    ? context.getApplicationContext() : context);
        }
        return sInstance;
    }

    private static final class Entry {
        String apkStamp;
        String title;
        long firstInstallTime = -1L;
        int iconWidth;
        int iconHeight;
        int iconDensity;
        /** Compressed icon, from the file or from the last save; null until then. */
        byte[] png;
        /** The icon as rendered or decoded in this process. */
        Bitmap icon;
        /** Whether the icon was drawn from a legacy picture, not an AdaptiveIconDrawable (see LegacyIcons). */
        boolean legacy;
    }

    private final Context mContext;
    /** Taken on first use: getFilesDir() checks the directory on disk each time. */
    private File mFile;
    private final Map<String, Entry> mEntries = new HashMap<>();
    /** Why entries missed and were written, for the app list's log line (guarded by this cache's lock). */
    private final IconCacheNotes mNotes = new IconCacheNotes();
    private final ScheduledExecutorService mSaver = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "IconDiskCacheSave");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private boolean mLoaded;
    private volatile boolean mDrawerIconsStarted;
    /** clear() came before the file was read: what it holds is dropped once it is read. */
    private boolean mDropOnLoad;
    private boolean mDirty;
    private boolean mSaveScheduled;
    private String mLauncherStamp = "";
    private String mLocale = "";
    /** Current size of the icons IconCache renders; 0 = not known yet (then icons are not used). */
    private int mIconWidth;
    private int mIconHeight;

    /** The package manager's stamp per package, for the load in progress; "" for an unknown one. */
    private final ConcurrentHashMap<String, String> mForeignStamps = new ConcurrentHashMap<>();

    AppIconDiskCache(Context context) {
        mContext = context;
    }

    private synchronized File file() {
        if (mFile == null) {
            mFile = new File(mContext.getFilesDir(), FILE_NAME);
        }
        return mFile;
    }

    /**
     * The wallpaper-only home can still be visible for several seconds after unlock. Use the
     * cache's worker to read and decode the previous list then. Nothing is returned to a caller
     * until getIcon checks the current install and grid size as usual.
     */
    void preloadAfterUnlock() {
        mSaver.execute(() -> {
            long start = System.nanoTime();
            try {
                long budget = Math.min(32L << 20, Runtime.getRuntime().maxMemory() / 8);
                int count = warmIcons(budget);
                Log.d(TAG, "Preloaded " + count + " icons after unlock in "
                        + (System.nanoTime() - start) / 1_000_000L + " ms");
            } catch (RuntimeException e) {
                Log.w(TAG, "Could not preload icons, loading on demand", e);
            }
        });
    }

    int warmIcons(long budget) {
        List<Entry> entries;
        synchronized (this) {
            if (mDrawerIconsStarted) return 0;
            ensureLoadedLocked();
            entries = new ArrayList<>(mEntries.values());
        }
        int count = 0;
        for (Entry e : entries) {
            byte[] png;
            synchronized (this) {
                if (mDrawerIconsStarted) break;
                png = e.png;
                if (png == null || e.icon != null || e.iconWidth <= 0 || e.iconHeight <= 0
                        || e.iconWidth > budget / 4 / e.iconHeight) continue;
                if (mIconWidth > 0 && (e.iconWidth != mIconWidth || e.iconHeight != mIconHeight)) continue;
            }
            // The workspace can start at any point. Never hold its cache lock while decoding.
            Bitmap decoded = BitmapFactory.decodeByteArray(png, 0, png.length);
            if (decoded == null) continue;
            synchronized (this) {
                if (e.png != png || e.icon != null || decoded.getWidth() != e.iconWidth
                        || decoded.getHeight() != e.iconHeight) continue;
                decoded.setDensity(e.iconDensity);
                e.icon = decoded;
                budget -= decoded.getAllocationByteCount();
                count++;
            }
        }
        return count;
    }

    // =========================================================================================
    // Queries -- all return "unknown" for a missing or stale entry
    // =========================================================================================

    synchronized String getTitle(ComponentName cn, ApplicationInfo ai) {
        Entry e = validEntry(cn, ai);
        return e != null ? e.title : null;
    }

    synchronized Bitmap getIcon(ComponentName cn, ApplicationInfo ai) {
        Entry e = validEntry(cn, ai, true);
        if (e == null) {
            return null;
        }
        if (e.icon == null && e.png == null) {
            // An entry made for its install time or its name only (putFirstInstallTime): it never had an icon
            mNotes.note(IconCacheNotes.Reason.NO_ICON, cn.flattenToShortString());
            return null;
        }
        if (mIconWidth <= 0 || e.iconWidth != mIconWidth || e.iconHeight != mIconHeight) {
            if (mIconWidth > 0) mNotes.note(IconCacheNotes.Reason.OTHER_SIZE, cn.flattenToShortString());
            return null;
        }
        if (e.icon == null && e.png != null) {
            long start = System.nanoTime();
            Bitmap decoded = BitmapFactory.decodeByteArray(e.png, 0, e.png.length);
            mNotes.onDemandDecode(System.nanoTime() - start);
            if (decoded == null || decoded.getWidth() != e.iconWidth || decoded.getHeight() != e.iconHeight) {
                mNotes.note(IconCacheNotes.Reason.UNREADABLE, cn.flattenToShortString());
                return null;
            }
            decoded.setDensity(e.iconDensity);
            e.icon = decoded;
        }
        return e.icon;
    }

    /**
     * Whether the icon {@link #getIcon} gives was drawn from a legacy picture; {@code unknown} when there is no such
     * icon. A rendered icon no longer shows it: an adaptive one is drawn in the system's outline.
     */
    synchronized boolean isLegacy(ComponentName cn, ApplicationInfo ai, boolean unknown) {
        Entry e = validEntry(cn, ai);
        return e == null || (e.icon == null && e.png == null) ? unknown : e.legacy;
    }

    /** -1 when unknown. */
    synchronized long getFirstInstallTime(ComponentName cn, ApplicationInfo ai) {
        Entry e = validEntry(cn, ai);
        return e != null ? e.firstInstallTime : -1L;
    }

    // =========================================================================================
    // Updates
    // =========================================================================================

    synchronized void putTitleAndIcon(ComponentName cn, ApplicationInfo ai, String title, Bitmap icon,
            boolean legacy) {
        Entry e = entryForUpdate(cn, ai);
        if (e == null) {
            return;
        }
        boolean changed = false;
        if (title != null && !title.equals(e.title)) {
            e.title = title;
            changed = true;
            mNotes.note(IconCacheNotes.Reason.NEW_TITLE, cn.flattenToShortString());
        }
        if (icon != null && icon != e.icon) {
            mNotes.note(IconCacheNotes.Reason.NEW_ICON, cn.flattenToShortString());
            e.icon = icon;
            e.png = null; // re-encoded on the next save
            e.iconWidth = icon.getWidth();
            e.iconHeight = icon.getHeight();
            e.iconDensity = icon.getDensity();
            changed = true;
        }
        if (icon != null && e.legacy != legacy) {
            e.legacy = legacy;
            changed = true;
            mNotes.note(IconCacheNotes.Reason.NEW_LEGACY, cn.flattenToShortString());
        }
        if (changed) {
            markDirty();
        }
    }

    synchronized void putFirstInstallTime(ComponentName cn, ApplicationInfo ai, long firstInstallTime) {
        Entry e = entryForUpdate(cn, ai);
        if (e != null && e.firstInstallTime != firstInstallTime) {
            e.firstInstallTime = firstInstallTime;
            markDirty();
            mNotes.note(IconCacheNotes.Reason.NEW_INSTALL_TIME, cn.flattenToShortString());
        }
    }

    /** Why the cache missed and why it was written since the last call (IconCacheNotes); empty for nothing. */
    synchronized String takeNotes() {
        return mNotes.takeReport();
    }

    /** The size IconCache renders icons at; icons of another size are misses from now on. */
    synchronized void setIconSize(int width, int height) {
        mIconWidth = width;
        mIconHeight = height;
    }

    synchronized void remove(ComponentName cn) {
        ensureLoadedLocked();
        if (cn != null && mEntries.remove(cn.flattenToString()) != null) {
            markDirty();
        }
    }

    /**
     * Forgets every entry. Before the file is read this reads nothing (it may run on the main thread, where StrictMode
     * forbids it): the entries are dropped once the file is read.
     */
    synchronized void clear() {
        if (!mLoaded) {
            mDropOnLoad = true;
            return;
        }
        if (!mEntries.isEmpty()) {
            mEntries.clear();
            markDirty();
        }
    }

    /** Drops entries of activities that are no longer in the launcher's app list. */
    synchronized void retainOnly(Collection<ComponentName> components) {
        ensureLoadedLocked();
        Set<String> keep = new HashSet<>();
        for (ComponentName cn : components) {
            if (cn != null) {
                keep.add(cn.flattenToString());
            }
        }
        boolean removed = false;
        for (Iterator<String> it = mEntries.keySet().iterator(); it.hasNext(); ) {
            if (!keep.contains(it.next())) {
                it.remove();
                removed = true;
            }
        }
        if (removed) {
            markDirty();
        }
    }

    // =========================================================================================
    // Internals
    // =========================================================================================

    private Entry validEntry(ComponentName cn, ApplicationInfo ai) {
        return validEntry(cn, ai, false);
    }

    /** The entry if it is for this install of the app; a miss is noted when {@code note} (IconCacheNotes). */
    private Entry validEntry(ComponentName cn, ApplicationInfo ai, boolean note) {
        ensureLoadedLocked();
        if (cn == null) {
            return null;
        }
        Entry e = mEntries.get(cn.flattenToString());
        if (e == null) {
            if (note) mNotes.note(IconCacheNotes.Reason.NO_ENTRY, cn.flattenToShortString());
            return null;
        }
        String stamp = apkStamp(ai);
        if (stamp != null && stamp.equals(e.apkStamp)) {
            return e;
        }
        if (note && stamp != null) mNotes.note(IconCacheNotes.Reason.OTHER_INSTALL, cn.flattenToShortString());
        return null;
    }

    /** The entry to write into: a stale one (other APK) starts over. Null if uncacheable. */
    private Entry entryForUpdate(ComponentName cn, ApplicationInfo ai) {
        ensureLoadedLocked();
        String stamp = apkStamp(ai);
        if (cn == null || stamp == null) {
            return null;
        }
        String key = cn.flattenToString();
        Entry e = mEntries.get(key);
        if (e == null || !stamp.equals(e.apkStamp)) {
            e = new Entry();
            e.apkStamp = stamp;
            mEntries.put(key, e);
        }
        return e;
    }

    /**
     * What identifies the install of an app. For another app: the package manager's last update
     * time and version code, and the APK's path. They change with every update or reinstall, and
     * need no access to the APK itself: stat'ing the files of apps in /odm/app made the launcher's
     * loader thread the subject of SELinux denials (vendor_file getattr). The answer is remembered
     * per package for one load of the app list (beginLoad()). The package manager is not asked on
     * the main thread: there a package not seen in this load is simply a miss, so nothing is
     * cached for it. Null (no caching) when the package manager does not know the app.
     */
    private String apkStamp(ApplicationInfo ai) {
        if (ai == null || ai.sourceDir == null) {
            return null;
        }
        if (ai.packageName == null || ai.packageName.equals(mContext.getPackageName())) {
            return fileStamp(ai);
        }
        String known = mForeignStamps.get(ai.packageName);
        if (known != null && known.isEmpty()) return null;
        // The bar worker may already see a replacement while the drawer still holds the old path.
        if (known != null && known.endsWith(":" + ai.sourceDir)) return known;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return null;
        }
        String stamp = "";
        try {
            PackageInfo pi = mContext.getPackageManager().getPackageInfo(ai.packageName, 0);
            if (pi.applicationInfo != null && !ai.sourceDir.equals(pi.applicationInfo.sourceDir)) {
                return null;
            }
            stamp = installStamp(ai, pi);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            Log.w(TAG, "no package info for " + ai.packageName + ": " + e);
        }
        mForeignStamps.put(ai.packageName, stamp);
        return stamp.isEmpty() ? null : stamp;
    }

    /** Returns true for a matching external install. The launcher itself keeps its file stamp. */
    boolean noteInstall(ApplicationInfo ai, PackageInfo pi) {
        if (ai == null || ai.packageName == null || !ai.packageName.equals(pi.packageName)
                || ai.packageName.equals(mContext.getPackageName()) || ai.sourceDir == null
                || pi.applicationInfo == null || !ai.sourceDir.equals(pi.applicationInfo.sourceDir)) return false;
        mForeignStamps.put(ai.packageName, installStamp(ai, pi));
        return true;
    }

    private static String installStamp(ApplicationInfo ai, PackageInfo pi) {
        long code = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        return pi.lastUpdateTime + ":" + code + ":" + ai.sourceDir;
    }

    /** Starts a load of the app list: what the package manager said before may be out of date. */
    void beginLoad() {
        mForeignStamps.clear();
    }

    /** The worker can keep decoding through the package queries and label sort, up to the icon loop. */
    void stopPreloadingIcons() {
        mDrawerIconsStarted = true;
    }

    /**
     * The drawer needs a fresh install stamp for nearly every title. One PackageManager query
     * replaces a binder round trip per package on a large list. Keep only matching launcher
     * packages. Missing or changed paths still take the individual lookup in apkStamp().
     */
    static Map<String, PackageInfo> readInstalls(PackageManager manager) {
        Map<String, PackageInfo> installed = new HashMap<>();
        try {
            for (PackageInfo pi : manager.getInstalledPackages(0)) {
                if (pi != null) installed.put(pi.packageName, pi);
            }
        } catch (RuntimeException e) {
            installed.clear();
            Log.w(TAG, "Cannot read install stamps together, checking packages individually", e);
        }
        return installed;
    }

    /** Apply only after a fresh launcher query. New packages and replacement paths miss as usual. */
    void primeInstallStamps(List<ResolveInfo> apps, Map<String, PackageInfo> installed) {
        try {
            for (ResolveInfo app : apps) {
                if (app == null || app.activityInfo == null) continue;
                ApplicationInfo ai = app.activityInfo.applicationInfo;
                PackageInfo pi = ai == null ? null : installed.get(ai.packageName);
                if (pi == null || !noteInstall(ai, pi)) continue;
                // AppInfo would ask again for every missing time, including each launcher alias.
                if (app.activityInfo.name == null || !ai.packageName.equals(app.activityInfo.packageName)) continue;
                ComponentName cn = new ComponentName(ai.packageName, app.activityInfo.name);
                if (getFirstInstallTime(cn, ai) < 0 && pi.firstInstallTime >= 0) {
                    putFirstInstallTime(cn, ai, pi.firstInstallTime);
                }
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot apply install stamps, checking packages individually", e);
        }
    }

    /** Size and modification time of the APK: both change with every update or reinstall. */
    private static String fileStamp(ApplicationInfo ai) {
        File apk = new File(ai.sourceDir);
        long length = apk.length();
        if (length <= 0L) {
            return null; // unreadable: do not cache
        }
        return length + ":" + apk.lastModified();
    }

    private String currentLauncherStamp() {
        ApplicationInfo own = mContext.getApplicationInfo();
        String stamp = own != null && own.sourceDir != null ? fileStamp(own) : null;
        return stamp != null ? stamp : "";
    }

    private String currentLocale() {
        try {
            return mContext.getResources().getConfiguration().getLocales().get(0).toLanguageTag();
        } catch (RuntimeException e) {
            return Locale.getDefault().toLanguageTag();
        }
    }

    private void ensureLoadedLocked() {
        if (mLoaded) {
            return;
        }
        mLoaded = true;
        mLauncherStamp = currentLauncherStamp();
        mLocale = currentLocale();
        long start = System.nanoTime();
        int count = 0;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file())))) {
            if (in.readInt() != MAGIC || in.readInt() != FORMAT) {
                return;
            }
            String launcherStamp = in.readUTF();
            String locale = in.readUTF();
            if (!mLauncherStamp.equals(launcherStamp)) {
                Log.i(TAG, "launcher changed, cache dropped");
                mDirty = true;
                return;
            }
            boolean keepTitles = mLocale.equals(locale);
            count = in.readInt();
            for (int i = 0; i < count; i++) {
                String key = in.readUTF();
                Entry e = new Entry();
                e.apkStamp = in.readUTF();
                String title = in.readBoolean() ? in.readUTF() : null;
                e.title = keepTitles ? title : null;
                e.firstInstallTime = in.readLong();
                e.iconWidth = in.readInt();
                e.iconHeight = in.readInt();
                e.iconDensity = in.readInt();
                e.legacy = in.readBoolean();
                int pngLength = in.readInt();
                if (pngLength > 0) {
                    e.png = new byte[pngLength];
                    in.readFully(e.png);
                }
                mEntries.put(key, e);
            }
            if (!keepTitles) {
                mDirty = true;
            }
        } catch (IOException | RuntimeException e) {
            if (file().exists()) {
                Log.w(TAG, "cache unreadable, starting empty", e);
            }
            mEntries.clear();
        } finally {
            Log.d(TAG, "loaded " + mEntries.size() + " of " + count + " entries in "
                    + (System.nanoTime() - start) / 1_000_000L + " ms");
            if (mDropOnLoad) {
                mDropOnLoad = false;
                Log.i(TAG, "dropped as it was read: the icons were thrown away before");
                if (!mEntries.isEmpty()) {
                    mEntries.clear();
                    markDirty();
                }
            }
        }
    }

    private void markDirty() {
        mDirty = true;
        if (!mSaveScheduled) {
            mSaveScheduled = true;
            mSaver.schedule(this::saveNow, SAVE_DELAY_MS, TimeUnit.MILLISECONDS);
        }
    }

    /** Writes the cache now, on the calling thread; normally runs on the saver thread. */
    void saveNow() {
        List<Map.Entry<String, Entry>> snapshot;
        String launcherStamp;
        String locale;
        synchronized (this) {
            mSaveScheduled = false;
            if (!mDirty) {
                return;
            }
            mDirty = false;
            snapshot = new ArrayList<>(mEntries.entrySet());
            launcherStamp = mLauncherStamp;
            locale = mLocale;
        }
        long start = System.nanoTime();
        // Encoding happens outside the lock; an entry changed meanwhile marks the cache dirty
        // again, and the next save picks that up.
        List<Object[]> rows = new ArrayList<>(snapshot.size());
        for (Map.Entry<String, Entry> me : snapshot) {
            Entry e = me.getValue();
            byte[] png;
            String title;
            long installTime;
            int w;
            int h;
            int density;
            Bitmap icon;
            String apkStamp;
            boolean legacy;
            synchronized (this) {
                apkStamp = e.apkStamp;
                png = e.png;
                icon = e.icon;
                title = e.title;
                installTime = e.firstInstallTime;
                w = e.iconWidth;
                h = e.iconHeight;
                density = e.iconDensity;
                legacy = e.legacy;
            }
            if (png == null && icon != null) {
                png = encode(icon);
                if (png != null) {
                    synchronized (this) {
                        if (e.icon == icon) {
                            e.png = png;
                        }
                    }
                }
            }
            rows.add(new Object[] {me.getKey(), apkStamp, title, installTime, w, h, density, legacy, png});
        }
        File tmp = new File(file().getPath() + ".tmp");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)))) {
            out.writeInt(MAGIC);
            out.writeInt(FORMAT);
            out.writeUTF(launcherStamp);
            out.writeUTF(locale);
            out.writeInt(rows.size());
            for (Object[] r : rows) {
                out.writeUTF((String) r[0]);
                out.writeUTF((String) r[1]);
                String title = (String) r[2];
                out.writeBoolean(title != null);
                if (title != null) {
                    out.writeUTF(title);
                }
                out.writeLong((Long) r[3]);
                out.writeInt((Integer) r[4]);
                out.writeInt((Integer) r[5]);
                out.writeInt((Integer) r[6]);
                out.writeBoolean((Boolean) r[7]);
                byte[] png = (byte[]) r[8];
                if (png != null) {
                    out.writeInt(png.length);
                    out.write(png);
                } else {
                    out.writeInt(0);
                }
            }
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "cache not saved", e);
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            return;
        }
        if (!tmp.renameTo(file())) {
            Log.w(TAG, "cache not saved: rename failed");
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            return;
        }
        Log.d(TAG, "saved " + rows.size() + " entries in " + (System.nanoTime() - start) / 1_000_000L + " ms");
    }

    private static byte[] encode(Bitmap icon) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(8192);
            if (!icon.compress(Bitmap.CompressFormat.PNG, 100, bytes)) {
                return null;
            }
            return bytes.toByteArray();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
