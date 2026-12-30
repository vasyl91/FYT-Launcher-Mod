package com.android.launcher66;

import android.content.ContentResolver;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.IntUnaryOperator;

import share.Config;
import share.ShareHandler;

/** Unlocked FYT process only. Read in parallel with Home, publish all filters together. */
final class FytStartupConfig {
    private static final String TAG = "FytConfig";
    private static final int MISSING = Integer.MIN_VALUE;
    private static final long LIMIT_MS = 4000;
    private static volatile FytStartupConfig current;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final CountDownLatch ready = new CountDownLatch(1);
    private final long since = SystemClock.uptimeMillis();
    private final Runnable timeout = () -> publish(null);
    private Runnable picker;

    record Values(int platform, int customer, int user, int chip) {
        static Values read(IntUnaryOperator query) {
            int platform = query.applyAsInt(10);
            int customer = query.applyAsInt(9);
            int user = query.applyAsInt(11);
            int chip = query.applyAsInt(13);
            if (platform == MISSING || customer == MISSING || user == MISSING || chip == MISSING) return null;
            return new Values(platform, customer, user, chip);
        }
    }

    static void start(ContentResolver resolver) {
        FytStartupConfig config = new FytStartupConfig();
        current = config;
        config.main.postDelayed(config.timeout, LIMIT_MS);
        config.read(resolver, false);
    }

    private void read(ContentResolver resolver, boolean retry) {
        new Thread(() -> {
            Values values = Values.read(key -> ShareHandler.getInt(resolver, key, MISSING));
            if (BuildConfig.DEBUG) Log.d(TAG, "read retry=" + retry + " complete=" + (values != null)
                    + " elapsedMs=" + (SystemClock.uptimeMillis() - since)
                    + " (uptime " + SystemClock.uptimeMillis() + ")");
            if (values == null && !retry) {
                main.postDelayed(() -> {
                    if (ready.getCount() != 0) read(resolver, true);
                }, 250);
            } else {
                publish(values);
            }
        }, "FytConfig").start();
    }

    // Exactly one result wins. A late provider must never change filters midway through the list.
    private synchronized void publish(Values v) {
        if (ready.getCount() == 0) return;
        if (v != null) {
            Config.PLATFORM_ID = v.platform;
            Config.CUSTOMER_ID = v.customer;
            Config.USER_UIID = v.user;
            Config.CHIP_UIID = v.chip;
        } else {
            Log.w(TAG, "Provider incomplete or late, keeping previous filters");
        }
        ready.countDown();
        main.removeCallbacks(timeout);
        if (picker != null) main.post(this::deliverPicker);
    }

    private void deliverPicker() {
        Runnable update;
        synchronized (this) {
            update = picker;
            picker = null;
        }
        if (update != null && current == this) update.run();
    }

    /** Loader thread only, outside model locks. Never give the provider a second full deadline. */
    static void awaitFilters() {
        FytStartupConfig c = current;
        if (c == null || c.ready.getCount() == 0) return;
        long start = SystemClock.uptimeMillis();
        try {
            if (!c.ready.await(Math.max(0, c.since + LIMIT_MS - start), TimeUnit.MILLISECONDS)) c.publish(null);
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        }
        if (BuildConfig.DEBUG) Log.d(TAG, "filter waitMs=" + (SystemClock.uptimeMillis() - start));
    }

    static boolean deferPicker(Runnable update) {
        FytStartupConfig c = current;
        if (c == null) return false;
        synchronized (c) {
            if (c.ready.getCount() == 0) {
                // A fresh update on main can overtake the posted, deferred one.
                c.picker = null;
                return false;
            }
            c.picker = update;
            return true;
        }
    }
}
