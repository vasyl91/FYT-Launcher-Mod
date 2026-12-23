package com.android.launcher66;

/**
 * When the home screen is moved to its page after Home was pressed in the settings ({@link SettingsHomeReturn}).
 *
 * <p>A change in the settings builds the pages anew once the home screen is back, and a build ends on the start page. The
 * rules:
 * <ul>
 *   <li>Every build of the pages is moved once, before it is drawn for the first time: the pages the home screen comes
 *       back with, and those that replace them.</li>
 *   <li>Between two builds the pages are the user's. A touch ends the matter, whatever is still built.</li>
 *   <li>It is over {@link #SETTLE_MS} after the last build when nothing is being loaded, and {@link #LONGEST_MS} after
 *       the press in any case.</li>
 * </ul>
 * Pure Java, so that it has a test. Main thread.
 */
final class HomeReturnRule {

    enum Step { WAIT, MOVE, OVER }

    static final long LONGEST_MS = 15_000L;
    static final long SETTLE_MS = 1_500L;

    private final long mPressed;
    private Object mMoved;
    private long mQuietSince;

    HomeReturnRule(long pressed) {
        mPressed = pressed;
        mQuietSince = -1L;
    }

    /**
     * @param page    the page to be shown, as an object of this build; null while there is none
     * @param loading whether the pages are being loaded or built
     * @param touched whether a finger is on them
     * @param now     the clock of the press, ms
     */
    Step next(Object page, boolean loading, boolean touched, long now) {
        if (now - mPressed > LONGEST_MS || touched && mMoved != null) return Step.OVER;
        if (page != null && page != mMoved) {
            mMoved = page;
            mQuietSince = now;
            return Step.MOVE;
        }
        if (loading || mQuietSince < 0L) mQuietSince = now;
        return now - mQuietSince > SETTLE_MS ? Step.OVER : Step.WAIT;
    }
}
