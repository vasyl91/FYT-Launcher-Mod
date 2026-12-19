package com.android.launcher66;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * At most one run of a task waits in a queue: a request while one waits is covered by it, because that run reads the
 * state when it starts, not when it was asked for. A request after the run has started gets a run of its own, so the
 * last change is never missed. Any thread.
 *
 * <p>For the widget list after the system's "providers changed": at a boot it comes again and again while apps
 * become available, and each list costs seconds on a busy phone (LauncherAppWidgetHost.onProvidersChanged).
 */
final class OnePending {

    private final AtomicBoolean mQueued = new AtomicBoolean();

    /** True when the caller is to queue a run; false when one is waiting already and covers this request. */
    boolean request() {
        return mQueued.compareAndSet(false, true);
    }

    /** The queued run starts: what changes from now on needs a run of its own. First thing in the run. */
    void starting() {
        mQueued.set(false);
    }
}
