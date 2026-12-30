package com.android.launcher66;

import android.app.Notification;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;


import com.android.launcher66.settings.Keys;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The number of notifications of each app, for the badges on the icons (H1).
 *
 * <p>The rules (the owner, 2026-11-25): NotificationListener tells this model when it connects and when a notification is
 * posted or removed; the model reads all active notifications on a thread of its own (a call into the system, not for the
 * main thread), counts them ({@link BadgeCounts}) and, on the main thread, tells the views of the apps whose number changed
 * ({@link BadgeViews}). With the badges off nothing is counted and nothing is kept: the map is empty and the views draw
 * nothing. The look ({@link BadgeStyle}) is made again when a badge setting, the accent or "Stock layout" changes, and then
 * every view is drawn again. The access to notifications is the launcher's own step of the permission flow. Singleton.
 *
 * <p>Since round 35 the same reading also keeps the notifications themselves ({@link AppNotifications}) for the item menu
 * and the notifications dialog, only while the badges and "Notifications in popup menu" are both on (the owner,
 * 2026-12-03): in memory, never written down or logged. Their listeners hear of each new snapshot on the main thread. When
 * the listener service disconnects (the access taken away, the service stopped) the notifications are dropped; the
 * numbers stay as they were, as before round 35.
 */
final class BadgeModel {

    private static final BadgeModel INSTANCE = new BadgeModel();

    private final Handler mMain = new Handler(Looper.getMainLooper());
    private final ExecutorService mWorker = Executors.newSingleThreadExecutor(r -> new Thread(r, "BadgeModel"));
    private volatile Map<String, Integer> mCounts = Collections.emptyMap();
    private volatile AppNotifications mNotifications = AppNotifications.EMPTY;
    /** Told on the main thread of every new snapshot of the notifications. */
    private final List<Runnable> mListeners = new CopyOnWriteArrayList<>();
    private BadgeStyle mStyle;
    private Integer workspaceTextColor;
    private WeakReference<NotificationListenerService> mService;
    private SharedPreferences.OnSharedPreferenceChangeListener mPrefListener;

    private BadgeModel() {
    }

    static BadgeModel get() {
        return INSTANCE;
    }

    /** The number of this app, 0 for none. Any thread. */
    int count(String packageName) {
        Integer n = packageName == null ? null : mCounts.get(packageName);
        return n == null ? 0 : n;
    }

    /** For the tests: the numbers of the badges, as a reading of the notifications would set them. */
    void setCountsForTest(Map<String, Integer> counts) {
        mCounts = counts;
    }

    /** Tests: the look is read again from the settings at its next use (a test's settings differ from the last's). */
    void forgetStyleForTest() {
        mStyle = null;
        workspaceTextColor = null;
    }

    /** The notifications of every app now, for the item menu and the dialog; empty unless both switches are on. */
    AppNotifications notifications() {
        return mNotifications;
    }

    /** Told on the main thread of every new snapshot of the notifications. Main thread. */
    void addListener(Runnable listener) {
        if (!mListeners.contains(listener)) {
            mListeners.add(listener);
        }
    }

    void removeListener(Runnable listener) {
        mListeners.remove(listener);
    }

    /** The look of the badges now. Main thread. */
    BadgeStyle style(Context context) {
        if (mStyle == null) {
            Context app = context.getApplicationContext();
            mStyle = BadgeStyle.load(app);
            listenToSettings(app);
        }
        return mStyle;
    }

    /**
     * The settings are heard from the first reading on, not only from the first badge drawn: with no badge on the screen,
     * "Notifications in popup menu" turned on must still bring the notifications. Main thread.
     */
    private void listenToSettings(Context app) {
        if (mPrefListener == null) {
            mPrefListener = (prefs, key) -> {
                if (key == null || Keys.USER_LAYOUT.equals(key) || Keys.WORKSPACE_TEXT_COLOR.equals(key)) {
                    workspaceTextColor = null;
                }
                if (key == null || BadgeStyle.isBadgeSetting(key)) {
                    onSettingsChanged(app);
                } else if (Keys.WORKSPACE_TEXT_COLOR.equals(key)) {
                    BadgeViews.refreshAll(null);
                } else if (Keys.BADGES_POPUP_NOTIFICATIONS.equals(key)) {
                    NotificationListenerService service = mService == null ? null : mService.get();
                    if (service != null) {
                        refresh(service);
                    } else {
                        publish(AppNotifications.EMPTY);
                    }
                }
            };
            HomePrefs.of(app).registerOnSharedPreferenceChangeListener(mPrefListener);
        }
    }

    /**
     * The listener service disconnected: the notifications go (the menu hides them, the dialog shows none, its actions do
     * nothing); the numbers of the badges stay as they were. After any reading already queued.
     */
    void onListenerDisconnected() {
        mService = null;
        mWorker.execute(() -> publish(AppNotifications.EMPTY));
    }

