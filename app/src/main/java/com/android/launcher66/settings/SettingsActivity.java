package com.android.launcher66.settings;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.preference.PreferenceManager;

import com.android.launcher66.LauncherApplication;
import com.android.launcher66.PendingUpdateStore;
import com.android.launcher66.ThemeAccent;
import com.android.launcher66.R;
import com.android.launcher66.ScreenScale;
import com.android.launcher66.DateWidgetOptions;
import com.android.launcher66.SettingsHomeReturn;
import com.android.launcher66.StatusBarPeek;
import com.fyt.skin.SkinAttribute;
import com.fyt.skin.SkinUtils;

import java.lang.ref.WeakReference;
import java.time.ZoneId;
import java.util.concurrent.Executor;

public class SettingsActivity extends AppCompatActivity {

    // Settings main activity 
    private static WeakReference<SettingsActivity> mSettingsActivity;
    private SharedPreferences sharedPrefs;
    private boolean captureHomeSettings;
    private HomeSettingsSnapshot homeSettings;
    private static final String TAG = "SettingsActivity";
    static final String DATE_WIDGET = "com.android.launcher66.DATE_WIDGET";

    static final String MUSIC_WIDGET = "com.android.launcher66.MUSIC_WIDGET";

    static final String RADIO_WIDGET = "com.android.launcher66.RADIO_WIDGET";

    public static Intent radioWidgetIntent(Context context) {
        return new Intent(context, SettingsActivity.class).putExtra(RADIO_WIDGET, true);
    }

    public static Intent musicWidgetIntent(Context context) {
        return new Intent(context, SettingsActivity.class).putExtra(MUSIC_WIDGET, true);
    }

    static final String BAR_MUSIC_WIDGET = "com.android.launcher66.BAR_MUSIC_WIDGET";

    public static Intent barMusicWidgetIntent(Context context) {
        return new Intent(context, SettingsActivity.class).putExtra(BAR_MUSIC_WIDGET, true);
    }

    static final String BAR_WEATHER_WIDGET = "com.android.launcher66.BAR_WEATHER_WIDGET";

    public static Intent barWeatherWidgetIntent(Context context) {
        return new Intent(context, SettingsActivity.class).putExtra(BAR_WEATHER_WIDGET, true);
    }

    public static Intent dateWidgetIntent(Context context, DateWidgetOptions options) {
        return new Intent(context, SettingsActivity.class).putExtra(DATE_WIDGET, options.name());
    }
    private final Helpers helpers = new Helpers(); 
    private boolean isReceiverRegistered = false;
    public static boolean isPortrait = false;
    /** The status bar as "System bars" asks, as on the home screen (SettingsStatusBar; D-144). */
    private SettingsStatusBar mStatusBar;

    public static int orientation;
    public static int orientationDimension;
    public static int orientedWidth;
    public static int calculatedStatsWidth;
    public static int calculatedStatsHeight;
    public static int calculatedPipMinHeight;
    public static int calculatedPipMinWidth;
    public static int calculatedDateMinHeight; 
    public static int calculatedDateMinWidth;
    public static int calculatedMusicMinHeight;
    public static int calculatedMusicMinWidth;
    public static int calculatedRadioMinHeight;
    public static int calculatedRadioMinWidth;
    public static int statusBarHeight;
    public static int screenWidth;
    public static int screenHeight;
    public static int barHeight;
    public static int progressWidth;
    public static int progressHeight;
    public static int nestedPaddingStart;
    public static int nestedPaddingEnd;
    public static int dialogMargin;
    public static int dialogPadding;
    public static int adaptiveCoordinatesSize;
    public static int adaptiveNameTextSize;
    
    /**
     * Non-FYT devices (phones): the sizes PreferenceScaleHelper and the creators' scaleView() used
     * to give the settings by shrinking every list row after it was already on screen (a visible
     * jump, a squeezed nested indent) -- now applied here, before anything is inflated, at the
     * density ScreenScale works out from the screen's size. On a 1080 x 2340 phone at 440 dpi:
     *   landscape: everything at 0.75 of the screen's density;
     *   portrait:  icons, switches, paddings and row heights at 0.5, text at 0.75 (fontScale 1.5).
     * Those shares of the screen are what every other phone and tablet gets.
     */
    private static final float NON_FYT_TEXT_SCALE_PORTRAIT = 1.5f;

