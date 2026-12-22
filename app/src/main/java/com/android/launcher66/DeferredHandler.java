package com.android.launcher66;

import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.MessageQueue;
import android.os.SystemClock;
import android.util.Pair;
import android.view.Choreographer;

import java.util.Iterator;
import java.util.LinkedList;
import java.util.ListIterator;

public class DeferredHandler {
    private LinkedList<Pair<Runnable, Integer>> mQueue = new LinkedList<>();
    private MessageQueue mMessageQueue = Looper.myQueue();
    private Impl mHandler = new Impl(this, null);
    private Runnable mFramePending;

    // Only the loader's off-screen shortcuts can share a turn. In particular
    // a folder, widget, page barrier or callback from another load cannot be
    // pulled forward by a quick bind. Consume at most one neighbour.
    record ShortcutBatch(Object load, boolean plain, Runnable bind, BatchTiming timing) implements Runnable {
        ShortcutBatch(Object load, boolean plain, Runnable bind) {
            this(load, plain, bind, null);
        }

        @Override public void run() {
            if (timing != null) timing.dispatched = SystemClock.uptimeMillis();
            bind.run();
        }
    }

    // Measure only time at the head of the queue. A neighbour taken in the
    // same turn never got its own handler message and has no dispatch wait.
    static final class BatchTiming {
        private long scheduled = -1;
        private long dispatched;

        String summary(long previousEnd, long beforeBind) {
            long ready = scheduled < 0 ? dispatched : scheduled;
            return (previousEnd == 0 ? "" : " beforeSchedule=" + (ready - previousEnd))
                    + " dispatchWait=" + (dispatched - ready)
                    + " beforeBind=" + (beforeBind - dispatched);
        }
    }

    private Runnable takeNextShortcut(ShortcutBatch previous, long started) {
        synchronized (mQueue) {
            if (mFramePending != null || mQueue.isEmpty()
                    || !(mQueue.getFirst().first instanceof ShortcutBatch next)
                    || !next.plain || previous.load != next.load
                    || android.os.SystemClock.uptimeMillis() - started >= 3) return null;
            return mQueue.removeFirst().first;
        }
    }

    /**
     * Called on the main thread between the visible page and the remaining pages. Keep the queue
     * in order, including the final bind and idle notification. A normal handler message posted
     * from the frame callback runs after traversal. A sleeping display must not hold up a load.
     */
    void yieldToFrame() {
        yieldToFrame(null);
    }

    void yieldToFrame(Runnable onFrame) {
        synchronized (mQueue) {
            if (mFramePending != null) return;
            Runnable resume = new Runnable() {
                @Override public void run() {
                    synchronized (mQueue) {
                        if (mFramePending != this) return;
                        mFramePending = null;
                        mHandler.removeCallbacks(this);
                        scheduleNextLocked();
                    }
                }
            };
            mFramePending = resume;
            Choreographer.getInstance().postFrameCallback(time -> {
                synchronized (mQueue) {
                    if (mFramePending != resume) return;
                }
                if (onFrame != null) onFrame.run();
                resume.run();
            });
            mHandler.postDelayed(resume, 250);
        }
    }

    private class Impl extends Handler implements MessageQueue.IdleHandler {
        private Impl() {
        }

        /* synthetic */ Impl(DeferredHandler deferredHandler, Impl impl) {
            this();
        }

        @Override
        public void handleMessage(Message msg) {
            // The runnable must NOT run while the queue monitor is held.
            //
            // Every post() from the loader thread blocks on this lock, so holding it across
            // r.run() stalls the loader for as long as the main thread takes to execute the item.
            // Binding a single widget was measured at up to 792 ms here, and the workspace bind
            // queues dozens of these back to back.
            Runnable r;
            synchronized (DeferredHandler.this.mQueue) {
                if (mFramePending != null || DeferredHandler.this.mQueue.size() == 0) {
                    return;
                }
                Pair<Runnable, Integer> p = (Pair) DeferredHandler.this.mQueue.removeFirst();
                r = (Runnable) p.first;
            }

            if (r instanceof ShortcutBatch batch) {
                long start = android.os.SystemClock.uptimeMillis();
                batch.run();
                Runnable next = takeNextShortcut(batch, start);
                if (next != null) next.run();
            } else {
                r.run();
            }

            synchronized (DeferredHandler.this.mQueue) {
                DeferredHandler.this.scheduleNextLocked();
            }
        }

        @Override
        public boolean queueIdle() {
            handleMessage(null);
            return false;
        }
    }

    private class IdleRunnable implements Runnable {
        Runnable mRunnable;

        IdleRunnable(Runnable r) {
            this.mRunnable = r;
        }

        @Override
        public void run() {
            this.mRunnable.run();
        }
    }

    public void post(Runnable runnable) {
        post(runnable, 0);
    }

    public void post(Runnable runnable, int type) {
        synchronized (this.mQueue) {
            this.mQueue.add(new Pair<>(runnable, Integer.valueOf(type)));
            if (this.mQueue.size() == 1) {
                scheduleNextLocked();
            }
        }
    }

    public void postIdle(Runnable runnable) {
        postIdle(runnable, 0);
    }

    public void postIdle(Runnable runnable, int type) {
        post(new IdleRunnable(runnable), type);
    }

    public void cancelRunnable(Runnable runnable) {
        synchronized (this.mQueue) {
            do {
            } while (this.mQueue.remove(runnable));
        }
    }

    public void cancelAllRunnablesOfType(int type) {
        synchronized (this.mQueue) {
            ListIterator<Pair<Runnable, Integer>> iter = this.mQueue.listIterator();
            while (iter.hasNext()) {
                Pair<Runnable, Integer> p = iter.next();
                if (((Integer) p.second).intValue() == type) {
                    iter.remove();
                }
            }
        }
    }

    /** How many runnables wait in the queue. */
    public int size() {
        synchronized (this.mQueue) {
            return this.mQueue.size();
        }
    }

    public void cancel() {
        synchronized (this.mQueue) {
            this.mQueue.clear();
        }
    }

    public void flush() {
        LinkedList<Pair<Runnable, Integer>> queue = new LinkedList<>();
        synchronized (this.mQueue) {
            queue.addAll(this.mQueue);
            this.mQueue.clear();
        }
        Iterator<Pair<Runnable, Integer>> it = queue.iterator();
        while (it.hasNext()) {
            Pair<Runnable, Integer> p = it.next();
            ((Runnable) p.first).run();
        }
    }

    void scheduleNextLocked() {
        if (mFramePending == null && !this.mQueue.isEmpty()) {
            Pair<Runnable, Integer> p = this.mQueue.getFirst();
            Runnable peek = (Runnable) p.first;
            if (peek instanceof IdleRunnable) {
                this.mMessageQueue.addIdleHandler(this.mHandler);
            } else {
                if (peek instanceof ShortcutBatch batch && batch.timing != null && batch.timing.scheduled < 0) {
                    batch.timing.scheduled = SystemClock.uptimeMillis();
                }
                this.mHandler.sendEmptyMessage(1);
            }
        }
    }
}
