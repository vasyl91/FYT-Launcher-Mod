package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.View.MeasureSpec;
import android.widget.FrameLayout;

import com.android.launcher66.settings.Keys;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.util.ReflectionHelpers;

/** "Label" off: the names are gone from the icons, with the room they took. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class IconLabelsTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final int ANY = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);

    private Launcher launcher;
    private HomePrefs prefs;

    @Before public void home() {
        launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        ReflectionHelpers.setField(launcher, "mDragController", new DragController(launcher));
        prefs = HomePrefs.of(launcher);
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).putString(Keys.WORKSPACE_TEXT_SIZE, "28")
                .remove(IconLabels.HOME).remove(IconLabels.DRAWER).apply();
    }

    private View inflate(int layout) {
        return LayoutInflater.from(launcher).inflate(layout, new FrameLayout(launcher), false);
    }

    private BubbleTextView homeIcon() {
        BubbleTextView icon = (BubbleTextView) inflate(R.layout.application);
        icon.setCompoundDrawables(null, picture(60), null, null);
        icon.setText("Example");
        return icon;
    }

    private static Drawable picture(int size) {
        Drawable picture = new ColorDrawable();
        picture.setBounds(0, 0, size, size);
        return picture;
    }

    private PagedViewIcon drawerIcon() {
        PagedViewIcon icon = (PagedViewIcon) inflate(R.layout.apps_customize_application);
        icon.setLabelLayout(18, 10);
        icon.setCompoundDrawables(null, picture(60), null, null);
        icon.setLabel("Example");
        icon.measure(ANY, ANY);
        return icon;
    }

    @Test public void theNamesAreShownUnlessTheirOwnSwitchIsOff() {
        assertEquals("Example", homeIcon().getText().toString());
        assertNull(homeIcon().getContentDescription());
        assertEquals("Example", drawerIcon().getText().toString());
        assertTrue(CellLayout.iconLabelHeight(prefs) > 28);

        prefs.edit().putBoolean(IconLabels.HOME, false).apply();
        BubbleTextView home = homeIcon();
        assertEquals("", home.getText().toString());
        assertEquals("a screen reader still names it", "Example", home.getContentDescription().toString());
        assertEquals("the icon can use the whole cell", 0, CellLayout.iconLabelHeight(prefs));
        assertFalse(IconLabels.hiddenOn(drawerIcon()));

        prefs.edit().putBoolean(IconLabels.HOME, true).putBoolean(IconLabels.DRAWER, false).apply();
        assertFalse(IconLabels.hiddenOn(homeIcon()));
        PagedViewIcon drawer = drawerIcon();
        assertEquals("", drawer.getText().toString());
        assertEquals("Example", drawer.getContentDescription().toString());
    }

    @Test public void theStockLayoutShowsThem() {
        prefs.edit().putBoolean(IconLabels.HOME, false).putBoolean(IconLabels.DRAWER, false)
                .putBoolean(Keys.USER_LAYOUT, false).apply();
        assertEquals("Example", homeIcon().getText().toString());
        assertEquals("Example", drawerIcon().getText().toString());
        assertTrue(IconLabels.shown(prefs, false) && IconLabels.shown(prefs, true));
    }

    @Test public void anIconOfTheDrawerWithoutItsNameIsAsHighAsItsPicture() {
        PagedViewIcon named = drawerIcon();
        prefs.edit().putBoolean(IconLabels.DRAWER, false).apply();
        PagedViewIcon bare = drawerIcon();
        assertEquals(60 + bare.getPaddingTop() + bare.getPaddingBottom(), bare.getMeasuredHeight());
        assertEquals(named.getMeasuredHeight() - named.getLineHeight() - 10, bare.getMeasuredHeight(), 8);
    }

    @Test public void theItemsOfAnOpenFolderEndUnderTheirPictures() {
        int named = folderHeight();
        prefs.edit().putBoolean(IconLabels.HOME, false).apply();
        int bare = folderHeight();
        assertEquals(60, bare);
        assertTrue(named > bare + 20);
    }

    /** The height of a folder of one row in which the cells are higher than the items. */
    private int folderHeight() {
        FolderContent content = new FolderContent(launcher, null);
        content.setCellDimensions(100, 200);
        content.setGridSize(1, 1);
        BubbleTextView item = homeIcon();
        content.addViewToCellLayout(item, -1, 1, new CellLayout.LayoutParams(0, 0, 1, 1), true);
        content.getShortcutsAndWidgets().setRowPadding(false);
        content.measure(MeasureSpec.makeMeasureSpec(100, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(200, MeasureSpec.EXACTLY));
        return content.getMeasuredHeight() - item.getPaddingTop();
    }
}
