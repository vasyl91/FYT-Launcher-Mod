package com.android.launcher66;

/**
 * When the page indicator's window shows anything, and when it is put above the launcher's other windows again. Pure Java,
 * so that it has a test.
 */
final class PageIndicatorWindowRule {

    private PageIndicatorWindowRule() {
    }

    /**
     * The indicator belongs to the home screen at its full size: not to the overview or the small pages of a drag, nor to
     * the pages on their way to or from there. It stays while the drawer's picture slides over the home screen, which
     * passes above it. It is gone once the drawer is in, and during a slide without that picture (DrawerOverlay could not
     * be added): the drawer itself is drawn in the launcher's own window, under this one.
     *
     * @param homeInFront the launcher shows its home screen
     * @param underPicture the drawer's picture slides over the home screen
     * @param atRest      the pages are at full size and not changing (PageBox.atRest)
     * @param keyboard    the keyboard is shown: from Android 12 the system keeps touches from it that pass through another
     *                    window ({@link HiddenWindows})
     */
    static boolean shown(boolean homeInFront, boolean underPicture, boolean atRest, boolean pagesShown, boolean keyboard) {
        return (homeInFront || underPicture) && atRest && pagesShown && !keyboard;
    }

    /**
     * Whether a window of the launcher lies over the indicator and has to go under it. In one layer the window added later
     * lies higher (WindowLayers), so each bar that comes after the indicator covers it.
     *
     * @param addedLater the window was added after the indicator's
     * @param sameLayer  both are in the same layer of the same parent
     * @param exempt     what may lie above: the drawer's picture, the keyboard's anchor
     * @param seen       the window shows something
     * @param place      {left, top, right, bottom} of the window on the screen
     * @param own        the same of the part of the indicator's window its elements can be in
     */
    static boolean covers(boolean addedLater, boolean sameLayer, boolean exempt, boolean seen, int[] place, int[] own) {
        return addedLater && sameLayer && !exempt && seen
                && place[0] < own[2] && own[0] < place[2] && place[1] < own[3] && own[1] < place[3];
    }
}
