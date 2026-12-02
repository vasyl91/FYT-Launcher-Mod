package com.android.launcher66;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import android.app.Activity;
import android.graphics.Bitmap;
import android.widget.FrameLayout;
import android.widget.ImageView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * The owner on the A55, 2026-12-02: the widget list's previews were empty after the open app had been scrolled off and
 * back. RecyclerView takes the content off the window and puts the same views back without binding them again, and a
 * PagedViewWidget cleared its preview whenever it left the window. A cell of the list keeps it; a cell of the pager
 * still lets it go.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class PagedViewWidgetListTest {

    private static PagedViewWidget cell(Activity activity, boolean inList) {
        PagedViewWidget cell = new PagedViewWidget(activity);
        ImageView image = new ImageView(activity);
        image.setId(R.id.widget_preview);
        cell.addView(image);
        if (inList) {
            cell.useInList();
        }
        image.setImageDrawable(new FastBitmapDrawable(Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888)));
        return cell;
    }

    private static ImageView image(PagedViewWidget cell) {
        return cell.findViewById(R.id.widget_preview);
    }

    @Test
    public void aCellOfTheListKeepsItsPreviewOffTheWindowAndBack() {
        PagedViewWidget.setDeletePreviewsWhenDetachedFromWindow(true);
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout frame = new FrameLayout(activity);
        activity.setContentView(frame);
        PagedViewWidget cell = cell(activity, true);
        Object preview = image(cell).getDrawable();
        frame.addView(cell);
        frame.removeView(cell);
        assertSame("kept while off the window", preview, image(cell).getDrawable());
        frame.addView(cell);
        assertSame("shown again as it was", preview, image(cell).getDrawable());
    }

    @Test
    public void aCellOfThePagerStillLetsItsPreviewGo() {
        PagedViewWidget.setDeletePreviewsWhenDetachedFromWindow(true);
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout frame = new FrameLayout(activity);
        activity.setContentView(frame);
        PagedViewWidget cell = cell(activity, false);
        assertNotNull(image(cell).getDrawable());
        frame.addView(cell);
        frame.removeView(cell);
        assertNull(image(cell).getDrawable());
    }
}
