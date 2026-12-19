package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.SurfaceView;
import android.view.SurfaceHolder;
import android.graphics.SurfaceTexture;
import org.robolectric.shadows.ShadowSurfaceView.FakeSurfaceHolder;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsAnimation;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inspector.WindowInspector;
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
        if (android.os.Build.VERSION.SDK_INT < 30) {
            return (window.getDecorView().getSystemUiVisibility() & View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR) != 0;
        }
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
        style.progress(1, 80, true);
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
        style.progress(1, 80, true);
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

    @Test public void permanentThemeUsesWholeWallpaperAndShadesWhileRevealsStillSampleContent() {
        android.graphics.Bitmap image = android.graphics.Bitmap.createBitmap(4, 2, android.graphics.Bitmap.Config.ARGB_8888);
        image.eraseColor(Color.BLACK);
        for (int x = 0; x < 4; x++) image.setPixel(x, 0, Color.WHITE);
        int average = DrawerWallpaper.average(image, Color.RED);
        assertEquals(Color.rgb(188, 188, 188), average);
        style.setWallpaperColor(average);
        style.apply("theme", "auto");
        style.progress(1, 80, false);
        idle(250);
        assertEquals(average, fill());
        style.apply("theme_dark", "auto");
        idle(250);
        assertTrue(Color.red(fill()) < 188);
        style.apply("theme_light", "auto");
        idle(250);
        assertTrue(Color.red(fill()) > 188);
        style.apply("theme", "auto");
        windowColor = Color.RED;
        style.progress(1, 80, true);
        idle(250);
        assertEquals(StatusBarSampler.blend(new int[]{Color.RED}, ThemeAccent.color(activity.get())), fill());
        style.progress(1, 80, false);
        idle(250);
        assertEquals(average, fill());
    }

    @Test public void aPermanentBarIgnoresChangingContentBelowTheInsetAndSwitchesBandsOnTheSameWindow() {
        style.release();
        int[] under = {Color.WHITE};
        style = new StatusBarStyle(window, Color.BLACK, (source, pane, rect, w, h, done) -> {
            region = rect;
            done.accept(solid(w * h, rect.bottom <= 80 ? under[0] : windowColor));
        });
        StatusBarPeek peek = new StatusBarPeek(window, "home");
        peek.setStyle(style);
        peek.attach(window.getDecorView(), SystemBars.LAYOUT_FLAGS);
        style.apply("theme", "auto");
        style.progress(1, 80, false);
        idle(250);
        assertEquals(0, region.top);
        assertEquals(80, region.bottom);
        int before = fill();
        windowColor = Color.BLACK;
        peek.onContentChanged("workspace swipe");
        window.getDecorView().getViewTreeObserver().dispatchOnDraw();
        idle(250);
        assertEquals(before, fill());
        assertTrue(dark());
        under[0] = Color.RED;
        window.getDecorView().getViewTreeObserver().dispatchOnDraw();
        idle(250);
        assertNotEquals(before, fill());
        style.progress(1, 80, true);
        idle(250);
        assertEquals(80, region.top);
        assertEquals(92, region.bottom);
        assertEquals(StatusBarSampler.blend(new int[]{Color.BLACK}, ThemeAccent.color(activity.get())), fill());
        style.progress(1, 80, false);
        idle(250);
        assertEquals(StatusBarSampler.blend(new int[]{Color.RED}, ThemeAccent.color(activity.get())), fill());
    }

    @Test public void hiddenPageChangeRejectsOldCopiesAndPreparesTheNextFirstFrame() {
        StatusBarPeek peek = new StatusBarPeek(window, "home");
        peek.setStyle(style);
        peek.setHidden(true);
        peek.attach(window.getDecorView(), SystemBars.LAYOUT_FLAGS);
        style.apply("theme", "auto");
        idle(250);
        View strip = style.fillForTest();
        assertTrue(dark());
        hold = true;
        peek.noteTouchDown(1);
        idle(30);
        Consumer<int[]> previousPage = late;
        assertNotNull(previousPage);
        peek.onContentChanged("page changed");
        idle(30);
        assertNotSame(previousPage, late);
        late.accept(solid(144, Color.RED));
        previousPage.accept(solid(144, Color.WHITE));
        peek.onEdgeSwipe();
        assertSame(strip, style.fillForTest());
        assertEquals(0f, strip.getTranslationY(), .01f);
        assertEquals(StatusBarSampler.blend(new int[]{Color.RED}, ThemeAccent.color(activity.get())), fill());
        assertEquals(StatusBarStyle.darkInk("auto", fill()), dark());
        peek.hidePeek("test");
    }

    @Test public void revealBeforeTheNewCopyNeverExposesThePreviousPagesFill() {
        style.apply("theme", "auto");
        style.progress(1, 80, true);
        idle(250);
        assertTrue(dark());
        style.progress(0, 80, true);
        hold = true;
        style.contentChanged();
        style.setBackdrop(Color.BLUE);
        idle(30);
        style.progress(1, 80, true);
        int accent = ThemeAccent.color(activity.get());
        assertEquals(StatusBarSampler.blend(new int[]{Color.BLUE}, accent), fill());
        assertFalse(dark());
        late.accept(solid(144, Color.RED));
        assertEquals(StatusBarSampler.blend(new int[]{Color.RED}, accent), fill());
    }

    @Test public void earlyRevealUsesTheNewWallpaperCropEvenIfItsAverageTopColourDidNotChange() {
        style.apply("theme", "auto");
        style.progress(1, 80, true);
        idle(250);
        style.progress(0, 80, true);
        style.sampler.wallpaper = (strip, pixels) -> {
            assertEquals(80, strip.top);
            assertEquals(92, strip.bottom);
            Arrays.fill(pixels, Color.BLUE);
        };
        style.contentChanged();
        style.progress(1, 80, true);
        assertEquals(StatusBarSampler.blend(new int[]{Color.BLUE}, ThemeAccent.color(activity.get())), fill());
        assertFalse(dark());
    }

    @Test public void permanentFillUsesTheActualInsetEvenWhenTheEdgeTargetIsTaller() {
        WindowInsets inset = new WindowInsets.Builder().setInsetsIgnoringVisibility(
                WindowInsets.Type.statusBars(), android.graphics.Insets.of(0, 12, 0, 0)).build();
        View root = new View(activity.get()) {
            @Override public WindowInsets getRootWindowInsets() { return inset; }
        };
        StatusBarPeek peek = new StatusBarPeek(window, "home");
        peek.setStyle(style);
        peek.attach(root, SystemBars.LAYOUT_FLAGS);
        style.apply("theme", "auto");
        idle(50);
        assertEquals(12, region.bottom);
        assertEquals(12, style.fillForTest().getLayoutParams().height);
    }

    @Test public void transientCopyFailureKeepsTheLastGoodColourAndInk() {
        style.apply("theme", "auto");
        style.progress(1, 80, false);
        idle(250);
        int before = fill();
        hold = true;
        window.getDecorView().getViewTreeObserver().dispatchOnDraw();
        idle(250);
        late.accept(null);
        assertEquals(before, fill());
        assertTrue(dark());
        hold = false;
        windowColor = Color.BLACK;
        idle(250);
        assertFalse(dark());
    }

    @Test public void themeUsesOnlyTheAdjacentBandEvenWhenInkIsForced() {
        style.apply("theme", "auto");
        style.progress(1, 80, true);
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
        assertEquals(reads, paneLookups);
    }

    @Test public void lateLauncherWindowsStayBelowTheParkedAndRevealedStatusBar() {
        WindowManager manager = activity.get().getWindowManager();
        style.apply("theme_dark", "auto");
        style.progress(0, 80, true);
        idle(250);
        View strip = style.fillForTest();
        View vertical = new View(activity.get());
        View drawer = new View(activity.get());
        try {
            BarWindows.addEveryPageBar(manager, vertical, new WindowManager.LayoutParams(64, 800),
                    "Vertical bar window");
            idle(50);
            // Raised make before break: a new strip above the sibling, the old one until the new one has drawn
            View previous = strip;
            strip = style.fillForTest();
            assertAbove(strip, vertical);
            assertEquals(-80f, strip.getTranslationY(), .01f);
            idle((int) StatusBarStyle.RAISED_OLD_STRIP_MAX_MS);
            assertFalse(previous.isAttachedToWindow());
            style.progress(.5f, 80, true);
            int color = fill();
            BarWindows.addEveryPageBar(manager, drawer, new WindowManager.LayoutParams(400, 800),
                    "Drawer overlay");
            idle(50);
            strip = style.fillForTest();
            assertAbove(strip, drawer);
            assertEquals(-40f, strip.getTranslationY(), .01f);
            assertEquals(color, fill());
            style.progress(1f, 80, true);
            assertEquals(0f, strip.getTranslationY(), .01f);
            assertTrue((((WindowManager.LayoutParams) strip.getLayoutParams()).flags
                    & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0);
        } finally {
            if (drawer.getParent() != null) manager.removeViewImmediate(drawer);
            if (vertical.getParent() != null) manager.removeViewImmediate(vertical);
        }
    }

    private static void assertAbove(View strip, View sibling) {
        List<View> roots = WindowInspector.getGlobalWindowViews();
        assertTrue(roots.contains(sibling));
        assertTrue(roots.indexOf(strip) > roots.indexOf(sibling));
    }

    @Test public void settingsUseTheLocalInsetForAllThreeThemeShades() {
        windowColor = Color.GRAY;
        int local = StatusBarSampler.blend(new int[]{Color.GRAY}, ThemeAccent.color(activity.get()));
        style.progress(1, 80, false);
        for (String mode : List.of("theme", "theme_dark", "theme_light")) {
            style.apply(mode, "auto");
            idle(250);
            assertEquals(0, region.top);
            assertEquals(80, region.bottom);
            int expected = mode.equals("theme") ? local : androidx.core.graphics.ColorUtils.blendARGB(
                    local, mode.equals("theme_dark") ? Color.BLACK : Color.WHITE, .3f);
            assertEquals(expected, fill());
        }
    }

    @Test public void settingsAndHomeDoNotShareTheMeasuredFill() {
        ActivityController<Activity> settings = Robolectric.buildActivity(Activity.class).setup();
        Window other = settings.get().getWindow();
        markVisible(other);
        StatusBarStyle second = new StatusBarStyle(other, Color.WHITE,
                (source, pane, rect, w, h, done) -> done.accept(solid(w * h, Color.BLACK)));
        try {
            style.apply("theme", "auto");
            style.progress(1, 80, true);
            second.apply("theme", "auto");
            second.progress(1, 80, true);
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

    @Test public void transparentAutomaticInkSamplesPanesBehindIconsWhileManualAndSystemSkipSampling() {
        style.progress(1, 80, true);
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
        style.progress(0, 80, true);
        int hidden = reads;
        idle(800);
        assertEquals(hidden, reads);
    }

    private SurfaceView videoPane(Surface surface) {
        return new SurfaceView(activity.get()) {
            private final SurfaceHolder holder = new FakeSurfaceHolder() {
                @Override public Surface getSurface() { return surface; }
                @Override public Rect getSurfaceFrame() { return new Rect(0, 0, 800, 200); }
            };
            @Override public SurfaceHolder getHolder() { return holder; }
        };
    }

    @Test public void themeBlendsOnlyTheCoveredAreaAndTracksVideoEvenWithForcedInk() {
        SurfaceTexture buffer = new SurfaceTexture(0);
        Surface surface = new Surface(buffer);
        FrameLayout root = (FrameLayout) window.getDecorView();
        SurfaceView pane = videoPane(surface);
        root.addView(pane, new FrameLayout.LayoutParams(200, 100));
        style.release();
        int[] videoColor = {Color.BLACK};
        boolean[] unavailable = {false};
        style = new StatusBarStyle(window, Color.WHITE, (source, video, rect, w, h, done) -> {
            if (video != null) {
                assertSame(surface, video);
                assertEquals(new Rect(0, 160, 800, 184), rect);
                assertEquals(StatusBarSampler.COLS / 2, w);
                if (unavailable[0]) {
                    done.accept(null);
                    return;
                }
            }
            done.accept(solid(w * h, video == null ? Color.WHITE : videoColor[0]));
        });
        try {
            style.sampler.panes = () -> List.of(pane);
            idle(50);
            markVisible(window);
            pane.layout(0, 0, 200, 100);
            int accent = ThemeAccent.color(activity.get());
            style.apply("theme", "light");
            style.progress(1, 80, true);
            idle(30);
            assertEquals(StatusBarSampler.blend(new int[]{Color.WHITE, Color.BLACK}, accent), fill());
            unavailable[0] = true;
            idle(660);
            assertEquals("a single missed frame must not flash the underlying white window",
                    StatusBarSampler.blend(new int[]{Color.WHITE, Color.BLACK}, accent), fill());
            unavailable[0] = false;
            videoColor[0] = Color.RED;
            idle(750);
            assertEquals(StatusBarSampler.blend(new int[]{Color.WHITE, Color.RED}, accent), fill());
            surface.release();
            idle(750);
            assertEquals(StatusBarSampler.blend(new int[]{Color.WHITE}, accent), fill());
            assertFalse(dark());
        } finally {
            style.release();
            root.removeView(pane);
            surface.release();
            buffer.release();
        }
    }

    @Test public void transparentBarUsesHostedVideoAndFallsBackWhenTheBufferIsGone() {
        SurfaceTexture buffer = new SurfaceTexture(0);
        Surface surface = new Surface(buffer);
        FrameLayout root = (FrameLayout) window.getDecorView();
        SurfaceView pane = videoPane(surface);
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
            style.progress(1, 80, true);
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
        style.progress(1, 80, true);
        idle(30);
        assertTrue(dark());
        assertFalse(StatusBarSampler.darkInk(solid(144, Color.BLACK), true));
        assertTrue(StatusBarSampler.darkInk(solid(144, Color.WHITE), false));
    }

    @Test public void aParkedFillPreparesOnceAndDoesNotPollOrSurviveAChangeOfMode() {
        style.apply("theme", "auto");
        style.progress(0, 89, true);
        idle(250);
        View fill = style.fillForTest();
        assertTrue(fill.isAttachedToWindow());
        assertEquals(1, reads);
        assertTrue(dark());
        assertEquals(-89f, fill.getTranslationY(), .01f);
        style.progress(1, 89, true);
        assertEquals(0f, fill.getTranslationY(), .01f);
        assertEquals(StatusBarSampler.blend(new int[]{Color.WHITE}, ThemeAccent.color(activity.get())), fill());
        idle(250);
        assertTrue(reads > 1);
        int shown = reads;
        style.progress(0, 89, true);
        window.getDecorView().getViewTreeObserver().dispatchOnDraw();
        idle(1000);
        assertSame(fill, style.fillForTest());
        assertEquals(shown, reads);
        style.apply("transparent", "auto");
        idle(250);
        assertFalse(fill.isAttachedToWindow());
        assertNull(style.fillForTest());
        assertEquals("one preparation for automatic transparent icons", shown + 1, reads);
        assertEquals(89 / 4, region.top);
        idle(1000);
        assertEquals(shown + 1, reads);
    }

    @Test public void themeFillTracksSystemRevealEvenIfAttachedBetweenFrames() {
        style.apply("theme", "dark");
        style.progress(0, 89, true);
        View decor = window.getDecorView();
        int bars = WindowInsets.Type.statusBars();
        WindowInsetsAnimation animation = new WindowInsetsAnimation(bars, null, 250);
        decor.dispatchWindowInsetsAnimationPrepare(animation);
        style.progress(1, 89, true);
        WindowInsets partial = new WindowInsets.Builder()
                .setInsets(bars, android.graphics.Insets.of(0, 30, 0, 0)).build();
        decor.dispatchWindowInsetsAnimationProgress(partial, List.of(animation));
        idle(30);
        View fill = style.fillForTest();
        assertEquals(-59f, fill.getTranslationY(), .01f);
        style.progress(1, 89, true);
        assertEquals(-59f, fill.getTranslationY(), .01f);
        decor.dispatchWindowInsetsAnimationEnd(animation);
        assertSame(fill, style.fillForTest());
        assertEquals(0f, fill.getTranslationY(), .01f);
        assertTrue(dark());
    }

    @Test public void cancelledRevealBeforeTheFirstFrameCannotLeaveAnUncolouredBar() {
        style.apply("theme", "auto");
        style.progress(0, 89, true);
        idle(250);
        View decor = window.getDecorView();
        WindowInsetsAnimation show = new WindowInsetsAnimation(WindowInsets.Type.statusBars(), null, 250);
        decor.dispatchWindowInsetsAnimationPrepare(show);
        style.progress(1, 89, true);
        // On Android 11 a cancellation before onStart does not deliver onEnd.
        if (android.os.Build.VERSION.SDK_INT >= 31) decor.dispatchWindowInsetsAnimationEnd(show);
        idle(50);
        assertEquals(0f, style.fillForTest().getTranslationY(), .01f);
        assertEquals(255, Color.alpha(fill()));
    }

    @Test public void hideKeepsTheFillBehindTheIconsUntilTheLastInsetFrame() {
        style.apply("theme", "auto");
        style.progress(1, 89, true);
        idle(250);
        View decor = window.getDecorView();
        int bars = WindowInsets.Type.statusBars();
        WindowInsetsAnimation hide = new WindowInsetsAnimation(bars, null, 250);
        decor.dispatchWindowInsetsAnimationPrepare(hide);
        style.progress(0, 89, true);
        assertEquals(0f, style.fillForTest().getTranslationY(), .01f);
        WindowInsets partial = new WindowInsets.Builder()
                .setInsets(bars, android.graphics.Insets.of(0, 40, 0, 0)).build();
        decor.dispatchWindowInsetsAnimationProgress(partial, List.of(hide));
        assertEquals(-49f, style.fillForTest().getTranslationY(), .01f);
        int previous = fill();
        windowColor = Color.BLACK;
        style.contentChanged();
        idle(50);
        assertEquals(previous, fill());
        decor.dispatchWindowInsetsAnimationEnd(hide);
        assertEquals(-89f, style.fillForTest().getTranslationY(), .01f);
        assertNotEquals(previous, fill());
    }

    @Test public void fastEdgeFlickUsesTheThemeIconsAndConfiguredTimeout() {
        StatusBarPeek peek = new StatusBarPeek(window, "settings");
        peek.setStyle(style);
        peek.setHideAfterSeconds(4);
        peek.setHidden(true);
        peek.attach(window.getDecorView(), SystemBars.LAYOUT_FLAGS);
        style.apply("theme", "dark");
        androidx.core.view.WindowCompat.getInsetsController(window, window.getDecorView())
                .setAppearanceLightStatusBars(false);
        MotionEvent down = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 100, 5, 0);
        MotionEvent up = MotionEvent.obtain(0, 85, MotionEvent.ACTION_UP, 125, 110, 0);
        try {
            assertEquals(StatusBarPeek.Touch.PASS, peek.filterTouch(down));
            assertEquals(StatusBarPeek.Touch.CANCEL, peek.filterTouch(up));
        } finally {
            down.recycle();
            up.recycle();
        }
        idle(100);
        assertTrue(peek.peeking());
        assertFalse(peek.following());
        assertNotNull(style.fillForTest());
        assertTrue(dark());
        idle(3800);
        assertTrue(peek.peeking());
        idle(200);
        assertFalse(peek.peeking());
        assertEquals(-style.fillForTest().getLayoutParams().height, style.fillForTest().getTranslationY(), .01f);
    }

    @Test public void hiddenStoppedReplacedAndReleasedWindowsDiscardLateSamplesAndDropTheirStrips() {
        hold = true;
        style.apply("theme", "auto");
        style.progress(1, 80, true);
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
