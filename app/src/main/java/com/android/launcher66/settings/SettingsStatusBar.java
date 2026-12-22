package com.android.launcher66.settings;

import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.android.launcher66.CreatorPrefs;
import com.android.launcher66.StatusBarPeek;
import com.android.launcher66.StatusBarStyle;
import com.android.launcher66.ThemeAccent;
import com.android.launcher66.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The settings window's status bar as "System bars" asks, as on the home screen (the owner, 2026-12-14, D-144): with
 * "Show notification bar" off the bar is hidden here too, and the window's content takes the whole height, the screen
 * creator's field included, which the bar took the top of before. A swipe from the top edge shows the bar for the
 * seconds of the slider under the switch, a swipe up under it hides it at once, and a swipe down under it opens the
 * notifications (StatusBarPeek, TopEdgeSwipe). With the bar shown, the default, nothing here changes the window.
 *
 * <p>The rules:
 * <ul>
 *   <li>Read through CreatorPrefs, as the launcher reads them: with "Stock layout" the bar is shown.</li>
 *   <li>Applied when the window is made and whenever one of {@link #KEYS} changes, so that a change in "System bars"
 *       counts at once, while the page that made it is still open.</li>
 *   <li>The content keeps no room for a bar the user hides, nor for a camera cutout at the top then
 *       ({@link #withoutStatusBar}), as the home screen's page (SystemBarRules.layoutTop): on a FYT unit the window's
 *       content root does not pad its top by the bar's inset, and on a phone the page's title goes to the top
 *       of the screen. So the page does not move when the bar is shown for a while; the bar lies over its top. To be
 *       drawn under the cutout at all, the window is laid out into the short edges while the bar is hidden, as the
 *       home screen's (SystemBarRules.cutoutMode): with the default mode Android 9 to 14 keep a hidden bar's cutout
 *       free, and the window's top was a black band there.</li>
 *   <li>A phone's pages pad their top by {@link #statusBarRoom}. That room is the top of the insets the content was
 *       given ({@link #contentTop}), not the status_bar_height dimension: with a camera cutout the bar can be taller than
 *       that, and a page that stays open while the bar is hidden or shown again is padded again
 *       ({@link #setOnContentTopChanged}). Before the first insets the dimension stands in for it.</li>
 *   <li>A creator screen keeps no room at the top for a hidden bar or the cutout there either ({@link #creatorRoom}).</li>
 *   <li>While the bar is hidden, the title bars have a back button ({@link SettingsBackButton}).</li>
 *   <li>Hiding or showing the bar changes the room of the home screen's pages as a bar of the launcher does: the
 *       widgets and the PiP panes are fitted to it (the owner, 2026-12-22;
 *       {@link HorizontalBarDimensions#onStatusBarToggled}).</li>
 * </ul>
 * Main thread only. The preferences are in memory: reading them does no I/O.
 */
final class SettingsStatusBar implements SharedPreferences.OnSharedPreferenceChangeListener {

    private static final String TAG = "SettingsStatusBar";

    /** The keys the bar follows: "Show notification bar", the slider under it and "Stock layout". */
    static final String[] KEYS = {"show_status_bar", Keys.STATUS_BAR_HIDE_TIMEOUT, Keys.USER_LAYOUT,
            Keys.STATUS_BAR_BACKGROUND, Keys.STATUS_BAR_ICONS, "transparent_navigation", ThemeAccent.KEY};

    private final Window mWindow;
    private final SharedPreferences mPrefs;
    private final StatusBarPeek mPeek;
    private final StatusBarStyle mStyle;
    private final com.android.launcher66.NavigationBarStyle navigation;
    /** The view whose top inset is the bar's room: the direct child of the window's decor that holds the content. */
    private View mContentRoot;
    private boolean mHidden;
    /** The bar has been applied once: from now on a change is the user's (HorizontalBarDimensions.onStatusBarToggled). */
    private boolean mApplied;
    /** The window's own cutout mode, from before the hidden bar changed it; -1 while it has not. */
    private int mOriginalCutoutMode = -1;
    /** The top of the insets the content was last given, px ({@link #contentTop}); -1 before the first. */
    private int mContentTop = -1;
    private Runnable mOnContentTopChanged;
    /** The back buttons of the open pages. Weak: a page's view goes with the page. */
    private final Set<SettingsBackButton> mBackButtons = Collections.newSetFromMap(new WeakHashMap<>());

    SettingsStatusBar(@NonNull Window window, @NonNull SharedPreferences prefs) {
        mWindow = window;
        mPrefs = prefs;
        mPeek = new StatusBarPeek(window, "settings");
        mStyle = new StatusBarStyle(window, window.getContext().getColor(R.color.dark_surface));
        navigation = new com.android.launcher66.NavigationBarStyle(window, false);
        mPeek.setStyle(mStyle);
        mPeek.setListener(peeking -> updateBackButtons());
    }

    /** Hides the bar as the user wants and follows the user's changes; once the window has its views. */
    void start() {
        View decor = mWindow.getDecorView();
        // The flags the window has (on a phone the edge-to-edge layout's): the bar's own flag is added to them
        mPeek.attach(decor, decor.getSystemUiVisibility() & ~View.SYSTEM_UI_FLAG_FULLSCREEN);
        mContentRoot = contentRoot(decor);
        if (mContentRoot != null) {
            ViewCompat.setOnApplyWindowInsetsListener(mContentRoot, (v, insets) -> {
                WindowInsetsCompat passed = withoutStatusBar(insets, mHidden);
                noteContentTop(insets, passed);
                return ViewCompat.onApplyWindowInsets(v, passed);
            });
        }
        mPrefs.registerOnSharedPreferenceChangeListener(this);
        apply();
    }

    void setOnScreen(boolean shown) {
        mPeek.setOnScreen(shown);
    }

    void stop() {
        mPrefs.unregisterOnSharedPreferenceChangeListener(this);
        mPeek.release();
        if (mContentRoot != null) ViewCompat.setOnApplyWindowInsetsListener(mContentRoot, null);
        mContentRoot = null;
        mOnContentTopChanged = null;
        mBackButtons.clear();
        mStyle.release();
    }

    /** Run when the room at the top of the content changes ({@link #statusBarRoom}): the open pages pad again. */
    void setOnContentTopChanged(Runnable listener) {
        mOnContentTopChanged = listener;
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        for (String k : KEYS) {
            if (k.equals(key)) {
                apply();
                return;
            }
        }
    }

    private void apply() {
        CreatorPrefs prefs = CreatorPrefs.of(mPrefs);
        boolean hidden = !prefs.getBoolean("show_status_bar", true);
        mPeek.setHideAfterSeconds(prefs.getInt(Keys.STATUS_BAR_HIDE_TIMEOUT, Keys.STATUS_BAR_HIDE_TIMEOUT_DEFAULT));
        boolean changed = hidden != mHidden;
        mHidden = hidden;
        applyCutoutMode();
        // Settings match their own window. Only the home window supplies a whole-wallpaper colour.
        mStyle.apply(StatusBarStyle.background(prefs), prefs.getString(Keys.STATUS_BAR_ICONS, StatusBarStyle.AUTO));
        navigation.apply(prefs.getBoolean("transparent_navigation", false));
        mPeek.setHidden(hidden);
        if (changed) {
            Log.i(TAG, hidden ? "The status bar is hidden here too: the settings take the whole height"
                    : "The status bar is shown");
            if (mApplied) {
                // The widgets and the panes are fitted to the new room when the settings are left, as for the bars
                HorizontalBarDimensions.onStatusBarToggled(mWindow.getContext(), hidden, mPeek.barHeight());
            }
            ViewCompat.requestApplyInsets(mWindow.getDecorView());
        }
        mApplied = true;
        updateBackButtons();
    }

    /** Shows the back button of a page's title bar while this bar is hidden, from now on (SettingsBackButton). */
    void follow(SettingsBackButton button) {
        mBackButtons.add(button);
        button.show(mHidden, mPeek.peeking());
    }

    /** The bar was hidden or shown, for good or for a while, or the global colour changed. */
    private void updateBackButtons() {
        boolean peeking = mPeek.peeking();
        for (SettingsBackButton button : new ArrayList<>(mBackButtons)) {
            if (button != null) button.show(mHidden, peeking);
        }
    }

    /** Whether the user hides the bar ("Show notification bar" off, not "Stock layout"). */
    boolean hidden() {
        return mHidden;
    }

    /**
     * The room the pages keep at the top for the bar, px: the top of the insets the content was last given, which is
     * none while the user hides the bar. Before the first insets: none while hidden, else {@code statusBarHeight}.
     */
    int statusBarRoom(int statusBarHeight) {
        if (mContentTop >= 0) {
            return mContentTop;
        }
        return mHidden ? 0 : statusBarHeight;
    }

    StatusBarPeek peek() {
        return mPeek;
    }

    /** See StatusBarPeek.filterTouch: a swipe from the top edge or over the surface under the shown bar. */
    StatusBarPeek.Touch filterTouch(MotionEvent event) {
        return mPeek.filterTouch(event);
    }

    void onWindowFocusChanged(boolean hasFocus) {
        mPeek.onWindowFocusChanged(hasFocus);
    }

    /**
     * The insets without the status bar's, and without a camera cutout's at the top, while the user hides the bar: the
     * page keeps no room for either, as the home screen's (SystemBarRules.layoutTop). A cutout at a side keeps its room.
     */
    static WindowInsetsCompat withoutStatusBar(WindowInsetsCompat insets, boolean hidden) {
        if (!hidden || insets == null) {
            return insets;
        }
        WindowInsetsCompat.Builder builder = new WindowInsetsCompat.Builder(insets)
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.NONE);
        Insets cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout());
        if (cutout.top > 0) {
            builder.setInsets(WindowInsetsCompat.Type.displayCutout(),
                    Insets.of(cutout.left, 0, cutout.right, cutout.bottom));
        }
        return builder.build();
    }

    /**
     * The top of the insets given to the content, px: the room a page keeps above its title. With the bar shown it is
     * the bar's, or a taller camera cutout's; with the bar hidden it is none.
     */
    @SuppressWarnings("deprecation")
    static int contentTop(WindowInsetsCompat insets) {
        return insets == null ? 0 : insets.getSystemWindowInsets().top;
    }

    /**
     * The room a creator screen keeps on each side, px: the system bars and the display cutout its window lies under.
     * While the user hides the status bar, none at the top for the bar or for a camera cutout there: the screen takes
     * the whole height, as the home screen's page does. Only a bar the system draws at the top for the window itself
     * (a caption bar) keeps its room then.
     */
    static Insets creatorRoom(WindowInsetsCompat insets, boolean hidden) {
        int bars = WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout();
        if (!hidden) {
            return insets.getInsets(bars);
        }
        Insets sides = insets.getInsets(bars & ~WindowInsetsCompat.Type.statusBars());
        Insets top = insets.getInsets(WindowInsetsCompat.Type.systemBars() & ~WindowInsetsCompat.Type.statusBars());
        return Insets.of(sides.left, top.top, sides.right, sides.bottom);
    }

    /** The content got its insets: tells the open pages when the room at its top changed. */
    private void noteContentTop(WindowInsetsCompat given, WindowInsetsCompat passed) {
        int top = contentTop(passed);
        if (top == mContentTop) {
            return;
        }
        mContentTop = top;
        Log.d(TAG, "The settings' content keeps " + top + " px at the top (status bar "
                + given.getInsets(WindowInsetsCompat.Type.statusBars()).top + " px, cutout "
                + given.getInsets(WindowInsetsCompat.Type.displayCutout()).top + " px"
                + (mHidden ? ", hidden by the user)" : ")"));
        if (mOnContentTopChanged != null) {
            mOnContentTopChanged.run();
        }
    }

    /**
     * Lays the window out into the short edges while the user hides the bar, if its mode was the default one, as the
     * home screen's (SystemBarRules.cutoutMode); back to its own mode once the bar is shown again.
     */
    private void applyCutoutMode() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return;
        }
        WindowManager.LayoutParams attributes = mWindow.getAttributes();
        if (mOriginalCutoutMode < 0) {
            if (!mHidden) {
                return;
            }
            mOriginalCutoutMode = attributes.layoutInDisplayCutoutMode;
        }
        int mode = StatusBarPeek.cutoutMode(mOriginalCutoutMode, mHidden);
        if (attributes.layoutInDisplayCutoutMode != mode) {
            attributes.layoutInDisplayCutoutMode = mode;
            mWindow.setAttributes(attributes);
        }
    }

    /** The direct child of the decor the content lies in: the view that pads its top by the bar's inset. */
    private static View contentRoot(View decor) {
        View content = decor.findViewById(android.R.id.content);
        View view = content;
        while (view != null && view.getParent() instanceof View && view.getParent() != decor) {
            view = (View) view.getParent();
        }
        if (view == null && decor instanceof ViewGroup && ((ViewGroup) decor).getChildCount() > 0) {
            view = ((ViewGroup) decor).getChildAt(0);
        }
        return view;
    }
}
