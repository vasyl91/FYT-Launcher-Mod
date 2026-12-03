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

    /** The row of one notification, with the entry its badge counts. */
    static AppNotifications.Row row(StatusBarNotification sbn, BadgeCounts.Entry entry) {
        Notification n = sbn.getNotification();
        String group = null;
        try {
            group = sbn.isGroup() ? sbn.getGroupKey() : null;
        } catch (RuntimeException ignored) {
            // the group stays unknown
        }
        return new AppNotifications.Row(sbn.getKey(), sbn.getPackageName(), sbn.getPostTime(), group,
                sbn.isClearable(), entry, text(n));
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
