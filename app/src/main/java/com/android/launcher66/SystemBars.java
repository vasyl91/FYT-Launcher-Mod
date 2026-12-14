package com.android.launcher66;

import android.graphics.Color;
import android.os.Build;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

import com.android.launcher66.settings.Keys;

/**
 * The launcher window's system bars, as "System bars" in the settings asks: whether the status bar is shown, and
 * whether each bar is transparent. {@link SystemBarRules} has the rules and their reasons. Main thread only: it
 * changes the window and its views.
 *
 * <p>The rule: what the defaults (the bar shown, neither bar transparent) leave in the window is what the theme and the
 * versions before left there, so a unit nobody changed these settings on sees no difference. A change this class made
 * is undone only by this class, when the setting goes back.
 */
final class SystemBars {

    private static final String TAG = "SystemBars";

    /**
     * The flags the launcher's root view always had: the page is laid out under both bars, and the window's insets
     * say how much each takes.
     */
    static final int LAYOUT_FLAGS = View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;

    private final Window mWindow;
    private final Runnable mRehide = this::rehide;
    private final Runnable mCheckTransient = this::checkTransient;

    /** The launcher's root view: up to Android 10 the flags that hide the status bar are on it. */
    private View mView;
    /** Lays the page out: told whether the status bar keeps room at the top. */
    private DragLayer mDragLayer;

    private boolean mStatusBarHidden;
    /** How long a status bar a swipe showed stays (SystemBarRules.hideDelayMs). */
    private long mHideAfterMs = SystemBarRules.hideDelayMs(Keys.STATUS_BAR_HIDE_TIMEOUT_DEFAULT);
    /** From Android 11: the launcher hid the status bar through the insets controller, and shows it again. */
    private boolean mHiddenByLauncher;
    private boolean mTransparentStatusBar;
    /** From Android 11: the transient bar a swipe brought was turned into the window's own bar (SystemBarRules). */
    private boolean mShownBySwipe;
    /** From Android 11: whether the window has the control of the status bar; null before the first report. */
    private Boolean mStatusBarControl;
    private boolean mControlWatched;

    private boolean mCutoutChanged;
    private int mOriginalCutoutMode;

    private Integer mOriginalNavigationColor;
    private boolean mNavigationChanged;
    private boolean mOriginalTranslucentNavigation;
    private boolean mOriginalContrastEnforced;

    SystemBars(Window window) {
        mWindow = window;
    }

    /**
     * Applies "System bars": its three switches and the seconds a status bar a swipe showed stays. Called when the
     * launcher is made, before it has its views, and when the settings are left; {@link #attach} brings the status bar's
     * state to the views.
     */
    void apply(boolean showStatusBar, boolean transparentStatusBar, boolean transparentNavigationBar,
               int hideAfterSeconds) {
        mHideAfterMs = SystemBarRules.hideDelayMs(hideAfterSeconds);
        // The versions before hid the bar with this flag; on Android 12 and later a swipe over the bar it hides pulls
        // the notifications down at once (SystemBarRules). Clearing it is what they did with the bar shown.
        mWindow.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        applyStatusBarColour(transparentStatusBar);
        mTransparentStatusBar = transparentStatusBar;
        applyNavigationBarColour(transparentNavigationBar);
        mStatusBarHidden = !showStatusBar;
        applyCutoutMode();
        showOrHideStatusBar();
    }

    /** The views of a (re)built launcher: the root view and the layer that lays the page out. */
    void attach(View rootView, DragLayer dragLayer) {
        if (mView != null && mView != rootView) {
            mView.removeCallbacks(mRehide);
            mView.removeCallbacks(mCheckTransient);
            mView.setOnSystemUiVisibilityChangeListener(null);
        }
        mView = rootView;
        mDragLayer = dragLayer;
        if (!SystemBarRules.transientBars(Build.VERSION.SDK_INT)) {
            rootView.setOnSystemUiVisibilityChangeListener(this::onLegacyVisibilityChanged);
        } else {
            watchStatusBarControl();
        }
        rootView.setSystemUiVisibility(legacyFlags());
        showOrHideStatusBar();
    }

