package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.View.MeasureSpec;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.android.launcher66.settings.Keys;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.util.ReflectionHelpers;

import java.util.ArrayList;
import java.util.List;

/** "Icon position" (IconPlace) in the views of the home screen and of the drawer. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class IconPlaceLayoutTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    private static final int CELL_W = 300, CELL_H = 400, ICON = 60;

    private Launcher launcher;
    private HomePrefs prefs;
    private int texture;

    @Before public void home() {
        launcher = Robolectric.buildActivity(Launcher.class).get();
        LauncherAppState.setApplicationContext(launcher);
        LauncherAppState.getInstance().initDynamicGrid(launcher, 800, 480, 800, 480, 800, 480);
        ReflectionHelpers.setField(launcher, "mDragController", new DragController(launcher));
        prefs = HomePrefs.of(launcher);
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).remove(IconPlace.HOME).remove(IconPlace.DRAWER)
                .remove(IconLabels.DRAWER).apply();
        texture = Utilities.sIconTextureWidth;
        Utilities.sIconTextureWidth = ICON;
    }

    @After public void restore() {
        Utilities.sIconTextureWidth = texture;
    }

    private static Drawable picture() {
        Drawable picture = new ColorDrawable();
        picture.setBounds(0, 0, ICON, ICON);
        return picture;
    }

    /** One icon in the second cell of the first row of a page with this place. */
    private View homeIcon(int place, int namePx) {
        CellLayout page = new CellLayout(launcher);
        page.setCellDimensions(CELL_W, CELL_H);
        page.setGridSize(2, 2);
        page.getShortcutsAndWidgets().setRowPadding(false);
        page.getShortcutsAndWidgets().setIconPlace(place, namePx);
        BubbleTextView icon = (BubbleTextView) LayoutInflater.from(launcher).inflate(R.layout.application,
                new FrameLayout(launcher), false);
        icon.setCompoundDrawables(null, picture(), null, null);
        icon.setText("Example");
        page.addViewToCellLayout(icon, -1, 1, new CellLayout.LayoutParams(1, 0, 1, 1), true);
        for (int pass = 0; pass < 2; pass++) {
            // Measured again, as after any request: the place must not add up
            icon.forceLayout();
            page.getShortcutsAndWidgets().forceLayout();
            page.forceLayout();
            page.measure(MeasureSpec.makeMeasureSpec(2 * CELL_W, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(2 * CELL_H, MeasureSpec.EXACTLY));
            page.layout(0, 0, 2 * CELL_W, 2 * CELL_H);
        }
        return icon;
    }

    @Test public void withoutAChoiceTheIconFillsItsCellAsBefore() {
        View icon = homeIcon(IconPlace.NONE, 0);
        assertEquals(CELL_W, icon.getLeft());
        assertEquals(CELL_W, icon.getWidth());
        assertEquals(CELL_H, icon.getHeight());
    }

    @Test public void aChosenPlaceMovesTheIconWithItsNameInTheCell() {
        for (int place = 0; place < 9; place++) {
            View icon = homeIcon(place, 20);
            assertEquals(120, icon.getWidth());
            assertEquals(ICON + 30, icon.getHeight());
            assertEquals(0, icon.getPaddingTop());
            assertEquals(CELL_W + (CELL_W - 120) * IconPlace.column(place) / 2, icon.getLeft());
            assertEquals((CELL_H - ICON - 30) * IconPlace.row(place) / 2, icon.getTop());
        }
        View bare = homeIcon(8, 0);
        assertEquals(2 * CELL_W, bare.getRight());
        assertEquals(CELL_H, bare.getBottom());
        assertEquals(ICON, bare.getWidth());
    }

    @Test public void aFolderIsMadeOverTheIconNotOverTheMiddleOfTheCell() {
        View icon = homeIcon(8, 0);
        CellLayout page = (CellLayout) icon.getParent().getParent();
        assertEquals(0f, page.getDistanceFromCell(2 * CELL_W - ICON / 2f, CELL_H - ICON / 2f, new int[]{1, 0}), 1f);
        assertTrue(page.getDistanceFromCell(1.5f * CELL_W, CELL_H / 2f, new int[]{1, 0}) > 100f);
    }

    @Test public void theDrawersListKeepsItsRowsAndMovesTheIconsInThem() {
        PagedViewIcon before = drawerIcon();
        ViewGroup list = (ViewGroup) before.getParent();
        assertNull(before.placeIn(200, 400));
        assertEquals(200, before.getWidth());
        int row = list.getChildAt(4).getTop() - list.getChildAt(0).getTop();
        assertEquals(before.getHeight(), row);

        prefs.edit().putInt(IconPlace.DRAWER, 8).apply();
        PagedViewIcon placed = drawerIcon();
        ViewGroup placedList = (ViewGroup) placed.getParent();
        assertEquals("rows as high as before", row,
                placedList.getChildAt(4).getTop() - placedList.getChildAt(0).getTop());
        assertTrue(placed.getWidth() < 200 && placed.getWidth() >= ICON);
        assertEquals(before.getRight(), placed.getRight());
        assertEquals(before.getBottom(), placed.getBottom());
        assertEquals("the picture keeps its size", ICON, placed.getCompoundDrawables()[1].getBounds().width());
        assertEquals("an opened folder takes the size of the cell", before.getWidth(), placed.cellWidth());

        prefs.edit().putInt(IconPlace.DRAWER, 0).putBoolean(IconLabels.DRAWER, false).apply();
        PagedViewIcon bare = drawerIcon();
        assertEquals(before.getLeft(), bare.getLeft());
        assertEquals(before.getTop(), bare.getTop());
        assertEquals(ICON, bare.getWidth());
        assertEquals(ICON, bare.getHeight());
    }

    /** The first icon of a vertical list of four columns, 800 pixels wide between its sides. */
    private PagedViewIcon drawerIcon() {
        AppsVerticalView list = new AppsVerticalView(launcher);
        list.setGrid(4, 3);
        list.setLabelLayout(14, new DrawerBadgeRoom(ICON, false, BadgeStyle.load(launcher).position, 1f, 4, 10));
        List<AppInfo> apps = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            AppInfo app = new AppInfo();
            app.title = "App " + i;
            app.iconBitmap = android.graphics.Bitmap.createBitmap(ICON, ICON, android.graphics.Bitmap.Config.ARGB_8888);
            app.componentName = new android.content.ComponentName("example.app" + i, "Main");
            app.intent = new android.content.Intent().setComponent(app.componentName);
            apps.add(app);
        }
        list.setApps(apps);
        int width = 800 + 2 * list.list().getPaddingLeft();
        list.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(1200, MeasureSpec.EXACTLY));
        list.layout(0, 0, width, 1200);
        return (PagedViewIcon) list.list().getChildAt(0);
    }
}
