package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;

import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.ThemeAccent;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** The back button of the settings' title bars (the owner, 2026-12-22; the rules are SettingsBackButton's). */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "w1333dp-h800dp-land-hdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SettingsBackButtonViewTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private ActivityController<SettingsActivity> controller;
    private SettingsActivity activity;

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static SharedPreferences prefs() {
        return PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
    }

    @Before
    public void open() {
        prefs().edit().putBoolean(Keys.USER_LAYOUT, true).putBoolean("show_status_bar", false).apply();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        activity = controller.get();
        idle();
    }

    @After
    public void close() {
        controller.pause().stop().destroy();
    }

    private Fragment page() {
        return activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    private SettingsBackButton button() {
        return page().requireView().findViewById(R.id.settings_back);
    }

    private void show(Fragment page) {
        activity.getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, page).addToBackStack(null).commit();
        idle();
    }

    @Test
    public void itIsThereWhileTheUserHidesTheBarAndFollowsTheSwitchAtOnce() {
        assertEquals(View.VISIBLE, button().getVisibility());
        prefs().edit().putBoolean("show_status_bar", true).apply();
        idle();
        assertEquals(View.GONE, button().getVisibility());
        prefs().edit().putBoolean("show_status_bar", false).apply();
        idle();
        assertEquals(View.VISIBLE, button().getVisibility());
        prefs().edit().putBoolean(Keys.USER_LAYOUT, false).apply();
        idle();
        assertEquals("the stock layout shows the bar", View.GONE, button().getVisibility());
    }

    @Test
    public void itGoesWhileTheHiddenBarIsShownForAWhileAndThePageDoesNotMove() {
        TextView title = page().requireView().findViewById(R.id.layout_settings_title);
        int width = title.getWidth();
        int height = ((View) title.getParent()).getHeight();
        activity.statusBar().peek().peek("test");
        idle();
        assertTrue(activity.statusBar().peek().peeking());
        assertEquals(View.INVISIBLE, button().getVisibility());
        assertEquals(width, title.getWidth());
        activity.statusBar().peek().hidePeek("test");
        idle();
        assertEquals(View.VISIBLE, button().getVisibility());

        prefs().edit().putBoolean("show_status_bar", true).apply();
        idle();
        assertTrue("the title has the whole bar", title.getWidth() > width);
        assertEquals("the title bar is as high without the button", height, ((View) title.getParent()).getHeight());
    }

    /** Every screen of the settings with a title has it, at the end of the title and level with it. */
    @Test
    public void everyTitleBarHasIt() {
        Fragment[] pages = {new BarOrderFragment(), new DrawerTabsFragment(), new DrawerFoldersFragment(),
                new HomeDateFragment(), new BarDateFragment(), new BarMusicFragment(), new MusicWidgetFragment(), new RadioWidgetFragment(),
                new NotificationBadgesFragment(), new CanbusGuide(), new SpotifyGuide(), new SettingsFragmentSecond()};
        int[] titles = {R.id.layout_settings_title, R.id.bar_order_title, R.id.drawer_settings_title};
        checkPlace("the first list", page().requireView().findViewById(R.id.layout_settings_title));
        for (Fragment page : pages) {
            show(page);
            String name = page.getClass().getSimpleName();
            TextView title = null;
            for (int id : titles) {
                if (title == null) title = page.requireView().findViewById(id);
            }
            assertNotNull(name, title);
            checkPlace(name, title);
        }
    }

    private void checkPlace(String name, TextView title) {
        SettingsBackButton button = button();
        assertNotNull(name, button);
        assertEquals(name, View.VISIBLE, button.getVisibility());
        assertTrue(name, button.hasOnClickListeners());
        assertEquals(name, activity.getString(R.string.settings_back), button.getContentDescription());
        ViewGroup bar = (ViewGroup) title.getParent();
        assertEquals(name, bar, button.getParent());
        Rect box = button.box();
        assertEquals(name + ": at the end of the bar", bar.getWidth() - bar.getPaddingRight(), button.getRight());
        assertEquals(name + ": the title ends before it", button.getLeft(), title.getRight());
        assertEquals(name + ": its touches take the whole bar", bar.getHeight(), button.getHeight());
        float middle = title.getPaddingTop() + (title.getHeight() - title.getPaddingTop() - title.getPaddingBottom()) / 2f;
        assertEquals(name + ": level with the title", middle, box.exactCenterY(), 1);
        assertTrue(name + " " + box, box.top > 0 && box.bottom < button.getHeight());
        assertTrue(name + " " + box, box.height() > 1.4f * title.getTextSize() && box.width() > box.height());
    }

    @Test
    public void inTheListsOfAppsItIsAfterTheMenuButton() {
        show(DrawerAppsFragment.newInstance(com.android.launcher66.DrawerAppList.HIDDEN, false));
        SettingsBackButton button = button();
        View more = page().requireView().findViewById(R.id.drawer_apps_more);
        assertEquals(View.VISIBLE, button.getVisibility());
        assertEquals(more.getRight(), button.getLeft());
        assertEquals("level with it", more.getTop() + more.getHeight() / 2f,
                button.getTop() + button.box().exactCenterY(), 1);
        assertEquals(((View) button.getParent()).getHeight(), button.getHeight());
        assertTrue(button.box().right < button.getWidth());
    }

    @Test
    public void itDoesWhatTheSystemsBackDoes() {
        SettingsFragmentFirst first = (SettingsFragmentFirst) page();
        LayoutSettings.open(first, "home_icons");
        idle();
        assertTrue(page() instanceof LayoutSettings);
        boolean[] asked = new boolean[1];
        OnBackPressedCallback question = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                asked[0] = true;
                setEnabled(false);
            }
        };
        activity.getOnBackPressedDispatcher().addCallback(question);
        button().performClick();
        idle();
        assertTrue("a page's own answer to the back counts", asked[0]);
        assertTrue(page() instanceof LayoutSettings);
        button().performClick();
        idle();
        assertEquals(first, page());
        assertFalse(activity.isFinishing());
        button().performClick();
        idle();
        assertTrue("from the first list the settings close", activity.isFinishing());
    }

    @Test
    public void itsArrowFollowsTheBrightnessOfTheGlobalColour() {
        checkColours(ThemeAccent.DEFAULT, Color.WHITE);
        prefs().edit().putInt(ThemeAccent.KEY, 0xffffeb3b).apply();
        idle();
        checkColours(0xffffeb3b, Color.BLACK);
        prefs().edit().putInt(ThemeAccent.KEY, 0xff8b0000).apply();
        idle();
        checkColours(0xff8b0000, Color.WHITE);
    }

    private void checkColours(int fill, int arrow) {
        SettingsBackButton button = button();
        assertEquals(arrow, button.arrowColor());
        Bitmap drawn = Bitmap.createBitmap(button.getWidth(), button.getHeight(), Bitmap.Config.ARGB_8888);
        button.draw(new Canvas(drawn));
        Rect box = button.box();
        assertEquals("the shaft of the arrow", arrow, drawn.getPixel(box.centerX(), box.centerY()));
        assertEquals("the fill", fill, drawn.getPixel(box.left + box.width() / 6, box.centerY()));
        assertEquals("nothing outside the box", 0, drawn.getPixel(box.left - 3, box.centerY()));
        drawn.recycle();
    }
}
