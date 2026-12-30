package com.syu.util;

import android.app.Activity;
import android.content.Context;
import android.graphics.Rect;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;

import com.fyt.thread.ThreadManager;

import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;

/**
 * Owns the PiP panes for a single Launcher instance.
 *
 * This class deliberately holds NO static reference to itself. The owning Activity
 * (Launcher) keeps the only reference, via Launcher#getWindowHost()/#setWindowHost(),
 * so the host -- and the Activity it points at -- can be garbage collected as soon as
 * the Activity is destroyed. Obtain the current host with Launcher.getLauncher().getWindowHost().
 */
public class WindowHost {

    private final Activity activity;
    private final WindowManager wm;
    private final IBinder appToken;

    /** Single main-looper handler for this host; cleared in cleanup() so no tick outlives it. */
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Panes
    private final WindowHostSinglePane first, second, third, fourth;
    private final WindowHostDualPane dual;

    public WindowHost(Activity activity) {
        this(activity, false);
    }

    WindowHost(Activity activity, boolean cold) {
        this.activity = activity;
        this.wm = (WindowManager) activity.getSystemService(Context.WINDOW_SERVICE);
        View decor = activity.getWindow().getDecorView();
        this.appToken = decor.getWindowToken();
        if (appToken == null) throw new IllegalStateException("Call after onResume() so window token exists.");
        WindowHostActivityView.ensureLoaded();
        this.first  = new WindowHostSinglePane("First", cold);
        this.second = new WindowHostSinglePane("Second", cold);
        this.third  = new WindowHostSinglePane("Third", cold);
        this.fourth = new WindowHostSinglePane("Fourth", cold);
        this.dual   = new WindowHostDualPane(cold);
    }

    public boolean matchesWindow(Activity owner) {
        return owner == activity && owner.getWindow().getDecorView().getWindowToken() == appToken;
    }

    // ===== API: Dual =====
    public void showDual(String leftPkg, String rightPkg, Rect bounds) { dual.show(activity, wm, appToken, leftPkg, rightPkg, bounds); }
    public void updateDualBounds(Rect bounds) { if (dual != null) dual.updateBounds(bounds); }
    public void dismissDual()   { dual.dismissAsync(); }
    public void cleanupDual()   { dual.cleanup(); }
    public boolean isDualVisible() { return dual.isVisible(); }

    // ===== API: Singles =====
    public void showFirst(String pkg, Rect bounds)  { first.show(activity, wm, appToken, pkg, bounds); }
    public void showSecond(String pkg, Rect bounds) { second.show(activity, wm, appToken, pkg, bounds); }
    public void showThird(String pkg, Rect bounds)  { third.show(activity, wm, appToken, pkg, bounds); }
    public void showFourth(String pkg, Rect bounds) { fourth.show(activity, wm, appToken, pkg, bounds); }

    public void updateFirstBounds(Rect bounds) { if (first != null) first.updateBounds(bounds); }
    public void updateSecondBounds(Rect bounds) { if (second != null) second.updateBounds(bounds); }
    public void updateThirdBounds(Rect bounds) { if (third != null)  third.updateBounds(bounds); }
    public void updateFourthBounds(Rect bounds) { if (fourth != null) fourth.updateBounds(bounds); }

    public void dismissFirst()  { first.dismissAsync(); }
    public void dismissSecond() { second.dismissAsync(); }
    public void dismissThird()  { third.dismissAsync(); }
    public void dismissFourth() { fourth.dismissAsync(); }

    public void dismiss() {
        first.dismissAsync();
        second.dismissAsync();
        third.dismissAsync();
        fourth.dismissAsync();
        dual.dismissAsync();
    }

    /**
     * Tears every pane down. The caller owns the reference, so the caller is also responsible for
     * clearing it afterwards (Launcher#setWindowHost(null)) -- this method no longer touches any
     * global state.
     */
    public void cleanup() {
        first.cleanup();
        second.cleanup();
        third.cleanup();
        fourth.cleanup();
        dual.cleanup();

        // Drop any pending awaitHandoff() tick so nothing keeps this host (and the Activity) alive.
        try { mainHandler.removeCallbacksAndMessages(null); } catch (Throwable ignore) {}
    }