    /** Orientation the density was chosen for; another one needs a recreate(). */
    private int mScaledForOrientation = Configuration.ORIENTATION_UNDEFINED;

    @Override
    protected void attachBaseContext(Context newBase) {
        // "Settings text size" (SettingsTextScale): the font scale of the whole activity, the dialogs included
        float text = textFactor(newBase);
        if (LauncherApplication.isFytDevice()) {
            super.attachBaseContext(text == 1f ? newBase : withFontScale(newBase, text));
            return;
        }
        mScaledForOrientation = newBase.getResources().getConfiguration().orientation;
        super.attachBaseContext(withScaledDensity(newBase, text));
    }

    /** The factor of "Settings text size", read through the application (its preferences are in memory). */
    private static float textFactor(Context base) {
        Context app = base.getApplicationContext() != null ? base.getApplicationContext() : base;
        return SettingsTextScale.factor(PreferenceManager.getDefaultSharedPreferences(app)
                .getInt(SettingsTextScale.KEY, SettingsTextScale.DEFAULT));
    }

    /**
     * The context with only its font scale changed: the rest of the configuration follows the system, a turn of the
     * screen too (a FYT unit turns without a new activity).
     */
    private static Context withFontScale(Context base, float factor) {
        Configuration override = new Configuration();
        override.fontScale = base.getResources().getConfiguration().fontScale * factor;
        return base.createConfigurationContext(override);
    }

    private static Context withScaledDensity(Context base, float textFactor) {
        Configuration config = ScreenScale.scaledConfiguration(base.getResources());
        if (config == null) {
            return textFactor == 1f ? base : withFontScale(base, textFactor);
        }
        config.fontScale *= textFactor;
        return base.createConfigurationContext(config);
    }

    /**
     * A context for the creator's screens with their rectangles (CreatorScreen, CreatorAppStats): the settings' own,
     * with "Settings text size" taken out of its font scale, since those screens are drawn to the launcher's scale
     * (SettingsTextScale). The same context at 100.
     */
    public static Context withoutTextScale(Context context) {
        float factor = textFactor(context);
        if (factor == 1f || context == null) {
            return context;
        }
        android.view.ContextThemeWrapper wrapper = new android.view.ContextThemeWrapper(context, themeOf(context));
        Configuration override = new Configuration();
        override.fontScale = context.getResources().getConfiguration().fontScale / factor;
        wrapper.applyOverrideConfiguration(override);
        return wrapper;
    }

    /** The theme of the activity a context belongs to, else the application's. */
    private static int themeOf(Context context) {
        Context c = context;
        while (c instanceof android.content.ContextWrapper && !(c instanceof android.app.Activity)) {
            c = ((android.content.ContextWrapper) c).getBaseContext();
        }
        if (c instanceof android.app.Activity) {
            try {
                int theme = c.getPackageManager().getActivityInfo(((android.app.Activity) c).getComponentName(), 0)
                        .getThemeResource();
                if (theme != 0) {
                    return theme;
                }
            } catch (android.content.pm.PackageManager.NameNotFoundException ignore) {
                // the application's theme then
            }
        }
        return context.getApplicationInfo().theme;
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // The activity handles rotation itself, but the scaled density depends on it.
        if (!LauncherApplication.isFytDevice()
                && mScaledForOrientation != Configuration.ORIENTATION_UNDEFINED
                && newConfig.orientation != mScaledForOrientation) {
            recreate();
        }
    }

