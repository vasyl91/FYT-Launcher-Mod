package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;

import java.util.List;
import java.util.Map;
import java.util.concurrent.FutureTask;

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
        cache.setIconSize(10, 10);
        Bitmap decoded = offMain(() -> cache.getIcon(APP, info));
        assertNotNull(decoded);
        assertEquals(240, decoded.getDensity());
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
