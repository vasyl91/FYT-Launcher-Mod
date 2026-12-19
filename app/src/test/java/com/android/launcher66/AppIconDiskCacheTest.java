package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.util.ReflectionHelpers;

/**
 * The icons' disk cache (AppIconDiskCache): a clear() before its file is read reads nothing and drops what the file
 * holds once it is read; an entry kept for an install time only says "no icon", not "other size".
 *
 * <p>The cache asks the package manager about another app only off the main thread, so the steps that need it run on a
 * worker thread.
 */
@RunWith(RobolectricTestRunner.class)
public class AppIconDiskCacheTest {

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
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();
        Thread worker = new Thread(() -> {
            try {
                result.set(step.call());
            } catch (Exception e) {
                failure.set(e);
            }
        });
        worker.start();
        worker.join();
        if (failure.get() != null) {
            throw failure.get();
        }
        return result.get();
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
