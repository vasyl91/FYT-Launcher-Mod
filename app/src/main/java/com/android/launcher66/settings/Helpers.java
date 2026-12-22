package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;

import androidx.annotation.NonNull;

import com.android.launcher66.CreatorPrefs;
import com.android.launcher66.CustomElement;
import com.android.launcher66.CustomElementPrefs;
import com.android.launcher66.CustomLayoutDb;
import com.android.launcher66.HomePrefs;
import com.android.launcher66.Launcher;
import com.android.launcher66.VerticalBarPlacement;
import com.android.launcher66.LauncherApplication;
import com.android.launcher66.LauncherGlideBitmapLoader;
import com.android.launcher66.LauncherModel;
import com.android.launcher66.R;

import java.util.ArrayList;
import java.util.List;

public class Helpers {

    private static final String TAG = "Helpers";
    private static SharedPreferences mPrefs;
    // These prefs are reseted on each onCreate or on recreateView in Launcher.java. Session state,
    // so kept in memory: see SessionPrefs (was the "HelpersPrefs" file, an fsync per flag change).
    private static final SharedPreferences sharedPrefs = SessionPrefs.get();
    private static final SharedPreferences.Editor editor = sharedPrefs.edit();
    // These prefs remain. The name is a constant: LauncherApplication reads it before this
    // class may be initialised (sApp is set only in its onCreate()).
    public static final String SUS_PREFS = "HelpersPrefsSus";
    /*
     * Opened at the first use, never when this class loads. Before the user's first unlock (direct boot) the file is
     * credential encrypted and Android refuses it with an exception; the Launcher activity makes a Helpers in a field
     * initializer, so a read here at class load hung the A55 at boot (2026-11-26, see DirectBootPlan). One editor for
     * the class, as before: callers put and apply on it in separate statements.
     */
    private static volatile SharedPreferences sSusPrefs;
    private static volatile SharedPreferences.Editor sSusEditor;

    private static SharedPreferences sus() {
        SharedPreferences prefs = sSusPrefs;
        if (prefs == null) {
            synchronized (Helpers.class) {
                prefs = sSusPrefs;
                if (prefs == null) {
                    prefs = LauncherApplication.sApp.getSharedPreferences(SUS_PREFS, Context.MODE_PRIVATE);
                    sSusPrefs = prefs;
                }
            }
        }
        return prefs;
    }

    private static SharedPreferences.Editor susEditor() {
        SharedPreferences.Editor editor = sSusEditor;
        if (editor == null) {
            synchronized (Helpers.class) {
                editor = sSusEditor;
                if (editor == null) {
                    editor = sus().edit();
                    sSusEditor = editor;
                }
            }
        }
        return editor;
    }

    private boolean day = false;
    public boolean isDay() {
        day = sus().getBoolean("day", false);
        return day;
    }
    public void setDay(boolean day) {
        this.day = day;
        susEditor().putBoolean("day", day);
        susEditor().apply();
    }


    private boolean backFromCreator = false;
    public boolean isBackFromCreator() {
        backFromCreator = sharedPrefs.getBoolean("backFromCreator", false);
        return backFromCreator;
    }
    public void setBackFromCreator(boolean backFromCreator) {
        this.backFromCreator = backFromCreator;
        editor.putBoolean("backFromCreator", backFromCreator);
        editor.apply();
    }


    private boolean polarDay = false;    
    public boolean isPolarDay() {
        polarDay = sus().getBoolean("polarDay", false);
        return polarDay;
    }
    public void setPolarDay(boolean polarDay) {
        this.polarDay = polarDay;
        susEditor().putBoolean("polarDay", polarDay);
        susEditor().apply();
    }


    private boolean perpetualNight = false;
    public boolean isPerpetualNight() {
        perpetualNight = sus().getBoolean("perpetualNight", false);
        return perpetualNight;
    }
    public void setPerpetualNight(boolean perpetualNight) {
        this.perpetualNight = perpetualNight;
        susEditor().putBoolean("perpetualNight", perpetualNight);
        susEditor().apply();
    }


    private boolean barSettingsChanged = false;
    public boolean hasBarSettingsChanged() {
        barSettingsChanged = sharedPrefs.getBoolean("barSettingsChanged", false);
        return barSettingsChanged;
    }
    public void setBarSettingsChanged(boolean barSettingsChanged) {
        this.barSettingsChanged = barSettingsChanged;
        editor.putBoolean("barSettingsChanged", barSettingsChanged);
        editor.apply();
    }


    private boolean userOpenedCreator = false;
    public boolean hasUserOpenedCreator() {
        userOpenedCreator = sharedPrefs.getBoolean("userOpenedCreator", false);
        return userOpenedCreator;
    }
    public void setUserOpenedCreator(boolean userOpenedCreator) {
        this.userOpenedCreator = userOpenedCreator;
        editor.putBoolean("userOpenedCreator", userOpenedCreator);
        editor.apply();
    }


    private boolean firstPreferenceWindow = false;
    public boolean isFirstPreferenceWindow() {
        firstPreferenceWindow = sharedPrefs.getBoolean("firstPreferenceWindow", false);
        return firstPreferenceWindow;
    }
    public void setFirstPreferenceWindow(boolean firstPreferenceWindow) {
        this.firstPreferenceWindow = firstPreferenceWindow;
        editor.putBoolean("firstPreferenceWindow", firstPreferenceWindow);
        editor.apply();
    }


    private boolean wallpaperWindow = false;
    public boolean isWallpaperWindow() {
        wallpaperWindow = sharedPrefs.getBoolean("wallpaperWindow", false);
        return wallpaperWindow;
    }
    public void setWallpaperWindow(boolean wallpaperWindow) {
        this.wallpaperWindow = wallpaperWindow;
        editor.putBoolean("wallpaperWindow", wallpaperWindow);
        editor.apply();
    }


    private boolean controllerTimeBool = false; 
    public boolean returnControllerTimeBool() {
        controllerTimeBool = sharedPrefs.getBoolean("controllerTimeBool", false);
        return controllerTimeBool;
    }
    public void updateControllerTimeBool(boolean controllerTimeBool) {
        this.controllerTimeBool = controllerTimeBool;
        editor.putBoolean("controllerTimeBool", controllerTimeBool);
        editor.apply();
    }


    private boolean overviewMode = false;
    public boolean isInOverviewMode() {
        overviewMode = sharedPrefs.getBoolean("overviewMode", false);
        return overviewMode;
    }
    public void setInOverviewMode(boolean overviewMode) {
        this.overviewMode = overviewMode;
        editor.putBoolean("overviewMode", overviewMode);
        editor.apply();
    }


    private boolean inAllApps = false;
    public boolean isInAllApps() {
        inAllApps = sharedPrefs.getBoolean("inAllApps", false);
        return inAllApps;
    }
    public void setInAllApps(boolean inAllApps) {
        this.inAllApps = inAllApps;
        editor.putBoolean("inAllApps", inAllApps);
        editor.apply();
    }


    private boolean inWidgets = false;
    public boolean isInWidgets() {
        inWidgets = sharedPrefs.getBoolean("inWidgets", false);
        return inWidgets;
    }
    public void setInWidgets(boolean inWidgets) {
        this.inWidgets = inWidgets;
        editor.putBoolean("inWidgets", inWidgets);
        editor.apply();
    }


    private boolean foregroundAppOpened = false;
    public boolean isForegroundAppOpened() {
        foregroundAppOpened = sharedPrefs.getBoolean("foregroundAppOpened", false);
        return foregroundAppOpened;
    }
    public void setForegroundAppOpened(boolean foregroundAppOpened) {
        this.foregroundAppOpened = foregroundAppOpened;
        editor.putBoolean("foregroundAppOpened", foregroundAppOpened);
        editor.apply();
    }


    private boolean pipStarted = true;
    public boolean hasPipStarted() {
        pipStarted = sharedPrefs.getBoolean("pipStarted", true);
        return pipStarted;
    }
    public void setPipStarted(boolean pipStarted) {
        this.pipStarted = pipStarted;
        editor.putBoolean("pipStarted", pipStarted);
        editor.apply();
    }


    private boolean listOpen = false;
    public boolean isListOpen() {
        listOpen = sharedPrefs.getBoolean("listOpen", false);
        return listOpen;
    }
    public void setListOpen(boolean listOpen) {
        this.listOpen = listOpen;
        editor.putBoolean("listOpen", listOpen);
        editor.apply();
    }


    private boolean inRecent = false;
    public boolean isInRecent() {
        inRecent = sharedPrefs.getBoolean("inRecent", false);
        return inRecent;
    }
    public void setInRecent(boolean inRecent) {
        this.inRecent = inRecent;
        editor.putBoolean("inRecent", inRecent);
        editor.apply();
    }