    /**
     * Detaches every ActivityView from this (now obsolete) host and hands them to
     * WindowHostAvReaper, which releases each one only after its VirtualDisplay stops hosting a
     * task -- i.e. after the new WindowHost has taken the embedded app over.
     *
     * Call this INSTEAD of cleanup() when the host object is being replaced but the embedded
     * apps must keep running. By the time this runs, Launcher already points at the replacement
     * host, so this method must not clear the owner's reference.
     */
    public void retireActivityViews() {
        java.util.List<Object> retired = new java.util.ArrayList<>();
        try { first.takeActivityViews(retired); }  catch (Throwable ignore) {}
        try { second.takeActivityViews(retired); } catch (Throwable ignore) {}
        try { third.takeActivityViews(retired); }  catch (Throwable ignore) {}
        try { fourth.takeActivityViews(retired); } catch (Throwable ignore) {}
        try { dual.takeActivityViews(retired); }   catch (Throwable ignore) {}

        try { mainHandler.removeCallbacksAndMessages(null); } catch (Throwable ignore) {}

        WindowHostAvReaper.retireAll(retired);
    }

    /**
     * The window of the pane that is on screen at this point (screen coordinates), null when there
     * is none. The panes sit above the launcher's own window; the edge handle asks which of them,
     * if any, a touch it does not take belongs to.
     */
    public View paneRootAt(int rawX, int rawY) {
        View v = dual.rootAt(rawX, rawY);
        if (v != null) return v;
        WindowHostSinglePane[] singles = {fourth, third, second, first};
        for (WindowHostSinglePane pane : singles) {
            v = pane.rootAt(rawX, rawY);
            if (v != null) return v;
        }
        return null;
    }

    /**
     * The embedded app's view under this point (screen coordinates): a WindowHostVdView, or the
     * framework's ActivityView, whichever the pane uses; null when there is none. The edge handle
     * chooses how to hand a touch on by which of the two it is.
     */
    public View embeddedViewAt(int rawX, int rawY) {
        View v = dual.embeddedViewAt(rawX, rawY);
        if (v != null) return v;
        WindowHostSinglePane[] singles = {fourth, third, second, first};
        for (WindowHostSinglePane pane : singles) {
            v = pane.embeddedViewAt(rawX, rawY);
            if (v != null) return v;
        }
        return null;
    }

    /**
     * The rectangles of the panes on screen now (screen coordinates), none when no pane is shown. The surface under a
     * shown status bar lies over them: the panes are windows above the launcher's own, which watches the rest.
     */
    public java.util.List<android.graphics.Rect> paneRects() {
        java.util.List<android.graphics.Rect> out = new java.util.ArrayList<>();
        dual.addShownRect(out);
        WindowHostSinglePane[] singles = {fourth, third, second, first};
        for (WindowHostSinglePane pane : singles) {
            pane.addShownRect(out);
        }
        return out;
    }

    /** Keep video playing, but let a new DOWN reach the live drawer under its touch-through mirror. */
    public void setDrawerAbove(boolean above) {
        first.setDrawerAbove(above);
        second.setDrawerAbove(above);
        third.setDrawerAbove(above);
        fourth.setDrawerAbove(above);
        dual.setDrawerAbove(above);
    }

    /**
     * A covered drawer may still be pulled down while the VD host drains its surfaces. Keep the
     * windows alive until all drains finish. If the opening was interrupted, reconnect the same
     * displays instead of dismissing the panes. Framework ActivityViews have no VD host to drain.
     */
    public void prepareDrawerDismissal(BooleanSupplier commit) {
        ArrayList<Runnable> undo = new ArrayList<>();
        ArrayList<CompletableFuture<Void>> drains = new ArrayList<>();
        for (android.view.SurfaceView surface : shownPaneSurfaces()) {
            if (surface.getParent() instanceof WindowHostVdView pane) {
                Runnable detach = pane.drawerDetach(undo);
                if (detach != null) {
                    drains.add(CompletableFuture.runAsync(detach, ThreadManager.getLongPool()::execute));
                }
            }
        }
        if (drains.isEmpty()) {
            commit.getAsBoolean();
            return;
        }
        CompletableFuture.allOf(drains.toArray(new CompletableFuture<?>[0])).whenComplete((ignored, failure) ->
                mainHandler.post(() -> {
                    // A failed detach is retried by surfaceDestroyed before the window is removed.
                    if (!commit.getAsBoolean()) undo.forEach(Runnable::run);
                }));
    }

    /** Visible hosted surfaces in paint order. */
    public java.util.List<android.view.SurfaceView> shownPaneSurfaces() {
        java.util.List<android.view.SurfaceView> out = new java.util.ArrayList<>();
        first.addShownSurfaces(out);
        second.addShownSurfaces(out);
        third.addShownSurfaces(out);
        fourth.addShownSurfaces(out);
        dual.addShownSurfaces(out);
        return out;
    }

    static void addSurface(java.util.List<android.view.SurfaceView> out, Object embedded) {
        if (!(embedded instanceof View)) return;
        android.view.SurfaceView surface = WindowHostActivityView.findSurfaceView((View) embedded);
        if (surface != null && surface.isShown() && surface.getWindowVisibility() == View.VISIBLE
                && surface.getAlpha() > 0) out.add(surface);
    }

