package com.syu.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.PixelCopy;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;


import com.android.launcher66.HomePrefs;
import com.android.launcher66.LauncherApplication;
import com.android.launcher66.settings.Helpers;
import com.android.launcher66.settings.Keys;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;

/**
 * Cosmetic launch cover for an embedded app.
 */
public final class WindowHostSplash {

    private static final String TAG = "WindowHostSplash";

    /** How often the pane's display is polled for visible content. */
    static final long POLL_MS = 50L;
    /**
     * ActivityTaskManager reports a stack VISIBLE as soon as the activity is resumed -- which is
     * still ~200 ms before its first frame is composited. Dismissing on the bare visible flag therefore
     * uncovers a black pane for a moment. Two things guard against that: the flag has to hold for
     * STABLE_POLLS consecutive polls, and we still sit on it for SETTLE_MS afterwards.
     *
     * With POLL_MS at 50 the two stable polls already cover 100 ms of that gap, so the settle only
     * has to cover the rest.
     */
    static final long SETTLE_MS = 280L;
    static final int  STABLE_POLLS = 2;
    /** getAllStackInfos() is a binder round-trip; one snapshot serves every pane. */
    private static final long SNAPSHOT_TTL_MS = 50L;
    /**
     * Fade-out duration.
     * A slower fade also blurs whatever residual flash is left underneath.
     */
    private static final long FADE_MS = 180L;

    private static final String TAG_KEY = "WindowHostSplash#cover";

    /** Which package a live cover is currently showing, so attach() can update it in place. */
    private static final Map<View, String> coverPackage = new java.util.WeakHashMap<>();

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /**
     * Every attach() bumps a cover's generation. A dismissal scheduled for an older generation is
     * abandoned, so re-covering a pane (e.g. the drag cover being re-raised, or a handoff cover
     * going up while a previous fade was still pending) can never be undone by the stale timer.
     */
    private static final Map<View, int[]> coverGeneration = new java.util.WeakHashMap<>();
    /** Active synchronised reveal, if any (see beginSyncedReveal). */
    private static RevealGroup sGroup;
    private static long snapshotAtMs = 0L;
    private static java.util.HashSet<Integer> snapshot = null;
    private static final Map<String, Integer> colorCache = new ConcurrentHashMap<>();