    private boolean wasInRecents = false;
    public boolean userWasInRecents() {
        wasInRecents = sharedPrefs.getBoolean("wasInRecents", false);
        return wasInRecents;
    }
    public void setWasInRecents(boolean wasInRecents) {
        this.wasInRecents = wasInRecents;
        editor.putBoolean("wasInRecents", wasInRecents);
        editor.apply();
    }


    private boolean allAppsShouldBVisible = false;
    public boolean shouldAllAppsBeVisible() {
        allAppsShouldBVisible = sharedPrefs.getBoolean("allAppsShouldBVisible", false);
        return allAppsShouldBVisible;
    }
    public void setAllAppsShouldBeVisible(boolean allAppsShouldBVisible) {
        this.allAppsShouldBVisible = allAppsShouldBVisible;
        editor.putBoolean("allAppsShouldBVisible", allAppsShouldBVisible);
        editor.apply();
    }


    private boolean correctionChanged = false;
    public boolean hasCorrectionChanged() {
        correctionChanged = sharedPrefs.getBoolean("correctionChanged", false);
        return correctionChanged;
    }
    public void setCorrectionChanged(boolean correctionChanged) {
        this.correctionChanged = correctionChanged;
        editor.putBoolean("correctionChanged", correctionChanged);
        editor.apply();
    }


    private boolean layoutTypeChanged = false;
    public boolean hasLayoutTypeChanged() {
        layoutTypeChanged = sharedPrefs.getBoolean("layoutTypeChanged", false);
        return layoutTypeChanged;
    }
    public void setLayoutTypeChanged(boolean layoutTypeChanged) {
        this.layoutTypeChanged = layoutTypeChanged;
        editor.putBoolean("layoutTypeChanged", layoutTypeChanged);
        editor.apply();
    }


    private boolean displayState = true;
    public boolean displayStateBoolean() {
        displayState = sharedPrefs.getBoolean("displayState", true);
        return displayState;
    }
    public void setDisplayStateBoolean(boolean displayState) {
        this.displayState = displayState;
        editor.putBoolean("displayState", displayState);
        editor.apply();
    }


    private boolean settingsOpened = false;
    public boolean settingsOpenedBoolean() {
        settingsOpened = sharedPrefs.getBoolean("settingsOpened", false);
        return settingsOpened;
    }
    public void setSettingsOpenedBoolean(boolean settingsOpened) {
        this.settingsOpened = settingsOpened;
        editor.putBoolean("settingsOpened", settingsOpened);
        editor.apply();
    }


    private boolean openedFromOverview = false;
    public boolean openedFromOverviewBoolean() {
        openedFromOverview = sharedPrefs.getBoolean("openedFromOverview", false);
        return openedFromOverview;
    }
    public void setOpenedFromOverviewBoolean(boolean openedFromOverview) {
        this.openedFromOverview = openedFromOverview;
        editor.putBoolean("openedFromOverview", openedFromOverview);
        editor.apply();
    }


    private boolean isWidgetClicked = false;
    public boolean isWidgetClickedBool() {
        isWidgetClicked = sharedPrefs.getBoolean("isWidgetClicked", false);
        return isWidgetClicked;
    }
    public void setWidgetClicked(boolean isWidgetClicked) {
        this.isWidgetClicked = isWidgetClicked;
        editor.putBoolean("isWidgetClicked", isWidgetClicked);
        editor.apply();
    }


    private boolean onWidgetDropPip = false;
    public boolean onWidgetDropPipBool() {
        onWidgetDropPip = sharedPrefs.getBoolean("onWidgetDropPip", false);
        return onWidgetDropPip;
    }
    public void setWidgetDropPip(boolean onWidgetDropPip) {
        this.onWidgetDropPip = onWidgetDropPip;
        editor.putBoolean("onWidgetDropPip", onWidgetDropPip);
        editor.apply();
    }


    private boolean arePipsAdded = false;
    public boolean pipsAdded() {
        arePipsAdded = sharedPrefs.getBoolean("arePipsAdded", false);
        return arePipsAdded;
    }
    public void setPipsAdded(boolean arePipsAdded) {
        this.arePipsAdded = arePipsAdded;
        editor.putBoolean("arePipsAdded", arePipsAdded);
        editor.apply();
    }


    private boolean codeInspector = false;
    public boolean codeInspectorBoolean() {
        codeInspector = sus().getBoolean("codeInspector", false);
        return codeInspector;
    }
    public void setCodeInspectorBoolean(boolean codeInspector) {
        this.codeInspector = codeInspector;
        susEditor().putBoolean("codeInspector", codeInspector);
        susEditor().apply();
    }
    

    private boolean logcatRun = false;
    public boolean logcatRunBoolean() {
        logcatRun = sus().getBoolean("logcatRun", false);
        return logcatRun;
    }
    public void setLogcatRunBoolean(boolean logcatRun) {
        this.logcatRun = logcatRun;
        susEditor().putBoolean("logcatRun", logcatRun);
        susEditor().apply();
    }


    private boolean allAppsTextSize = false;
    public boolean allAppsTextSizeBoolean() {
        allAppsTextSize = sus().getBoolean("allAppsTextSize", false);
        return allAppsTextSize;
    }
    public void allAppsTextSizeChanged(boolean allAppsTextSize) {
        this.allAppsTextSize = allAppsTextSize;
        susEditor().putBoolean("allAppsTextSize", allAppsTextSize);
        susEditor().apply();
    }
    

    private boolean workspaceTextSize = false;
    public boolean workspaceTextSizeBoolean() {
        workspaceTextSize = sus().getBoolean("workspaceTextSize", false);
        return workspaceTextSize;
    }
    public void workspaceTextSizeChanged(boolean workspaceTextSize) {
        this.workspaceTextSize = workspaceTextSize;
        susEditor().putBoolean("workspaceTextSize", workspaceTextSize);
        susEditor().apply();
    }


    // FYT sometimes updates data with some delay. This Boolean exist to not to interrupt changed media source.
    private boolean fytMusicAllowed = true;
    public boolean isFytMusicAllowed() {
        fytMusicAllowed = sharedPrefs.getBoolean("fytMusicAllowed", true);
        return fytMusicAllowed;
    }
    public void setFytMusicAllowed(boolean fytMusicAllowed) {
        this.fytMusicAllowed = fytMusicAllowed;
        editor.putBoolean("fytMusicAllowed", fytMusicAllowed);
        editor.apply();
    }


    private String mediaSourcePre = "";
    public String returnMediaSourcePre() {
        mediaSourcePre = sharedPrefs.getString("mediaSourcePre", "");
        return mediaSourcePre;
    }
    public void setMediaSourcePre(String mediaSourcePre) {
        this.mediaSourcePre = mediaSourcePre;
        editor.putString("mediaSourcePre", mediaSourcePre);
        editor.apply();
    }


    private int counter = 0;
    public int returnCounter() {
        counter = sharedPrefs.getInt("counter", 0);
        return counter;
    }
    public void setCounter(int counter) {
        this.counter = counter;
        editor.putInt("counter", counter);
        editor.apply();
    }


    private int countDownInspector = 0;
    public int returnCountDownInspector() {
        countDownInspector = sus().getInt("countDownInspector", 0);
        return countDownInspector;
    }
    public void setCountDownInspector(int countDownInspector) {
        this.countDownInspector = countDownInspector;
        susEditor().putInt("countDownInspector", countDownInspector);
        susEditor().apply();
    }


    /**
     * Seconds left of a running logcat capture (LogcatWorker), 0 when none runs. In memory only,
     * shared by every Helpers instance of the process. LogcatWorker sets it every second, and
     * stored in HelpersPrefsSus each tick was a write of that file: at a cold boot such a write
     * took 1-4 s (fsync on a busy storage), and the main thread waited 1-2 s for the queue of
     * them at its next lifecycle step (QueuedWork). A stored countdown also outlived a capture
     * the process died in, with its last second left in the file.
     */
    private static volatile int sCountDownLogcat = 0;
    public int returnCountDownLogcat() {
        return sCountDownLogcat;
    }
    public void setCountDownLogcat(int countDownLogcat) {
        sCountDownLogcat = countDownLogcat;
    }

    public boolean allAppsVisibility(int visibility) {
        if (visibility == View.INVISIBLE || visibility == View.GONE) {
            return false;
        } else if ((!isInRecent() && !userWasInRecents()) || visibility == View.VISIBLE) {
            return true;
        }
        return false;
    }    

