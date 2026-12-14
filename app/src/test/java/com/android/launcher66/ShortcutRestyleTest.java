package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import android.content.Context;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.widget.FrameLayout;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** A saved "Edit shortcut" changes the views of that one shortcut only (ShortcutRestyle). */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class ShortcutRestyleTest {

    private static BubbleTextView icon(Context c, long id, String title) {
        ShortcutInfo info = new ShortcutInfo();
        info.id = id;
        info.title = title;
        BubbleTextView view = new BubbleTextView(c);
        view.setTag(info);
        view.setText(title);
        Drawable picture = new ColorDrawable(0xff00ff00);
        picture.setBounds(0, 0, 72, 72);
        view.setCompoundDrawables(null, picture, null, null);
        return view;
    }

    @Test public void onlyTheViewsOfTheEditedShortcutAreFound() {
        Context c = RuntimeEnvironment.getApplication();
        FrameLayout page = new FrameLayout(c);
        BubbleTextView maps = icon(c, 7, "Maps");
        page.addView(icon(c, 3, "Music"));
        page.addView(maps);
        page.addView(icon(c, 8, "Radio"));
        List<ShortcutRestyle.Target> found = new ArrayList<>();
        ShortcutRestyle.find(page, 7, found);
        assertEquals(1, found.size());
        assertSame(maps, found.get(0).view);
        assertSame(maps.getTag(), found.get(0).info);
    }

    @Test public void theNewNameAndPictureKeepTheIconsSize() {
        Context c = RuntimeEnvironment.getApplication();
        BubbleTextView maps = icon(c, 7, "Maps");
        Drawable picture = new ColorDrawable(0xffff0000);
        picture.setBounds(0, 0, 192, 192);
        maps.applyShortcutStyle(picture, "Navigation");
        assertEquals("Navigation", maps.getText().toString());
        assertSame(picture, maps.getCompoundDrawables()[1]);
        assertEquals(new Rect(0, 0, 72, 72), picture.getBounds());
    }
}
