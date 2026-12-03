package com.android.launcher66;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What the item menu and the notifications dialog show of one notification (round 35).
 *
 * <p>The rules: a notification has no fixed set of fields, so each text is the first one it carries.
 * <ul>
 *   <li>The title is the conversation's title, else the title; it may be empty (the view then shows the app's name).</li>
 *   <li>The short text (the menu's preview) is the last message ("sender: text"), else the text, else the first line of
 *   an inbox, else the big text, else the sub-text, on one line.</li>
 *   <li>The full text (the dialog) is the last {@link #MAX_MESSAGES} messages, one a line, else the big text, else the
 *   inbox's lines, else the text, else the sub-text.</li>
 *   <li>A missing field is skipped: never "null", never an empty placeholder. A text that only repeats the title is
 *   left out.</li>
 * </ul>
 * The texts are kept in memory only, never written down or logged. Pure Java, so that it has a test;
 * {@link NotificationExtras} reads the fields of a notification.
 */
final class NotificationText {

    /** The messages of a conversation the dialog shows, the newest last. */
    static final int MAX_MESSAGES = 5;

    /** One message of a conversation: its sender may be unknown. */
    static final class Message {
        final String sender;
        final String text;

        Message(CharSequence sender, CharSequence text) {
            this.sender = clean(sender);
            this.text = clean(text);
        }

        String line() {
            if (text.isEmpty()) {
                return "";
            }
            return sender.isEmpty() ? text : sender + ": " + text;
        }
    }

    static final NotificationText EMPTY = new NotificationText("", "", "");

    final String title;
    final String text;
    final String fullText;

    private NotificationText(String title, String text, String fullText) {
        this.title = title;
        this.text = text;
        this.fullText = fullText;
    }

    static NotificationText of(CharSequence conversationTitle, CharSequence title, CharSequence text,
            CharSequence bigText, CharSequence subText, List<? extends CharSequence> lines, List<Message> messages) {
        String shownTitle = first(clean(conversationTitle), clean(title));
        List<String> inbox = new ArrayList<>();
        if (lines != null) {
            for (CharSequence line : lines) {
                String l = clean(line);
                if (!l.isEmpty()) {
                    inbox.add(l);
                }
            }
        }
        List<String> said = new ArrayList<>();
        if (messages != null) {
            for (Message m : messages) {
                if (m != null && !m.line().isEmpty()) {
                    said.add(m.line());
                }
            }
        }
        String lastMessage = said.isEmpty() ? "" : said.get(said.size() - 1);
        String plain = clean(text);
        String big = clean(bigText);
        String sub = clean(subText);

        String shortText = oneLine(first(lastMessage, plain, inbox.isEmpty() ? "" : inbox.get(0), big, sub));
        String full;
        if (!said.isEmpty()) {
            full = join(said.subList(Math.max(0, said.size() - MAX_MESSAGES), said.size()));
        } else {
            full = first(big, join(inbox), plain, sub);
        }
        if (shortText.equals(shownTitle)) {
            shortText = "";
        }
        if (full.equals(shownTitle)) {
            full = "";
        }
        return new NotificationText(shownTitle, shortText, full);
    }

    /** A field as text: nothing for a missing one, without the spaces round it. */
    static String clean(CharSequence value) {
        return value == null ? "" : value.toString().trim();
    }

    private static String first(String... values) {
        for (String v : values) {
            if (v != null && !v.isEmpty()) {
                return v;
            }
        }
        return "";
    }

    private static String oneLine(String value) {
        return value.replaceAll("\\s+", " ").trim();
    }

    private static String join(List<String> lines) {
        StringBuilder out = new StringBuilder();
        for (String line : lines) {
            if (out.length() > 0) {
                out.append('\n');
            }
            out.append(line);
        }
        return out.toString();
    }

    static List<Message> noMessages() {
        return Collections.emptyList();
    }
}
