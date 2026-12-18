package com.android.launcher66;

import static org.junit.Assert.assertTrue;
import android.os.Looper;
import android.os.StrictMode;
import android.os.strictmode.DiskReadViolation;
import android.os.strictmode.DiskWriteViolation;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class LauncherStrictModeTest {
    @Rule public final LauncherStrictMode checks = new LauncherStrictMode();

    @Test public void listenerActuallySeesAndroidVmLeakSignals() {
        ReflectionHelpers.callStaticMethod(StrictMode.class, "onSqliteObjectLeaked",
                ReflectionHelpers.ClassParameter.from(String.class, "listener check"),
                ReflectionHelpers.ClassParameter.from(Throwable.class, new Throwable()));
        assertTrue(checks.reports.toString(), checks.reports.removeIf(
                android.os.strictmode.SqliteObjectLeakedViolation.class::isInstance));
    }

    @Test public void listenerActuallySeesAndroidNetworkSignalsWithoutSendingTraffic() throws Exception {
        Object policy = ReflectionHelpers.callStaticMethod(Class.forName("dalvik.system.BlockGuard"),
                "getThreadPolicy");
        ReflectionHelpers.callInstanceMethod(policy, "onNetwork");
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue(checks.reports.toString(), checks.reports.removeIf(
                android.os.strictmode.NetworkViolation.class::isInstance));
    }

    @Test public void listenerActuallySeesAndroidDiskAccessSignals() {
        ReflectionHelpers.callStaticMethod(StrictMode.class, "noteDiskRead");
        ReflectionHelpers.callStaticMethod(StrictMode.class, "noteDiskWrite");
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue(checks.reports.toString(), checks.reports.removeIf(DiskReadViolation.class::isInstance));
        assertTrue(checks.reports.toString(), checks.reports.removeIf(DiskWriteViolation.class::isInstance));
    }
}
