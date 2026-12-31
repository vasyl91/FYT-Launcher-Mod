package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

/**
 * The icons' disk cache (AppIconDiskCache): a clear() before its file is read reads nothing and drops what the file
 * holds once it is read; an entry kept for an install time only says "no icon", not "other size".
 *
 * <p>The cache asks the package manager about another app only off the main thread, so the steps that need it run on a
 * worker thread.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class AppIconDiskCacheTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final ComponentName APP = new ComponentName("p.app", "p.app.Main");

    private Context context;
    private ApplicationInfo info;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        info = new ApplicationInfo();
        info.packageName = APP.getPackageName();
        info.sourceDir = "/data/app/p.app/base.apk";
        PackageInfo pi = new PackageInfo();
        pi.packageName = APP.getPackageName();
        pi.applicationInfo = info;
        pi.lastUpdateTime = 5L;
        shadowOf(context.getPackageManager()).installPackage(pi);
    }

    /** Runs the step on a worker thread and hands its result back; its failure fails the test. */
    private static <T> T offMain(java.util.concurrent.Callable<T> step) throws Exception {
        FutureTask<T> result = new FutureTask<>(step);
        new Thread(result).start();
        return result.get();
    }

    @Test
    public void workspaceStampIsReusedOnlyForTheMatchingInstallAndUntilTheNextList() throws Exception {
        AppIconDiskCache cache = new AppIconDiskCache(context);
        PackageInfo installed = new PackageInfo();
        installed.packageName = info.packageName;
        installed.applicationInfo = new ApplicationInfo(info);
        installed.lastUpdateTime = 99L;
        long before = offMain(() -> {
            cache.noteInstall(info, installed);
            cache.putFirstInstallTime(APP, info, 42L);
            return cache.getFirstInstallTime(APP, info);
        });
        assertEquals(42L, before);
        cache.beginLoad();
        installed.applicationInfo.sourceDir = "/data/app/other/base.apk";
        cache.noteInstall(info, installed);
        // Android reports time 5 for this path, so the entry stamped with 99 must miss.
        assertEquals(-1L, (long) offMain(() -> cache.getFirstInstallTime(APP, info)));
    }

    @Test
    public void theDefaultIconPlateCanBeSkippedAtEveryDensity() throws Exception {
        offMain(() -> {
            Path res = Path.of("src/main/res");
            if (!Files.isDirectory(res)) res = Path.of("app/src/main/res");
            try (var files = Files.walk(res, 2)) {
                var plates = files.filter(p -> p.getFileName().toString().startsWith("icon_bg.")).toList();
                assertFalse(plates.isEmpty());
                for (Path plate : plates) {
                    Bitmap image = BitmapFactory.decodeFile(plate.toString());
                    assertNotNull(plate.toString(), image);
                    int width = image.getWidth();
                    int height = image.getHeight();
                    int[] pixels = new int[width * height];
                    image.getPixels(pixels, 0, width, 0, 0, width, height);
                    assertTrue(plate.toString(), java.util.Arrays.stream(pixels).allMatch(pixel -> (pixel >>> 24) == 0));
                }
            }
            return null;
        });
    }

    @Test
    public void preloadedIconsStillNeedTheRightSizeAndTheCurrentInstall() throws Exception {
        offMain(() -> {
            AppIconDiskCache written = new AppIconDiskCache(context);
            Bitmap original = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888);
            original.setDensity(240);
            written.putTitleAndIcon(APP, info, "Home", original, true);
            written.saveNow();
            return null;
        });
        AppIconDiskCache cache = new AppIconDiskCache(context);
        cache.beginLoad(); // Queries and the label sort do not need the decoder to stop.
        assertEquals(0, (int) offMain(() -> cache.warmIcons(399)));
        assertEquals(1, (int) offMain(() -> cache.warmIcons(4096)));
        cache.stopPreloadingIcons();
        assertEquals(0, (int) offMain(() -> cache.warmIcons(4096)));
        cache.setIconSize(20, 20);
        assertNull(offMain(() -> cache.getIcon(APP, info)));
        assertNull(offMain(() -> cache.getCachedIcon(APP, info)));
        cache.setIconSize(10, 10);
        Bitmap decoded = offMain(() -> cache.getIcon(APP, info));
        assertNotNull(decoded);
        assertEquals(240, decoded.getDensity());
        AppIconDiskCache.CachedIcon hit = offMain(() -> cache.getCachedIcon(APP, info));
        assertEquals(decoded, hit.bitmap());
        assertTrue(hit.legacy());
        assertEquals("Home", hit.title());
        assertFalse(cache.takeNotes().contains("on-demand PNGs"));
        AppIconDiskCache late = new AppIconDiskCache(context);
        late.beginLoad();
        late.stopPreloadingIcons();
        assertEquals(0, (int) offMain(() -> late.warmIcons(4096)));
        late.setIconSize(10, 10);
        assertNotNull(offMain(() -> late.getIcon(APP, info)));
        assertTrue(late.takeNotes().contains("on-demand PNGs 1"));
        PackageInfo changed = new PackageInfo();
        changed.packageName = APP.getPackageName();
        changed.applicationInfo = info;
        changed.lastUpdateTime = 100L;
        shadowOf(context.getPackageManager()).installPackage(changed);
        cache.beginLoad();
        assertNull(offMain(() -> cache.getIcon(APP, info)));
        assertNull(offMain(() -> cache.getCachedIcon(APP, info)));
    }

    private void saveIcons(int count) throws Exception {
        offMain(() -> {
            AppIconDiskCache written = new AppIconDiskCache(context);
            for (int i = 0; i < count; i++) {
                written.putTitleAndIcon(alias(i), info, "App" + i,
                        Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888), false);
            }
            written.preferWorkspaceIcons(List.of(alias(1), alias(count - 1)));
            written.saveNow();
            return null;
        });
    }

    @Test public void concurrentRequestsShareOneDecodeButOtherIconsDoNotWait() throws Exception {
        saveIcons(2);
        CountDownLatch decoding = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger calls = new AtomicInteger();
        AppIconDiskCache disk = new AppIconDiskCache(context, png -> {
            if (calls.incrementAndGet() == 1) {
                decoding.countDown();
                try {
                    assertTrue(release.await(10, TimeUnit.SECONDS));
                } catch (InterruptedException interrupted) {
                    throw new AssertionError(interrupted);
                }
            }
            return BitmapFactory.decodeByteArray(png, 0, png.length);
        });
        disk.setIconSize(10, 10);
        FutureTask<Bitmap> first = new FutureTask<>(() -> disk.getIcon(alias(0), info));
        FutureTask<Bitmap> same = new FutureTask<>(() -> disk.getIcon(alias(0), info));
        FutureTask<Bitmap> other = new FutureTask<>(() -> disk.getIcon(alias(1), info));
        new Thread(first).start();
        try {
            assertTrue(decoding.await(5, TimeUnit.SECONDS));
            new Thread(same).start();
            new Thread(other).start();
            assertNotNull(other.get(5, TimeUnit.SECONDS));
            assertFalse(same.isDone());
        } finally {
            release.countDown();
        }
        Bitmap result = first.get(5, TimeUnit.SECONDS);
        assertNotNull(result);
        org.junit.Assert.assertSame(result, same.get(5, TimeUnit.SECONDS));
        assertEquals(2, calls.get());
    }

    @Test public void demandDecodeCannotOverwriteAnEditOrPublishForAnotherGrid() throws Exception {
        saveIcons(2);
        offMain(() -> {
            Bitmap edit = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888);
            AppIconDiskCache[] holder = new AppIconDiskCache[1];
            AtomicInteger calls = new AtomicInteger();
            AppIconDiskCache disk = new AppIconDiskCache(context, png -> {
                assertFalse(Thread.holdsLock(holder[0]));
                if (calls.incrementAndGet() == 1) holder[0].putTitleAndIcon(alias(0), info, "New", edit, true);
                else holder[0].setIconSize(11, 11);
                return BitmapFactory.decodeByteArray(png, 0, png.length);
            });
            holder[0] = disk;
            disk.setIconSize(10, 10);
            AppIconDiskCache.CachedIcon changed = disk.getCachedIcon(alias(0), info);
            org.junit.Assert.assertSame(edit, changed.bitmap());
            assertEquals("New", changed.title());
            assertTrue(changed.legacy());
            assertNull(disk.getIcon(alias(1), info));
            return null;
        });
    }

    @Test public void savedOrderGivesHomePriorityThenFollowsTheSortedDrawer() throws Exception {
        offMain(() -> {
            // Exercise the first normal save. File.renameTo cannot replace an
            // existing cache on the Windows JVM running Robolectric.
            AppIconDiskCache disk = new AppIconDiskCache(context);
            for (int i = 0; i < 100; i++) {
                disk.putTitleAndIcon(alias(i), info, "App" + i,
                        Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888), false);
            }
            disk.preferWorkspaceIcons(List.of(alias(7), alias(8)));
            List<ComponentName> sorted = new ArrayList<>();
            for (int i = 99; i >= 0; i--) sorted.add(alias(i));
            disk.retainOnly(sorted);
            disk.saveNow();

            AppIconDiskCache next = new AppIconDiskCache(context);
            next.setIconSize(10, 10);
            assertEquals(4, next.warmIcons(4 * 400L));
            IconLookupTimes trace = new IconLookupTimes();
            for (int i : new int[]{8, 7, 99, 98}) {
                assertNotNull(next.getCachedIcon(alias(i), info, trace));
            }
            assertEquals(0, trace.decoded);
            assertNotNull(next.getCachedIcon(alias(97), info, trace));
            assertNotNull(next.getCachedIcon(alias(97), info, trace));
            assertEquals(1, trace.decoded);
            return null;
        });
    }

    @Test public void automaticUnlockUsesOneHelperBeforeSortWithinTheOriginalBudget() throws Exception {
        saveIcons(100);
        offMain(() -> {
            AtomicInteger decoded = new AtomicInteger();
            AppIconDiskCache disk = new AppIconDiskCache(context, png -> {
                decoded.incrementAndGet();
                return BitmapFactory.decodeByteArray(png, 0, png.length);
            });
            disk.setIconSize(10, 10);
            var sorted = new ArrayList<ResolveInfo>();
            for (int i = 0; i < 100; i++) sorted.add(activity(alias(i), info));
            int primary = disk.warmIcons(400L * 33, png -> {
                assertNull(disk.assistBeforeSort(false, 8));
                assertNull(disk.assistBeforeSort(true, 2));
                disk.readingWorkspace(true);
                assertNull(disk.assistBeforeSort(true, 8));
                disk.readingWorkspace(false);
                Runnable helper = disk.assistBeforeSort(true, 8);
                assertNotNull(helper);
                assertNull(disk.assistBeforeSort(true, 8));
                helper.run();
                assertEquals(32, decoded.get());
                assertNotNull(disk.getCachedIcon(alias(98), info, null));
                assertNull(disk.warmDrawerFromEnd(sorted, true, 8));
                return BitmapFactory.decodeByteArray(png, 0, png.length);
            });
            assertEquals(1, primary);
            assertNull(disk.assistBeforeSort(true, 8));
            return null;
        });
    }

    @Test public void drawerHelpNeedsTheFrameEnoughCoresAndALargeTailAndSharesTheBudget() throws Exception {
        saveIcons(100);
        offMain(() -> {
            AtomicInteger decoded = new AtomicInteger();
            AppIconDiskCache disk = new AppIconDiskCache(context, png -> {
                decoded.incrementAndGet();
                return BitmapFactory.decodeByteArray(png, 0, png.length);
            });
            disk.setIconSize(10, 10);
            var sorted = new ArrayList<ResolveInfo>();
            for (int i = 0; i < 90; i++) sorted.add(activity(alias(i), info));
            int limit = AppIconDiskCache.ASSIST_MIN_PNGS + 1;
            AtomicInteger primary = new AtomicInteger();
            int prepared = disk.warmIcons(400L * limit, png -> {
                assertFalse(Thread.holdsLock(disk));
                if (primary.incrementAndGet() == 1) {
                    assertNull(disk.warmDrawerFromEnd(sorted, false, 8));
                    assertNull(disk.warmDrawerFromEnd(sorted, true, 2));
                    assertNull(disk.warmDrawerFromEnd(sorted.subList(0, 8), true, 8));
                    disk.readingWorkspace(true);
                    assertNull(disk.warmDrawerFromEnd(sorted, true, 8));
                    disk.readingWorkspace(false);
                    Runnable helper = disk.warmDrawerFromEnd(sorted, true, 8);
                    assertNotNull(helper);
                    assertNull(disk.warmDrawerFromEnd(sorted, true, 8));
                    // This call is inside the first decode. Its reservation must survive.
                    helper.run();
                    assertEquals(limit - 1, decoded.get());
                }
                return BitmapFactory.decodeByteArray(png, 0, png.length);
            });
            assertEquals(1, prepared);
            assertEquals(limit, primary.get() + decoded.get());
            assertNull(disk.warmDrawerFromEnd(sorted, true, 8));
            return null;
        });
    }

    @Test public void drawerHelperAndDemandShareOnePngAndStopAtTheEndOfThePass() throws Exception {
        saveIcons(100);
        CountDownLatch decoding = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger calls = new AtomicInteger();
        AppIconDiskCache disk = new AppIconDiskCache(context, png -> {
            calls.incrementAndGet();
            decoding.countDown();
            try {
                assertTrue(release.await(5, TimeUnit.SECONDS));
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
            return BitmapFactory.decodeByteArray(png, 0, png.length);
        });
        disk.setIconSize(10, 10);
        var sorted = new ArrayList<ResolveInfo>();
        for (int i = 0; i < 80; i++) sorted.add(activity(alias(i), info));
        offMain(() -> {
            disk.warmIcons(400L * 100, png -> {
                Runnable assist = disk.warmDrawerFromEnd(sorted, true, 8);
                assertNotNull(assist);
                FutureTask<Void> helper = new FutureTask<>(assist, null);
                FutureTask<Bitmap> demand = new FutureTask<>(() -> disk.getIcon(alias(79), info));
                new Thread(helper).start();
                try {
                    assertTrue(decoding.await(5, TimeUnit.SECONDS));
                    new Thread(demand).start();
                    disk.stopPreloadingIcons();
                } catch (InterruptedException e) {
                    throw new AssertionError(e);
                } finally {
                    release.countDown();
                }
                try {
                    helper.get(5, TimeUnit.SECONDS);
                    assertNotNull(demand.get(5, TimeUnit.SECONDS));
                    assertEquals(1, calls.get());
                } catch (Exception e) {
                    throw new AssertionError(e);
                }
                return BitmapFactory.decodeByteArray(png, 0, png.length);
            });
            return null;
        });
    }

    @Test public void liveWorkspaceReadsTheFirstIconWhilePreloadDecodesTheLastDistinctOne() throws Exception {
        saveIcons(8); // The saved list starts with alias 7, before the live cursor arrives.
        AppIconDiskCache disk = new AppIconDiskCache(context);
        disk.setIconSize(10, 10);
        disk.readingWorkspace(true);
        CountDownLatch secondPng = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger calls = new AtomicInteger();
        FutureTask<Integer> preload = new FutureTask<>(() -> disk.warmIcons(800, png -> {
            if (calls.incrementAndGet() == 1) {
                // Row order is 0, 2, 3, 4, 0. The repeated app must not send
                // the worker back to the same entry as the forward loader.
                disk.preferWorkspaceIcons(List.of(alias(0), alias(4), alias(3), alias(2), alias(0)));
            } else {
                secondPng.countDown();
                try {
                    assertTrue(release.await(10, TimeUnit.SECONDS));
                } catch (InterruptedException interrupted) {
                    throw new AssertionError(interrupted);
                }
            }
            return BitmapFactory.decodeByteArray(png, 0, png.length);
        }));
        new Thread(preload).start();
        FutureTask<Bitmap> front = new FutureTask<>(() -> disk.getIcon(alias(0), info));
        try {
            assertTrue(secondPng.await(5, TimeUnit.SECONDS));
            new Thread(front).start();
            assertNotNull(front.get(5, TimeUnit.SECONDS));
        } finally {
            release.countDown();
        }
        assertEquals(2, (int) preload.get(5, TimeUnit.SECONDS));
        offMain(() -> {
            IconLookupTimes trace = new IconLookupTimes();
            assertNotNull(disk.getCachedIcon(alias(4), info, trace));
            assertEquals(0, trace.decoded);
            assertNotNull(disk.getCachedIcon(alias(3), info, trace));
            assertEquals(1, trace.decoded);
            return null;
        });
    }

    @Test public void latePreloadUsesTheLiveTailOnlyWhileTheModelIsReadingHome() throws Exception {
        saveIcons(8);
        offMain(() -> {
            for (boolean active : new boolean[]{true, false}) {
                AppIconDiskCache disk = new AppIconDiskCache(context);
                disk.setIconSize(10, 10);
                disk.readingWorkspace(true);
                disk.preferWorkspaceIcons(List.of(alias(4), alias(3), alias(2), alias(0)));
                if (!active) disk.readingWorkspace(false);
                assertEquals(1, disk.warmIcons(400));
                IconLookupTimes trace = new IconLookupTimes();
                assertNotNull(disk.getCachedIcon(alias(active ? 4 : 7), info, trace));
                assertEquals(0, trace.decoded);
            }
            return null;
        });
    }

    @Test public void onlyDrawerPngsYieldWhileTheWorkspaceIsBeingRead() throws Exception {
        saveIcons(100);
        offMain(() -> {
            AppIconDiskCache disk = new AppIconDiskCache(context);
            disk.setIconSize(10, 10);
            disk.readingWorkspace(true);
            disk.preferWorkspaceIcons(List.of(alias(1), alias(99)));
            int priority = Thread.currentThread().getPriority();
            AtomicInteger calls = new AtomicInteger();
            int count = disk.warmIcons(400L * 100, png -> {
                int next = calls.incrementAndGet();
                int expected = next == 26 || next == 28 ? priority - 1 : priority;
                assertEquals(expected, Thread.currentThread().getPriority());
                if (next == 26) disk.preferWorkspaceIcons(List.of(alias(93)));
                if (next == 28) disk.readingWorkspace(false);
                return BitmapFactory.decodeByteArray(png, 0, png.length);
            });
            assertEquals(100, count);
            assertEquals(priority, Thread.currentThread().getPriority());
            return null;
        });
    }

    @Test public void aSlowSortPublishesPartialKeysAndYieldsToTheDecoder() throws Exception {
        saveIcons(100);
        offMain(() -> {
            AppIconDiskCache disk = new AppIconDiskCache(context);
            disk.setIconSize(10, 10);
            assertEquals(1, disk.warmIcons(400L));
            AtomicInteger checks = new AtomicInteger();
            disk.warmLabelKeys(() -> {
                if (checks.incrementAndGet() == 5) {
                    org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20));
                }
                return true;
            });
            DrawerLabelKeys partial = disk.takeLabelKeys();
            assertNotNull(partial);
            assertTrue(partial.size() > 0 && partial.size() < 100);
            int before = partial.size();
            partial.key("A fresh label");
            assertEquals(before + 1, partial.size());
            assertEquals(99, disk.warmIcons(100 * 400L));
            return null;
        });
    }

    @Test public void aLongUnlockFinishesThePartialSortOncePngsAreReady() throws Exception {
        saveIcons(100);
        offMain(() -> {
            AppIconDiskCache disk = new AppIconDiskCache(context);
            disk.setIconSize(10, 10);
            AtomicInteger decoded = new AtomicInteger();
            int count = disk.warmIcons(400L * 100, png -> {
                if (decoded.incrementAndGet() == 26) {
                    DrawerLabelKeys partial = ReflectionHelpers.getField(disk, "mLabelKeys");
                    assertTrue(partial.size() > 0 && partial.size() < 100);
                }
                return BitmapFactory.decodeByteArray(png, 0, png.length);
            }, () -> {
                if (decoded.get() == 25) {
                    org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20));
                }
                return true;
            });
            assertEquals(100, count);
            assertEquals(100, disk.takeLabelKeys().size());
            return null;
        });
    }

    @Test public void keysAreAvailableBeforeThePngTailButHomeStillGoesFirst() throws Exception {
        saveIcons(100);
        offMain(() -> {
            for (boolean handover : new boolean[]{false, true}) {
                AppIconDiskCache disk = new AppIconDiskCache(context);
                disk.setIconSize(10, 10);
                AtomicInteger calls = new AtomicInteger();
                int count = disk.warmIcons(400L * 125, png -> {
                    int next = calls.incrementAndGet();
                    if (next == 25) assertNull(disk.takeLabelKeys());
                    if (next == 26) {
                        DrawerLabelKeys keys = disk.takeLabelKeys();
                        if (handover) assertNull(keys);
                        else assertEquals(100, keys.size());
                    }
                    return BitmapFactory.decodeByteArray(png, 0, png.length);
                }, () -> !handover || calls.get() < 25);
                assertEquals(100, count);
                assertNull(disk.takeLabelKeys());
            }
            return null;
        });
    }

    @Test public void earlyRenderingUsesSavedHomeOrderAndOnlyTheSparePngBudget() throws Exception {
        saveIcons(100);
        offMain(() -> {
            for (int spare : new int[]{0, 3, 25}) {
                AppIconDiskCache disk = new AppIconDiskCache(context);
                disk.setIconSize(10, 10);
                AtomicInteger calls = new AtomicInteger();
                int count = disk.warmIcons(400L * (100 + spare), png -> {
                    if (calls.incrementAndGet() == 26) {
                        Map<Bitmap, ?> prepared = ReflectionHelpers.getField(disk, "mPrepared");
                        assertEquals(spare, prepared.size());
                        if (spare > 0) assertTrue(prepared.containsKey(disk.getIcon(alias(99), info)));
                    }
                    return BitmapFactory.decodeByteArray(png, 0, png.length);
                }, () -> calls.get() <= 25);
                assertEquals(100, count);
            }
            return null;
        });
    }

    @Test public void extraGroupsYieldAtHandoverAndLeaveSpaceForEveryPng() throws Exception {
        saveIcons(100);
        offMain(() -> {
            for (int spare : new int[]{28, 50}) {
                AppIconDiskCache disk = new AppIconDiskCache(context);
                disk.setIconSize(10, 10);
                AtomicInteger decoded = new AtomicInteger();
                int count = disk.warmIcons(400L * (100 + spare), png -> {
                    int next = decoded.incrementAndGet();
                    if (next == 57 || next == 58 || next == 100) {
                        Map<Bitmap, ?> prepared = ReflectionHelpers.getField(disk, "mPrepared");
                        assertEquals(next == 57 ? 25 : Math.min(spare, 33), prepared.size());
                    }
                    return BitmapFactory.decodeByteArray(png, 0, png.length);
                }, () -> decoded.get() <= 57);
                assertEquals(100, count);
            }
            return null;
        });
    }

    @Test
    public void unlockWorkerPrioritizesTheWorkspaceThenTheSortedDrawerTail() throws Exception {
        offMain(() -> {
            AppIconDiskCache written = new AppIconDiskCache(context);
            ArrayList<Integer> remaining = new ArrayList<>();
            for (int w = 8; w <= 12; w++) {
                remaining.add(w);
                written.putTitleAndIcon(alias(w), info, "App",
                        Bitmap.createBitmap(w, 10, Bitmap.Config.ARGB_8888), false);
            }
            written.saveNow();
            AppIconDiskCache cache = new AppIconDiskCache(context);
            ArrayList<Integer> decoded = new ArrayList<>();
            int count = cache.warmIcons(4096, png -> {
                assertFalse(Thread.holdsLock(cache));
                Bitmap icon = BitmapFactory.decodeByteArray(png, 0, png.length);
                decoded.add(icon.getWidth());
                if (decoded.size() == 1) {
                    // The initial cache iteration order is unspecified.
                    remaining.remove(Integer.valueOf(icon.getWidth()));
                    cache.preferWorkspaceIcons(List.of(alias(remaining.get(1)), alias(remaining.get(0))));
                } else if (decoded.size() == 2) {
                    cache.warmDrawerFromEnd(List.of(activity(alias(remaining.get(1)), info),
                            activity(alias(remaining.get(2)), info), activity(alias(remaining.get(3)), info)));
                    // A late workspace result must not change the order again.
                    cache.preferWorkspaceIcons(List.of(alias(remaining.get(1))));
                } else {
                    cache.stopPreloadingIcons();
                }
                return icon;
            });
            assertEquals(3, count);
            assertEquals(remaining.get(0), decoded.get(1));
            assertEquals(remaining.get(3), decoded.get(2));
            assertEquals(0, cache.warmIcons(4096));
            return null;
        });
    }

    private static ComponentName alias(int id) {
        return new ComponentName(APP.getPackageName(), "p.app.Alias" + id);
    }

    @Test
    public void aNewIconWinsWhileTheWorkerDecodesTheOldPng() throws Exception {
        offMain(() -> {
            AppIconDiskCache written = new AppIconDiskCache(context);
            Bitmap original = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888);
            written.putTitleAndIcon(APP, info, "Before", original, false);
            written.saveNow();
            AppIconDiskCache cache = new AppIconDiskCache(context);
            cache.setIconSize(10, 10);
            Bitmap replacement = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888);
            assertEquals(0, cache.warmIcons(400, png -> {
                cache.putTitleAndIcon(APP, info, "After", replacement, false);
                return BitmapFactory.decodeByteArray(png, 0, png.length);
            }));
            org.junit.Assert.assertSame(replacement, cache.getIcon(APP, info));
            return null;
        });
    }

    @Test
    public void drawerQuerySuppliesMissingInstallTimesForEachMatchingActivity() throws Exception {
        PackageInfo installed = new PackageInfo();
        installed.packageName = info.packageName;
        installed.applicationInfo = info;
        installed.firstInstallTime = 27L;
        shadowOf(context.getPackageManager()).installPackage(installed);
        AppIconDiskCache cache = new AppIconDiskCache(context);
        ResolveInfo main = activity(APP, info);
        ComponentName alias = new ComponentName(APP.getPackageName(), "p.app.Alias");
        ComponentName moved = new ComponentName(APP.getPackageName(), "p.app.Moved");
        ApplicationInfo other = new ApplicationInfo(info);
        other.sourceDir = "/data/app/new/base.apk";
        offMain(() -> {
            Map<String, PackageInfo> installs = AppIconDiskCache.readInstalls(context.getPackageManager());
            cache.primeInstallStamps(List.of(main, activity(alias, info), activity(moved, other)), installs);
            return null;
        });
        assertEquals(27L, cache.getFirstInstallTime(APP, info));
        assertEquals(27L, cache.getFirstInstallTime(alias, info));
        assertEquals(-1L, cache.getFirstInstallTime(moved, other));
    }

    @Test
    public void drawerPicturesShareOnlyAnUnchangedInstallWithAMatchingPath() throws Exception {
        AppIconDiskCache cache = new AppIconDiskCache(context);
        String pkg = APP.getPackageName();
        IconSet.packageChanged(pkg);
        WorkspacePackages.DrawerInstalls before = offMain(() ->
                WorkspacePackages.DrawerInstalls.read(context.getPackageManager(), 1));
        ApplicationInfo moved = new ApplicationInfo(info);
        moved.sourceDir = "/data/app/replaced/base.apk";
        offMain(() -> {
            cache.primeInstallStamps(List.of(activity(APP, moved)), before.packages(), before.iconGeneration());
            return null;
        });
        // On main a miss never falls back to querying the system.
        assertNull(IconSet.stamp(context, pkg));
        offMain(() -> {
            cache.primeInstallStamps(List.of(activity(APP, info)), before.packages(), before.iconGeneration());
            return null;
        });
        assertNotNull(IconSet.stamp(context, pkg));
        IconSet.packageChanged(pkg);
        offMain(() -> {
            cache.primeInstallStamps(List.of(activity(APP, info)), before.packages(), before.iconGeneration());
            return null;
        });
        assertNull(IconSet.stamp(context, pkg));
    }

    @Test
    public void aPackageReplacedDuringBindingUsesTheNewPathAndInstallTime() throws Exception {
        AppIconDiskCache cache = new AppIconDiskCache(context);
        Map<String, PackageInfo> before = offMain(() -> AppIconDiskCache.readInstalls(context.getPackageManager()));
        ApplicationInfo moved = new ApplicationInfo(info);
        moved.sourceDir = "/data/app/replaced/base.apk";
        PackageInfo replacement = new PackageInfo();
        replacement.packageName = moved.packageName;
        replacement.applicationInfo = moved;
        replacement.firstInstallTime = 87L;
        replacement.lastUpdateTime = 99L;
        shadowOf(context.getPackageManager()).installPackage(replacement);
        cache.beginLoad();
        offMain(() -> {
            cache.primeInstallStamps(List.of(activity(APP, moved)), before);
            return null;
        });
        // No stamp from the old installation can be used, even while the old name is unchanged.
        assertEquals(-1L, cache.getFirstInstallTime(APP, moved));
        assertEquals(-1L, cache.getFirstInstallTime(APP, info));
        offMain(() -> {
            cache.primeInstallStamps(List.of(activity(APP, moved)),
                    AppIconDiskCache.readInstalls(context.getPackageManager()));
            return null;
        });
        assertEquals(87L, cache.getFirstInstallTime(APP, moved));
        assertEquals(-1L, cache.getFirstInstallTime(APP, info));
    }

    @Test
    public void unlockSortKeepsTheFreshLabelsAndRejectsKeysFromAnotherLocale() throws Exception {
        AppIconDiskCache cache = new AppIconDiskCache(context);
        offMain(() -> {
            Bitmap icon = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888);
            cache.putTitleAndIcon(APP, info, "  Bravo ", icon, true);
            cache.putTitleAndIcon(alias(1), info, "Zulu", icon, true);
            cache.warmLabelKeys(() -> false);
            assertNull(cache.takeLabelKeys());
            cache.warmLabelKeys(() -> true);
            return null;
        });
        cache.beginLoad();
        DrawerLabelKeys keys = cache.takeLabelKeys();
        assertNotNull(keys);
        assertNull(cache.takeLabelKeys());
        int before = keys.size();
        var labels = new java.util.HashMap<Object, CharSequence>();
        labels.put(APP, "Bravo");
        labels.put(alias(1), "Alpha");
        var compare = new LauncherModel.ShortcutNameComparator(context.getPackageManager(), labels, keys);
        assertTrue(compare.compare(activity(APP, info), activity(alias(1), info)) > 0);
        assertEquals(before + 1, keys.size());

        cache.warmLabelKeys(() -> true);
        java.util.Locale original = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(original.equals(java.util.Locale.JAPAN)
                    ? java.util.Locale.FRANCE : java.util.Locale.JAPAN);
            assertNull(cache.takeLabelKeys());
        } finally {
            java.util.Locale.setDefault(original);
        }
        cache.stopPreloadingIcons();
        cache.warmLabelKeys(() -> true);
        assertNull(cache.takeLabelKeys());
    }

    @Test
    public void fullReloadIndexKeepsAliasesAndOnlyMarksAcceptedComponents() {
        var saved = AllAppsList.data;
        AllAppsList.data = new ArrayList<>();
        try {
            AllAppsList list = new AllAppsList(null, new AppFilter() {
                @Override public String getAppTitle(ComponentName name) { return ""; }
                @Override public void register() {}
                @Override public void unregister() {}
                @Override public boolean shouldShowApp(ComponentName name) {
                    return !name.equals(alias(2));
                }
            });
            var inserted = new java.util.HashSet<ComponentName>();
            for (ComponentName name : List.of(APP, APP, alias(1), alias(2),
                    new ComponentName("com.android.launcher66", "Home"))) {
                AppInfo item = new AppInfo();
                item.componentName = name;
                list.add(item, inserted);
            }
            assertEquals(2, list.size());
            assertEquals(2, list.added.size());
            assertEquals(APP, list.get(0).componentName);
            assertEquals(alias(1), list.get(1).componentName);
            assertEquals(java.util.Set.of(APP, alias(1)), inserted);
            list.add(list.get(0));
            assertEquals(2, list.size());
        } finally {
            AllAppsList.data = saved;
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void spareBudgetRendersTheSamePixelsOnceAndYieldsToHome() throws Exception {
        int width = Utilities.sIconTextureWidth, height = Utilities.sIconTextureHeight;
        int previous = Utilities.minifyIconSize();
        try {
            Utilities.setIconSize(48);
            ReflectionHelpers.setStaticField(Utilities.class, "sIconSize", 26);
            IconCache icons = new IconCache(context);
            AppIconDiskCache disk = new AppIconDiskCache(context);
            ReflectionHelpers.setField(icons, "mDiskCache", disk);
            ReflectionHelpers.setField(icons, "mDiskIconSizeKnown", true);
            disk.setIconSize(48, 48);
            Bitmap source = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
            source.eraseColor(0x80112233);
            source.setPixel(11, 19, 0xffaa3377);
            int budget = source.getAllocationByteCount() * 2;
            offMain(() -> {
                disk.putTitleAndIcon(APP, info, "App", source, true);
                assertEquals(0, disk.prepareIcons(budget - 1, () -> true));
                assertEquals(0, disk.prepareIcons(budget, () -> false));
                assertEquals(1, disk.prepareIcons(budget, () -> true));
                assertEquals(0, disk.warmDrawerChecksums(() -> false));
                assertEquals(1, disk.warmDrawerChecksums(() -> true));
                return null;
            });
            IconCache.DrawerPass pass = new IconCache.DrawerPass();
            AppInfo app = new AppInfo();
            app.componentName = APP;
            ResolveInfo resolved = activity(APP, info);
            var labels = new java.util.HashMap<Object, CharSequence>();
            labels.put(APP, "App");
            offMain(() -> {
                icons.getTitleAndIcon(app, resolved, labels, pass);
                assertEquals(1, pass.prepared);
                Bitmap warm = app.iconBitmap;
                var checksums = (java.util.Map<?, ?>) ReflectionHelpers.getStaticField(IconSet.class, "checksums");
                synchronized (checksums) {
                    assertTrue(checksums.containsKey(warm));
                }
                icons.getTitleAndIcon(app, resolved, labels, pass);
                assertEquals(1, pass.prepared);
                assertTrue(warm != app.iconBitmap);
                assertTrue(warm.sameAs(app.iconBitmap));
                assertEquals(warm.getDensity(), app.iconBitmap.getDensity());
                Bitmap ordinary = Utilities.createIconBitmap_minify(
                        new android.graphics.drawable.BitmapDrawable(context.getResources(), source), pass.offsets);
                assertTrue(ordinary.sameAs(app.iconBitmap));
                assertEquals(ordinary.getDensity(), app.iconBitmap.getDensity());
                if (pass.lookupTimes != null && source.getDensity() != 0) {
                    assertEquals(1, pass.lookupTimes.localDraws);
                }
                assertEquals(1, disk.prepareIcons(budget, () -> true));
                int before = source.getGenerationId();
                source.eraseColor(0xff112233);
                assertTrue(before != source.getGenerationId());
                assertNull(disk.takePrepared(APP, info, source, pass.offsets));
                assertEquals(1, disk.prepareIcons(budget, () -> true));
                assertNull(disk.takePrepared(APP, info, source, new Utilities.IconOffsets(1, 2, 4)));
                assertEquals(1, disk.prepareIcons(budget, () -> true));
                ReflectionHelpers.setStaticField(Utilities.class, "sIconSize", 24);
                assertNull(disk.takePrepared(APP, info, source, pass.offsets));
                Bitmap resized = pass.render(context.getResources(), source);
                assertTrue(resized.sameAs(Utilities.createIconBitmap_minify(
                        new android.graphics.drawable.BitmapDrawable(context.getResources(), source), pass.offsets)));
                ReflectionHelpers.setStaticField(Utilities.class, "sIconSize", 26);
                assertEquals(1, disk.prepareIcons(budget, () -> true));
                disk.stopPreloadingIcons();
                assertNull(disk.takePrepared(APP, info, source, pass.offsets));
                assertEquals(0, disk.prepareIcons(budget, () -> true));
                return null;
            });
        } finally {
            ReflectionHelpers.setStaticField(Utilities.class, "sIconSize", previous);
            ReflectionHelpers.setStaticField(Utilities.class, "sIconWidth", width);
            ReflectionHelpers.setStaticField(Utilities.class, "sIconHeight", height);
            Utilities.sIconTextureWidth = width;
            Utilities.sIconTextureHeight = height;
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void shortUnlockOnlyPreparesTheUnclaimedTailWithinTheRemainingBudget() throws Exception {
        int width = Utilities.sIconTextureWidth, height = Utilities.sIconTextureHeight;
        int previous = Utilities.minifyIconSize();
        try {
            Utilities.setIconSize(48);
            ReflectionHelpers.setStaticField(Utilities.class, "sIconSize", 26);
            offMain(() -> {
                var list = new ArrayList<ResolveInfo>();
                var disk = new AppIconDiskCache(context);
                disk.setIconSize(48, 48);
                for (int i = 0; i < 100; i++) {
                    Bitmap icon = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
                    icon.setDensity(160);
                    disk.putTitleAndIcon(alias(i), info, "Icon " + i, icon, false);
                    list.add(activity(alias(i), info));
                }
                disk.warmIcons(102L * 48 * 48 * 4);
                assertNull(disk.drawerTail(list, false, 8));
                assertNull(disk.drawerTail(list, true, 2));
                disk.readingWorkspace(true);
                assertNull(disk.drawerTail(list, true, 8));
                disk.readingWorkspace(false);
                var job = disk.drawerTail(list, true, 8);
                assertNotNull(job);
                assertNull(disk.drawerTail(list, true, 8));
                job.advance(60);
                job.run();
                Map<Bitmap, ?> prepared = ReflectionHelpers.getField(disk, "mPrepared");
                assertEquals(2, prepared.size());
                assertTrue(prepared.containsKey(disk.getIcon(alias(99), info)));
                assertFalse(prepared.containsKey(disk.getIcon(alias(0), info)));
                disk.stopPreloadingIcons();
                job.run();
                assertTrue(prepared.isEmpty());
                return null;
            });
        } finally {
            ReflectionHelpers.setStaticField(Utilities.class, "sIconSize", previous);
            ReflectionHelpers.setStaticField(Utilities.class, "sIconWidth", width);
            ReflectionHelpers.setStaticField(Utilities.class, "sIconHeight", height);
            Utilities.sIconTextureWidth = width;
            Utilities.sIconTextureHeight = height;
        }
    }

    @Test
    public void drawerTakesTheRenderedShortcutOnceOnlyForTheCurrentInstallAndSize() throws Exception {
        IconCache icons = new IconCache(context);
        AppIconDiskCache disk = new AppIconDiskCache(context);
        ReflectionHelpers.setField(icons, "mDiskCache", disk);
        ReflectionHelpers.setField(icons, "mDiskIconSizeKnown", true);
        int width = Utilities.sIconTextureWidth, height = Utilities.sIconTextureHeight;
        int previous = Utilities.minifyIconSize();
        try {
            Utilities.setIconSize(48);
            ReflectionHelpers.setStaticField(Utilities.class, "sIconSize", 24);
            disk.setIconSize(48, 48);
            Bitmap source = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
            ResolveInfo resolved = activity(APP, info);
            var labels = new java.util.HashMap<Object, CharSequence>();
            labels.put(APP, "App");
            LoadTimes times = new LoadTimes(android.os.SystemClock::uptimeMillis);
            WorkspaceIcons shortcuts = new WorkspaceIcons(times, 4);
            Bitmap rendered = offMain(() -> {
                disk.putTitleAndIcon(APP, info, "App", source, true);
                shortcuts.begin(times.now());
                return icons.getIcon(APP, resolved, labels, null, shortcuts);
            });
            assertTrue(source != rendered);
            assertTrue(times.summary().contains("shortcutRender"));
            assertTrue(times.summary().contains("shortcutLookup"));
            Bitmap duplicate = offMain(() -> icons.getIcon(APP, resolved, labels, null, shortcuts));
            // Home renders each occurrence independently. Only the drawer consumes
            // the one-use picture from the latest validated row.
            assertNotSame(rendered, duplicate);
            assertEquals(0, shortcuts.prepared);
            assertSame(duplicate, shortcuts.take(APP, info, source, 0, disk));
            assertNull(shortcuts.take(APP, info, source, 0, disk));
            // The Resources instance itself can survive a configuration change.
            var configuration = LauncherApplication.sApp.getResources().getConfiguration();
            int widthDp = configuration.screenWidthDp;
            try {
                configuration.screenWidthDp++;
                assertNull(shortcuts.currentOffsets());
                assertNotSame(rendered, offMain(() -> icons.getIcon(APP, resolved, labels, null, shortcuts)));
                assertNull(shortcuts.take(APP, info, source, 0, disk));
            } finally {
                configuration.screenWidthDp = widthDp;
            }
            assertNotNull(shortcuts.currentOffsets());
            int mcc = configuration.mcc, mnc = configuration.mnc;
            try {
                configuration.mcc = mcc == 260 ? 262 : 260;
                configuration.mnc = 3;
                assertNotNull(shortcuts.currentOffsets());
                configuration.mnc = 0;
                configuration.screenWidthDp++;
                assertNull(shortcuts.currentOffsets());
                configuration.screenWidthDp = widthDp;
                assertNotNull(shortcuts.currentOffsets());
            } finally {
                configuration.mcc = mcc;
                configuration.mnc = mnc;
                configuration.screenWidthDp = widthDp;
            }
            assertNotNull(shortcuts.currentOffsets());
            for (Bitmap changedBitmap : new Bitmap[]{source, rendered}) {
                shortcuts.remember(APP, source, rendered, 0);
                int density = changedBitmap.getDensity();
                changedBitmap.setDensity(density + 1);
                assertNull(shortcuts.take(APP, info, source, 0, disk));
                changedBitmap.setDensity(density);
            }
            shortcuts.remember(APP, source, rendered, 0);
            IconCache.DrawerPass pass = new IconCache.DrawerPass();
            assertTrue(shortcuts.matches(4, pass.offsets));
            assertFalse(shortcuts.matches(5, pass.offsets));
            assertFalse(shortcuts.matches(4, new Utilities.IconOffsets(9, 3, 5)));
            pass.shortcuts = shortcuts;
            AppInfo app = new AppInfo();
            app.componentName = APP;
            icons.getTitleAndIcon(app, resolved, labels, pass);
            assertTrue(rendered == app.iconBitmap);
            assertEquals(1, pass.reused);
            icons.getTitleAndIcon(app, resolved, labels, pass);
            assertTrue(rendered != app.iconBitmap);
            assertEquals(1, pass.reused);

            shortcuts.remember(APP, source, rendered, 42);
            assertNull(shortcuts.take(APP, info, source, 0, disk));
            shortcuts.remember(APP, source, rendered, 0);
            assertNull(shortcuts.take(APP, info, source, 42, disk));
            shortcuts.remember(APP, source, rendered, 0);
            Utilities.setIconSize(64);
            assertNull(shortcuts.take(APP, info, source, 0, disk));
            Utilities.setIconSize(48);
            shortcuts.remember(APP, source, rendered, 0);
            PackageInfo changed = new PackageInfo();
            changed.applicationInfo = info;
            changed.packageName = info.packageName;
            changed.lastUpdateTime = 99L;
            disk.beginLoad();
            disk.noteInstall(info, changed);
            assertNull(shortcuts.take(APP, info, source, 0, disk));
        } finally {
            ReflectionHelpers.setStaticField(Utilities.class, "sIconSize", previous);
            ReflectionHelpers.setStaticField(Utilities.class, "sIconWidth", width);
            ReflectionHelpers.setStaticField(Utilities.class, "sIconHeight", height);
            Utilities.sIconTextureWidth = width;
            Utilities.sIconTextureHeight = height;
        }
    }

    private static ResolveInfo activity(ComponentName name, ApplicationInfo app) {
        ResolveInfo result = new ResolveInfo();
        result.activityInfo = new ActivityInfo();
        result.activityInfo.name = name.getClassName();
        result.activityInfo.packageName = name.getPackageName();
        result.activityInfo.applicationInfo = app;
        return result;
    }

    @Test
    public void drawerStampsAreReadyForMatchingPackagesAndSkipDifferentPaths() throws Exception {
        AppIconDiskCache cache = new AppIconDiskCache(context);
        offMain(() -> {
            cache.putFirstInstallTime(APP, info, 42L);
            return null;
        });
        ResolveInfo result = new ResolveInfo();
        result.activityInfo = new ActivityInfo();
        result.activityInfo.applicationInfo = new ApplicationInfo(info);
        cache.beginLoad();
        offMain(() -> {
            cache.primeInstallStamps(List.of(result), AppIconDiskCache.readInstalls(context.getPackageManager()));
            return null;
        });
        // The main thread can only read a stamp already supplied by the worker.
        assertEquals(42L, cache.getFirstInstallTime(APP, info));
        result.activityInfo.applicationInfo.sourceDir = "/data/app/new/base.apk";
        assertEquals(-1L, (long) offMain(() -> cache.getFirstInstallTime(APP, result.activityInfo.applicationInfo)));
        cache.beginLoad();
        offMain(() -> {
            cache.primeInstallStamps(List.of(result), AppIconDiskCache.readInstalls(context.getPackageManager()));
            return null;
        });
        assertEquals(-1L, cache.getFirstInstallTime(APP, info));
        assertEquals(42L, (long) offMain(() -> cache.getFirstInstallTime(APP, info)));
    }

    @Test
    public void anEntryWithoutAnIconIsNoIconNotAnotherSize() throws Exception {
        AppIconDiskCache cache = new AppIconDiskCache(context);
        String notes = offMain(() -> {
            cache.putFirstInstallTime(APP, info, 42L);
            cache.setIconSize(10, 10);
            assertNull(cache.getIcon(APP, info));
            return cache.takeNotes();
        });
        assertTrue(notes, notes.contains("no icon 1 (p.app/.Main)"));
        assertFalse(notes, notes.contains("other size"));
    }

    @Test
    public void aClearBeforeTheFileIsReadDropsWhatItHoldsOnceRead() throws Exception {
        AppIconDiskCache written = new AppIconDiskCache(context);
        offMain(() -> {
            written.putFirstInstallTime(APP, info, 42L);
            written.saveNow();
            return null;
        });
        AppIconDiskCache kept = new AppIconDiskCache(context);
        assertEquals(42L, (long) offMain(() -> kept.getFirstInstallTime(APP, info)));

        AppIconDiskCache cleared = new AppIconDiskCache(context);
        // On the main thread, as Launcher.checkForLocaleChange() calls it: nothing is read here
        cleared.clear();
        assertFalse("the file is not read on the main thread",
                (boolean) ReflectionHelpers.getField(cleared, "mLoaded"));
        assertEquals(-1L, (long) offMain(() -> cleared.getFirstInstallTime(APP, info)));
    }
}
