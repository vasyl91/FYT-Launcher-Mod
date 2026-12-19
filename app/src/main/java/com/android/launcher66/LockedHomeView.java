package com.android.launcher66;

import android.content.Context;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;

/**
 * The only view of the wallpaper-only home shown before the user's first unlock (direct boot, see DirectBootPlan):
 * empty, so the theme's wallpaper shows through. It knows whether its window is shown and whether it has drawn a
 * frame since it was shown, so that the home hands off at the unlock only once the wallpaper is on the screen.
 *
 * <p>Why: on the A55 (log of 2026-12-18) the lock screen hid this window, and at the unlock it ended before it was
 * shown again. Until the next home's first frame, a second later, no window showed the wallpaper: the screen was
 * black. A window that has drawn stays on the screen until the next one draws.
 *
 * <p>The rules:
 * <ul>
 *   <li>Shown means its window is visible (onWindowVisibilityChanged); hidden again (the lock screen over it),
 *       it has not drawn since it was shown until it draws again.</li>
 *   <li>A frame counts once it is committed (ViewTreeObserver.registerFrameCommitCallback, Android 10 and later,
 *       with a hardware renderer); otherwise once the draw that follows the pre-draw has run (a post).</li>
 *   <li>The listener hears of the window being shown (posted, so not inside the traversal that shows it) and of
 *       every frame drawn while shown; it runs on the main thread. The home starts its wait for a frame when it
 *       hears the window is shown (DirectBootPlan.HAND_OFF_MAX_WAIT_MS).</li>
 * </ul>
 * It reads no storage: it is made while the user's storage is locked.
 */
final class LockedHomeView extends FrameLayout {

    private static final String TAG = "Launcher";

    private boolean mShown;
    private boolean mDrewSinceShown;
    private boolean mFramePending;
    /** Counts the changes between shown and hidden: a frame asked for before one is not counted after it. */
    private int mShownGeneration;
    private long mShownAt = -1L;
    private Runnable mOnFrameShown;

    private final ViewTreeObserver.OnPreDrawListener mPreDraw = () -> {
        onPreDraw();
        return true;
    };

    LockedHomeView(Context context) {
        super(context);
    }

    /** Whether the window is shown and has drawn a frame since it was. */
    boolean drewSinceShown() {
        return mShown && mDrewSinceShown;
    }

    /** Whether the window is shown. */
    boolean isWindowShown() {
        return mShown;
    }

    /** When the window was last shown (SystemClock.uptimeMillis()), or -1 when it never was. */
    long shownAt() {
        return mShownAt;
    }

    /** Runs when the window is shown and after every frame drawn while it is; null for none. */
    void setOnFrameShown(Runnable listener) {
        mOnFrameShown = listener;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(mPreDraw);
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(mPreDraw);
        onShownChanged(false);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        onShownChanged(visibility == View.VISIBLE);
    }

    private void onShownChanged(boolean shown) {
        if (shown == mShown) {
            return;
        }
        mShown = shown;
        mDrewSinceShown = false;
        mFramePending = false;
        mShownGeneration++;
        if (shown) {
            mShownAt = SystemClock.uptimeMillis();
            Log.i(TAG, "Launcher: the wallpaper-only home is shown");
            final int generation = mShownGeneration;
            post(() -> onShown(generation));
        } else {
            Log.i(TAG, "Launcher: the wallpaper-only home is hidden");
        }
    }

    private void onPreDraw() {
        if (!mShown || mFramePending) {
            return;
        }
        mFramePending = true;
        final int generation = mShownGeneration;
        // Posted from the commit callback too: the frame has been drawn by then, and the listener runs on the main
        // thread whichever thread a release calls it on
        final Runnable committed = () -> post(() -> onFrameCommitted(generation));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isHardwareAccelerated()) {
            getViewTreeObserver().registerFrameCommitCallback(committed);
        } else {
            // Software drawing: the draw runs right after the pre-draw, before this post
            post(() -> onFrameCommitted(generation));
        }
    }

    private void onShown(int generation) {
        Runnable listener = mOnFrameShown;
        if (generation == mShownGeneration && mShown && listener != null) {
            listener.run();
        }
    }

    /** The current count of changes between shown and hidden; a test passes it to onFrameCommitted(). */
    int shownGeneration() {
        return mShownGeneration;
    }

    /**
     * A frame asked for in the given shown generation was drawn: the renderer's callback (through a post). A test
     * calls it to stand for one, since Robolectric's renderer commits no frame.
     */
    void onFrameCommitted(int generation) {
        if (generation != mShownGeneration) {
            // Asked for before the window was hidden or shown again
            return;
        }
        mFramePending = false;
        if (!mShown) {
            return;
        }
        if (!mDrewSinceShown) {
            mDrewSinceShown = true;
            Log.i(TAG, "Launcher: the wallpaper-only home drew " + (SystemClock.uptimeMillis() - mShownAt)
                    + " ms after it was shown");
        }
        Runnable listener = mOnFrameShown;
        if (listener != null) {
            listener.run();
        }
    }
}
