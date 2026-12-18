package com.android.launcher66;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.PixelCopy;
import android.view.Surface;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.Window;

import androidx.core.graphics.ColorUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Samples this activity's surface and visible hosted panes intersecting the selected band.
 * The system bar and our separate fill window never feed back into the measurement. */
final class StatusBarSampler {
    static final int COLS = 48, ROWS = 3;
    private static final long MIN_INTERVAL_MS = 200, VIDEO_INTERVAL_MS = 650;
    private static final Executor COPIES = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    enum Band { UNDER_BAR, ADJACENT, ICONS }

    interface Reader {
        void read(Window window, Surface pane, Rect source, int w, int h, Consumer<int[]> done);
    }

    interface Wallpaper {
        void behind(Rect strip, int[] pixels);
    }

    private final Window window;
    private final View decor;
    private final Reader reader;
    private final Consumer<int[]> result;
    Supplier<List<SurfaceView>> panes = Collections::emptyList;
    Wallpaper wallpaper;
    private final Runnable sample = this::sample;
    private final Runnable afterLayout = () -> {
        awaitingFrame = false;
        request(0);
    };
    private final ViewTreeObserver.OnDrawListener redraw = this::onDraw;
    private ViewTreeObserver observing;
    private int height, backdrop;
    private Band band;
    private boolean live, scheduled, redrawPending, awaitingFrame, waitingForDraw, retry;
    private long next;
    private Batch pending;

    StatusBarSampler(Window window, Reader reader, Consumer<int[]> result) {
        this.window = window;
        decor = window.getDecorView();
        this.reader = reader;
        this.result = result;
    }

    void watch(int height, Band band, int backdrop, boolean live) {
        if (this.height == height && this.band == band && this.backdrop == backdrop) {
            if (!live && this.live && !awaitingFrame) cancelSample();
            if (live && !this.live) request(0);
            this.live = live;
            return;
        }
        stop();
        if (height <= 0) return;
        this.height = height;
        this.band = band;
        this.backdrop = backdrop;
        this.live = live;
        observing = decor.getViewTreeObserver();
        observing.addOnDrawListener(redraw);
        contentChanged();
    }

    void stop() {
        if (height == 0) return;
        height = 0;
        ViewTreeObserver observer = observing.isAlive() ? observing : decor.getViewTreeObserver();
        if (observer.isAlive()) observer.removeOnDrawListener(redraw);
        observing = null;
        decor.removeCallbacks(afterLayout);
        awaitingFrame = false;
        cancelSample();
    }

    private void cancelSample() {
        MAIN.removeCallbacks(sample);
        if (pending != null) pending.done = null; // No activity held by a late buffer copy.
        pending = null;
        scheduled = redrawPending = waitingForDraw = false;
        next = 0;
    }

    // PixelCopy takes the last submitted buffer. Enqueue the copy after the new page's
    // traversal, even if an old copy or a video timer was already in flight.
    void contentChanged() {
        if (height == 0) return;
        cancelSample();
        retry = true;
        if (awaitingFrame) return;
        awaitingFrame = true;
        decor.postOnAnimation(afterLayout);
    }

    private void onDraw() {
        if (live || waitingForDraw) request(0);
    }

    // Refresh a parked strip on DOWN, before the edge gesture crosses its threshold.
    void prepareReveal() {
        if (live || pending != null) return;
        next = 0;
        request(0);
    }

    private void request(long delay) {
        if (height == 0 || awaitingFrame) return;
        if (pending != null) {
            redrawPending = true;
            return;
        }
        if (scheduled && delay != 0) return;
        if (scheduled) MAIN.removeCallbacks(sample);
        scheduled = true;
        MAIN.postAtTime(sample, Math.max(next, SystemClock.uptimeMillis() + delay));
    }

