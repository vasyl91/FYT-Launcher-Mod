package com.android.launcher66;

import static org.junit.Assert.*;

import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.InsetDrawable;
import android.view.View;
import android.widget.ImageView;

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

/** A closed folder of the home screen with the look chosen in "Folders" (FolderLook). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = TestLauncherApplication.class, qualifiers = "w800dp-h480dp-land-mdpi",
        shadows = LauncherStrictMode.Screens.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FolderLookViewTest {
    private static final int VIEW = 120, PICTURE = 100;
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private Launcher home;
    private SharedPreferences prefs;
    private CellLayout page;

    @Before public void setup() {
        home = Robolectric.buildActivity(Launcher.class).get();
        prefs = home.mPrefs = HomePrefs.of(home);
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).putString(Keys.WORKSPACE_TEXT_SIZE, "14").apply();
        LauncherAppState.setApplicationContext(home);
        LauncherAppState state = LauncherAppState.getInstance();
        state.initDynamicGrid(home, 800, 480, 800, 480, 800, 480);
        ReflectionHelpers.setField(home, "mModel", state.getModel());
        Utilities.setIconSize(40);
        Launcher.workspaceIconAndFolderSize = PICTURE;
        DragController controller = new DragController(home);
        ReflectionHelpers.setField(home, "mDragController", controller);
        home.mDragLayer = new DragLayer(home, null);
        home.mDragLayer.setup(home, controller);
        home.setContentView(home.mDragLayer);
        Workspace workspace = home.mWorkspace = new Workspace(home, null);
        ReflectionHelpers.setField(workspace, "mDragController", controller);
        workspace.disableLayoutTransitions();
        workspace.insertNewWorkspaceScreen(17);
        page = workspace.getScreenWithId(17);
    }

    private static int color(int i) {
        return Color.HSVToColor(new float[] {i * 35, 1, 1});
    }

    private FolderIcon folder(int apps) {
        FolderInfo info = new FolderInfo();
        info.title = "Travel";
        for (int i = 0; i < apps; i++) {
            ShortcutInfo app = new ShortcutInfo();
            app.id = 100 + i;
            app.title = "App " + i;
            app.itemType = LauncherSettings.Favorites.ITEM_TYPE_APPLICATION;
            app.intent = new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName("test.app" + i, "Main"));
            Bitmap icon = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888);
            icon.eraseColor(color(i));
            app.setIcon(icon);
            app.cellX = i % 3;
            app.cellY = i / 3;
            info.contents.add(app);
        }
        return FolderIcon.fromXml(R.layout.folder_icon, home, page, info, null);
    }

    private static Bitmap draw(FolderIcon icon) {
        int exact = View.MeasureSpec.makeMeasureSpec(VIEW, View.MeasureSpec.EXACTLY);
        icon.measure(exact, View.MeasureSpec.makeMeasureSpec(VIEW + 40, View.MeasureSpec.EXACTLY));
        icon.layout(0, 0, VIEW, VIEW + 40);
        Bitmap picture = Bitmap.createBitmap(VIEW, VIEW + 40, Bitmap.Config.ARGB_8888);
        icon.draw(new Canvas(picture));
        return picture;
    }

    private static int[] box(Bitmap picture, int color) {
        int[] box = {VIEW, VIEW + 40, -1, -1};
        for (int x = 0; x < picture.getWidth(); x++) {
            for (int y = 0; y < picture.getHeight(); y++) {
                if (picture.getPixel(x, y) != color) continue;
                box[0] = Math.min(box[0], x);
                box[1] = Math.min(box[1], y);
                box[2] = Math.max(box[2], x);
                box[3] = Math.max(box[3], y);
            }
        }
        return box;
    }

    private static ImageView body(FolderIcon icon) {
        return icon.findViewById(R.id.preview_background);
    }

    private static BubbleTextView name(FolderIcon icon) {
        return icon.findViewById(R.id.folder_icon_name);
    }

    @Test public void withoutAChoiceTheFolderIsWhatItWas() {
        FolderIcon icon = folder(9);
        assertEquals(3, ((Object[]) ReflectionHelpers.getField(icon, "mClosedPreview")).length);
        assertFalse(body(icon).getDrawable() instanceof InsetDrawable);
        Bitmap picture = draw(icon);
        // The settings' sample has the same places as the arithmetic of the folder itself (4 px of padding apart)
        FolderPreviewLayout.Place[] places = FolderPreviewLayout.usual(9);
        int[] front = box(picture, color(0));
        int left = body(icon).getLeft(), top = body(icon).getTop();
        assertEquals(left + places[0].left() * PICTURE, front[0], 5);
        assertEquals(top + places[0].top() * PICTURE, front[1], 9);
        assertEquals(places[0].size() * PICTURE, front[2] - front[0] + 1, 8);
        assertEquals("the fourth is not drawn", -1, box(picture, color(3))[2]);
        FolderIcon.FolderRingAnimator ring = icon.mFolderRingAnimator;
        assertSame(FolderIcon.FolderRingAnimator.sSharedOuterRingDrawable, ring.outerRing());
        assertSame(FolderIcon.FolderRingAnimator.sSharedInnerRingDrawable, ring.innerRing());
    }

    @Test public void everyLayoutDrawsItsIconsAtItsPlacesInTheBody() {
        for (String shape : new String[] {FolderLook.DEFAULT_SHAPE, "Round", "Pentagon"}) {
            for (FolderPreviewLayout layout : FolderPreviewLayout.values()) {
                prefs.edit().putString(FolderLook.LAYOUT, layout.id).putString(FolderLook.SHAPE, shape).apply();
                FolderLook look = FolderLook.of(prefs);
                if (look.usual()) continue;
                FolderIcon icon = folder(9);
                assertEquals(!FolderLook.DEFAULT_SHAPE.equals(shape), body(icon).getDrawable() instanceof InsetDrawable);
                Bitmap picture = draw(icon);
                float edge = PICTURE * FolderLook.INSET, side = PICTURE - 2 * edge;
                float left = body(icon).getLeft() + edge, top = body(icon).getTop() + edge;
                FolderPreviewLayout.Place first = look.places(9)[0];
                int[] front = box(picture, color(0));
                String what = layout + " in " + shape;
                // Nothing covers the first one
                assertEquals(what, left + first.left() * side, front[0], 2);
                assertEquals(what, top + first.top() * side, front[1], 2);
                assertEquals(what, left + first.right() * side, front[2] + 1, 2);
                assertEquals(what, top + first.bottom() * side, front[3] + 1, 2);
                for (int i = 0; i < 9; i++) {
                    assertEquals(what + ", icon " + i, i < layout.count, box(picture, color(i))[2] >= 0);
                }
            }
        }
    }

    @Test public void theOpenedFolderDrawsTheSameClosedPicture() {
        prefs.edit().putString(FolderLook.LAYOUT, "radial_5").apply();
        FolderIcon icon = folder(4);
        assertEquals(4, ((Object[]) ReflectionHelpers.getField(icon, "mClosedPreview")).length);
        FolderPreviewLayout.Place[] places = FolderLook.of(prefs).places(4);
        assertEquals("a ring of four", 0.5f, places[2].x(), 1e-4f);
    }

    @Test public void theRingsOfADragHaveTheShape() {
        prefs.edit().putString(FolderLook.SHAPE, "Flower").apply();
        for (FolderIcon.FolderRingAnimator ring : new FolderIcon.FolderRingAnimator[] {
                folder(2).mFolderRingAnimator, new FolderIcon.FolderRingAnimator(home, null)}) {
            assertTrue(ring.outerRing() instanceof InsetDrawable);
            assertTrue(ring.innerRing() instanceof InsetDrawable);
            assertSame(ring.innerRing(), ring.innerRing());
        }
    }

    @Test public void aShapeHasTheColourOfTheUsualPicture() {
        assertColourOfThePicture();
    }

    /** The pictures of larger screens, a head unit's among them, are dark. */
    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    public void aShapeIsDarkWhereTheUsualPictureIs() {
        assertColourOfThePicture();
        assertTrue(Color.red(home.getColor(R.color.folder_shape_body)) < 60);
    }

    private void assertColourOfThePicture() {
        int[] seen = new int[2];
        for (int i = 0; i < 2; i++) {
            prefs.edit().putString(FolderLook.SHAPE, i == 0 ? FolderLook.DEFAULT_SHAPE : "Round").apply();
            Bitmap picture = draw(folder(0));
            seen[i] = picture.getPixel(VIEW / 2, body(folder(0)).getPaddingTop() + PICTURE / 2);
        }
        assertEquals(Color.alpha(seen[0]), Color.alpha(seen[1]), 4);
        assertEquals(Color.red(seen[0]), Color.red(seen[1]), 24);
    }

    @Test public void theNameFollowsTheIconsUntilTheFoldersHaveTheirOwn() {
        prefs.edit().putInt(Keys.WORKSPACE_TEXT_COLOR, Color.GREEN).apply();
        BubbleTextView name = name(folder(2));
        assertEquals("Travel", name.getText().toString());
        assertEquals(14, name.getTextSize(), 0);
        assertEquals(Color.GREEN, name.getCurrentTextColor());

        prefs.edit().putString(FolderLook.TEXT_SIZE, "21").putInt(FolderLook.TEXT_COLOR, Color.RED).apply();
        FolderIcon own = folder(2);
        assertEquals(21, name(own).getTextSize(), 0);
        assertEquals(Color.RED, name(own).getCurrentTextColor());
        own.setNameColor(Color.BLUE);
        assertEquals("\"Icon text color\" of the icons leaves it", Color.RED, name(own).getCurrentTextColor());

        prefs.edit().putBoolean(FolderLook.LABEL, false).apply();
        assertEquals("", name(folder(2)).getText().toString());
        prefs.edit().putBoolean(FolderLook.LABEL, true).putBoolean(IconLabels.HOME, false).apply();
        assertEquals("Travel", name(folder(2)).getText().toString());
    }

    @Test public void aPageLeavesRoomForTheLargerName() {
        int icons = CellLayout.iconLabelHeight(prefs);
        assertEquals(14, FolderLook.nameRoomPx(prefs));
        prefs.edit().putString(FolderLook.TEXT_SIZE, "28").apply();
        assertEquals(28, FolderLook.nameRoomPx(prefs));
        assertTrue(CellLayout.iconLabelHeight(prefs) > icons);
        prefs.edit().putString(FolderLook.TEXT_SIZE, "8").apply();
        assertEquals("the icons' names are never cut", icons, CellLayout.iconLabelHeight(prefs));
        prefs.edit().putBoolean(IconLabels.HOME, false).putBoolean(FolderLook.LABEL, false).apply();
        assertEquals(0, CellLayout.iconLabelHeight(prefs));
    }

    @Test public void theStockLayoutHasTheUsualFolder() {
        prefs.edit().putString(FolderLook.SHAPE, "Round").putString(FolderLook.LAYOUT, "grid_9")
                .putString(FolderLook.TEXT_SIZE, "28").putBoolean(Keys.USER_LAYOUT, false).apply();
        assertTrue(FolderLook.of(prefs).usual());
        assertEquals(3, ((Object[]) ReflectionHelpers.getField(folder(9), "mClosedPreview")).length);
    }
}
