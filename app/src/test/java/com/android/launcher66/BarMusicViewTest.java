package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.fragment.app.Fragment;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;

import com.android.launcher66.settings.BarMusicFragment;
import com.android.launcher66.settings.Helpers;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.SettingsActivity;
import com.android.launcher66.settings.SettingsFragmentSecond;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** "Bars: Music widget": its page, the preview made by the bar's own code, and the gestures of the widget on the bar. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "en-w2000dp-h1200dp-land-mdpi")
public class BarMusicViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private ActivityController<SettingsActivity> controller;
    private SharedPreferences prefs;

    @Before public void open() {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).apply();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        idle();
    }

    @After public void close() {
        controller.pause().stop().destroy();
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
    }

    private Fragment shown() {
        idle();
        return controller.get().getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    private Preference row() {
        controller.get().getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new SettingsFragmentSecond()).commitNow();
        return ((SettingsFragmentSecond) shown()).findPreference(Keys.BAR_MUSIC_WIDGET);
    }

    private BarMusicFragment page() {
        row().performClick();
        return (BarMusicFragment) shown();
    }

    private static CheckBox check(BarMusicFragment page, int index) {
        return (CheckBox) ((ViewGroup) page.requireView().findViewById(R.id.home_date_checks)).getChildAt(index);
    }

    private static <V extends View> V preview(BarMusicFragment page, int id) {
        return page.requireView().findViewById(R.id.bar_music_preview).findViewById(id);
    }

    @Test public void theRowNamesTheElementsAndThePageTurnsTheCoverOff() {
        Preference row = row();
        assertEquals("Album cover · Title and artist · Playback controls", row.getSummary());
        new Helpers().setBarSettingsChanged(false);
        BarMusicFragment page = page();
        assertEquals("Music widget (Bar)",
                ((TextView) page.requireView().findViewById(R.id.bar_order_title)).getText().toString());
        assertEquals(View.VISIBLE, preview(page, R.id.iv_album_bg_two).getVisibility());
        for (int i = 0; i < 3; i++) {
            assertTrue(check(page, i).isChecked());
            assertEquals("only the cover can be left out", i == 0, check(page, i).isEnabled());
        }
        assertFalse(new Helpers().hasBarSettingsChanged());
        check(page, 0).performClick();
        idle();
        assertTrue(prefs.getBoolean(Keys.WIDGET_BAR_NO_COVER, false));
        assertTrue("the bar is built again on the way home", new Helpers().hasBarSettingsChanged());
        assertFalse(check(page, 0).isChecked());
        assertEquals(View.GONE, preview(page, R.id.iv_album_bg_two).getVisibility());
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        assertEquals("Title and artist · Playback controls",
                ((SettingsFragmentSecond) shown()).findPreference(Keys.BAR_MUSIC_WIDGET).getSummary());
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test public void theOptionsOfTheBarAreShownInThePreviewAndGoBackToTheirDefaults() {
        BarMusicFragment page = page();
        Preference oneRow = page.findPreference(Keys.WIDGET_BAR_BUTTONS_ONE_LINE);
        assertFalse(oneRow.isVisible());
        TextView title = preview(page, R.id.tv_musicName_two);
        View buttons = preview(page, R.id.music_bar_buttons);
        assertSame("the buttons under the title", title.getParent(), buttons.getParent());
        assertTrue("sized as on the bar", title.getTextSize() > 1f && buttons.getHeight() > 0);
        page.findPreference(Keys.WIDGET_BAR_BUTTONS_BESIDE).performClick();
        idle();
        assertTrue(oneRow.isVisible());
        assertTrue(prefs.getBoolean(Keys.WIDGET_BAR_BUTTONS_BESIDE, false));
        title = preview(page, R.id.tv_musicName_two);
        assertFalse("beside it", title.getParent() == preview(page, R.id.music_bar_buttons).getParent());
        ListPreference lines = page.findPreference(Keys.WIDGET_BAR_LINE_MODE);
        assertEquals("two", lines.getValue());
        lines.setValue("title_artist");
        idle();
        assertEquals("one line", View.GONE, preview(page, R.id.tv_artist_two).getVisibility());
        title = preview(page, R.id.tv_musicName_two);
        assertTrue(title.getText().toString(), title.getText().toString().contains(MusicWidgetText.SEPARATOR));

        page.requireView().findViewById(R.id.bar_order_default).performClick();
        idle();
        ((androidx.appcompat.app.AlertDialog) ShadowDialog.getLatestDialog())
                .getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
        for (String key : new String[] {Keys.WIDGET_BAR_NO_COVER, Keys.WIDGET_BAR_BUTTONS_BESIDE,
                Keys.WIDGET_BAR_BUTTONS_ONE_LINE, Keys.WIDGET_BAR_LINE_MODE, Keys.BAR_MUSIC_CLICK,
                Keys.BAR_MUSIC_LONG_CLICK}) {
            assertFalse(key, prefs.contains(key));
        }
        assertFalse(oneRow.isVisible());
        assertEquals("two", lines.getValue());
        assertEquals(View.VISIBLE, preview(page, R.id.tv_artist_two).getVisibility());
    }

    private LinearLayout widget() {
        LinearLayout widget = new LinearLayout(controller.get());
        widget.setId(R.id.rl_music_two);
        View.inflate(controller.get(), R.layout.music_bar_content, widget);
        controller.get().addContentView(widget, new LinearLayout.LayoutParams(500, 150));
        idle();
        return widget;
    }

    @Test public void aTapOpensThePlayerAndALongPressTheSettingsUntilTheUserChooses() {
        LinearLayout widget = widget();
        List<View> opened = new ArrayList<>();
        BarMusicActions.tap(widget, opened::add);
        assertEquals("today's tap", 1, opened.size());
        assertFalse("nothing before the first touch", widget.isLongClickable());
        BarMusicActions.armLongPress(null, opened::add);
        BarMusicActions.armLongPress(widget.findViewById(R.id.tv_musicName_two), opened::add);
        assertTrue(widget.isLongClickable());
        while (shadowOf(controller.get()).getNextStartedActivity() != null) { }
        assertTrue(widget.performLongClick());
        Intent settings = shadowOf(controller.get()).getNextStartedActivity();
        assertEquals(SettingsActivity.class.getName(), settings.getComponent().getClassName());
        ActivityController<SettingsActivity> second = Robolectric.buildActivity(SettingsActivity.class, settings).setup();
        idle();
        assertTrue(second.get().getSupportFragmentManager().findFragmentById(android.R.id.content)
                instanceof BarMusicFragment);
        second.get().getOnBackPressedDispatcher().onBackPressed();
        assertTrue("Back returns to the bar", second.get().isFinishing());
        second.pause().stop().destroy();

        prefs.edit().putString(Keys.BAR_MUSIC_LONG_CLICK, WidgetGestures.LAST)
                .putString(Keys.BAR_MUSIC_CLICK, DateWidgetOptions.NONE).apply();
        assertTrue(widget.performLongClick());
        assertEquals(2, opened.size());
        BarMusicActions.tap(widget, opened::add);
        assertEquals("no action", 2, opened.size());
        assertNull(shadowOf(controller.get()).getNextStartedActivity());

        prefs.edit().putBoolean(Keys.USER_LAYOUT, false).apply();
        assertFalse("Stock layout: a long press is a tap", widget.performLongClick());
        BarMusicActions.tap(widget, opened::add);
        assertEquals(3, opened.size());
    }
}