    private Rect strip(int height, Band band) {
        // A permanent bar has its own space. The first row of content below it can
        // change independently. Only a temporary reveal matches that adjoining row.
        int top = switch (band) {
            case UNDER_BAR -> 0;
            case ADJACENT -> height;
            case ICONS -> height / 4;
        };
        int bottom = switch (band) {
            case UNDER_BAR -> height;
            case ADJACENT -> height + Math.round(12 * decor.getResources().getDisplayMetrics().density);
            case ICONS -> height - height / 4;
        };
        return new Rect(0, top, decor.getWidth(), Math.min(decor.getHeight(), bottom));
    }

    // The launcher already decoded this crop on its worker. It is also available
    // during the gap between changing pages and receiving the first window buffer.
    int[] backdropPixels(int height, Band band, int fallback) {
        if (wallpaper == null || height == 0) return new int[]{fallback};
        Rect strip = strip(height, band);
        if (strip.isEmpty()) return new int[]{fallback};
        int[] pixels = new int[COLS * ROWS];
        readBackdrop(strip, pixels, fallback);
        return pixels;
    }

    private void readBackdrop(Rect strip, int[] pixels, int fallback) {
        Arrays.fill(pixels, fallback | Color.BLACK);
        if (wallpaper != null) wallpaper.behind(strip, pixels);
    }

    private void sample() {
        scheduled = false;
        waitingForDraw = true;
        if (!decor.isShown() || decor.getWindowVisibility() != View.VISIBLE || decor.getWidth() == 0) return;
        Rect strip = strip(height, band);
        if (strip.isEmpty()) return;
        waitingForDraw = false;
        next = SystemClock.uptimeMillis() + MIN_INTERVAL_MS;
        Batch batch = new Batch();
        readBackdrop(strip, batch.pixels, backdrop);
        int[] xy = new int[2];
        decor.getLocationOnScreen(xy);
        Rect screen = new Rect(strip);
        screen.offset(xy[0], xy[1]);
        decor.getLocationInWindow(xy);
        strip.offset(xy[0], xy[1]);
        batch.add(null, strip, new Rect(0, 0, COLS, ROWS));
        boolean intersectsPane = false;
        for (SurfaceView pane : panes.get()) {
            Rect visible = new Rect();
            if (!pane.getLocalVisibleRect(visible)) continue;
            pane.getLocationOnScreen(xy);
            visible.offset(xy[0], xy[1]);
            if (!visible.intersect(screen)) continue;
            intersectsPane = true;
            Surface surface = pane.getHolder().getSurface();
            Rect frame = pane.getHolder().getSurfaceFrame();
            if (surface == null || !surface.isValid() || frame == null || frame.isEmpty()) continue;
            Rect bounds = new Rect(xy[0], xy[1], xy[0] + pane.getWidth(), xy[1] + pane.getHeight());
            Rect src = project(visible, bounds, frame.width(), frame.height());
            Rect dst = project(visible, screen, COLS, ROWS);
            if (!dst.isEmpty() && !src.isEmpty()) batch.add(surface, src, dst);
        }
        final boolean watchVideo = intersectsPane;
        pending = batch;
        batch.done = pixels -> {
            pending = null;
            // A missing buffer is not a change of colour. Keep the last usable
            // measurement through a transient copy failure and retry once.
            boolean missing = batch.layers.get(0).colors == null;
            boolean incomplete = missing;
            for (int i = 1; i < batch.layers.size(); i++) {
                if (batch.layers.get(i).colors == null) incomplete = true;
            }
            boolean retryCopy = retry && incomplete;
            boolean again = (live && redrawPending) || retryCopy;
            retry = !incomplete;
            redrawPending = false;
            // A persistently protected pane falls back to the window underneath it.
            if (!missing && !retryCopy) result.accept(pixels);
            // Video frames can change independently of the activity's view tree.
            if (again) request(0);
            else if (live && watchVideo) request(VIDEO_INTERVAL_MS);
        };
        batch.start(window, reader);
    }

