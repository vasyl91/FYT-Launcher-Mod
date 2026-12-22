package com.android.launcher66;

/**
 * When the home screen shows a notice by itself (the owner, 2026-12-22): the one about an update of the launcher
 * ({@code settings.UpdateNotice}) and Android's question for the default home app ({@code settings.HomeAppPrompt}).
 *
 * <p>The rules:
 * <ul>
 *   <li>A <b>cycle</b> is the device switched on, by a restart or by a wake, both counted together. At every
 *       {@link #CYCLES}th one the launcher looks for an update, once its delay is over and the home screen is in front.
 *       The count begins again when the user answered the notice, whatever the answer, or when there is no update.</li>
 *   <li>When it cannot be found out (no network yet), it is tried again in the same cycle, and after that in the
 *       next one: the count stays full.</li>
 *   <li>An <b>opening</b> is the home screen opened from another app. At every {@link #OPENINGS}th one Android's question
 *       is due, if the launcher is not the default home app.</li>
 *   <li>The two never come together: the question waits for a later opening while an update is looked for or its notice
 *       is open.</li>
 *   <li>Each has its switch. Switched off nothing is counted, so switching on starts from the beginning.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class StartNoticePlan {

    static final int CYCLES = 5;
    static final int OPENINGS = 10;

    /** The counts and the switches, which outlive the process. */
    interface Store {
        int cycles();

        void cycles(int count);

        int openings();

        void openings(int count);

        boolean updatesOn();

        boolean homeOn();
    }

    enum Step {
        NOTHING, LOOK_FOR_UPDATE, ASK_FOR_HOME
    }

    private final Store store;
    /** This cycle still has to look for an update, or to show what it found. */
    private boolean updateDue;

    StartNoticePlan(Store store) {
        this.store = store;
    }

    /** The device was switched on. */
    void cycle() {
        if (!store.updatesOn()) {
            updateDue = false;
            if (store.cycles() != 0) store.cycles(0);
            return;
        }
        int count = Math.min(store.cycles() + 1, CYCLES);
        store.cycles(count);
        updateDue = count >= CYCLES;
    }

    /** The home screen was opened from another app. */
    void opened() {
        if (!store.homeOn()) {
            if (store.openings() != 0) store.openings(0);
            return;
        }
        if (store.openings() < OPENINGS) store.openings(store.openings() + 1);
    }

    boolean updateDue() {
        return updateDue && store.updatesOn();
    }

    /**
     * What the home screen in front is to do now.
     *
     * @param opening   it was just opened from another app
     * @param delayOver the delay after the switching on is over
     */
    Step next(boolean opening, boolean delayOver) {
        if (updateDue()) return delayOver ? Step.LOOK_FOR_UPDATE : Step.NOTHING;
        return opening && store.homeOn() && store.openings() >= OPENINGS ? Step.ASK_FOR_HOME : Step.NOTHING;
    }

    /** The user answered the notice, or there is no update: again after {@link #CYCLES} cycles. */
    void updateDone() {
        updateDue = false;
        store.cycles(0);
    }

    /** Not found out in this cycle: the next one tries again. */
    void updateUnknown() {
        updateDue = false;
    }

    /** Asked, or the launcher is the default already: again after {@link #OPENINGS} openings. */
    void homeDone() {
        store.openings(0);
    }
}
