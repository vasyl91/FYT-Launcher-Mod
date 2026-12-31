package com.syu.util;

import java.util.concurrent.Executor;

/** At most one queued recheck. The executor serializes it with any bind in progress. */
final class VdBindQueue {
    private final Runnable check;
    private Executor worker;
    private boolean pending;

    VdBindQueue(Runnable check) {
        this.check = check;
    }

    synchronized void start(Executor executor) {
        if (worker != null) throw new IllegalStateException("Already started");
        worker = executor;
        if (pending) worker.execute(this::run);
    }

    synchronized void request() {
        if (pending) return;
        pending = true;
        if (worker != null) worker.execute(this::run);
    }

    private void run() {
        // A permission result or host death during IPC needs another check.
        synchronized (this) {
            pending = false;
        }
        check.run();
    }
}
