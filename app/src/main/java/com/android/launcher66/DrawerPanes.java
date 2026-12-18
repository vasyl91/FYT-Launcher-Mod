package com.android.launcher66;

/** One restart per actual dismissal, even if a pinned drawer also reaches the end of its slide. Main thread only. */
final class DrawerPanes {
    private boolean removed;

    void remove(Runnable dismiss) {
        if (removed) return;
        removed = true;
        dismiss.run();
    }

    boolean takeRestart() {
        boolean needed = removed;
        removed = false;
        return needed;
    }
}
