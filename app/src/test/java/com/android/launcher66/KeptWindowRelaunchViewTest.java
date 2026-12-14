package com.android.launcher66;

import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * A relaunch that keeps its window (Launcher.recreate() on the A55, 2026-12-14) attaches the views inside
 * setContentView(): the Workspace reports the window's visibility to the activity before onCreate() has gone past
 * the inflation. The activity must take that report in this state; it threw a NullPointerException in
 * clearTypedText(), whose text builder onCreate() made only after setContentView().
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class KeptWindowRelaunchViewTest {

    @Test
    public void theWindowShownBeforeOnCreateEndsIsTakenWithoutACrash() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();   // made, onCreate() not run yet

        launcher.onWindowVisibilityChanged(View.VISIBLE);
        launcher.onWindowVisibilityChanged(View.GONE);
    }
}
