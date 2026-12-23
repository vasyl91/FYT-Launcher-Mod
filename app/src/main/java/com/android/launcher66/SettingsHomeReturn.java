package com.android.launcher66;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewTreeObserver;

import androidx.lifecycle.Lifecycle;

import com.android.launcher66.settings.Keys;

/**
 * Home pressed in the settings goes back to the page the settings were opened from ("Return to the previous screen" in
 * "Launcher management", the owner, 2026-12-23; {@code Keys.SETTINGS_HOME_RETURN}, on by default). Off, it goes to the
 * start page. By the rules of {@link HomeReturnRule}.
 *
 * <p><b>The start of the launcher knows nothing of this</b> (claude/STARTUP_PROTECTION.md). It begins with the press in
 * the settings, holds the launcher that is alive then, and watches only that one's draws until it is over. How the pages
 * are loaded and bound is as it was: they are moved after their first layout and before their first draw, so the start
 * page is not seen in between. A launcher the system ended behind the settings starts as always, on the start page.
 *
 * <p>The page is noted when the settings open, by the id of its screen: some settings build the pages anew while the
 * settings are still in front, and a page can get another number. Main thread only.
 */
public final class SettingsHomeReturn implements ViewTreeObserver.OnPreDrawListener {

    private static final String TAG = "SettingsHomeReturn";
    private static final long NO_SCREEN = -1L;

    private static long sOpenedFrom = NO_SCREEN;
    private static SettingsHomeReturn sRunning;

    private final Launcher mLauncher;
    /** The screen to go back to; {@link #NO_SCREEN} for the start page. */
    private final long mScreen;
    private final HomeReturnRule mRule = new HomeReturnRule(SystemClock.uptimeMillis());
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mEnd = this::end;

    private SettingsHomeReturn(Launcher launcher, long screen) {
        mLauncher = launcher;
        mScreen = screen;
    }

    /** The settings open. */
    public static void opened() {
        if (sRunning != null) sRunning.end();
        Launcher launcher = Launcher.getLauncher();
        Workspace pages = launcher == null ? null : launcher.getWorkspace();
        sOpenedFrom = pages == null ? NO_SCREEN : pages.getScreenIdForPageIndex(pages.getCurrentPage());
    }

    /** Home was pressed in the settings. */
    public static void left(Context context) {
        if (sRunning != null) sRunning.end();
        Launcher launcher = Launcher.getLauncher();
        if (launcher == null || launcher.isFinishing() || launcher.isDestroyed()) return;
        boolean back = HomePrefs.of(context).getBoolean(Keys.SETTINGS_HOME_RETURN, true);
        if (back && sOpenedFrom == NO_SCREEN) return;
        sRunning = new SettingsHomeReturn(launcher, back ? sOpenedFrom : NO_SCREEN);
        sRunning.begin();
    }

    private void begin() {
        mLauncher.getWindow().getDecorView().getViewTreeObserver().addOnPreDrawListener(this);
        mHandler.postDelayed(mEnd, HomeReturnRule.LONGEST_MS);
    }

    private void end() {
        if (sRunning == this) sRunning = null;
        mHandler.removeCallbacks(mEnd);
        ViewTreeObserver draws = mLauncher.getWindow().getDecorView().getViewTreeObserver();
        if (draws.isAlive()) draws.removeOnPreDrawListener(this);
    }

    @Override
    public boolean onPreDraw() {
        Workspace pages = mLauncher.getWorkspace();
        // A draw behind the settings, or an overview: nothing is decided there
        if (pages == null || pages.isSmall()
                || !mLauncher.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) return true;
        int index = mScreen == NO_SCREEN ? 0 : pages.getPageIndexForScreenId(mScreen);
        View page = index < 0 ? null : pages.getChildAt(index);
        switch (mRule.next(page, mLauncher.isWorkspaceLoading(), pages.isTouchActive(), SystemClock.uptimeMillis())) {
            case MOVE:
                int before = pages.getCurrentPage();
                if (mScreen == NO_SCREEN) {
                    pages.moveToDefaultScreen(false);
                } else if (before != index) {
                    pages.setCurrentPage(index);
                }
                Log.i(TAG, "Home from the settings: page " + pages.getCurrentPage() + ", it was " + before);
                break;
            case OVER:
                end();
                break;
            default:
                break;
        }
        return true;
    }
}
