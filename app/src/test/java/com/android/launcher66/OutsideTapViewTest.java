package com.android.launcher66;

import static android.view.MotionEvent.ACTION_CANCEL;
import static android.view.MotionEvent.ACTION_DOWN;
import static android.view.MotionEvent.ACTION_MOVE;
import static android.view.MotionEvent.ACTION_UP;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.PopupWindow;

import com.android.launcher66.settings.Keys;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/**
 * A touch beside the item menu or a resize frame, on the home screen's DragLayer and on a bar's window: a single tap only
 * closes them (its views get a cancel for its finger up), a swipe or a long press reaches the views as it is, and a long
 * press on the item whose menu the touch closed is known to the launcher (the owner, 2026-12-19, evening; OutsideTap).
 * An open folder is the frame of the touch (the owner, 2026-12-19, night): beside it the folder closes and the touch goes
 * on the same way, on it the folder stays and only the menu closes.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class OutsideTapViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    /** A launcher whose item menu is open until a touch closes it. */
    public static class Home extends Launcher {
        boolean menuOpen;
        View menuItem;
        int drawerStarts;
        int barStarts;

        @Override boolean isItemMenuShowing() { return menuOpen; }
        @Override boolean beginAllAppsDrag(float y, long time) { drawerStarts++; return true; }
        @Override void dragAllApps(int action, float y, long time) { }
        @Override boolean statusBarHiddenBySetting() { return true; }
        @Override boolean followStatusBarDown(float y, long time) { barStarts++; return true; }
        @Override void followStatusBar(int action, float y, long time) { }

        @Override
        boolean closeItemMenuForTouch(long downTime) {
            boolean was = menuOpen;
            menuOpen = false;
            return was;
        }

        @Override
        View itemMenuItemForTouch(long downTime) {
            return menuOpen ? menuItem : null;
        }

        @Override
        boolean touchDownOutsideHome(long downTime, float rawX, float rawY) {
            return closeItemMenuForTouch(downTime);
        }

        /** As the launcher's, without its animation and its icon: the folder is marked closed and taken away. */
        @Override
        public void closeFolder() {
            Folder folder = mWorkspace.getOpenFolder();
            if (folder != null) {
                folder.getInfo().opened = false;
                mDragLayer.removeView(folder);
            }
        }
    }

    private Home home;
    private DragLayer layer;
    private final List<Integer> seen = new ArrayList<>();
    private View under;

    @Before
    public void setup() {
        home = Robolectric.buildActivity(Home.class).get();
        LauncherAppState.setApplicationContext(home);
        LauncherAppState.getInstance().initDynamicGrid(home, 800, 1200, 800, 1200, 800, 1200);
        home.mPrefs = HomePrefs.of(home);
        home.mPrefs.edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.SWIPE_UP_APP_DRAWER, true)
                .putBoolean(Keys.SWIPE_DOWN_NOTIFICATIONS, true).apply();
        DragController controller = new DragController(home);
        ReflectionHelpers.setField(home, "mDragController", controller);
        layer = home.mDragLayer = new DragLayer(home, null);
        layer.setup(home, controller);
        Workspace workspace = home.mWorkspace = new Workspace(home, null);
        ReflectionHelpers.setField(workspace, "mDragController", controller);
        layer.addView(workspace);
        under = recorder();
        layer.addView(under);
        layout(layer, 800, 1200);
        ReflectionHelpers.setStaticField(Launcher.class, "mLauncher", home);
    }

    @After
    public void forget() {
        ReflectionHelpers.setStaticField(Launcher.class, "mLauncher", null);
    }

    private View recorder() {
        View view = new View(home);
        view.setOnTouchListener((v, event) -> {
            seen.add(event.getActionMasked());
            return true;
        });
        return view;
    }

    private static void layout(View view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, height);
    }

    private static void send(View window, int action, long dt, float x, float y) {
        MotionEvent event = MotionEvent.obtain(1000, 1000 + dt, action, x, y, 0);
        try {
            window.dispatchTouchEvent(event);
        } finally {
            event.recycle();
        }
    }

    private static long longPress() {
        return ViewConfiguration.getLongPressTimeout();
    }

    @Test
    public void aTapBesideTheMenuOnlyClosesIt() {
        home.menuOpen = true;
        send(layer, ACTION_DOWN, 0, 400, 600);
        assertFalse("closed at the finger down", home.menuOpen);
        send(layer, ACTION_UP, 80, 401, 600);
        assertEquals("the views saw no tap", List.of(ACTION_DOWN, ACTION_CANCEL), seen);
    }

    @Test
    public void aSwipeBesideTheMenuGoesOn() {
        home.menuOpen = true;
        send(layer, ACTION_DOWN, 0, 400, 600);
        send(layer, ACTION_MOVE, 30, 400, 450);
        send(layer, ACTION_UP, 60, 400, 300);
        assertEquals(List.of(ACTION_DOWN, ACTION_MOVE, ACTION_UP), seen);
    }

    @Test
    public void aLongPressBesideTheMenuGoesOn() {
        home.menuOpen = true;
        send(layer, ACTION_DOWN, 0, 400, 600);
        send(layer, ACTION_UP, longPress() + 50, 400, 600);
        assertEquals(List.of(ACTION_DOWN, ACTION_UP), seen);
    }

    @Test
    public void withNothingToCloseATapIsATap() {
        send(layer, ACTION_DOWN, 0, 400, 600);
        send(layer, ACTION_UP, 80, 400, 600);
        assertEquals(List.of(ACTION_DOWN, ACTION_UP), seen);
    }

    @Test
    public void theLauncherKnowsWhoseMenuTheFingerClosed() {
        // A long press on that item picks it up (Launcher.onLongClick) instead of opening its menu again
        View widget = new View(home);
        home.menuItem = widget;
        home.menuOpen = true;
        send(layer, ACTION_DOWN, 0, 400, 600);
        assertTrue(layer.touchClosedMenuOf(widget));
        assertFalse(layer.touchClosedMenuOf(under));
        send(layer, ACTION_UP, longPress() + 50, 400, 600);
        assertFalse("not after the finger is up", layer.touchClosedMenuOf(widget));
    }

    private BarSwipeFrame bar(List<Integer> paging) {
        return new BarSwipeFrame(home.mWorkspace, new BarSwipeFrame.Host() {
            @Override public boolean feed(MotionEvent e) {
                return false;
            }
            @Override public boolean isPaging() {
                return false;
            }
            @Override public void onTouchStarted() {
            }
            @Override public void onPagingStarted() {
            }
            @Override public void onTouchEnded() {
                paging.add(-1);
            }
        });
    }

    @Test
    public void aBarTapBesideTheMenuOnlyClosesItAndASwipeGoesOn() {
        List<Integer> ends = new ArrayList<>();
        BarSwipeFrame bar = bar(ends);
        bar.addView(recorder());
        layout(bar, 800, 120);

        home.menuOpen = true;
        send(bar, ACTION_DOWN, 0, 300, 60);
        assertFalse(home.menuOpen);
        send(bar, ACTION_UP, 80, 300, 60);
        assertEquals("the bar's button saw no tap", List.of(ACTION_DOWN, ACTION_CANCEL), seen);
        assertEquals("the gesture ended once", List.of(-1), ends);

        seen.clear();
        home.menuOpen = true;
        send(bar, ACTION_DOWN, 0, 300, 60);
        send(bar, ACTION_MOVE, 30, 450, 60);
        send(bar, ACTION_UP, 60, 600, 60);
        assertFalse(seen.contains(ACTION_CANCEL));
        assertEquals(ACTION_UP, (int) seen.get(seen.size() - 1));
    }

    /** An open folder of the home screen, at 200..600 x 200..600 of the layer, over the views. */
    private Folder openFolder() {
        Folder folder = Folder.fromXml(home);
        FolderInfo info = new FolderInfo();
        info.opened = true;
        ReflectionHelpers.setField(folder, "mInfo", info);
        DragLayer.LayoutParams params = new DragLayer.LayoutParams(400, 400);
        params.customPosition = true;
        params.x = 200;
        params.y = 200;
        layer.addView(folder, params);
        // Placed with the size a measure would give, not measured: its cells are not bound here, and the touch only
        // asks where it is
        ReflectionHelpers.setField(View.class, folder, "mMeasuredWidth", 400);
        ReflectionHelpers.setField(View.class, folder, "mMeasuredHeight", 400);
        folder.layout(200, 200, 600, 600);
        // Opened: the scale its opening animation ends at
        folder.setScaleX(1);
        folder.setScaleY(1);
        assertNotNull(home.mWorkspace.getOpenFolder());
        return folder;
    }

    private View homeWindow() {
        View window = new View(home);
        window.setOnTouchListener((v, event) ->
                home.mWorkspace.homeGestures().dispatch(event, layer::dispatchTouchEvent));
        return window;
    }

    private void swipe(View window, int from, int to) {
        send(window, ACTION_DOWN, 0, 400, from);
        send(window, ACTION_MOVE, 30, 400, (from + to) / 2f);
        send(window, ACTION_UP, 80, 400, to);
    }

    @Test
    public void swipingBesideTheFolderStartsTheDrawerOrTheBarOnTheSameTouch() {
        for (boolean menu : new boolean[]{false, true}) {
            Folder folder = openFolder();
            home.menuOpen = menu;
            swipe(homeWindow(), 1000, 700);
            assertFalse(home.menuOpen);
            assertNull(folder.getParent());
            assertEquals(menu ? 2 : 1, home.drawerStarts);
            folder = openFolder();
            home.menuOpen = menu;
            swipe(homeWindow(), 700, 1000);
            assertNull(folder.getParent());
            assertEquals(menu ? 2 : 1, home.barStarts);
        }
    }

    @Test
    public void theMirrorAlsoObservesTheWholeSwipeAndLeavesInsideTouchesAlone() {
        Folder folder = openFolder();
        View mirror = new FolderOverlayWindow.Mirror(home, layer, folder, new FolderOverlayWindow(home, folder));
        home.menuOpen = true;
        swipe(mirror, 400, 100);
        assertFalse(home.menuOpen);
        assertNotNull(folder.getParent());
        assertEquals(0, home.drawerStarts);
        swipe(mirror, 1000, 700);
        assertNull(folder.getParent());
        assertEquals(1, home.drawerStarts);
        assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL), seen);
    }

    @Test
    public void endingNameEditingDoesNotStartASwipe() throws Exception {
        Folder folder = openFolder();
        ReflectionHelpers.setField(folder, "mIsEditingName", true);
        try {
            swipe(homeWindow(), 1000, 700);
            assertFalse(folder.isEditingName());
            assertNotNull(folder.getParent());
            assertEquals(0, home.drawerStarts);
        } finally {
            // Ending the edit queues a real provider write. Close its database behind that write
            // before Robolectric discards the provider and StrictMode reports it in a later test.
            FutureTask<Void> close = new FutureTask<>(() -> {
                LauncherProvider provider = LauncherAppState.getLauncherProvider();
                if (provider != null) {
                    android.database.sqlite.SQLiteOpenHelper db = ReflectionHelpers.getField(provider, "mOpenHelper");
                    db.close();
                }
                return null;
            });
            LauncherModel.runOnWorkerThread(close);
            close.get(10, TimeUnit.SECONDS);
        }
    }

    private PopupWindow more(Folder folder) {
        folder.findViewById(R.id.folder_more).performClick();
        PopupWindow popup = ReflectionHelpers.getField(folder, "mAppsMenu");
        assertTrue(popup.isShowing());
        assertFalse(popup.isFocusable());
        assertTrue(popup.isOutsideTouchable());
        return popup;
    }

    @Test
    public void theMorePopupCanHearTheOutsideTouchBeforeTheFolder() {
        Folder folder = openFolder();
        List<Integer> inside = new ArrayList<>();
        folder.setOnTouchListener((v, event) -> { inside.add(event.getActionMasked()); return true; });
        PopupWindow popup = more(folder);
        send(popup.getContentView().getRootView(), MotionEvent.ACTION_OUTSIDE, 0, 0, 0);
        assertFalse(popup.isShowing());
        send(layer, ACTION_DOWN, 0, 400, 400);
        send(layer, ACTION_UP, 80, 400, 400);
        assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL), inside);
        assertNotNull(folder.getParent());
        popup = more(folder);
        send(layer, ACTION_DOWN, 0, 400, 1000);
        send(layer, ACTION_UP, 80, 400, 1000);
        assertFalse(popup.isShowing());
        assertNull(folder.getParent());
        assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL), seen);
    }

    @Test
    public void moreLeavesBackAndVerticalSwipesWithHome() {
        Folder folder = openFolder();
        PopupWindow popup = more(folder);
        assertTrue(layer.closeFolderMenu(-1));
        assertFalse(popup.isShowing());
        assertNotNull(folder.getParent());
        popup = more(folder);
        swipe(homeWindow(), 1000, 700);
        assertFalse(popup.isShowing());
        assertNull(folder.getParent());
        assertEquals(1, home.drawerStarts);
        folder = openFolder();
        popup = more(folder);
        swipe(homeWindow(), 700, 1000);
        assertFalse(popup.isShowing());
        assertNull(folder.getParent());
        assertEquals(1, home.barStarts);
    }

    @Test
    public void aTapBesideAnOpenFolderOnlyClosesIt() {
        Folder folder = openFolder();
        send(layer, ACTION_DOWN, 0, 400, 1000);
        assertNull("closed at the finger down", folder.getParent());
        send(layer, ACTION_UP, 80, 401, 1000);
        assertEquals("the views under it saw no tap", List.of(ACTION_DOWN, ACTION_CANCEL), seen);
    }

    @Test
    public void aSwipeBesideAnOpenFolderClosesItAndGoesOn() {
        Folder folder = openFolder();
        send(layer, ACTION_DOWN, 0, 400, 1000);
        assertNull(folder.getParent());
        send(layer, ACTION_MOVE, 30, 400, 850);
        send(layer, ACTION_UP, 60, 400, 700);
        assertEquals("the page moves at once", List.of(ACTION_DOWN, ACTION_MOVE, ACTION_UP), seen);
    }

    @Test
    public void aLongPressBesideAnOpenFolderClosesItAndGoesOn() {
        Folder folder = openFolder();
        send(layer, ACTION_DOWN, 0, 400, 1000);
        send(layer, ACTION_UP, longPress() + 50, 400, 1000);
        assertNull(folder.getParent());
        assertEquals(List.of(ACTION_DOWN, ACTION_UP), seen);
    }

    @Test
    public void aTouchOnTheFolderWithTheMenuOpenClosesOnlyTheMenu() {
        Folder folder = openFolder();
        View icon = new View(home);
        home.menuItem = icon;
        home.menuOpen = true;
        send(layer, ACTION_DOWN, 0, 400, 400);
        assertFalse("the menu closes", home.menuOpen);
        assertNotNull("the folder stays", folder.getParent());
        // A long press of this touch on the icon whose menu it closed picks the icon up (Folder.onLongClick)
        assertTrue(layer.touchClosedMenuOf(icon));
        send(layer, ACTION_UP, 80, 400, 400);
        assertNotNull(folder.getParent());
        assertTrue("nothing under the folder saw it", seen.isEmpty());
    }

    @Test
    public void aTapBesideTheFolderWithTheMenuOpenClosesBoth() {
        Folder folder = openFolder();
        home.menuItem = new View(home);
        home.menuOpen = true;
        send(layer, ACTION_DOWN, 0, 400, 1000);
        assertFalse(home.menuOpen);
        assertNull(folder.getParent());
        send(layer, ACTION_UP, 80, 400, 1000);
        assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL), seen);
    }
}
