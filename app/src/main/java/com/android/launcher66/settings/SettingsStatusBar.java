package com.android.launcher66.settings;

import android.content.SharedPreferences;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.android.launcher66.CreatorPrefs;
import com.android.launcher66.StatusBarPeek;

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
 *   <li>The content keeps no room for a bar the user hides ({@link #statusBarRoom}): on a FYT unit the window's content
 *       root does not pad its top by the bar's inset, and on a phone the pages pad by {@link #statusBarRoom} instead of
 *       the bar's height. So the page does not move when the bar is shown for a while; the bar lies over its top.</li>
 * </ul>
 * Main thread only. The preferences are in memory: reading them does no I/O.
 */
final class SettingsStatusBar implements SharedPreferences.OnSharedPreferenceChangeListener {

    private static final String TAG = "SettingsStatusBar";

    /** The keys the bar follows: "Show notification bar", the slider under it and "Stock layout". */
    static final String[] KEYS = {"show_status_bar", Keys.STATUS_BAR_HIDE_TIMEOUT, Keys.USER_LAYOUT};

    private final Window mWindow;
    private final SharedPreferences mPrefs;
    private final StatusBarPeek mPeek;
    /** The view whose top inset is the bar's room: the direct child of the window's decor that holds the content. */
    private View mContentRoot;
    private boolean mHidden;

    SettingsStatusBar(@NonNull Window window, @NonNull SharedPreferences prefs) {
        mWindow = window;
        mPrefs = prefs;
        mPeek = new StatusBarPeek(window, "settings");
    }

    /** Hides the bar as the user wants and follows the user's changes; once the window has its views. */
    void start() {
        View decor = mWindow.getDecorView();
        // The flags the window has (on a phone the edge-to-edge layout's): the bar's own flag is added to them
        mPeek.attach(decor, decor.getSystemUiVisibility() & ~View.SYSTEM_UI_FLAG_FULLSCREEN);
        mContentRoot = contentRoot(decor);
        if (mContentRoot != null) {
            ViewCompat.setOnApplyWindowInsetsListener(mContentRoot,
                    (v, insets) -> ViewCompat.onApplyWindowInsets(v, withoutStatusBar(insets, mHidden)));
        }
        mPrefs.registerOnSharedPreferenceChangeListener(this);
        apply();
    }

    void stop() {
        mPrefs.unregisterOnSharedPreferenceChangeListener(this);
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
        mPeek.setHidden(hidden);
        if (changed) {
            Log.i(TAG, hidden ? "The status bar is hidden here too: the settings take the whole height"
                    : "The status bar is shown");
            ViewCompat.requestApplyInsets(mWindow.getDecorView());
        }
    }

    /** Whether the user hides the bar ("Show notification bar" off, not "Stock layout"). */
    boolean hidden() {
        return mHidden;
    }

    /** The room the pages keep at the top for the bar, px: none while the user hides it. */
    int statusBarRoom(int statusBarHeight) {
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

    /** The insets without the status bar's, while the user hides it: the page keeps no room for it. */
    static WindowInsetsCompat withoutStatusBar(WindowInsetsCompat insets, boolean hidden) {
        if (!hidden || insets == null) {
            return insets;
        }
        return new WindowInsetsCompat.Builder(insets)
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.NONE)
                .build();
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
