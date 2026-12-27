package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/** The search field of the app drawer (F3): it tells every change of the text, and closing the drawer empties it. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class AppSearchBarTest {

    @Test
    public void everyChangeOfTheTextIsToldAsItIsTyped() {
        AppSearchBar bar = new AppSearchBar(RuntimeEnvironment.getApplication());
        final List<String> told = new ArrayList<>();
        bar.setListener(told::add);
        bar.type("map");
        bar.type("maps");
        assertEquals(2, told.size());
        assertEquals("maps", told.get(1));
        assertEquals("maps", bar.query());
    }

    @Test
    public void clearingEmptiesTheFieldAndTellsTheEmptyText() {
        AppSearchBar bar = new AppSearchBar(RuntimeEnvironment.getApplication());
        final List<String> told = new ArrayList<>();
        bar.setListener(told::add);
        bar.type("cam");
        bar.clear();
        assertEquals("", bar.query());
        assertEquals("", told.get(told.size() - 1));
    }

    @Test
    public void theFieldDoesNotTakeTheFocusUntilItIsTouched() {
        AppSearchBar bar = new AppSearchBar(RuntimeEnvironment.getApplication());
        assertFalse("no focus, so no keyboard, before a touch", bar.findFocus() != null);
    }

    /**
     * With the status bar hidden the page lies under the camera cutout, and from Android 15 QPR2 a window's visible insets
     * have the cutout at their top. With the keyboard at their bottom the system looked whether the focused field is in
     * between, and moved the whole window down until it was. Asked here of the framework's own ViewRootImpl.
     */
    @Test
    public void theKeyboardDoesNotMoveTheWindowForAFieldUnderTheCutout() throws Exception {
        assertEquals("a plain field at that place moves it", -CUTOUT, panFor(new EditText(activity()), null));

        AppSearchBar bar = new AppSearchBar(activity());
        assertEquals("the keyboard opens", 0, panFor(bar, null));
        bar.type("map");
        assertEquals("the text is typed", 0, panFor(bar, null));
        assertEquals("the cursor asks to be in view", 0, panFor(bar, EditText::requestRectangleOnScreen));
    }

    /** Up to Android 10 the status bar itself comes with the keyboard, over the field: the window still makes room for it. */
    @Test
    public void upToAndroid10TheFieldStillAsksForItsPlace() {
        assertFalse(AppSearchBar.staysPut(29));
        assertTrue(AppSearchBar.staysPut(30));
    }

    private static final int CUTOUT = 90;
    private Activity mActivity;

    private Activity activity() {
        if (mActivity == null) mActivity = Robolectric.buildActivity(Activity.class).setup().get();
        return mActivity;
    }

    private interface CursorRequest {
        boolean ask(EditText field, Rect cursor);
    }

    /** How far the window is scrolled with the field focused at its top, the cutout above and the keyboard below. */
    private int panFor(View bar, CursorRequest request) throws Exception {
        FrameLayout page = new FrameLayout(activity());
        // The bar of the question before is still on the page of that one.
        if (bar.getParent() instanceof ViewGroup before) before.removeView(bar);
        page.addView(bar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        activity().setContentView(page);
        View decor = activity().getWindow().getDecorView();
        EditText field = bar instanceof EditText edit ? edit : fieldOf((ViewGroup) bar);
        assertNotNull(field);
        field.setPadding(0, 0, 0, 0);
        field.setGravity(android.view.Gravity.TOP);
        bar.setPadding(0, 0, 0, 0);
        field.setFocusableInTouchMode(true);
        decor.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 1080, 2340);
        assertTrue(field.requestFocus());

        Object root = decor.getParent();
        Object info = read(View.class, decor, "mAttachInfo");
        ((Rect) read(info.getClass(), info, "mContentInsets")).set(0, CUTOUT, 0, 0);
        ((Rect) read(info.getClass(), info, "mVisibleInsets")).set(0, CUTOUT, 0, 900);
        write(root, "mScrollY", 0);
        write(root, "mLastScrolledFocus", null);
        java.lang.reflect.Method scroll = root.getClass().getDeclaredMethod("scrollToRectOrFocus", Rect.class, boolean.class);
        scroll.setAccessible(true);
        scroll.invoke(root, null, true);
        if (request != null) request.ask(field, new Rect(0, 0, 4, 40));
        return (int) read(root.getClass(), root, "mScrollY");
    }

    private static EditText fieldOf(ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof EditText field) return field;
            if (child instanceof ViewGroup inner && fieldOf(inner) != null) return fieldOf(inner);
        }
        return null;
    }

    private static Object read(Class<?> owner, Object of, String name) throws Exception {
        java.lang.reflect.Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(of);
    }

    private static void write(Object of, String name, Object value) throws Exception {
        java.lang.reflect.Field field = of.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(of, value);
    }
}