    /** Work with the notification listener service, done on the model's thread (no binder call on the main thread). */
    interface ServiceTask {
        /** @param service the connected service, or null when there is none (access revoked, not connected yet) */
        void run(NotificationListenerService service);
    }

    /**
     * Runs a task of the notifications dialog (round 35: cancel, open) on the model's thread with the service as it is
     * then, after any reading already queued. Any thread.
     */
    void withService(ServiceTask task) {
        mWorker.execute(() -> task.run(mService == null ? null : mService.get()));
    }

    /** The colour of the numbers on the icons of the home screen, the folders and the bars (D1: the icon text colour). */
    static int iconTextColor(Context context) {
        BadgeModel model = get();
        if (model.workspaceTextColor == null) {
            Context app = context.getApplicationContext();
            model.listenToSettings(app);
            model.workspaceTextColor = IconTextColor.workspace(HomePrefs.of(app), app);
        }
        return model.workspaceTextColor;
    }

    /** NotificationListener connected, or a notification was posted or removed: the numbers are read again. */
    void refresh(NotificationListenerService service) {
        mService = new WeakReference<>(service);
        final Context app = service.getApplicationContext();
        if (Looper.myLooper() == Looper.getMainLooper()) {
            listenToSettings(app);
        }
        mWorker.execute(() -> compute(service, app));
    }

    /** A badge setting changed: the look is made again, the numbers are read again (they are dropped with the badges off). */
    private void onSettingsChanged(Context app) {
        mStyle = BadgeStyle.load(app);
        NotificationListenerService service = mService == null ? null : mService.get();
        if (service != null) {
            refresh(service);
        } else if (!mStyle.enabled) {
            mCounts = Collections.emptyMap();
            publish(AppNotifications.EMPTY);
        }
        BadgeViews.refreshAll(null);
    }

    private void compute(NotificationListenerService service, Context app) {
        Map<String, Integer> next;
        AppNotifications notifications = AppNotifications.EMPTY;
        SharedPreferences prefs = HomePrefs.of(app);
        if (!BadgeStyle.enabled(prefs)) {
            next = Collections.emptyMap();
        } else {
            boolean keepNotifications = prefs.getBoolean(Keys.BADGES_POPUP_NOTIFICATIONS, true);
            // Without the menu's notifications nothing has read the extras so far, and the start is to stay as it is
            // (claude/STARTUP_PROTECTION.md): the transfers are looked for once the home is bound. One that is running
            // posts its progress again and is counted then.
            boolean readTransfers = keepNotifications || Launcher.homeBound();
            StatusBarNotification[] active;
            NotificationListenerService.RankingMap ranking;
            try {
                active = service.getActiveNotifications();
                ranking = service.getCurrentRanking();
            } catch (RuntimeException e) {
                return;   // not connected (any more): the numbers stay as they were
            }
            List<BadgeCounts.Entry> entries = new ArrayList<>();
            List<AppNotifications.Row> rows = new ArrayList<>();
            NotificationListenerService.Ranking one = new NotificationListenerService.Ranking();
            if (active != null) {
                for (StatusBarNotification sbn : active) {
                    Notification n = sbn.getNotification();
                    boolean canShowBadge = true;
                    if (ranking != null && ranking.getRanking(sbn.getKey(), one)) {
                        canShowBadge = one.canShowBadge();
                    }
                    BadgeCounts.Entry entry = new BadgeCounts.Entry(sbn.getPackageName(), n.number,
                            (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0,
                            (n.flags & Notification.FLAG_ONGOING_EVENT) != 0,
                            (n.flags & Notification.FLAG_FOREGROUND_SERVICE) != 0, canShowBadge);
                    if (keepNotifications) {
                        AppNotifications.Row row = NotificationExtras.row(sbn, entry);
                        rows.add(row);
                        entries.add(row.entry);
                    } else {
                        entries.add(readTransfers ? NotificationExtras.counted(sbn, entry) : entry);
                    }
                }
            }
            next = BadgeCounts.count(entries);
            notifications = AppNotifications.of(rows);
        }
        final Set<String> changed = BadgeCounts.changed(mCounts, next);
        mCounts = next;
        if (!changed.isEmpty()) {
            mMain.post(() -> BadgeViews.refreshAll(changed));
        }
        publish(notifications);
    }

    /** A new snapshot of the notifications, and its listeners told on the main thread (none told of empty after empty). */
    private void publish(AppNotifications notifications) {
        if (notifications.isEmpty() && mNotifications.isEmpty()) {
            return;
        }
        mNotifications = notifications;
        mMain.post(() -> {
            for (Runnable listener : mListeners) {
                listener.run();
            }
        });
    }
}
