package com.android.launcher66;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import com.android.launcher66.settings.Keys;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * The badges of the bars' icons (round 36): each bar follows its own switch, only with the layout creator on (the
 * owner's choice in 868a48b), and a change of a switch is a badge setting, so the icons already bound are refreshed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class BarBadgeSwitchTest {

    private static BadgeStyle load(boolean creatorOn, boolean horizontal, boolean vertical) {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        prefs.edit().clear()
                .putBoolean(Keys.USER_LAYOUT, creatorOn)
                .putBoolean(Keys.DISPLAY_BADGES_HORIZONTAL, horizontal)
                .putBoolean(Keys.DISPLAY_BADGES_VERTICAL, vertical)
                .commit();
        return BadgeStyle.load(context);
    }

    @Test
    public void eachBarFollowsItsOwnSwitch() {
        BadgeStyle style = load(true, true, false);
        assertTrue(style.inBar(true));
        assertFalse(style.inBar(false));

        style = load(true, false, true);
        assertFalse(style.inBar(true));
        assertTrue(style.inBar(false));
    }

    @Test
    public void theStockLayoutsBarsShowNoBadges() {
        BadgeStyle style = load(false, true, true);
        assertFalse(style.inBar(true));
        assertFalse(style.inBar(false));
    }

    @Test
    public void theBarsAreOffByDefault() {
        Context context = RuntimeEnvironment.getApplication();
        PreferenceManager.getDefaultSharedPreferences(context).edit().clear()
                .putBoolean(Keys.USER_LAYOUT, true).commit();
        BadgeStyle style = BadgeStyle.load(context);
        assertFalse(style.inBar(true));
        assertFalse(style.inBar(false));
    }

    @Test
    public void aSwitchOfTheBarsRefreshesTheBadges() {
        assertTrue(BadgeStyle.isBadgeSetting(Keys.DISPLAY_BADGES_HORIZONTAL));
        assertTrue(BadgeStyle.isBadgeSetting(Keys.DISPLAY_BADGES_VERTICAL));
        assertTrue(BadgeStyle.isBadgeSetting(Keys.USER_LAYOUT));
    }

    @Test
    public void theRuleNeedsBothTheSwitchAndTheCreator() {
        assertTrue(BadgeStyle.barShows(true, true));
        assertFalse(BadgeStyle.barShows(true, false));
        assertFalse(BadgeStyle.barShows(false, true));
        assertFalse(BadgeStyle.barShows(false, false));
    }
}
