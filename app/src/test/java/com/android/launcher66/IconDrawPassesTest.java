package com.android.launcher66;

import static org.junit.Assert.assertEquals;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * An icon of the home screen and of the app drawer draws its picture and name once per pass of the name's shadow:
 * twice with a shadow (the large one, then the small one under the icon), once with a transparent name or without
 * shadows. Before round 36 {@code draw} called {@code super.draw} before {@code drawContent}, one pass more.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class IconDrawPassesTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    /** Counts how often the view draws its icon. */
    private static final class CountingDrawable extends ColorDrawable {
        int draws;

        CountingDrawable() {
            super(Color.RED);
        }

        @Override
        public void draw(Canvas canvas) {
            draws++;
        }
    }

    @Test
    public void drawerPassPreservesIconBoundsAndRestoresTheDrawable() {
        int oldSize = org.robolectric.util.ReflectionHelpers.getStaticField(Utilities.class, "sIconSize");
        int oldWidth = org.robolectric.util.ReflectionHelpers.getStaticField(Utilities.class, "sIconWidth");
        int oldHeight = org.robolectric.util.ReflectionHelpers.getStaticField(Utilities.class, "sIconHeight");
        int textureWidth = Utilities.sIconTextureWidth, textureHeight = Utilities.sIconTextureHeight;
        try {
            Utilities.setIconSize(80);
            org.robolectric.util.ReflectionHelpers.setStaticField(Utilities.class, "sIconSize", 40);
            var drawn = new java.util.ArrayList<android.graphics.Rect>();
            ColorDrawable icon = new ColorDrawable(Color.RED) {
                @Override public void draw(Canvas canvas) {
                    drawn.add(new android.graphics.Rect(getBounds()));
                    super.draw(canvas);
                }
            };
            icon.setBounds(5, 6, 9, 10);
            Utilities.createIconBitmap_minify(icon);
            Utilities.createIconBitmap_minify(icon, new IconCache.DrawerPass().offsets);
            Utilities.createIconBitmap_minify(icon, new Utilities.IconOffsets(1, 2, 3));
            assertEquals(drawn.get(0), drawn.get(1));
            assertEquals(new android.graphics.Rect(18, 17, 56, 55), drawn.get(2));
            assertEquals(new android.graphics.Rect(5, 6, 9, 10), icon.getBounds());
        } finally {
            org.robolectric.util.ReflectionHelpers.setStaticField(Utilities.class, "sIconSize", oldSize);
            org.robolectric.util.ReflectionHelpers.setStaticField(Utilities.class, "sIconWidth", oldWidth);
            org.robolectric.util.ReflectionHelpers.setStaticField(Utilities.class, "sIconHeight", oldHeight);
            Utilities.sIconTextureWidth = textureWidth;
            Utilities.sIconTextureHeight = textureHeight;
        }
    }

    private static Context context() {
        return RuntimeEnvironment.getApplication();
    }

    private static int passes(TextView view, int textColor) {
        CountingDrawable icon = new CountingDrawable();
        icon.setBounds(0, 0, 48, 48);
        view.setCompoundDrawables(null, icon, null, null);
        view.setText("Maps");
        view.setTextColor(textColor);
        view.measure(View.MeasureSpec.makeMeasureSpec(120, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(160, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 120, 160);
        icon.draws = 0;
        view.draw(new Canvas(Bitmap.createBitmap(120, 160, Bitmap.Config.ARGB_8888)));
        return icon.draws;
    }

    @Test
    public void outlineAndLongPressWorkOnFirstTouchAndAfterCancellation() {
        LauncherAppState.setApplicationContext(context());
        BubbleTextView view = new BubbleTextView(context());
        view.setClickable(true);
        view.cancelLongPress();
        passes(view, Color.WHITE);
        org.junit.Assert.assertNull(org.robolectric.util.ReflectionHelpers.getField(view, "mTempCanvas"));
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_CANCEL,
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(10, 10, action, 30f, 35f, 0);
            try {
                view.onTouchEvent(event);
                if (action == MotionEvent.ACTION_DOWN) {
                    org.junit.Assert.assertNotNull(org.robolectric.util.ReflectionHelpers.getField(view, "mTempCanvas"));
                    org.junit.Assert.assertNotNull(org.robolectric.util.ReflectionHelpers.getField(view, "mLongPressHelper"));
                }
            } finally {
                event.recycle();
            }
        }
        view.cancelLongPress();
    }

    @Test
    public void aHomeIconDrawsOncePerShadow() {
        assertEquals(2, passes(new BubbleTextView(context()), Color.WHITE));
        assertEquals(1, passes(new BubbleTextView(context()), Color.TRANSPARENT));
    }

    @Test
    public void aHomeIconWithoutShadowsDrawsOnce() {
        BubbleTextView view = new BubbleTextView(context());
        view.setShadowsEnabled(false);
        assertEquals(1, passes(view, Color.WHITE));
    }

    @Test
    public void aDrawerIconDrawsOncePerShadow() {
        assertEquals(2, passes(new PagedViewIcon(context()), Color.WHITE));
        assertEquals(1, passes(new PagedViewIcon(context()), Color.TRANSPARENT));
    }
}
