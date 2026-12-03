package com.android.launcher66.settings;

/**
 * Which of the widget bar's rows in "Bars" are shown, by what the bar shows (the owner, 2026-12-03). The music widget's
 * four options ("Hide the album cover", "Buttons beside the title", "Buttons in one line", "Title and artist
 * arrangement") are there only while the bar shows the music widget, and "Buttons in one line" only with the buttons
 * beside the title as well; "Fit the apps to their icons" only while the bar shows its apps list. An option of
 * something the bar does not show changes nothing that can be seen. Without the bar ("Display horizontal bar" off)
 * every row of it is hidden by SettingsFragmentSecond.updateHorizontalBarRows, which keeps what each was and asks these
 * rules again when the bar comes back. Pure Java, so that it has a test.
 */
public final class WidgetBarRows {

    private WidgetBarRows() {
    }

    /** "Hide the album cover", "Buttons beside the title", "Title and artist arrangement". */
    static boolean musicRow(boolean musicShown) {
        return musicShown;
    }

    /** "Buttons in one line": a layout of the buttons beside the title. */
    static boolean oneLineRow(boolean musicShown, boolean beside) {
        return musicShown && beside;
    }

    /** "Fit the apps to their icons". */
    static boolean fitRow(boolean appsShown) {
        return appsShown;
    }
}
