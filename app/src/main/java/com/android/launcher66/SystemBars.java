package com.android.launcher66;

import android.graphics.Color;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

/**
 * The launcher window's system bars, as "System bars" in the settings asks: whether the status bar is shown, how long a
 * status bar a swipe showed stays, and whether each bar is transparent. {@link SystemBarRules} has the rules and their
 * reasons; {@link StatusBarPeek} hides and shows the status bar. Main thread only: it changes the window and its views.
 *
 * <p>The rule: what the defaults (the bar shown, neither bar transparent) leave in the window is what the theme and the
 * versions before left there, so a unit nobody changed these settings on sees no difference. A change this class made
 * is undone only by this class, when the setting goes back.
 */
final class SystemBars {

    /**
     * The flags the launcher's root view always had: the page is laid out under both bars, and the window's insets
     * say how much each takes.
     */
    static final int LAYOUT_FLAGS = View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;

    private final Window mWindow;
    /** Hides and shows the status bar the user hides, and shows it for a while. */
    private final StatusBarPeek mPeek;

    /** Lays the page out: told whether the status bar keeps room at the top. */
    private DragLayer mDragLayer;

    private boolean mStatusBarHidden;

    private boolean mCutoutChanged;
    private int mOriginalCutoutMode;

    private Integer mOriginalNavigationColor;
    private boolean mNavigationChanged;
    private boolean mOriginalTranslucentNavigation;
    private boolean mOriginalContrastEnforced;

    SystemBars(Window window) {
        mWindow = window;
        mPeek = new StatusBarPeek(window, "home");
    }

    /**
     * Applies "System bars": its three switches and the seconds a status bar a swipe showed stays. Called when the
     * launcher is made, before it has its views, and when the settings are left; {@link #attach} brings the status bar's
     * state to the views.
     */
    void apply(boolean showStatusBar, boolean transparentStatusBar, boolean transparentNavigationBar,
               int hideAfterSeconds) {
        // The versions before hid the bar with this flag; on Android 12 and later a swipe over the bar it hides pulls
        // the notifications down at once (SystemBarRules). Clearing it is what they did with the bar shown.
        mWindow.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        applyStatusBarColour(transparentStatusBar);
        applyNavigationBarColour(transparentNavigationBar);
        mStatusBarHidden = !showStatusBar;
        applyCutoutMode();
        mPeek.setHideAfterSeconds(hideAfterSeconds);
        if (mDragLayer != null) {
            mDragLayer.setStatusBarHidden(mStatusBarHidden);
        }
        mPeek.setHidden(mStatusBarHidden);
    }

    /** The views of a (re)built launcher: the root view and the layer that lays the page out. */
    void attach(View rootView, DragLayer dragLayer) {
        mDragLayer = dragLayer;
        if (dragLayer != null) {
            dragLayer.setStatusBarHidden(mStatusBarHidden);
        }
        mPeek.attach(rootView, LAYOUT_FLAGS);
    }

    /**
     * The launcher's window got or lost the focus. A status bar shown for a while is hidden again a while after the
     * window has the focus back (the notifications were closed over it).
     */
    void onWindowFocusChanged(boolean hasFocus) {
        mPeek.onWindowFocusChanged(hasFocus);
    }

    /** From Android 11: the window got or lost the control of the status bar. Package-private for the tests. */
    void onStatusBarControl(boolean controlled) {
        mPeek.onStatusBarControl(controlled);
    }

    /**
     * Whether the user wants the status bar hidden: a swipe down from the top edge is the system's then (TopEdgeSwipe).
     */
    boolean statusBarHidden() {
        return mStatusBarHidden;
    }

    /** The status bar the user hides, shown for a while: by a swipe, or by the home screen's swipe down. */
    StatusBarPeek peek() {
        return mPeek;
    }

    /** Package-private for the tests: the status bar a swipe brought is the window's own now. */
    boolean statusBarShownBySwipe() {
        return mPeek.peeking();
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
}
