package com.syu.util;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;

import com.android.launcher66.Launcher;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.TestLauncherApplication;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowChoreographer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class,
        shadows = {LauncherStrictMode.Screens.class, PaneLaunchSequenceTest.Host.class})
public class PaneLaunchSequenceTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Implements(value = WindowHostVdClient.class, isInAndroidSdk = false)
    public static class Host {
        static boolean ready;
        static WindowHostVdClient.Listener listener;
        @Implementation protected static boolean startupHostReady() { return ready; }
        @Implementation protected static void addListener(WindowHostVdClient.Listener target) { listener = target; }
        @Implementation protected static void removeListener(WindowHostVdClient.Listener target) {
            if (listener == target) listener = null;
        }
    }

    public static class BootHome extends Launcher {
        int checks;
        @Override public boolean coldPanesReady() {
            checks++;
            return false; // The host disappeared or Home is no longer visible.
        }
    }

    @Test public void earlyHostWaitsForBootThenRechecksHomeOnceEvenForTwoRequests() {
        BootHome home = Robolectric.buildActivity(BootHome.class).get();
        Launcher.mLauncher = home;
        String old = android.SystemProperties.get("sys.boot_completed", "");
        var main = shadowOf(Looper.getMainLooper());
        try {
            android.SystemProperties.set("sys.boot_completed", "0");
            for (int i = 0; i < 2; i++) {
                boolean waiting = org.robolectric.util.ReflectionHelpers.callStaticMethod(
                        WindowUtil.class, "waitForBootBeforeOpening");
                assertTrue(waiting);
            }
            main.idleFor(Duration.ofMillis(350));
            assertEquals(0, home.checks);
            android.SystemProperties.set("sys.boot_completed", "1");
            main.idleFor(Duration.ofMillis(100));
            assertEquals(1, home.checks);
            boolean waiting = org.robolectric.util.ReflectionHelpers.callStaticMethod(
                    WindowUtil.class, "waitForBootBeforeOpening");
            assertFalse(waiting);
            main.idleFor(Duration.ofSeconds(1));
            assertEquals(1, home.checks);
        } finally {
            android.SystemProperties.set("sys.boot_completed", old);
            WindowUtil.onLauncherReplaced();
            Launcher.mLauncher = null;
        }
    }

    @Test public void visiblePageWinsOverAudioPriorityAndIsRecheckedForEachPane() {
        var dual = new WindowUtil.PaneLaunch("dual", () -> {}, false, 0);
        var third = new WindowUtil.PaneLaunch("third", () -> {}, true, 1);
        var fourth = new WindowUtil.PaneLaunch("fourth", () -> {}, false, 2);
        var panes = new ArrayList<>(List.of(third, fourth, dual));
        assertSame(dual, panes.remove(WindowUtil.nextPaneIndex(panes, 0)));
        assertSame(fourth, panes.remove(WindowUtil.nextPaneIndex(panes, 2)));
        assertEquals(List.of(third), panes);
    }

    @Test public void firstImagePriorityOnlyDelaysHiddenPanesWithinTheOriginalBudget() {
        var third = new WindowUtil.PaneLaunch("third", () -> {}, true, 1);
        var another = new WindowUtil.PaneLaunch("second", () -> {}, false, 0);
        assertTrue(WindowUtil.prioritizeVisible(true, 0, 0, List.of(third), 500));
        assertFalse(WindowUtil.prioritizeVisible(false, 0, 0, List.of(third), 500));
        assertFalse(WindowUtil.prioritizeVisible(true, 0, 1, List.of(third), 500));
        assertFalse(WindowUtil.prioritizeVisible(true, 0, 0, List.of(third, another), 500));
        assertFalse(WindowUtil.prioritizeVisible(true, 0, 0, List.of(third), 2000));
    }

    @Test public void timeWithoutDisplayProviderDoesNotSpendTheNextPanelBudget() {
        // Otherwise idle() dispatches successive vsyncs and advances the test clock
        // until the entire smooth-frame window has elapsed.
        ShadowChoreographer.setPaused(true);
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16));
        Launcher.mLauncher = Robolectric.buildActivity(Launcher.class).get();
        var started = new ArrayList<String>();
        var main = shadowOf(Looper.getMainLooper());
        Host.ready = true;
        try {
            var panes = new ArrayList<WindowUtil.PaneLaunch>();
            for (String label : List.of("first", "second", "third", "fourth")) {
                panes.add(new WindowUtil.PaneLaunch(label, () -> {
                    started.add(label);
                    Host.ready = false;
                }, false, 0));
            }
            WindowUtil.runOrdered(panes, true);
            assertEquals(List.of("first"), started);
            assertNotNull(Host.listener);
            Host.listener.onHostChanged(false);
            main.idleFor(Duration.ofSeconds(5));
            assertEquals(List.of("first"), started);
            Host.ready = true;
            Host.listener.onHostChanged(true);
            main.idleFor(Duration.ofMillis(149));
            assertEquals(List.of("first"), started);
            main.idleFor(Duration.ofMillis(2300));
            assertEquals(List.of("first", "second"), started);
            WindowUtil.onLauncherReplaced();
            assertNull(Host.listener);
            main.idleFor(Duration.ofSeconds(3));
            assertEquals(2, started.size());
        } finally {
            WindowUtil.onLauncherReplaced();
            Launcher.mLauncher = null;
        }
    }
}
