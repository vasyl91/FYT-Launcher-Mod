package com.android.launcher66;

/**
 * One widget picker query at a time, owned by the activity on the main thread. The first
 * query is already scheduled at startup. A change during a query needs one more pass.
 */
final class OnePending {
    private boolean waiting = true;
    private boolean running;
    private boolean retry;

    /** True if a new timer is needed. A running query schedules its own follow-up. */
    boolean request() {
        if (waiting) return false;
        waiting = true;
        return !running;
    }

    /** A user opening the picker can take the pending query ahead of its timer. */
    boolean start() {
        if (running || (!waiting && !retry)) return false;
        running = true;
        waiting = false;
        return true;
    }

    /** Retry a failure on demand. Only a change during the query warrants another timer. */
    boolean finish(boolean success) {
        running = false;
        retry = !success;
        return waiting;
    }
}
