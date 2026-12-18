package com.android.launcher66;

/** One decision for a touch starting in the hidden bar. Used by the strip and the FYT input monitor. */
final class HiddenStatusEdge {
    enum Route { PASS, REVEAL, PAGE }

    private final int slop;
    private final long timeout;
    private boolean armed, pages;
    private Route route = Route.PASS;
    float startX, startY;
    long startTime;

    HiddenStatusEdge(int slop, long timeout) {
        this.slop = slop;
        this.timeout = timeout;
    }

    Route current() {
        return route;
    }

    Route event(int action, float x, float y, long time, int count, int height, boolean canPage) {
        if (action == TopEdgeSwipe.ACTION_DOWN) {
            startX = x;
            startY = y;
            startTime = time;
            armed = y >= 0 && y < height && count == 1;
            pages = canPage;
            route = Route.PASS;
        } else if (action == TopEdgeSwipe.ACTION_UP || action == TopEdgeSwipe.ACTION_CANCEL) {
            Route last = route;
            float dy = y - startY;
            if (armed && action == TopEdgeSwipe.ACTION_UP && count == 1 && time - startTime < timeout
                    && dy > slop && dy > Math.abs(x - startX)) last = Route.REVEAL;
            armed = false;
            route = Route.PASS;
            return last;
        } else if (armed) {
            float dx = Math.abs(x - startX);
            float dy = y - startY;
            if (count != 1 || time - startTime >= timeout) {
                armed = false;
            } else if (action == TopEdgeSwipe.ACTION_MOVE && Math.max(dx, Math.abs(dy)) > slop) {
                armed = false;
                if (dy > dx) route = Route.REVEAL;
                else if (pages && dx > Math.abs(dy)) route = Route.PAGE;
            }
        }
        return route;
    }
}
