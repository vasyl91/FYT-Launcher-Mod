package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.os.HandlerThread;
import android.os.Looper;

import com.syu.car.CarStates;
import com.syu.ipc.IRemoteModule;
import com.syu.ipc.IRemoteToolkit;
import com.syu.module.ConnectionObserver;
import com.syu.module.MsToolkitConnection;
import com.syu.remote.Remote;
import com.syu.remote.RemoteTools;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Simulate the head unit's service, including a restart after a successful bind. */
@RunWith(RobolectricTestRunner.class)
@Config(application = MsToolkitConnectionTest.IsolatedApplication.class)
public class MsToolkitConnectionTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    // Keep the actual launcher from registering its four hardware observers in this fixture.
    public static class IsolatedApplication extends android.app.Application {}

    private static final ComponentName SERVICE = new ComponentName("com.syu.ms", "app.ToolkitService");

    private static final class HeadUnit extends ContextWrapper {
        int binds;
        ServiceConnection connection;

        HeadUnit() {
            super(RuntimeEnvironment.getApplication());
        }

        @Override public Context getApplicationContext() { return this; }

        @Override public boolean bindService(Intent intent, ServiceConnection conn, int flags) {
            if (conn instanceof RemoteTools) {
                assertEquals(SERVICE.getPackageName(), intent.getPackage());
            } else {
                assertEquals(SERVICE, intent.getComponent());
            }
            assertEquals("com.syu.ms.toolkit", intent.getAction());
            assertEquals(Context.BIND_AUTO_CREATE, flags);
            binds++;
            connection = conn;
            return true;
        }

        @Override public void unbindService(ServiceConnection conn) {
            assertSame(connection, conn);
            connection = null;
        }

        IRemoteToolkit connected() {
            IRemoteToolkit.Stub toolkit = new IRemoteToolkit.Stub() {
                @Override public IRemoteModule getRemoteModule(int id) { return null; }
            };
            connection.onServiceConnected(SERVICE, toolkit);
            shadowOf(Looper.getMainLooper()).idle();
            return toolkit;
        }
    }

    private HeadUnit installedToolkit() {
        HeadUnit unit = new HeadUnit();
        PackageInfo service = new PackageInfo();
        service.packageName = SERVICE.getPackageName();
        service.applicationInfo = new ApplicationInfo();
        service.applicationInfo.packageName = service.packageName;
        service.applicationInfo.sourceDir = "/data/app/com.syu.ms/base.apk";
        shadowOf(unit.getPackageManager()).installPackage(service);
        assertTrue(RemoteTools.isInstalled(unit, service.packageName));
        return unit;
    }

    @Test @Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
    public void phoneStartupSkipsHardwareObserversAndTheCarWorker() {
        assertFalse(DeviceIdentity.isFyt());
        assertNull(ReflectionHelpers.getStaticField(CarStates.class, "mCar"));
        List<?> observers = ReflectionHelpers.getField(MsToolkitConnection.getInstance(), "mConnectionObservers");
        assertTrue(observers.isEmpty());
    }

    @Test public void aPackageOfTheSameNameOnAPhoneDoesNotEnableAnyToolkitPath() {
        ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", FytPlatform.Chipset.NOT_FYT);
        HeadUnit phone = installedToolkit();
        MsToolkitConnection.getInstance().connect(phone);
        assertNull(CarStates.getCar(phone));
        CarStates.sendInt(phone, 0, 24, 0);
        RemoteTools direct = new RemoteTools(phone);
        direct.bind();
        assertNull(ReflectionHelpers.getField(direct, "workThread"));
        assertNull(Remote.Companion.getAutoTools(phone));
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5));
        assertEquals(0, phone.binds);
    }

    @Test public void anFytUnitWithAnUnknownChipsetStillStartsTheCarModules() {
        ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", FytPlatform.Chipset.UNKNOWN_FYT);
        HeadUnit unit = installedToolkit();
        CarStates car = CarStates.getCar(unit);
        assertNotNull(car);
        RemoteTools tools = car.getTools();
        HandlerThread thread = ReflectionHelpers.getField(tools, "workThread");
        try {
            assertSame(tools, unit.connection);
            assertTrue(thread.isAlive());
            assertEquals(1, unit.binds);
        } finally {
            tools.unBind();
            thread.quit();
            ReflectionHelpers.setStaticField(CarStates.class, "mCar", null);
        }
    }

    @Test public void toolkitBindsAndReconnectsWithTheNewBinderAfterServiceLoss() {
        ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", FytPlatform.Chipset.FYT_7862);
        HeadUnit unit = installedToolkit();

        MsToolkitConnection client = MsToolkitConnection.getInstance();
        List<IRemoteToolkit> events = new ArrayList<>();
        ConnectionObserver observer = new ConnectionObserver() {
            @Override public void onConnected(IRemoteToolkit toolkit) { events.add(toolkit); }
            @Override public void onDisconnected() { events.add(null); }
        };
        client.addObserver(observer);
        client.connect(unit);
        shadowOf(Looper.getMainLooper()).idle();
        assertSame(client, unit.connection);
        IRemoteToolkit first = unit.connected();
        assertSame(first, events.get(0));
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5));
        assertEquals(1, unit.binds);

        unit.connection.onServiceDisconnected(SERVICE);
        shadowOf(Looper.getMainLooper()).idle();
        assertNull(events.get(1));
        assertNull(client.getRemoteToolkit());
        assertEquals(2, unit.binds);
        IRemoteToolkit second = unit.connected();
        assertSame(second, events.get(2));
        assertSame(second, client.getRemoteToolkit());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5));
        assertEquals(2, unit.binds);
        client.removeObserver(observer);
        shadowOf(Looper.getMainLooper()).idle();
    }
}
