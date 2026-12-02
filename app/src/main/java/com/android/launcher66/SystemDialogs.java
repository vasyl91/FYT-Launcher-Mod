package com.android.launcher66;

/**
 * What the launcher does when the system closes its dialogs ({@code CLOSE_SYSTEM_DIALOGS}, with a reason) or FYT's
 * framework tells of the pinned PiP app ({@code com.lsec.pipdie}).
 *
 * <p>The rules:
 * <ul>
 *   <li>The pages go back to the default page for these broadcasts (the home key, a PiP closed), as they did before.</li>
 *   <li>Not for the recent apps' key (reason {@code recentapps}): the recents open from the page they were pressed on,
 *       and coming back from them shows that page (the owner, 2026-12-02: the pages moved to the home page first).</li>
 *   <li>Not for {@code com.lsec.pipdie} after the launcher's own restart of the pinned PiP app: its start would be
 *       refused away from the PiP's page (log 27-10-2026).</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class SystemDialogs {

    static final String CLOSE_SYSTEM_DIALOGS = "android.intent.action.CLOSE_SYSTEM_DIALOGS";
    static final String REASON_RECENT_APPS = "recentapps";

    private SystemDialogs() {
    }

    /**
     * Whether a broadcast to the launcher's receiver moves the pages to the default page.
     *
     * @param action        the broadcast's action
     * @param reason        its "reason" extra, or null
     * @param ownPipRestart a {@code com.lsec.pipdie} after the launcher's own restart of the pinned PiP app
     */
    static boolean movesToDefaultPage(String action, String reason, boolean ownPipRestart) {
        if (ownPipRestart) {
            return false;
        }
        return !(CLOSE_SYSTEM_DIALOGS.equals(action) && REASON_RECENT_APPS.equals(reason));
    }
}