    /**
     * Non-FYT: the PiP and widget rows size their buttons and the Window/PiP switch as a share of
     * the row's measured height. The old per-row shrink scaled those controls by 0.5 (portrait) /
     * 0.75 (landscape) of what they had at the screen's own density; at this activity's scaled
     * density the row is mostly text (0.75) and paddings (0.5), so a share of it comes out larger.
     * This factor turns it back into the old size: old row scale x the row height at the screen's
     * own density / the row height at the old scaled density, both estimated like the rows'
     * resolveRowHeightFallback(). The densities cancel out, so it is the same on every screen,
     * as the sizes the rows are a share of now are. 1 on FYT units.
     */
    public static float legacyControlScale(Context ctx) {
        if (!ScreenScale.applies() || ctx == null) return 1f;
        boolean portrait = ctx.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_PORTRAIT;
        float textScale = portrait ? NON_FYT_TEXT_SCALE_PORTRAIT : 1f;
        float fontScale = android.content.res.Resources.getSystem().getConfiguration().fontScale;
        // Row heights in units of the screen's own density: text lines + padding.
        float rowOwn = (16f + 14f) * 1.3f * fontScale + 32f;
        float rowScaledText = (16f + 14f) * 1.3f * fontScale * textScale + 32f;
        return rowOwn / rowScaledText;
    }

    /** Both creators use the same controls. Their sizes follow the space in creator_bar.xml. */
    static TextView bindCreatorControls(View root, View.OnClickListener listener) {
        int accent = ThemeAccent.color(root.getContext());
        int pressed = ColorUtils.blendARGB(accent,
                ColorUtils.calculateLuminance(accent) < 0.1 ? Color.WHITE : Color.BLACK, 0.35f);
        ColorStateList tint = new ColorStateList(
                new int[][] {{android.R.attr.state_pressed}, {}}, new int[] {pressed, accent});
        ImageButton[] arrows = {
                root.findViewById(R.id.top_up), root.findViewById(R.id.top_down),
                root.findViewById(R.id.bottom_up), root.findViewById(R.id.bottom_down),
                root.findViewById(R.id.left_to_left), root.findViewById(R.id.left_to_right),
                root.findViewById(R.id.right_to_left), root.findViewById(R.id.right_to_right)};
        bindArrows(root.findViewById(R.id.creator_buttons), arrows, tint, listener);
        bindArrows(root.findViewById(R.id.stats_arrows), new ImageButton[]{
                root.findViewById(R.id.stats_left), root.findViewById(R.id.stats_up),
                root.findViewById(R.id.stats_down), root.findViewById(R.id.stats_right)}, tint, listener);
        TextView confirm = root.findViewById(R.id.confirm_layout);
        confirm.setTextColor(ThemeAccent.onButton(accent));
        confirm.setBackgroundColor(accent);
        confirm.setOnClickListener(listener);
        if (!LauncherApplication.isFytDevice()) {
            padForSystemBars(root);
        }
        TextView name = root.findViewById(R.id.rectangle_name);
        name.setSelected(true);
        return name;
    }

    private static void bindArrows(View strip, ImageButton[] arrows, ColorStateList tint,
                                   View.OnClickListener listener) {
        for (ImageButton arrow : arrows) {
            arrow.setImageTintList(tint);
            arrow.setOnClickListener(listener);
        }
        strip.addOnLayoutChangeListener(
                (view, l, t, r, b, oldL, oldT, oldR, oldB) -> sizeCreatorArrows(arrows));
    }

    /** The four images are rotations of the same triangle. Fit them at one scale, keeping
     * the full touch targets and a small gap where the LEFT and RIGHT arrows meet. */
    private static void sizeCreatorArrows(ImageButton[] arrows) {
        float scale = Float.MAX_VALUE;
        for (ImageButton button : arrows) {
            Drawable image = button.getDrawable();
            scale = Math.min(scale, Math.min(0.92f * button.getWidth() / image.getIntrinsicWidth(),
                    (float) button.getHeight() / image.getIntrinsicHeight()));
        }
        Matrix matrix = new Matrix();
        for (ImageButton button : arrows) {
            Drawable image = button.getDrawable();
            matrix.setScale(scale, scale);
            matrix.postTranslate((button.getWidth() - image.getIntrinsicWidth() * scale) / 2f,
                    (button.getHeight() - image.getIntrinsicHeight() * scale) / 2f);
            button.setImageMatrix(matrix);
        }
    }

