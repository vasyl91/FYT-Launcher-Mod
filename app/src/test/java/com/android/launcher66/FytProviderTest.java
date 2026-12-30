package com.android.launcher66;

import static org.junit.Assert.*;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@RunWith(RobolectricTestRunner.class)
@Config(application = android.app.Application.class)
public class FytProviderTest {
    public static class Provider extends ContentProvider {
        final AtomicInteger calls = new AtomicInteger();
        final AtomicInteger closed = new AtomicInteger();
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch resume = new CountDownLatch(1);
        volatile Thread reader;
        volatile boolean onMain;
        volatile boolean fail;

        @Override public Cursor query(Uri uri, String[] columns, String key, String[] args, String order) {
            calls.incrementAndGet();
            onMain |= Looper.myLooper() == Looper.getMainLooper();
            if (fail) throw new IllegalStateException("Booting");
            reader = Thread.currentThread();
            entered.countDown();
            try {
                if (!resume.await(3, TimeUnit.SECONDS)) throw new IllegalStateException("Not released");
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
                return null;
            }
            MatrixCursor c = new MatrixCursor(new String[]{"value"}) {
                @Override public void close() {
                    if (!isClosed()) closed.incrementAndGet();
                    super.close();
                }
            };
            c.addRow(new Object[]{Integer.parseInt(key)});
            return c;
        }

        @Override public boolean onCreate() { return true; }
        @Override public Uri insert(Uri uri, ContentValues values) { return null; }
        @Override public int delete(Uri uri, String where, String[] args) { return 0; }
        @Override public int update(Uri uri, ContentValues values, String where, String[] args) { return 0; }
        @Override public String getType(Uri uri) { return null; }
    }

    @Test public void delayedProviderDoesNotHoldHomeOrReplayAnOlderWidgetList() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        Provider provider = Robolectric.buildContentProvider(Provider.class).create("com.syu.ms.provider").get();
        ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", FytPlatform.Chipset.FYT_7862);
        AtomicInteger delivered = new AtomicInteger();
        try {
            FytStartupConfig.start(context.getContentResolver());
            assertTrue(provider.entered.await(3, TimeUnit.SECONDS));
            assertTrue(FytStartupConfig.deferPicker(() -> delivered.set(1)));
            assertTrue(FytStartupConfig.deferPicker(() -> delivered.set(2)));
            provider.resume.countDown();
            Thread model = new Thread(FytStartupConfig::awaitFilters);
            model.start();
            model.join(5000);
            assertFalse(model.isAlive());
            assertFalse(provider.onMain);
            // The model's latch opens before the reader posts the picker callback.
            // Wait for that post before draining Robolectric's paused main looper.
            provider.reader.join(5000);
            assertFalse(provider.reader.isAlive());
            assertEquals(4, provider.calls.get());
            assertEquals(4, provider.closed.get());
            assertEquals(9, share.Config.CUSTOMER_ID);
            assertEquals(13, share.Config.CHIP_UIID);
            assertEquals(0, delivered.get());
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            assertEquals(2, delivered.get());
            assertFalse(FytStartupConfig.deferPicker(() -> fail("Already available")));
            provider.fail = true;
            assertEquals(-1, share.ShareHandler.getInt(context.getContentResolver(), 10, -1));
            ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", FytPlatform.Chipset.NOT_FYT);
            assertEquals(-1, share.ShareHandler.getInt(context.getContentResolver(), 10, -1));
            assertEquals(5, provider.calls.get());
        } finally {
            reset(provider);
        }
    }

    @Test public void timeoutReleasesPickerOnceAndLateProviderCannotReplaceFilters() throws Exception {
        Provider provider = Robolectric.buildContentProvider(Provider.class).create("com.syu.ms.provider").get();
        ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", FytPlatform.Chipset.FYT_7862);
        share.Config.CUSTOMER_ID = 42;
        AtomicInteger delivered = new AtomicInteger();
        try {
            FytStartupConfig.start(RuntimeEnvironment.getApplication().getContentResolver());
            assertTrue(provider.entered.await(3, TimeUnit.SECONDS));
            assertTrue(FytStartupConfig.deferPicker(delivered::incrementAndGet));
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(4, TimeUnit.SECONDS);
            assertEquals(1, delivered.get());
            assertFalse(FytStartupConfig.deferPicker(delivered::incrementAndGet));
            provider.resume.countDown();
            provider.reader.join(5000);
            assertFalse(provider.reader.isAlive());
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            assertEquals(4, provider.closed.get());
            assertEquals(42, share.Config.CUSTOMER_ID);
            assertEquals(0, share.Config.CHIP_UIID);
            assertEquals(1, delivered.get());
        } finally {
            reset(provider);
        }
    }

    private static void reset(Provider provider) throws InterruptedException {
        provider.resume.countDown();
        if (provider.reader != null && !provider.onMain) provider.reader.join(5000);
        ReflectionHelpers.setStaticField(FytStartupConfig.class, "current", null);
        ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", null);
        share.Config.CUSTOMER_ID = share.Config.CHIP_UIID = share.Config.PLATFORM_ID = share.Config.USER_UIID = 0;
    }
}
