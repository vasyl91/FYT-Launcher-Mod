package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.os.Looper;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.recyclerview.widget.RecyclerView;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class WindowLifetimeTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Test public void removingAChildCancelsBothCallbacksEvenWhenTheWindowLivesOn() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        activity.setContentView(root);
        View child = new View(activity);
        root.addView(child);
        ViewTreeObserver observer = root.getViewTreeObserver();
        NextViewPass layout = NextViewPass.layout(child, () -> fail("stale layout"));
        NextViewPass draw = NextViewPass.draw(child, () -> fail("stale draw"));
        ValueAnimator animation = ValueAnimator.ofFloat(0f, 1f);
        LauncherAnimUtils.startAnimationAfterNextDraw(animation, child);
        root.removeView(child);
        assertFalse(layout.pendingFor(child));
        assertFalse(draw.pendingFor(child));
        assertTrue(observer.isAlive());
        observer.dispatchOnGlobalLayout();
        observer.dispatchOnDraw();
        assertFalse(animation.isStarted());
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test public void callbacksRegisteredBeforeAttachRunExactlyOnce() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        View view = new View(activity);
        int[] calls = new int[2];
        NextViewPass.layout(view, () -> calls[0]++);
        NextViewPass.draw(view, () -> calls[1]++);
        activity.setContentView(view);
        for (int i = 0; i < 2; i++) {
            view.getViewTreeObserver().dispatchOnGlobalLayout();
            view.getViewTreeObserver().dispatchOnDraw();
        }
        assertArrayEquals(new int[]{1, 1}, calls);
    }

    @Test public void homeRecoveryStopsObservingTheRetainedDecorOnDestroy() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        View decor = launcher.getWindow().getDecorView();
        HomeLayoutRecovery recovery = launcher.mHomeRecovery;
        ReflectionHelpers.callInstanceMethod(recovery, "watchWindowSize",
                ReflectionHelpers.ClassParameter.from(View.class, decor));
        ReflectionHelpers.callInstanceMethod(recovery, "listen",
                ReflectionHelpers.ClassParameter.from(View.class, decor));
        recovery.release();
        assertNull(ReflectionHelpers.getField(recovery, "mObserver"));
        assertNull(ReflectionHelpers.getField(recovery, "mListenedDecor"));
        assertNull(ReflectionHelpers.getField(recovery, "mSizeWatchedDecor"));
    }

    @Test public void failedVerticalWindowUnregistersItsSharedAdapter() {
        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        VerticalBarWindow panel = new VerticalBarWindow(launcher, null);
        RecyclerView recycler = new RecyclerView(launcher);
        RecyclerView.Adapter<?> adapter = new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @Override public int getItemCount() { return 0; }
            @Override public RecyclerView.ViewHolder onCreateViewHolder(android.view.ViewGroup g, int t) {
                throw new AssertionError();
            }
            @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {}
        };
        recycler.setAdapter(adapter);
        assertTrue(adapter.hasObservers());
        ReflectionHelpers.setField(panel, "root", new LinearLayout(launcher));
        ReflectionHelpers.setField(panel, "recycler", recycler);
        ReflectionHelpers.setField(panel, "barView", new View(launcher));
        ReflectionHelpers.callInstanceMethod(panel, "clearWindow");
        assertFalse(adapter.hasObservers());
        assertFalse(panel.exists());
        assertNull(ReflectionHelpers.getField(panel, "barView"));
    }

    @Test public void sharedPopupRootGoesWithItsLastPopupAndNeverReusesADetachedView() {
        LauncherApplication app = LauncherApplication.getInstance();
        android.widget.PopupWindow one = new android.widget.PopupWindow(new View(app), 20, 20);
        android.widget.PopupWindow two = new android.widget.PopupWindow(new View(app), 20, 20);
        LauncherApplication.showWindow(one, 17, 0, 0);
        LauncherApplication.showWindow(two, 17, 0, 0);
        shadowOf(Looper.getMainLooper()).idle();
        View first = app.getRootView();
        assertNotNull(first);
        assertTrue(one.isShowing());
        assertTrue(two.isShowing());
        one.dismiss();
        assertSame(first, app.getRootView());
        two.dismiss();
        assertNull(app.getRootView());
        LauncherApplication.showWindow(one, 17, 0, 0);
        shadowOf(Looper.getMainLooper()).idle();
        assertNotSame(first, app.getRootView());
        assertTrue(one.isShowing());
        one.dismiss();
        assertNull(app.getRootView());
    }

    @Test public void losingTheRootDismissesItsPopupsAndAllowsReopening() {
        LauncherApplication app = LauncherApplication.getInstance();
        android.widget.PopupWindow popup = new android.widget.PopupWindow(new View(app), 20, 20);
        LauncherApplication.showWindow(popup, 17, 0, 0);
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(popup.isShowing());
        app.getSystemService(android.view.WindowManager.class).removeViewImmediate(app.getRootView());
        assertNull(app.getRootView());
        assertFalse(popup.isShowing());
        LauncherApplication.showWindow(popup, 17, 0, 0);
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(popup.isShowing());
        popup.dismiss();
        assertNull(app.getRootView());
    }

    @Test public void rejectedPopupReleasesItsWindowEvenAfterItStartedShowing() {
        LauncherApplication app = LauncherApplication.getInstance();
        android.widget.PopupWindow popup = new android.widget.PopupWindow(new View(app), 20, 20) {
            @Override public void showAtLocation(View parent, int gravity, int x, int y) {
                super.showAtLocation(parent, gravity, x, y);
                throw new android.view.WindowManager.BadTokenException();
            }
        };
        LauncherApplication.showWindow(popup, 17, 0, 0);
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(popup.isShowing());
        assertNull(app.getRootView());
    }

    @Test public void cancellingAPopupBeforeTheFirstFrameReleasesTheRoot() {
        LauncherApplication app = LauncherApplication.getInstance();
        android.widget.PopupWindow popup = new android.widget.PopupWindow(new View(app), 20, 20);
        LauncherApplication.showWindow(popup, 17, 0, 0);
        assertNotNull(app.getRootView());
        LauncherApplication.removeRootView(popup);
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(popup.isShowing());
        assertNull(app.getRootView());
    }

    @Test public void removedStatusBarStripsAreDroppedAndCanBeRebuilt() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        StatusBarSurfaceWindows windows = new StatusBarSurfaceWindows(activity, null,
                () -> java.util.List.of(new android.graphics.Rect(0, 0, 100, 200)), null, () -> null);
        try {
            windows.cover(90, "test");
            shadowOf(Looper.getMainLooper()).idle();
            java.util.List<View> strips = ReflectionHelpers.getField(windows, "mStrips");
            assertEquals(1, strips.size());
            View first = strips.get(0);
            activity.getWindowManager().removeViewImmediate(first);
            assertTrue(strips.isEmpty());
            windows.cover(90, "test");
            assertEquals(1, strips.size());
            assertNotSame(first, strips.get(0));
        } finally {
            windows.release();
        }
    }

    @Test public void systemDismissalOfTheBlackWindowClearsReceiverAndOwner() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        ScreenOffOverlay.show(activity);
        shadowOf(Looper.getMainLooper()).idle();
        ScreenOffOverlay overlay = ReflectionHelpers.getStaticField(ScreenOffOverlay.class, "sShown");
        assertNotNull(overlay);
        View view = ReflectionHelpers.getField(overlay, "mView");
        android.view.WindowManager manager = ReflectionHelpers.getField(overlay, "mWindowManager");
        manager.removeViewImmediate(view);
        assertNull(ReflectionHelpers.getStaticField(ScreenOffOverlay.class, "sShown"));
        assertNull(ReflectionHelpers.getField(overlay, "mScreenOffReceiver"));
        assertNull(ReflectionHelpers.getField(overlay, "mView"));
    }
}
