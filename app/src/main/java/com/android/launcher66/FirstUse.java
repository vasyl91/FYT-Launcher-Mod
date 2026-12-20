package com.android.launcher66;

import java.util.function.BooleanSupplier;

/**
 * The loader gets its five-minute grace period on first use. While the worker reads the preference we keep
 * that protection. A configuration change consumes it for subsequent activities in this process, even if the
 * read finishes later. An activity keeps the decision from its own start, including the pending read.
 */
final class FirstUse {
    private volatile boolean initial = true;
    private boolean configurationSeen;

    void loaded(boolean firstUse) {
        initial = firstUse;
    }

    /** Called on the main thread when the activity takes its snapshot. */
    BooleanSupplier forActivity() {
        return configurationSeen ? () -> false : () -> initial;
    }

    /** Called on the main thread. The old editor never applied its write, so this stays process-local. */
    boolean onConfigurationChange() {
        boolean first = !configurationSeen && initial;
        configurationSeen = true;
        return first;
    }
}
