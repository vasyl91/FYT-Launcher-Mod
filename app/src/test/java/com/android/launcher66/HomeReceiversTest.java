package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Looper;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class HomeReceiversTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private final Context app = RuntimeEnvironment.getApplication();
    private final ArrayDeque<Runnable> jobs = new ArrayDeque<>();
    private final List<BroadcastReceiver> registered = new ArrayList<>();
    private final List<String> delivered = new ArrayList<>();
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            assertSame(Looper.getMainLooper(), Looper.myLooper());
            delivered.add(intent.getAction());
        }
    };

    private class Registry extends ContextWrapper {
        Registry() { super(app); }
        @Override public Intent registerReceiver(BroadcastReceiver r, IntentFilter filter, int flags) {
            assertEquals(Context.RECEIVER_EXPORTED, flags);
            assertTrue(filter.hasAction(Intent.ACTION_CLOSE_SYSTEM_DIALOGS));
            registered.add(r);
            return null;
        }
        @Override public void unregisterReceiver(BroadcastReceiver r) {
            assertTrue(registered.remove(r));
        }
    }

    @Test public void statsRegistrationAndStopAreOrderedEvenWhenServiceDiesDuringRegistration() {
        IntentFilter filter = new IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);
        Registry registry = new Registry();
        Runnable stop = HomeReceivers.registerStats(registry, jobs::add, receiver, filter);
        assertTrue(registered.isEmpty());
        jobs.remove().run();
        BroadcastReceiver first = registered.get(0);
        first.onReceive(app, new Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS));
        stop.run();
        first.onReceive(app, new Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS));
        jobs.remove().run();
        assertTrue(registered.isEmpty());
        assertEquals(List.of(Intent.ACTION_CLOSE_SYSTEM_DIALOGS), delivered);
        HomeReceivers.registerStats(registry, jobs::add, receiver, filter).run();
        while (!jobs.isEmpty()) jobs.remove().run();
        assertTrue(registered.isEmpty());
    }

    @Test public void actualWorkerRegistrationStillDeliversOnMainAndStopsImmediately() throws Exception {
        ExecutorService worker = Executors.newSingleThreadExecutor();
        HomeReceivers interval = new HomeReceivers(app, worker, receiver, receiver);
        try {
            worker.submit(() -> {}).get(5, TimeUnit.SECONDS);
            app.sendBroadcast(new Intent(HomeReceivers.CLOSE_PIP).setPackage(app.getPackageName()));
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals(List.of(HomeReceivers.CLOSE_PIP), delivered);
            app.sendBroadcast(new Intent("pause.button").setPackage(app.getPackageName()));
            interval.stop();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals(1, delivered.size());
        } finally {
            interval.stop();
            worker.shutdown();
            assertTrue(worker.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test public void stopBeforeRegistrationAndRapidRestartIgnoreOldBroadcasts() {
        Registry registry = new Registry();
        new HomeReceivers(registry, jobs::add, receiver, receiver).stop();
        jobs.remove().run();
        jobs.remove().run();
        assertTrue(registered.isEmpty());

        HomeReceivers first = new HomeReceivers(registry, jobs::add, receiver, receiver);
        jobs.remove().run();
        assertEquals(2, registered.size());
        BroadcastReceiver old = registered.get(0);
        first.stop();
        HomeReceivers next = new HomeReceivers(registry, jobs::add, receiver, receiver);
        jobs.remove().run();
        jobs.remove().run();
        old.onReceive(app, new Intent(Intent.ACTION_SCREEN_OFF));
        registered.get(0).onReceive(app, new Intent(Intent.ACTION_USER_PRESENT));
        assertEquals(List.of(Intent.ACTION_USER_PRESENT), delivered);
        next.stop();
        next.stop();
        jobs.remove().run();
        assertTrue(registered.isEmpty());
        assertTrue(jobs.isEmpty());
    }

    @Test public void stopDuringFirstBinderCallCleansUpOnlyThatReceiver() {
        HomeReceivers[] interval = new HomeReceivers[1];
        Registry registry = new Registry() {
            @Override public Intent registerReceiver(BroadcastReceiver r, IntentFilter filter, int flags) {
                interval[0].stop();
                return super.registerReceiver(r, filter, flags);
            }
        };
        interval[0] = new HomeReceivers(registry, jobs::add, receiver, receiver);
        jobs.remove().run();
        assertEquals(1, registered.size());
        jobs.remove().run();
        assertTrue(registered.isEmpty());
    }

    @Test public void failedFirstRegistrationDoesNotLoseTheOtherFilterOrItsCleanup() {
        Registry registry = new Registry() {
            @Override public Intent registerReceiver(BroadcastReceiver r, IntentFilter filter, int flags) {
                if (filter.hasAction(Intent.ACTION_SCREEN_OFF)) throw new SecurityException();
                assertTrue(filter.hasAction(HomeReceivers.CLOSE_PIP));
                return super.registerReceiver(r, filter, flags);
            }
        };
        HomeReceivers interval = new HomeReceivers(registry, jobs::add, receiver, receiver);
        jobs.remove().run();
        assertEquals(1, registered.size());
        interval.stop();
        jobs.remove().run();
        assertTrue(registered.isEmpty());
    }
}
