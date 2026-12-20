package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * A swipe sideways on the drawer's list changes the tab (F6): the list follows the finger, the underline with it; a swipe
 * longer than a quarter of the width, or a fling, goes to the next tab (the finger to the left) or the previous one; a
 * short one goes back; a vertical drag is the list's own.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class AppsVerticalSwipeTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final class Swipe implements AppsVerticalView.TabSwipe {
        boolean can = true;
        boolean next = true;
        boolean previous = true;
        final List<Float> progress = new ArrayList<>();
        final List<Integer> commits = new ArrayList<>();
        int cancels;
        int binds;
        AppInfo preview;

        @Override
        public boolean canSwipe() {
            return can;
        }

        @Override
        public boolean hasTab(int direction) {
            return direction > 0 ? next : previous;
        }

        @Override
        public List<AppInfo> appsForSwipe(int direction) {
            AppInfo app = new AppInfo();
            app.title = direction == 1 ? "Next" : "Previous";
            preview = app;
            return java.util.Collections.singletonList(app);
        }

        @Override
        public void onSwipeProgress(float fraction) {
            progress.add(fraction);
        }

        @Override
        public void onSwipeCommit(int direction) {
            commits.add(direction);
        }

        @Override
        public void onSwipeCancel() {
            cancels++;
        }
    }

    private static AppsVerticalView view(Swipe swipe) {
        Context context = RuntimeEnvironment.getApplication();
        AppsVerticalView view = new AppsVerticalView(context);
        view.setBinder(new AppsVerticalView.IconBinder() {
            @Override
            public View create(ViewGroup parent) {
                return new TextView(parent.getContext());
            }

            @Override
            public void bind(View icon, AppInfo info, AppsVerticalView.Host host) {
                swipe.binds++;
                ((TextView) icon).setText(info.title);
            }
        });
        List<AppInfo> apps = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            AppInfo info = new AppInfo();
            info.title = "App" + i;
            apps.add(info);
        }
        view.setGrid(4, 7);
        view.setApps(apps);
        view.setTabSwipe(swipe);
        layout(view);
        return view;
    }

    private static void layout(AppsVerticalView view) {
        view.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1400, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1000, 1400);
    }

    /** A drag from (x0, y0) to (x1, y1) in 200 ms, in steps, and the finger lifted. */
    private static void drag(View view, float x0, float y0, float x1, float y1, long millis) {
        long down = SystemClock.uptimeMillis();
        view.dispatchTouchEvent(MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, x0, y0, 0));
        int steps = 10;
        for (int i = 1; i <= steps; i++) {
            long t = down + millis * i / steps;
            float x = x0 + (x1 - x0) * i / steps;
            float y = y0 + (y1 - y0) * i / steps;
            view.dispatchTouchEvent(MotionEvent.obtain(down, t, MotionEvent.ACTION_MOVE, x, y, 0));
        }
        view.dispatchTouchEvent(MotionEvent.obtain(down, down + millis, MotionEvent.ACTION_UP, x1, y1, 0));
    }

    private static ViewGroup preview(AppsVerticalView view) {
        long down = SystemClock.uptimeMillis();
        view.dispatchTouchEvent(MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, 800, 700, 0));
        view.dispatchTouchEvent(MotionEvent.obtain(down, down + 150, MotionEvent.ACTION_MOVE, 200, 700, 0));
        layout(view);
        return (ViewGroup) view.getChildAt(1);
    }

    @Test
    public void commitKeepsTheVisibleGridAndIconsThroughThePagersRefresh() {
        Swipe swipe = new Swipe();
        AppsVerticalView view = view(swipe);
        int accessibility = view.list().getImportantForAccessibility();
        int focus = view.list().getDescendantFocusability();
        ViewGroup incoming = preview(view);
        TextView icon = (TextView) incoming.getChildAt(0);
        assertEquals("Next", icon.getText());
        int binds = swipe.binds;
        view.finishSwipe(-600, 0);
        view.setApps(java.util.Collections.singletonList(swipe.preview));
        view.scrollToTop();
        layout(view);
        assertSame(incoming, view.list());
        assertSame(icon, view.list().getChildAt(0));
        assertEquals(binds, swipe.binds);
        assertEquals(accessibility, incoming.getImportantForAccessibility());
        assertEquals(focus, incoming.getDescendantFocusability());
        assertEquals(View.GONE, view.scroller().getVisibility());
    }

    @Test
    public void refilteringAFolderKeepsItsIconsUntilAMemberChanges() {
        Swipe swipe = new Swipe();
        AppsVerticalView view = view(swipe);
        DrawerFolders folders = new DrawerFolders();
        folders.add().packages.add("test.one");
        DrawerTabs tabs = new DrawerTabs();
        AppInfo member = new AppInfo();
        member.title = "One";
        member.intent = new android.content.Intent().setPackage("test.one");
        List<AppInfo> apps = java.util.Collections.singletonList(member);
        view.setApps(DrawerFolderItem.merge(apps, apps, tabs, folders, DrawerTabs.MAIN));
        layout(view);
        int binds = swipe.binds;
        view.setApps(DrawerFolderItem.merge(apps, apps, tabs, folders, DrawerTabs.MAIN));
        layout(view);
        assertEquals(binds, swipe.binds);
        member.iconBitmap = android.graphics.Bitmap.createBitmap(2, 2, android.graphics.Bitmap.Config.ARGB_8888);
        view.setApps(DrawerFolderItem.merge(apps, apps, tabs, folders, DrawerTabs.MAIN));
        layout(view);
        assertTrue(swipe.binds > binds);
    }

    @Test
    public void aLabelChangedDuringTheSwipeIsStillRebound() {
        Swipe swipe = new Swipe();
        AppsVerticalView view = view(swipe);
        preview(view);
        swipe.preview.title = "Renamed";
        view.finishSwipe(-600, 0);
        view.setApps(java.util.Collections.singletonList(swipe.preview));
        layout(view);
        assertEquals("Renamed", ((TextView) view.list().getChildAt(0)).getText());
    }

    @Test
    public void aTabRemovedBeforeLiftKeepsTheOriginalIcons() {
        Swipe swipe = new Swipe();
        AppsVerticalView view = view(swipe);
        View icon = view.list().getChildAt(0);
        preview(view);
        swipe.next = false;
        view.finishSwipe(-600, 0);
        assertSame(icon, view.list().getChildAt(0));
        assertTrue(swipe.commits.isEmpty());
        assertEquals(2, view.getChildCount());
    }

    @Test
    public void neighbourIsVisibleBeforeLiftAndChangesWhenReversing() {
        Swipe swipe = new Swipe();
        AppsVerticalView view = view(swipe);
        long start = SystemClock.uptimeMillis();
        view.dispatchTouchEvent(MotionEvent.obtain(start, start, MotionEvent.ACTION_DOWN, 500, 700, 0));
        for (int direction : new int[]{1, -1}) {
            view.dispatchTouchEvent(MotionEvent.obtain(start, start + (direction == 1 ? 50 : 100),
                    MotionEvent.ACTION_MOVE, 500 - direction * 200, 700, 0));
            layout(view);
            ViewGroup neighbour = (ViewGroup) view.getChildAt(1);
            assertEquals(direction * 800f, neighbour.getTranslationX(), 0f);
            assertEquals(direction == 1 ? "Next" : "Previous", ((TextView) neighbour.getChildAt(0)).getText());
            assertTrue(swipe.commits.isEmpty());
        }
        view.dispatchTouchEvent(MotionEvent.obtain(start, start + 130, MotionEvent.ACTION_CANCEL, 700, 700, 0));
        assertEquals(2, view.getChildCount());
        assertEquals(0f, view.getChildAt(0).getTranslationX(), 0f);
    }

    @Test
    public void attachedGridsSettleTogetherAndTheOldGridIsReleased() {
        Swipe swipe = new Swipe();
        AppsVerticalView view = view(swipe);
        org.robolectric.android.controller.ActivityController<android.app.Activity> controller =
                org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup();
        try {
            controller.get().setContentView(view);
            org.robolectric.shadows.ShadowLooper.idleMainLooper();
            int w = view.getWidth();
            View old = view.list();
            drag(view, .8f * w, 80, .2f * w, 80, 450);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                    .idleFor(java.time.Duration.ofMillis(350));
            assertEquals(1, swipe.commits.size());
            assertTrue(old.getParent() == null);
            assertEquals(1, view.itemCount());
            assertEquals(2, view.getChildCount());
            assertEquals(0f, view.getChildAt(0).getTranslationX(), 0f);
        } finally {
            controller.pause().stop().destroy();
        }
    }

    @Test
    public void aSecondGestureDoesNotRollBackACommittedSwipe() {
        Swipe swipe = new Swipe();
        AppsVerticalView view = view(swipe);
        org.robolectric.android.controller.ActivityController<android.app.Activity> controller =
                org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup();
        try {
            controller.get().setContentView(view);
            org.robolectric.shadows.ShadowLooper.idleMainLooper();
            int w = view.getWidth();
            drag(view, .8f * w, 80, .2f * w, 80, 450);
            drag(view, .2f * w, 80, .8f * w, 80, 450);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                    .idleFor(java.time.Duration.ofMillis(350));
            assertEquals(java.util.Arrays.asList(1, -1), swipe.commits);
            assertEquals(2, view.getChildCount());
            assertEquals("Previous", ((TextView) view.list().getChildAt(0)).getText());
        } finally {
            controller.pause().stop().destroy();
        }
    }

    @Test
    public void aLongSwipeToTheLeftGoesToTheNextTabAndTheListFollowedTheFinger() {
        Swipe swipe = new Swipe();
        AppsVerticalView view = view(swipe);
        drag(view, 800f, 700f, 400f, 710f, 800);
        assertEquals(1, swipe.commits.size());
        assertEquals(1, (int) swipe.commits.get(0));
        assertFalse(swipe.progress.isEmpty());
        assertTrue("the list followed the finger to the left", swipe.progress.get(swipe.progress.size() - 1) < -0.3f);
    }

    @Test
    public void aLongSwipeToTheRightGoesToThePreviousTab() {
        Swipe swipe = new Swipe();
        AppsVerticalView view = view(swipe);
        drag(view, 200f, 700f, 700f, 690f, 800);
        assertEquals(1, swipe.commits.size());
        assertEquals(-1, (int) swipe.commits.get(0));
    }

    @Test
    public void aShortSlowSwipeGoesBack() {
        Swipe swipe = new Swipe();
        AppsVerticalView view = view(swipe);
        drag(view, 600f, 700f, 450f, 705f, 1200);
        assertTrue(swipe.commits.isEmpty());
        assertEquals(1, swipe.cancels);
    }

    @Test
    public void aFastShortFlingChangesTheTab() {
        Swipe swipe = new Swipe();
        AppsVerticalView view = view(swipe);
        drag(view, 600f, 700f, 520f, 702f, 60);
        assertEquals(1, swipe.commits.size());
        assertEquals(1, (int) swipe.commits.get(0));
    }

    @Test
    public void nothingChangesPastTheLastTab() {
        Swipe swipe = new Swipe();
        swipe.next = false;
        AppsVerticalView view = view(swipe);
        drag(view, 800f, 700f, 300f, 700f, 400);
        assertTrue(swipe.commits.isEmpty());
        assertEquals(1, swipe.cancels);
    }

    @Test
    public void aVerticalDragIsTheListsOwn() {
        Swipe swipe = new Swipe();
        AppsVerticalView view = view(swipe);
        drag(view, 500f, 1000f, 520f, 300f, 300);
        assertTrue(swipe.commits.isEmpty());
        assertTrue(swipe.progress.isEmpty());
    }

    @Test
    public void withoutAStripNothingIsIntercepted() {
        Swipe swipe = new Swipe();
        swipe.can = false;
        AppsVerticalView view = view(swipe);
        drag(view, 800f, 700f, 200f, 700f, 400);
        assertTrue(swipe.commits.isEmpty());
        assertTrue(swipe.progress.isEmpty());
    }
}