    /**
     * Through the application's context, as in Launcher: it already knows the files' paths,
     * this activity's own context would look each one up on disk again (StrictMode).
     */
    @Override
    public SharedPreferences getSharedPreferences(String name, int mode) {
        return getApplicationContext().getSharedPreferences(name, mode);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        if (!LauncherApplication.isFytDevice()) {
            // Before anything is inflated, fragments restored by super.onCreate() included.
            getTheme().applyStyle(R.style.SettingsTheme_PhoneRows, true);
        }
        super.onCreate(savedInstanceState);
        SettingsListDrag.install(getSupportFragmentManager());
        SettingsDialogs.watchPreferences(getSupportFragmentManager());
        calculateLayoutDimensions();
        mSettingsActivity = new WeakReference<>(this);
        if (!LauncherApplication.isFytDevice()) {
            setupEdgeToEdge();
        }
        /**
         *  Update the sunrise and sunset times if the night mode feature is disabled.
         *  This prevents an error related to empty strings and gives more accurate results if the function 
         *  had been used at least once and then wasn't used for longer time.
        */
        sharedPrefs = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
        // "Show notification bar" off: the bar is hidden here too, and the pages take the whole height
        mStatusBar = new SettingsStatusBar(getWindow(), sharedPrefs);
        // A page open while the room at the top changes pads again: it kept the old room (KI-71)
        mStatusBar.setOnContentTopChanged(this::padFollowedTops);
        mStatusBar.start();
        getSupportFragmentManager().addOnBackStackChangedListener(() -> {
            if (mStatusBar != null) mStatusBar.peek().onContentChanged("settings page");
        });
        boolean nightMode = sharedPrefs.getBoolean("night_mode", false); 
        if (!nightMode) {
            getSunriseAndSunsetTimes();
        }

        // determine class likely containing canbus codes
        SharedPreferences mPrefs = SessionPrefs.get();
        String can = mPrefs.getString("canbus_class", "empty");
        if (can.equals("empty")) {
            new CanbusClasses().execute();
        }
        helpers.setSettingsOpenedBoolean(true);
        if (savedInstanceState == null) {
            // Opened afresh: from the top (SettingsScrollMemory), and no dialog of an earlier one (SettingsDialogMemory)
            SettingsScrollMemory.forget();
            SettingsDialogMemory.forget();
            SettingsHomeReturn.opened();
            // The drawer opens the list of a tab's apps, or of the hidden ones, on its own (DrawerAppsFragment.intent)
            Intent opened = getIntent();
            androidx.fragment.app.Fragment first = HomeDateExit.take(opened);
            if (first != null) {
                getSupportFragmentManager().beginTransaction().replace(android.R.id.content, first).commitNow();
                return;
            }
            String widget = opened == null ? null : opened.getStringExtra(DATE_WIDGET);
            if (opened != null && opened.getBooleanExtra(MUSIC_WIDGET, false)) {
                first = new MusicWidgetFragment();
            } else if (opened != null && opened.getBooleanExtra(BAR_MUSIC_WIDGET, false)) {
                first = new BarMusicFragment();
            } else if (opened != null && opened.getBooleanExtra(BAR_WEATHER_WIDGET, false)) {
                first = new BarWeatherFragment();
            } else if (opened != null && opened.getBooleanExtra(RADIO_WIDGET, false)) {
                first = new RadioWidgetFragment();
            } else if (DateWidgetOptions.HOME.name().equals(widget)) {
                first = new HomeDateFragment();
            } else if (DateWidgetOptions.BAR.name().equals(widget)) {
                first = new BarDateFragment();
            } else if (opened != null && (opened.hasExtra(DrawerAppsFragment.EXTRA_TAB)
                    || opened.hasExtra(DrawerAppsFragment.FOLDER_ID))) {
                first = DrawerAppsFragment.fromIntent(opened);
            } else if (opened != null && opened.getBooleanExtra(DrawerFoldersFragment.OPEN_FOLDERS, false)) {
                first = new DrawerFoldersFragment();
            } else if (opened != null && opened.getBooleanExtra(SettingsFragmentSecond.OPEN_HOME_FOLDER, false)) {
                first = SettingsFragmentSecond.forHomeFolder();
            } else {
                first = new SettingsFragmentFirst();
                captureHomeSettings = true;
            }
            getSupportFragmentManager()
                .beginTransaction()
                .replace(android.R.id.content, first)
                .commit();
        }     
    }   

