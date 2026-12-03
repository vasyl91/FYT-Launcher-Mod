package com.android.launcher66;

/**
 * The rest of the gesture whose long press opened the item menu ({@code ItemMenu}): it decides between dragging the item
 * and keeping the menu.
 *
 * <p>The rules (the owner, 2026-12-03, round 35):
 * <ul>
 *   <li>A long press on an item opens its menu and does not start a drag. The gate is armed with the item and the point
 *       where the finger went down.</li>
 *   <li>A move of the same finger farther than the touch slop from that point ({@link Step#DRAG}) closes the menu and
 *       starts today's drag of the item, at once and with that move.</li>
 *   <li>The finger lifted without such a move ({@link Step#KEEP}) leaves the menu open.</li>
 *   <li>A cancelled gesture ({@link Step#CANCEL}) closes the menu.</li>
 *   <li>A second long press of the same item in the same gesture (the long-press check calls it twice) opens nothing
 *       ({@link #armedFor}).</li>
 *   <li>The menu and a drag are never both there: each step disarms the gate, and so does closing the menu.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class MenuDragGate {

    enum Step {
        /** Not armed, or the finger is still within the slop. */
        NONE,
        /** Close the menu and drag the item. */
        DRAG,
        /** Keep the menu open. */
        KEEP,
        /** Close the menu. */
        CANCEL
    }

    private Object mItem;
    private float mDownX;
    private float mDownY;
    private float mSlopSquared;

    /** Arms the gate for an item whose long press opened the menu while the finger is still down. */
    void arm(Object item, float downX, float downY, int slop) {
        mItem = item;
        mDownX = downX;
        mDownY = downY;
        float s = Math.max(0, slop);
        mSlopSquared = s * s;
    }

    boolean armed() {
        return mItem != null;
    }

    /** Whether the gate waits on the gesture that long-pressed this item. */
    boolean armedFor(Object item) {
        return item != null && mItem == item;
    }

    /** The item the gate is armed with, or null. */
    Object item() {
        return mItem;
    }

    void disarm() {
        mItem = null;
    }

    Step move(float x, float y) {
        if (!armed()) {
            return Step.NONE;
        }
        float dx = x - mDownX;
        float dy = y - mDownY;
        if (dx * dx + dy * dy > mSlopSquared) {
            disarm();
            return Step.DRAG;
        }
        return Step.NONE;
    }

    Step up() {
        if (!armed()) {
            return Step.NONE;
        }
        disarm();
        return Step.KEEP;
    }

    Step cancel() {
        if (!armed()) {
            return Step.NONE;
        }
        disarm();
        return Step.CANCEL;
    }
}
