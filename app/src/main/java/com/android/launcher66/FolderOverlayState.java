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

    /** The folder is open and its window is wanted. @return whether to register the lifecycle callbacks now */
    boolean show() {
        mWanted = true;
        mHidePending = false;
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
}
