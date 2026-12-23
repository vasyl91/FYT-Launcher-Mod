package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.robolectric.Shadows.shadowOf;
import static org.robolectric.util.ReflectionHelpers.getField;
import static org.robolectric.util.ReflectionHelpers.setField;
import static org.robolectric.util.ReflectionHelpers.setStaticField;

import android.content.BroadcastReceiver;
import android.content.Intent;
import android.os.Looper;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.fragment.app.FragmentController;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleRegistry;
import androidx.savedstate.SavedStateRegistryController;

import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.WakeDetection;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowSystemClock;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** The Home button's action on the launcher's own way home: the key's broadcasts, the pause, the home intent, the resume. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class,
        shadows = {LauncherStrictMode.Screens.class, HomeButtonViewTest.Checks.class})
public class HomeButtonViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private final List<String> done = new ArrayList<>();
    private Home home;
    private Pages pages;

    public static class Home extends Launcher {
        List<String> done;
        LifecycleRegistry state;
        boolean menu;
        @NonNull @Override public Lifecycle getLifecycle() { return state != null ? state : super.getLifecycle(); }
        @Override public void onClickSettingsButton(View v) { done.add("settings"); }
        @Override public void onClickAllAppsButton() { done.add("drawer"); mState = State.APPS_CUSTOMIZE; }
        @Override public void showWorkspace(boolean animated) { mState = State.WORKSPACE; }
        @Override public void showHotseat(boolean animated, boolean hide) { }
        @Override boolean isItemMenuShowing() { return menu; }
        @Override void closeItemMenu() { menu = false; }
    }

    private static final class Pages extends Workspace {
        private final List<String> done;
        private int page;
        private boolean bar;
        Pages(Home home) { super(home, null); done = home.done; }
        @Override int getNextPage() { return page; }
        @Override public int getCurrentPage() { return page; }
        @Override void moveToDefaultScreen(boolean animate) { if (page != 0) done.add("start page"); page = 0; }
        @Override public boolean enterOverviewMode() { done.add("overview"); return true; }
        @Override boolean autoHideBarShown() { return bar; }
        @Override public void hideAutoHideBarIfShown(String why) { bar = false; }
        @Override boolean toggleAutoHideBar(long since) { done.add("dock"); return true; }
        @Override public boolean performHapticFeedback(int constant, int flags) { done.add("haptic"); return true; }
    }

    /** What the launcher checks after a press has tests of its own. */
    @Implements(value = HomeLayoutRecovery.class, isInAndroidSdk = false)
    public static class Checks {
        @Implementation protected void check(String reason, boolean wantsWorkspace) { }
        @Implementation protected boolean refreshWorkspaceAfterHome() { return true; }
    }

    @Before public void setup() {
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
        home.mWorkspaceLoading = false;
        home.mHasFocus = true;
        // Enough of a created activity for a pause
        SavedStateRegistryController saved = getField(home, "savedStateRegistryController");
        saved.performRestore(null);
        FragmentController fragments = getField(home, "mFragments");
        fragments.attachHost(null);
        home.state = LifecycleRegistry.createUnsafe(home);
        home.state.setCurrentState(Lifecycle.State.RESUMED);
        Launcher.mLauncher = home;
        ShadowSystemClock.advanceBy(Duration.ofSeconds(60));
        choose(GestureChoice.action(GestureAction.LAUNCHER_SETTINGS));
    }

    @After public void reset() {
        Launcher.mLauncher = null;
        setStaticField(DeviceIdentity.class, "sChipset", null);
        setStaticField(WakeDetection.class, "sAsleep", false);
    }

    private void choose(GestureChoice choice) {
        home.mPrefs.edit().putString(GestureInput.HOME_BUTTON.key, choice.store()).apply();
    }

    private void broadcast(String receiver) {
        BroadcastReceiver to = getField(home, receiver);
        to.onReceive(home, new Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)
                .putExtra(Keys.SYSTEM_DIALOG_REASON_KEY, Keys.SYSTEM_DIALOG_REASON_HOME_KEY));
        pass(20);
    }

    private void key() {
        broadcast("mReceiver");
        broadcast("mCloseSystemDialogsReceiver");
    }

    /** As the system does it to the activity in front, in one message: a pause, the intent, the resume. */
    private void intent() {
        home.onPause();
        int before = done.size();
        home.onNewIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
        List<String> onTheWay = new ArrayList<>(done.subList(before, done.size()));
        onTheWay.remove("start page");
        assertEquals("the action waits until the launcher is back", List.of(), onTheWay);
        pass(20);
    }

    private static void pass(long ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    /** What the presses since the last look did. */
    private List<String> did() {
        pass(2000);
        List<String> did = List.copyOf(done);
        done.clear();
        return did;
    }

    @Test public void aPressOnTheStartPageHasItsActionOnceInAnyOrderOfItsSignals() {
        key();
        assertEquals("the intent brings it", List.of(), List.copyOf(done));
        intent();
        assertEquals(List.of("settings"), did());
        intent();
        key();
        assertEquals(List.of("settings"), did());
        intent();
        assertEquals(List.of("settings"), did());
    }

    @Test public void fromAnotherPageTheFirstPressGoesToTheStartPage() {
        pages.page = 2;
        key();
        intent();
        assertEquals(List.of("start page"), did());
        key();
        intent();
        assertEquals(List.of("settings"), did());

        // Two quick ones
        pages.page = 1;
        intent();
        pass(300);
        intent();
        assertEquals(List.of("start page", "settings"), did());
    }

    @Test public void withTheSwitchOffEveryPageHasTheActionAndStays() {
        home.mPrefs.edit().putBoolean(Keys.HOME_START_PAGE_FIRST, false).apply();
        pages.page = 2;
        key();
        intent();
        assertEquals(List.of("settings"), did());
        intent();
        key();
        assertEquals(List.of("settings"), did());
        assertEquals(2, pages.page);
    }

    @Test public void aPressThatClosesSomethingOrBringsTheLauncherHasNoAction() {
        home.menu = true;
        key();
        intent();
        assertEquals("the menu", List.of(), did());
        home.menu = true;
        intent();
        assertEquals("the pause closes it, but looks first", List.of(), did());
        home.mState = Launcher.State.APPS_CUSTOMIZE;
        intent();
        assertEquals("the drawer", List.of(), did());
        home.mHasFocus = false;
        key();
        intent();
        assertEquals("the notifications over it", List.of(), did());

        // From an app: the launcher was paused long before, and its task comes to the front
        home.state.setCurrentState(Lifecycle.State.CREATED);
        key();
        home.onNewIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT));
        home.state.setCurrentState(Lifecycle.State.RESUMED);
        home.mHasFocus = true;
        assertEquals(List.of(), did());
        intent();
        assertEquals("the next press is on the home screen", List.of("settings"), did());
    }

    @Test public void theActionIsSkippedOnceSomethingElseIsInFront() {
        choose(GestureChoice.action(GestureAction.NOTIFICATIONS).withHaptic(true));
        intent();
        assertEquals("the system still closes its panels", List.of(), List.copyOf(done));
        pass(200);
        assertEquals(List.of(), List.copyOf(done));
        home.state.setCurrentState(Lifecycle.State.STARTED);
        assertEquals(List.of(), did());
        home.state.setCurrentState(Lifecycle.State.RESUMED);
        intent();
        assertEquals(List.of("haptic"), did());
    }

    @Test public void aSecondIntentOfTheSamePressLeavesOpenWhatTheActionOpened() {
        choose(GestureChoice.action(GestureAction.APP_DRAWER));
        intent();
        assertEquals(List.of("drawer"), List.copyOf(done));
        intent();
        assertEquals(Launcher.State.APPS_CUSTOMIZE, home.mState);
        assertEquals(List.of("drawer"), did());
        intent();
        assertEquals("the next press closes it", Launcher.State.WORKSPACE, home.mState);
        assertEquals(List.of(), did());
    }

    @Test public void theBarThatThePressPutsAwayDoesNotComeBack() {
        choose(GestureChoice.action(GestureAction.TOGGLE_DOCK));
        pages.bar = true;
        key();
        pages.bar = false;
        intent();
        assertEquals(List.of(), did());
        intent();
        assertEquals(List.of("dock"), did());
        pages.bar = true;
        intent();
        assertEquals("the pause puts it away", List.of(), did());
    }

    @Test public void theUnitsOwnPressesAndTheFirstSecondsAfterABootHaveNone() {
        setStaticField(DeviceIdentity.class, "sChipset", FytPlatform.Chipset.FYT_7862);
        intent();
        assertEquals(List.of("settings"), did());
        setStaticField(WakeDetection.class, "sAsleep", true);
        key();
        intent();
        assertEquals(List.of(), did());
        setStaticField(DeviceIdentity.class, "sChipset", FytPlatform.Chipset.NOT_FYT);
        intent();
        assertEquals("a phone's screen may be off for its own reasons", List.of("settings"), did());
    }

    @Test public void withoutAnActionOrPagesNothingIsAsked() {
        choose(GestureChoice.NONE);
        pages.page = 1;
        key();
        intent();
        assertEquals("as ever", List.of("start page"), did());
        choose(GestureChoice.action(GestureAction.LAUNCHER_SETTINGS));
        home.mWorkspaceLoading = true;
        intent();
        assertEquals(List.of(), did());
        assertNull(getField(home, "mHomeButton"));
        home.mWorkspaceLoading = false;
        home.mPrefs.edit().putBoolean(Keys.USER_LAYOUT, false).apply();
        intent();
        assertEquals("the stock layout has none", List.of(), did());
        assertNull(getField(home, "mHomeButton"));
        home.mPrefs.edit().putBoolean(Keys.USER_LAYOUT, true).apply();
        intent();
        assertNotNull(getField(home, "mHomeButton"));
        assertEquals(List.of("settings"), did());
    }
}
