package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.MotionEvent;
import android.view.View.MeasureSpec;

import com.android.launcher66.IconPlace;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.List;

/** The control "Icon position": what a touch on it does. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestLauncherApplication.class, qualifiers = "xhdpi")
public class IconPlaceViewTest {

    private final List<Integer> moves = new ArrayList<>();

    private IconPlaceView view(int place) {
        Context context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.SettingsTheme);
        IconPlaceView view = new IconPlaceView(context, null);
        view.show(place, moves::add);
        view.measure(MeasureSpec.makeMeasureSpec(2000, MeasureSpec.AT_MOST), 0);
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
        return view;
    }

    private static boolean tap(IconPlaceView view, float x, float y) {
        float px = x * view.getWidth(), py = y * view.getHeight();
        MotionEvent down = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, px, py, 0);
        boolean taken = view.dispatchTouchEvent(down);
        if (taken) view.dispatchTouchEvent(MotionEvent.obtain(0, 50, MotionEvent.ACTION_UP, px, py, 0));
        return taken;
    }

    @Test public void anArrowMovesTheIconAndTheOppositeOneBringsItBack() {
        IconPlaceView view = view(4);
        assertTrue(tap(view, 0.16f, 0.16f));
        assertEquals(0, view.place());
        assertTrue(tap(view, 0.84f, 0.84f));
        assertEquals(4, view.place());
        assertTrue(tap(view, 0.5f, 0.03f));
        assertEquals(IconPlace.TOP, view.place());
        assertEquals(List.of(0, 4, 1), moves);
    }

    @Test public void aFingerJustPastAHeadStillMeansTheArrow() {
        // The square of the control is the view without its room; a head lies on the edge of the square
        IconPlaceView view = view(4);
        float room = (view.getWidth() - 2f * com.android.launcher66.BadgePreview.iconSizePx(view.getContext())) / 2;
        assertTrue(room >= 11f * view.getResources().getDisplayMetrics().density);
        assertTrue("above the upper head", tap(view, 0.5f, 0.2f * room / view.getHeight()));
        assertEquals(IconPlace.TOP, view.place());
        assertTrue("beside the right head", tap(view, 1 - 0.2f * room / view.getWidth(), 0.3f));
        assertEquals(2, view.place());
    }

    @Test public void aTouchBesideTheArrowsCountsByItsFieldAndOneOnTheIconIsTheLists() {
        IconPlaceView view = view(0);
        assertFalse("the icon", tap(view, 0.2f, 0.2f));
        view.setEnabled(false);
        assertFalse(tap(view, 0.84f, 0.84f));
        assertEquals(0, view.place());
        assertTrue(moves.isEmpty());
        view.setEnabled(true);
        assertTrue("a corner without an arrow", tap(view, 0.99f, 0.01f));
        assertEquals(1, view.place());
    }

    @Test public void theLineIsTenDpOfTheSettingsAndKeepsItsRoom() {
        IconPlaceView view = view(4);
        float dp = view.getResources().getDisplayMetrics().density;
        android.graphics.Bitmap drawn = android.graphics.Bitmap.createBitmap(view.getWidth(), view.getHeight(),
                android.graphics.Bitmap.Config.ARGB_8888);
        view.draw(new android.graphics.Canvas(drawn));
        // Across the arrow to the left, between the icon and the head
        int side = Math.round(view.getWidth() - 24 * dp);
        int x = Math.round(12 * dp + side * 0.25f - 12 * dp), wide = 0;
        for (int y = view.getHeight() / 2 - Math.round(12 * dp); y <= view.getHeight() / 2 + 12 * dp; y++) {
            if (android.graphics.Color.alpha(drawn.getPixel(x, y)) > 127) wide++;
        }
        float line = Math.min(10 * dp, 0.05f * side);
        assertEquals(line, wide, 1.5f);
        for (int i = 0; i < view.getWidth(); i++) {
            assertEquals("nothing is cut off at the edge", 0, drawn.getPixel(i, 0));
            assertEquals(0, drawn.getPixel(0, i));
        }
    }
}