    /** Whether this view is a WindowHostVdView, which injects touches through the VD host itself. */
    public static boolean isHostedView(View v) {
        return v instanceof WindowHostVdView;
    }

    /** The display the framework's ActivityView renders to, -1 if it cannot be read. */
    public static int activityViewDisplayId(View v) {
        return WindowHostActivityView.getVirtualDisplayId(v);
    }

    public boolean isFirstVisible()  { return first.isVisible(); }
    public boolean isSecondVisible() { return second.isVisible(); }
    public boolean isThirdVisible()  { return third.isVisible(); }
    public boolean isFourthVisible() { return fourth.isVisible(); }

    /**
     * True if any visible panel is still waiting for valid dimensions and therefore has not yet
     * started its app. In this state, a subsequent openPip() is NOT a duplicate -- it is the call
     * that provides the dimensions needed to unblock the startup.
     */
    public boolean isAnyPaneAwaitingBounds() {
        try {
            return first.isAwaitingBounds()
                    || second.isAwaitingBounds()
                    || third.isAwaitingBounds()
                    || fourth.isAwaitingBounds()
                    || dual.isAwaitingBounds();
        } catch (Throwable t) {
            return true;
        }
    }

    boolean waitingForFirstImage(String label, long now) {
        return switch (label) {
            case "dual" -> dual.waitingForFirstImage(now);
            case "first" -> first.waitingForFirstImage(now);
            case "second" -> second.waitingForFirstImage(now);
            case "third" -> third.waitingForFirstImage(now);
            case "fourth" -> fourth.waitingForFirstImage(now);
            default -> false;
        };
    }

    /** True once every visible pane has produced a frame. Plain field reads, no binder. */
    public boolean areAllPanesRendering() {
        try {
            return first.hasRenderedContent()
                    && second.hasRenderedContent()
                    && third.hasRenderedContent()
                    && fourth.hasRenderedContent()
                    && dual.hasRenderedContent();
        } catch (Throwable t) {
            return true;   // on doubt, stop suppressing rather than hold the window open
        }
    }

    /**
     * True once the pane with this label ("dual", "first" ... "fourth") has produced a frame, or
     * is not shown at all. Plain field reads, no binder.
     */
    public boolean isPaneRendering(String label) {
        try {
            return switch (label) {
                case "dual" -> dual.hasRenderedContent();
                case "first" -> first.hasRenderedContent();
                case "second" -> second.hasRenderedContent();
                case "third" -> third.hasRenderedContent();
                case "fourth" -> fourth.hasRenderedContent();
                default -> true;
            };
        } catch (Throwable t) {
            return true;   // on doubt, do not hold the next pane back
        }
    }

    /** Whether every visible panel is showing a working application (rather than cropped or black content). */
    public boolean isContentHealthy() {
        try {
            return first.isContentHealthy()
                    && second.isContentHealthy()
                    && third.isContentHealthy()
                    && fourth.isContentHealthy()
                    && dual.isContentHealthy();
        } catch (Throwable t) {
            return true;   // Never perform a cold reset based on an uncertain reading.
        }
    }

    /** Restarts the app in every pane that isContentHealthy() rejects. @return true if any. */
    public boolean repairUnhealthyPanes() {
        boolean any = false;
        try { any |= first.repairIfUnhealthy(); }  catch (Throwable ignore) {}
        try { any |= second.repairIfUnhealthy(); } catch (Throwable ignore) {}
        try { any |= third.repairIfUnhealthy(); }  catch (Throwable ignore) {}
        try { any |= fourth.repairIfUnhealthy(); } catch (Throwable ignore) {}
        try { any |= dual.repairIfUnhealthy(); }   catch (Throwable ignore) {}
        return any;
    }

    /** Waits until all host windows are detached (or times out ~120ms), then runs action. */
    public void awaitHandoff(Runnable action) { awaitHandoff(120, action); }
    public void awaitHandoff(int maxWaitMs, Runnable action) {
        final long start = SystemClock.uptimeMillis();
        final Runnable tick = new Runnable() {
            @Override public void run() {
                if (areAllWindowsDetached() || SystemClock.uptimeMillis() - start >= maxWaitMs) {
                    try { action.run(); } catch (Throwable ignore) {}
                } else {
                    postMainDelayed(this, 12);
                }
            }
        };
        postMain(tick);
    }
    private boolean areAllWindowsDetached() {
        return !first.added && !second.added && !third.added && !fourth.added && !dual.added;
    }

    private void postMain(Runnable r) { mainHandler.post(r); }
    private void postMainDelayed(Runnable r, long delayMs) {
        mainHandler.postDelayed(r, delayMs);
    }
}
