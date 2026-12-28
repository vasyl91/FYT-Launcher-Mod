package com.syu.util;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static org.robolectric.util.ReflectionHelpers.getStaticField;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Looper;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.android.launcher66.HomePrefs;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.settings.Keys;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class WindowHostSplashTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @org.junit.Before @org.junit.After public void resetProcessPreferences() {
        // Each Robolectric method gets a new Application in the same class loader.
        org.robolectric.util.ReflectionHelpers.setStaticField(WindowHostSplash.class, "sPrefs", null);
    }

    @Test public void inFlightReadIsSharedAndOnlyFillsTheSurvivingCover() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        HomePrefs.of(app).edit().putBoolean(Keys.USER_LAYOUT, true)
                .putString(Keys.COVER_SPLASH_MODE, Keys.COVER_SPLASH_BLACK).apply();
        String pkg = "test.pane.a", replacement = "test.pane.b";
        shadowOf(app.getPackageManager()).setApplicationIcon(pkg, new ColorDrawable(Color.RED));
        shadowOf(app.getPackageManager()).setApplicationIcon(replacement, new ColorDrawable(Color.BLUE));
        ExecutorService worker = getStaticField(WindowHostSplash.class, "PREWARM_EXEC");
        CountDownLatch release = new CountDownLatch(1);
        worker.submit(() -> release.await(10, TimeUnit.SECONDS));
        FrameLayout host = new FrameLayout(app);
        FrameLayout other = new FrameLayout(app);
        FrameLayout removed = new FrameLayout(app);
        ImageView live, stale, gone, swapped;
        try {
            WindowHostSplash.prewarm(app, List.of(pkg));
            Map<?, ?> reads = getStaticField(WindowHostSplash.class, "reads");
            Object job = reads.get(pkg);
            assertNotNull(job);
            FrameLayout a = (FrameLayout) WindowHostSplash.attachLaunch(host, pkg);
            FrameLayout b = (FrameLayout) WindowHostSplash.attachLaunch(other, pkg);
            FrameLayout c = (FrameLayout) WindowHostSplash.attachLaunch(removed, pkg);
            WindowHostSplash.prewarm(app, List.of(pkg));
            assertSame(job, reads.get(pkg));
            live = (ImageView) a.getChildAt(0);
            stale = (ImageView) b.getChildAt(0);
            gone = (ImageView) c.getChildAt(0);
            assertNull(live.getDrawable());
            assertSame(b, WindowHostSplash.attachLaunch(other, replacement));
            swapped = (ImageView) b.getChildAt(0);
            removed.removeAllViews();
            assertNotSame(stale, swapped);
        } finally {
            release.countDown();
        }
        worker.submit(() -> {}).get(10, TimeUnit.SECONDS);
        shadowOf(Looper.getMainLooper()).idle();
        assertNull(stale.getDrawable());
        assertNull(gone.getDrawable());
        assertEquals(Color.RED, ((ColorDrawable) live.getDrawable()).getColor());
        assertEquals(Color.BLUE, ((ColorDrawable) swapped.getDrawable()).getColor());
        assertEquals(Color.BLACK, ((ColorDrawable) other.getChildAt(0).getBackground()).getColor());
        FrameLayout cached = (FrameLayout) WindowHostSplash.attachLaunch(removed, pkg);
        ImageView hit = (ImageView) cached.getChildAt(0);
        assertNotNull(hit.getDrawable());
        assertNotSame(live.getDrawable(), hit.getDrawable());
    }

    @Test public void transparentCoverDoesNotStartAnIconLookup() {
        Context app = RuntimeEnvironment.getApplication();
        HomePrefs.of(app).edit().putBoolean(Keys.USER_LAYOUT, true)
                .putString(Keys.COVER_SPLASH_MODE, Keys.COVER_SPLASH_TRANSPARENT).apply();
        FrameLayout cover = (FrameLayout) WindowHostSplash.attachLaunch(new FrameLayout(app), "test.pane.c");
        assertEquals(0, cover.getChildCount());
        assertEquals(Color.TRANSPARENT, ((ColorDrawable) cover.getBackground()).getColor());
    }
}
