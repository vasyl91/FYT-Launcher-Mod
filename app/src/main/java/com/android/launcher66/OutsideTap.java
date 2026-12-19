package com.android.launcher66;

/**
 * A touch that goes down outside the item menu, beside a widget's resize frame or beside an open folder, while one of
 * them is shown. Its finger down closes the menu, puts the frame away and closes the folder (beside each), and then
 * (the owner, 2026-12-19, evening; the folder the same night):
 * <ul>
 *   <li><b>A single tap does nothing else.</b> Its window gives its views a cancel instead of its finger up, so no icon
 *       opens, no widget is clicked, no bar opens ({@link #endsTap}).</li>
 *   <li><b>Anything else goes on at once, as if nothing had been shown:</b> a move past the touch slop (the pages, the
 *       drawer's gesture, a swipe on a bar), a second finger, or a finger held as long as a long press. The long press
 *       does what it always does; on the item whose menu the touch closed it picks the item up (Launcher.onLongClick,
 *       in a folder Folder.onLongClick and DrawerFolder.longClick).</li>
 * </ul>
 * The views get every event as it comes, the finger down too, so that a gesture or a long press starts at once; only the
 * last finger up of a tap is changed. Before, the whole gesture that closed the menu did nothing (round 35), so a swipe
 * beside the menu was lost, and a tap beside a frame went on to the icon under it.
 *
 * <p>Whether the finger down closed something is the launcher's answer (Launcher.touchDownOutsideHome, on the home screen
 * DragLayer.handleTouchDown): the menu's own window and the window under it get the same touch in either order, and the
 * menu remembers a touch outside it (ItemMenu.closedByTouch). <b>An open folder is the frame of the touch</b>, the home
 * screen's and the app drawer's (DragLayer.folderTouchDown): a touch on it keeps it and closes only the menu, one beside
 * it closes the folder and the menu, and either goes on as above. The folder's overlay window over the panes hands
 * every touch to the DragLayer (FolderOverlayWindow). Before, the whole touch that closed an icon's menu in a folder
 * did nothing, and one beside the folder only closed it.
 *
 * <p>Plain Java, for one window; main thread only, as its touches are.
 */
final class OutsideTap {

    // MotionEvent's masked actions
    static final int ACTION_DOWN = 0;
    static final int ACTION_UP = 1;
    static final int ACTION_MOVE = 2;
    static final int ACTION_CANCEL = 3;
    static final int ACTION_POINTER_DOWN = 5;

    private final float slopSquare;
    private final long longPressMs;

    private boolean pending;
    private float downX;
    private float downY;
    private long downTime;

    /**
     * @param touchSlop how far a finger may move and still tap (ViewConfiguration.getScaledTouchSlop())
     * @param longPressMs from when a held finger is a long press (ViewConfiguration.getLongPressTimeout())
     */
    OutsideTap(int touchSlop, long longPressMs) {
        this.slopSquare = (float) touchSlop * touchSlop;
        this.longPressMs = longPressMs;
    }

    /**
     * The gesture's first finger down, in screen coordinates.
     *
     * @param closed whether it closed the item menu or put a resize frame away: only then can its tap be swallowed
     */
    void down(boolean closed, float rawX, float rawY, long downTime) {
        this.pending = closed;
        this.downX = rawX;
        this.downY = rawY;
        this.downTime = downTime;
    }

    /**
     * Whether this event, one after the finger down, reaches the views as a cancel: the finger up of a single tap that
     * closed something. Every event is told, so that a move past the slop, a second finger or a long press makes the
     * touch a gesture, which goes on untouched.
     *
     * @param actionMasked MotionEvent.getActionMasked()
     * @param pointerCount how many fingers are down in this event
     */
    boolean endsTap(int actionMasked, int pointerCount, float rawX, float rawY, long eventTime) {
        if (!pending) {
            return false;
        }
        switch (actionMasked) {
            case ACTION_UP:
                pending = false;
                return !moved(rawX, rawY) && eventTime - downTime < longPressMs;
            case ACTION_MOVE:
                if (pointerCount > 1 || moved(rawX, rawY) || eventTime - downTime >= longPressMs) {
                    pending = false;
                }
                return false;
            case ACTION_DOWN:
            case ACTION_POINTER_DOWN:
            case ACTION_CANCEL:
                pending = false;
                return false;
            default:
                return false;
        }
    }

    /** Whether the touch could still end as a swallowed tap. */
    boolean isPending() {
        return pending;
    }

    /** The window went away in the middle of a gesture: the next one starts afresh. */
    void reset() {
        pending = false;
    }

    private boolean moved(float rawX, float rawY) {
        float dx = rawX - downX;
        float dy = rawY - downY;
        return dx * dx + dy * dy > slopSquare;
    }
}
