package com.android.launcher66;

import java.util.Arrays;
import java.util.stream.IntStream;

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
 *   <li>Every widget the launcher shows (LauncherAppWidgetHost.shownIds()) that its host owns is asked, once (its
 *       options change by a key of the launcher's own, so its app gets APPWIDGET_OPTIONS_CHANGED, as at a resize).
 *       Ids that are not valid are left out. The launcher's own list, not the system's: on 2026-12-19 the system's
 *       list for the host was empty, because the host had another id than the one that owns the widgets
 *       (WidgetHostId), and nothing was asked ("0 of 0 widgets").</li>
 *   <li>A widget the launcher shows that its host does not own is not asked - its app's update would go to the
 *       host that owns it, which nobody listens to - and is logged ({@link #notOwned}): removed and added again,
 *       it gets its updates. When the system's list cannot be read, every widget shown is asked.</li>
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

    /**
     * The widget ids to ask: each valid one of the widgets shown once, in order, if the host owns it. With
     * {@code owned} null (the system's list could not be read) every one shown is asked.
     */
    static int[] idsToAsk(int[] shownIds, int[] owned) {
        return valid(shownIds).filter(id -> owned == null || contains(owned, id)).toArray();
    }

    /** The valid ids of the widgets shown that the host does not own, in order; none when {@code owned} is null. */
    static int[] notOwned(int[] shownIds, int[] owned) {
        if (owned == null) {
            return new int[0];
        }
        return valid(shownIds).filter(id -> !contains(owned, id)).toArray();
    }

    private static IntStream valid(int[] ids) {
        return ids == null ? IntStream.empty() : Arrays.stream(ids).filter(id -> id > 0).distinct();
    }

    private static boolean contains(int[] ids, int id) {
        for (int each : ids) {
            if (each == id) {
                return true;
            }
        }
        return false;
    }
}
