package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class DrawerBadgeRoomTest {

    @Test
    @Config(qualifiers = "port-450dpi")
    public void maxLabelAndOutlinedBadgeOnPortraitPhone() {
        checkDrawer(1080, 2340, 154, 12);
    }

    @Test
    @Config(qualifiers = "land-240dpi")
    public void maxLabelAndOutlinedBadgeOnLandscapeHeadUnit() {
        checkDrawer(2000, 1200, 132, 8);
    }

    private void checkDrawer(int width, int height, int icon, int rows) {
        // PagedViewIcon measures against the process-wide profile size. Other tests
        // may have initialized a smaller device profile in the same sandbox.
        int previous = Utilities.sIconTextureWidth;
        try {
            Utilities.sIconTextureWidth = icon;
            checkBadgeSpacing(width, height, icon, rows);
        } finally {
            Utilities.sIconTextureWidth = previous;
        }
    }

    private void checkBadgeSpacing(int width, int height, int icon, int rows) {
        Context context = RuntimeEnvironment.getApplication();
        float density = context.getResources().getDisplayMetrics().density;
        DrawerTopGeometry top = DrawerTopGeometry.of(width, height, density);
        for (BadgeGeometry.Position position : BadgeGeometry.Position.values()) {
            DrawerBadgeRoom room = new DrawerBadgeRoom(icon, true, position, density, top.labelGap(), top.gap());
            PagedViewIcon view = (PagedViewIcon) LayoutInflater.from(context)
                    .inflate(R.layout.apps_customize_application, new FrameLayout(context), false);
            view.setLabelLayout(50, room.labelGap);
            ColorDrawable picture = new ColorDrawable();
            picture.setBounds(0, 0, icon, icon);
            view.setCompoundDrawables(null, picture, null, null);
            view.setText("Długa nazwa aplikacji");
            int column = View.MeasureSpec.makeMeasureSpec(width / 7, View.MeasureSpec.EXACTLY);
            view.measure(column, View.MeasureSpec.UNSPECIFIED);
            int content = view.getMeasuredHeight();
            int available = height - top.box() - top.strip() - 3 * top.gap() - room.firstRowTop;
            int stride = DrawerRows.height(available, rows, content, room.rowGap);
            int pageRows = DrawerRows.pageRows(available, rows, stride);
            assertTrue(pageRows * stride <= available);
            assertTrue(pageRows == rows || (pageRows + 1) * stride > available);
            view.measure(column, View.MeasureSpec.makeMeasureSpec(stride, View.MeasureSpec.EXACTLY));
            view.layout(0, 0, view.getMeasuredWidth(), stride);

            assertEquals(icon, picture.getBounds().height());
            BadgeDrawable badge = new BadgeDrawable(context);
            badge.setBounds(0, view.getPaddingTop(), icon, view.getPaddingTop() + icon);
            badge.set(100, new BadgeStyle(true, position, BadgeGeometry.MAX_PERCENT, 50, 0, true,
                    BadgeGeometry.MAX_OUTSIDE_SHARE), BadgePlace.DRAWER, 0);
            float[] rect = badge.badgeRect();
            int textTop = view.getTotalPaddingTop();
            int textBottom = textTop + view.getLayout().getHeight();
            float stroke = density / 2f;
            assertTrue(position.toString(), textTop - rect[3] - stroke >= 2 * density);
            assertTrue(position.toString(), stride + rect[1] - stroke - textBottom >= 2 * density);
            assertTrue(position.toString(), room.firstRowTop + rect[1] - stroke >= 0);
        }
    }

    @Test
    public void disabledBadgesKeepNormalGaps() {
        for (BadgeGeometry.Position position : BadgeGeometry.Position.values()) {
            DrawerBadgeRoom room = new DrawerBadgeRoom(154, false, position, 2.8125f, 4, 23);
            assertEquals(0, room.firstRowTop);
            assertEquals(4, room.labelGap);
            assertEquals(23, room.rowGap);
        }
    }
}