    /**
     * The launcher's window got or lost the focus. A status bar the swipe showed (up to Android 10, or taken over from
     * the system from Android 11) is hidden again a while after the window has the focus back (the notifications were
     * closed over it).
     */
    void onWindowFocusChanged(boolean hasFocus) {
        if (hasFocus && mStatusBarHidden && mView != null && barShownBySwipe()) {
            scheduleRehide();
        }
    }

    /** Whether the status bar a swipe showed is there: up to Android 10 the real bar, from 11 the one taken over. */
    private boolean barShownBySwipe() {
        return SystemBarRules.transientBars(Build.VERSION.SDK_INT) ? mShownBySwipe : legacyBarShown();
    }

    /**
     * From Android 11 the window hears when it loses the control of the status bar: a transient bar has it then, unless
     * a dialog, the notifications or another app took it with the focus (SystemBarRules.ownBarForSwipe).
     */
    private void watchStatusBarControl() {
        if (mControlWatched) {
            return;
        }
        WindowInsetsController controller = mWindow.getDecorView().getWindowInsetsController();
        if (controller == null) {
            return;
        }
        mControlWatched = true;
        controller.addOnControllableInsetsChangedListener((c, types) ->
                onStatusBarControl((types & WindowInsets.Type.statusBars()) != 0));
    }

    /** From Android 11: the window got or lost the control of the status bar. Package-private for the tests. */
    void onStatusBarControl(boolean controlled) {
        boolean lost = Boolean.TRUE.equals(mStatusBarControl) && !controlled;
        mStatusBarControl = controlled;
        if (lost && mView != null && mStatusBarHidden && mTransparentStatusBar && !mShownBySwipe) {
            mView.removeCallbacks(mCheckTransient);
            mView.postDelayed(mCheckTransient, SystemBarRules.TRANSIENT_CHECK_MS);
        }
    }

    /**
     * From Android 11, with "Transparent status bar": a transient bar is drawn by the system with its own shade. Asking
     * for the bar shown ends it, and the bar is the window's own, transparent, until rehide().
     */
    private void checkTransient() {
        if (mView == null || !SystemBarRules.ownBarForSwipe(mStatusBarHidden, mTransparentStatusBar, mShownBySwipe,
                Boolean.FALSE.equals(mStatusBarControl), mView.hasWindowFocus())) {
            return;
        }
        WindowInsetsController controller = mWindow.getDecorView().getWindowInsetsController();
        if (controller == null) {
            return;
        }
        mShownBySwipe = true;
        controller.show(WindowInsets.Type.statusBars());
        Log.i(TAG, "The status bar came with a swipe: shown as the window's own, transparent, for "
                + mHideAfterMs + " ms");
        scheduleRehide();
    }

    /**
     * Whether the user wants the status bar hidden: a swipe down from the top edge is the system's then (TopEdgeSwipe).
     */
    boolean statusBarHidden() {
        return mStatusBarHidden;
    }

    /** Package-private for the tests: the status bar a swipe brought is the window's own now. */
    boolean statusBarShownBySwipe() {
        return mShownBySwipe;
    }

    private void applyStatusBarColour(boolean transparent) {
        if (transparent) {
            mWindow.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            mWindow.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
            mWindow.setStatusBarColor(Color.TRANSPARENT);
        } else {
            // The theme's own flag (windowTranslucentStatus): a no-op unless the switch was on before.
            mWindow.addFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
        }
    }

