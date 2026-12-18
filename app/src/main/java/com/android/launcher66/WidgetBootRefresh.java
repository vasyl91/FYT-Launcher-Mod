package com.android.launcher66;

import java.util.Arrays;

/**
 * The widgets' refresh after a boot: the launcher asks the system again for the updates its host missed, and asks
 * every widget's app to draw its widget again.
 *
 * <p>Why: after a restart some widgets stayed without content (their preview, D-66) or showed what their app drew
 * too early ("not signed in" before the app's account was there), and never changed until the launcher started
 * again (the owner, 2026-12-18). At a boot the launcher binds its widgets while their apps are still starting, and
 * the request D-66 sends (twice, a second apart) goes only to a widget whose content failed. And the system stops
 * sending updates to a host after one it could not deliver (AppWidgetServiceImpl sets the host's callbacks to
 * null) until the host calls startListening() again, which the launcher did only when its activity was made (since
 * the A55's log of 23:38 that day also at every return to the home screen: LauncherAppWidgetHost.listenAgain()).
 *
 * <p>The rules:
 * <ul>
 *   <li>Once per process, and only when the process started at a boot (ColdStart): a launcher started again later
 *       finds the widgets' apps running.</li>
 *   <li>{@link #DELAY_MS} after the home screen's first frame: by then the apps the boot started have started.</li>
 *   <li>Every widget the launcher's host has bound is asked, once (its options change by a key of the launcher's
 *       own, so its app gets APPWIDGET_OPTIONS_CHANGED, as at a resize). Ids that are not valid are left out.</li>
 *   <li>The binder calls run off the main thread; only startListening() runs on it, as it always has.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class WidgetBootRefresh {

    /** From the home screen's first frame until the refresh. */
    static final long DELAY_MS = 20_000L;

    private WidgetBootRefresh() {
    }

    /** Whether the refresh is scheduled now: the process started at a boot, and it has not been scheduled yet. */
    static boolean schedule(boolean coldBoot, boolean alreadyScheduled) {
        return coldBoot && !alreadyScheduled;
    }

    /** The widget ids to ask: each valid one of the host's ids once, in order. */
    static int[] idsToAsk(int[] boundIds) {
        if (boundIds == null) {
            return new int[0];
        }
        return Arrays.stream(boundIds).filter(id -> id > 0).distinct().toArray();
    }
}
