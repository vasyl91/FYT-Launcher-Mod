package com.android.launcher66;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;
import android.os.Process;

import androidx.preference.PreferenceManager;

import com.android.launcher66.settings.Keys;
import com.syu.ipc.IRemoteModule;
import com.syu.ipc.data.FinalMain;
import com.syu.module.main.DataMain;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowProcess;
import org.robolectric.util.ReflectionHelpers;

import java.lang.reflect.Proxy;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** The lock without a sleep: where it is there, what it tells the unit, and that nothing asks for a service it does not need. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class UnitLockTest {

    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private final BlockingQueue<Object[]> commands = new LinkedBlockingQueue<>();
    private Object chipset;
    private IRemoteModule module;
    private int uid;

    @Before public void unit() {
        chipset = ReflectionHelpers.getStaticField(DeviceIdentity.class, "sChipset");
        module = DataMain.PROXY.getRemoteModule();
        uid = Process.myUid();
        ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", FytPlatform.Chipset.FYT_7862);
        ShadowProcess.setUid(Process.SYSTEM_UID);
    }

    @After public void restore() {
        ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", chipset);
        DataMain.PROXY.setRemoteModule(module);
        ShadowProcess.setUid(uid);
    }

    @Test public void onlyThe7862AsTheSystemHasIt() {
        for (FytPlatform.Chipset one : FytPlatform.Chipset.values()) {
            assertEquals(one == FytPlatform.Chipset.FYT_7862, UnitLock.available(one, true));
            assertFalse(UnitLock.available(one, false));
        }
    }

    @Test public void theScreenIsToldToGoBlackAndNeverToChangeOver() throws Exception {
        DataMain.PROXY.setRemoteModule((IRemoteModule) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {IRemoteModule.class}, (proxy, method, args) -> {
                    if (method.getName().equals("cmd")) commands.add(args);
                    return null;
                }));
        UnitLock.lock();
        Object[] sent = commands.poll(10, TimeUnit.SECONDS);
        assertEquals(FinalMain.C_BLACKSCREEN, sent[0]);
        assertArrayEquals(new int[] {1}, (int[]) sent[1]);
        assertNull("once", commands.poll(100, TimeUnit.MILLISECONDS));
    }

    @Test public void withoutTheModuleNothingBreaks() {
        DataMain.PROXY.setRemoteModule(null);
        UnitLock.lock();
    }

    @Test public void theAccessibilityServiceIsNotAskedForIt() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.DOUBLE_TAP_LOCK_ALLOWED, true)
                .putString(Keys.GESTURE_DOUBLE_TAP, "action:screen_lock").apply();
        assertTrue("an install without a choice is asked as before", DoubleTapActions.needsAccessibility(HomePrefs.wrap(prefs)));
        prefs.edit().putString("screen_lock_method", DoubleTapActions.UNIT_LOCK).apply();
        assertFalse(DoubleTapActions.needsAccessibility(HomePrefs.wrap(prefs)));
        ReflectionHelpers.setStaticField(DeviceIdentity.class, "sChipset", FytPlatform.Chipset.FYT_7870);
        assertTrue("a restored choice that is not there", DoubleTapActions.needsAccessibility(HomePrefs.wrap(prefs)));
    }
}
