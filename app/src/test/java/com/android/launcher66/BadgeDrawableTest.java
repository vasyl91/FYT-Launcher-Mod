package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;

import androidx.preference.PreferenceManager;

import com.android.launcher66.settings.Keys;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * The badge of an icon (H1): an icon with the number 4 has it in its corner, standing past the icon's edges by
 * {@link BadgeGeometry#OUTSIDE_SHARE} of its own height; with the badges off, or no notifications, nothing is drawn. The
 * look comes from the settings.
 *
 * <p>The expectations are worked out from the constants of {@link BadgeGeometry}, so that a change of the default
 * offset or of the slider's range does not need the numbers here to be written again.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class BadgeDrawableTest {

    @Test public void workspaceBadgeColorTracksCreatorAndPreferenceChanges() {
        Context app = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = HomePrefs.of(app);
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true).putInt(Keys.WORKSPACE_TEXT_COLOR, 0x112233).apply();
        assertEquals(0xff112233, BadgeModel.iconTextColor(app));
        prefs.edit().putInt(Keys.WORKSPACE_TEXT_COLOR, 0x123456).apply();
        assertEquals(0xff123456, BadgeModel.iconTextColor(app));
        prefs.edit().putBoolean(Keys.USER_LAYOUT, false).apply();
        assertEquals(IconTextColor.workspace(prefs, app), BadgeModel.iconTextColor(app));
    }

    /** The badge's height on the 100 px icon of these tests, at the size of 25 per cent. */
    private static final float HEIGHT = 25f;
    /** How far it stands past the icon's edges. */
    private static final float OUT = HEIGHT * BadgeGeometry.OUTSIDE_SHARE;

    private static BadgeStyle style(boolean enabled, BadgeGeometry.Position position) {
        return new BadgeStyle(enabled, position, 25, 50, 0xff4285f4, false);
    }

    private static BadgeDrawable badge(int count, BadgeStyle style) {
        BadgeDrawable drawable = new BadgeDrawable(RuntimeEnvironment.getApplication());
        drawable.setBounds(new Rect(100, 200, 200, 300));
        drawable.set(count, style, BadgePlace.HOME, 0xffffffff);
        return drawable;
    }

    @Test
    public void anIconWithFourNotificationsHasTheBadgeInItsTopRightCorner() {
        BadgeDrawable drawable = badge(4, style(true, BadgeGeometry.Position.TOP_RIGHT));
        assertTrue(drawable.isShown());
        float[] r = drawable.badgeRect();
        assertNotNull(r);
        assertEquals("its share of its height past the right edge", 200f + OUT, r[2], 0.01f);
        assertEquals("and past the top edge", 200f - OUT, r[1], 0.01f);
        assertEquals("a quarter of the icon's height", HEIGHT, r[3] - r[1], 0.01f);
        assertTrue("on the icon's corner", r[0] >= 100f && r[3] <= 300f);
    }

    @Test
    public void theCornerFollowsTheSetting() {
        float[] bottomLeft = badge(4, style(true, BadgeGeometry.Position.BOTTOM_LEFT)).badgeRect();
        assertEquals(100f - OUT, bottomLeft[0], 0.01f);
        assertEquals(300f + OUT, bottomLeft[3], 0.01f);
    }

    @Test
    public void withTheBadgesOffOrNothingToCountNothingIsDrawn() {
        assertFalse(badge(4, style(false, BadgeGeometry.Position.TOP_RIGHT)).isShown());
        assertNull(badge(4, style(false, BadgeGeometry.Position.TOP_RIGHT)).badgeRect());
        assertNull(badge(0, style(true, BadgeGeometry.Position.TOP_RIGHT)).badgeRect());
    }

    @Test
    public void aNumberAbove99ReadsNinetyNinePlusAndIsStillInsideTheIcon() {
        BadgeDrawable drawable = badge(150, style(true, BadgeGeometry.Position.TOP_RIGHT));
        assertEquals("99+", BadgeCounts.label(150));
        float[] r = drawable.badgeRect();
        assertTrue("the badge is as high as for any number", Math.abs((r[3] - r[1]) - HEIGHT) < 0.01f);
        assertTrue("and on the icon's corner", r[0] >= 100f && r[2] <= 200f + OUT + 0.01f);
    }

    @Test
    public void theBadgeIsSizedAndPlacedByTheSeenIconNotByThePicturesSquare() {
        // a round icon that fills the middle 60 % of its square (20 % margin each side): seen 120..180 x 220..280
        BadgeDrawable drawable = badge(4, style(true, BadgeGeometry.Position.TOP_RIGHT));
        drawable.setVisible(new float[] {0.2f, 0.2f, 0.8f, 0.8f});
        float[] r = drawable.badgeRect();
        float seenHeight = 60f;
        float height = seenHeight * 0.25f;
        assertEquals("a quarter of the 60 px the icon is seen", height, r[3] - r[1], 0.01f);
        float out = height * BadgeGeometry.OUTSIDE_SHARE;
        assertEquals("on the seen icon's corner", 180f + out, r[2], 0.01f);
        assertEquals(220f - out, r[1], 0.01f);
    }

    @Test
    public void theSizeScaleEnlargesTheBadgeNotTheSeenIcon() {
        BadgeDrawable drawable = badge(4, style(true, BadgeGeometry.Position.TOP_RIGHT));
        drawable.setSizeScale(1.5f);
        float[] r = drawable.badgeRect();
        float height = HEIGHT * 1.5f;
        assertEquals("a quarter of one and a half times the icon's height", height, r[3] - r[1], 0.01f);
        assertEquals("still on the icon's own corner", 200f + height * BadgeGeometry.OUTSIDE_SHARE, r[2], 0.01f);
        assertEquals(200f - height * BadgeGeometry.OUTSIDE_SHARE, r[1], 0.01f);
    }

    @Test
    public void theSeenPartOfAPictureIsItsPixelsThatAreNotTransparent() {
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(10, 10, android.graphics.Bitmap.Config.ARGB_8888);
        for (int x = 2; x < 8; x++) {
            for (int y = 3; y < 9; y++) {
                bitmap.setPixel(x, y, 0xff00ff00);
            }
        }
        float[] seen = IconBounds.of(new android.graphics.drawable.BitmapDrawable(
                RuntimeEnvironment.getApplication().getResources(), bitmap));
        assertNotNull(seen);
        assertEquals(0.2f, seen[0], 0.001f);
        assertEquals(0.3f, seen[1], 0.001f);
        assertEquals(0.8f, seen[2], 0.001f);
        assertEquals(0.9f, seen[3], 0.001f);
    }

    @Test
    public void theStyleIsReadFromTheSettings() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        // The badges are shown with the user's layout only (BadgeStyle.enabled(), the owner, 2026-12-14)
        prefs.edit().clear().putBoolean(Keys.USER_LAYOUT, true).commit();
        BadgeStyle defaults = BadgeStyle.load(context);
        assertTrue(defaults.enabled);
        assertEquals(BadgeGeometry.Position.TOP_RIGHT, defaults.position);
        assertEquals(BadgeGeometry.DEFAULT_PERCENT, defaults.sizePercent);
        assertEquals(50, defaults.corner);
        assertFalse(defaults.outline);
        assertEquals("the accent while no colour was chosen", ThemeAccent.color(context), defaults.fill(BadgePlace.HOME));
        prefs.edit().putBoolean(Keys.BADGES_ENABLED, false).putString(Keys.BADGES_POSITION, "bottom_left")
                .putInt(Keys.BADGES_SIZE_PERCENT, 33).putInt(Keys.BADGES_CORNER, 0)
                .putInt(Keys.BADGES_COLOR, 0x00ff0000).putBoolean(Keys.BADGES_OUTLINE, true).commit();
        BadgeStyle chosen = BadgeStyle.load(context);
        assertFalse(chosen.enabled);
        assertEquals(BadgeGeometry.Position.BOTTOM_LEFT, chosen.position);
        assertEquals(33, chosen.sizePercent);
        assertEquals(0, chosen.corner);
        assertEquals("opaque", 0xffff0000, chosen.fill(BadgePlace.HOME));
        assertTrue(chosen.outline);
    }

    @Test
    public void anIconThatFillsItsViewHasItsBadgeWholeInsideTheView() {
        // the icon at the view's top edge: what stands past it would be cut off by the parent
        BadgeDrawable drawable = badge(4, style(true, BadgeGeometry.Position.TOP_RIGHT));
        drawable.setRoom(100, 200, 260, 400);
        float[] r = drawable.badgeRect();
        assertEquals("on the view's top edge", 200f, r[1], 0.01f);
        assertEquals("still past the icon's right edge, where the view has room", 200f + OUT, r[2], 0.01f);
    }

    @Test
    public void anOutlinedBadgeKeepsItsOutlineInsideTheRoom() {
        BadgeDrawable drawable = badge(4, new BadgeStyle(true, BadgeGeometry.Position.TOP_RIGHT, 25, 50, 0xff4285f4,
                true));
        drawable.setRoom(100, 200, 200, 300);
        float half = RuntimeEnvironment.getApplication().getResources().getDisplayMetrics().density / 2f;
        float[] r = drawable.badgeRect();
        assertEquals(200f + half, r[1], 0.01f);
        assertEquals(200f - half, r[2], 0.01f);
    }

    private static android.widget.ImageView tile(boolean clipChildren) {
        Context context = RuntimeEnvironment.getApplication();
        android.widget.FrameLayout tile = new android.widget.FrameLayout(context);
        tile.setClipChildren(clipChildren);
        android.widget.ImageView icon = new android.widget.ImageView(context);
        tile.addView(icon, new android.widget.FrameLayout.LayoutParams(100, 100, android.view.Gravity.CENTER));
        tile.measure(android.view.View.MeasureSpec.makeMeasureSpec(140, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(120, android.view.View.MeasureSpec.EXACTLY));
        tile.layout(0, 0, 140, 120);
        return icon;
    }

    @Test
    public void aBarsIconMayHaveItsBadgePastItsEdgesWhereItsTileDoesNotClip() {
        // the tile leaves 10 px above the icon and 20 at its sides: room enough for the default offset
        assertTrue("the test's tile has room for the badge", OUT <= 10f);
        BadgeStyle style = style(true, BadgeGeometry.Position.TOP_RIGHT);
        BadgeDrawable open = new BadgeDrawable(RuntimeEnvironment.getApplication());
        open.setBounds(0, 0, 100, 100);
        open.set(4, style, BadgePlace.HORIZONTAL_BAR, 0xffffffff);
        BadgeViews.roomOf(tile(false), open);
        float[] past = open.badgeRect();
        assertEquals("in the tile's room past the icon", -OUT, past[1], 0.01f);
        assertEquals(100f + OUT, past[2], 0.01f);

        BadgeDrawable clipped = new BadgeDrawable(RuntimeEnvironment.getApplication());
        clipped.setBounds(0, 0, 100, 100);
        clipped.set(4, style, BadgePlace.HORIZONTAL_BAR, 0xffffffff);
        BadgeViews.roomOf(tile(true), clipped);
        float[] inside = clipped.badgeRect();
        assertEquals("inside the icon's own view", 0f, inside[1], 0.01f);
        assertEquals(100f, inside[2], 0.01f);
    }
}
