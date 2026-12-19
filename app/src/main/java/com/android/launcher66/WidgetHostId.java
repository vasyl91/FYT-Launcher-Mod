package com.android.launcher66;

/**
 * The id of the launcher's widget host: one value, {@link #ID}, in every start.
 *
 * <p>Why it matters: the system keeps every widget with the host that allocated its id, a host being the app's
 * package and uid together with this number, and sends a widget's updates only to that host's callbacks
 * (AppWidgetServiceImpl.scheduleNotifyUpdateAppWidgetLocked: widget.host.callbacks). Any host of the same package may
 * still read a widget's current content (getAppWidgetViews checks the package only), so a launcher whose host has
 * another id shows each widget as it was at the bind and then never receives another update for it.
 *
 * <p>The rules:
 * <ul>
 *   <li>{@link #ID} is 0 and never changes. 0 is what every start with the user unlocked has used since this launcher
 *       existed: Launcher.APPWIDGET_HOST_ID was read from LauncherApplication.appWidget_Host_Id when the Launcher class
 *       loaded, and LauncherProvider loads that class (its DatabaseHelper reads the id) while Android installs the
 *       providers, before LauncherApplication.onCreate() set the FYT value (66 + 1024). So the users' widgets belong
 *       to host 0.</li>
 *   <li>Only the start before the first unlock (direct boot, debug builds since 2026-11-26, D-99) set the value
 *       first, and its host had the id 1090: it owned none of the user's widgets. At every boot the launcher showed
 *       what the system had kept at the bind ("Not signed in", a clock's preview) and no update reached it until the
 *       launcher started again (the owner, 2026-12-18 and 12-19; the A55's logs of 2026-12-19: "asked the apps of 0
 *       of 0 widgets"; KI-75).</li>
 *   <li>The id is a constant, not read from resources or set at the start, so the order in which Android makes the
 *       provider, the application and the activity cannot change it.</li>
 *   <li>A widget a host with another id allocated stays with that host: the launcher logs it after a boot
 *       (WidgetBootRefresh.notOwned()) - remove it and add it again.</li>
 * </ul>
 * Pure Java, so that it has a test.
 */
final class WidgetHostId {

    /** The widget host's id in every start: the one that owns the users' widgets. */
    static final int ID = 0;

    private WidgetHostId() {
    }
}
