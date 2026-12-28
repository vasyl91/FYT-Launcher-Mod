package com.android.launcher66;

import static android.view.MotionEvent.ACTION_CANCEL;
import static android.view.MotionEvent.ACTION_DOWN;
import static android.view.MotionEvent.ACTION_MOVE;
import static android.view.MotionEvent.ACTION_POINTER_DOWN;
import static android.view.MotionEvent.ACTION_POINTER_UP;
import static android.view.MotionEvent.ACTION_UP;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.util.ReflectionHelpers.getStaticField;
import static org.robolectric.util.ReflectionHelpers.setField;
import static org.robolectric.util.ReflectionHelpers.setStaticField;

import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.LauncherApps;
import android.os.Looper;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.SettingsActivity;
import com.syu.car.CarStates;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLauncherApps;
import org.robolectric.shadows.ShadowPackageManager;
import org.robolectric.shadows.ShadowToast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** A gesture of the home screen does what "Gestures and input" says: once, and nothing else gets its touch. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class,
        shadows = {LauncherStrictMode.Screens.class, ShadowPublishedShortcuts.class})
public class HomeGestureActionsViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private final List<String> done = new ArrayList<>();
    private final List<Integer> child = new ArrayList<>();
    private Home home;
    private Pages pages;

    public static class Home extends Launcher {
        List<String> done;
        boolean barHidden;
        Intent started;
        @Override public void onClickAllAppsButton() { done.add("drawer"); }
        @Override public void onClickSettingsButton(View v) { done.add("settings"); }
        @Override public boolean startActivitySafely(View v, Intent intent, Object tag) { started = intent; return false; }
        @Override boolean beginAllAppsDrag(float y, long time) { done.add("drawer follows"); return true; }
        @Override void dragAllApps(int action, float y, long time) { }
        @Override boolean statusBarHiddenBySetting() { return barHidden; }
        @Override boolean toggleStatusBarPeek(String why) { done.add("status bar"); return barHidden; }
        @Override boolean followStatusBarDown(float y, long time) { done.add("bar follows"); return true; }
        @Override void followStatusBar(int action, float y, long time) { }
        @Override void hideHotseat(boolean animated, boolean hide) { }
        @Override public boolean isDraggingEnabled() { return true; }
        @Override public boolean isWorkspaceLocked() { return false; }
    }

    private static final class Pages extends Workspace {
        private final List<String> done;
        private int count;
        Pages(Home home) { super(home, null); done = home.done; }
        @Override int getPageCount() { return count; }
        @Override void moveToDefaultScreen(boolean animate) { done.add("default page"); }
        @Override boolean moveToPage(int number) { done.add("page " + number); return number < 3; }
        @Override public boolean enterOverviewMode() { done.add("overview"); return true; }
        @Override boolean toggleAutoHideBar(long since) { done.add("dock " + since); return true; }
        @Override public boolean performHapticFeedback(int constant, int flags) { done.add("haptic"); return true; }
    }

    @Before public void setup() {
        ShadowPublishedShortcuts.reset();
        home = Robolectric.buildActivity(Home.class).get();
        home.done = done;
        LauncherAppState.setApplicationContext(home);
        LauncherAppState.getInstance().initDynamicGrid(home, 800, 1200, 800, 1200, 800, 1200);
        home.mPrefs = HomePrefs.of(home);
        home.mPrefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).apply();
        setField(home, "mDragController", new DragController(home));
        home.mDragLayer = new DragLayer(home, null);
        home.mDragLayer.setup(home, home.getDragController());
        home.mWorkspace = pages = new Pages(home);
        pages.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY));
        pages.layout(0, 0, 800, 1200);
    }

    private void choose(GestureInput input, GestureChoice choice) {
        home.mPrefs.edit().putString(input.key, choice.store()).apply();
    }

    /** @param at the places of the fingers: x and y of the first one, then of the second one */
    private void send(HomeGestures gestures, int action, long time, float... at) {
        MotionEvent.PointerProperties[] fingers = new MotionEvent.PointerProperties[at.length / 2];
        MotionEvent.PointerCoords[] places = new MotionEvent.PointerCoords[fingers.length];
        for (int i = 0; i < fingers.length; i++) {
            fingers[i] = new MotionEvent.PointerProperties();
            fingers[i].id = i;
            fingers[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            places[i] = new MotionEvent.PointerCoords();
            places[i].x = at[2 * i];
            places[i].y = at[2 * i + 1];
        }
        MotionEvent event = MotionEvent.obtain(1000, time, action, fingers.length, fingers, places, 0, 0, 1, 1, 0, 0,
                InputDevice.SOURCE_TOUCHSCREEN, 0);
        gestures.dispatch(event, e -> child.add(e.getActionMasked()));
        event.recycle();
    }

    private void send(int action, long time, float... at) {
        send(pages.homeGestures(), action, time, at);
    }

    /** From the middle of the screen; a touch of 700 px in five moves. */
    private void swipe(long time, int direction) {
        send(ACTION_DOWN, time, 400, 600);
        for (int i = 1; i <= 5; i++) send(ACTION_MOVE, time + 10L * i, 400, 600 + direction * 70f * i);
        send(ACTION_UP, time + 60, 400, 600 + direction * 350f);
    }

    @Test public void aSwipeDoesItsActionOnceAndItsTouchIsOverForTheViews() {
        for (int direction : new int[] {-1, 1}) {
            choose(direction < 0 ? GestureInput.SWIPE_UP : GestureInput.SWIPE_DOWN, GestureChoice.action(GestureAction.LAUNCHER_SETTINGS));
            swipe(1000, direction);
            assertEquals(List.of("settings"), done);
            assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL), child);
            done.clear();
            child.clear();
        }
    }

    @Test public void theActionComesWhenTheSwipeIsLongEnoughNotWhenTheFingerIsLifted() {
        choose(GestureInput.SWIPE_UP, GestureChoice.action(GestureAction.DEFAULT_PAGE));
        float enough = HomeGesture.MIN_DISTANCE_SHARE * 800;
        send(ACTION_DOWN, 1000, 400, 600);
        send(ACTION_MOVE, 1020, 400, 601 - enough);
        assertTrue(done.isEmpty());
        send(ACTION_MOVE, 1040, 400, 599 - enough);
        assertEquals(List.of("default page"), done);
        send(ACTION_UP, 1060, 400, 300);
        assertEquals(1, done.size());

        // A short one that is slow does nothing
        done.clear();
        send(ACTION_DOWN, 2000, 400, 600);
        send(ACTION_MOVE, 2200, 400, 560);
        send(ACTION_MOVE, 2400, 400, 558);
        send(ACTION_UP, 2600, 400, 558);
        assertTrue(done.isEmpty());
    }

    @Test public void onlyTheDrawerAndTheHiddenStatusBarFollowTheFinger() {
        home.barHidden = true;
        choose(GestureInput.SWIPE_UP, GestureChoice.action(GestureAction.APP_DRAWER));
        choose(GestureInput.SWIPE_DOWN, GestureChoice.action(GestureAction.NOTIFICATIONS).withHaptic(true));
        swipe(1000, -1);
        swipe(2000, 1);
        assertEquals(List.of("drawer follows", "haptic", "bar follows"), sorted("drawer follows", "haptic", "bar follows"));

        // The other way round neither is moved by the finger: the drawer opens, the status bar is the swipe down's own
        choose(GestureInput.SWIPE_DOWN, GestureChoice.action(GestureAction.APP_DRAWER));
        choose(GestureInput.SWIPE_UP, GestureChoice.action(GestureAction.TOGGLE_STATUS_BAR));
        swipe(3000, 1);
        swipe(4000, -1);
        assertEquals(List.of("drawer", "status bar"), done);
    }

    /** What was done since the last look, in the expected order when it holds the same things. */
    private List<String> sorted(String... expected) {
        List<String> seen = new ArrayList<>(done);
        done.clear();
        List<String> want = List.of(expected);
        return seen.size() == want.size() && seen.containsAll(want) ? want : seen;
    }

    /** A swipe of 300 px to a side from the middle of the screen, in five moves. */
    private void swipeAside(int direction) {
        done.clear();
        child.clear();
        send(ACTION_DOWN, 1000, 400, 600);
        for (int i = 1; i <= 5; i++) send(ACTION_MOVE, 1000 + 20L * i, 400 + direction * 60f * i, 600 + i);
        send(ACTION_UP, 1120, 400 + direction * 300f, 605);
    }

    @Test public void aSwipeToTheSideHasAnActionOnlyWhileThereIsNoPageToTurn() {
        choose(GestureInput.SWIPE_LEFT, GestureChoice.action(GestureAction.LAUNCHER_SETTINGS));
        choose(GestureInput.SWIPE_RIGHT, GestureChoice.action(GestureAction.DESKTOP_PREVIEWS));
        pages.count = 2;
        swipeAside(-1);
        assertTrue(done.isEmpty());
        assertFalse("the pages keep it", child.contains(ACTION_CANCEL));
        assertEquals(7, child.size());

        pages.count = 1;
        swipeAside(-1);
        assertEquals(List.of("settings"), done);
        assertEquals(List.of(ACTION_DOWN, ACTION_CANCEL), child);
        swipeAside(1);
        assertEquals(List.of("overview"), done);
        choose(GestureInput.SWIPE_RIGHT, GestureChoice.NONE);
        swipeAside(1);
        assertTrue(done.isEmpty());
        assertFalse(child.contains(ACTION_CANCEL));

        // A short fast one counts by its speed to the side
        done.clear();
        send(ACTION_DOWN, 1000, 400, 600);
        for (int i = 1; i <= 4; i++) send(ACTION_MOVE, 1000 + 8L * i, 400 - 15f * i, 600);
        send(ACTION_UP, 1040, 325, 600);
        assertEquals(List.of("settings"), done);
    }

    @Test public void aListUnderTheFingerThatScrollsToTheSideKeepsTheSwipe() {
        choose(GestureInput.SWIPE_LEFT, GestureChoice.action(GestureAction.LAUNCHER_SETTINGS));
        choose(GestureInput.SWIPE_RIGHT, GestureChoice.action(GestureAction.DESKTOP_PREVIEWS));
        pages.count = 1;
        View list = new View(home) {
            @Override public boolean canScrollHorizontally(int direction) { return direction > 0; }
        };
        HomeGestures bar = new HomeGestures(pages, list);
        assertEquals(HomeSwipe.Step.LEFT.bit, new HomeSwipeTarget().scrollDirections(list, 400, 600));
        for (int direction : new int[] {-1, 1}) {
            send(bar, ACTION_DOWN, 1000, 400, 600);
            send(bar, ACTION_MOVE, 1050, 400 + direction * 200, 600);
            send(bar, ACTION_UP, 1100, 400 + direction * 200, 600);
        }
        assertEquals("the list is at its start: nothing for it to do to the right", List.of("overview"), done);
    }

    @Test public void aDirectionWithoutAnActionLeavesTheTouchAlone() {
        choose(GestureInput.SWIPE_UP, GestureChoice.action(GestureAction.LAUNCHER_SETTINGS));
        swipe(1000, 1);
        assertTrue(done.isEmpty());
        assertEquals(7, child.size());
        assertFalse(child.contains(ACTION_CANCEL));
    }

    @Test public void theOptionsOfAnActionAreUsed() {
        choose(GestureInput.SWIPE_UP, GestureChoice.action(GestureAction.JUMP_TO_PAGE).withPage(2));
        swipe(1000, -1);
        assertEquals(List.of("page 2"), done);
        assertEquals(0, ShadowToast.shownToastCount());
        choose(GestureInput.SWIPE_UP, GestureChoice.action(GestureAction.JUMP_TO_PAGE).withPage(9));
        swipe(2000, -1);
        assertEquals("a page that is not there says so", home.getString(R.string.start_page_missing, 9, pages.getChildCount()),
                ShadowToast.getTextOfLatestToast());
    }

    @Test public void anAppStartsLikeItsIconAndTheLaunchersOwnSettingsHaveTheirWay() {
        choose(GestureInput.SWIPE_UP, GestureChoice.app("p.maps/p.maps.Main"));
        swipe(1000, -1);
        assertEquals(new ComponentName("p.maps", "p.maps.Main"), home.started.getComponent());
        assertEquals(Intent.ACTION_MAIN, home.started.getAction());
        assertTrue(home.started.hasCategory(Intent.CATEGORY_LAUNCHER));
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED, home.started.getFlags());
        assertTrue(done.isEmpty());

        home.started = null;
        choose(GestureInput.SWIPE_UP, GestureChoice.app(new ComponentName(home, SettingsActivity.class).flattenToString()));
        swipe(2000, -1);
        assertEquals(List.of("settings"), done);
        assertNull(home.started);
    }

    /** Lets the worker that asks the system finish, and what it posts. */
    private static void lookup() throws InterruptedException {
        CountDownLatch over = new CountDownLatch(1);
        DateWidgetActions.LOOKUP.execute(over::countDown);
        assertTrue(over.await(10, TimeUnit.SECONDS));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private void isDefault(boolean launcher) {
        ((ShadowLauncherApps) Shadows.shadowOf(home.getSystemService(LauncherApps.class))).setHasShortcutHostPermission(launcher);
    }

    @Test public void aPublishedShortcutStartsAndOneThatCannotSaysWhy() throws InterruptedException {
        isDefault(true);
        ShadowPublishedShortcuts.publish("p.drive", "scan", "Scan");
        choose(GestureInput.SWIPE_UP, GestureChoice.shortcutId("p.drive", "Scan", "scan"));
        swipe(1000, -1);
        lookup();
        assertEquals(List.of("p.drive/scan"), ShadowPublishedShortcuts.started);
        assertNull(ShadowToast.getLatestToast());

        ShadowPublishedShortcuts.published.clear();
        swipe(2000, -1);
        lookup();
        assertEquals(home.getString(R.string.shortcut_uninstalled, "Scan"), ShadowToast.getTextOfLatestToast());
        isDefault(false);
        swipe(3000, -1);
        lookup();
        assertEquals(home.getString(R.string.gesture_shortcuts_default_only), ShadowToast.getTextOfLatestToast());
        assertEquals(1, ShadowPublishedShortcuts.started.size());
    }

    @Test public void theShortcutAnAppMadeIsCheckedAtEveryStart() throws InterruptedException {
        ShadowPackageManager packages = Shadows.shadowOf(home.getPackageManager());
        ActivityInfo target = new ActivityInfo();
        target.packageName = "p.bank";
        target.name = "p.bank.Main";
        target.exported = true;
        packages.addOrUpdateActivity(target);
        // Android finds an activity by its name alone, Robolectric looks at its filters then too
        IntentFilter filter = new IntentFilter(Intent.ACTION_VIEW);
        filter.addCategory(Intent.CATEGORY_DEFAULT);
        packages.addIntentFilterForActivity(new ComponentName(target.packageName, target.name), filter);
        Intent intent = new Intent(Intent.ACTION_VIEW).setClassName("p.bank", "p.bank.Main").putExtra("to", "home");
        choose(GestureInput.SWIPE_UP, GestureChoice.shortcutIntent("p.maps", "Way home", intent.toUri(Intent.URI_INTENT_SCHEME)));
        swipe(1000, -1);
        lookup();
        assertEquals(intent.getComponent(), home.started.getComponent());
        assertEquals("home", home.started.getStringExtra("to"));

        home.started = null;
        target.exported = false;
        packages.addOrUpdateActivity(target);
        swipe(2000, -1);
        lookup();
        assertNull("the launcher may, the app of the shortcut may not", home.started);
        assertEquals(home.getString(R.string.shortcut_uninstalled, "Way home"), ShadowToast.getTextOfLatestToast());
    }

    private void tap(long down) {
        send(ACTION_DOWN, down, 400, 600);
        MotionEvent up = MotionEvent.obtain(down, down + 40, ACTION_UP, 400, 600, 0);
        send(ACTION_UP, down + 40, 400, 600);
        pages.homeGestures().onEmptyTap(up);
        pages.homeGestures().onEmptyTap(up);   // both ways a tap is reported tell of the same up
        up.recycle();
    }

    @Test public void aSwipeRightAfterATapHasAnActionOfItsOwn() {
        choose(GestureInput.SWIPE_UP, GestureChoice.action(GestureAction.DEFAULT_PAGE));
        choose(GestureInput.DOUBLE_TAP_SWIPE_UP, GestureChoice.action(GestureAction.TOGGLE_DOCK));
        tap(1000);
        swipe(1200, -1);
        assertEquals("the touches began with the tap", List.of("dock 1000"), done);
        swipe(1300, -1);
        assertEquals("the tap counts once", List.of("dock 1000", "default page"), done);
        tap(5000);
        swipe(5000 + ViewConfiguration.getDoubleTapTimeout() * 2L, -1);
        assertEquals("too late for it", List.of("dock 1000", "default page", "default page"), done);
        done.clear();

        // The other direction has none: a plain swipe, whatever came before
        choose(GestureInput.SWIPE_DOWN, GestureChoice.action(GestureAction.LAUNCHER_SETTINGS));
        tap(10000);
        swipe(10200, 1);
        assertEquals(List.of("settings"), done);
    }

    /** Two taps on a black screen, of which the first turned it on; what the unit reports comes in between. */
    private List<String> twoTapsOnABlackScreen(FytPlatform.Chipset chipset) {
        done.clear();
        choose(GestureInput.DOUBLE_TAP, GestureChoice.action(GestureAction.LAUNCHER_SETTINGS));
        Object before = getStaticField(DeviceIdentity.class, "sChipset");
        setStaticField(DeviceIdentity.class, "sChipset", chipset);
        CarStates.mBlackScreen = 1;
        try {
            tap(1000);
            CarStates.mBlackScreen = 0;
            tap(1150);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            List<String> twice = new ArrayList<>(done);
            tap(1300);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            if (twice.isEmpty()) assertEquals("the next two are a double tap", List.of("settings"), done);
            return twice;
        } finally {
            CarStates.mBlackScreen = 0;
            setStaticField(DeviceIdentity.class, "sChipset", before);
        }
    }

    @Test public void theTouchThatTurnsTheScreenOnIsNoTap() {
        assertEquals(List.of(), twoTapsOnABlackScreen(FytPlatform.Chipset.FYT_7862));
    }

    @Test public void otherUnitsCountEveryTap() {
        assertEquals(List.of("settings"), twoTapsOnABlackScreen(FytPlatform.Chipset.FYT_7870));
    }

    @Test public void aTapASwipeAndATapAreNoDoubleTap() {
        choose(GestureInput.SWIPE_UP, GestureChoice.action(GestureAction.DEFAULT_PAGE));
        choose(GestureInput.DOUBLE_TAP, GestureChoice.action(GestureAction.LAUNCHER_SETTINGS));
        tap(1000);
        swipe(1060, -1);
        tap(1150);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(List.of("default page"), done);
    }

    /** Two fingers from their places by their ways, in ten moves; the second one lands {@code later} ms after the first. */
    private void fingers(HomeGestures gestures, long later, float x1, float y1, float x2, float y2,
                         float dx1, float dy1, float dx2, float dy2) {
        done.clear();
        child.clear();
        long time = 1000 + later;
        send(gestures, ACTION_DOWN, 1000, x1, y1);
        send(gestures, ACTION_POINTER_DOWN | 1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT, time, x1, y1, x2, y2);
        for (int i = 1; i <= 10; i++) {
            float part = i / 10f;
            send(gestures, ACTION_MOVE, time + 20L * i, x1 + dx1 * part, y1 + dy1 * part, x2 + dx2 * part, y2 + dy2 * part);
        }
        send(gestures, ACTION_POINTER_UP, time + 220, x1 + dx1, y1 + dy1, x2 + dx2, y2 + dy2);
        send(gestures, ACTION_MOVE, time + 230, x2 + dx2, y2 + dy2 + 5);
        send(gestures, ACTION_UP, time + 240, x2 + dx2, y2 + dy2 + 5);
    }

    private void fingers(float dx1, float dy1, float dx2, float dy2) {
        fingers(pages.homeGestures(), 30, 350, 600, 500, 600, dx1, dy1, dx2, dy2);
    }

    @Test public void eachGestureOfTwoFingersDoesItsAction() {
        choose(GestureInput.TWO_FINGER_SWIPE_UP, GestureChoice.action(GestureAction.LAUNCHER_SETTINGS));
        choose(GestureInput.TWO_FINGER_SWIPE_DOWN, GestureChoice.action(GestureAction.DEFAULT_PAGE));
        choose(GestureInput.PINCH_IN, GestureChoice.action(GestureAction.DESKTOP_PREVIEWS));
        choose(GestureInput.PINCH_OUT, GestureChoice.action(GestureAction.APP_DRAWER));
        choose(GestureInput.ROTATE_COUNTERCLOCKWISE, GestureChoice.action(GestureAction.JUMP_TO_PAGE).withPage(1));
        choose(GestureInput.ROTATE_CLOCKWISE, GestureChoice.action(GestureAction.JUMP_TO_PAGE).withPage(2));
        fingers(0, -200, 0, -200);
        assertEquals(List.of("settings"), done);
        assertEquals("the views lose the touch at the first move and hear no more of it",
                List.of(ACTION_DOWN, ACTION_POINTER_DOWN, ACTION_CANCEL), child);
        fingers(0, 200, 0, 200);
        assertEquals(List.of("default page"), done);
        fingers(50, 0, -50, 0);
        assertEquals(List.of("overview"), done);
        fingers(-50, 0, 50, 0);
        assertEquals("nothing for a finger to move: the drawer opens", List.of("drawer"), done);
        fingers(10, 80, -10, -80);
        assertEquals(List.of("page 1"), done);
        fingers(10, -80, -10, 80);
        assertEquals(List.of("page 2"), done);
    }

    @Test public void twoFingersThatMakeNoGestureAreLeftToThePages() {
        fingers(-50, 0, 50, 0);
        assertFalse("no gesture of two has an action", child.contains(ACTION_CANCEL));
        choose(GestureInput.PINCH_OUT, GestureChoice.action(GestureAction.LAUNCHER_SETTINGS));
        fingers(-300, 0, -300, 0);
        assertFalse("together to the side they turn the page", child.contains(ACTION_CANCEL));
        assertEquals(15, child.size());
        fingers(3, 0, 0, 3);
        assertFalse("a tap of two", child.contains(ACTION_CANCEL));

        // On a bar there is one finger only
        fingers(new HomeGestures(pages, new View(home)), 30, 350, 600, 500, 600, -50, 0, 50, 0);
        assertFalse(child.contains(ACTION_CANCEL));
        assertTrue(done.isEmpty());
        fingers(-50, 0, 50, 0);
        assertEquals(List.of("settings"), done);
    }

    @Test public void theSecondFingerCountsWhileTheFirstOneRestsUpToTheLongPress() {
        choose(GestureInput.PINCH_OUT, GestureChoice.action(GestureAction.LAUNCHER_SETTINGS));
        int press = ViewConfiguration.getLongPressTimeout();
        fingers(pages.homeGestures(), press - 50, 350, 600, 500, 600, -50, 0, 50, 0);
        assertEquals(List.of("settings"), done);
        fingers(pages.homeGestures(), press, 350, 600, 500, 600, -50, 0, 50, 0);
        assertTrue("the first finger is a long press by then", done.isEmpty());

        // The first one turns the page, and another one touches the screen
        child.clear();
        send(ACTION_DOWN, 1000, 600, 600);
        send(ACTION_MOVE, 1100, 500, 600);
        send(ACTION_POINTER_DOWN | 1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT, 1110, 500, 600, 700, 600);
        send(ACTION_MOVE, 1200, 300, 600, 700, 600);
        assertTrue(done.isEmpty());
        assertFalse(child.contains(ACTION_CANCEL));
    }

    @Test public void aSwipeWaitsForASecondFingerOnlyWhileTwoHaveAnAction() {
        choose(GestureInput.SWIPE_UP, GestureChoice.action(GestureAction.APP_DRAWER));
        send(ACTION_DOWN, 1000, 400, 600);
        send(ACTION_MOVE, 1020, 400, 560);
        assertEquals(List.of("drawer follows"), done);
        send(ACTION_UP, 1060, 400, 500);

        choose(GestureInput.TWO_FINGER_SWIPE_UP, GestureChoice.action(GestureAction.LAUNCHER_SETTINGS));
        done.clear();
        send(ACTION_DOWN, 1000, 400, 600);
        send(ACTION_MOVE, 1020, 400, 560);
        assertTrue(done.isEmpty());
        send(ACTION_MOVE, 1090, 400, 540);
        assertEquals("nobody came", List.of("drawer follows"), done);
        send(ACTION_POINTER_DOWN | 1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT, 1100, 400, 530, 550, 600);
        send(ACTION_MOVE, 1200, 400, 330, 550, 400);
        assertEquals("the drawer has the touch", List.of("drawer follows"), done);
        send(ACTION_CANCEL, 1210, 400, 330, 550, 400);

        // The fingers of a quick swipe: the first one is on its way when the second one lands
        done.clear();
        send(ACTION_DOWN, 1000, 400, 600);
        send(ACTION_MOVE, 1030, 400, 560);
        send(ACTION_POINTER_DOWN | 1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT, 1040, 400, 540, 550, 600);
        send(ACTION_MOVE, 1100, 400, 420, 550, 460);
        assertEquals(List.of("settings"), done);
        send(ACTION_CANCEL, 1110, 400, 420, 550, 460);

        // One that is over before the wait is, is a swipe all the same
        done.clear();
        swipe(3000, -1);
        assertEquals(List.of("drawer follows"), done);
    }

    @Test public void aDoubleTapActsAfterItsTouchAndKnowsWhenItBegan() {
        choose(GestureInput.DOUBLE_TAP, GestureChoice.action(GestureAction.TOGGLE_DOCK));
        tap(1000);
        tap(1000 + ViewConfiguration.getDoubleTapTimeout() / 2);
        assertTrue("not while the pages are still told of the finger up", done.isEmpty());
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(List.of("dock 1000"), done);

        done.clear();
        choose(GestureInput.DOUBLE_TAP, GestureChoice.action(GestureAction.DESKTOP_PREVIEWS));
        tap(5000);
        tap(5000 + ViewConfiguration.getDoubleTapTimeout() * 3L);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue("two single taps", done.isEmpty());
        tap(5000 + ViewConfiguration.getDoubleTapTimeout() * 3L + 100);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(List.of("overview"), done);
    }
}