    public static String getAppVersion(Context context) {
        try {
            PackageInfo packageInfo = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0);
            return packageInfo.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
            return "N/A";
        }
    }

    // Rectangle configurations with their screen keys
    private static final String[] RECTANGLE_KEYS = {"pipDual", "pipFirst", "pipSecond", "pipThird", "pipFourth", "date", "music", "radio"};
    /** The elements that have a rectangle of the user: the layout elements and the statistics window. */
    private static final String[] USER_RECT_KEYS = {"pipDual", "pipFirst", "pipSecond", "pipThird", "pipFourth",
            "date", "music", "radio", "stats"};
    private static final String[] SCREEN_KEYS = {Keys.PIP_DUAL_SCREEN, Keys.PIP_FIRST_SCREEN, Keys.PIP_SECOND_SCREEN,
                                                 Keys.PIP_THIRD_SCREEN, Keys.PIP_FOURTH_SCREEN, Keys.DATE_SCREEN,
                                                 Keys.MUSIC_SCREEN, Keys.RADIO_SCREEN};

    /**
     * Which of RECTANGLE_KEYS are shown, in the same order. An element counts when the launcher
     * shows it, with the defaults the launcher uses for an element the user never switched
     * ({@link CustomElementPrefs#isShown}): the date, music and radio widgets are on, a PiP is on
     * only when switched on and "display PiP" is on.
     */
    private static boolean[] getEnabledStates(SharedPreferences prefs) {
        boolean dualPip = CustomElementPrefs.isShown(prefs, CustomElement.PIP_DUAL);
        boolean firstPip = CustomElementPrefs.isShown(prefs, CustomElement.PIP_FIRST);
        boolean secondPip = CustomElementPrefs.isShown(prefs, CustomElement.PIP_SECOND);
        boolean thirdPip = CustomElementPrefs.isShown(prefs, CustomElement.PIP_THIRD);
        boolean fourthPip = CustomElementPrefs.isShown(prefs, CustomElement.PIP_FOURTH);
        boolean date = CustomElementPrefs.isShown(prefs, CustomElement.DATE);
        boolean music = CustomElementPrefs.isShown(prefs, CustomElement.MUSIC);
        boolean radio = CustomElementPrefs.isShown(prefs, CustomElement.RADIO);

        return new boolean[] {
            dualPip && !firstPip && !secondPip,  // pipDual
            firstPip && !dualPip,                // pipFirst
            secondPip && !dualPip,               // pipSecond
            thirdPip,                            // pipThird
            fourthPip,                           // pipFourth
            date,                                // date
            music,                               // music
            radio,                               // radio
        };
    }

    /**
     * Works out the layout of the PiPs and widgets and saves it in the eight corner keys the
     * launcher reads. It is always derived from the rectangles the user drew (the User* keys) and
     * the bars (see {@link CustomLayoutResolver}): an element the horizontal bar or the vertical bar
     * covers is moved into free space, then cut, and only if it cannot fit even then it is reset.
     * Two elements that overlap on any page: the one that gives way is cut beside the other, and
     * if it cannot be cut it is moved or reset into free space.
     *
     * -1 Check all screens, reset overlapping rectangles on same screen
     *  0 Check only screen 0, reset overlapping rectangles on that screen
     *  1 Check only screen 1, reset overlapping rectangles on that screen
     *  and so on..
     *
     * @return true if any corner was changed or any element reset
     */
    public boolean checkAndResetIfOverlappingOnScreen(int screenToCompare) {
        mPrefs = HomePrefs.of(LauncherApplication.sApp);
        ensureUserRects(mPrefs);

        String[] rectangleKeys = RECTANGLE_KEYS;
        String[] screenKeys = SCREEN_KEYS;

        // Check which rectangles are enabled
        boolean[] enabledStates = getEnabledStates(mPrefs);

        // Get screen assignments for each rectangle
        int[] screens = new int[rectangleKeys.length];
        for (int i = 0; i < screenKeys.length; i++) {
            screens[i] = mPrefs.getInt(screenKeys[i], 1) - 1;
        }

        boolean foundOverlap = false;
        boolean changedAny = false;
        boolean[] needsReset = new boolean[rectangleKeys.length];

        boolean verticalBar = mPrefs.getBoolean(Keys.VERTICAL_BAR, false);
        boolean autoHideHorizontalBar = mPrefs.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false);
        // 'Horizontal bar on every page': the band of the bar is kept free on every screen
        final boolean everyPage = mPrefs.getBoolean(Keys.HORIZONTAL_BAR_EVERY_PAGE, false)
                && mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        int orientation = LauncherApplication.sApp.getResources().getConfiguration().orientation;

        // Geometry of the bar and the box it lives in; the vertical bar width follows from it.
        BarGeometry bar = getBarGeometry(mPrefs, orientation);
        boolean portrait = orientation == Configuration.ORIENTATION_PORTRAIT;
        // The most a shown status bar can have taken from the page; a camera cutout makes it taller than its dimension
        final int statusBarRoom = 2 * HorizontalBarDimensions.pageStatusBarHeight(mPrefs,
                LauncherApplication.sApp.getResources());

        // Auto-hide reserves nothing. With the vertical bar it never did; without it there is no
        // collapsed button any more - the bar is revealed through the thin edge handle, which
        // stays on top of the widgets (Workspace / HorizontalBarEdgeHandle).
        boolean horizontalBar = !autoHideHorizontalBar;
        Log.d(TAG, "Horizontal bar area " + bar + (verticalBar ? ", vertical bar" : "")
                + (autoHideHorizontalBar ? ", auto-hide" : ""));

        // Same width the launcher offsets the first page by (Launcher.calculatedVerticalBarWidth: CellLayout,
        // PiP panes); without a launcher the formula the layouts follow (7.1 % of the bar's height
        // in portrait, of the width in landscape).
        float verticalBarWidth = Launcher.calculatedVerticalBarWidth > 0
                ? Launcher.calculatedVerticalBarWidth
                : HorizontalBarDimensions.computeVerticalBarWidth(portrait, bar.rootWidth, bar.rootHeight, bar.barHeight);
        int margin = Integer.valueOf(mPrefs.getString(Keys.LAYOUT_MARGIN, "5"));
        if (margin < 0) margin = 10;

        boolean firstPip = mPrefs.getBoolean(Keys.PIP_FIRST, false);
        boolean secondPip = mPrefs.getBoolean(Keys.PIP_SECOND, false);
        boolean thirdPip = mPrefs.getBoolean(Keys.PIP_THIRD, false);
        boolean fourthPip = mPrefs.getBoolean(Keys.PIP_FOURTH, false);

        // The occupied cells of all pages are read at most once per call (the model snapshot holds
        // them all), so that a reset can avoid the icons and folders on every page, not only on
        // the first one with the bars.
        // One for the first page and one for the others: their grids differ where their bars do
        WorkspaceOccupancy[] occupancies = new WorkspaceOccupancy[2];
        boolean[] occupancyRead = new boolean[2];
        boolean gridWarned = false;

        List<ScreenResolution> resolutions = new ArrayList<>();
        int lastScreen = 0;
        for (int i = 0; i < screens.length; i++) {
            if (enabledStates[i]) lastScreen = Math.max(lastScreen, screens[i]);
        }
        lastScreen = Math.max(lastScreen, mPrefs.getInt(Keys.STATS_SCREEN, 1) - 1);
        for (int screen = 0; screen <= lastScreen; screen++) {
            if (screenToCompare >= 0 && screen != screenToCompare) continue;

            List<CustomLayoutResolver.Element> elements = new ArrayList<>();
            List<Integer> indexes = new ArrayList<>();
            for (int i = 0; i < rectangleKeys.length; i++) {
                if (!enabledStates[i] || screens[i] != screen) continue;
                String key = rectangleKeys[i];
                RectF corners = getRectangleBounds(mPrefs, key);
                if (corners.isEmpty()) {
                    // It has never been set before (app's fresh start)
                    Log.i(TAG, "Rectangle " + key + " is empty");
                    elements.add(new CustomLayoutResolver.Element(key, 0, 0, 0, 0, 0, 0,
                            PipEdgeTrim.isPipKey(key), true));
                } else {
                    int[] user = getUserRect(mPrefs, key);
                    if (user == null || user[2] <= user[0] || user[3] <= user[1]) {
                        user = new int[] {(int) corners.left, (int) corners.top, (int) corners.right, (int) corners.bottom};
                    }
                    int[] min = trimMinSize(key, firstPip, secondPip, thirdPip, fourthPip);
                    elements.add(new CustomLayoutResolver.Element(key, user[0], user[1], user[2], user[3],
                            min[0], min[1], PipEdgeTrim.isPipKey(key), false));
                }
                indexes.add(i);
            }

            CustomLayoutResolver.Env env = new CustomLayoutResolver.Env();
            env.margin = margin;
            if (screen == 0 || everyPage) {
                if (horizontalBar && bar.top) {
                    // Below the bar: what starts above it is moved down (touching counts as overlapping)
                    env.minTop = bar.barHeight + Math.max(margin, 1);
                    env.minTopBottomLimit = bar.rootHeight - margin;
                } else if (horizontalBar) {
                    env.maxBottom = PipEdgeTrim.maxBottom((int) bar.barTop, margin);
                    // touching the bar counts as overlapping it
                    env.bottomTrigger = (int) bar.barTop - 1;
                }
            }
            if (BarLayouts.verticalOnPage(mPrefs, screen)) {
                // The vertical bar of this page: the first one, and with 'Vertical bar on every page' the others
                env.maxRight = PipEdgeTrim.maxRight(bar.rootWidth, verticalBarWidth, margin);
                env.rightTrigger = env.maxRight;
                // The page is shifted by the bar's width only when the bar is on its left
                env.verticalBarOffset = BarLayouts.sides(mPrefs, true).right ? 0 : (int) verticalBarWidth;
            }
            // The statistics window lies above everything on the page, so it is no part of the layout of the other
            // elements (it is not cut and they do not avoid it); the bars only move it, out of their way
            if (mPrefs.getBoolean(Keys.USER_STATS, false) && mPrefs.getInt(Keys.STATS_SCREEN, 1) - 1 == screen) {
                changedAny |= moveStatsOutOfTheBars(env, bar);
            }
            if (elements.isEmpty()) continue;
            final int kind = screen == 0 ? 0 : 1;
            GridGeometry grid = GridGeometry.published(screen == 0);
            // Away from the bars the cells are only read from the model's in-memory copy: before it is
            // loaded they would cost two database queries on this (possibly main) thread.
            boolean barsHere = env.maxBottom != CustomLayoutResolver.NO_LIMIT
                    || env.maxRight != CustomLayoutResolver.NO_LIMIT
                    || env.minTop != Integer.MIN_VALUE;
            // Without a bar at the bottom the page's own edge is the limit for what a status bar shown again pushes
            // over it: fitted as at a bar, and back as drawn once the status bar is hidden
            if (env.maxBottom == CustomLayoutResolver.NO_LIMIT && statusBarRoom > 0
                    && CustomLayoutResolver.pushedOffThePage(elements, bar.rootHeight, statusBarRoom)) {
                env.bottomTrigger = bar.rootHeight;
                env.maxBottom = bar.rootHeight - margin;
            }
            if (!barsHere && !LauncherModel.getScreenSnapshot().isReady()) {
                grid = null;
            }
            if (grid != null && !occupancyRead[kind]) {
                occupancyRead[kind] = true;
                occupancies[kind] = CustomLayoutDb.read(LauncherApplication.sApp, grid,
                        LauncherApplication.sApp.getResources().getInteger(R.integer.apps_customepage_count));
            }
            WorkspaceOccupancy occupancy = occupancies[kind];
            if (grid != null && occupancy != null) {
                env.grid = grid;
                env.occupied = occupancy.page(screen);
            } else if (!gridWarned) {
                gridWarned = true;
                Log.w(TAG, "The cell grid or the occupied cells are not known, elements are cut but not moved");
            }

            // The room beside the bars: where an overlapping element may be moved to, and where a reset one is put
            CustomLayoutResolver.Bounds room = new CustomLayoutResolver.Bounds(margin,
                    env.minTop != Integer.MIN_VALUE ? env.minTop : margin,
                    env.maxRight != CustomLayoutResolver.NO_LIMIT ? env.maxRight : bar.rootWidth - margin,
                    env.maxBottom != CustomLayoutResolver.NO_LIMIT ? env.maxBottom : bar.rootHeight - margin);
            env.bounds = room;
            CustomLayoutResolver.Result result = CustomLayoutResolver.resolve(elements, env);
            ScreenResolution resolution = new ScreenResolution(screen, env, room);
            for (int k = 0; k < elements.size(); k++) {
                int i = indexes.get(k);
                if (!result.reset[k]) {
                    resolution.obstacles.add(result.rects[k]);
                }
                if (i < 0) continue;
                String key = rectangleKeys[i];
                if (result.reset[k]) {
                    foundOverlap = true;
                    needsReset[i] = true;
                    CustomLayoutResolver.Element element = elements.get(k);
                    resolution.resets.add(i);
                    resolution.previousSize.add(element.empty ? null
                            : new int[] {element.right - element.left, element.bottom - element.top});
                    int winner = result.conflictWith[k];
                    if (!result.cut[k] && winner >= 0) {
                        Log.i(TAG, "Overlap on page " + (screen + 1) + ": " + key + " reset, beside "
                                + elements.get(winner).key);
                    } else if (!element.empty) {
                        Log.i(TAG, "Rectangle " + key + " has no room beside the bars, resetting it");
                    }
                    resolution.noteLayout(key, "reset");
                    continue;
                }
                int[] rect = result.rects[k];
                CustomLayoutResolver.Element element = elements.get(k);
                if (result.moved[k]) {
                    Log.i(TAG, "Overlap on page " + (screen + 1) + ": " + key + " moved by "
                            + (rect[0] - element.left) + "," + (rect[1] - element.top));
                } else if (result.cut[k]) {
                    Log.i(TAG, "Overlap on page " + (screen + 1) + ": " + key + " cut to " + rect[0] + ","
                            + rect[1] + "," + rect[2] + "," + rect[3]);
                }
                String note = null;
                if (result.cut[k]) {
                    note = "cut";
                } else if (result.moved[k]) {
                    note = "moved";
                } else if (!element.empty && (rect[0] != element.left || rect[1] != element.top
                        || rect[2] != element.right || rect[3] != element.bottom)) {
                    boolean sameSize = rect[2] - rect[0] == element.right - element.left
                            && rect[3] - rect[1] == element.bottom - element.top;
                    note = sameSize ? "moved" : "cut";
                }
                resolution.noteLayout(key, note);
                RectF current = getRectangleBounds(mPrefs, key);
                if (current.left == rect[0] && current.top == rect[1]
                        && current.right == rect[2] && current.bottom == rect[3]) continue;

                SharedPreferences.Editor editor = mPrefs.edit();
                editor.putInt(key + "TopLeftX", rect[0]);
                editor.putInt(key + "TopLeftY", rect[1]);
                editor.putInt(key + "TopRightX", rect[2]);
                editor.putInt(key + "TopRightY", rect[1]);
                editor.putInt(key + "BottomRightX", rect[2]);
                editor.putInt(key + "BottomRightY", rect[3]);
                editor.putInt(key + "BottomLeftX", rect[0]);
                editor.putInt(key + "BottomLeftY", rect[3]);
                // apply() updates the in-memory prefs at once, so what runs next reads this layout
                // even though the write to disk is still pending.
                editor.apply();
                changedAny = true;
                Log.i(TAG, "Rectangle " + key + " fitted to the room: " + current + " -> "
                        + rect[0] + "," + rect[1] + "," + rect[2] + "," + rect[3]);
            }
            resolutions.add(resolution);
        }

        // Reset what could not be fitted
        if (foundOverlap) {
            // The fixed default positions come first (they are written here) ...
            resetOverlappingRectangles(mPrefs, rectangleKeys, needsReset, enabledStates, screenToCompare);
            // ... then each reset element is put into the first free place instead, if there is one.
            for (ScreenResolution resolution : resolutions) {
                placeResetsInFreeSpace(mPrefs, rectangleKeys, resolution);
            }
        }
        for (ScreenResolution resolution : resolutions) {
            resolution.logLayout(mPrefs);
        }

        return foundOverlap || changedAny;
    }

    /**
     * The statistics window from the rectangle the user placed, moved (never resized) out of the way of the bars of
     * its page by {@link StatsBarFit}, saved in the corners the launcher reads when that is not where they are.
     * Without a user rectangle there is nothing to place yet.
     *
     * @return true if the corners changed
     */
    private boolean moveStatsOutOfTheBars(CustomLayoutResolver.Env env, BarGeometry bar) {
        int[] user = getUserRect(mPrefs, "stats");
        if (user == null || user[2] <= user[0] || user[3] <= user[1]) {
            return false;
        }
        int margin = env.margin;
        // The room beside the bars: the same bounds the PiPs and the widgets are fitted in
        int[] room = {margin,
                env.minTop != Integer.MIN_VALUE ? env.minTop : margin,
                env.maxRight != CustomLayoutResolver.NO_LIMIT ? env.maxRight : bar.rootWidth - margin,
                env.maxBottom != CustomLayoutResolver.NO_LIMIT ? env.maxBottom : bar.rootHeight - margin};
        int[] fitted = StatsBarFit.move(user, room);
        RectF current = getRectangleBounds(mPrefs, "stats");
        if (current.left == fitted[0] && current.top == fitted[1]
                && current.right == fitted[2] && current.bottom == fitted[3]) {
            return false;
        }
        if (StatsBarFit.largerThanRoom(user, room)) {
            Log.i(TAG, "Stats window larger than the room beside the bars, aligned to "
                    + (user[2] - user[0] > room[2] - room[0] ? "the left" : "the top"));
        }
        mPrefs.edit()
                .putInt("statsTopLeftX", fitted[0]).putInt("statsTopLeftY", fitted[1])
                .putInt("statsTopRightX", fitted[2]).putInt("statsTopRightY", fitted[1])
                .putInt("statsBottomRightX", fitted[2]).putInt("statsBottomRightY", fitted[3])
                .putInt("statsBottomLeftX", fitted[0]).putInt("statsBottomLeftY", fitted[3])
                .apply();
        Log.i(TAG, "Stats window moved by the bars: " + (int) current.left + "," + (int) current.top + ","
                + (int) current.right + "," + (int) current.bottom + " -> " + fitted[0] + "," + fitted[1] + ","
                + fitted[2] + "," + fitted[3]);
        return true;
    }

    /** What a screen looked like after the layout was resolved: the room, the ones that stay, the ones to reset. */
    private static final class ScreenResolution {
        final CustomLayoutResolver.Env env;
        final CustomLayoutResolver.Bounds bounds;
        /** {left, top, right, bottom} of everything that stays on the screen, and of what was reset before. */
        final List<int[]> obstacles = new ArrayList<>();
        /** Indexes into RECTANGLE_KEYS, in that order (PiPs first), and the size each had before (or null). */
        final List<Integer> resets = new ArrayList<>();
        final List<int[]> previousSize = new ArrayList<>();
        /** The page (0-based) and, for the log, the elements on it with what happened to them (or null). */
        final int screen;
        private final List<String> layoutKeys = new ArrayList<>();
        private final List<String> layoutNotes = new ArrayList<>();

        ScreenResolution(int screen, CustomLayoutResolver.Env env, CustomLayoutResolver.Bounds bounds) {
            this.screen = screen;
            this.env = env;
            this.bounds = bounds;
        }

        void noteLayout(String key, String note) {
            layoutKeys.add(key);
            layoutNotes.add(note);
        }

        /** One line per page with the corners now in use, after the resets have been placed. */
        void logLayout(SharedPreferences prefs) {
            StringBuilder line = new StringBuilder("Layout of page ").append(screen + 1).append(": ");
            for (int n = 0; n < layoutKeys.size(); n++) {
                RectF rect = getRectangleBounds(prefs, layoutKeys.get(n));
                if (n > 0) line.append("; ");
                line.append(layoutKeys.get(n)).append(' ').append((int) rect.left).append(',')
                        .append((int) rect.top).append(',').append((int) rect.right).append(',')
                        .append((int) rect.bottom);
                if (layoutNotes.get(n) != null) line.append(" (").append(layoutNotes.get(n)).append(')');
            }
            Log.d(TAG, line.toString());
        }
    }

    /**
     * Puts the elements that were reset where there is room for them, instead of on the fixed
     * default place, see {@link CustomLayoutResolver#placeReset}. The default place the reset
     * has just written is both the first candidate and the fallback. The place is also the new
     * user rectangle: a reset is a deliberate relocation.
     */
    private static void placeResetsInFreeSpace(SharedPreferences prefs, String[] rectangleKeys,
                                               ScreenResolution resolution) {
        for (int n = 0; n < resolution.resets.size(); n++) {
            String key = rectangleKeys[resolution.resets.get(n)];
            RectF byDefault = getRectangleBounds(prefs, key);
            if (byDefault.isEmpty()) continue;

            int[] placed = CustomLayoutResolver.placeReset(resolution.previousSize.get(n),
                    new int[] {(int) byDefault.width(), (int) byDefault.height()},
                    new int[] {(int) byDefault.left, (int) byDefault.top},
                    resolution.obstacles, resolution.env, resolution.bounds);
            int left = placed[0];
            int top = placed[1];
            int right = left + placed[2];
            int bottom = top + placed[3];
            // Judged before the element becomes an obstacle itself.
            int[] previous = resolution.previousSize.get(n);
            String how = !CustomLayoutResolver.isFreeAt(placed, resolution.obstacles, resolution.env,
                    resolution.bounds) ? "default, nothing free"
                    : previous != null && (placed[2] != (int) byDefault.width()
                            || placed[3] != (int) byDefault.height()) ? "own size" : "reset size";

            SharedPreferences.Editor editor = prefs.edit();
            editor.putInt(key + "TopLeftX", left);
            editor.putInt(key + "TopLeftY", top);
            editor.putInt(key + "TopRightX", right);
            editor.putInt(key + "TopRightY", top);
            editor.putInt(key + "BottomRightX", right);
            editor.putInt(key + "BottomRightY", bottom);
            editor.putInt(key + "BottomLeftX", left);
            editor.putInt(key + "BottomLeftY", bottom);
            putUserRect(editor, key, left, top, right, bottom);
            editor.apply();
            resolution.obstacles.add(new int[] {left, top, right, bottom});
            Log.i(TAG, "Rectangle " + key + " reset to " + left + "," + top + "," + right + "," + bottom
                    + " (" + how + ")");
        }
    }

    /**
     * {width, height} minimum of a trimmable rectangle, the same value the creator writes into its
     * RectangleConfig (all of them come from WidgetMetrics).
     */
    private static int[] trimMinSize(String key, boolean firstPip, boolean secondPip,
                                     boolean thirdPip, boolean fourthPip) {
        switch (key) {
            case "date":
                return new int[] {Launcher.calculatedDateMinWidth, Launcher.calculatedDateMinHeight};
            case "music":
                return new int[] {Launcher.calculatedMusicMinWidth, Launcher.calculatedMusicMinHeight};
            case "radio":
                return new int[] {Launcher.calculatedRadioMinWidth, Launcher.calculatedRadioMinHeight};
            default:
                return new int[] {PipEdgeTrim.pipMinWidth(key, Launcher.calculatedPipMinWidth,
                        firstPip, secondPip, thirdPip, fourthPip), Launcher.calculatedPipMinHeight};
        }
    }

    /**
     * The rectangle the user drew (in the creator) or that a reset gave an element: the layout
     * the element returns to whenever the bars leave room for it. The eight corner keys hold the
     * layout actually in use, which Helpers derives from this rectangle and the bars; launcher,
     * CellLayout, WindowUtil and the PiP read only the corners.
     */
    public static void putUserRect(SharedPreferences.Editor editor, String key,
                                   int left, int top, int right, int bottom) {
        editor.putInt(key + "UserLeft", left);
        editor.putInt(key + "UserTop", top);
        editor.putInt(key + "UserRight", right);
        editor.putInt(key + "UserBottom", bottom);
    }

    /** @return {left, top, right, bottom}, or null when the element has no user rectangle yet. */
    private static int[] getUserRect(SharedPreferences prefs, String key) {
        if (!prefs.contains(key + "UserLeft") || !prefs.contains(key + "UserRight")
                || !prefs.contains(key + "UserTop") || !prefs.contains(key + "UserBottom")) {
            return null;
        }
        return new int[] {prefs.getInt(key + "UserLeft", 0), prefs.getInt(key + "UserTop", 0),
                prefs.getInt(key + "UserRight", 0), prefs.getInt(key + "UserBottom", 0)};
    }

    /**
     * Migration: layouts saved before the user rectangle existed take the corners they have now
     * (cut back earlier or not - that is the best the old data can tell).
     */
    private static void ensureUserRects(SharedPreferences prefs) {
        SharedPreferences.Editor editor = null;
        // The statistics window has a user rectangle too: the bars move it, and it returns when they leave
        for (String key : USER_RECT_KEYS) {
            if (getUserRect(prefs, key) != null) continue;
            RectF rect = getRectangleBounds(prefs, key);
            if (rect.isEmpty()) continue;
            if (editor == null) editor = prefs.edit();
            putUserRect(editor, key, (int) rect.left, (int) rect.top, (int) rect.right, (int) rect.bottom);
        }
        if (editor != null) editor.apply();
    }

    private static RectF getRectangleBounds(SharedPreferences mPrefs, String key) {
        int topLeftX = mPrefs.getInt(key + "TopLeftX", 0);
        int topLeftY = mPrefs.getInt(key + "TopLeftY", 0);
        int topRightX = mPrefs.getInt(key + "TopRightX", 0);
        int topRightY = mPrefs.getInt(key + "TopRightY", 0);
        int bottomRightX = mPrefs.getInt(key + "BottomRightX", 0);
        int bottomRightY = mPrefs.getInt(key + "BottomRightY", 0);
        int bottomLeftX = mPrefs.getInt(key + "BottomLeftX", 0);
        int bottomLeftY = mPrefs.getInt(key + "BottomLeftY", 0);
        
        // Calculate bounds from the four corner points
        float left = Math.min(topLeftX, bottomLeftX);
        float right = Math.max(topRightX, bottomRightX);
        float top = Math.min(topLeftY, topRightY);
        float bottom = Math.max(bottomLeftY, bottomRightY);
        
        if (right <= left || bottom <= top) return new RectF();
        return new RectF(left, top, right, bottom);
    }

    private void resetOverlappingRectangles(SharedPreferences mPrefs, String[] rectangleKeys, 
                                          boolean[] needsReset, boolean[] enabledStates, int screenToCompare) {
        SharedPreferences.Editor editorReset = mPrefs.edit();
        int margin = Integer.valueOf(mPrefs.getString(Keys.LAYOUT_MARGIN, "5"));
        if (margin < 0) margin = 10;
        
        // Get dimensions
        int pipMinWidth = Launcher.calculatedPipMinWidth;
        int pipMinWidthStandard = pipMinWidth;
        int pipMinHeight = Launcher.calculatedPipMinHeight;
        int dateMinWidth = Launcher.calculatedDateMinWidth;
        int dateMinHeight = Launcher.calculatedDateMinHeight;
        int musicMinWidth = Launcher.calculatedMusicMinWidth;
        int musicMinHeight = Launcher.calculatedMusicMinHeight;
        int radioMinWidth = Launcher.calculatedRadioMinWidth;
        int radioMinHeight = Launcher.calculatedRadioMinHeight;
        
        boolean dualPip = mPrefs.getBoolean(Keys.PIP_DUAL, false);
        boolean firstPip = mPrefs.getBoolean(Keys.PIP_FIRST, false);
        boolean secondPip = mPrefs.getBoolean(Keys.PIP_SECOND, false);
        boolean thirdPip = mPrefs.getBoolean(Keys.PIP_THIRD, false);
        boolean fourthPip = mPrefs.getBoolean(Keys.PIP_FOURTH, false);
        
        // Calculate adjusted pip width
        pipMinWidth = (pipMinWidth / countEnabledPips(dualPip, firstPip, secondPip, thirdPip, fourthPip)) - (margin / 2);
        
        // Get actual count of enabled individual pips for positioning logic
        int enabledPipCount = 0;
        if (dualPip) {
            enabledPipCount = 2;
        } else {
            if (firstPip) enabledPipCount++;
            if (secondPip) enabledPipCount++;
        }
        if (thirdPip) enabledPipCount++;
        if (fourthPip) enabledPipCount++;
        
        // Calculate horizontal bar area to avoid
        boolean verticalBar = mPrefs.getBoolean(Keys.VERTICAL_BAR, false);
        boolean autoHideHorizontalBar = mPrefs.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false);
        final boolean everyPage = mPrefs.getBoolean(Keys.HORIZONTAL_BAR_EVERY_PAGE, false)
                && mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        final boolean verticalEveryPage = BarLayouts.verticalEveryPage(mPrefs);
        int orientation = LauncherApplication.sApp.getResources().getConfiguration().orientation;
        // Must be the same geometry checkAndResetIfOverlappingOnScreen() tested against, otherwise
        // a reset could place a rectangle inside the (resized) bar and be reset again on every
        // resume.
        final BarGeometry barGeometry = getBarGeometry(mPrefs, orientation);
        float horizontalBarTop = barGeometry.barTop;
        
        // Base position for first PIP - ensure it doesn't overlap with horizontal bar
        int baseX = margin;
        int baseY = margin + dateMinHeight + margin;
        
        // Adjust baseY if it would overlap with horizontal bar on screen 0
        float pipBottom = baseY + pipMinHeight;
        if (barGeometry.top && keepsBarBand(screenToCompare, everyPage, verticalBar, verticalEveryPage, autoHideHorizontalBar)) {
            // Under the bar at the top: the date, then the PiPs below it
            baseY += barGeometry.barHeight;
        } else if (keepsBarBand(screenToCompare, everyPage, verticalBar, verticalEveryPage, autoHideHorizontalBar) && pipBottom > horizontalBarTop) {
            // Calculate available space above horizontal bar
            float availableHeight = horizontalBarTop - (margin + dateMinHeight + margin);
            
            if (availableHeight >= pipMinHeight) {
                // Can fit PIPs above horizontal bar
                baseY = (int) (horizontalBarTop - pipMinHeight - margin);
            } else {
                // Not enough space, need to reduce PIP height or adjust layout
                // For now, just position at the top of available space
                baseY = margin + dateMinHeight + margin;
            }
        }
        
        int pipIndex = 0;
        
        for (int i = 0; i < rectangleKeys.length; i++) {
            if (!needsReset[i] || !enabledStates[i]) continue;
            
            String key = rectangleKeys[i];
            
            switch (key) {
                case "pipDual":
                    if (compareScreensForReset(Keys.PIP_DUAL_SCREEN, screenToCompare, mPrefs)) {
                        int x = baseX;
                        int y = baseY;
                        
                        // Ensure PIP doesn't overlap with horizontal bar on screen 0
                        int pipScreen = mPrefs.getInt(Keys.PIP_DUAL_SCREEN, 1) - 1;
                        if (keepsBarBand(pipScreen, everyPage, verticalBar, verticalEveryPage, autoHideHorizontalBar) && bandReaches(barGeometry, y, pipMinHeight)) {
                            y = fitDefaultY(barGeometry, y, pipMinHeight, margin);
                        }
                        
                        editorReset.putInt("pipDualTopLeftX", x);
                        editorReset.putInt("pipDualTopLeftY", y);
                        editorReset.putInt("pipDualTopRightX", x + pipMinWidthStandard);
                        editorReset.putInt("pipDualTopRightY", y);
                        editorReset.putInt("pipDualBottomRightX", x + pipMinWidthStandard);
                        editorReset.putInt("pipDualBottomRightY", y + pipMinHeight);
                        editorReset.putInt("pipDualBottomLeftX", x);
                        editorReset.putInt("pipDualBottomLeftY", y + pipMinHeight);
                        pipIndex++;
                    }
                    break;
                    
                case "pipFirst":
                    if (compareScreensForReset(Keys.PIP_FIRST_SCREEN, screenToCompare, mPrefs)) {
                        int x = baseX;
                        int y = baseY;
                        
                        // Ensure PIP doesn't overlap with horizontal bar on screen 0
                        int pipScreen = mPrefs.getInt(Keys.PIP_FIRST_SCREEN, 1) - 1;
                        if (keepsBarBand(pipScreen, everyPage, verticalBar, verticalEveryPage, autoHideHorizontalBar) && bandReaches(barGeometry, y, pipMinHeight)) {
                            y = fitDefaultY(barGeometry, y, pipMinHeight, margin);
                        }
                        
                        editorReset.putInt("pipFirstTopLeftX", x);
                        editorReset.putInt("pipFirstTopLeftY", y);
                        editorReset.putInt("pipFirstTopRightX", x + pipMinWidth);
                        editorReset.putInt("pipFirstTopRightY", y);
                        editorReset.putInt("pipFirstBottomRightX", x + pipMinWidth);
                        editorReset.putInt("pipFirstBottomRightY", y + pipMinHeight);
                        editorReset.putInt("pipFirstBottomLeftX", x);
                        editorReset.putInt("pipFirstBottomLeftY", y + pipMinHeight);
                        pipIndex++;
                    }
                    break;
                    
                case "pipSecond":
                    if (compareScreensForReset(Keys.PIP_SECOND_SCREEN, screenToCompare, mPrefs)) {
                        int x, y;
                        
                        if (enabledPipCount == 1) {
                            x = baseX;
                            y = baseY;
                        } else if (enabledPipCount == 2) {
                            if (firstPip) {
                                x = baseX + pipMinWidth + margin;
                            } else {
                                x = baseX;
                            }
                            y = baseY;
                        } else {
                            x = baseX + pipMinWidth + margin;
                            y = baseY;
                        }
                        
                        // Ensure PIP doesn't overlap with horizontal bar on screen 0
                        int pipScreen = mPrefs.getInt(Keys.PIP_SECOND_SCREEN, 1) - 1;
                        if (keepsBarBand(pipScreen, everyPage, verticalBar, verticalEveryPage, autoHideHorizontalBar) && bandReaches(barGeometry, y, pipMinHeight)) {
                            y = fitDefaultY(barGeometry, y, pipMinHeight, margin);
                        }
                        
                        editorReset.putInt("pipSecondTopLeftX", x);
                        editorReset.putInt("pipSecondTopLeftY", y);
                        editorReset.putInt("pipSecondTopRightX", x + pipMinWidth);
                        editorReset.putInt("pipSecondTopRightY", y);
                        editorReset.putInt("pipSecondBottomRightX", x + pipMinWidth);
                        editorReset.putInt("pipSecondBottomRightY", y + pipMinHeight);
                        editorReset.putInt("pipSecondBottomLeftX", x);
                        editorReset.putInt("pipSecondBottomLeftY", y + pipMinHeight);
                        pipIndex++;
                    }
                    break;
                    
                case "pipThird":
                    if (compareScreensForReset(Keys.PIP_THIRD_SCREEN, screenToCompare, mPrefs)) {
                        int x, y;
                        
                        if (enabledPipCount == 1) {
                            x = baseX;
                            y = baseY;
                        } else if (enabledPipCount == 2) {
                            if (pipIndex == 0) {
                                x = baseX;
                            } else {
                                x = baseX + pipMinWidth + margin;
                            }
                            y = baseY;
                        } else {
                            if (dualPip) {
                                x = baseX;
                            } else {
                                x = baseX;
                            }
                            y = baseY + pipMinHeight + margin;
                        }
                        
                        // Ensure PIP doesn't overlap with horizontal bar on screen 0
                        int pipScreen = mPrefs.getInt(Keys.PIP_THIRD_SCREEN, 1) - 1;
                        if (keepsBarBand(pipScreen, everyPage, verticalBar, verticalEveryPage, autoHideHorizontalBar) && bandReaches(barGeometry, y, pipMinHeight)) {
                            y = fitDefaultY(barGeometry, y, pipMinHeight, margin);
                        }
                        
                        editorReset.putInt("pipThirdTopLeftX", x);
                        editorReset.putInt("pipThirdTopLeftY", y);
                        editorReset.putInt("pipThirdTopRightX", x + pipMinWidth);
                        editorReset.putInt("pipThirdTopRightY", y);
                        editorReset.putInt("pipThirdBottomRightX", x + pipMinWidth);
                        editorReset.putInt("pipThirdBottomRightY", y + pipMinHeight);
                        editorReset.putInt("pipThirdBottomLeftX", x);
                        editorReset.putInt("pipThirdBottomLeftY", y + pipMinHeight);
                        pipIndex++;
                    }
                    break;
                    
                case "pipFourth":
                    if (compareScreensForReset(Keys.PIP_FOURTH_SCREEN, screenToCompare, mPrefs)) {
                        int x, y;
                        
                        if (enabledPipCount == 1) {
                            x = baseX;
                            y = baseY;
                        } else if (enabledPipCount == 2) {
                            if (pipIndex == 0) {
                                x = baseX;
                            } else {
                                x = baseX + pipMinWidth + margin;
                            }
                            y = baseY;
                        } else {
                            x = baseX + pipMinWidth + margin;
                            y = baseY + pipMinHeight + margin;
                        }
                        
                        // Ensure PIP doesn't overlap with horizontal bar on screen 0
                        int pipScreen = mPrefs.getInt(Keys.PIP_FOURTH_SCREEN, 1) - 1;
                        if (keepsBarBand(pipScreen, everyPage, verticalBar, verticalEveryPage, autoHideHorizontalBar) && bandReaches(barGeometry, y, pipMinHeight)) {
                            y = fitDefaultY(barGeometry, y, pipMinHeight, margin);
                        }
                        
                        editorReset.putInt("pipFourthTopLeftX", x);
                        editorReset.putInt("pipFourthTopLeftY", y);
                        editorReset.putInt("pipFourthTopRightX", x + pipMinWidth);
                        editorReset.putInt("pipFourthTopRightY", y);
                        editorReset.putInt("pipFourthBottomRightX", x + pipMinWidth);
                        editorReset.putInt("pipFourthBottomRightY", y + pipMinHeight);
                        editorReset.putInt("pipFourthBottomLeftX", x);
                        editorReset.putInt("pipFourthBottomLeftY", y + pipMinHeight);
                    }
                    break;
                    
                case "date":
                    if (compareScreensForReset(Keys.DATE_SCREEN, screenToCompare, mPrefs)) {
                        int dateY = margin;
                        
                        // Ensure date doesn't overlap with horizontal bar on screen 0
                        int dateScreen = mPrefs.getInt(Keys.DATE_SCREEN, 1) - 1;
                        if (keepsBarBand(dateScreen, everyPage, verticalBar, verticalEveryPage, autoHideHorizontalBar) && bandReaches(barGeometry, dateY, dateMinHeight)) {
                            dateY = fitDefaultY(barGeometry, dateY, dateMinHeight, margin);
                        }
                        
                        editorReset.putInt("dateTopLeftX", margin);
                        editorReset.putInt("dateTopLeftY", dateY);
                        editorReset.putInt("dateTopRightX", margin + dateMinWidth);
                        editorReset.putInt("dateTopRightY", dateY);
                        editorReset.putInt("dateBottomRightX", margin + dateMinWidth);
                        editorReset.putInt("dateBottomRightY", dateY + dateMinHeight);
                        editorReset.putInt("dateBottomLeftX", margin);
                        editorReset.putInt("dateBottomLeftY", dateY + dateMinHeight);
                    }
                    break;
                    
                case "music":
                    if (compareScreensForReset(Keys.MUSIC_SCREEN, screenToCompare, mPrefs)) {
                        int musicScreen = mPrefs.getInt(Keys.MUSIC_SCREEN, 1) - 1;
                        
                        if (orientation == Configuration.ORIENTATION_PORTRAIT) {
                            int musicY = margin + dateMinHeight + margin + ((pipMinHeight + margin) * 2);
                            
                            // Ensure music doesn't overlap with horizontal bar on screen 0
                            if (keepsBarBand(musicScreen, everyPage, verticalBar, verticalEveryPage, autoHideHorizontalBar) && bandReaches(barGeometry, musicY, musicMinHeight)) {
                                musicY = fitDefaultY(barGeometry, musicY, musicMinHeight, margin);
                            }
                            
                            editorReset.putInt("musicTopLeftX", margin);
                            editorReset.putInt("musicTopLeftY", musicY);
                            editorReset.putInt("musicTopRightX", margin + musicMinWidth);
                            editorReset.putInt("musicTopRightY", musicY);
                            editorReset.putInt("musicBottomRightX", margin + musicMinWidth);
                            editorReset.putInt("musicBottomRightY", musicY + musicMinHeight);
                            editorReset.putInt("musicBottomLeftX", margin);
                            editorReset.putInt("musicBottomLeftY", musicY + musicMinHeight);
                        } else {
                            int musicY = margin + radioMinHeight + margin;
                            
                            // Ensure music doesn't overlap with horizontal bar on screen 0
                            if (keepsBarBand(musicScreen, everyPage, verticalBar, verticalEveryPage, autoHideHorizontalBar) && bandReaches(barGeometry, musicY, musicMinHeight)) {
                                musicY = fitDefaultY(barGeometry, musicY, musicMinHeight, margin);
                            }
                            
                            editorReset.putInt("musicTopLeftX", margin + pipMinWidthStandard + margin);
                            editorReset.putInt("musicTopLeftY", musicY);
                            editorReset.putInt("musicTopRightX", margin + pipMinWidthStandard + margin + musicMinWidth);
                            editorReset.putInt("musicTopRightY", musicY);
                            editorReset.putInt("musicBottomRightX", margin + pipMinWidthStandard + margin + musicMinWidth);
                            editorReset.putInt("musicBottomRightY", musicY + musicMinHeight);
                            editorReset.putInt("musicBottomLeftX", margin + pipMinWidthStandard + margin);
                            editorReset.putInt("musicBottomLeftY", musicY + musicMinHeight);
                        }
                    }
                    break;
                    
                case "radio":
                    if (compareScreensForReset(Keys.RADIO_SCREEN, screenToCompare, mPrefs)) {
                        int radioScreen = mPrefs.getInt(Keys.RADIO_SCREEN, 1) - 1;
                        
                        if (orientation == Configuration.ORIENTATION_PORTRAIT) {
                            int radioY = margin + dateMinHeight + margin + ((pipMinHeight + margin) * 2);
                            
                            // Ensure radio doesn't overlap with horizontal bar on screen 0
                            if (keepsBarBand(radioScreen, everyPage, verticalBar, verticalEveryPage, autoHideHorizontalBar) && bandReaches(barGeometry, radioY, radioMinHeight)) {
                                radioY = fitDefaultY(barGeometry, radioY, radioMinHeight, margin);
                            }
                            
                            editorReset.putInt("radioTopLeftX", margin + musicMinWidth + margin);
                            editorReset.putInt("radioTopLeftY", radioY);
                            editorReset.putInt("radioTopRightX", margin + musicMinWidth + margin + radioMinWidth);
                            editorReset.putInt("radioTopRightY", radioY);
                            editorReset.putInt("radioBottomRightX", margin + musicMinWidth + margin + radioMinWidth);
                            editorReset.putInt("radioBottomRightY", radioY + radioMinHeight);
                            editorReset.putInt("radioBottomLeftX", margin + musicMinWidth + margin);
                            editorReset.putInt("radioBottomLeftY", radioY + radioMinHeight);
                        } else {
                            int radioY = margin;
                            
                            // Ensure radio doesn't overlap with horizontal bar on screen 0
                            if (keepsBarBand(radioScreen, everyPage, verticalBar, verticalEveryPage, autoHideHorizontalBar) && bandReaches(barGeometry, radioY, radioMinHeight)) {
                                radioY = fitDefaultY(barGeometry, radioY, radioMinHeight, margin);
                            }
                            
                            editorReset.putInt("radioTopLeftX", margin + dateMinWidth + margin);
                            editorReset.putInt("radioTopLeftY", radioY);
                            editorReset.putInt("radioTopRightX", margin + dateMinWidth + margin + radioMinWidth);
                            editorReset.putInt("radioTopRightY", radioY);
                            editorReset.putInt("radioBottomRightX", margin + dateMinWidth + margin + radioMinWidth);
                            editorReset.putInt("radioBottomRightY", radioY + radioMinHeight);
                            editorReset.putInt("radioBottomLeftX", margin + dateMinWidth + margin);
                            editorReset.putInt("radioBottomLeftY", radioY + radioMinHeight);
                        }
                    }
                    break;
            }
        }
        
        // apply() updates the in-memory prefs at once. A reset is a deliberate relocation, so the
        // new place is also what the element returns to once the bars leave room.
        editorReset.apply();
        SharedPreferences.Editor editorUser = null;
        for (int i = 0; i < rectangleKeys.length; i++) {
            if (!needsReset[i] || !enabledStates[i]
                    || !compareScreensForReset(SCREEN_KEYS[i], screenToCompare, mPrefs)) continue;
            RectF placed = getRectangleBounds(mPrefs, rectangleKeys[i]);
            if (placed.isEmpty()) continue;
            if (editorUser == null) editorUser = mPrefs.edit();
            putUserRect(editorUser, rectangleKeys[i], (int) placed.left, (int) placed.top,
                    (int) placed.right, (int) placed.bottom);
        }
        if (editorUser != null) editorUser.apply();
    }

    /**
     * The horizontal bar as it is really drawn, in the coordinate space the widget and PiP positions
     * are stored in: the box that holds them (user_layout / user_layout_left) with the bar at its
     * bottom edge. Workspace publishes that box's size; until it has been laid out, the screen
     * minus the status bar is used, which is the base the bar height is computed from anyway.
     *
     * Deriving this from the screen height (as before) put the rectangle a system bar too low, so
     * widgets that a taller bar had swallowed did not count as overlapping and were never reset.
     */
    private static final class BarGeometry {
        final int rootWidth;
        final int rootHeight;
        final int barHeight;
        /** First y of the bar when it is at the bottom; meaningless at the top. */
        final float barTop;
        /** The bar is at the top of the box. */
        final boolean top;

        BarGeometry(int rootWidth, int rootHeight, int barHeight, boolean top) {
            this.rootWidth = rootWidth;
            this.rootHeight = rootHeight;
            this.barHeight = barHeight;
            this.barTop = rootHeight - barHeight;
            this.top = top;
        }

        @NonNull
        @Override
        public String toString() {
            return rootWidth + "x" + rootHeight + ", bar " + barHeight + "px at the "
                    + (top ? "top" : "bottom, from y=" + barTop);
        }
    }

    private static BarGeometry getBarGeometry(SharedPreferences prefs, int orientation) {
        int statusBarHeight = HorizontalBarDimensions.pageStatusBarHeight(prefs,
                LauncherApplication.sApp.getResources());
        int rootWidth = HorizontalBarDimensions.getBarRootWidth(Launcher.screenWidth);
        int rootHeight = HorizontalBarDimensions.getBarRootHeight(Launcher.screenHeight, statusBarHeight);
        int barHeight = getHorizontalBarHeight(prefs, orientation, rootWidth, rootHeight);
        return new BarGeometry(rootWidth, rootHeight, barHeight, CreatorPrefs.of(prefs).getBoolean(Keys.HORIZONTAL_BAR_TOP, false));
    }

    /** Whether a rectangle of this height at y reaches into the horizontal bar's band. */
    private static boolean bandReaches(BarGeometry bar, int y, int height) {
        return bar.top ? y < bar.barHeight : y + height > bar.barTop;
    }

    /** y moved just out of the band of the bar (above it at the bottom, below it at the top). */
    private static int fitDefaultY(BarGeometry bar, int y, int height, int margin) {
        return bar.top ? bar.barHeight + margin : (int) (bar.barTop - height - margin);
    }

    /**
     * Whether the default positions of the elements on this screen keep out of the band of the
     * horizontal bar. The embedded bar and the persistent overlay occupy the band (the vertical bar is
     * only on the first screen, so on the other screens it does not change that); the auto-hiding
     * bar takes only a handle. Used for every element in one place so that the cases cannot drift
     * apart, which would make the overlap check reset an element to the same bad position again.
     */
    private static boolean keepsBarBand(int screen, boolean everyPage, boolean verticalBar,
            boolean verticalEveryPage, boolean autoHideHorizontalBar) {
        return barPage(screen, everyPage) && !VerticalBarPlacement.onPage(verticalBar, screen, verticalEveryPage, true)
                && !autoHideHorizontalBar;
    }

    /** Whether the horizontal bar is on this screen: the first, or any with 'Horizontal bar on every page'. */
    private static boolean barPage(int screen, boolean everyPage) {
        return screen == 0 || (everyPage && screen > 0) || (everyPage && screen < 0);
    }

    /**
     * Horizontal bar height used by the overlap checks: the same value Workspace gives the bar, taken
     * from the box the bar lives in (portrait: its width, landscape: its height - the shortest edge
     * rule as before).
     *
     * Keys.RESIZABLE_HORIZONTAL_BAR off -> the hardcoded 0.142 / 0.1638.
     * Keys.RESIZABLE_HORIZONTAL_BAR on  -> the user multiplier (HorizontalBarDimensions sanitises it).
     */
    private static int getHorizontalBarHeight(SharedPreferences prefs, int orientation,
                                          int rootWidth, int rootHeight) {
        boolean portrait = orientation == Configuration.ORIENTATION_PORTRAIT;
        boolean resizableHorizontalBar = prefs.getBoolean(Keys.RESIZABLE_HORIZONTAL_BAR, false);
        if (!resizableHorizontalBar) {
            if (portrait) {
                return (int) (rootWidth * 0.142);
            }
            return (int) (rootHeight * 0.1638);
        }
        return HorizontalBarDimensions.computeBarHeight(prefs, portrait, rootWidth, rootHeight, 0);
    }

    private boolean compareScreensForReset(String pipScreenKey, int screenToCompare, SharedPreferences mPrefs) {
        if (screenToCompare == -1) return true;
        int pipScreen = mPrefs.getInt(pipScreenKey, 1) - 1;
        return screenToCompare == pipScreen;
    }

    // Never returns 0, max value is 2
    private static int countEnabledPips(boolean dualPip, boolean firstPip, boolean secondPip, boolean thirdPip, boolean fourthPip) {
        int count = 0;
        if (firstPip || dualPip) count++;
        if (secondPip || dualPip) count++;
        if (thirdPip) count++;
        if (fourthPip) count++;
        return Math.min(Math.max(1, count), 2);
    }
    
    /**
     * Whether the package is installed and enabled. Asked on the main thread (Launcher's side
     * bars), so a package manager failure must not escape: an app that cannot be checked counts
     * as installed, as only a definite "not installed" may hide it.
     */
    public static boolean isPackageInstalled(String packageName) {
        try {
            PackageManager packageManager = LauncherApplication.sApp.getPackageManager();
            return packageManager.getApplicationInfo(packageName, 0).enabled;
        }
        catch (PackageManager.NameNotFoundException e) {
            return false;
        }
        catch (RuntimeException e) {
            Log.w(TAG, "Cannot check whether " + packageName + " is installed: " + e);
            return true;
        }
    }

    public static Bitmap glideLoader(int drawable) {
        final Bitmap[] iconBitmap = new Bitmap[1];
        LauncherGlideBitmapLoader.loadBitmapAsync(drawable, new LauncherGlideBitmapLoader.BitmapLoadListener() {
            @Override
            public void onBitmapLoaded(@NonNull Bitmap bitmap) {
                iconBitmap[0] = bitmap;
            }

            @Override
            public void onLoadFailed() {
                Log.i("glideLoader", "load failed for drawable: " + drawable);
                iconBitmap[0] = BitmapFactory.decodeResource(LauncherApplication.sApp.getResources(), drawable);
            }
        });
        return iconBitmap[0];
    }
}
