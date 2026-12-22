package com.syu.util;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static org.robolectric.util.ReflectionHelpers.setField;

import android.app.Activity;
import android.os.Binder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.view.SurfaceView;

import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.TestLauncherApplication;
import com.syu.vdhost.VdHostProtocol;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class DrawerSurfaceTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static class Host extends Binder {
        final AtomicInteger calls = new AtomicInteger();
        boolean fail;

        @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            calls.incrementAndGet();
            if (fail) throw new RemoteException("host unavailable");
            reply.writeNoException();
            return true;
        }

        WindowHostVdDisplay display(int id) {
            return new WindowHostVdDisplay(RuntimeEnvironment.getApplication(), new VdHostProtocol.Proxy(this),
                    id, 800, 600, 160);
        }
    }

    @Test public void coldCoverWaitsPastOldDeadlineAndCannotRemoveItsReplacement() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        var host = new android.widget.FrameLayout(activity);
        var pane = new WindowHostVdView(activity);
        var cover = new android.view.View(activity);
        cover.setTag("WindowHostSplash#cover");
        host.addView(cover);
        var main = shadowOf(Looper.getMainLooper());
        var done = new AtomicBoolean();
        try {
            WindowHostSplash.dismissColdWhenReady(host, pane, () -> false, 250, 3500, () -> done.set(true));
            main.idleFor(5, TimeUnit.SECONDS);
            assertSame(host, cover.getParent());
            assertFalse(done.get());
            assertSame(cover, WindowHostSplash.attach(host, "WindowHostSplash#cover", "other", null, true));
            main.idleFor(20, TimeUnit.SECONDS);
            assertSame(host, cover.getParent());
            assertFalse(done.get());
        } finally {
            WindowHostSplash.removeImmediately(host);
            pane.release();
        }
    }

    @Test public void delayedHostAppliesOnlyLatestGeometryAfterReadyAndSkipsReleasedPane() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        var main = shadowOf(Looper.getMainLooper());
        for (boolean close : new boolean[]{false, true}) {
            WindowHostVdView pane = new WindowHostVdView(activity);
            var events = new java.util.ArrayList<String>();
            pane.whenDisplayReady(() -> events.add("stale"));
            pane.whenDisplayReady(() -> events.add("geometry"));
            main.idleFor(4, TimeUnit.SECONDS);
            assertTrue(events.isEmpty());
            var display = new Host().display(12);
            setField(pane, "mVirtualDisplay", display);
            assertSame(display, WindowHostActivityView.getVirtualDisplay(pane));
            pane.setListener(new WindowHostActivityView.Callback() {
                @Override public void onReady() {
                    events.add("ready");
                    if (close) pane.release();
                }
            });
            var buffer = new android.graphics.SurfaceTexture(0);
            var surface = new android.view.Surface(buffer);
            // Robolectric's default SurfaceHolder always returns null.
            var holder = new org.robolectric.shadows.ShadowSurfaceView.FakeSurfaceHolder() {
                @Override public android.view.Surface getSurface() { return surface; }
            };
            setField(shadowOf((SurfaceView) pane.getChildAt(0)), "fakeSurfaceHolder", holder);
            try {
                activity.setContentView(pane);
                main.idle();
                assertEquals(close ? List.of("ready") : List.of("ready", "geometry"), events);
            } finally {
                pane.release();
                surface.release();
                buffer.release();
            }
        }
    }

    @Test public void surfaceDestructionReusesOnlyASuccessfulDrainOfTheSameSurface() {
        Host host = new Host();
        WindowHostVdDisplay display = host.display(10);
        display.drawerDetach().run();
        display.setSurface(null);
        assertEquals(1, host.calls.get());
        Runnable stale = display.drawerDetach();
        display.setSurface(null);
        stale.run();
        assertEquals(2, host.calls.get());
        host.fail = true;
        display.drawerDetach().run();
        host.fail = false;
        display.setSurface(null);
        assertEquals(4, host.calls.get());
    }

    @Test public void detachWaitsForBothDisplaysWithoutBlockingWindowDispatch() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        CountDownLatch started = new CountDownLatch(2);
        CountDownLatch resume = new CountDownLatch(1);
        Thread ui = Thread.currentThread();
        Host host = new Host() {
            @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
                if (Thread.currentThread() == ui) throw new AssertionError("blocking call on UI thread");
                started.countDown();
                try {
                    if (!resume.await(5, TimeUnit.SECONDS)) throw new AssertionError("wait timed out");
                } catch (InterruptedException interrupted) {
                    throw new AssertionError(interrupted);
                }
                return super.onTransact(code, data, reply, flags);
            }
        };
        WindowHostVdView first = new WindowHostVdView(activity);
        WindowHostVdView second = new WindowHostVdView(activity);
        WindowHostVdDisplay a = host.display(10), b = host.display(11);
        setField(first, "mVirtualDisplay", a);
        setField(second, "mVirtualDisplay", b);
        WindowHost windows = new WindowHost(activity) {
            @Override public List<SurfaceView> shownPaneSurfaces() {
                return List.of((SurfaceView) first.getChildAt(0), (SurfaceView) second.getChildAt(0));
            }
        };
        AtomicBoolean committed = new AtomicBoolean();
        windows.prepareDrawerDismissal(() -> {
            assertSame(ui, Thread.currentThread());
            assertEquals(2, host.calls.get());
            assertFalse(committed.getAndSet(true));
            return true;
        });
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            shadowOf(Looper.getMainLooper()).idle();
            assertFalse(committed.get());
        } finally {
            resume.countDown();
        }
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!committed.get() && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle();
            Thread.yield();
        }
        assertTrue(committed.get());
        a.setSurface(null);
        b.setSurface(null);
        assertEquals(2, host.calls.get());
    }
}
