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
        static int scroll, changes, dismissals;
        @Implementation protected static void removePip() { dismissals++; }

        @Implementation protected static void updatePipPositionsForScroll(int x) {
            scroll = x;
            changes++;
        }
    }

    @Test public void lateHomeLookupCannotDismissPanesAfterHandover() throws Exception {
        Launcher first = Robolectric.buildActivity(Launcher.class).get();
        Launcher second = Robolectric.buildActivity(Launcher.class).get();
        first.claimLauncher();
        ReflectionHelpers.setField(first, "mReceiversWanted", true);
        android.content.BroadcastReceiver receiver = ReflectionHelpers.getField(first, "mCloseSystemDialogsReceiver");
        android.content.Intent close = new android.content.Intent("com.lsec.tyz.action.voice.launcher");
        java.util.concurrent.ExecutorService worker = (java.util.concurrent.ExecutorService) first.bg;
        try {
            int before = Panes.dismissals;
            receiver.onReceive(first, close);
            worker.submit(() -> {}).get(5, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(before, Panes.dismissals);
            second.claimLauncher();
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertEquals(before, Panes.dismissals);
            first.claimLauncher();
            receiver.onReceive(first, close);
            worker.submit(() -> {}).get(5, java.util.concurrent.TimeUnit.SECONDS);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertEquals(before + 1, Panes.dismissals);
        } finally {
            worker.shutdown();
            Launcher.mLauncher = null;
        }
    }

    @Test public void delayedStopOfAnotherTaskCannotDismissTheNewPanes() {
        Launcher first = Robolectric.buildActivity(Launcher.class).get();
        Launcher second = Robolectric.buildActivity(Launcher.class).get();
        first.claimLauncher();
        Runnable stop = ReflectionHelpers.getField(first, "mDeferredStopRemovePip");
        ReflectionHelpers.setField(first, "mStopRemovePipPending", true);
        int before = Panes.dismissals;
        second.claimLauncher();
        stop.run();
        assertEquals(before, Panes.dismissals);
        first.claimLauncher();
        assertEquals(first, Launcher.getLauncher());
        ReflectionHelpers.setField(first, "mStopRemovePipPending", true);
        stop.run();
        assertEquals(before + 1, Panes.dismissals);
        Launcher.mLauncher = null;
    }

    @Test public void drawerNotificationsCannotMoveTheWorkspacePanesEvenForOneFrame() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 1080, 2340, 1080, 2340, 1080, 2340);
        ReflectionHelpers.setField(launcher, "mDragController", new DragController(launcher));
        launcher.mDragLayer = new DragLayer(launcher, null);
        Workspace old = new Workspace(launcher, null);
        Workspace workspace = new Workspace(launcher, null);
        Launcher.mLauncher = launcher;
        launcher.mWorkspace = workspace;
        AppsCustomizePagedView apps = new AppsCustomizePagedView(launcher, null);
        for (int page = 0; page < 5; page++) {
            workspace.onPageScrollPosition(page * 1080);
            int before = Panes.changes;
            apps.notifyPageSwitchListener();
            old.onPageScrollPosition(0);
            old.onPageScrollPosition(4320);
            apps.onPageScrollPosition(0);
            apps.onPageScrollPosition(660);
            assertEquals(before, Panes.changes);
            assertEquals(page * 1080, Panes.scroll);
        }
        Launcher.mLauncher = null;
    }
}
