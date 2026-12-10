package com.android.launcher66;

/**
 * What the folder's overlay window ({@link FolderOverlayWindow}) does over the launcher's life. Pure Java, so that it
 * has a test.
 *
 * <p>The rules (round 36):
 * <ul>
 *   <li>The lifecycle callbacks are registered once, however often the window is shown, and unregistered once when
 *       it goes for good: a second registration of the same callbacks was never removed and held the launcher.</li>
 *   <li>A window that was to go when the finger is lifted (a hide while a gesture is on it) goes for good when the
 *       launcher stops: the stop ends the gesture without the window hearing of it, and the launcher's start must not
 *       bring the window of a closed folder back over the screen.</li>
 *   <li>Otherwise a stop only takes the window off the screen for a while, and the start brings it back while the
 *       folder is open.</li>
 *   <li>The launcher's end takes the window for good, gesture or not.</li>
 *   <li>An app started while the folder is open (round 37, the owner: the folder hung over the app that opened) takes
 *       the window off the screen at once ({@link #yieldToApp}), not at the launcher's stop, which comes only after
 *       the app's opening animation. It comes back as after any stop, at the launcher's start; or, should the launcher
 *       not stop (an app that shows nothing), at its resume ({@link #attachOnResume}), or when the launcher was not
 *       even paused a while after the start ({@link #attachAfterYield}).</li>
 * </ul>
 */
final class FolderOverlayState {

    /** What a stop of the launcher does to the window. */
    enum OnStop {
        /** Off the screen for a while: it comes back at the start. */
        DETACH,
        /** Gone for good (a hide was pending). */
        HIDE
    }

    private boolean mWanted;
    private boolean mHidePending;
    private boolean mRegistered;
    /** The window gave way to an app being started, and has not come back. */
    private boolean mYielded;
    /** The launcher was paused since the window gave way. */
    private boolean mPausedSinceYield;

    /** The folder is open and its window is wanted. @return whether to register the lifecycle callbacks now */
    boolean show() {
        mWanted = true;
        mHidePending = false;
        mYielded = false;
        if (mRegistered) {
            return false;
        }
        mRegistered = true;
        return true;
    }

    /** A hide while a finger is down on the window: it goes when the gesture ends. */
    void hideLater() {
        mHidePending = true;
    }

    boolean hidePending() {
        return mHidePending;
    }

    boolean wanted() {
        return mWanted;
    }

    /** The window goes for good. @return whether to unregister the lifecycle callbacks now */
    boolean hideNow() {
        mHidePending = false;
        mWanted = false;
        mYielded = false;
        boolean registered = mRegistered;
        mRegistered = false;
        return registered;
    }

    OnStop onStopped() {
        return mHidePending ? OnStop.HIDE : OnStop.DETACH;
    }

    /** Whether the launcher's start brings the window back. */
    boolean attachOnStart() {
        return mWanted && !mHidePending;
    }

    /** The launcher started: a window that gave way to an app comes back now, if at all. */
    void started() {
        mYielded = false;
    }

    /**
     * An app was started while the folder is open: the window goes off the screen at once. @return whether there was
     * a window to take away (the folder is open and its window wanted)
     */
    boolean yieldToApp() {
        if (!mWanted || mHidePending) {
            return false;
        }
        mYielded = true;
        mPausedSinceYield = false;
        return true;
    }

    void paused() {
        if (mYielded) {
            mPausedSinceYield = true;
        }
    }

    /** The launcher is resumed without a stop since the window gave way: whether it comes back now. */
    boolean attachOnResume() {
        boolean back = mYielded && attachOnStart();
        mYielded = false;
        return back;
    }

    /**
     * A while after the window gave way: whether it comes back because the launcher was not even paused (the start
     * brought nothing to the front).
     */
    boolean attachAfterYield() {
        if (!mYielded || mPausedSinceYield) {
            return false;
        }
        mYielded = false;
        return attachOnStart();
    }
}
