package com.android.launcher66;

import static org.junit.Assert.assertEquals;

import com.syu.util.WindowUtil;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = {DrawerPanePositionTest.Panes.class, LauncherStrictMode.Screens.class})
public class DrawerPanePositionTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    @Implements(value = WindowUtil.class, isInAndroidSdk = false)
    public static class Panes {
        static int scroll, changes;

        @Implementation protected static void updatePipPositionsForScroll(int x) {
            scroll = x;
            changes++;
        }
    }

    @Test public void drawerNotificationsCannotMoveTheWorkspacePanesEvenForOneFrame() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 1080, 2340, 1080, 2340, 1080, 2340);
        ReflectionHelpers.setField(launcher, "mDragController", new DragController(launcher));
        launcher.mDragLayer = new DragLayer(launcher, null);
        Workspace workspace = new Workspace(launcher, null);
        AppsCustomizePagedView apps = new AppsCustomizePagedView(launcher, null);
        for (int page = 0; page < 5; page++) {
            workspace.onPageScrollPosition(page * 1080);
            int before = Panes.changes;
            apps.notifyPageSwitchListener();
            apps.onPageScrollPosition(0);
            apps.onPageScrollPosition(660);
            assertEquals(before, Panes.changes);
            assertEquals(page * 1080, Panes.scroll);
        }
    }
}