    static Rect project(Rect part, Rect full, int width, int height) {
        float x = width / (float) full.width(), y = height / (float) full.height();
        return new Rect(Math.round((part.left - full.left) * x), Math.round((part.top - full.top) * y),
                Math.round((part.right - full.left) * x), Math.round((part.bottom - full.top) * y));
    }

    private static final class Layer {
        final Surface surface;
        final Rect src, dst;
        int[] colors;

        Layer(Surface surface, Rect src, Rect dst) {
            this.surface = surface;
            this.src = src;
            this.dst = dst;
        }
    }

    /** Complete in stacking order even if the last pane is the first to deliver pixels. */
    static final class Batch {
        final int[] pixels = new int[COLS * ROWS];
        final List<Layer> layers = new ArrayList<>();
        Consumer<int[]> done;
        int waiting;

        void add(Surface surface, Rect src, Rect dst) {
            layers.add(new Layer(surface, src, dst));
        }

        void start(Window window, Reader reader) {
            waiting = layers.size();
            for (Layer layer : layers) {
                reader.read(layer.surface == null ? window : null, layer.surface, layer.src,
                        layer.dst.width(), layer.dst.height(), colors -> {
                            layer.colors = colors;
                            if (--waiting == 0 && done != null) compose();
                        });
            }
        }

        private void compose() {
            for (Layer layer : layers) {
                if (layer.colors == null) continue;
                int index = 0;
                for (int y = layer.dst.top; y < layer.dst.bottom; y++) {
                    for (int x = layer.dst.left; x < layer.dst.right; x++) {
                        int i = y * COLS + x;
                        pixels[i] = ColorUtils.compositeColors(layer.colors[index++], pixels[i]);
                    }
                }
            }
            done.accept(pixels);
            done = null;
        }
    }

    static void copy(Window window, Surface pane, Rect source, int w, int h, Consumer<int[]> done) {
        Runnable request = () -> {
            Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            PixelCopy.OnPixelCopyFinishedListener finish = status -> {
                int[] pixels = null;
                if (status == PixelCopy.SUCCESS) {
                    pixels = new int[w * h];
                    bitmap.getPixels(pixels, 0, w, 0, 0, w, h);
                }
                bitmap.recycle();
                done.accept(pixels);
            };
            try {
                if (pane != null) PixelCopy.request(pane, source, bitmap, finish, MAIN);
                else PixelCopy.request(window, source, bitmap, finish, MAIN);
            } catch (RuntimeException unavailable) {
                // Activity stopped, surface retired, or no submitted buffer yet.
                MAIN.post(() -> finish.onPixelCopyFinished(PixelCopy.ERROR_SOURCE_INVALID));
            }
        };
        // Older implementations can block the caller waiting for the render thread.
        if (Build.VERSION.SDK_INT < 34) COPIES.execute(request);
        else request.run();
    }

    static int blend(int[] pixels, int accent) {
        int red = 0, green = 0, blue = 0;
        for (int color : pixels) {
            red += Color.red(color);
            green += Color.green(color);
            blue += Color.blue(color);
        }
        int average = Color.rgb(red / pixels.length, green / pixels.length, blue / pixels.length);
        return ColorUtils.blendARGB(average, accent | Color.BLACK, .08f);
    }

    static boolean darkInk(int[] pixels, Boolean last) {
        // Compare geometric mean contrast, giving the clock and indicators more weight than the notch.
        double score = 0;
        int weight = 0;
        for (int i = 0; i < pixels.length; i++) {
            int x = i % COLS;
            int w = x < COLS / 3 || x >= 2 * COLS / 3 ? 3 : 1;
            double l = ColorUtils.calculateLuminance(pixels[i]) + .05;
            score += w * Math.log(l * l / (.05 * 1.05));
            weight += w;
        }
        if (last != null && Math.abs(score) < weight * .08) return last;
        return score >= 0;
    }
}
