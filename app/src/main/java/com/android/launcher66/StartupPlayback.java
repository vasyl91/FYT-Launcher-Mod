package com.android.launcher66;

import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** One session read for the page and its bar window. All state belongs to the UI thread. */
final class StartupPlayback {
    private int generation;
    private boolean pending;
    private Boolean answer;

    boolean hasAnswer() {
        return answer != null;
    }

    void invalidate() {
        generation++;
        pending = false;
        answer = null;
    }

    void request(Executor worker, Executor main, BooleanSupplier read, Consumer<Boolean> display) {
        if (answer != null) {
            display.accept(answer);
            return;
        }
        if (pending) return;
        pending = true;
        int token = generation;
        worker.execute(() -> {
            boolean playing = read.getAsBoolean();
            main.execute(() -> {
                if (token != generation) return;
                pending = false;
                answer = playing;
                display.accept(playing);
            });
        });
    }
}
