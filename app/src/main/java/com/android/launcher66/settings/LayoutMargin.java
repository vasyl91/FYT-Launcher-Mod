package com.android.launcher66.settings;

/**
 * The number behind "Margins" of the layout creator: how far the launcher's own widgets, the statistics and the PiP windows
 * stand from each other, 0 to {@value #MAX}, {@value #DEFAULT} unless the user chose another.
 *
 * <p>It is stored as text under {@link Keys#LAYOUT_MARGIN}, as it was when it was typed into a field: every reader takes
 * it with {@code Integer.parseInt(prefs.getString(…, "5"))}, several of them while the home screen is made. So the
 * slider writes a whole number as text ({@link #stored}) and never anything else.
 */
public final class LayoutMargin {
    public static final int MIN = 0;
    public static final int MAX = 25;
    public static final int DEFAULT = 5;

    private LayoutMargin() {
    }

    /** The number a stored text means: the default for none or an unreadable one, else within the slider's range. */
    public static int value(String stored) {
        if (stored == null) return DEFAULT;
        try {
            return clamp(Integer.parseInt(stored.trim()));
        } catch (NumberFormatException e) {
            return DEFAULT;
        }
    }

    /** The text to store for the slider's number. */
    public static String stored(int value) {
        return Integer.toString(clamp(value));
    }

    private static int clamp(int value) {
        return Math.max(MIN, Math.min(MAX, value));
    }
}
