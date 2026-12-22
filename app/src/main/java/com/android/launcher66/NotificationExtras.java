package com.android.launcher66;

import android.app.Notification;
import android.app.Person;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Reads what {@link NotificationText} needs from a posted notification (round 35), on {@link BadgeModel}'s thread.
 *
 * <p>An app may put anything into a notification's extras, so every field is read on its own and a field that cannot be
 * read is left out; nothing read here is logged.
 */
final class NotificationExtras {

    private NotificationExtras() {
    }

    /** What the badge counts of a notification: a transfer in progress counts for the app that asked for it. */
    static BadgeCounts.Entry counted(StatusBarNotification sbn, BadgeCounts.Entry entry) {
        String requester = downloadRequester(sbn.getPackageName(), sbn.getTag());
        if (requester != null) {
            return entry.inProgress(requester);
        }
        return progress(sbn.getNotification()) == null ? entry : entry.inProgress(sbn.getPackageName());
    }

    /** The row of one notification, with the entry its badge counts. */
    static AppNotifications.Row row(StatusBarNotification sbn, BadgeCounts.Entry entry) {
        Notification n = sbn.getNotification();
        String group = null;
        try {
            group = sbn.isGroup() ? sbn.getGroupKey() : null;
        } catch (RuntimeException ignored) {
            // the group stays unknown
        }
        String owner = sbn.getPackageName();
        AppNotifications.Progress progress = progress(n);
        String requester = downloadRequester(owner, sbn.getTag());
        if (requester != null) {
            owner = requester;
            if (progress == null) {
                progress = AppNotifications.Progress.TEXT_ONLY;
            }
        }
        return new AppNotifications.Row(sbn.getKey(), owner, sbn.getPostTime(), group,
                sbn.isClearable(), progress == null ? entry : entry.inProgress(owner), text(n), progress);
    }

    /** AOSP DownloadProvider tags active and queued transfers with the requesting package. */
    private static String downloadRequester(String publisher, String tag) {
        if (!"com.android.providers.downloads".equals(publisher) || tag == null
                || !(tag.startsWith("1:") || tag.startsWith("2:"))) {
            return null;
        }
        String requester = tag.substring(2);
        return requester.isEmpty() || requester.equals("null") ? null : requester;
    }

    private static AppNotifications.Progress progress(Notification n) {
        Bundle extras = n.extras;
        if (extras != null) {
            try {
                boolean indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE);
                int max = extras.getInt(Notification.EXTRA_PROGRESS_MAX);
                if (indeterminate || max > 0) {
                    return new AppNotifications.Progress(max, extras.getInt(Notification.EXTRA_PROGRESS), indeterminate);
                }
            } catch (RuntimeException ignored) {
                // The category can still identify a text-only status.
            }
        }
        return Notification.CATEGORY_PROGRESS.equals(n.category) ? AppNotifications.Progress.TEXT_ONLY : null;
    }

    static NotificationText text(Notification n) {
        Bundle extras = n == null ? null : n.extras;
        if (extras == null) {
            return NotificationText.EMPTY;
        }
        try {
            // the expanded title of a big-text or inbox style, as the panel shows it opened
            CharSequence title = chars(extras, Notification.EXTRA_TITLE_BIG);
            if (title == null || title.length() == 0) {
                title = chars(extras, Notification.EXTRA_TITLE);
            }
            return NotificationText.of(
                    chars(extras, Notification.EXTRA_CONVERSATION_TITLE),
                    title,
                    chars(extras, Notification.EXTRA_TEXT),
                    chars(extras, Notification.EXTRA_BIG_TEXT),
                    chars(extras, Notification.EXTRA_SUB_TEXT),
                    lines(extras),
                    messages(extras));
        } catch (RuntimeException e) {
            // an extra of a class the launcher cannot read (BadParcelableException and the like)
            return NotificationText.EMPTY;
        }
    }

    private static CharSequence chars(Bundle extras, String key) {
        try {
            return extras.getCharSequence(key);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static List<CharSequence> lines(Bundle extras) {
        try {
            CharSequence[] lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            return lines == null ? null : Arrays.asList(lines);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    private static List<NotificationText.Message> messages(Bundle extras) {
        Parcelable[] bundles;
        try {
            bundles = extras.getParcelableArray(Notification.EXTRA_MESSAGES);
        } catch (RuntimeException e) {
            return null;
        }
        if (bundles == null) {
            return null;
        }
        List<NotificationText.Message> messages = new ArrayList<>(bundles.length);
        for (Parcelable p : bundles) {
            if (!(p instanceof Bundle)) {
                continue;
            }
            Bundle b = (Bundle) p;
            try {
                CharSequence sender = b.getCharSequence("sender");
                if (sender == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    Person person = b.getParcelable("sender_person");
                    sender = person == null ? null : person.getName();
                }
                messages.add(new NotificationText.Message(sender, b.getCharSequence("text")));
            } catch (RuntimeException ignored) {
                // this message is left out
            }
        }
        return messages;
    }
}
