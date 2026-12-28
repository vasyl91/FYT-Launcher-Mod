package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Point;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.activity.BackEventCompat;
import androidx.activity.OnBackPressedDispatcher;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.ColorAlpha;
import com.android.launcher66.LauncherApplication;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.PageIndicatorGeometry;
import com.android.launcher66.PageIndicatorGeometry.Align;
import com.android.launcher66.PageIndicatorLook;
import com.android.launcher66.PageIndicatorStyle;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.ThemeAccent;
import com.android.launcher66.colorpicker.ColorPicker;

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
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;

/** "Page indicator" in the settings: the row, its dialog and the screen of the place (the owner, 2026-12-23). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "w1280dp-h720dp-land-mdpi")
public class PageIndicatorSettingsViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private SharedPreferences prefs;
    private ActivityController<SettingsActivity> controller;

    @Before public void open() {
        prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).apply();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        controller.get().getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new SettingsFragmentSecond()).commitNow();
        idle();
    }

    @After public void close() {
        controller.pause().stop().destroy();
        SettingsDialogMemory.forget();
    }

    private static void idle() {
        ShadowLooper.idleMainLooper();
    }

    private SettingsFragmentSecond list() {
        return (SettingsFragmentSecond) controller.get().getSupportFragmentManager()
                .findFragmentById(android.R.id.content);
    }

    private PageIndicatorPreference row() {
        return list().findPreference(Keys.PAGE_INDICATOR);
    }

    private PageIndicatorDialog dialog() {
        return (PageIndicatorDialog) list().getChildFragmentManager().findFragmentByTag(PageIndicatorDialog.TAG);
    }

    private PageIndicatorDialog openDialog() {
        prefs.edit().putBoolean(Keys.PAGE_INDICATOR, true).apply();
        row().setChecked(true);
        row().performClick();
        idle();
        PageIndicatorDialog dialog = dialog();
        assertNotNull(dialog);
        return dialog;
    }

    private PageIndicatorEditor openEditor() {
        openDialog().requireView().findViewById(R.id.page_indicator_position).performClick();
        idle();
        return editor();
    }

    private PageIndicatorEditor editor() {
        PageIndicatorEditor editor = (PageIndicatorEditor) controller.get().getSupportFragmentManager()
                .findFragmentByTag(PageIndicatorEditor.TAG);
        assertNotNull(editor);
        View root = editor.requireView();
        Point screen = LauncherApplication.getRealScreenSize();
        root.measure(View.MeasureSpec.makeMeasureSpec(screen.x, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(screen.y, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, screen.x, screen.y);
        idle();
        return editor;
    }

    private static View canvas(PageIndicatorEditor editor) {
        return ((ViewGroup) editor.requireView().findViewById(R.id.creator_screen)).getChildAt(0);
    }

    private static void touch(View view, int action, float y) {
        MotionEvent event = MotionEvent.obtain(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(), action, 300, y, 0);
        view.dispatchTouchEvent(event);
        event.recycle();
    }

    private static void wait(int ms) {
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private static void doubleTap(View view, float y) {
        for (int tap = 0; tap < 2; tap++) {
            touch(view, MotionEvent.ACTION_DOWN, y);
            wait(10);
            touch(view, MotionEvent.ACTION_UP, y);
            wait(60);
        }
        wait(1_000);
    }

    /** The middle of the container on the canvas, from what is stored. */
    private float middle(View canvas) {
        Point screen = LauncherApplication.getRealScreenSize();
        PageIndicatorLook look = PageIndicatorLook.of(canvas.getContext(), prefs);
        return look.top(canvas.getContext(), prefs, screen) + look.containerHeight(screen) / 2f;
    }

    // ---------------------------------------------------------------- the row

    @Test public void itIsOffAndATapTurnsItOn() {
        assertFalse(row().isChecked());
        assertNull("no summary while it is off", row().getSummary());
        row().performClick();
        idle();
        assertTrue(row().isChecked());
        assertTrue(prefs.getBoolean(Keys.PAGE_INDICATOR, false));
        assertNull("the first tap only turns it on", dialog());
        assertEquals("Tap to set up the indicator", String.valueOf(row().getSummaryOn()));
    }

    @Test public void onItOpensTheDialogAndOnlyTheSwitchTurnsItOff() {
        openDialog();
        assertTrue("a tap on the row leaves it on", row().isChecked());
        dialog().dismissNow();

        RecyclerView rows = list().getListView();
        int position = ((PreferenceGroup.PreferencePositionCallback) rows.getAdapter())
                .getPreferenceAdapterPosition(Keys.PAGE_INDICATOR);
        rows.scrollToPosition(position);
        rows.measure(View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(700, View.MeasureSpec.EXACTLY));
        rows.layout(0, 0, 1280, 700);
        idle();
        View toggle = rows.findViewHolderForAdapterPosition(position).itemView
                .findViewById(androidx.preference.R.id.switchWidget);
        assertTrue(toggle.isClickable());
        toggle.performClick();
        idle();
        assertFalse(row().isChecked());
        assertFalse(prefs.getBoolean(Keys.PAGE_INDICATOR, true));
        assertNull(dialog());
    }

    // ---------------------------------------------------------------- the dialog

    @Test public void theDialogHasThePickersSizeAndScrolls() {
        View view = openDialog().requireView();
        int[] size = PageIndicatorDialog.size(controller.get());
        assertEquals(size[0], dialog().requireDialog().getWindow().getAttributes().width);
        assertEquals(size[1], dialog().requireDialog().getWindow().getAttributes().height);
        view.measure(View.MeasureSpec.makeMeasureSpec(size[0], View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(size[1], View.MeasureSpec.EXACTLY));
        view.layout(0, 0, size[0], size[1]);
        ViewGroup scroll = view.findViewById(R.id.page_indicator_scroll);
        assertTrue("everything can be reached", scroll.canScrollVertically(1)
                || scroll.getChildAt(0).getHeight() <= scroll.getHeight());
        View ok = view.findViewById(R.id.page_indicator_ok);
        View position = view.findViewById(R.id.page_indicator_position);
        assertTrue("both are in the lower corners, whatever scrolls",
                ((View) ok.getParent()).getBottom() <= size[1] && ((View) ok.getParent()).getTop() >= scroll.getBottom());
        assertTrue(((View) position.getParent()).getRight() <= ok.getLeft());
    }

    @Test public void oneLookIsCheckedAndAChoiceIsStoredAtOnce() {
        View view = openDialog().requireView();
        ViewGroup choices = view.findViewById(R.id.page_indicator_choices);
        assertEquals(PageIndicatorStyle.values().length, choices.getChildCount());
        assertEquals(PageIndicatorStyle.DOTS_LARGER, onlyChecked(choices));
        for (PageIndicatorStyle style : PageIndicatorStyle.values()) {
            choices.getChildAt(style.ordinal()).findViewById(R.id.page_indicator_check).performClick();
            assertEquals(style, onlyChecked(choices));
            assertEquals(style.id, prefs.getString(Keys.PAGE_INDICATOR_STYLE, null));
        }
        // The chosen one again: it stays
        choices.getChildAt(PageIndicatorStyle.LINE.ordinal()).findViewById(R.id.page_indicator_check).performClick();
        assertEquals(PageIndicatorStyle.LINE, onlyChecked(choices));
        view.findViewById(R.id.page_indicator_ok).performClick();
        idle();
        assertNull(dialog());
    }

    private static PageIndicatorStyle onlyChecked(ViewGroup choices) {
        PageIndicatorStyle checked = null;
        for (PageIndicatorStyle style : PageIndicatorStyle.values()) {
            View row = choices.getChildAt(style.ordinal());
            PageIndicatorSample sample = row.findViewById(R.id.page_indicator_sample);
            assertEquals("each row shows its own look", style, sample.look().style);
            boolean chosen = ((CheckBox) row.findViewById(R.id.page_indicator_check)).isChecked();
            assertEquals("a glow behind the chosen row only", chosen, row.getBackground() != null);
            assertEquals("from edge to edge of the dialog", row.getRootView().getWidth(), row.getWidth());
            if (!chosen) continue;
            assertNull("one only", checked);
            checked = style;
        }
        return checked;
    }

    @Test public void theSliderChangesTheSamplesAsItMoves() {
        View view = openDialog().requireView();
        SeekBar slider = view.findViewById(R.id.page_indicator_size);
        TextView value = view.findViewById(R.id.page_indicator_size_value);
        assertEquals("100%", value.getText().toString());
        shadowOf(slider).getOnSeekBarChangeListener().onProgressChanged(slider, slider.getMax(), true);
        assertEquals("300%", value.getText().toString());
        assertEquals(PageIndicatorGeometry.MAX_SIZE, prefs.getInt(Keys.PAGE_INDICATOR_SIZE, 0));
        ViewGroup choices = view.findViewById(R.id.page_indicator_choices);
        PageIndicatorSample sample = choices.getChildAt(0).findViewById(R.id.page_indicator_sample);
        assertEquals(PageIndicatorGeometry.MAX_SIZE, sample.look().size);
    }

    // ---------------------------------------------------------------- the screen of the place

    @Test public void backFromThePlaceFindsTheDialogOpen() {
        openDialog();
        SettingsFragmentSecond list = list();
        dialog().requireView().findViewById(R.id.page_indicator_position).performClick();
        idle();
        editor();
        assertNull("the list and its dialog are away", list.getView());
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        idle();
        assertNotNull(row());
        assertTrue(dialog().requireDialog().isShowing());
        dialog().requireView().findViewById(R.id.page_indicator_ok).performClick();
        idle();
        assertNull(dialog());
    }

    /**
     * The owner's log of 2026-12-23 (Android 17): the dialog came up as soon as the gesture of Back began, took the focus
     * of the window, and the system cancelled the gesture for it. Back went through only when it was quicker than that.
     */
    @Test public void aGestureOfBackShowsNothingBeforeItIsDone() {
        PageIndicatorEditor editor = openEditor();
        OnBackPressedDispatcher back = controller.get().getOnBackPressedDispatcher();
        BackEventCompat event = new BackEventCompat(10f, 300f, 0.2f, BackEventCompat.EDGE_LEFT);
        back.dispatchOnBackStarted(event);
        idle();
        back.dispatchOnBackProgressed(event);
        idle();
        assertTrue("the screen stays while the finger moves", editor.isResumed());
        assertTrue("nothing takes the focus from the gesture", dialogs().isEmpty());
        back.dispatchOnBackCancelled();
        idle();
        assertTrue(editor.isResumed());

        back.dispatchOnBackStarted(event);
        back.onBackPressed();
        idle();
        assertTrue(dialog().requireDialog().isShowing());
    }

    private static java.util.List<android.app.Dialog> dialogs() {
        java.util.List<android.app.Dialog> shown = new java.util.ArrayList<>();
        for (android.app.Dialog dialog : org.robolectric.shadows.ShadowDialog.getShownDialogs()) {
            if (dialog.isShowing()) shown.add(dialog);
        }
        return shown;
    }

    @Test public void aTurnOfTheScreenInThePlaceKeepsTheWayBack() {
        PageIndicatorEditor before = openEditor();
        RuntimeEnvironment.setQualifiers("w720dp-h1280dp-port-mdpi");
        controller.recreate();
        idle();
        assertNotSame(before, editor());
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        idle();
        assertTrue(dialog().requireDialog().isShowing());
    }

    @Test public void doubleTapsGoFromTheMiddleToTheTopAndTheBottom() {
        prefs.edit().putFloat(Keys.PAGE_INDICATOR_PLACE, 0.5f).apply();
        View canvas = canvas(openEditor());
        for (Align align : new Align[] {Align.TOP, Align.BOTTOM, Align.CENTER, Align.TOP}) {
            doubleTap(canvas, middle(canvas));
            assertEquals(align.ordinal(), prefs.getInt(Keys.PAGE_INDICATOR_ALIGN, -1));
        }
    }

    @Test public void aDoubleTapBesideTheContainerTurnsTheControls() {
        prefs.edit().putFloat(Keys.PAGE_INDICATOR_PLACE, 0.5f).apply();
        PageIndicatorEditor editor = openEditor();
        View controls = editor.requireView().findViewById(R.id.creator_bar);
        assertEquals(View.VISIBLE, controls.getVisibility());
        doubleTap(canvas(editor), 50f);
        assertEquals(View.GONE, controls.getVisibility());
        doubleTap(canvas(editor), 50f);
        assertEquals(View.VISIBLE, controls.getVisibility());
        assertFalse(prefs.contains(Keys.PAGE_INDICATOR_ALIGN));
    }

    @Test public void theStripIsAsHighAsTheResizableBar() {
        prefs.edit().putFloat(Keys.PAGE_INDICATOR_PLACE, 0.3f).putFloat(Keys.HORIZONTAL_BAR_HEIGHT_LAND, 0.2f).apply();
        PageIndicatorEditor editor = openEditor();
        int xml = editor.requireView().findViewById(R.id.creator_bar).getHeight();
        assertEquals("off, the layout keeps its height", Math.round(720 * 0.1638f), xml, 1);
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        idle();
        dialog().dismissNow();

        for (float share : new float[] {0.08f, 0.2f}) {
            prefs.edit().putBoolean(Keys.RESIZABLE_HORIZONTAL_BAR, true)
                    .putFloat(Keys.HORIZONTAL_BAR_HEIGHT_LAND, share).apply();
            editor = openEditor();
            View strip = editor.requireView().findViewById(R.id.creator_bar);
            assertEquals(HorizontalBarDimensions.boxBarHeight(controller.get(), prefs), strip.getHeight());
            assertEquals("the canvas has the rest", strip.getTop(), canvas(editor).getHeight());
            assertEquals("at the bottom", editor.requireView().getHeight(), strip.getBottom());
            controller.get().getOnBackPressedDispatcher().onBackPressed();
            idle();
            dialog().dismissNow();
        }
    }

    @Test public void theControlsMakeWayForAContainerUnderThem() {
        prefs.edit().putFloat(Keys.PAGE_INDICATOR_PLACE, 1f).apply();
        PageIndicatorEditor editor = openEditor();
        assertEquals(View.GONE, editor.requireView().findViewById(R.id.creator_bar).getVisibility());
    }

    @Test public void aDragAndTheArrowsMoveItUpAndDown() {
        prefs.edit().putFloat(Keys.PAGE_INDICATOR_PLACE, 0.5f).apply();
        PageIndicatorEditor editor = openEditor();
        View canvas = canvas(editor);
        float from = middle(canvas);
        touch(canvas, MotionEvent.ACTION_DOWN, from);
        for (int step = 1; step <= 10; step++) touch(canvas, MotionEvent.ACTION_MOVE, from - 20f * step);
        touch(canvas, MotionEvent.ACTION_UP, from - 200f);
        int slop = android.view.ViewConfiguration.get(canvas.getContext()).getScaledTouchSlop();
        assertEquals(from - 200f + slop, middle(canvas), 1.5f);

        float dragged = middle(canvas);
        editor.requireView().findViewById(R.id.stats_up).performClick();
        editor.requireView().findViewById(R.id.stats_up).performClick();
        assertEquals(dragged - 2f, middle(canvas), 0.01f);
        editor.requireView().findViewById(R.id.stats_down).performClick();
        assertEquals(dragged - 1f, middle(canvas), 0.01f);
        assertEquals("no way to the sides", View.INVISIBLE,
                editor.requireView().findViewById(R.id.stats_left).getVisibility());
        assertEquals(View.INVISIBLE, editor.requireView().findViewById(R.id.stats_right).getVisibility());
    }

    @Test public void aTapBesideTheContainerMovesNothing() {
        prefs.edit().putFloat(Keys.PAGE_INDICATOR_PLACE, 0.5f).apply();
        View canvas = canvas(openEditor());
        touch(canvas, MotionEvent.ACTION_DOWN, 40f);
        for (int step = 1; step <= 10; step++) touch(canvas, MotionEvent.ACTION_MOVE, 40f + 20f * step);
        touch(canvas, MotionEvent.ACTION_UP, 240f);
        assertEquals(0.5f, prefs.getFloat(Keys.PAGE_INDICATOR_PLACE, 0f), 0f);
    }

    @Test public void theButtonOfTheColourKeepsItsTransparency() {
        PageIndicatorEditor editor = openEditor();
        assertEquals("Selected is not there", View.INVISIBLE,
                editor.requireView().findViewById(R.id.creator_selection).getVisibility());
        editor.requireView().findViewById(R.id.page_indicator_color).performClick();
        idle();
        ColorPicker picker = (ColorPicker) editor.getChildFragmentManager()
                .findFragmentByTag(ColorPickerTargets.TAG_PAGE_INDICATOR);
        assertNotNull(picker);
        picker.setColors(10, 20, 30);
        SeekBar alpha = picker.requireView().findViewById(R.id.alphaSeekBar);
        assertEquals("the transparency can be set", View.VISIBLE, alpha.getVisibility());
        alpha.setProgress(50);
        picker.requireView().findViewById(R.id.okColorButton).performClick();
        idle();
        assertEquals(Color.argb(ColorAlpha.toAlpha(50), 10, 20, 30), prefs.getInt(Keys.PAGE_INDICATOR_COLOR, 0));
        assertFalse(picker.isAdded());
    }

    @Test public void defaultGivesTheIndicatorTheGlobalColour() {
        prefs.edit().putInt(Keys.PAGE_INDICATOR_COLOR, 0x80102030).putInt(ThemeAccent.KEY, 0xFF22AA55).apply();
        PageIndicatorEditor editor = openEditor();
        editor.requireView().findViewById(R.id.page_indicator_color).performClick();
        idle();
        ColorPicker picker = (ColorPicker) editor.getChildFragmentManager()
                .findFragmentByTag(ColorPickerTargets.TAG_PAGE_INDICATOR);
        View button = picker.requireView().findViewById(R.id.defaultColorButton);
        assertEquals(View.VISIBLE, button.getVisibility());
        assertEquals("beside the slider of the transparency", View.VISIBLE,
                picker.requireView().findViewById(R.id.alphaSeekBar).getVisibility());
        button.performClick();
        idle();
        assertFalse(picker.isAdded());
        assertFalse(prefs.contains(Keys.PAGE_INDICATOR_COLOR));
        for (PageIndicatorStyle style : PageIndicatorStyle.values()) {
            PageIndicatorLook look = PageIndicatorLook.of(controller.get(), prefs).with(style);
            assertEquals(style.id, 0xFF22AA55, look.color);
        }
        prefs.edit().putInt(ThemeAccent.KEY, 0xFFAA2255).apply();
        assertEquals("and follows it", 0xFFAA2255, PageIndicatorLook.of(controller.get(), prefs).color);
    }

    @Test public void theTextOfTheButtonBreaksBetweenWordsOnly() {
        for (String screen : new String[] {"w1280dp-h720dp-land-mdpi", "w411dp-h891dp-port-420dpi", "pl-w411dp-h891dp-port-420dpi",
                "de-w320dp-h640dp-port-xhdpi"}) {
            RuntimeEnvironment.setQualifiers(screen);
            controller.recreate();
            idle();
            if (controller.get().getSupportFragmentManager().findFragmentByTag(PageIndicatorEditor.TAG) == null) openEditor();
            TextView button = editor().requireView().findViewById(R.id.page_indicator_color);
            android.text.Layout text = button.getLayout();
            String shown = text.getText().toString();
            assertTrue(screen + " " + shown, text.getLineCount() <= 2);
            for (int line = 0; line < text.getLineCount() - 1; line++) {
                assertEquals(screen + ": a line ends with a word", ' ', shown.charAt(text.getLineEnd(line) - 1));
            }
            assertTrue(screen + ": whole", text.getHeight()
                    <= button.getHeight() - button.getPaddingTop() - button.getPaddingBottom());
            assertTrue(screen + ": can be read", button.getTextSize()
                    >= 8f * button.getResources().getDisplayMetrics().density);
        }
    }

    @Test public void theButtonOfTheColourHasTheShadowOfConfirm() {
        View root = openEditor().requireView();
        View color = root.findViewById(R.id.page_indicator_color);
        View confirm = root.findViewById(R.id.confirm_layout);
        assertEquals("nothing smaller cuts it", confirm.getParent(), color.getParent());
        assertEquals(confirm.getHeight(), color.getHeight(), 1f);
        assertEquals(confirm.getElevation(), color.getElevation(), 0f);
        assertNotNull(color.getStateListAnimator());
        assertEquals(confirm.getOutlineProvider(), color.getOutlineProvider());
    }

    @Test public void onlyWithAHiddenStatusBarTheHintSaysHowToGetARectangleFromUnderIt() {
        openEditor();
        assertNull(CreatorHiddenBarHint.text(controller.get()));
        prefs.edit().putBoolean("show_status_bar", false).apply();
        idle();
        assertEquals(controller.get().getString(R.string.creator_hidden_bar_hint),
                CreatorHiddenBarHint.text(controller.get()));
    }

    /** The grey screens of the rectangles (CreatorHint): the page, the double tap and the hidden bar stand apart. */
    @Test public void theTextsOfTheGreyScreensStandApart() {
        prefs.edit().putBoolean("show_status_bar", false).apply();
        idle();
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.WHITE);
        paint.setTextSize(24f);
        paint.setTextAlign(android.graphics.Paint.Align.CENTER);
        Bitmap drawn = Bitmap.createBitmap(1600, 400, Bitmap.Config.ARGB_8888);
        // Letters without parts below the line or of another height, so that a blank row is one between two lines
        new CreatorHint(controller.get()).draw(new Canvas(drawn), paint, "HHH \nHHH \nHHH", 150f, 1600);
        java.util.List<Integer> blanks = new java.util.ArrayList<>();
        int last = -1;
        for (int y = 0; y < 400; y++) {
            boolean inked = false;
            for (int x = 0; x < 1600 && !inked; x++) inked = Color.alpha(drawn.getPixel(x, y)) > 128;
            if (!inked) continue;
            if (last >= 0 && y - last > 1) blanks.add(y - last - 1);
            last = y;
        }
        assertTrue("three lines and what is said about the bar: " + blanks, blanks.size() >= 3);
        int inside = blanks.get(1);
        assertTrue("page to sentence: " + blanks, blanks.get(0) >= inside + 0.7f * 24);
        assertTrue("sentence to status bar: " + blanks, blanks.get(2) >= inside + 0.7f * 24);
    }

    /** The owner's leak report of 2026-12-25: the dialog lives on under the screen of the place, but not its views. */
    @Test public void underTheScreenOfThePlaceTheDialogKeepsNoView() throws Exception {
        PageIndicatorDialog dialog = openDialog();
        dialog.requireView().findViewById(R.id.page_indicator_position).performClick();
        idle();
        assertNull(dialog.getView());
        for (java.lang.reflect.Field field : PageIndicatorDialog.class.getDeclaredFields()) {
            if (!View.class.isAssignableFrom(field.getType())) continue;
            field.setAccessible(true);
            assertNull(field.getName(), field.get(dialog));
        }
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        idle();
        View back = dialog().requireView();
        ViewGroup choices = back.findViewById(R.id.page_indicator_choices);
        choices.getChildAt(1).performClick();
        assertTrue("the choices work again", ((android.widget.CheckBox)
                choices.getChildAt(1).findViewById(R.id.page_indicator_check)).isChecked());
    }
}