    public static SettingsActivity getSettingsActivity() {
        return mSettingsActivity != null ? mSettingsActivity.get() : null;
    }

    private void setupEdgeToEdge() {
        Window window = getWindow();
        
        // Make the status bar and navigation bar transparent
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Android 11+ (API 30+)
            window.setDecorFitsSystemWindows(false);
        } else {
            // Android 8-10 (API 26-29)
            View decorView = window.getDecorView();
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            decorView.setSystemUiVisibility(flags);
        }
        
        Log.i(TAG, "Edge-to-edge setup complete");
    }

    private void calculateLayoutDimensions() {
        statusBarHeight = getStatusBarHeight();
        screenWidth = LauncherApplication.getScreenWidth(); 
        screenHeight = LauncherApplication.getScreenHeight(); 
        if (screenWidth <= 0 || screenHeight <= 0) {
            // calculateDimension() throws for a zero size; the display metrics always have one.
            DisplayMetrics metrics = getResources().getDisplayMetrics();
            screenWidth = metrics.widthPixels;
            screenHeight = metrics.heightPixels;
        }

        orientation = getResources().getConfiguration().orientation;
        // Static, so it has to be set both ways: it stayed true after a single portrait start.
        isPortrait = orientation == Configuration.ORIENTATION_PORTRAIT;
        if (isPortrait) {
            orientationDimension = screenHeight;
            orientedWidth = screenWidth;
        } else {
            // Landscape, and also an undefined orientation, which left both values unset (0 on the
            // first start), so calculateDimension() below threw.
            orientationDimension = screenWidth;
            orientedWidth = screenHeight;
        }

        calculatedStatsWidth = calculateDimension(orientationDimension, 21.75);
        calculatedStatsHeight = calculateDimension(orientationDimension, 5.0);
        // Same short-edge based minimums as Launcher, from one shared class.
        WidgetMetrics.Metrics wm = WidgetMetrics.compute(screenWidth, screenHeight);
        calculatedPipMinHeight = wm.pipMinHeight;
        calculatedPipMinWidth = wm.pipMinWidth;
        calculatedDateMinHeight = wm.dateMinHeight;
        calculatedDateMinWidth = wm.dateMinWidth;
        calculatedMusicMinHeight = wm.musicMinHeight;
        calculatedMusicMinWidth = wm.musicMinWidth;
        calculatedRadioMinHeight = wm.radioMinHeight;
        calculatedRadioMinWidth = wm.radioMinWidth;

        boolean proportional = ScreenScale.applies();
        barHeight = calculateDimension(orientationDimension, 9.0);

        progressWidth = calculateDimension(orientationDimension, 35.0);
        progressHeight = calculateDimension(orientationDimension, 13.75);

        // The indents are shares of the row width. In landscape that is the longer side they
        // are taken from; in portrait they were the longer side's share too, so they grew with
        // the screen's height: now the same share of the width a 1080 x 2340 phone had.
        int indentBase = proportional && isPortrait
                ? Math.round(screenWidth * (float) ScreenScale.REFERENCE_LONG_SIDE_PX
                        / ScreenScale.REFERENCE_SHORT_SIDE_PX)
                : orientationDimension;
        nestedPaddingStart = calculateDimension(indentBase, 6.5);
        nestedPaddingEnd = calculateDimension(indentBase, 0.8);

        dialogMargin = calculateDimension(orientationDimension, 0.95);
        dialogPadding = calculateDimension(orientationDimension, 0.9);

        adaptiveCoordinatesSize = calculateAdaptiveTextSize(orientationDimension, 50);
        // In pixels of the creator canvas: the reference phone's size, grown with the screen.
        adaptiveNameTextSize = !proportional ? calculateAdaptiveTextSize(orientationDimension, 40)
                : Math.round(calculateAdaptiveTextSize(ScreenScale.REFERENCE_LONG_SIDE_PX, 40)
                        * orientationDimension / (float) ScreenScale.REFERENCE_LONG_SIDE_PX);
        // The font and the widths of the statistics window: the settings may run on their own, before the launcher
        StatsWindowSize.ensureSaved(this, PreferenceManager.getDefaultSharedPreferences(this));
    }

    public int calculateDimension(int dimension, double percentage) {
        if (dimension <= 0 || percentage < 0 || percentage > 100) {
            throw new IllegalArgumentException("Invalid input: dimension must be positive, and percentage must be between 0 and 100.");
        }
        double result = (percentage / 100.0) * dimension;
        return (int) result;
    }

    public int calculateAdaptiveTextSize(int screenWidth, double baseSize) {
        if (screenWidth <= 0 || baseSize <= 0) {
            throw new IllegalArgumentException("Invalid input parameters");
        }

        double ratio = screenWidth / 2000.0;
        double scaleFactor = Math.pow(ratio, 0.5); 
        
        return (int) (baseSize * scaleFactor);
    }

    /**
     * Pads a creator screen on every side by the system bars (and the display cutout) its window
     * really lies under, so whatever it constrains to its parent stays clear of them; at the top
     * nothing while the user hides the status bar, not even for a camera cutout there
     * (SettingsStatusBar.creatorRoom: the A55 showed a grey band of the cutout's height). These are
     * the window's own insets, not the status_bar_height / navigation_bar_height dimensions: those
     * say how big a bar is, not whether this window is under it, nor on which side the navigation
     * bar is. Read from the window once the screen is attached: dispatched insets never reach it,
     * AppCompat's (hidden) action bar layout takes them on the way, and the screen is added after
     * they went out.
     */
    static void padForSystemBars(@NonNull View root) {
        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();
        final Runnable apply = () -> {
            WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(root);
            if (insets == null) return;
            SettingsActivity activity = getSettingsActivity();
            // No room for a bar the user hides: one shown for a while lies over the screen (SettingsStatusBar)
            Insets bars = SettingsStatusBar.creatorRoom(insets,
                    activity != null && activity.statusBarHiddenByUser());
            root.setPadding(left + bars.left, top + bars.top, right + bars.right, bottom + bars.bottom);
            Log.d(TAG, "Creator insets: " + bars);
        };
        if (root.isAttachedToWindow()) apply.run();
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(@NonNull View v) {
                apply.run();
            }

            @Override
            public void onViewDetachedFromWindow(@NonNull View v) {
            }
        });
    }

    public int getStatusBarHeight() {
        int result = 0;
        // The system bars are drawn at the screen's real density, not at this activity's
        // reference density (see attachBaseContext()).
        android.content.res.Resources res = getApplicationContext().getResources();
        int resourceId = res.getIdentifier("status_bar_height", "dimen", "android");
        if (resourceId > 0) {
            result = res.getDimensionPixelSize(resourceId);
        }
        Log.i(TAG, "Status bar height: " + result);
        return result;
    }

    /**
     * The room the pages keep at the top for the status bar, px: the top of the insets their content was given, which
     * is none while the user hides the bar ("Show notification bar" off; SettingsStatusBar.statusBarRoom). For the
     * phones' pages, which pad themselves.
     */
    public int statusBarRoom() {
        int height = getStatusBarHeight();
        return mStatusBar != null ? mStatusBar.statusBarRoom(height) : height;
    }

    /**
     * The views whose top is padded by {@link #statusBarRoom} (SettingsSystemBars). Weak: a page's view goes with the page.
     */
    private final java.util.WeakHashMap<View, Boolean> mFollowedTops = new java.util.WeakHashMap<>();

    /** Pads the view's top again whenever the room at the top changes: the bar hidden or shown, a turn of the screen. */
    void followTopRoom(@NonNull View view) {
        mFollowedTops.put(view, Boolean.TRUE);
    }

    /** The top of every followed view, as the room at the top is now. Only the top: the rest is the page's own. */
    private void padFollowedTops() {
        if (mFollowedTops.isEmpty()) {
            return;
        }
        int top = statusBarRoom();
        for (View view : new java.util.ArrayList<>(mFollowedTops.keySet())) {
            if (view != null && view.getPaddingTop() != top) {
                view.setPadding(view.getPaddingLeft(), top, view.getPaddingRight(), view.getPaddingBottom());
            }
        }
    }

    /** Whether the user hides the status bar, here as on the home screen. */
    public boolean statusBarHiddenByUser() {
        return mStatusBar != null && mStatusBar.hidden();
    }

    /** For the pages' back buttons (SettingsSystemBars) and the tests. */
    SettingsStatusBar statusBar() {
        return mStatusBar;
    }

    /**
     * A swipe down from the top edge while the status bar is hidden is the system's, and a swipe up or down under the bar
     * shown for a while is the surface's: the settings' views get ACTION_CANCEL instead, so that no row takes it for a
     * tap (StatusBarPeek.filterTouch, as the home screen does).
     */
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        StatusBarPeek.Touch touch = mStatusBar != null ? mStatusBar.filterTouch(ev) : StatusBarPeek.Touch.PASS;
        if (touch == StatusBarPeek.Touch.PASS) {
            return super.dispatchTouchEvent(ev);
        }
        if (touch == StatusBarPeek.Touch.CANCEL) {
            MotionEvent cancel = MotionEvent.obtain(ev);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
        }
        return true;
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (mStatusBar != null) {
            // A bar shown for a while goes the user's time after the notifications closed over the settings
            mStatusBar.onWindowFocusChanged(hasFocus);
        }
    }

    public int getNavigationBarHeight() {
        int result = 0;
        // The system bars are drawn at the screen's real density, not at this activity's
        // reference density (see attachBaseContext()).
        android.content.res.Resources res = getApplicationContext().getResources();
        int resourceId = res.getIdentifier("navigation_bar_height", "dimen", "android");
        if (resourceId > 0) {
            result = res.getDimensionPixelSize(resourceId);
        }
        Log.i(TAG, "Navigation bar height: " + result);
        return result;
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    public void startWatch() {
        if (mReceiver != null && !isReceiverRegistered) {
            IntentFilter mFilter = new IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    registerReceiver(mReceiver, mFilter, Context.RECEIVER_EXPORTED);
                } else {
                    registerReceiver(mReceiver, mFilter);
                }
                isReceiverRegistered = true; 
            } catch (Exception e) {
                Log.e(TAG, "Error registering receiver", e);
            }
        }
    }

    public void stopWatch() {
        if (isReceiverRegistered && mReceiver != null) {
            try {
                unregisterReceiver(mReceiver);
            } catch (IllegalArgumentException e) {
                Log.e(TAG, "Receiver not registered", e);
            }
            isReceiverRegistered = false; 
        }
    }

    @SuppressWarnings("FieldMayBeFinal")
    private BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override 
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_CLOSE_SYSTEM_DIALOGS.equals(action)) {
                String reason = intent.getStringExtra(Keys.SYSTEM_DIALOG_REASON_KEY);
                if (Keys.SYSTEM_DIALOG_REASON_HOME_KEY.equals(reason)) {
                    if (getSupportFragmentManager().findFragmentById(android.R.id.content)
                            instanceof HomeWidgetFragment<?> editor && editor.homePressed()) return;
                    prepareHomeExit();
                }
            }
        }
    };

    @Override protected void onPostResume() {
        super.onPostResume();
        // Take this once, after the preferences have installed their defaults. Returning from a
        // dialog or from Android settings must not erase a change made earlier in this visit.
        if (captureHomeSettings) {
            captureHomeSettings = false;
            homeSettings = new HomeSettingsSnapshot(sharedPrefs.getAll());
        }
    }

    /** A restored activity or a direct editor has no reliable snapshot of the original home. */
    boolean needsHomeUpdate() {
        if (homeSettings == null || CrashLoopGuard.isSafeMode()
                || !(getSupportFragmentManager().findFragmentById(android.R.id.content)
                        instanceof SettingsFragmentFirst)
                || helpers.hasLayoutTypeChanged() || helpers.hasBarSettingsChanged()
                || helpers.hasCorrectionChanged() || helpers.hasUserOpenedCreator()
                || helpers.isBackFromCreator() || homeSettings.changed(sharedPrefs.getAll())) return true;
        Log.d(TAG, "Home settings unchanged, keeping the pages and bar windows");
        return false;
    }

    /** With an invalid widget draft the launcher refresh belongs to the confirmed exit. */
    void prepareHomeExit() {
        // Left for the home screen: the next opening starts from the top (SettingsScrollMemory)
        SettingsScrollMemory.leftForHome();
        AppListStatsDialogFragment.dismissListDialog(getSupportFragmentManager());
        AppListPipDialogFragment.dismissListDialog(getSupportFragmentManager());
        stopWatch();
        Log.i("Home Receiver", "home clicked");
        boolean initLayout = sharedPrefs.getBoolean(Keys.USER_INIT_LAYOUT, false);
        boolean userLayoutBool = sharedPrefs.getBoolean(Keys.USER_LAYOUT, false);
        if (initLayout != userLayoutBool) {
            helpers.setLayoutTypeChanged(true);
        }
        boolean refresh = needsHomeUpdate();
        helpers.setBackFromCreator(false);
        if (refresh) helpers.checkAndResetIfOverlappingOnScreen(-1);
        new VersionChecker().cancelDownload();
        // Brightness: SettingsFragmentFirst.onStop() applies it, after a home press too.

        if (refresh) PendingUpdateStore.saveIfGreater(this, SystemClock.uptimeMillis());
        SettingsHomeReturn.left(this);
    }

    private void getSunriseAndSunsetTimes() {
        if (ActivityCompat.checkSelfPermission(LauncherApplication.sApp, 
                android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(LauncherApplication.sApp, 
                android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {

            DeviceLocation.lastKnown(LauncherApplication.sApp, new LocationSuccessListener());
        }
    }

    private static class LocationSuccessListener implements DeviceLocation.Receiver {
        @Override
        public void onLocation(Location location) {
            SharedPreferences mPrefs = PreferenceManager.getDefaultSharedPreferences(LauncherApplication.sApp);
            double lat;
            double longt;
            if (location != null) {
                SharedPreferences.Editor editor = mPrefs.edit();
                lat = location.getLatitude();
                longt = location.getLongitude();
                editor.putString("latiude", String.valueOf(lat));
                editor.putString("longitude", String.valueOf(longt));
                editor.apply();
            } else {
                String latStr = mPrefs.getString("latiude", null);
                String lngStr = mPrefs.getString("longitude", null);
                if (latStr != null && lngStr != null) {
                    lat = Double.parseDouble(latStr);
                    longt = Double.parseDouble(lngStr);   
                } else return;
            }
            String urlString = "https://api.sunrise-sunset.org/json?lat=" + lat + "&lng=" + longt + 
                "&date=today" + "&tzid=" + String.valueOf(ZoneId.systemDefault());

            SunTask sunTask = new SunTask(LauncherApplication.sApp, lat, longt, true);
            sunTask.execute(urlString);
        }
    }

    private void clearSkinReferences() {
        try {
            SkinAttribute skinAttribute = SkinUtils.getSkinAttr();
            if (skinAttribute != null) {
                skinAttribute.clear();
            }
        } catch (Exception e) {
            Log.w(TAG, "Error clearing skin references", e);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Same package as the home screen: tell the statistics window at once that this is not the home screen
        CanbusService.onLauncherOwnScreen(getClass().getSimpleName());
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Not for a turn of the screen: the lists come back with the new settings, as the other DialogFragments do.
        // Dismissed here, before the state is saved, they were gone after a turn.
        if (!isChangingConfigurations()) {
            AppListStatsDialogFragment.dismissListDialog(getSupportFragmentManager());
            AppListPipDialogFragment.dismissListDialog(getSupportFragmentManager());
        }
        System.gc();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (mStatusBar != null) mStatusBar.setOnScreen(true);
        startWatch();
    }

    @Override
    protected void onStop() {
        stopWatch();
        if (mStatusBar != null) mStatusBar.setOnScreen(false);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        stopWatch();
        if (mStatusBar != null) {
            mStatusBar.stop();
        }
        helpers.setSettingsOpenedBoolean(false);
        clearSkinReferences();
        mReceiver = null;
        sharedPrefs = null;

        if (mSettingsActivity != null && mSettingsActivity.get() == this) {
            mSettingsActivity.clear();
            mSettingsActivity = null;
        }
        super.onDestroy();
        // "Restart launcher": the process ends now that the settings are gone (LauncherRestart)
        LauncherRestart.onSettingsDestroyed(this);
    }
}
