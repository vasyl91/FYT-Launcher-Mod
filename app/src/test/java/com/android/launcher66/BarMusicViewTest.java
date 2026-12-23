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
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.fragment.app.Fragment;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;
import androidx.preference.TwoStatePreference;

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

    private static void turnOver(BarMusicFragment page, String key) {
        page.findPreference(key).performClick();
        idle();
    }

    private void back() {
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        idle();
    }

    private static BarMusicLayout stored(SharedPreferences prefs) {
        return new BarMusicLayout(prefs.getString(Keys.BAR_MUSIC_LAYOUT, null));
    }

    private static void drag(View preview, float fromX, float fromY, float toX, float toY) {
        long down = SystemClock.uptimeMillis();
        float[][] steps = {{fromX, fromY}, {(fromX + toX) / 2, (fromY + toY) / 2}, {toX, toY}, {toX, toY}};
        int[] actions = {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP};
        for (int i = 0; i < steps.length; i++) {
            MotionEvent event = MotionEvent.obtain(down, down + 20 * i, actions[i], steps[i][0] * preview.getWidth(),
                    steps[i][1] * preview.getHeight(), 0);
            preview.dispatchTouchEvent(event);
            event.recycle();
        }
        idle();
    }

    @Test public void lookingAtThePageStoresNothing() {
        BarMusicFragment page = page();
        assertEquals("Music widget (Bar)",
                ((TextView) page.requireView().findViewById(R.id.bar_order_title)).getText().toString());
        for (int i = 0; i < 3; i++) assertTrue(check(page, i).isChecked() && check(page, i).isEnabled());
        new Helpers().setBarSettingsChanged(false);
        back();
        assertFalse(prefs.contains(Keys.BAR_MUSIC_LAYOUT));
        assertFalse("the bar stays as it is", new Helpers().hasBarSettingsChanged());
        assertEquals("Album cover · Title and artist · Playback controls",
                ((SettingsFragmentSecond) shown()).findPreference(Keys.BAR_MUSIC_WIDGET).getSummary());
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test public void theCoverIsLeftOutAndTheTextsTakeItsPlace() {
        assertEquals("Album cover · Title and artist · Playback controls", row().getSummary());
        BarMusicFragment page = page();
        new Helpers().setBarSettingsChanged(false);
        View title = preview(page, R.id.tv_musicName_two);
        int before = title.getWidth();
        check(page, 0).performClick();
        idle();
        assertEquals(View.GONE, preview(page, R.id.iv_album_bg_two).getVisibility());
        assertTrue("nothing was moved, so the bar's usual arrangement without a cover", title.getWidth() > before);
        back();
        assertFalse(stored(prefs).shown(BarMusicLayout.Part.COVER));
        assertTrue(prefs.getBoolean(Keys.WIDGET_BAR_NO_COVER, false));
        assertTrue("the bar is built again on the way home", new Helpers().hasBarSettingsChanged());
        assertEquals("Title and artist · Playback controls",
                ((SettingsFragmentSecond) shown()).findPreference(Keys.BAR_MUSIC_WIDGET).getSummary());
        page = page();
        check(page, 0).performClick();
        idle();
        back();
        assertTrue(stored(prefs).shown(BarMusicLayout.Part.COVER) && stored(prefs).valid(0, 0, 0));
        assertFalse(prefs.getBoolean(Keys.WIDGET_BAR_NO_COVER, true));
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test public void anElementIsDraggedAndStaysThereWhenAnOptionChanges() {
        BarMusicFragment page = page();
        View preview = page.requireView().findViewById(R.id.bar_music_preview);
        assertTrue("as large as the home editor's", preview.getHeight() > 200);
        // The buttons out of the way first, or the cover would end on them
        check(page, 2).performClick();
        idle();
        View cover = preview(page, R.id.iv_album_bg_two);
        assertEquals("no margin in front of the cover", 0f, cover.getLeft(), 1f);
        View title = preview(page, R.id.tv_musicName_two);
        float middle = (title.getTop() + title.getBottom()) / 2f / preview.getHeight();
        float from = (title.getLeft() + title.getRight()) / 2f / preview.getWidth();
        int left = title.getLeft(), top = title.getTop();
        drag(preview, from, middle, from, middle + .2f);
        assertEquals(left, title.getLeft());
        assertTrue("moved down", title.getTop() > top + preview.getHeight() / 10);
        int moved = title.getTop();
        turnOver(page, Keys.WIDGET_BAR_BUTTONS_ONE_LINE);
        assertEquals("what the user moved stays", moved, title.getTop());
        back();
        assertFalse(prefs.getBoolean(Keys.WIDGET_BAR_BUTTONS_ONE_LINE, true));
        assertFalse(stored(prefs).shown(BarMusicLayout.Part.BUTTONS));
        page = page();
        idle();
        assertEquals(moved, preview(page, R.id.tv_musicName_two).getTop(), 1f);
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test public void aFittedTextFillsTheHeightAndScrollsWhateverItsLength() {
        BarMusicFragment page = page();
        turnOver(page, Keys.BAR_MUSIC_FIT_TITLE);
        TextView title = preview(page, R.id.tv_musicName_two);
        android.graphics.Paint.FontMetrics line = title.getPaint().getFontMetrics();
        assertEquals("90% of its room", .9f * title.getHeight(), line.descent - line.ascent, 1f);
        float size = title.getTextSize();
        title.setText("A title much longer than the room between the cover and the end of the widget, whatever it is");
        idle();
        assertTrue("wider than its area", title.getPaint().measureText(title.getText().toString()) > title.getWidth());
        assertEquals("the length does not change the size", size, title.getTextSize(), 0f);
        for (int id : new int[] {R.id.tv_musicName_two, R.id.tv_artist_two}) {
            TextView text = preview(page, id);
            assertEquals("it scrolls, fitted or not", android.text.TextUtils.TruncateAt.MARQUEE, text.getEllipsize());
            assertTrue(text.isSelected());
        }
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test public void theOptionsAreShownInThePreviewAndGoBackToTheirDefaults() {
        BarMusicFragment page = page();
        TwoStatePreference oneRow = page.findPreference(Keys.WIDGET_BAR_BUTTONS_ONE_LINE);
        assertTrue("one row below the texts, as the bar has it", oneRow.isChecked());
        assertEquals("One row of four buttons", oneRow.getSummaryOn().toString());
        View previous = (View) preview(page, R.id.music_prev_two).getParent();
        View play = (View) preview(page, R.id.music_playpause_two).getParent();
        View title = preview(page, R.id.tv_musicName_two);
        assertEquals(previous.getTop(), play.getTop());
        assertTrue("below the texts", previous.getTop() >= title.getBottom());
        turnOver(page, Keys.WIDGET_BAR_BUTTONS_ONE_LINE);
        assertEquals("two rows", previous.getBottom(), play.getTop());
        assertEquals(previous.getLeft(), play.getLeft());
        assertTrue("beside the texts", previous.getLeft() >= title.getRight());
        ListPreference lines = page.findPreference(Keys.WIDGET_BAR_LINE_MODE);
        assertEquals("two", lines.getValue());
        lines.setValue("title_artist");
        idle();
        assertEquals("one line", View.GONE, preview(page, R.id.tv_artist_two).getVisibility());
        String text = ((TextView) title).getText().toString();
        assertTrue(text, text.contains(MusicWidgetText.SEPARATOR));
        assertFalse(page.findPreference(Keys.BAR_MUSIC_FIT_ARTIST).isVisible());
        assertFalse("the texts scroll until they are fitted",
                ((TwoStatePreference) page.findPreference(Keys.BAR_MUSIC_FIT_TITLE)).isChecked());
        turnOver(page, Keys.BAR_MUSIC_FIT_TITLE);
        back();
        assertFalse(prefs.getBoolean(Keys.WIDGET_BAR_BUTTONS_ONE_LINE, true));
        assertTrue(prefs.contains(Keys.BAR_MUSIC_LAYOUT));

        page = page();
        page.requireView().findViewById(R.id.bar_order_default).performClick();
        idle();
        ((androidx.appcompat.app.AlertDialog) ShadowDialog.getLatestDialog())
                .getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
        idle();
        for (String key : prefs.getAll().keySet()) assertFalse(key, key.startsWith("bar_music_"));
        for (String key : new String[] {Keys.WIDGET_BAR_NO_COVER, Keys.WIDGET_BAR_BUTTONS_BESIDE,
                Keys.WIDGET_BAR_BUTTONS_ONE_LINE, Keys.WIDGET_BAR_LINE_MODE}) assertFalse(key, prefs.contains(key));
        assertTrue(((TwoStatePreference) page.findPreference(Keys.WIDGET_BAR_BUTTONS_ONE_LINE)).isChecked());
        assertEquals(View.VISIBLE, preview(page, R.id.tv_artist_two).getVisibility());
        back();
        assertFalse(prefs.contains(Keys.BAR_MUSIC_LAYOUT));
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test public void theBarShowsTheStoredArrangement() {
        LinearLayout widget = widget();
        assertFalse("nothing stored: the bar as it always was", BarMusicBox.replace(widget, prefs));
        assertNull(BarMusicBox.in(widget));
        prefs.edit().putString(Keys.BAR_MUSIC_LAYOUT, "7,7000,0,10000,10000,3000,0,7000,10000,0,0,3000,10000")
                .putBoolean(Keys.WIDGET_BAR_BUTTONS_ONE_LINE, false).apply();
        assertTrue(BarMusicBox.replace(widget, prefs));
        BarMusicBox box = BarMusicBox.in(widget);
        idle();
        widget.measure(View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(150, View.MeasureSpec.EXACTLY));
        widget.layout(0, 0, 500, 150);
        View cover = widget.findViewById(R.id.iv_album_bg_two);
        assertEquals("the cover on the right, whole", 150, cover.getWidth());
        assertEquals(500, cover.getRight());
        TextView title = widget.findViewById(R.id.tv_musicName_two);
        assertEquals(150, title.getLeft());
        assertEquals(75, title.getHeight());
        assertTrue(title.getTextSize() > 40f);
        View play = (View) widget.findViewById(R.id.music_playpause_two).getParent();
        assertEquals(new android.graphics.Rect(0, 75, 75, 150),
                new android.graphics.Rect(play.getLeft(), play.getTop(), play.getRight(), play.getBottom()));

        Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherMusicWidget music = new LauncherMusicWidget(launcher);
        music.bindMusicBarOnclickListener(widget);
        for (int id : new int[] {R.id.music_prev_two, R.id.music_playpause_two, R.id.music_next_two,
                R.id.music_favorite_two}) {
            assertTrue(((View) widget.findViewById(id).getParent()).hasOnClickListeners());
        }
        assertSame(box, title.getParent());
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
