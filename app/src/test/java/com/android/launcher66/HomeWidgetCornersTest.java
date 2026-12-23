package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.util.ReflectionHelpers.setField;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Looper;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.android.launcher66.settings.Keys;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;

/** The corners of the widgets on the pages: that the start has no part in it, what is rounded, and that it is undone. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "w1280dp-h720dp-land-mdpi")
// Backgrounds and pictures are read from their pixels
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HomeWidgetCornersTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private Application app;
    private Launcher home;
    private HomePrefs prefs;
    private ShortcutAndWidgetContainer items;

    @Before public void setup() {
        app = RuntimeEnvironment.getApplication();
        prefs = HomePrefs.of(app);
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).putInt(Keys.WIDGET_CORNER_RADIUS, 20).apply();
        ReflectionHelpers.setStaticField(HomeWidgetCorners.class, "sInstance", null);
        home = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(home);
        LauncherAppState.getInstance().initDynamicGrid(home, 720, 1280, 1280, 720, 1280, 720);
        home.mPrefs = prefs;
        setField(home, "mDragController", new DragController(home));
        home.mDragLayer = new DragLayer(home, null);
        home.mWorkspace = new Workspace(home, null);
        CellLayout page = new CellLayout(home);
        home.mWorkspace.addView(page);
        items = page.getShortcutsAndWidgets();
        View decor = home.getWindow().getDecorView();
        home.getWindowManager().addView(decor, new WindowManager.LayoutParams(1280, 720,
                WindowManager.LayoutParams.TYPE_BASE_APPLICATION, 0, PixelFormat.OPAQUE));
        Launcher.mLauncher = home;
        home.mWorkspaceLoading = false;
        idle(100);
    }

    @After public void end() {
        prefs.edit().remove(Keys.WIDGET_CORNER_RADIUS).apply();
        HomeWidgetCorners.changed(app);
        Launcher.mLauncher = null;
    }

    private static void idle(long ms) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private static HomeWidgetCorners corners() {
        return ReflectionHelpers.getStaticField(HomeWidgetCorners.class, "sInstance");
    }

    /** Started, and the home in front long enough. */
    private void follow() {
        HomeWidgetCorners.start(app);
        corners().onActivityResumed(home);
        idle(6_000);
    }

    private void radius(int dp) {
        prefs.edit().putInt(Keys.WIDGET_CORNER_RADIUS, dp).apply();
        corners().onActivityPaused(home);
        corners().onActivityResumed(home);
        idle(10);
    }

    private static <V extends View> V place(V view, int left, int top, int right, int bottom) {
        view.measure(View.MeasureSpec.makeMeasureSpec(right - left, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(bottom - top, View.MeasureSpec.EXACTLY));
        view.layout(left, top, right, bottom);
        return view;
    }

    /** An app's widget of 400 x 200 pixels with this content. */
    private LauncherAppWidgetHostView widget(View content) {
        LauncherAppWidgetHostView widget = new LauncherAppWidgetHostView(home, home);
        widget.addView(content, new FrameLayout.LayoutParams(400, 200));
        items.addView(widget, new CellLayout.LayoutParams(0, 0, 2, 2));
        return place(widget, 0, 0, 400, 200);
    }

    private View own(int id, Drawable background) {
        View widget = new FrameLayout(home);
        widget.setId(id);
        widget.setBackground(background);
        items.addView(widget, new CellLayout.LayoutParams(0, 0, 2, 2));
        return place(widget, 0, 0, 400, 200);
    }

    private static GradientDrawable shape(float radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.WHITE);
        shape.setCornerRadius(radius);
        return shape;
    }

    /** The radius on the screen: dp of the size the pop-up menu's corners have. */
    private float px(int dp) {
        return HomeWidgetCorners.px(app, dp);
    }

    private static void assertCut(View view, Rect area, float radius) {
        assertTrue(view.getClipToOutline());
        Outline outline = new Outline();
        view.getOutlineProvider().getOutline(view, outline);
        Rect rect = new Rect();
        assertTrue(outline.getRect(rect));
        assertEquals(area, rect);
        assertEquals(radius, outline.getRadius(), 0.01f);
    }

    // ---------------------------------------------------------------- the start has no part in it

    @Test public void withoutARadiusNothingIsMade() {
        prefs.edit().remove(Keys.WIDGET_CORNER_RADIUS).apply();
        HomeWidgetCorners.start(app);
        assertNull(corners());
        HomeWidgetCorners.changed(app);
        assertNull(corners());
    }

    @Test public void itWaitsForTheHomeToBeBoundAndSomeMore() {
        LauncherAppWidgetHostView widget = widget(new View(home));
        widget.getChildAt(0).setBackground(shape(0));
        home.mWorkspaceLoading = true;
        HomeWidgetCorners.start(app);
        corners().onActivityResumed(home);
        idle(30_000);
        assertFalse("the home is still loading", widget.getClipToOutline());
        home.mWorkspaceLoading = false;
        idle(1_000);
        assertFalse("just bound", widget.getClipToOutline());
        idle(3_000);
        assertTrue(widget.getClipToOutline());
    }

    @Test public void aNewLayoutWhileThePagesAreMadeAgainWaitsAsWell() {
        follow();
        LauncherAppWidgetHostView widget = widget(new View(home));
        widget.getChildAt(0).setBackground(shape(0));
        home.mWorkspaceLoading = true;
        home.getWindow().getDecorView().getViewTreeObserver().dispatchOnGlobalLayout();
        assertFalse(widget.getClipToOutline());
        home.mWorkspaceLoading = false;
        home.getWindow().getDecorView().getViewTreeObserver().dispatchOnGlobalLayout();
        assertTrue("before the frame of that layout is drawn", widget.getClipToOutline());
    }

    // ---------------------------------------------------------------- the apps' widgets

    @Test public void aWidgetIsCutToItsCardAtTheRadiusThatIsSeen() {
        FrameLayout content = new FrameLayout(home);
        View card = new View(home);
        card.setBackground(new ColorDrawable(Color.WHITE));
        FrameLayout.LayoutParams inside = new FrameLayout.LayoutParams(380, 180);
        inside.setMargins(10, 10, 10, 10);
        content.addView(card, inside);
        LauncherAppWidgetHostView widget = widget(content);
        widget.setScaleToFit(0.8f);
        follow();
        assertCut(widget, new Rect(10, 10, 390, 190), px(20) / 0.8f);
        radius(8);
        assertCut(widget, new Rect(10, 10, 390, 190), px(8) / 0.8f);
    }

    @Test public void aShapeRounderThanTheRadiusGetsItToo() {
        View card = new View(home);
        card.setBackground(shape(48));
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, 400, 200, 60);
            }
        });
        card.setClipToOutline(true);
        LauncherAppWidgetHostView widget = widget(card);
        follow();
        assertEquals(px(20), ((GradientDrawable) card.getBackground()).getCornerRadius(), 0.01f);
        assertFalse("its own cut would be the rounder one", card.getClipToOutline());
        assertCut(widget, new Rect(0, 0, 400, 200), px(20));

        prefs.edit().remove(Keys.WIDGET_CORNER_RADIUS).apply();
        HomeWidgetCorners.changed(app);
        assertNull(corners());
        assertEquals(48f, ((GradientDrawable) card.getBackground()).getCornerRadius(), 0.01f);
        assertTrue(card.getClipToOutline());
        assertFalse(widget.getClipToOutline());
        assertSame(ViewOutlineProvider.BACKGROUND, widget.getOutlineProvider());
    }

    @Test public void aClockWithoutABackgroundIsLeftAsItIs() {
        TextView clock = new TextView(home);
        clock.setText("12:34");
        LauncherAppWidgetHostView widget = widget(clock);
        follow();
        assertFalse(widget.getClipToOutline());
        // Its app gives it a background, and takes it away again
        clock.setBackground(shape(0));
        home.getWindow().getDecorView().getViewTreeObserver().dispatchOnGlobalLayout();
        assertCut(widget, new Rect(0, 0, 400, 200), px(20));
        clock.setBackground(null);
        home.getWindow().getDecorView().getViewTreeObserver().dispatchOnGlobalLayout();
        assertFalse(widget.getClipToOutline());
    }

    /** A picture of a white card with these corners painted into it, inside a margin. */
    private Drawable picture(int width, int height, int margin, float radius) {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.WHITE);
        new Canvas(bitmap).drawRoundRect(margin, margin, width - margin, height - margin, radius, radius, paint);
        return new BitmapDrawable(app.getResources(), bitmap);
    }

    private static int alphaAt(View widget, int x, int y) {
        Bitmap bitmap = Bitmap.createBitmap(widget.getWidth(), widget.getHeight(), Bitmap.Config.ARGB_8888);
        widget.draw(new Canvas(bitmap));
        return Color.alpha(bitmap.getPixel(x, y));
    }

    @Test public void cornersPaintedIntoAPictureAreFilled() {
        ImageView card = new ImageView(home);
        card.setScaleType(ImageView.ScaleType.FIT_XY);
        card.setImageDrawable(picture(400, 200, 10, 60));
        LauncherAppWidgetHostView widget = widget(card);
        assertEquals(0, alphaAt(widget, 22, 22));
        follow();
        assertCut(widget, new Rect(10, 10, 390, 190), px(20));
        for (int x : new int[] {22, 377}) for (int y : new int[] {22, 177}) assertEquals(255, alphaAt(widget, x, y));
        assertEquals("nothing beside the card", 0, alphaAt(widget, 5, 100));

        card.setBackground(null);
        card.setImageDrawable(picture(400, 200, 0, 0));
        home.getWindow().getDecorView().getViewTreeObserver().dispatchOnGlobalLayout();
        assertCut(widget, new Rect(0, 0, 400, 200), px(20));

        card.setImageDrawable(picture(400, 200, 10, 60));
        prefs.edit().remove(Keys.WIDGET_CORNER_RADIUS).apply();
        HomeWidgetCorners.changed(app);
        assertEquals("as its app painted it", 0, alphaAt(widget, 22, 22));
    }

    @Test public void anInvisibleBackgroundDoesNotHideTheCardInIt() {
        FrameLayout content = new FrameLayout(home);
        GradientDrawable invisible = shape(0);
        invisible.setColor(Color.TRANSPARENT);
        content.setBackground(invisible);
        View card = new View(home);
        card.setBackground(new InsetDrawable(shape(50), 4));
        FrameLayout.LayoutParams inside = new FrameLayout.LayoutParams(380, 180);
        inside.setMargins(10, 10, 10, 10);
        content.addView(card, inside);
        LauncherAppWidgetHostView widget = widget(content);
        follow();
        assertCut(widget, new Rect(14, 14, 386, 186), px(20));
        assertEquals("the shape itself has the radius", px(20),
                ((GradientDrawable) ((InsetDrawable) card.getBackground()).getDrawable()).getCornerRadius(), 0.01f);
    }

    @Test public void aHeadAndAFootWithCornersOfTheirOwnMakeOneCard() {
        LinearLayout content = new LinearLayout(home);
        content.setOrientation(LinearLayout.VERTICAL);
        for (float[] radii : new float[][] {{50, 50, 50, 50, 0, 0, 0, 0}, {0, 0, 0, 0, 50, 50, 50, 50}}) {
            GradientDrawable half = shape(0);
            half.setCornerRadii(radii);
            View part = new View(home);
            part.setBackground(half);
            content.addView(part, new LinearLayout.LayoutParams(400, 100));
        }
        LauncherAppWidgetHostView widget = widget(content);
        assertEquals(0, alphaAt(widget, 12, 12));
        follow();
        assertCut(widget, new Rect(0, 0, 400, 200), px(20));
        for (int x : new int[] {12, 387}) for (int y : new int[] {12, 187}) assertEquals(255, alphaAt(widget, x, y));
    }

    @Test public void contentThatComesWithoutALayoutIsLookedAtBeforeItIsDrawn() {
        View card = new View(home);
        card.setBackground(shape(0));
        LauncherAppWidgetHostView widget = widget(card);
        home.mWorkspace.layout(0, 0, 1280, 720);
        items.getParent().requestLayout();
        ((View) items.getParent()).layout(0, 0, 1280, 720);
        place(widget, 0, 0, 400, 200);
        follow();
        GradientDrawable next = shape(48);
        card.setBackground(next);
        assertTrue(widget.isDirty());
        home.getWindow().getDecorView().getViewTreeObserver().dispatchOnPreDraw();
        assertEquals(px(20), next.getCornerRadius(), 0.01f);
    }

    @Test public void aRoundDialStaysRound() {
        ImageView dial = new ImageView(home);
        dial.setImageDrawable(picture(200, 200, 0, 100));
        LauncherAppWidgetHostView widget = widget(dial);
        follow();
        assertFalse(widget.getClipToOutline());
        assertEquals(0, alphaAt(widget, 110, 10));
    }

    // ---------------------------------------------------------------- the launcher's own

    @Test public void theDateMusicAndRadioAreRoundedAndTheirBackgroundFillsASmallerCorner() {
        for (int id : new int[] {R.id.absolute_time, R.id.absolute_music, R.id.absolute_radio}) {
            items.removeAllViews();
            Drawable picture = new ColorDrawable(Color.GRAY);
            View widget = own(id, picture);
            if (corners() == null) follow();
            else radius(20);
            assertCut(widget, new Rect(0, 0, 400, 200), px(20));
            assertSame("the cut is enough", picture, widget.getBackground());
            radius(0);
            assertCut(widget, new Rect(0, 0, 400, 200), 0f);
            assertTrue(widget.getBackground() instanceof SpilledBackground);
            widget.getBackground().setBounds(0, 0, 400, 200);
            assertEquals(new Rect(-5, -5, 405, 205), picture.getBounds());
            assertEquals("the content stays where it is", 0, widget.getPaddingLeft());
            radius(20);
            assertSame(picture, widget.getBackground());
        }
    }

    @Test public void anotherBackgroundIsTakenAndTheStockLayoutGivesAllBack() {
        View widget = own(R.id.absolute_music, new ColorDrawable(Color.GRAY));
        prefs.edit().putInt(Keys.WIDGET_CORNER_RADIUS, 0).apply();
        follow();
        assertTrue(widget.getBackground() instanceof SpilledBackground);
        Drawable chosen = new RoundedColorDrawable(Color.RED, RoundedColorDrawable.WIDGET_CORNERS);
        widget.setBackground(chosen);
        radius(0);
        assertSame(chosen, ((SpilledBackground) widget.getBackground()).getDrawable());
        prefs.edit().putBoolean(Keys.USER_LAYOUT, false).apply();
        radius(0);
        assertSame(chosen, widget.getBackground());
        assertFalse(widget.getClipToOutline());
        assertNotNull("back with the user's layout", corners());
    }

    @Test public void iconsAndPanesAreNotTouched() {
        View other = own(R.id.popup_preview, new ColorDrawable(Color.GRAY));
        follow();
        assertFalse(other.getClipToOutline());
    }
}
