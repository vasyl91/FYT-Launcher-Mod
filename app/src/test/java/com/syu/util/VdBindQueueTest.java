package com.syu.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayDeque;
import org.junit.jupiter.api.Test;

class VdBindQueueTest {
    private final ArrayDeque<Runnable> worker = new ArrayDeque<>();
    private int checks;

    @Test void noRequestDoesNotStartABind() {
        VdBindQueue queue = new VdBindQueue(() -> checks++);
        queue.start(worker::add);
        assertEquals(0, worker.size());
        assertThrows(IllegalStateException.class, () -> queue.start(worker::add));
    }

    @Test void hostLostBeforeWorkerReadyIsRecheckedOnce() {
        VdBindQueue queue = new VdBindQueue(() -> checks++);
        queue.request();
        queue.request();
        queue.start(worker::add);
        queue.request();
        assertEquals(1, worker.size());
        worker.remove().run();
        assertEquals(1, checks);
    }

    @Test void resultDuringCheckQueuesOneFollowUp() {
        class Check implements Runnable {
            final VdBindQueue queue = new VdBindQueue(this);
            @Override public void run() {
                if (++checks == 1) {
                    queue.request();
                    queue.request();
                }
            }
        }
        VdBindQueue queue = new Check().queue;
        queue.start(worker::add);
        queue.request();
        worker.remove().run();
        assertEquals(1, worker.size());
        worker.remove().run();
        assertEquals(2, checks);
        assertEquals(0, worker.size());
    }
}
