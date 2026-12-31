package com.android.launcher66;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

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
    // Let a slow collation library yield to the PNG queue after one short slice.
    private static final long EARLY_KEYS_MS = 16;

    private static AppIconDiskCache sInstance;

    static synchronized AppIconDiskCache get(Context context) {
        if (sInstance == null) {
            sInstance = new AppIconDiskCache(context.getApplicationContext() != null
                    ? context.getApplicationContext() : context);
        }
        return sInstance;
    }

    private static final class Entry {
        final String key;
        Entry(String key) { this.key = key; }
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
    private final Function<byte[], Bitmap> mDecoder;
    /** Taken on first use: getFilesDir() checks the directory on disk each time. */
    private File mFile;
    // A normal save puts the last workspace first. Preserve that order on the
    // next unlock without another database read, file or cache format change.
    private final Map<String, Entry> mEntries = new LinkedHashMap<>();
    private final Set<String> mHomeKeys = new LinkedHashSet<>();
    private Set<String> mDrawerOrder = Collections.emptySet();
    /** Why entries missed and were written, for the app list's log line (guarded by this cache's lock). */
    private final IconCacheNotes mNotes = new IconCacheNotes();
    private final ScheduledExecutorService mSaver = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "IconDiskCacheSave");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private boolean mLoaded;
    private volatile boolean mPreloadStopped;
    private DrawerLabelKeys mLabelKeys;
    private record Prepared(Bitmap output, int generation, int density, int targetDensity,
                            Utilities.IconOffsets offsets) {}
    private final Map<Bitmap, Prepared> mPrepared = new java.util.IdentityHashMap<>();
    /** The two preload readers share one queue and reserve bytes before leaving the lock. */
    static final int ASSIST_MIN_PNGS = 32;
    private ArrayDeque<Entry> mWarmQueue;
    private long mWarmRemaining;
    private boolean mPreparingGroup;
    private boolean mAssistStarted;
    private volatile DrawerTail mTail;
    private long mUnlockBudget;
    private int mWarmReaders;
    private volatile boolean mWarmingDrawer;
    private volatile boolean mReadingWorkspace;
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
        this(context, png -> IconSet.decode(context, png));
    }

    AppIconDiskCache(Context context, Function<byte[], Bitmap> decoder) {
        mContext = context;
        mDecoder = decoder;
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
    void preloadAfterUnlock(BooleanSupplier beforeHome) {
        mSaver.execute(() -> {
            long start = System.nanoTime();
            Thread worker = Thread.currentThread();
            int savePriority = worker.getPriority();
            try {
                // MIN_PRIORITY is for saving. During a short unlock it left most of the
                // PNGs for the loader. Still give the UI priority over this worker.
                worker.setPriority(Thread.NORM_PRIORITY - 1);
                long budget = Math.min(32L << 20, Runtime.getRuntime().maxMemory() / 8);
                boolean prepare = beforeHome.getAsBoolean()
                        && DeviceIdentity.savedChipset(HomePrefs.of(mContext)) == FytPlatform.Chipset.NOT_FYT;
                int count = warmIcons(budget, mDecoder, prepare ? beforeHome : () -> false);
                Log.d(TAG, "Preloaded " + count + " icons after unlock in "
                        + (System.nanoTime() - start) / 1_000_000L + " ms");
                if (prepare && count >= LauncherModel.BULK_INSTALL_MIN_ACTIVITIES && beforeHome.getAsBoolean()) {
                    worker.setPriority(savePriority);
                    int prepared = prepareIcons(budget, beforeHome);
                    if (prepared > 0) Log.d(TAG, "Pre-rendered " + prepared + " base icons before Home");
                    if (beforeHome.getAsBoolean()) warmDrawerChecksums(beforeHome);
                }
            } catch (RuntimeException e) {
                Log.w(TAG, "Could not finish drawer preload, loading on demand", e);
            } finally {
                worker.setPriority(savePriority);
            }
        });
    }

    // Only the final base bitmap will be used by DrawerIcons. Keep the existing
    // weak, generation-checked result and never hold the disk cache during pixel IO.
    int warmDrawerChecksums(BooleanSupplier beforeHome) {
        ArrayList<Bitmap> outputs = new ArrayList<>();
        synchronized (this) {
            if (mPreloadStopped || !beforeHome.getAsBoolean()) return 0;
            for (Prepared prepared : mPrepared.values()) outputs.add(prepared.output);
        }
        int ready = 0;
        for (Bitmap output : outputs) {
            if (mPreloadStopped || !beforeHome.getAsBoolean()) break;
            if (IconSet.checksum(output) != null) ready++;
        }
        if (BuildConfig.DEBUG) Log.d(TAG, "Drawer checksums before Home: " + ready);
        return ready;
    }

    // Spend only the unused part of the PNG budget on the worker. Never
    // hold the cache lock while drawing or make startup wait for this pass.
    int prepareIcons(long budget, BooleanSupplier beforeHome) {
        return prepareIcons(budget, beforeHome, false, Integer.MAX_VALUE);
    }

    private int prepareIcons(long budget, BooleanSupplier beforeHome, boolean reserveRemaining, int limit) {
        ArrayList<Bitmap> sources = new ArrayList<>();
        synchronized (this) {
            if (mPreloadStopped || !beforeHome.getAsBoolean()) return 0;
            for (Prepared ready : mPrepared.values()) budget -= ready.output.getAllocationByteCount();
            for (Entry entry : mEntries.values()) {
                Bitmap source = entry.icon;
                if (source == null) {
                    if (reserveRemaining && entry.png != null && entry.iconWidth > 0 && entry.iconHeight > 0) {
                        if (entry.iconWidth > budget / 4 / entry.iconHeight) return 0;
                        budget -= 4L * entry.iconWidth * entry.iconHeight;
                    }
                    continue;
                }
                if (source.isRecycled()) continue;
                budget -= source.getAllocationByteCount();
                if (budget <= 0) return 0;
                if (sources.size() < limit && source.getWidth() == source.getHeight()
                        && !mPrepared.containsKey(source)) sources.add(source);
            }
        }
        if (sources.isEmpty()) return 0;
        var resources = mContext.getResources();
        Utilities.IconOffsets offsets = Utilities.IconOffsets.read(resources);
        int targetDensity = resources.getDisplayMetrics().densityDpi;
        var canvas = Utilities.iconCanvas();
        int count = 0;
        for (Bitmap source : sources) {
            if (mPreloadStopped || !beforeHome.getAsBoolean()) break;
            if (source.isRecycled() || source.getWidth() > budget / 4 / source.getHeight()) continue;
            int generation = source.getGenerationId();
            int density = source.getDensity();
            Bitmap output = Utilities.prepareSquareIcon(canvas, resources, source, offsets);
            budget -= output.getAllocationByteCount();
            synchronized (this) {
                if (mPreloadStopped || budget < 0) break;
                mPrepared.put(source, new Prepared(output, generation, density, targetDensity, offsets));
            }
            count++;
        }
        return count;
    }

    synchronized Bitmap takePrepared(ComponentName name, ApplicationInfo app, Bitmap source,
                                     Utilities.IconOffsets offsets) {
        Prepared prepared = mPrepared.remove(source);
        if (prepared == null || source.isRecycled() || source.getGenerationId() != prepared.generation
                || source.getDensity() != prepared.density || !prepared.offsets.equals(offsets)
                || prepared.targetDensity != mContext.getResources().getDisplayMetrics().densityDpi
                || !Utilities.usesFullSquare(source.getWidth()) || !isCurrentIcon(name, app, source)) return null;
        return prepared.output;
    }

    // The title index is available before the PNGs. Give Home its first icons
    // before doing any collation. Only the worker touches these keys until publication.
    boolean warmLabelKeys(BooleanSupplier beforeHome) {
        return warmLabelKeys(beforeHome, null);
    }

    // Returns true only if the early slice ended with titles left to process.
    private boolean warmLabelKeys(BooleanSupplier beforeHome, DrawerLabelKeys previous) {
        ArrayList<String> labels;
        synchronized (this) {
            if (mPreloadStopped || (previous == null && !beforeHome.getAsBoolean())) return false;
            labels = new ArrayList<>(mEntries.size());
            for (Entry entry : mEntries.values()) {
                if (entry.title != null) labels.add(entry.title);
            }
        }
        if (labels.isEmpty() || (previous == null && !beforeHome.getAsBoolean())) return false;
        long start = android.os.SystemClock.uptimeMillis();
        DrawerLabelKeys keys = previous == null ? new DrawerLabelKeys() : previous;
        int processed = 0;
        for (String label : labels) {
            if (mPreloadStopped || !beforeHome.getAsBoolean()) break;
            keys.key(label.trim());
            processed++;
            if (previous == null && android.os.SystemClock.uptimeMillis() - start >= EARLY_KEYS_MS) break;
        }
        int count = keys.size();
        synchronized (this) {
            if (mPreloadStopped || count == 0) return false;
            mLabelKeys = keys;
        }
        if (BuildConfig.DEBUG) Log.d(TAG, "Prepared " + count + " drawer sort keys in "
                + (android.os.SystemClock.uptimeMillis() - start) + " ms");
        return processed < labels.size();
    }

    synchronized DrawerLabelKeys takeLabelKeys() {
        DrawerLabelKeys keys = mLabelKeys;
        mLabelKeys = null;
        return keys != null && keys.current() ? keys : null;
    }

    int warmIcons(long budget) {
        return warmIcons(budget, mDecoder);
    }

    int warmIcons(long budget, Function<byte[], Bitmap> decoder) {
        return warmIcons(budget, decoder, () -> false);
    }

    void readingWorkspace(boolean reading) {
        mReadingWorkspace = reading;
    }

    int warmIcons(long budget, Function<byte[], Bitmap> decoder, BooleanSupplier canPrepare) {
        long initialBudget = budget;
        int firstGroup;
        synchronized (this) {
            if (mPreloadStopped || mWarmQueue != null) return 0;
            ensureLoadedLocked();
            mWarmQueue = new ArrayDeque<>(mEntries.values());
            // The live cursor can arrive before this worker gets its first turn.
            if (mReadingWorkspace && !mHomeKeys.isEmpty()) preferWorkspaceTailLocked();
            mUnlockBudget = budget;
            mWarmRemaining = budget;
            mWarmReaders = 1;
            mPreparingGroup = mAssistStarted = false;
            // The A55 has about 40 distinct Home icons. Limit speculative work to
            // the first quarter of a large list and keep room for every other PNG.
            firstGroup = mWarmQueue.size() >= LauncherModel.BULK_INSTALL_MIN_ACTIVITIES
                    ? Math.min(48, mWarmQueue.size() / 4) : -1;
        }
        int count = 0;
        int drawer = 0;
        int nextRender = firstGroup;
        int extra = 0;
        Thread worker = Thread.currentThread();
        int priority = worker.getPriority();
        boolean lowered = false;
        boolean partialLabels = false;
        int background = 0;
        try {
            while (true) {
                Entry e;
                byte[] png;
                boolean drawerOnly;
                synchronized (this) {
                    if (mPreloadStopped || mWarmRemaining <= 0 || mWarmQueue.isEmpty()) break;
                    e = mWarmQueue.removeFirst();
                    png = e.png;
                    if (png == null || e.icon != null || e.iconWidth <= 0 || e.iconHeight <= 0
                            || e.iconWidth > mWarmRemaining / 4 / e.iconHeight) continue;
                    if (mIconWidth > 0 && (e.iconWidth != mIconWidth || e.iconHeight != mIconHeight)) continue;
                    drawerOnly = mReadingWorkspace && !mWarmingDrawer && firstGroup > 0
                            && count >= firstGroup && !mHomeKeys.isEmpty() && !mHomeKeys.contains(e.key);
                }
                // Once the live shortcut list is known, let the workspace reader
                // outrank speculative drawer PNGs. Never sleep or pause the decoder.
                if (drawerOnly != lowered) {
                    worker.setPriority(drawerOnly ? Math.max(Thread.MIN_PRIORITY, priority - 1) : priority);
                    lowered = drawerOnly;
                }
                if (!warmEntry(e, png, decoder, mWarmQueue)) continue;
                count++;
                if (mWarmingDrawer) drawer++;
                if (drawerOnly) background++;
                if (count == nextRender && canPrepare.getAsBoolean()) {
                    synchronized (this) {
                        if (mWarmingDrawer) continue;
                        mPreparingGroup = true;
                    }
                    // Keep the first group for Home. Give decoding at least 32
                    // more turns before each optional group of up to 8 images.
                    // A costly group or the handover to Home ends this work.
                    boolean first = count == firstGroup;
                    int limit = first ? firstGroup : 8;
                    long start = android.os.SystemClock.uptimeMillis();
                    try {
                        int prepared = prepareIcons(initialBudget, canPrepare, true, limit);
                        if (first && prepared > 0) Log.d(TAG, "Pre-rendered early group: " + prepared);
                        if (!first) extra += prepared;
                        if (prepared == limit && android.os.SystemClock.uptimeMillis() - start <= limit * 2L) {
                            nextRender = count + 32;
                        }
                    } catch (RuntimeException failure) {
                        Log.w(TAG, "Skipping early rendering, continuing PNG preload", failure);
                    }
                    if (first && canPrepare.getAsBoolean()) {
                        try {
                            partialLabels = warmLabelKeys(canPrepare);
                        } catch (RuntimeException failure) {
                            Log.w(TAG, "Sorting on the loader, continuing PNG preload", failure);
                        }
                    }
                    synchronized (this) {
                        // This pass already accounted for previous groups. Recompute
                        // the remaining bytes once, including all retained outputs.
                        budget = initialBudget;
                        for (Entry entry : mEntries.values()) {
                            if (entry.icon != null && !entry.icon.isRecycled()) {
                                budget -= entry.icon.getAllocationByteCount();
                            }
                        }
                        for (Prepared ready : mPrepared.values()) budget -= ready.output.getAllocationByteCount();
                        mWarmRemaining = budget;
                        mPreparingGroup = false;
                    }
                }
            }
        } finally {
            finishWarmReader();
            if (lowered) worker.setPriority(priority);
        }
        // On a long unlock we still have the original spare time after all PNGs.
        // Reclaim exclusive ownership only if the loader has not taken the keys.
        if (partialLabels && canPrepare.getAsBoolean()) {
            DrawerLabelKeys keys = takeLabelKeys();
            if (keys != null) warmLabelKeys(canPrepare, keys);
        }
        if (BuildConfig.DEBUG && background > 0) {
            Log.d(TAG, "Drawer PNGs at lower priority during workspace read: " + background);
        }
        if (extra > 0) Log.d(TAG, "Pre-rendered additional drawer icons: " + extra);
        if (drawer > 0) Log.d(TAG, "Preloaded during drawer icon pass: " + drawer);
        return count;
    }

    // Demand reads use the same per-entry lock. Never hold the cache while waiting
    // for an entry or decoding its bytes. An edit or replacement can win at any time.
    private boolean warmEntry(Entry e, byte[] png, Function<byte[], Bitmap> decoder,
                              ArrayDeque<Entry> run) {
        synchronized (e) {
            long reserved;
            synchronized (this) {
                if (mWarmQueue != run || mPreloadStopped || mEntries.get(e.key) != e || e.icon != null
                        || png == null || e.png != png || e.iconWidth <= 0 || e.iconHeight <= 0
                        || e.iconWidth > mWarmRemaining / 4 / e.iconHeight
                        || (mIconWidth > 0 && !matchesSize(e))) return false;
                reserved = 4L * e.iconWidth * e.iconHeight;
                mWarmRemaining -= reserved;
            }
            Bitmap decoded;
            try {
                decoded = decoder.apply(png);
            } catch (RuntimeException | Error failure) {
                synchronized (this) {
                    if (mWarmQueue == run) mWarmRemaining += reserved;
                }
                throw failure;
            }
            synchronized (this) {
                if (mWarmQueue != run) return false;
                mWarmRemaining += reserved;
                if (mEntries.get(e.key) != e || e.png != png || e.icon != null || decoded == null
                        || (mIconWidth > 0 && !matchesSize(e)) || decoded.getAllocationByteCount() > mWarmRemaining
                        || !publish(e, decoded)) return false;
                mWarmRemaining -= decoded.getAllocationByteCount();
                return true;
            }
        }
    }

    // Let an already reserved decode finish if the other reader just emptied the queue.
    private synchronized void finishWarmReader() {
        if (--mWarmReaders == 0) {
            mWarmQueue = null;
            mWarmingDrawer = false;
            // The helper may have taken the last PNG while the original worker
            // was draining. Release the tail exactly once when both are done.
            if (mTail != null && mTail.waitingForPngs) {
                mTail.waitingForPngs = false;
                mSaver.execute(mTail);
            }
        }
    }

    private void assistDrawer(ArrayDeque<Entry> run) {
        synchronized (this) {
            if (mPreloadStopped || mWarmQueue != run) return;
            mWarmReaders++;
        }
        int decoded = 0;
        try {
            while (true) {
                Entry entry;
                byte[] png;
                synchronized (this) {
                    // Leave the short tail to the original decoder and the forward loader.
                    if (mPreloadStopped || mWarmQueue != run || run.size() <= 8 || mWarmRemaining <= 0) break;
                    // Before sorting, the saved queue is Home first and drawer in
                    // forward order. The sorted replacement is already reversed.
                    entry = mWarmingDrawer ? run.removeFirst() : run.removeLast();
                    png = entry.png;
                }
                if (warmEntry(entry, png, mDecoder, run)) decoded++;
            }
        } catch (RuntimeException failure) {
            Log.w(TAG, "Remaining drawer PNGs will be read on demand", failure);
        } finally {
            finishWarmReader();
            if (BuildConfig.DEBUG) Log.d(TAG, "Additional drawer decoder preloaded " + decoded + " PNGs");
        }
    }

    /** The helper supplies rows backwards. Keep the saved order in first-use order. */
    synchronized void preferWorkspaceIcons(List<ComponentName> reversed) {
        mHomeKeys.clear();
        for (int i = reversed.size() - 1; i >= 0; i--) mHomeKeys.add(reversed.get(i).flattenToString());
        if (mWarmQueue == null || mPreloadStopped || mWarmingDrawer) return;
        if (mReadingWorkspace) {
            preferWorkspaceTailLocked();
            return;
        }
        for (ComponentName name : reversed) {
            Entry e = mEntries.get(name.flattenToString());
            // The original queue slot is cheap to skip after this icon is decoded.
            if (e != null && e.icon == null && e.png != null) mWarmQueue.addFirst(e);
        }
    }

    // Only the non-FYT cold loader sets mReadingWorkspace. It reads the first
    // rows itself. Decode the other end of the same Home list so the two readers
    // don't repeatedly wait for the same entry lock on a short unlock. addFirst
    // reverses the distinct keys, even when the last row repeats the first app.
    private void preferWorkspaceTailLocked() {
        for (String key : mHomeKeys) {
            Entry e = mEntries.get(key);
            if (e != null && e.icon == null && e.png != null) mWarmQueue.addFirst(e);
        }
    }

    /** The loader walks the sorted list forwards. Use the existing decoder from the other end. */
    void warmDrawerFromEnd(List<ResolveInfo> sorted) {
        warmDrawerFromEnd(sorted, false, 1);
    }

    synchronized Runnable warmDrawerFromEnd(List<ResolveInfo> sorted, boolean frameSeen, int processors) {
        if (mWarmQueue == null || mPreloadStopped) return null;
        mWarmingDrawer = true;
        mWarmQueue.clear();
        for (ResolveInfo app : sorted) {
            if (app == null || app.activityInfo == null || app.activityInfo.name == null
                    || app.activityInfo.packageName == null) continue;
            ComponentName name = new ComponentName(app.activityInfo.packageName, app.activityInfo.name);
            Entry e = mEntries.get(name.flattenToString());
            if (e != null && e.icon == null && e.png != null && (mIconWidth <= 0 || matchesSize(e))) {
                mWarmQueue.addFirst(e);
            }
        }
        return claimDrawerReader(frameSeen, processors);
    }

    // On automatic unlock, use the time spent checking package stamps and
    // sorting. Decode only existing PNGs. Fresh stamps are still checked by
    // the model before any cached image can be used.
    synchronized Runnable assistBeforeSort(boolean frameSeen, int processors) {
        if (mWarmQueue == null || mPreloadStopped || mWarmingDrawer
                || mWarmQueue.size() < 2 * ASSIST_MIN_PNGS) return null;
        return claimDrawerReader(frameSeen, processors);
    }

    private Runnable claimDrawerReader(boolean frameSeen, int processors) {
        if (!frameSeen || processors < 4 || mReadingWorkspace || mPreparingGroup || mAssistStarted
                || mWarmQueue.size() < ASSIST_MIN_PNGS || mIconWidth <= 0 || mIconHeight <= 0
                || mIconWidth > mWarmRemaining / 4 / mIconHeight / ASSIST_MIN_PNGS) return null;
        mAssistStarted = true;
        ArrayDeque<Entry> run = mWarmQueue;
        return () -> assistDrawer(run);
    }

    // On a short unlock the PNGs can be ready but the final square renders still
    // missing. Run after the original PNG reader on its own executor. The loader
    // owns the front of the list and never joins this job or waits for a bitmap.
    final class DrawerTail implements Runnable {
        private final List<ResolveInfo> order;
        private volatile int front;
        private int prepared;
        private boolean waitingForPngs;

        DrawerTail(List<ResolveInfo> order) {
            this.order = new ArrayList<>(order);
        }

        void advance(int index) {
            front = index;
        }

        @Override public void run() {
            try {
                draw();
            } catch (RuntimeException | OutOfMemoryError unavailable) {
                Log.w(TAG, "Leaving remaining drawer icons to the model", unavailable);
            } finally {
                if (BuildConfig.DEBUG) Log.d(TAG, "Drawer tail prepared=" + prepared + " front=" + front);
            }
        }

        private void draw() {
            long spare;
            synchronized (AppIconDiskCache.this) {
                if (mTail != this || mReadingWorkspace) return;
                if (mWarmReaders != 0) {
                    waitingForPngs = true;
                    return;
                }
                spare = mUnlockBudget;
                for (Entry entry : mEntries.values()) {
                    if (entry.icon != null && !entry.icon.isRecycled()) spare -= entry.icon.getAllocationByteCount();
                    else if (entry.png != null) spare -= 4L * entry.iconWidth * entry.iconHeight;
                }
                for (Prepared ready : mPrepared.values()) spare -= ready.output.getAllocationByteCount();
            }
            if (spare <= 0) return;
            var resources = mContext.getResources();
            var offsets = Utilities.IconOffsets.read(resources);
            int targetDensity = resources.getDisplayMetrics().densityDpi;
            var canvas = Utilities.iconCanvas();
            // Stay well clear of the forward reader, even when it hits many cached entries.
            for (int i = order.size() - 1; i >= front + 16 && prepared < 48 && mTail == this; i--) {
                ResolveInfo item = order.get(i);
                if (item == null || item.activityInfo == null || item.activityInfo.name == null
                        || item.activityInfo.packageName == null) continue;
                String key = new ComponentName(item.activityInfo.packageName, item.activityInfo.name).flattenToString();
                Bitmap source;
                Entry entry;
                synchronized (AppIconDiskCache.this) {
                    entry = mEntries.get(key);
                    if (entry == null || !matchesSize(entry) || mHomeKeys.contains(key)) continue;
                    source = entry.icon;
                    if (source == null || source.isRecycled() || mPrepared.containsKey(source)
                            || source.getWidth() != source.getHeight() || source.getDensity() == 0
                            || !Utilities.usesFullSquare(source.getWidth())) continue;
                    if (source.getWidth() > spare / 4 / source.getHeight()) return;
                }
                int generation = source.getGenerationId(), density = source.getDensity();
                if (i < front + 16 || mTail != this) break;
                Bitmap output = Utilities.prepareSquareIcon(canvas, resources, source, offsets);
                spare -= output.getAllocationByteCount();
                synchronized (AppIconDiskCache.this) {
                    if (mTail != this || spare < 0 || i <= front) return;
                    if (mEntries.get(key) != entry || entry.icon != source || !matchesSize(entry)
                            || source.isRecycled() || source.getGenerationId() != generation) continue;
                    mPrepared.put(source, new Prepared(output, generation, density, targetDensity, offsets));
                }
                prepared++;
            }
        }
    }

    synchronized DrawerTail drawerTail(List<ResolveInfo> sorted, boolean frameSeen, int processors) {
        if (!frameSeen || processors < 4 || mTail != null || mPreloadStopped || mUnlockBudget <= 0
                || mReadingWorkspace || mIconWidth <= 0 || mIconWidth != mIconHeight
                || sorted.size() < LauncherModel.BULK_INSTALL_MIN_ACTIVITIES
                || mPrepared.size() >= sorted.size() / 2) return null;
        return mTail = new DrawerTail(sorted);
    }

    synchronized DrawerTail scheduleDrawerTail(List<ResolveInfo> sorted, boolean frameSeen) {
        DrawerTail tail = drawerTail(sorted, frameSeen, Runtime.getRuntime().availableProcessors());
        if (tail != null) {
            tail.waitingForPngs = mWarmReaders != 0;
            if (!tail.waitingForPngs) mSaver.execute(tail);
            if (BuildConfig.DEBUG) Log.d(TAG, "Drawer icons pendingPngs="
                    + (mWarmQueue == null ? 0 : mWarmQueue.size()) + " prepared=" + mPrepared.size()
                    + " readers=" + mWarmReaders);
        }
        return tail;
    }

    // =========================================================================================
    // Queries -- all return "unknown" for a missing or stale entry
    // =========================================================================================

    synchronized String getTitle(ComponentName cn, ApplicationInfo ai) {
        Entry e = validEntry(cn, ai);
        return e != null ? e.title : null;
    }

    Bitmap getIcon(ComponentName cn, ApplicationInfo ai) {
        CachedIcon cached = getCachedIcon(cn, ai);
        return cached == null ? null : cached.bitmap();
    }

    /** Revalidate a rendered shortcut against the drawer's fresh install stamps without decoding. */
    synchronized boolean isCurrentIcon(ComponentName name, ApplicationInfo app, Bitmap source) {
        Entry e = validEntry(name, app);
        return e != null && e.icon == source && mIconWidth > 0
                && e.iconWidth == mIconWidth && e.iconHeight == mIconHeight;
    }

    record CachedIcon(Bitmap bitmap, boolean legacy, String title) {}

    /** Decoding serializes only readers of the same PNG. Writes can replace it at any time. */
    CachedIcon getCachedIcon(ComponentName cn, ApplicationInfo ai) {
        return getCachedIcon(cn, ai, null);
    }

    CachedIcon getCachedIcon(ComponentName cn, ApplicationInfo ai, IconLookupTimes trace) {
        Entry e;
        byte[] png;
        long waiting = trace == null ? 0 : System.nanoTime();
        synchronized (this) {
            if (trace != null) trace.diskLock += System.nanoTime() - waiting;
            e = validEntry(cn, ai, true);
            if (e == null) return null;
            if (e.icon == null && e.png == null) {
                mNotes.note(IconCacheNotes.Reason.NO_ICON, cn.flattenToShortString());
                return null;
            }
            if (!matchesSize(e)) {
                if (mIconWidth > 0) mNotes.note(IconCacheNotes.Reason.OTHER_SIZE, cn.flattenToShortString());
                return null;
            }
            if (e.icon != null) return picture(e);
            png = e.png;
        }
        if (trace != null) waiting = System.nanoTime();
        synchronized (e) {
            if (trace != null) {
                long now = System.nanoTime();
                trace.entryWait += now - waiting;
                waiting = now;
            }
            synchronized (this) {
                if (trace != null) trace.diskLock += System.nanoTime() - waiting;
                if (mEntries.get(e.key) != e || !matchesSize(e)) return null;
                if (e.icon != null) return validEntry(cn, ai) == e ? picture(e) : null;
                if (e.png != png) return null;
            }
            long start = System.nanoTime();
            Bitmap decoded = mDecoder.apply(png);
            long elapsed = System.nanoTime() - start;
            if (trace != null) {
                trace.decode += elapsed;
                trace.decoded++;
                waiting = System.nanoTime();
            }
            synchronized (this) {
                if (trace != null) trace.diskLock += System.nanoTime() - waiting;
                mNotes.onDemandDecode(elapsed);
                if (!matchesSize(e) || validEntry(cn, ai) != e) return null;
                if (e.icon != null) return picture(e);
                if (e.png != png) return null;
                if (!publish(e, decoded)) {
                    mNotes.note(IconCacheNotes.Reason.UNREADABLE, cn.flattenToShortString());
                    return null;
                }
                return picture(e);
            }
        }
    }

    private boolean matchesSize(Entry e) {
        return mIconWidth > 0 && mIconWidth == e.iconWidth && mIconHeight == e.iconHeight;
    }

    private static CachedIcon picture(Entry e) {
        return new CachedIcon(e.icon, e.legacy, e.title);
    }

    private static boolean publish(Entry e, Bitmap decoded) {
        if (decoded == null || decoded.getWidth() != e.iconWidth || decoded.getHeight() != e.iconHeight) return false;
        decoded.setDensity(e.iconDensity);
        e.icon = decoded;
        return true;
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
        mTail = null;
        mHomeKeys.clear();
        mDrawerOrder = Collections.emptySet();
        mLabelKeys = null;
        mPrepared.clear();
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
        Set<String> keep = new LinkedHashSet<>();
        for (ComponentName cn : components) {
            if (cn != null) {
                keep.add(cn.flattenToString());
            }
        }
        // This is the already sorted list. On the next normal save put drawer icons
        // in loader order after Home. No extra sort, file write or package query.
        mDrawerOrder = !mHomeKeys.isEmpty() && keep.size() >= LauncherModel.BULK_INSTALL_MIN_ACTIVITIES
                ? keep : Collections.emptySet();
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
            e = new Entry(key);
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

    synchronized void stopPreloadingIcons() {
        mTail = null;
        mPreloadStopped = true;
        mLabelKeys = null;
        mPrepared.clear();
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

    /** Apply only after validating the launcher query. Replacement paths miss as usual. */
    void primeInstallStamps(List<ResolveInfo> apps, Map<String, PackageInfo> installed) {
        primeInstallStamps(apps, installed, -1);
    }

    void primeInstallStamps(List<ResolveInfo> apps, Map<String, PackageInfo> installed, int iconGeneration) {
        int shared = 0;
        try {
            for (ResolveInfo app : apps) {
                if (app == null || app.activityInfo == null) continue;
                ApplicationInfo ai = app.activityInfo.applicationInfo;
                PackageInfo pi = ai == null ? null : installed.get(ai.packageName);
                if (pi == null || !noteInstall(ai, pi)) continue;
                // AppInfo would ask again for every missing time, including each launcher alias.
                if (app.activityInfo.name == null || !ai.packageName.equals(app.activityInfo.packageName)) continue;
                if (iconGeneration >= 0 && IconSet.primeInstall(pi, iconGeneration)) shared++;
                ComponentName cn = new ComponentName(ai.packageName, app.activityInfo.name);
                if (getFirstInstallTime(cn, ai) < 0 && pi.firstInstallTime >= 0) {
                    putFirstInstallTime(cn, ai, pi.firstInstallTime);
                }
            }
            if (BuildConfig.DEBUG && shared > 0) Log.d(TAG, "Shared drawer install stamps: " + shared);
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
                Entry e = new Entry(key);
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
        List<Entry> snapshot;
        String launcherStamp;
        String locale;
        synchronized (this) {
            mSaveScheduled = false;
            if (!mDirty) {
                return;
            }
            mDirty = false;
            snapshot = new ArrayList<>(mEntries.size());
            for (String key : mHomeKeys) {
                Entry entry = mEntries.get(key);
                if (entry != null) snapshot.add(entry);
            }
            for (String key : mDrawerOrder) {
                if (mHomeKeys.contains(key)) continue;
                Entry entry = mEntries.get(key);
                if (entry != null) snapshot.add(entry);
            }
            for (Entry entry : mEntries.values()) {
                if (!mHomeKeys.contains(entry.key) && !mDrawerOrder.contains(entry.key)) snapshot.add(entry);
            }
            launcherStamp = mLauncherStamp;
            locale = mLocale;
        }
        long start = System.nanoTime();
        // Encoding happens outside the lock; an entry changed meanwhile marks the cache dirty
        // again, and the next save picks that up.
        List<Object[]> rows = new ArrayList<>(snapshot.size());
        for (Entry e : snapshot) {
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
                    IconSet.encoded(mContext, png, icon);
                }
            }
            rows.add(new Object[] {e.key, apkStamp, title, installTime, w, h, density, legacy, png});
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
