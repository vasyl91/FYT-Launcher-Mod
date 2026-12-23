package com.android.launcher66.settings;

/**
 * Which of the widget bar's rows in "Bars" are shown, by what the bar shows (the owner, 2026-12-03). "Music widget", the
 * way to the options of the bar's music widget (BarMusicFragment, 2026-12-23), is there only while the bar shows it, and
 * among them "Buttons in one line" only with the buttons beside the title; "Fit the apps to their icons" only while the
 * bar shows its apps list. An option of
 * something the bar does not show changes nothing that can be seen. Without the bar ("Display horizontal bar" off)
 * every row of it is hidden by SettingsFragmentSecond.updateHorizontalBarRows, which keeps what each was and asks these
 * rules again when the bar comes back. Pure Java, so that it has a test.
 */
public final class WidgetBarRows {

    private WidgetBarRows() {
    }

    /** "Music widget". */
    static boolean musicRow(boolean musicShown) {
        return musicShown;
    }

    /** "Buttons in one line": a layout of the buttons beside the title. */
    static boolean oneLineRow(boolean beside) {
        return beside;
    }

    /** "Fit the apps to their icons". */
    static boolean fitRow(boolean appsShown) {
        return appsShown;
    }
}
