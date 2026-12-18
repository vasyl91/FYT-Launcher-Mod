package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.Looper;
import android.view.Surface;
import android.view.SurfaceView;
import android.view.SurfaceHolder;
import android.graphics.SurfaceTexture;
import org.robolectric.shadows.ShadowSurfaceView.FakeSurfaceHolder;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "w400dp-h800dp-port-mdpi")
public class StatusBarSamplerTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private ActivityController<Activity> activity;
    private Window window;
    private StatusBarStyle style;
    private int windowColor = Color.WHITE;
    private int reads, paneLookups;
    private Rect region;
    private boolean hold;
    private Consumer<int[]> late;

    private static int[] solid(int count, int color) {
        int[] pixels = new int[count];
        Arrays.fill(pixels, color);
        return pixels;
    }

    private void read(Window source, Surface pane, Rect rect, int w, int h, Consumer<int[]> done) {
        assertSame(window, source);
        assertNull(pane);
        reads++;
        region = rect;
        if (hold) late = done;
        else done.accept(solid(w * h, windowColor));
    }

    @Before public void setup() {
        activity = Robolectric.buildActivity(Activity.class).setup();
        activity.windowFocusChanged(true);
        window = activity.get().getWindow();
        activity.get().setContentView(new FrameLayout(activity.get()));
        idle(50);
        markVisible(window);
        style = new StatusBarStyle(window, Color.BLACK, this::read);
        style.sampler.panes = () -> {
            paneLookups++;
            return List.of();
        };
    }

    private static void markVisible(Window w) {
        // Robolectric's attached decor is shown but its WindowManager never sends visibility.
        Object info = org.robolectric.util.ReflectionHelpers.getField(w.getDecorView(), "mAttachInfo");
        org.robolectric.util.ReflectionHelpers.setField(info, "mWindowVisibility", View.VISIBLE);
    }

    @After public void teardown() {
        style.release();
        activity.pause().stop().destroy();
    }

    private static void idle(int ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private boolean dark() {
        return (window.getDecorView().getWindowInsetsController().getSystemBarsAppearance()
                & WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS) != 0;
    }

    private int fill() {
        return ((ColorDrawable) style.fillForTest().getBackground()).getColor();
    }

    @Test public void missingFirstBufferGetsOneRetryAndDoesNotPollAStaticWindowForever() {
        style.release();
        style = new StatusBarStyle(window, Color.BLACK, (source, pane, rect, w, h, done) -> {
            reads++;
            done.accept(null);
        });
        style.apply("theme", "auto");
        style.progress(1, 80);
        idle(1000);
        assertEquals(2, reads);
        assertFalse(dark());
        assertEquals(255, Color.alpha(fill()));
    }

    @Test public void systemAutomaticInkTracksTheBackdropWithoutReadingPanesOrWindowPixels() {
        style.release();
        window.setStatusBarColor(Color.TRANSPARENT);
        style = new StatusBarStyle(window, Color.BLACK, this::read);
        style.sampler.panes = () -> { throw new AssertionError("Unexpected pane lookup"); };
        style.apply("system", "auto");
        style.progress(1, 80);
        assertFalse(dark());
        style.setBackdrop(Color.WHITE);
        idle(350);
        assertTrue(dark());
        assertEquals(0, reads);
    }

    @Test public void androidPixelCopyAdapterCompletesOnceForTheRequestedStrip() {
        List<int[]> copies = new ArrayList<>();
        StatusBarSampler.copy(window, null, new Rect(0, 40, 400, 60), 48, 3, copies::add);
        idle(200);
        assertEquals(1, copies.size());
        assertNotNull(copies.get(0));
        assertEquals(144, copies.get(0).length);
    }

    @Test public void themeUsesOnlyTheAdjacentBandEvenWhenInkIsForced() {
        style.apply("theme", "auto");
        style.progress(1, 80);
        idle(30);
        assertEquals(80, region.top);
        assertEquals(92, region.bottom);
        assertTrue(dark());
        assertEquals(StatusBarSampler.blend(new int[]{Color.WHITE}, ThemeAccent.color(activity.get())), fill());
        windowColor = Color.BLACK;
        style.apply("theme", "dark");
        idle(250);
        assertTrue(dark());
        assertEquals(StatusBarSampler.blend(new int[]{Color.BLACK}, ThemeAccent.color(activity.get())), fill());
        style.apply("theme", "auto");
        idle(250);
        assertFalse(dark());
        assertEquals(0, paneLookups);
    }

    @Test public void settingsAndHomeDoNotShareTheMeasuredFill() {
        ActivityController<Activity> settings = Robolectric.buildActivity(Activity.class).setup();
        Window other = settings.get().getWindow();
        markVisible(other);
        StatusBarStyle second = new StatusBarStyle(other, Color.WHITE,
                (source, pane, rect, w, h, done) -> done.accept(solid(w * h, Color.BLACK)));
        try {
            style.apply("theme", "auto");
            style.progress(1, 80);
            second.apply("theme", "auto");
            second.progress(1, 80);
            idle(300);
            int otherColor = ((ColorDrawable) second.fillForTest().getBackground()).getColor();
            assertTrue(Color.red(fill()) > 220);
            assertTrue(Color.red(otherColor) < 30);
            second.setOnScreen(false);
            assertNull(second.fillForTest());
            assertNotNull(style.fillForTest());
        } finally {
            second.release();
            settings.pause().stop().destroy();
        }
    }

    @Test public void onlyTransparentAutomaticInkLooksAtPanesAndTheBandBehindIcons() {
        style.progress(1, 80);
        for (String mode : List.of("system", "transparent")) {
            for (String ink : List.of("light", "dark")) {
                style.apply(mode, ink);
                idle(220);
                assertEquals(ink.equals("dark"), dark());
            }
        }
        style.apply("system", "auto");
        idle(220);
        assertEquals(0, reads);
        assertEquals(0, paneLookups);
        style.apply("transparent", "auto");
        idle(50);
        assertTrue(dark());
        assertEquals(20, region.top);
        assertEquals(60, region.bottom);
        assertTrue(paneLookups > 0);
        windowColor = Color.BLACK;
        window.getDecorView().getViewTreeObserver().dispatchOnDraw();
        idle(310);
        assertFalse(dark());
        style.progress(0, 80);
        int hidden = reads;
        idle(800);
        assertEquals(hidden, reads);
    }

    @Test public void transparentBarUsesHostedVideoAndFallsBackWhenTheBufferIsGone() {
        SurfaceTexture buffer = new SurfaceTexture(0);
        Surface surface = new Surface(buffer);
        FrameLayout root = (FrameLayout) window.getDecorView();
        SurfaceView pane = new SurfaceView(activity.get()) {
            private final SurfaceHolder holder = new FakeSurfaceHolder() {
                @Override public Surface getSurface() { return surface; }
                @Override public Rect getSurfaceFrame() { return new Rect(0, 0, 800, 200); }
            };
            @Override public SurfaceHolder getHolder() { return holder; }
        };
        root.addView(pane, new FrameLayout.LayoutParams(400, 100));
        style.release();
        int[] paneReads = {0};
        style = new StatusBarStyle(window, Color.WHITE, (source, video, rect, w, h, done) -> {
            if (video != null) {
                assertSame(surface, video);
                assertNull(source);
                assertEquals(new Rect(0, 40, 800, 120), rect);
                paneReads[0]++;
            }
            done.accept(solid(w * h, video == null ? Color.WHITE : Color.BLACK));
        });
        try {
            style.sampler.panes = () -> List.of(pane);
            idle(50);
            markVisible(window);
            pane.layout(0, 0, 400, 100);
            style.apply("transparent", "auto");
            style.progress(1, 80);
            idle(30);
            assertTrue(paneReads[0] > 0);
            assertFalse(dark());
            surface.release();
            idle(750);
            assertTrue(dark());
        } finally {
            style.release();
            root.removeView(pane);
            surface.release();
            buffer.release();
        }
    }

    @Test public void failedPaneAndWindowCopiesKeepWallpaperAndStackInSurfaceOrder() {
        StatusBarSampler.Batch batch = new StatusBarSampler.Batch();
        int n = StatusBarSampler.COLS, h = StatusBarSampler.ROWS;
        Arrays.fill(batch.pixels, Color.WHITE);
        Rect full = new Rect(0, 0, n, h);
        batch.add(null, full, full);
        batch.add(null, full, new Rect(0, 0, n / 2, h));
        batch.add(null, full, new Rect(n / 2, 0, n, h));
        batch.add(null, full, full);
        List<Consumer<int[]>> callbacks = new ArrayList<>();
        List<int[]> completed = new ArrayList<>();
        batch.done = completed::add;
        batch.start(window, (source, pane, rect, width, height, done) -> callbacks.add(done));
        callbacks.get(3).accept(null);
        callbacks.get(2).accept(solid(n / 2 * h, Color.BLACK));
        callbacks.get(1).accept(solid(n / 2 * h, Color.BLACK));
        assertTrue(completed.isEmpty());
        callbacks.get(0).accept(solid(n * h, Color.WHITE));
        assertEquals(1, completed.size());
        assertFalse(StatusBarSampler.darkInk(completed.get(0), null));
        assertEquals(new Rect(0, 0, 600, 60), StatusBarSampler.project(new Rect(50, 25, 350, 55),
                new Rect(50, 25, 650, 625), 1200, 1200));
    }

    @Test public void transparentRegionsUseTheWallpaperAndIconAreasOutweighTheMiddle() {
        windowColor = Color.TRANSPARENT;
        style.sampler.wallpaper = (strip, pixels) -> {
            Arrays.fill(pixels, Color.WHITE);
            for (int i = 0; i < pixels.length; i++) {
                int x = i % StatusBarSampler.COLS;
                if (x >= 12 && x < 36) pixels[i] = Color.BLACK;
            }
        };
        style.apply("transparent", "auto");
        style.progress(1, 80);
        idle(30);
        assertTrue(dark());
        assertFalse(StatusBarSampler.darkInk(solid(144, Color.BLACK), true));
        assertTrue(StatusBarSampler.darkInk(solid(144, Color.WHITE), false));
    }

    @Test public void hiddenStoppedReplacedAndReleasedWindowsDiscardLateSamplesAndDropTheirStrips() {
        hold = true;
        style.apply("theme", "auto");
        style.progress(1, 80);
        idle(30);
        View original = style.fillForTest();
        assertNotNull(late);
        Consumer<int[]> old = late;
        int previous = fill();
        style.setOnScreen(false);
        assertNull(style.fillForTest());
        assertFalse(original.isAttachedToWindow());
        style.setOnScreen(true);
        idle(40);
        assertNotSame(original, style.fillForTest());
        assertNotSame(old, late);
        old.accept(solid(144, Color.WHITE));
        assertEquals(previous, fill());
        style.apply("transparent", "light");
        late.accept(solid(144, Color.WHITE));
        idle(100);
        assertFalse(dark());
        assertNull(style.fillForTest());
        style.apply("theme", "auto");
        idle(30);
        style.release();
        late.accept(solid(144, Color.WHITE));
        idle(800);
        assertNull(style.fillForTest());
    }
}
