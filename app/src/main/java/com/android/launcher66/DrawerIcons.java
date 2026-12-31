package com.android.launcher66;

import android.app.Activity;
import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;
import android.util.LruCache;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.Lifecycle;

import com.android.launcher66.settings.CrashLoopGuard;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.LogcatWorker;
import com.syu.util.WindowUtil;

import java.lang.ref.WeakReference;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The finished pictures of the drawer's icons, of those in its folders too: the icon pack's or the app's own, in the
 * chosen colours and shape, drawn once at the size the drawer shows it (the owner, 2026-12-25: the drawer showed its
 * icons only a moment after it was pulled out, even long after the start).
 *
 * <p>Why they came late: an icon of a pack or in a shape is made off the main thread, and only when it is first drawn or
 * bound. The icons in view are bound at the end of the start but drawn for the first time as the drawer opens, and all of
 * them were then made one after another on the one thread all edited and themed icons share (ShortcutEditor.later). Those
 * that came while the drawer slid in were not even seen, as its picture above the panes (DrawerOverlay) was not drawn
 * again.
 *
 * <p>The rules:
 * <ul>
 *   <li><b>The start of the launcher is as it was</b> (claude/STARTUP_PROTECTION.md): until there is an instance of this
 *       class, {@link #of} is the call that was there before. It is made once the start is over (home bound, panes up,
 *       the drawer's list bound), or when the user begins to open the drawer, whichever is first.</li>
 *   <li>Once the start is over the picture of every app is made on one thread that gives way to all others, as long as
 *       they fit into {@link #budget}. An icon in view that has none yet has its own threads and never waits behind the
 *       rest, nor behind anything else. In a drawer opened before the end of the start only those are made.</li>
 *   <li>A picture is made again when what it was made from is another one: the app's icon, "Edit shortcut", the pack, the
 *       colours, the shape, the night mode, the density, the languages, a larger size, and for a pack the day (its
 *       calendars). Until then the last one is shown, not an empty place.</li>
 *   <li>The pictures outlive the launcher ({@link IconSet#DRAWER}; the owner, 2026-12-25): after a reboot they are read from
 *       one file instead of being made, as long as they are from the same app, pack and look. A calendar, which has another
 *       picture every day, is made each time.</li>
 *   <li>The clock of a pack ticks, so it is never kept: every view has its own, and only that it is one is known.</li>
 *   <li>An icon that is shown at once without all this (no pack, no shape, not edited) has no part in it.</li>
 *   <li>Nothing here touches what the home screen's icons keep: each picture is made from a copy of the app's icon.</li>
 * </ul>
 * The workers read and render icons. Only the main thread touches views and the order list.
 */
final class DrawerIcons {

    private static final String TAG = "DrawerIcons";

    /** The start is not over: asked again after this. */
    private static final long BUSY_MS = 500L;
    /** Between the last change in the settings and the pictures for it; a colour is chosen in many steps. */
    private static final long CHANGED_MS = 1_000L;
    private static final long BUDGET = 32L * 1024 * 1024;
    private static final String SCALE = "drawer_icon_scale";

    @Nullable
    private static DrawerIcons sInstance;
    /** The start of the process is over; until then only what the user sees is made. */
    private static boolean sStartOver;

    /** Main thread. The widget picker can yield while the first set of pictures is still pending. */
    static boolean preparingFirstPictures() {
        return !sStartOver || (sInstance != null && sInstance.mAllOrdered != 0);
    }

    /** A finished picture and what it was made from; no bitmap for a live clock. */
    private record Made(String look, Bitmap source, int side, @Nullable Bitmap bitmap) {
        boolean from(String look, Bitmap source) {
            return this.source == source && this.look.equals(look);
        }
    }

    private final Context mApp;
    private final SharedPreferences mPrefs;
    private final Handler mMain = new Handler(Looper.getMainLooper());
    private final LruCache<ComponentName, Made> mMade = new LruCache<>((int) budget()) {
        @Override
        protected int sizeOf(ComponentName app, Made made) {
            return made.bitmap == null ? 1 : 4 * made.side * made.side;
        }
    };
    /** The newest order for each app that has not come yet. */
    private final Map<ComponentName, Job> mJobs = new HashMap<>();
    private final ExecutorService mSoon =
            threads(Math.max(1, Math.min(3, Runtime.getRuntime().availableProcessors() - 1)), Process.THREAD_PRIORITY_DEFAULT);
    private final ExecutorService mLater = threads(1, Process.THREAD_PRIORITY_BACKGROUND);
    private final Runnable mAll = () -> Looper.myQueue().addIdleHandler(() -> {
        makeAll();
        return false;
    });
    private final SharedPreferences.OnSharedPreferenceChangeListener mChanges = (prefs, key) -> {
        if (SCALE.equals(key)) mSide = nominalSide();
        if (key == null || SCALE.equals(key) || IconTarget.DRAWER.owns(key) || key.startsWith("drawer_style_") || key.startsWith("icon_")
                || "themed_icons".equals(key) || Keys.USER_LAYOUT.equals(key)) {
            allIn(CHANGED_MS);
        }
    };
    /** The side the drawer's icons are shown at, px. */
    private int mSide;
    /** The opening whose pictures are still coming, for the log; 0 for none. */
    private long mOpened;
    private long mFirstDrawRequested;
    private int mOpenedWaiting;
    /** When the pictures of all apps were ordered, for the log; 0 for none, and how many of them were kept from before. */
    private long mAllOrdered;
    private int mAllKept;
    private long mLookupMs, mChecksumMs, mDecodeMs, mMaxDeliveryMs, mMaxQueueMs, mWorkerCpuMs;
    private IconSetFile.DecodeTimes mDecodeTimes;
    private long mDecodeCpuMs;
    private int mRound, mInitialJobs, mDelivered;
    private final Runnable mCheckProgress = BuildConfig.DEBUG ? this::reportPending : null;

    private DrawerIcons(Context context) {
        mApp = context.getApplicationContext();
        mPrefs = HomePrefs.of(mApp);
        mSide = nominalSide();
        mPrefs.registerOnSharedPreferenceChangeListener(mChanges);
    }

    /** The side the icons have as long as their cells are larger, until one of them was laid out. */
    private int nominalSide() {
        return Math.round(Utilities.sIconTextureWidth * mPrefs.getInt(SCALE, 100) / 100f);
    }

    static long budget() {
        return Math.min(BUDGET, Runtime.getRuntime().maxMemory() / 8);
    }

    private static ExecutorService threads(int count, int priority) {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(count, count, 5, TimeUnit.SECONDS, new LinkedBlockingQueue<>(),
                work -> new Thread(() -> {
                    Process.setThreadPriority(priority);
                    work.run();
                }, TAG));
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }

    // ---------------------------------------------------------------- when it begins

    /** From the work put off after the start of the process (LauncherApplication.runDeferredStartupWork). */
    static void start(Application app) {
        if (!CrashLoopGuard.isSafeMode()) new AfterStart(app);
    }

    /**
     * The user begins to open the drawer, also while the launcher still starts: its icons and the look of its folders do
     * not wait for the end of that, which goes on as it does. A drawer that comes back with the launcher itself was opened
     * by nobody and is a part of the start.
     */
    static void opening(Launcher launcher) {
        if (launcher == null || CrashLoopGuard.isSafeMode()) return;
        if (sInstance == null && launcher.comingToFront()) return;
        begin(launcher, false);
        DrawerFolderStyles.opening(launcher);
        sInstance.open(launcher);
    }

    /** @param seen whether the drawer was on the screen before */
    private static void begin(Launcher launcher, boolean seen) {
        if (sInstance != null) return;
        sInstance = new DrawerIcons(launcher);
        sInstance.adopt(launcher, seen);
    }

    static boolean yieldPictures(boolean opening, boolean binding, long waited) {
        return !opening && binding && waited < 2_000L;
    }

    /** Waits, while the launcher is in front, for the end of its start as STARTUP_PROTECTION.md has it. */
    private static final class AfterStart implements Application.ActivityLifecycleCallbacks {
        private final Application mApp;
        private final Handler mHandler = new Handler(Looper.getMainLooper());
        private final Runnable mAsk = this::ask;
        private Launcher mFront;
        private long deferredAt = -1;

        AfterStart(Application app) {
            mApp = app;
            app.registerActivityLifecycleCallbacks(this);
            Launcher launcher = Launcher.getLauncher();
            if (launcher != null && launcher.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
                onActivityResumed(launcher);
            }
        }

        private void ask() {
            Launcher launcher = mFront;
            if (launcher != null && Launcher.homeBound() && !WindowUtil.isPipRebuildInProgress()
                    && !launcher.drawerApps().isEmpty()) {
                Looper.myQueue().addIdleHandler(() -> {
                    if (mFront == launcher && Launcher.homeBound()) {
                        // The list and base icons are already bound. Yield only
                        // the speculative, full-size pictures to the host process.
                        long now = SystemClock.uptimeMillis();
                        boolean opening = sInstance != null || launcher.isAppsCustomizeVisibleOrOpening();
                        if (yieldPictures(opening, launcher.startingColdHost(now),
                                deferredAt < 0 ? 0 : now - deferredAt)) {
                            if (deferredAt < 0) deferredAt = now;
                            mHandler.postDelayed(mAsk, BUSY_MS);
                            return false;
                        }
                        if (BuildConfig.DEBUG && deferredAt >= 0) {
                            LogcatWorker.noteDrawerRound("deferred", "hostWaitMs=" + (now - deferredAt));
                        }
                        end();
                        sStartOver = true;
                        begin(launcher, launcher.isAppsCustomizeVisibleOrOpening());
                        sInstance.makeAll();
                        IconSet.startIsOver();
                    } else if (mFront != null) {
                        mHandler.postDelayed(mAsk, BUSY_MS);
                    }
                    return false;
                });
            } else if (launcher != null) {
                mHandler.postDelayed(mAsk, BUSY_MS);
            }
        }

        private void end() {
            mApp.unregisterActivityLifecycleCallbacks(this);
            mHandler.removeCallbacks(mAsk);
        }

        @Override
        public void onActivityResumed(@NonNull Activity activity) {
            if (!(activity instanceof Launcher launcher)) return;
            mFront = launcher;
            mHandler.removeCallbacks(mAsk);
            mHandler.postDelayed(mAsk, BUSY_MS);
        }

        @Override
        public void onActivityPaused(@NonNull Activity activity) {
            if (mFront != activity) return;
            mFront = null;
            mHandler.removeCallbacks(mAsk);
        }

        @Override
        public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle state) {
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

        @Override
        public void onActivityDestroyed(@NonNull Activity activity) {
        }
    }

    // ---------------------------------------------------------------- the drawer

    /** The picture of an app of the drawer, for a view of it or for the picture of its folder. */
    static Drawable of(Context context, AppInfo app) {
        Drawable own = Utilities.createIconDrawable(app.iconBitmap);
        DrawerIcons icons = Looper.myLooper() == Looper.getMainLooper() ? sInstance : null;
        String look = icons == null || app.componentName == null || IconThemes.missing(own) ? null
                : new Look(icons.mApp, icons.mPrefs).of(app.componentName);
        if (look == null) return ShortcutEditor.drawable(context, app, own);
        return icons.new Picture(app, look, own, IconThemes.iconBounds(context, own, false));
    }

    /** The icons bound before this began get their pictures where they are, without a new bind of the list. */
    private void adopt(Launcher launcher, boolean seen) {
        List<PagedViewIcon> views = views(launcher);
        measure(views);
        for (PagedViewIcon icon : views) {
            Drawable shown = icon.getCompoundDrawables()[1];
            if (shown == null || shown instanceof Picture) continue;
            if (icon.getTag() instanceof DrawerFolderItem folder) {
                // The icons in it have nothing to show until they come: a folder that is seen is left as it is
                if (!seen) icon.swapPicture(DrawerFolderStyles.picture(icon.getContext(), folder));
            } else if (icon.getTag() instanceof AppInfo app && of(icon.getContext(), app) instanceof Picture picture) {
                icon.swapPicture(picture);
                // Whichever of the two is ready first is seen. Only now, as the view let go of it by the swap
                picture.setDrawable(shown);
            }
        }
    }

    private void open(Launcher launcher) {
        if (BuildConfig.DEBUG) mFirstDrawRequested = SystemClock.uptimeMillis();
        List<PagedViewIcon> views = views(launcher);
        measure(views);
        mOpenedWaiting = 0;
        for (PagedViewIcon icon : views) {
            Drawable shown = icon.getCompoundDrawables()[1];
            if (shown instanceof Picture picture) {
                picture.opened();
            } else if (shown instanceof LayerDrawable folder) {
                for (int i = 0; i < folder.getNumberOfLayers(); i++) {
                    if (folder.getDrawable(i) instanceof Picture member) member.opened();
                }
            }
        }
        mOpened = mOpenedWaiting == 0 ? 0 : SystemClock.uptimeMillis();
        Log.d(TAG, "The drawer opens with " + views.size() + " icons, " + mOpenedWaiting + " pictures are still to come");
        // Those of new apps, once the drawer has come to rest
        allIn(CHANGED_MS);
    }

    private void measure(List<PagedViewIcon> views) {
        for (PagedViewIcon icon : views) {
            Drawable shown = icon.getCompoundDrawables()[1];
            if (shown != null && icon.getWidth() > 0 && shown.getBounds().width() > 0) {
                mSide = shown.getBounds().width();
                return;
            }
        }
    }

    private static List<PagedViewIcon> views(Launcher launcher) {
        List<PagedViewIcon> out = new ArrayList<>();
        if (launcher.mAppsCustomizeTabHost != null) find(launcher.mAppsCustomizeTabHost, out);
        return out;
    }

    private static void find(ViewGroup group, List<PagedViewIcon> out) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof PagedViewIcon icon) out.add(icon);
            else if (child instanceof ViewGroup inner) find(inner, out);
        }
    }

    private void allIn(long delayMs) {
        mMain.removeCallbacks(mAll);
        mMain.postDelayed(mAll, delayMs);
    }

    // Two snapshots only for slow rounds. Never take the delivery lock or
    // change the scheduling of a worker in order to diagnose a missing end.
    private void reportPending() {
        if (mAllOrdered == 0) return;
        int queued = 0, running = 0, ready = 0;
        for (Job job : mJobs.values()) {
            if (!job.taken.get()) queued++;
            else if (job.finished == 0) running++;
            else ready++;
        }
        String summary = roundSummary()
                + " queued=" + queued + " running=" + running + " awaitingDelivery=" + ready
                + " readCrcMs=" + mDecodeTimes.readNs / 1_000_000L;
        Log.d(TAG, "Drawer progress pending" + summary);
        LogcatWorker.noteDrawerRound("pending", summary);
    }

    private String roundSummary() {
        return " round=" + mRound + " elapsedMs=" + (SystemClock.uptimeMillis() - mAllOrdered)
                + " initial=" + mInitialJobs + " delivered=" + mDelivered + " kept=" + mAllKept;
    }

    private void endDiagnostics(String reason) {
        mMain.removeCallbacks(mCheckProgress);
        if (reason != null) {
            String summary = roundSummary();
            Log.d(TAG, "Drawer progress " + reason + summary);
            LogcatWorker.noteDrawerRound(reason, summary);
        }
    }

    /** Orders the pictures of all apps that have none, or one made from something else. */
    private void makeAll() {
        Launcher launcher = Launcher.getLauncher();
        if (launcher == null || !sStartOver) return;
        // What nobody waits for and was not begun may be for an older look
        mJobs.values().removeIf(job -> job.waiting.isEmpty() && job.taken.compareAndSet(false, true));
        Look looks = new Look(mApp, mPrefs);
        int side = side(0), ordered = 0;
        long room = budget();
        for (AppInfo app : launcher.drawerApps()) {
            // The apps after this would only take the places of those before
            if ((room -= 4L * side * side) < 0) break;
            if (app.componentName == null || app.iconBitmap == null || app.iconBitmap.isRecycled()) continue;
            String look = looks.of(app.componentName);
            Made made = look == null ? null : mMade.get(app.componentName);
            if (look == null || (made != null && made.from(look, app.iconBitmap) && made.side >= side)) continue;
            order(app, look, side, false, false);
            ordered++;
        }
        if (ordered == 0) {
            if (mJobs.isEmpty() && mAllOrdered != 0) {
                if (BuildConfig.DEBUG) endDiagnostics("cancelled");
                mAllOrdered = 0;
            }
            return;
        }
        if (BuildConfig.DEBUG && mAllOrdered != 0) endDiagnostics("superseded");
        mAllOrdered = SystemClock.uptimeMillis();
        mAllKept = 0;
        mLookupMs = mChecksumMs = mDecodeMs = mMaxDeliveryMs = mMaxQueueMs = mWorkerCpuMs = 0;
        if (BuildConfig.DEBUG) {
            mDecodeTimes = new IconSetFile.DecodeTimes();
            mDecodeCpuMs = 0;
            mRound++;
            mInitialJobs = mJobs.size();
            mDelivered = 0;
            LogcatWorker.noteDrawerRound("ordered", "round=" + mRound + " initial=" + mInitialJobs
                    + " (uptime " + mAllOrdered + ")");
            mMain.postDelayed(mCheckProgress, 10_000);
            mMain.postDelayed(mCheckProgress, 25_000);
        }
        Log.d(TAG, "The pictures of " + ordered + " apps are made ahead at " + side + " px"
                + (BuildConfig.DEBUG ? " round=" + mRound : ""));
    }

    private int side(int shown) {
        return Math.max(1, Math.min(IconStyle.MAX_RENDER_SIZE, Math.max(mSide, shown)));
    }

    // ---------------------------------------------------------------- what a picture depends on

    /** All a picture depends on but the app's own icon and the size, read once for any number of apps. */
    private static final class Look {
        private final SharedPreferences mPrefs;
        private final boolean mLate;
        private final boolean mShaped;
        private final String mCommon;
        /** What follows is of this process and this day only. */
        private static final String NOW = "|~";

        Look(Context app, SharedPreferences prefs) {
            mPrefs = prefs;
            IconTarget drawer = IconTarget.DRAWER;
            String pack = drawer.pack(prefs);
            IconVariant variant = drawer.variant(prefs);
            boolean external = !pack.isEmpty() && !MarshmallowIcons.PACK.equals(pack);
            mShaped = !LegacyIcons.NONE.equals(drawer.shape(prefs));
            mLate = external || variant == IconVariant.MATERIAL || mShaped;
            // Both pairs: the apps a pack does not have can be in Material You beside a pack in the user's colours
            IconColors colors = variant == IconVariant.CUSTOM ? drawer.colors(app, prefs, pack) : IconColors.defaults(app);
            Configuration config = app.getResources().getConfiguration();
            mCommon = "|" + drawer.signature(prefs, 0) + "|" + colors.packed() + "|"
                    + IconColors.defaults(app).packed() + "|" + config.densityDpi + "|"
                    + (config.uiMode & Configuration.UI_MODE_NIGHT_MASK) + "|" + config.getLocales().toLanguageTags()
                    + NOW + (external ? IconThemes.packRevision(pack) + ":" + LocalDate.now().toEpochDay() : "");
        }

        /** The part of a look that is the same after a reboot and on the next day. */
        static String lasting(String look) {
            return look.substring(0, look.lastIndexOf(NOW));
        }

        /** Null for an icon that is there at once as it is. */
        @Nullable
        String of(ComponentName app) {
            String mode = mPrefs.getString(ShortcutEditor.key(app) + "mode", "");
            boolean late = mode.startsWith("icon-") || IconColors.ofMode(mode) != null
                    || ("original".equals(mode) ? mShaped : mLate);
            return late ? mode + mCommon : null;
        }
    }

    // ---------------------------------------------------------------- making them

    /** One picture to make. It may be ordered twice, the second time because it is seen now, and is made once. */
    private final class Job implements Runnable {
        final AppInfo app;
        final Bitmap source;
        final String look;
        final int side;
        final AtomicBoolean taken = new AtomicBoolean();
        final List<WeakReference<Picture>> waiting = new ArrayList<>();
        volatile boolean soon;
        final long queuedAt = BuildConfig.DEBUG ? SystemClock.uptimeMillis() : 0;
        long began, lookup, checksum, decode, cpu;
        volatile long finished;
        IconSetFile.DecodeTimes decodeTimes;
        long decodeCpu;
        /** Completed while hidden, guarded by mCompleted until handed to the main thread. */
        Runnable delivery;
        /** It was there from the last time. */
        volatile boolean kept;

        Job(AppInfo app, String look, int side) {
            this.app = app;
            this.source = app.iconBitmap;
            this.look = look;
            this.side = side;
        }

        @Override
        public void run() {
            if (!taken.compareAndSet(false, true)) return;
            if (BuildConfig.DEBUG) {
                began = SystemClock.uptimeMillis();
                cpu = SystemClock.currentThreadTimeMillis();
            }
            Drawable live = null;
            Bitmap bitmap = null;
            try {
                String key = IconSet.night(mApp) + app.componentName.flattenToShortString(), from = madeFrom();
                if (BuildConfig.DEBUG) lookup = SystemClock.uptimeMillis() - began;
                if (BuildConfig.DEBUG) decodeTimes = new IconSetFile.DecodeTimes(android.os.Debug::threadCpuTimeNanos);
                long decodeCpuStart = StartupTiming.cpuMillis();
                Bitmap ready = IconSet.DRAWER.bitmap(mApp, key, from, decodeTimes);
                if (BuildConfig.DEBUG) {
                    decode = SystemClock.uptimeMillis() - began - lookup;
                    decodeCpu = StartupTiming.cpuMillis() - decodeCpuStart;
                }
                if (ready != null && ready.getWidth() >= side) {
                    // Avoid queuing GPU uploads for the entire hidden grid alongside PiP.
                    if (soon) ready.prepareToDraw();
                    kept = true;
                    deliver(this, new Made(look, source, ready.getWidth(), ready), null);
                    return;
                }
                Drawable icon = render(mApp, app, source);
                if (IconStyle.live(icon)) {
                    live = icon;
                } else {
                    bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
                    icon.setBounds(0, 0, side, side);
                    icon.draw(new Canvas(bitmap));
                    if (soon) bitmap.prepareToDraw();
                    // Not one that the settings changed under the hand, nor one of this day only
                    if (from != null && look.equals(new Look(mApp, mPrefs).of(app.componentName))
                            && !IconThemes.daily(mApp, app.componentName, IconTarget.DRAWER)) {
                        IconSet.DRAWER.put(key, from, bitmap);
                    }
                }
            } catch (RuntimeException | OutOfMemoryError e) {
                Log.w(TAG, "The app's own icon is shown for " + app.componentName + ": " + e);
                live = null;
                bitmap = source;
            }
            Made made = new Made(look, source, side, bitmap);
            deliver(this, made, live);
        }

        /** All that the picture is made from, for the next start; null when a part of it is not known. */
        @Nullable
        private String madeFrom() {
            String pack = IconTarget.DRAWER.pack(mPrefs);
            String own = IconSet.stamp(mApp, app.componentName.getPackageName());
            String packs = pack.isEmpty() || MarshmallowIcons.PACK.equals(pack) ? "" : IconSet.stamp(mApp, pack);
            if (own == null || packs == null) return null;
            long start = BuildConfig.DEBUG ? SystemClock.uptimeMillis() : 0;
            String icon = IconSet.checksum(source);
            if (BuildConfig.DEBUG) checksum = SystemClock.uptimeMillis() - start;
            return icon == null ? null : Look.lasting(look) + "|" + own + "|" + packs + "|" + icon + "|"
                    + IconThemes.cachedLegacy(app.componentName);
        }
    }

    /**
     * The icon as {@link ShortcutEditor#drawable} has it for the drawer, which reads and shapes it here and now off the main
     * thread. It is made from a copy of the app's icon: the shaped pictures are kept by the icon they were made from, one
     * for each, and the home screen may have the same app in another shape.
     */
    private static Drawable render(Context context, AppInfo app, Bitmap source) {
        Bitmap copy = source.copy(Bitmap.Config.ARGB_8888, false);
        // A pack's picture shares its state with every other drawable of it, and the main thread may draw one now
        return ShortcutEditor.drawable(context, app, Utilities.createIconDrawable(copy == null ? source : copy)).mutate();
    }

    /** @param alone not shared with another view, for a clock that ticks in each of them */
    private Job order(AppInfo app, String look, int side, boolean soon, boolean alone) {
        Job job = alone ? null : mJobs.get(app.componentName);
        if (job == null || job.source != app.iconBitmap || job.side < side || !job.look.equals(look)) {
            job = new Job(app, look, side);
            if (!alone) mJobs.put(app.componentName, job);
            job.soon = soon;
            (soon ? mSoon : mLater).execute(job);
        } else if (soon && !job.soon) {
            job.soon = true;
            // It can already be rendered and waiting for the hidden batch. Promote the
            // result too, so opening the drawer does not wait behind unrelated icons.
            synchronized (mCompleted) {
                if (job.delivery != null) {
                    mCompleted.remove(job);
                    mMain.post(job.delivery);
                    job.delivery = null;
                } else if (!job.taken.get()) {
                    mSoon.execute(job);
                }
            }
        }
        return job;
    }

    // Keep an open drawer responsive even if a large hidden grid is finishing at once.
    // The background worker never inspects the main thread's view or job lists.
    private final ArrayDeque<Job> mCompleted = new ArrayDeque<>();
    private boolean mBatchScheduled;
    private static final int MAX_DELIVERIES = 12;
    private final Runnable mBatch = this::deliverBatch;
    private boolean mBatchDelayed;

    private void deliver(Job job, Made made, @Nullable Drawable clock) {
        if (BuildConfig.DEBUG) {
            job.finished = SystemClock.uptimeMillis();
            job.cpu = SystemClock.currentThreadTimeMillis() - job.cpu;
        }
        Runnable deliver = () -> arrived(job, made, clock);
        synchronized (mCompleted) {
            if (job.soon) {
                mMain.post(deliver);
                return;
            }
            job.delivery = deliver;
            mCompleted.addLast(job);
            if (!mBatchScheduled) {
                mBatchScheduled = true;
                mBatchDelayed = true;
                mMain.postDelayed(mBatch, 12);
            } else if (mBatchDelayed && mCompleted.size() >= MAX_DELIVERIES) {
                mBatchDelayed = false;
                mMain.removeCallbacks(mBatch);
                mMain.post(mBatch);
            }
        }
    }

    private void deliverBatch() {
        long start = SystemClock.uptimeMillis();
        synchronized (mCompleted) {
            // A worker can promote the timer while its callback is being dispatched.
            mMain.removeCallbacks(mBatch);
            mBatchDelayed = false;
        }
        for (int i = 0; i < MAX_DELIVERIES; i++) {
            Runnable next;
            synchronized (mCompleted) {
                Job job = mCompleted.pollFirst();
                if (job == null) {
                    mBatchScheduled = false;
                    return;
                }
                next = job.delivery;
                job.delivery = null;
            }
            next.run();
            if (SystemClock.uptimeMillis() - start >= 2) break;
        }
        synchronized (mCompleted) {
            mBatchScheduled = !mCompleted.isEmpty();
            if (mBatchScheduled) mMain.post(mBatch);
        }
    }

    private void arrived(Job job, Made made, @Nullable Drawable clock) {
        boolean newest = mJobs.get(job.app.componentName) == job;
        if (newest) mJobs.remove(job.app.componentName);
        // A clock has no place in the map of the orders after the first
        if (newest || clock != null) mMade.put(job.app.componentName, made);
        if (newest && job.kept) mAllKept++;
        if (BuildConfig.DEBUG && newest && mAllOrdered != 0) {
            mLookupMs += job.lookup;
            mChecksumMs += job.checksum;
            mDecodeMs += job.decode;
            if (job.decodeTimes != null) mDecodeTimes.add(job.decodeTimes);
            mDecodeCpuMs += job.decodeCpu;
            mWorkerCpuMs += job.cpu;
            mMaxDeliveryMs = Math.max(mMaxDeliveryMs, SystemClock.uptimeMillis() - job.finished);
            mMaxQueueMs = Math.max(mMaxQueueMs, job.began - job.queuedAt);
            mDelivered++;
        }
        if (mAllOrdered != 0 && mJobs.isEmpty()) {
            if (BuildConfig.DEBUG) {
                endDiagnostics(null);
                String metrics = "lookupMs=" + mLookupMs
                    + " decodeMs=" + mDecodeMs + " cpuMs=" + mWorkerCpuMs + " maxQueueMs=" + mMaxQueueMs
                    + " maxDeliveryMs=" + mMaxDeliveryMs + " checksumMs=" + mChecksumMs
                    + " indexMs=" + mDecodeTimes.indexNs / 1_000_000L
                    + " allocateMs=" + mDecodeTimes.allocateNs / 1_000_000L
                    + " readCrcMs=" + mDecodeTimes.readNs / 1_000_000L
                    + " verifyMs=" + mDecodeTimes.verifyNs / 1_000_000L
                    + " wordsMs=" + (mDecodeTimes.readNs - mDecodeTimes.verifyNs) / 1_000_000L
                    + " readCpuMs=" + mDecodeTimes.readCpuNs / 1_000_000L
                    + " maxReadMs=" + mDecodeTimes.maxReadNs / 1_000_000L
                    + " packedBytes=" + mDecodeTimes.packedBytes
                    + " directReads=" + mDecodeTimes.directReads + " failedCrc=" + mDecodeTimes.failedCrc
                    + " unpackMs=" + mDecodeTimes.unpackNs / 1_000_000L
                    + " copyMs=" + mDecodeTimes.copyNs / 1_000_000L
                    + " decodeCpuMs=" + mDecodeCpuMs
                    + " (uptime " + SystemClock.uptimeMillis() + ")" + roundSummary();
                LogcatWorker.noteDrawerRound("completed", metrics);
                Log.d(TAG, "Drawer jobs " + metrics);
            }
            Log.d(TAG, "The pictures of all apps are there after " + (SystemClock.uptimeMillis() - mAllOrdered) + " ms, "
                    + mAllKept + " of them from the last time");
            mAllOrdered = 0;
        }
        Drawable free = clock;
        for (WeakReference<Picture> reference : job.waiting) {
            Picture picture = reference.get();
            if (picture == null || picture.mJob != job) continue;
            if (picture.mCounted) mOpenedWaiting--;
            picture.mCounted = false;
            picture.show(made, free);
            free = null;
        }
        if (job.waiting.isEmpty()) return;
        Launcher launcher = Launcher.getLauncher();
        if (launcher != null) launcher.drawerPicturesArrived();
        if (mOpened != 0 && mOpenedWaiting <= 0) {
            Log.d(TAG, "The pictures in view are there " + (SystemClock.uptimeMillis() - mOpened) + " ms after the opening");
            mOpened = 0;
        }
    }

    // ---------------------------------------------------------------- one view's picture

    /** A wrapper without a drawable fails in the picture of a folder. */
    private static Drawable empty() {
        return new ColorDrawable(Color.TRANSPARENT);
    }

    /**
     * The picture of an app in one view. While its own is being made it shows the last one that was made of the app, or the
     * drawable it wraps: the one that was in the view before, or its clock.
     */
    final class Picture extends DrawableWrapper {
        private final AppInfo mAppInfo;
        private final String mLook;
        private final Drawable mOwn;
        private final Paint mPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        @Nullable
        private Made mShown;
        @Nullable
        private Job mJob;
        private boolean mClock;
        private boolean mCounted;
        private final boolean mReady;

        private Picture(AppInfo app, String look, Drawable own, Rect bounds) {
            super(empty());
            mAppInfo = app;
            mLook = look;
            mOwn = own;
            mShown = mMade.get(app.componentName);
            setBounds(bounds);
            mReady = true;
            want(false);
        }

        /** Whether what is shown is the picture itself, at this size or a larger one. */
        boolean complete(int side) {
            return mShown != null && mShown.from(mLook, mAppInfo.iconBitmap) && (mShown.bitmap == null ? mClock : mShown.side >= side);
        }

        /** Orders the picture unless it is there. One in view, or in a drawer that opens, comes before all others. */
        private void want(boolean seen) {
            int side = side(Math.max(getBounds().width(), getBounds().height()));
            if (mAppInfo.iconBitmap == null || complete(side)) return;
            if (!seen) {
                Launcher launcher = Launcher.getLauncher();
                seen = launcher != null && launcher.isAppsCustomizeVisibleOrOpening();
            }
            if (mJob != null && mJob.side >= side && (mJob.soon || !seen)) return;
            boolean clock = mShown != null && mShown.bitmap == null && mShown.from(mLook, mAppInfo.iconBitmap);
            Job job = order(mAppInfo, mLook, side, seen, clock);
            if (job == mJob) return;
            mJob = job;
            job.waiting.add(new WeakReference<>(this));
        }

        private void opened() {
            want(true);
            mCounted = mJob != null;
            if (mCounted) mOpenedWaiting++;
        }

        private void show(Made made, @Nullable Drawable clock) {
            mJob = null;
            mShown = made;
            mClock = clock != null;
            // Another view took the clock that came: this one orders its own
            if (made.bitmap != null || mClock) setDrawable(mClock ? clock : empty());
            else want(true);
            invalidateSelf();
        }

        @Override
        protected void onBoundsChange(@NonNull Rect bounds) {
            super.onBoundsChange(bounds);
            if (mReady && !bounds.isEmpty()) want(false);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) return;
            want(true);
            Bitmap bitmap = mShown == null ? null : mShown.bitmap;
            if (bitmap == null || bitmap.isRecycled()) {
                super.draw(canvas);
                return;
            }
            // Of an app in the picture of a folder
            if (!bitmap.hasMipMap() && bounds.width() * 5 < bitmap.getWidth() * 3) bitmap.setHasMipMap(true);
            canvas.drawBitmap(bitmap, null, bounds, mPaint);
            if (BuildConfig.DEBUG && mFirstDrawRequested != 0) {
                long now = SystemClock.uptimeMillis();
                Log.d(TAG, "Drawer first picture drawn after " + (now - mFirstDrawRequested)
                        + " ms (uptime " + now + ")");
                mFirstDrawRequested = 0;
            }
        }

        @Override
        public void setAlpha(int alpha) {
            super.setAlpha(alpha);
            mPaint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public int getAlpha() {
            return mPaint.getAlpha();
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter filter) {
            super.setColorFilter(filter);
            mPaint.setColorFilter(filter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }

        @Override
        public int getIntrinsicWidth() {
            return mOwn.getIntrinsicWidth();
        }

        @Override
        public int getIntrinsicHeight() {
            return mOwn.getIntrinsicHeight();
        }
    }
}
