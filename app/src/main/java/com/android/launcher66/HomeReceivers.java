package com.android.launcher66;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;

import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.WakeDetection;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** Ordered registration and cleanup on a worker. Android delivers broadcasts on the main looper. */
public final class HomeReceivers {
    static final String CLOSE_PIP = "com.lsec.tyz.action.voice.launcher";
    private static final Executor WORKER = Executors.newSingleThreadExecutor(r -> new Thread(r, "HomeReceivers"));

    private final Context app;
    private final Executor worker;
    private volatile boolean stopped;
    // Owned by the serial worker. A partial registration also needs cleanup.
    private BroadcastReceiver home;
    private BroadcastReceiver dialogs;

    HomeReceivers(Context context, BroadcastReceiver home, BroadcastReceiver dialogs) {
        this(context.getApplicationContext(), WORKER, home, dialogs);
    }

    private HomeReceivers(Context app, Executor worker) {
        this.app = app;
        this.worker = worker;
    }

    HomeReceivers(Context app, Executor worker, BroadcastReceiver home, BroadcastReceiver dialogs) {
        this(app, worker);
        worker.execute(() -> register(home, dialogs));
    }

    /** The phone's stats receiver belongs to the service, independently of activity stops. */
    public static Runnable registerStats(Context app, BroadcastReceiver target, IntentFilter filter) {
        return registerStats(app, WORKER, target, filter);
    }

    static Runnable registerStats(Context app, Executor worker, BroadcastReceiver target, IntentFilter filter) {
        HomeReceivers owner = new HomeReceivers(app, worker);
        worker.execute(() -> {
            if (!owner.stopped) owner.home = owner.registerOne(target, filter);
        });
        return owner::stop;
    }

    private void register(BroadcastReceiver first, BroadcastReceiver second) {
        if (stopped) return;
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        filter.addAction(WakeDetection.ACTION_WAKE_REFRESH);
        filter.addAction(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);
        filter.addAction(Keys.UPDATE_USER_PAGE);
        filter.addAction(Intent.ACTION_WALLPAPER_CHANGED);
        filter.addAction("pause.button");
        IntentFilter close = new IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);
        close.addAction("com.lsec.pipdie");
        close.addAction(CLOSE_PIP);
        close.addAction("FOURCAMERA2_BROADCAST_SEND");

        long start = SystemClock.uptimeMillis();
        home = registerOne(first, filter);
        long middle = SystemClock.uptimeMillis();
        if (!stopped) dialogs = registerOne(second, close);
        Log.d("Launcher", "Dynamic receivers on worker (ms): home " + (middle - start)
                + ", dialogs " + (SystemClock.uptimeMillis() - middle));
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private BroadcastReceiver registerOne(BroadcastReceiver target, IntentFilter filter) {
        // The application context survives an Activity destroyed during a Binder call. Android
        // still dispatches to the main looper. A queued broadcast belongs only to this start.
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                if (!stopped) target.onReceive(context, intent);
            }
        };
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                app.registerReceiver(receiver, filter);
            }
            return receiver;
        } catch (RuntimeException e) {
            Log.w("Launcher", "Cannot register " + filter.getAction(0), e);
            return null;
        }
    }

    void stop() {
        if (stopped) return;
        stopped = true;
        worker.execute(() -> {
            unregister(home);
            unregister(dialogs);
        });
    }

    private void unregister(BroadcastReceiver receiver) {
        if (receiver == null) return;
        try {
            app.unregisterReceiver(receiver);
        } catch (RuntimeException e) {
            Log.w("Launcher", "Cannot unregister home receiver", e);
        }
    }
}