    /**
     * The navigation bar's colour is ignored while the theme's translucent flag is on, and from Android 10 the system
     * lays a scrim over a transparent bar of buttons unless the window says it needs no contrast: the switch did
     * nothing with either of them. Both go while it is on and come back when it is off.
     */
    private void applyNavigationBarColour(boolean transparent) {
        if (mOriginalNavigationColor == null) {
            mOriginalNavigationColor = mWindow.getNavigationBarColor();
        }
        if (transparent) {
            if (!mNavigationChanged) {
                mNavigationChanged = true;
                mOriginalTranslucentNavigation = (mWindow.getAttributes().flags
                        & WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION) != 0;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    mOriginalContrastEnforced = mWindow.isNavigationBarContrastEnforced();
                }
            }
            mWindow.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            mWindow.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
            mWindow.setNavigationBarColor(Color.TRANSPARENT);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                mWindow.setNavigationBarContrastEnforced(false);
            }
        } else {
            mWindow.setNavigationBarColor(mOriginalNavigationColor);
            if (mNavigationChanged) {
                mNavigationChanged = false;
                if (mOriginalTranslucentNavigation) {
                    mWindow.addFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    mWindow.setNavigationBarContrastEnforced(mOriginalContrastEnforced);
                }
            }
        }
    }

    private void applyCutoutMode() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return;
        }
        WindowManager.LayoutParams attributes = mWindow.getAttributes();
        if (!mCutoutChanged) {
            if (!mStatusBarHidden) {
                return;
            }
            mOriginalCutoutMode = attributes.layoutInDisplayCutoutMode;
        }
        int mode = SystemBarRules.cutoutMode(mOriginalCutoutMode, mStatusBarHidden);
        mCutoutChanged = mStatusBarHidden;
        if (attributes.layoutInDisplayCutoutMode != mode) {
            attributes.layoutInDisplayCutoutMode = mode;
            mWindow.setAttributes(attributes);
        }
    }

    private void showOrHideStatusBar() {
        if (mDragLayer != null) {
            mDragLayer.setStatusBarHidden(mStatusBarHidden);
        }
        if (mView == null) {
            return; // attach() does it once the launcher has its views
        }
        if (SystemBarRules.transientBars(Build.VERSION.SDK_INT)) {
            WindowInsetsController controller = mWindow.getDecorView().getWindowInsetsController();
            if (controller == null) {
                return;
            }
            // The state the user wants, whatever a swipe brought before
            mShownBySwipe = false;
            mView.removeCallbacks(mRehide);
            mView.removeCallbacks(mCheckTransient);
            if (mStatusBarHidden) {
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.statusBars());
                mHiddenByLauncher = true;
            } else if (mHiddenByLauncher) {
                mHiddenByLauncher = false;
                controller.show(WindowInsets.Type.statusBars());
                // What the window had before: the behaviour of a window that hides no bar with the legacy flags.
                controller.setSystemBarsBehavior(defaultBehaviour());
            }
        } else {
            mView.removeCallbacks(mRehide);
            mView.setSystemUiVisibility(legacyFlags());
        }
    }

    @SuppressWarnings("deprecation")
    private static int defaultBehaviour() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? WindowInsetsController.BEHAVIOR_DEFAULT
                : WindowInsetsController.BEHAVIOR_SHOW_BARS_BY_SWIPE;
    }

    /** The root view's flags: up to Android 10 the hidden status bar is one of them. */
    private int legacyFlags() {
        boolean hideHere = mStatusBarHidden && !SystemBarRules.transientBars(Build.VERSION.SDK_INT);
        return LAYOUT_FLAGS | (hideHere ? View.SYSTEM_UI_FLAG_FULLSCREEN : 0);
    }

    /** Up to Android 10: the system took the view's fullscreen flag away, as it does when a swipe shows the bar. */
    private boolean legacyBarShown() {
        return (mView.getSystemUiVisibility() & View.SYSTEM_UI_FLAG_FULLSCREEN) == 0;
    }

    private void onLegacyVisibilityChanged(int visibility) {
        if (mStatusBarHidden && (visibility & View.SYSTEM_UI_FLAG_FULLSCREEN) == 0) {
            scheduleRehide();
        }
    }

    private void scheduleRehide() {
        mView.removeCallbacks(mRehide);
        mView.postDelayed(mRehide, mHideAfterMs);
    }

    private void rehide() {
        if (mView == null || !SystemBarRules.rehide(mStatusBarHidden, barShownBySwipe(), mView.hasWindowFocus())) {
            return;
        }
        if (SystemBarRules.transientBars(Build.VERSION.SDK_INT)) {
            WindowInsetsController controller = mWindow.getDecorView().getWindowInsetsController();
            if (controller != null) {
                mShownBySwipe = false;
                controller.hide(WindowInsets.Type.statusBars());
            }
        } else {
            mView.setSystemUiVisibility(legacyFlags());
        }
    }
}
