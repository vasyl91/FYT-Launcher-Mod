package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static org.robolectric.util.ReflectionHelpers.*;

import android.content.SharedPreferences;
import android.os.Looper;
import android.view.View;

import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleRegistry;

import com.android.launcher66.settings.CanbusService;
import com.android.launcher66.settings.Helpers;
import com.android.launcher66.settings.Keys;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Duration;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class DrawerStatsTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    public static class Home extends Launcher {
        final LifecycleRegistry state = new LifecycleRegistry(this);

        @Override public Lifecycle getLifecycle() {
            return state == null ? super.getLifecycle() : state;
        }
    }

    @Test public void phoneServiceHasStatsWithoutCarSensorsAndReleasesItsReceiver() {
        var chipset = DeviceIdentity.chipset();
        setStaticField(DeviceIdentity.class, "sChipset", FytPlatform.Chipset.NOT_FYT);
        var controller = Robolectric.buildService(CanbusService.class);
        CanbusService service = controller.get();
        try {
            controller.create();
            assertTrue(CanbusService.isRunning());
            assertNotNull(getField(service, "stopStatsReceiver"));
            assertNull(getField(service, "sensorManager"));
            assertNull(getField(service, "locationUpdates"));
            assertNull(getField(service, "statsCallback"));
            android.os.Handler handler = getField(service, "uiHandler");
            assertFalse(handler.hasCallbacks(getField(service, "fuelTick")));
        } finally {
            controller.destroy();
            setStaticField(DeviceIdentity.class, "sChipset", chipset);
        }
        assertFalse(CanbusService.isRunning());
        assertNull(getField(service, "stopStatsReceiver"));
    }

    @Test public void oldLauncherCannotRemoveNewStatsAndFallbackReleasesOriginalObserver() {
        Home first = Robolectric.buildActivity(Home.class).get();
        Home next = Robolectric.buildActivity(Home.class).get();
        CanbusService service = Robolectric.buildService(CanbusService.class).get();
        View stats = new View(next);
        android.view.ViewTreeObserver observer = next.getWindow().getDecorView().getViewTreeObserver();
        android.view.ViewTreeObserver.OnScrollChangedListener listener = () -> fail("stale workspace");
        observer.addOnScrollChangedListener(listener);
        setField(service, "absoluteStats", stats);
        setField(service, "statsOwner", new java.lang.ref.WeakReference<>(next));
        setField(service, "workspaceObserver", observer);
        setField(service, "workspaceScrollListener", listener);
        setStaticField(CanbusService.class, "sInstance", service);
        try {
            CanbusService.onLauncherDestroyed(first);
            assertSame(stats, getField(service, "absoluteStats"));
            CanbusService.onLauncherDestroyed(next);
            assertNull(getField(service, "absoluteStats"));
            assertNull(getField(service, "workspaceObserver"));
            assertNull(getField(service, "workspaceScrollListener"));
            callInstanceMethod(observer, "dispatchOnScrollChanged");
        } finally {
            setStaticField(CanbusService.class, "sInstance", null);
        }
    }

    @Test public void statsLeaveBeforeHandoffAndReturnEvenIfPanesStartedDuringTheSlide() {
        // Exercise the real window without starting the vehicle, location and pane services.
        Home home = Robolectric.buildActivity(Home.class).get();
        Launcher.mLauncher = home;
        home.mAppsCustomizeTabHost = new AppsCustomizeTabHost(home, null);
        View decor = home.getWindow().getDecorView();
        home.getWindowManager().addView(decor, home.getWindow().getAttributes());
        home.state.setCurrentState(Lifecycle.State.RESUMED);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(32));
        assertTrue(BarWindows.parentReady(home));
        CanbusService service = Robolectric.buildService(CanbusService.class).get();
        SharedPreferences prefs = HomePrefs.of(home);
        home.mPrefs = prefs;
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.USER_STATS, true)
                .putBoolean("main_screen_stats", true).apply();
        setField(service, "prefs", prefs);
        setField(service, "helpers", new Helpers());
        setStaticField(CanbusService.class, "sInstance", service);
        try {
            home.mAppsCustomizeTabHost.setVisibility(View.GONE);
            CanbusService.onDrawerClosed();
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(32));
            View first = getField(service, "absoluteStats");
            assertNotNull(first);
            assertTrue(first.isAttachedToWindow());
            DrawerPipGate.opening();
            CanbusService.hideStatsForDrawer(true);
            assertSame(first, getField(service, "absoluteStats"));
            home.mAppsCustomizeTabHost.setVisibility(View.VISIBLE);
            CanbusService.hideStatsForDrawer(false);
            assertFalse(first.isAttachedToWindow());
            assertNull(getField(service, "absoluteStats"));

            DrawerPipGate.closedSince(DrawerPipGate.generation());
            callInstanceMethod(service, "addStatsViewMainScreen");
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(240));
            assertNull(getField(service, "absoluteStats"));
            home.mAppsCustomizeTabHost.setVisibility(View.GONE);
            CanbusService.onDrawerClosed();
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(32));
            View second = getField(service, "absoluteStats");
            assertNotNull(second);
            assertTrue(second.isAttachedToWindow());
            CanbusService.onDrawerClosed();
            assertSame(second, getField(service, "absoluteStats"));
            DrawerPipGate.opening();
            CanbusService.hideStatsForDrawer(false);
            CanbusService.onDrawerClosed();
            assertNull(getField(service, "absoluteStats"));
            DrawerPipGate.closedSince(DrawerPipGate.generation());
            home.state.setCurrentState(Lifecycle.State.STARTED);
            CanbusService.onDrawerClosed();
            assertNull(getField(service, "absoluteStats"));
            home.state.setCurrentState(Lifecycle.State.RESUMED);
            prefs.edit().putBoolean("main_screen_stats", false).apply();
            CanbusService.onDrawerClosed();
            assertNull(getField(service, "absoluteStats"));
        } finally {
            service.removeView();
            setStaticField(CanbusService.class, "sInstance", null);
            DrawerPipGate.reset();
            Launcher.mLauncher = null;
            home.getWindowManager().removeViewImmediate(decor);
        }
    }
}
