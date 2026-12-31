package com.android.launcher66;

import static org.junit.Assert.*;

import android.app.Application;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TabWidget;

import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.LogcatWorker;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLog;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/**
 * The finished pictures of the drawer's icons (DrawerIcons): the start of the launcher has no part in them, every app has
 * its one soon after, a drawer that is opened before has those in view first, and the home screen's icons stay as they are.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "w1280dp-h720dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DrawerIconsTest {
    @Test public void speculativePicturesOnlyYieldWhileTheHostStartsAndNobodyOpenedTheDrawer() {
        assertTrue(DrawerIcons.yieldPictures(false, true, 0));
        assertTrue(DrawerIcons.yieldPictures(false, true, 1999));
        assertFalse(DrawerIcons.yieldPictures(false, true, 2000));
        assertFalse(DrawerIcons.yieldPictures(true, true, 0));
        assertFalse(DrawerIcons.yieldPictures(false, false, 0));
    }
    private static final int WIDTH = 1280, HEIGHT = 720, SIDE = 100, APPS = 60;
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private Application app;
    private HomePrefs prefs;
    private Launcher home;
    private AppsCustomizeTabHost host;
    private AppsCustomizePagedView pager;
    private AppsVerticalView vertical;
    private final ArrayList<AppInfo> apps = new ArrayList<>();

    @Before public void setup() {
        app = RuntimeEnvironment.getApplication();
        prefs = HomePrefs.of(app);
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).putString(Keys.ALL_APPS_TEXT_SIZE, "18")
                .putString(Keys.ALL_APPS_SCROLL, "vertical").putString(IconTarget.DRAWER.shapeKey, "Round").apply();
        ReflectionHelpers.setStaticField(DrawerFolderStyles.class, "sInstance", null);
        home = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(home);
        Launcher.app_icon_size = SIDE;
        LauncherAppState.getInstance().initDynamicGrid(home, HEIGHT, WIDTH, WIDTH, HEIGHT, WIDTH, HEIGHT);
        LauncherAppState.getInstance().getDynamicGrid().getDeviceProfile().updateIconTextSize(18);
        Utilities.setIconSize(SIDE);
        home.mPrefs = prefs;
        DragController drag = new DragController(home);
        ReflectionHelpers.setField(home, "mDragController", drag);
        TabWidget legacyTabs = new TabWidget(home);
        legacyTabs.setId(android.R.id.tabs);
        legacyTabs.addView(new View(home));
        home.setContentView(legacyTabs);
        host = (AppsCustomizeTabHost) LayoutInflater.from(home).inflate(R.layout.apps_customize_pane, null);
        host.setId(R.id.apps_customize_pane);
        host.setVisibility(View.INVISIBLE);
        home.setContentView(host);
        home.mAppsCustomizeTabHost = host;
        pager = host.findViewById(R.id.apps_customize_pane_content);
        pager.setup(home, drag);
        ReflectionHelpers.setField(home, "mAppsCustomizeContent", pager);
        vertical = host.findViewById(R.id.apps_vertical);
        Launcher.mLauncher = home;
        home.mWorkspaceLoading = true;
        home.mPaused = false;
        for (int i = 0; i < APPS; i++) apps.add(info(i));
    }

    @After public void end() {
        DrawerFolderStyles.changed(app);
        Launcher.mLauncher = null;
    }

    private static int color(int i) {
        return Color.HSVToColor(new float[] {i * 360f / APPS, 1, 1});
    }

    private static AppInfo info(int i) {
        AppInfo info = new AppInfo();
        info.title = String.format("App %02d", i);
        info.componentName = new ComponentName("test.app" + i, "Main");
        info.intent = new Intent(Intent.ACTION_MAIN).setComponent(info.componentName);
        info.iconBitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
        info.iconBitmap.eraseColor(color(i));
        return info;
    }

    private void layout() {
        host.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY));
        host.layout(0, 0, WIDTH, HEIGHT);
    }

    /** What the end of the start does with the list of the apps. */
    private void bind() {
        pager.setApps(new ArrayList<>(apps));
        pager.syncTabs();
        pager.setContentType(AppsCustomizePagedView.ContentType.Applications);
        layout();
    }

    private void startIsOver() {
        home.mWorkspaceLoading = false;
        DrawerIcons.start(app);
        List<Application.ActivityLifecycleCallbacks> all = ReflectionHelpers.getField(app, "mActivityLifecycleCallbacks");
        for (Object callbacks : all.toArray()) {
            if (callbacks.getClass().getName().contains("AfterStart")) {
                ((Application.ActivityLifecycleCallbacks) callbacks).onActivityResumed(home);
            }
        }
        idle(600);
    }

    private static void idle(long ms) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private static void await(String what, BooleanSupplier there) throws InterruptedException {
        long end = System.nanoTime() + 20_000_000_000L;
        while (!there.getAsBoolean()) {
            assertTrue(what, System.nanoTime() < end);
            Thread.sleep(5);
            idle(16); // Include a bounded delivery of background results.
        }
    }

    private List<PagedViewIcon> views() {
        List<PagedViewIcon> out = new ArrayList<>();
        for (int i = 0; i < vertical.list().getChildCount(); i++) out.add((PagedViewIcon) vertical.list().getChildAt(i));
        return out;
    }

    private static Drawable picture(PagedViewIcon icon) {
        return icon.getCompoundDrawables()[1];
    }

    private static boolean complete(Drawable picture) {
        return picture instanceof DrawerIcons.Picture made && made.complete(made.getBounds().width());
    }

    /** What the screen shows of the picture in this moment, with nothing made for it by the drawing. */
    private static Bitmap draw(Drawable icon) {
        Bitmap picture = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(picture);
        canvas.scale(SIDE / (float) icon.getBounds().width(), SIDE / (float) icon.getBounds().height());
        icon.draw(canvas);
        return picture;
    }

    private static void assertRound(AppInfo app, Drawable shown) {
        Bitmap picture = draw(shown);
        assertEquals("the middle of " + app.title, app.iconBitmap.getPixel(50, 50), picture.getPixel(50, 50));
        assertEquals("cut by the shape", 0, Color.alpha(picture.getPixel(3, 3)));
    }

    private static DrawerIcons instance() {
        return ReflectionHelpers.getStaticField(DrawerIcons.class, "sInstance");
    }

    private static int made() {
        android.util.LruCache<?, ?> made = ReflectionHelpers.getField(instance(), "mMade");
        return made.snapshot().size();
    }

    @Test public void theStartHasNoPartInIt() {
        bind();
        assertNull(instance());
        for (PagedViewIcon icon : views()) assertFalse(picture(icon) instanceof DrawerIcons.Picture);
        // The drawer that was open before comes back with the launcher: nobody opened it
        home.mPaused = true;
        pager.onLauncherTransitionPrepare(home, false, false);
        assertNull(instance());
        // The home is not bound yet
        home.mWorkspaceLoading = true;
        DrawerIcons.start(app);
        idle(5_000);
        assertNull(instance());
    }

    @Test public void everyAppHasItsPictureSoonAfterTheStart() throws Exception {
        bind();
        List<PagedViewIcon> bound = views();
        assertTrue("not every app is in view", bound.size() < APPS);
        startIsOver();
        assertNotNull(instance());
        await("a picture for every app", () -> made() == APPS);
        assertEquals("the views were not bound again", bound, views());
        for (PagedViewIcon icon : bound) {
            assertTrue(complete(picture(icon)));
            assertRound((AppInfo) icon.getTag(), picture(icon));
        }
        // Whatever is bound from here on has its picture in the same moment: scrolled to, another tab, an opened folder
        for (AppInfo info : apps) {
            PagedViewIcon icon = new PagedViewIcon(home);
            icon.applyFromApplicationInfo(info, true, null);
            assertTrue(complete(picture(icon)));
            assertRound(info, picture(icon));
            assertFalse("what the home screen keeps of the icon is left alone",
                    IconStyle.reshaped(info.iconBitmap, "Round"));
        }
    }

    @Test public void aDrawerOpenedDuringTheStartHasTheIconsInViewFirstAndOnlyThose() throws Exception {
        bind();
        pager.onLauncherTransitionPrepare(home, true, false);
        assertNotNull(instance());
        await("the pictures in view", () -> views().stream().allMatch(icon -> complete(picture(icon))));
        for (PagedViewIcon icon : views()) assertRound((AppInfo) icon.getTag(), picture(icon));
        idle(5_000);
        assertEquals("the others wait for the end of the start", views().size(), made());
        startIsOver();
        await("and then come", () -> made() == APPS);
    }

    @Test public void aListThatComesIntoAnOpenDrawerHasItsPicturesToo() throws Exception {
        pager.onLauncherTransitionPrepare(home, true, false);
        host.setVisibility(View.VISIBLE);
        bind();
        assertTrue(picture(views().get(0)) instanceof DrawerIcons.Picture);
        await("the pictures in view", () -> views().stream().allMatch(icon -> complete(picture(icon))));
    }

    private static long messages(String prefix) {
        return ShadowLog.getLogsForTag("DrawerIcons").stream()
                .filter(item -> item.msg.startsWith(prefix)).count();
    }

    @Test public void activeBootCaptureGetsAnIndependentCompletionEvenWithoutLogcatOutput() throws Exception {
        LogcatWorker worker = LogcatWorker.get();
        java.util.Queue<String> notes = ReflectionHelpers.getField(worker, "pendingNotes");
        ReflectionHelpers.setField(worker, "trigger", LogcatWorker.Trigger.COLD_START);
        LogcatWorker.noteDrawerRound("ordered", "idle");
        assertTrue(notes.isEmpty());
        ReflectionHelpers.setField(worker, "running", true);
        try {
            bind();
            startIsOver();
            await("all pictures", () -> made() == APPS);
            assertTrue(notes.stream().anyMatch(line -> line.startsWith("===== Drawer round ordered round=")));
            assertEquals(1, notes.stream().filter(line -> line.startsWith("===== Drawer round completed ")
                    && line.contains("delivered=" + APPS + " ") && line.contains("readCrcMs=")
                    && line.contains("(uptime ")).count());
            notes.clear();
            ReflectionHelpers.setField(worker, "draining", true);
            LogcatWorker.noteDrawerRound("completed", "past the cutoff");
            LogcatWorker.noteStartup("Workspace bind", "past the cutoff");
            ReflectionHelpers.setField(worker, "draining", false);
            ReflectionHelpers.setField(worker, "trigger", LogcatWorker.Trigger.MANUAL);
            LogcatWorker.noteDrawerRound("completed", "manual");
            LogcatWorker.noteStartup("Workspace bind", "manual");
            assertTrue(notes.isEmpty());
            ReflectionHelpers.setField(worker, "trigger", LogcatWorker.Trigger.PROCESS_START);
            var profile = new StartupTiming.Layout();
            profile.startBatch(0);
            profile.hiddenBatchFinished(false);
            profile.measures++;
            profile.layouts++;
            profile.measureMs = 47;
            profile.layoutMs = 140;
            profile.traversalCpu = 80;
            profile.startBatch(6);
            profile.finish();
            assertEquals(1, notes.size());
            assertTrue(notes.element().startsWith("===== Workspace layout start/passes/layouts/ms/cpu=[0/1/1/187/80]"));
            assertTrue(notes.element().contains("totalMs=187"));
        } finally {
            ReflectionHelpers.setField(worker, "running", false);
            ReflectionHelpers.setField(worker, "draining", false);
            ReflectionHelpers.setField(worker, "trigger", LogcatWorker.Trigger.PROCESS_START);
            notes.clear();
        }
    }

    @Test public void slowReplacedAndCancelledOrdersHaveDistinctReportsAndNoStaleTimers() throws Exception {
        bind();
        startIsOver();
        await("initial pictures", () -> made() == APPS);
        DrawerIcons drawer = instance();
        assertFalse(DrawerIcons.preparingFirstPictures());
        android.util.LruCache<ComponentName, Object> cache = ReflectionHelpers.getField(drawer, "mMade");
        ComponentName key = apps.get(APPS - 1).componentName;
        Object saved = cache.remove(key);
        assertNotNull(saved);
        ExecutorService later = ReflectionHelpers.getField(drawer, "mLater");
        CountDownLatch gate = new CountDownLatch(1);
        later.submit(() -> gate.await(30, TimeUnit.SECONDS));
        long finished = messages("Drawer jobs ");
        long pending = messages("Drawer progress pending");
        try {
            ReflectionHelpers.callInstanceMethod(drawer, "makeAll");
            idle(10_001);
            assertTrue(DrawerIcons.preparingFirstPictures());
            assertEquals(pending + 1, messages("Drawer progress pending"));
            assertTrue(ShadowLog.getLogsForTag("DrawerIcons").stream()
                    .anyMatch(item -> item.msg.contains("queued=1 running=0 awaitingDelivery=0")));
            ReflectionHelpers.callInstanceMethod(drawer, "makeAll");
            assertEquals(1, messages("Drawer progress superseded"));
            cache.put(key, saved);
            ReflectionHelpers.callInstanceMethod(drawer, "makeAll");
            assertEquals(1, messages("Drawer progress cancelled"));
            assertFalse(DrawerIcons.preparingFirstPictures());
            assertEquals(finished, messages("Drawer jobs "));
            cache.remove(key);
            ReflectionHelpers.callInstanceMethod(drawer, "makeAll");
        } finally {
            gate.countDown();
        }
        await("the replacement completes", () -> !DrawerIcons.preparingFirstPictures());
        assertEquals(finished + 1, messages("Drawer jobs "));
        idle(26_000);
        assertEquals(pending + 1, messages("Drawer progress pending"));
        assertEquals(APPS, made());
    }

    @Test public void openingPromotesACompletedHiddenPictureBeforeTheBatchTimer() throws Exception {
        bind();
        startIsOver();
        await("initial pictures", () -> made() == APPS);
        PagedViewIcon view = views().get(0);
        AppInfo fresh = info(APPS + 1);
        view.applyFromApplicationInfo(fresh, true, null);
        // Let the single hidden worker finish, keeping the UI clock still.
        ExecutorService later = ReflectionHelpers.getField(instance(), "mLater");
        later.submit(() -> {}).get(10, TimeUnit.SECONDS);
        assertFalse(complete(picture(view)));
        DrawerIcons.opening(home);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue(complete(picture(view)));
        assertRound(fresh, picture(view));
        idle(30);
        assertEquals(APPS + 1, made());
        int waiting = ReflectionHelpers.getField(instance(), "mOpenedWaiting");
        assertEquals(0, waiting);
    }

    @Test public void untilThePictureComesTheOneThatWasThereIsSeen() {
        AppInfo info = apps.get(0);
        IconStyle.reshape(info.iconBitmap, "Round");
        bind();
        PagedViewIcon icon = views().get(0);
        Bitmap before = draw(picture(icon));
        pager.onLauncherTransitionPrepare(home, true, false);
        assertTrue(picture(icon) instanceof DrawerIcons.Picture);
        assertTrue(before.sameAs(draw(picture(icon))));
    }

    @Test public void anotherIconOrLookIsMadeAgainAndTheOldPictureStaysUntilThen() throws Exception {
        bind();
        startIsOver();
        await("a picture for every app", () -> made() == APPS);
        AppInfo info = apps.get(3);
        int old = info.iconBitmap.getPixel(50, 50);
        info.iconBitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
        info.iconBitmap.eraseColor(Color.GRAY);
        PagedViewIcon icon = new PagedViewIcon(home);
        icon.applyFromApplicationInfo(info, true, null);
        assertFalse(complete(picture(icon)));
        assertEquals(old, draw(picture(icon)).getPixel(50, 50));
        await("the new icon", () -> complete(picture(icon)));
        assertRound(info, picture(icon));

        // The app's icon changes under a view that is not bound again: its picture is made for it, once
        AppInfo other = apps.get(4);
        PagedViewIcon kept = new PagedViewIcon(home);
        kept.applyFromApplicationInfo(other, true, null);
        other.iconBitmap = info.iconBitmap;
        draw(picture(kept));
        await("the icon it has now", () -> complete(picture(kept)));
        draw(picture(kept));
        assertTrue("nothing more is ordered", ((java.util.Map<?, ?>) ReflectionHelpers.getField(instance(), "mJobs")).isEmpty());

        // The settings: ready before the user comes back
        prefs.edit().putString(IconTarget.DRAWER.shapeKey, "Square").apply();
        idle(1_500);
        PagedViewIcon next = new PagedViewIcon(home);
        await("the new shape", () -> {
            next.applyFromApplicationInfo(apps.get(50), true, null);
            return complete(picture(next));
        });
        assertEquals(255, Color.alpha(draw(picture(next)).getPixel(3, 3)));
    }

    /** What a reboot leaves of the launcher: the settings, the apps and the file of the pictures. */
    private void reboot() throws Exception {
        IconSetTest.write();
        // The JVM survives this simulated reboot. Old drawers must not see the
        // next preferences edit and populate the new process's icon cache.
        DrawerIcons previous = instance();
        prefs.unregisterOnSharedPreferenceChangeListener(ReflectionHelpers.getField(previous, "mChanges"));
        android.os.Handler main = ReflectionHelpers.getField(previous, "mMain");
        main.removeCallbacksAndMessages(null);
        IconSetTest.restart();
        ReflectionHelpers.setStaticField(DrawerIcons.class, "sInstance", null);
        ReflectionHelpers.setStaticField(DrawerIcons.class, "sStartOver", false);
        for (AppInfo info : apps) {
            // As it is after it was saved as a picture and read again
            info.iconBitmap = info.iconBitmap.copy(Bitmap.Config.ARGB_8888, true);
        }
    }

    /** All pictures after the start. @return how many of them were kept from before */
    private int after() throws Exception {
        bind();
        startIsOver();
        await("a picture for every app", () -> made() == APPS
                && ((java.util.Map<?, ?>) ReflectionHelpers.getField(instance(), "mJobs")).isEmpty());
        for (AppInfo info : apps) {
            PagedViewIcon icon = new PagedViewIcon(home);
            icon.applyFromApplicationInfo(info, true, null);
            assertTrue(complete(picture(icon)));
            Bitmap rendered = draw(picture(icon));
            assertEquals(info.iconBitmap.getPixel(50, 50), rendered.getPixel(50, 50));
            int corner = "Square".equals(prefs.getString(IconTarget.DRAWER.shapeKey, "")) ? 255 : 0;
            assertEquals("shape of " + info.title, corner, Color.alpha(rendered.getPixel(3, 3)));
        }
        return ReflectionHelpers.getField(instance(), "mAllKept");
    }

    /** The owner, 2026-12-25: a set of icons that was made once is restored after a reboot. */
    @Test public void afterARebootThePicturesAreRestoredAndOnlyWhatChangedIsMade() throws Exception {
        try {
            IconSetTest.installed(app, app.getPackageName(), 3);
            for (AppInfo info : apps) IconSetTest.installed(app, info.componentName.getPackageName(), 4);
            assertEquals(0, after());
            reboot();
            assertEquals("all of them", APPS, after());

            reboot();
            apps.get(2).iconBitmap.eraseColor(Color.GRAY);
            IconSetTest.installed(app, "test.app5", 6);
            assertEquals("but another icon and an updated app", APPS - 2, after());
            reboot();
            assertEquals(APPS, after());

            reboot();
            prefs.edit().putString(IconTarget.DRAWER.shapeKey, "Square").apply();
            assertEquals("another shape", 0, after());
        } finally {
            IconSetTest.restart();
            for (java.io.File file : IconSetTest.files(app)) file.delete();
        }
    }

    @Test public void theIconsInAFolderHaveThemToo() throws Exception {
        DrawerFolders folders = new DrawerFolders();
        DrawerFolders.Entry entry = folders.add();
        entry.rename("Travel");
        for (int i = 0; i < 9; i++) entry.packages.add("test.app" + i);
        folders.order = DrawerFolders.Order.FIRST;
        folders.save(prefs);
        prefs.edit().putString(DrawerFolderLook.LAYOUT, "grid_9").apply();
        bind();
        pager.onLauncherTransitionPrepare(home, true, false);
        layout();
        PagedViewIcon folder = views().get(0);
        assertTrue(folder.getTag() instanceof DrawerFolderItem);
        LayerDrawable picture = (LayerDrawable) picture(folder);
        assertEquals("the chosen look is there with the first frame", 10, picture.getNumberOfLayers());
        await("the pictures of the members", () -> {
            for (int i = 1; i < 10; i++) if (!complete(picture.getDrawable(i))) return false;
            return true;
        });
        for (int i = 1; i < 10; i++) {
            DrawerIcons.Picture member = (DrawerIcons.Picture) picture.getDrawable(i);
            assertTrue("made as large as the icon of the app itself", member.complete(picture(views().get(1)).getBounds().width()));
        }
    }

    @Test public void iconsThatAreThereAtOnceHaveNoPartInIt() {
        prefs.edit().putString(IconTarget.DRAWER.shapeKey, LegacyIcons.NONE).apply();
        bind();
        startIsOver();
        assertNotNull(instance());
        for (PagedViewIcon icon : views()) assertTrue(picture(icon) instanceof FastBitmapDrawable);
        idle(2_000);
        assertEquals(0, made());
    }

    @Test @Config(shadows = {LauncherStrictMode.Screens.class, IconThemesTest.TestPack.class})
    public void theClockOfAPackTicksInEveryViewAndIsNotKept() throws Exception {
        IconThemesTest.installPack(app, "example.clocks", () -> new LayerDrawable(
                new Drawable[] {new ColorDrawable(Color.RED), new ColorDrawable(Color.BLUE)}));
        prefs.edit().putString(IconTarget.DRAWER.shapeKey, LegacyIcons.NONE).apply();
        IconTarget.DRAWER.select(prefs, "example.clocks", false);
        AppInfo clock = apps.get(0);
        clock.componentName = new ComponentName("clock.app", "clock.app.Main");
        clock.intent = new Intent(Intent.ACTION_MAIN).setComponent(clock.componentName);
        bind();
        startIsOver();
        PagedViewIcon first = new PagedViewIcon(home), second = new PagedViewIcon(home);
        first.applyFromApplicationInfo(clock, true, null);
        second.applyFromApplicationInfo(clock, true, null);
        await("a clock in each view", () -> complete(picture(first)) && complete(picture(second)));
        Drawable one = ((DrawerIcons.Picture) picture(first)).getDrawable();
        Drawable other = ((DrawerIcons.Picture) picture(second)).getDrawable();
        assertTrue(IconStyle.live(one) && IconStyle.live(other));
        assertNotSame(one, other);
    }
}