    /**
     * Icon cache.
     *
     * getApplicationIcon() is a PackageManager binder round-trip that also parses the target's
     * resources. Measured on the head unit it blocked the launcher's main thread for 100-400 ms
     * per package, once per pane, right inside the launch window -- which is where the stagger
     * between pane openings went from 250 ms to 550 ms. The icon of a configured PiP package
     * never changes while the launcher runs, so it is fetched once and reused.
     *
     * ConstantState rather than the Drawable itself: a Drawable carries mutable bounds and a
     * callback, so handing the same instance to several ImageViews makes them fight over it.
     */
    private static final Map<String, Drawable.ConstantState> iconStateCache = new ConcurrentHashMap<>();
    /** Packages whose icon lookup failed, so a missing package is not re-queried on every attach. */
    private static final java.util.Set<String> iconMisses =
            java.util.Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());

    private static final ExecutorService PREWARM_EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "SplashPrewarm");
        t.setPriority(Thread.MIN_PRIORITY);
        t.setDaemon(true);
        return t;
    });

    /** Resolved once: SharedPreferences and Helpers used to be built on every repaint(). */
    private static volatile SharedPreferences sPrefs;
    private static volatile Helpers sHelpers;

    private WindowHostSplash() { }

    // =====================================================================================
    // Icon cache
    // =====================================================================================

    /**
     * Loads the icons and plate colours for the given packages off the main thread.
     *
     * Call this before the panes are built. Everything repaint() needs is then already in the
     * cache and the cover goes up without a single binder call on the main thread.
     */
    public static void prewarm(final Context ctx, final Collection<String> packages) {
        if (ctx == null || packages == null || packages.isEmpty()) return;
        Context app = ctx.getApplicationContext();
        if (Keys.COVER_SPLASH_TRANSPARENT.equals(coverSplashMode(prefs(app)))) return;
        for (String pkg : packages) {
            if (pkg != null && !pkg.isEmpty()) prepare(app, pkg, null);
        }
    }

    private static final class IconRead {
        final java.util.ArrayList<java.lang.ref.WeakReference<ImageView>> targets = new java.util.ArrayList<>();
    }

    // Only the identity and publication of a read are guarded. Never hold this lock across
    // PackageManager, rendering, creating a Drawable or touching a view.
    private static final Map<String, IconRead> reads = new HashMap<>();

    private static void prepare(Context app, String pkg, ImageView target) {
        IconRead read;
        synchronized (reads) {
            if (iconMisses.contains(pkg)) return;
            if (iconStateCache.containsKey(pkg) && colorCache.containsKey(pkg)) {
                if (target == null) return;
                read = null;
            } else {
                IconRead pending = reads.get(pkg);
                read = pending != null ? pending : new IconRead();
                if (target != null) read.targets.add(new java.lang.ref.WeakReference<>(target));
                if (pending != null) return;
                reads.put(pkg, read);
            }
        }
        if (read == null) {
            // Publication raced the initial cache check. attach() may still be adding the view.
            MAIN.post(() -> fill(target, pkg));
        } else {
            PREWARM_EXEC.execute(() -> readIcon(app, pkg, read));
        }
    }

    private static Drawable cachedIcon(Context ctx, String pkg) {
        Drawable.ConstantState state = iconStateCache.get(pkg);
        if (state == null) return null;
        try { return state.newDrawable(ctx.getResources()); } catch (Throwable ignored) { return null; }
    }

    private static void readIcon(Context app, String pkg, IconRead read) {
        synchronized (reads) {
            if (reads.get(pkg) != read) return;
        }
        long start = SystemClock.uptimeMillis();
        Drawable.ConstantState state = null;
        Integer plate = colorCache.get(pkg);
        try {
            Drawable icon = cachedIcon(app, pkg);
            if (icon == null) icon = app.getPackageManager().getApplicationIcon(pkg);
            if (icon != null) {
                state = icon.getConstantState();
                if (state == null) {
                    int size = Math.min(256, Math.max(72,
                            Math.round(app.getResources().getDisplayMetrics().density * 72)));
                    icon = new BitmapDrawable(app.getResources(), rasterize(icon, null, size));
                    state = icon.getConstantState();
                }
                // Do not publish even a colour from a package invalidated while reading.
                if (plate == null) plate = backgroundFor(null, icon);
            }
        } catch (Throwable ignored) {
            state = null;
        }
        synchronized (reads) {
            if (reads.get(pkg) != read) return;
            reads.remove(pkg);
            if (state == null) {
                iconMisses.add(pkg);
            } else {
                colorCache.put(pkg, plate);
                iconStateCache.put(pkg, state);
            }
        }
        if (com.android.launcher66.BuildConfig.DEBUG) Log.d(TAG, "splash read " + pkg
                + " ready=" + (state != null) + " ms=" + (SystemClock.uptimeMillis() - start)
                + " waiting=" + read.targets.size());
        if (state != null && !read.targets.isEmpty()) MAIN.post(() -> {
            for (java.lang.ref.WeakReference<ImageView> ref : read.targets) fill(ref.get(), pkg);
        });
    }

    private static void fill(ImageView target, String pkg) {
        // Every repaint replaces the child, even if the package changes away and back.
        if (target == null || !(target.getParent() instanceof FrameLayout cover)
                || cover.getParent() == null || !pkg.equals(coverPackage.get(cover))) return;
        Drawable icon = cachedIcon(cover.getContext(), pkg);
        if (icon == null) return;
        if (Keys.COVER_SPLASH_ICON.equals(coverSplashMode(prefs(cover.getContext())))) {
            Integer color = colorCache.get(pkg);
            if (color != null) cover.setBackgroundColor(color);
        }
        target.setImageDrawable(icon);
    }

    /** Cached icon for a package, loading it synchronously only if the prewarm has not run. */
    private static Drawable iconFor(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return null;

        Drawable.ConstantState state = iconStateCache.get(pkg);
        if (state != null) {
            try {
                return state.newDrawable(ctx.getResources());
            } catch (Throwable ignore) {
                // Fall through and reload.
            }
        }
        if (iconMisses.contains(pkg)) return null;

        Drawable loaded = loadIconUncached(ctx, pkg);
        if (loaded == null) return null;
        Drawable.ConstantState cached = iconStateCache.get(pkg);
        if (cached != null) {
            try { return cached.newDrawable(ctx.getResources()); } catch (Throwable ignore) { }
        }
        return loaded;
    }

    /** Legacy synchronous path for FYT and non-launch covers. */
    private static Drawable loadIconUncached(Context ctx, String pkg) {
        try {
            Drawable icon = ctx.getPackageManager().getApplicationIcon(pkg);
            if (icon == null) { iconMisses.add(pkg); return null; }
            Drawable.ConstantState state = icon.getConstantState();
            if (state != null) iconStateCache.put(pkg, state);
            return icon;
        } catch (Throwable t) {
            iconMisses.add(pkg);
            return null;
        }
    }

    /** Drops the cached icon for a package, e.g. after it was updated or uninstalled. */
    public static void invalidateIcon(String pkg) {
        if (pkg == null) return;
        synchronized (reads) {
            reads.remove(pkg);
            iconStateCache.remove(pkg);
            iconMisses.remove(pkg);
            colorCache.remove(pkg);
        }
    }

    private static SharedPreferences prefs(Context ctx) {
        SharedPreferences p = sPrefs;
        if (p == null) {
            p = HomePrefs.of(ctx.getApplicationContext());
            sPrefs = p;
        }
        return p;
    }

    private static Helpers helpers() {
        Helpers h = sHelpers;
        if (h == null) {
            h = new Helpers();
            sHelpers = h;
        }
        return h;
    }

    // =====================================================================================
    // Synchronised reveal
    // =====================================================================================
    //
    // A "swap everything" gesture runs two separate swaps, and each of them settles on its own
    // schedule, so the covers used to come down one after another. Worse: swapActivityViewSurfaces()
    // blocks the main thread for ~350 ms (Thread.sleep(25) in a polling loop), so whatever is on
    // screen is frozen for that whole time.
    //
    // beginSyncedReveal(n) makes the next n covers wait for each other: whichever is ready first
    // parks its fade until all n are ready, or until the group times out. The result is one
    // simultaneous transition instead of a staggered one.

    private static final class RevealGroup {
        final int expected;
        final java.util.ArrayList<Runnable> fades = new java.util.ArrayList<>();
        /** When beginSyncedReveal() armed this group, for the timing log in fireGroup(). */
        final long startedAtMs = SystemClock.uptimeMillis();
        boolean fired;
        RevealGroup(int expected) { this.expected = Math.max(1, expected); }
    }

    /**
     * @param expectedMembers how many covers will take part -- must match the number of panes that
     *                        actually get covered, otherwise the group waits for the timeout
     * @param timeoutMs       backstop; after this the covers still up are revealed regardless
     */
    public static void beginSyncedReveal(int expectedMembers, long timeoutMs) {
        final RevealGroup g = new RevealGroup(expectedMembers);
        sGroup = g;
        MAIN.postDelayed(() -> fireGroup(g), Math.max(250L, timeoutMs));
        Log.i(TAG, "beginSyncedReveal: expecting " + expectedMembers + " covers");
    }

    /** Cancels a pending synchronised reveal without revealing anything. */
    public static void cancelSyncedReveal() {
        RevealGroup g = sGroup;
        sGroup = null;
        if (g != null) {
            Log.i(TAG, "syncedReveal: cancelled with " + g.fades.size() + "/" + g.expected
                    + " members after " + (SystemClock.uptimeMillis() - g.startedAtMs) + " ms");
            g.fades.clear();
        }
    }

    /** Fades now, or parks the fade in the active group when this cover is part of one. */
    private static void reveal(boolean syncable, Runnable fade) {
        if (syncable) joinReveal(fade);
        else runQuietly(fade);
    }

    /**
     * Gives a barrier slot back without anything to fade. Used by every early exit in
     * dismissKeyed(): a member that silently disappears would otherwise hold the whole group
     * hostage until its timeout.
     */
    private static void releaseMember(boolean syncable) {
        if (syncable) joinReveal(null);
    }

    private static void joinReveal(Runnable fade) {
        RevealGroup g = sGroup;
        if (g == null || g.fired) { runQuietly(fade); return; }

        g.fades.add(fade);   // null == member released its slot with nothing to fade
        Log.i(TAG, "syncedReveal: member " + g.fades.size() + "/" + g.expected
                + " ready after " + (SystemClock.uptimeMillis() - g.startedAtMs) + " ms"
                + (fade == null ? " (released slot, nothing to fade)" : ""));
        if (g.fades.size() >= g.expected) fireGroup(g);
    }

    private static void fireGroup(RevealGroup g) {
        if (g == null || g.fired) return;
        g.fired = true;
        if (sGroup == g) sGroup = null;

        // The single point where a synchronised reveal actually uncovers the panes, whether the
        // last member arrived or the backstop fired. The fade itself still takes FADE_MS after this.
        boolean allReady = g.fades.size() >= g.expected;
        Log.i(TAG, "syncedReveal: uncovering " + g.fades.size() + "/" + g.expected
                + " covers after " + (SystemClock.uptimeMillis() - g.startedAtMs) + " ms"
                + (allReady ? " (all members ready)" : " (TIMEOUT backstop)")
                + ", fade " + FADE_MS + " ms");

        for (Runnable r : g.fades) runQuietly(r);
        g.fades.clear();
    }

    // =====================================================================================
    // Public API
    // =====================================================================================

    /**
     * Adds (or refreshes) the splash cover on top of everything already in paneHost.
     * Safe to call repeatedly; the cover is reused.
     */
    public static View attach(ViewGroup paneHost, String pkg) {
        return attach(paneHost, TAG_KEY, pkg, null);
    }

    static View attachLaunch(ViewGroup paneHost, String pkg) {
        return attach(paneHost, TAG_KEY, pkg, null, false, !LauncherApplication.isFytDevice());
    }

    /**
     * Adds (or refreshes) a cover inside container, identified by key.
     * If a cover for this key already exists it is REUSED and, when the package changed, its icon
     * and background are swapped in place -- no remove/re-add, so no flicker.
     */
    public static View attach(ViewGroup container, String key, String pkg, ViewGroup.LayoutParams lp) {
        return attach(container, key, pkg, lp, false);
    }

    /**
     * @param keepExistingIcon when a cover for this key is already up, leave its icon alone.
     *        A swap should show ONE icon for its whole duration -- the app that was there when it
     *        started -- and then fade straight to the incoming app. Repainting mid-swap produces
     *        the "old splash, then new splash, then the app" sequence.
     */
    public static View attach(ViewGroup container, String key, String pkg,
                              ViewGroup.LayoutParams lp, boolean keepExistingIcon) {
        return attach(container, key, pkg, lp, keepExistingIcon, false);
    }

    private static View attach(ViewGroup container, String key, String pkg,
                               ViewGroup.LayoutParams lp, boolean keepExistingIcon, boolean async) {
        if (container == null) return null;
        try {
            View existing = container.findViewWithTag(key);
            if (existing != null) {
                try { existing.animate().cancel(); } catch (Throwable ignore) { }
                existing.setAlpha(1f);
                existing.setVisibility(View.VISIBLE);

                String shown = coverPackage.get(existing);
                if (!keepExistingIcon && pkg != null && !pkg.equals(shown)
                        && existing instanceof FrameLayout) {
                    repaint((FrameLayout) existing, pkg, async);
                }
                if (lp != null) existing.setLayoutParams(lp);
                existing.bringToFront();
                bumpGeneration(existing);
                return existing;
            }

            View cover = build(container.getContext(), pkg, async);
            cover.setTag(key);
            bumpGeneration(cover);
            Log.d(TAG, "cover up: " + key + " " + pkg);
            container.addView(cover, lp != null ? lp : new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            cover.bringToFront();
            return cover;
        } catch (Throwable t) {
            Log.w(TAG, "attach failed for " + pkg, t);
            return null;
        }
    }

    public static void dismissWhenReady(ViewGroup container, String key, Object paneAV,
                                        long minMs, long maxMs, Runnable onDone) {
        // Keyed == handoff cover, and only those take part in a synchronised reveal. A divider
        // drag or a cold start must never be parked behind a swap barrier that happens to be
        // pending -- it would leave that pane covered (and touch-inert) for up to the group
        // timeout for no reason.
        dismissKeyed(container, key, paneAV, minMs, maxMs, onDone, true);
    }

    /**
     * Same, with an explicit cap. Use a short cap (400-800 ms) for paths where the app is ALREADY
     * running and only its surface is being re-created -- a swap or a divider-drag restore. There
     * the black gap lasts a frame or two, so a long cap would keep the pane covered (and touch
     * inert) far longer than the glitch it hides.
     */
    public static void dismissWhenReady(ViewGroup paneHost, Object paneAV,
                                        long minMs, long maxMs, Runnable onDone) {
        dismissKeyed(paneHost, TAG_KEY, paneAV, minMs, maxMs, onDone, false);
    }

    // Only the launch cover of a phone's hosted display can outlive the
    // ordinary 3.5 s cap. Swaps, divider drags and FYT use their original path.
    static void dismissColdWhenReady(ViewGroup host, Object av, BooleanSupplier started,
                                     long minMs, long maxMs, Runnable done) {
        if (!(av instanceof WindowHostVdView pane) || LauncherApplication.isFytDevice()) {
            dismissWhenReady(host, av, minMs, maxMs, done);
            return;
        }
        View cover = host == null ? null : host.findViewWithTag(TAG_KEY);
        if (cover == null) {
            runQuietly(done);
            return;
        }
        int generation = generationOf(cover);
        long start = SystemClock.uptimeMillis();
        ColdPaneCover state = new ColdPaneCover(start, minMs, maxMs);
        MAIN.postDelayed(new Runnable() {
            // Only the scheduled poll owns the views. A hung readback must not retain them.
            final java.lang.ref.WeakReference<Runnable> wake = new java.lang.ref.WeakReference<>(this);
            long firstVisible = -1, firstProbe = -1;
            long taskCheckMs;
            int probes;
            @Override public void run() {
                if (generationOf(cover) != generation || cover.getParent() != host) return;
                int display = pane.getVirtualDisplayId();
                int surface = pane.surfaceGeneration();
                long now = SystemClock.uptimeMillis();
                boolean launched = started.getAsBoolean();
                Boolean visible = null;
                if (display >= 0 && launched && (state.needsTaskCheck(display, surface)
                        || (state.canRecheck(now) && pane.validLaunchSurface()))) {
                    long before = com.android.launcher66.BuildConfig.DEBUG ? SystemClock.uptimeMillis() : 0;
                    visible = hasVisibleTask(display);
                    if (com.android.launcher66.BuildConfig.DEBUG) taskCheckMs += SystemClock.uptimeMillis() - before;
                }
                if (firstVisible < 0 && Boolean.TRUE.equals(visible)) firstVisible = now - start;
                ColdPaneCover.Action action = state.next(now, display, surface, launched, visible);
                switch (action) {
                    case WAIT -> MAIN.postDelayed(this, state.pollDelay(now));
                    case CHECK_BUFFER -> {
                        if (probes++ == 0) firstProbe = now - start;
                        pane.coldProbeStarted(surface);
                        checkBuffer(pane.launchSurface(), state, wake);
                        MAIN.postDelayed(this, POLL_MS);
                    }
                    case REVEAL, TIMEOUT -> {
                        pane.coldProbeFinished(surface);
                        if (action == ColdPaneCover.Action.REVEAL) pane.coverReady(display, surface);
                        if (com.android.launcher66.BuildConfig.DEBUG) Log.d(TAG, "Cover checks display=" + display
                                + " visibleMs=" + firstVisible + " firstProbeMs=" + firstProbe + " probes=" + probes);
                        Log.d(TAG, "Cold cover " + state.reason() + " after " + (now - start)
                                + " ms (uptime " + now + ") display=" + display + " pkg=" + coverPackage.get(cover));
                        Runnable completion = done;
                        if (com.android.launcher66.BuildConfig.DEBUG) {
                            String detail = "pkg=" + coverPackage.get(cover) + " display=" + display
                                    + " surface=" + surface + pane.coldTiming()
                                    + " coverAt=" + start + " visibleMs=" + firstVisible + " taskCheckMs=" + taskCheckMs
                                    + " firstProbeMs=" + firstProbe + " probes=" + probes + " bufferAt=" + state.bufferAt
                                    + " grace=" + state.usedGrace() + " reason=" + state.reason()
                                    + " fadeAt=" + SystemClock.uptimeMillis();
                            completion = () -> {
                                com.android.launcher66.settings.LogcatWorker.noteStartup("PiP pane",
                                        detail + " removedAt=" + SystemClock.uptimeMillis());
                                runQuietly(done);
                            };
                        }
                        fadeOut(host, cover, generation, completion);
                    }
                }
            }
        }, POLL_MS);
    }

    // A SurfaceHolder callback only means a surface exists. Probe a single
    // pixel off main and keep only the status. Black is a valid first frame.
    private static void checkBuffer(Surface surface, ColdPaneCover state, java.lang.ref.WeakReference<Runnable> wake) {
        int token = state.token();
        if (surface == null || !surface.isValid()) {
            state.result(token, PixelCopy.ERROR_SOURCE_NO_DATA);
            return;
        }
        PREWARM_EXEC.execute(() -> {
            try {
                Bitmap sample = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
                PixelCopy.request(surface, new android.graphics.Rect(0, 0, 1, 1), sample,
                        status -> onColdBuffer(state, token, status, wake), MAIN);
            } catch (RuntimeException unavailable) {
                MAIN.post(() -> state.result(token, PixelCopy.ERROR_SOURCE_INVALID));
            }
        });
    }

    // Main only. A successful read replaces one pending poll. Recheck the cover,
    // display, surface and settle deadline through the normal path before fading.
    static void onColdBuffer(ColdPaneCover state, int token, int status, java.lang.ref.WeakReference<Runnable> wake) {
        if (!state.result(token, status)) return;
        if (com.android.launcher66.BuildConfig.DEBUG) state.bufferAt = SystemClock.uptimeMillis();
        Runnable poll = wake.get();
        if (poll != null) {
            MAIN.removeCallbacks(poll);
            poll.run();
        }
    }

    private static void dismissKeyed(final ViewGroup paneHost, final String key,
                                     final Object paneAV, final long minMs, final long maxMs,
                                     final Runnable onDone, final boolean syncable) {
        if (paneHost == null) { releaseMember(syncable); runQuietly(onDone); return; }

        final View cover = paneHost.findViewWithTag(key);
        if (cover == null) {
            // Nothing to take down here -- but the barrier is still counting on this member.
            // Without this the other covers would hang until the group times out.
            releaseMember(syncable);
            runQuietly(onDone);
            return;
        }

        final int myGeneration = generationOf(cover);
        final long startedAt = SystemClock.uptimeMillis();
        final long deadline = startedAt + Math.max(120L, maxMs);
        final long notBefore = startedAt + Math.max(0L, minMs);

        // Short-cap callers (swap / drag restore) must not sit on the full settle delay.
        final long settleMs = Math.min(SETTLE_MS, Math.max(80L, maxMs / 3));
        final int[] positiveStreak = new int[]{ 0 };

        final Runnable poll = new Runnable() {
            @Override public void run() {
                if (cover.getParent() != paneHost) {
                    releaseMember(syncable);
                    runQuietly(onDone);
                    return;
                }
                if (generationOf(cover) != myGeneration) {
                    releaseMember(syncable);
                    return;
                }

                boolean timedOut = SystemClock.uptimeMillis() >= deadline;
                int displayId = (paneAV != null) ? WindowHostActivityView.getVirtualDisplayId(paneAV) : -1;
                Boolean visible = (displayId >= 0) ? hasVisibleTask(displayId) : Boolean.FALSE;

                if (visible == null) {
                    // Cannot query the display on this ROM -- do not hold the app hostage.
                    MAIN.postDelayed(() -> reveal(syncable, () -> fadeOut(paneHost, cover, myGeneration, onDone)), 600L);
                    return;
                }

                if (visible) positiveStreak[0]++;
                else positiveStreak[0] = 0;

                if (timedOut) {
                    reveal(syncable, () -> fadeOut(paneHost, cover, myGeneration, onDone));
                    return;
                }

                if (positiveStreak[0] >= STABLE_POLLS) {
                    // minMs exists for paths where the display ALREADY hosts a visible task and the
                    // readiness query therefore answers "yes" instantly -- a pane swap, where what
                    // we are really waiting for is our own SurfaceControl re-parent to be
                    // composited, not for the app to start.
                    long wait = Math.max(settleMs, notBefore - SystemClock.uptimeMillis());
                    MAIN.postDelayed(() -> reveal(syncable, () -> fadeOut(paneHost, cover, myGeneration, onDone)),
                            wait);
                    return;
                }

                MAIN.postDelayed(this, POLL_MS);
            }
        };
        MAIN.postDelayed(poll, POLL_MS);
    }

    /** Drops the cover without any animation. For hard teardown paths. */
    public static void removeImmediately(ViewGroup paneHost) {
        removeImmediately(paneHost, TAG_KEY);
    }

    public static void removeImmediately(ViewGroup container, String key) {
        if (container == null) return;
        try {
            View cover = container.findViewWithTag(key);
            if (cover != null) {
                bumpGeneration(cover);          // kill any pending dismissal
                container.removeView(cover);
            }
        } catch (Throwable ignore) { }
    }

    // =====================================================================================
    // Internals
    // =====================================================================================

    private static View build(Context ctx, String pkg, boolean async) {
        FrameLayout cover = new FrameLayout(ctx);
        cover.setTag(TAG_KEY);
        cover.setClickable(false);
        cover.setFocusable(false);
        cover.setFocusableInTouchMode(false);
        cover.setAlpha(1f);
        repaint(cover, pkg, async);
        return cover;
    }

    /** Replaces the icon + background of a live cover without removing it from the hierarchy. */
    private static void repaint(FrameLayout cover, String pkg, boolean async) {
        Context ctx = cover.getContext();
        cover.removeAllViews();
        coverPackage.put(cover, pkg);

        String mode = coverSplashMode(prefs(ctx));
        if (Keys.COVER_SPLASH_TRANSPARENT.equals(mode)) {
            // Nothing to see, but the cover still comes and goes as any other, so the panes keep
            // the timing they have with it (swaps, synchronised reveals).
            cover.setBackgroundColor(Color.TRANSPARENT);
            return;
        }

        boolean valid = pkg != null && !pkg.isEmpty();
        Drawable icon = !valid ? null : async ? cachedIcon(ctx, pkg) : iconFor(ctx, pkg);
        boolean waiting = async && valid && !iconMisses.contains(pkg)
                && (icon == null || !colorCache.containsKey(pkg));
        if (async && com.android.launcher66.BuildConfig.DEBUG) Log.d(TAG, "splash " + pkg
                + (waiting ? " pending" : icon == null ? " unavailable" : " hit"));

        switch (mode) {
            case Keys.COVER_SPLASH_BLACK:
                // "Dark mode": always black, whatever the night mode and the icon.
                cover.setBackgroundColor(Color.BLACK);
                break;
            case Keys.COVER_SPLASH_NIGHT_MODE:
                cover.setBackgroundColor(helpers().isDay() ? Color.rgb(247, 247, 247) : Color.BLACK);
                break;
            default:
                cover.setBackgroundColor(async
                        ? valid ? colorCache.getOrDefault(pkg, Color.rgb(32, 33, 36)) : Color.rgb(32, 33, 36)
                        : backgroundFor(pkg, icon));
                break;
        }

        if (icon != null || waiting) {
            ImageView iv = new ImageView(ctx);
            iv.setImageDrawable(icon);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);

            int size = Math.round(ctx.getResources().getDisplayMetrics().density * 72);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size);
            lp.gravity = Gravity.CENTER;
            cover.addView(iv, lp);
            if (waiting) prepare(ctx.getApplicationContext(), pkg, iv);
        }
    }

    /**
     * Keys.COVER_SPLASH_MODE; before it existed the choice was the boolean Keys.COVER_SPLASH
     * (true = icon colour, false = night mode), which LauncherApplication migrates once.
     */
    private static String coverSplashMode(SharedPreferences p) {
        if (p.contains(Keys.COVER_SPLASH_MODE)) {
            return p.getString(Keys.COVER_SPLASH_MODE, Keys.COVER_SPLASH_ICON);
        }
        return p.getBoolean(Keys.COVER_SPLASH, true) ? Keys.COVER_SPLASH_ICON : Keys.COVER_SPLASH_NIGHT_MODE;
    }

    private static void fadeOut(final ViewGroup paneHost, final View cover,
                                final int expectedGeneration, final Runnable onDone) {
        if (generationOf(cover) != expectedGeneration) return;
        try {
            cover.animate()
                    .alpha(0f)
                    .setDuration(FADE_MS)
                    .withEndAction(() -> {
                        if (generationOf(cover) != expectedGeneration) {
                            cover.setAlpha(1f);   // someone re-covered mid-fade
                            Log.d(TAG, "cover re-raised mid-fade: " + cover.getTag() + " " + coverPackage.get(cover));
                            return;
                        }
                        try { paneHost.removeView(cover); } catch (Throwable ignore) { }
                        if (com.android.launcher66.BuildConfig.DEBUG) Log.d(TAG, "Cover removed pkg="
                                + coverPackage.get(cover) + " (uptime " + SystemClock.uptimeMillis() + ")");
                        Log.d(TAG, "cover down: " + cover.getTag() + " " + coverPackage.get(cover));
                        runQuietly(onDone);
                    })
                    .start();
        } catch (Throwable t) {
            try { paneHost.removeView(cover); } catch (Throwable ignore) { }
            runQuietly(onDone);
        }
    }

    private static void bumpGeneration(View cover) {
        int[] g = coverGeneration.computeIfAbsent(cover, k -> new int[]{0});
        ++g[0];
    }

    private static int generationOf(View cover) {
        int[] g = coverGeneration.get(cover);
        return g == null ? 0 : g[0];
    }

    private static void runQuietly(Runnable r) {
        if (r == null) return;
        try { r.run(); } catch (Throwable ignore) { }
    }

    /**
     * @return TRUE when a visible stack with at least one task lives on that display,
     *         FALSE when it does not (yet),
     *         null when the question cannot be answered on this ROM.
     */
    private static Boolean hasVisibleTask(int displayId) {
        if (displayId < 0) return Boolean.FALSE;

        // A WindowHostVdView display (Android 11+): the VD host can list its tasks even when the
        // launcher, not being system, is refused ActivityTaskManager (blocked hidden API).
        Boolean empty = WindowHostVdClient.isDisplayEmpty(displayId);
        if (empty != null) return !empty;

        long now = SystemClock.uptimeMillis();
        if (snapshot == null || (now - snapshotAtMs) > SNAPSHOT_TTL_MS) {
            snapshot = queryVisibleDisplays();
            snapshotAtMs = now;
        }
        if (snapshot == null) return null;
        return snapshot.contains(displayId) ? Boolean.TRUE : Boolean.FALSE;
    }

    /** Resolved once: Android 10 has getAllStackInfos(), Android 11+ renamed it getAllRootTaskInfos(). */
    private static Method sStackInfosMethod;
    private static boolean sStackInfosResolved;

    private static Method resolveStackInfosMethod(Object atm) {
        if (sStackInfosResolved) return sStackInfosMethod;
        sStackInfosResolved = true;
        for (String name : new String[]{ "getAllRootTaskInfos", "getAllStackInfos" }) {
            try {
                Method m = atm.getClass().getMethod(name);
                m.setAccessible(true);
                sStackInfosMethod = m;
                break;
            } catch (Throwable ignore) { }
        }
        return sStackInfosMethod;
    }

    /** StackInfo has taskIds, RootTaskInfo (Android 11+) has childTaskIds. */
    private static int[] taskIdsOf(Object info) {
        for (String name : new String[]{ "taskIds", "childTaskIds" }) {
            try {
                Object value = info.getClass().getField(name).get(info);
                if (value instanceof int[]) return (int[]) value;
            } catch (Throwable ignore) { }
        }
        return null;
    }

    /** @return ids of displays currently showing a visible, non-empty stack, or null on failure. */
    private static HashSet<Integer> queryVisibleDisplays() {
        try {
            Class<?> atmCls = Class.forName("android.app.ActivityTaskManager");
            Method getService = atmCls.getMethod("getService");
            Object atm = getService.invoke(null);
            if (atm == null) return null;

            Method getAllStackInfos = resolveStackInfosMethod(atm);
            if (getAllStackInfos == null) return null;
            Object result = getAllStackInfos.invoke(atm);
            if (!(result instanceof List)) return null;

            java.util.HashSet<Integer> out = new java.util.HashSet<>();
            for (Object stackInfo : (List<?>) result) {
                if (stackInfo == null) continue;

                int[] taskIds = taskIdsOf(stackInfo);
                if (taskIds == null || taskIds.length == 0) continue;

                try {
                    Field fVisible = stackInfo.getClass().getField("visible");
                    if (!fVisible.getBoolean(stackInfo)) continue;
                } catch (NoSuchFieldException ignore) {
                    // Field absent on this ROM -> a populated stack is good enough.
                }

                Field fDisplay = stackInfo.getClass().getField("displayId");
                out.add(fDisplay.getInt(stackInfo));
            }
            return out;
        } catch (Throwable t) {
            Log.w(TAG, "queryVisibleDisplays failed", t);
            return null;
        }
    }

    /** Resolution the icon is scaled down to before analysis. */
    private static final int   SAMPLE_SIZE     = 24;
    /** Radius of the sampling ring, as a fraction of the bitmap size. */
    private static final float RING_RADIUS     = 0.46f;
    /** How many points are taken around the ring. */
    private static final int   RING_STEPS      = 72;
    /** Fraction of ring points that must be opaque before we consider the icon to have a plate. */
    private static final float RING_MIN_FILL   = 0.60f;
    /** Fraction of ring points that must share one color for it to count as a uniform plate. */
    private static final float RING_MIN_SAME   = 0.75f;
    /** Max per-channel deviation from the median still counted as "the same color". */
    private static final int   RING_TOLERANCE  = 26;
    /** Multiplier applied to a detected plate color. 1.0f = use it verbatim. */
    private static final float PLATE_DARKEN    = 1.0f;
    /** Existing darkening for the averaging path. */
    private static final float AVG_DARKEN      = 0.62f;

    /**
     * If the icon sits on a uniform plate (Google Maps, YouTube - a logo on a white field),
     * that plate color is used as is, so the tile blends with the icon. Otherwise it returns 
     * average of the opaque pixels, darkened.
     */
    private static int backgroundFor(String pkg, Drawable icon) {
        final int fallback = Color.rgb(32, 33, 36);
        if (icon == null) return fallback;

        if (pkg != null) {
            Integer cached = colorCache.get(pkg);
            if (cached != null) return cached;
        }

        int color = fallback;
        Bitmap src = (icon instanceof BitmapDrawable) ? ((BitmapDrawable) icon).getBitmap() : null;
        Bitmap bmp = null;
        try {
            bmp = rasterize(icon, src, SAMPLE_SIZE);
            if (bmp != null) {
                int[] px = new int[SAMPLE_SIZE * SAMPLE_SIZE];
                bmp.getPixels(px, 0, SAMPLE_SIZE, 0, 0, SAMPLE_SIZE, SAMPLE_SIZE);

                int plate = uniformEdgeColor(px, SAMPLE_SIZE);
                if (plate != 0) {
                    // The icon brings its own background - keep it, skip the averaging entirely.
                    color = (PLATE_DARKEN == 1.0f) ? plate : scaleRgb(plate, PLATE_DARKEN);
                } else {
                    int avg = averageOpaque(px);
                    if (avg != 0) color = scaleRgb(avg, AVG_DARKEN);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            // Never recycle the drawable's own bitmap - createScaledBitmap may return it unchanged.
            if (bmp != null && bmp != src) bmp.recycle();
        }

        if (pkg != null) {
            colorCache.put(pkg, color);
        }
        return color;
    }

    /** Scales or draws the icon into a square bitmap of the given side. */
    private static Bitmap rasterize(Drawable icon, Bitmap src, int size) {
        if (src != null && !src.isRecycled()) {
            return Bitmap.createScaledBitmap(src, size, size, true);
        }
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        icon.setBounds(0, 0, size, size);
        icon.draw(c);
        return bmp;
    }

    /**
     * Samples pixels along a circle just inside the icon edge - this works for square icons
     * as well as round or adaptive ones, since the ring stays within the mask - and decides
     * whether they form a uniform plate.
     *
     * @return the plate color (always opaque), or 0 when there is no plate.
     */
    private static int uniformEdgeColor(int[] px, int size) {
        final float c = (size - 1) / 2f;
        final float radius = size * RING_RADIUS;

        int[] samples = new int[RING_STEPS];
        int count = 0;
        for (int i = 0; i < RING_STEPS; i++) {
            double a = 2 * Math.PI * i / RING_STEPS;
            int x = Math.round(c + (float) (radius * Math.cos(a)));
            int y = Math.round(c + (float) (radius * Math.sin(a)));
            if (x < 0 || y < 0 || x >= size || y >= size) continue;
            int p = px[y * size + x];
            if (Color.alpha(p) < 200) continue;   // a gap in the ring means there is no full plate
            samples[count++] = p;
        }
        if (count < RING_STEPS * RING_MIN_FILL) return 0;

        // Per-channel median: robust against the few points where the logo touches the edge.
        int mr = channelMedian(samples, count, 16);
        int mg = channelMedian(samples, count, 8);
        int mb = channelMedian(samples, count, 0);

        long r = 0, g = 0, b = 0;
        int same = 0;
        for (int i = 0; i < count; i++) {
            int p = samples[i];
            int pr = Color.red(p), pg = Color.green(p), pb = Color.blue(p);
            if (Math.abs(pr - mr) > RING_TOLERANCE
                    || Math.abs(pg - mg) > RING_TOLERANCE
                    || Math.abs(pb - mb) > RING_TOLERANCE) continue;
            r += pr; g += pg; b += pb;
            same++;
        }
        if (same < count * RING_MIN_SAME) return 0;   // multi-colored edge - not a plate

        // Averaged over in-tolerance points only, so stray logo pixels cannot shift the result.
        return Color.rgb((int) (r / same), (int) (g / same), (int) (b / same));
    }

    /** Returns 0 when there are no opaque pixels. */
    private static int averageOpaque(int[] px) {
        long r = 0, g = 0, b = 0, n = 0;
        for (int p : px) {
            if (Color.alpha(p) < 128) continue;
            r += Color.red(p); g += Color.green(p); b += Color.blue(p);
            n++;
        }
        if (n == 0) return 0;
        return Color.rgb((int) (r / n), (int) (g / n), (int) (b / n));
    }

    /** Median of a single channel (shift: 16 = R, 8 = G, 0 = B). */
    private static int channelMedian(int[] samples, int count, int shift) {
        int[] ch = new int[count];
        for (int i = 0; i < count; i++) ch[i] = (samples[i] >> shift) & 0xFF;
        java.util.Arrays.sort(ch);
        return ch[count / 2];
    }

    private static int scaleRgb(int color, float f) {
        return Color.rgb(
                (int) (Color.red(color) * f),
                (int) (Color.green(color) * f),
                (int) (Color.blue(color) * f));
    }

    /** True when the tile needs dark foreground (label, ripple) to stay readable. */
    private static boolean isLightBackground(int color) {
        return (0.299f * Color.red(color)
                + 0.587f * Color.green(color)
                + 0.114f * Color.blue(color)) > 160f;
    }
}
