package com.android.launcher66.settings;

import android.content.Context;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.R;

/**
 * "Restore defaults" of the settings' subpages (the owner, 2026-12-24).
 *
 * <p>The rule: every subpage that has it has the same button, under its list and always in sight (R.id.popup_restore of
 * layout_settings_screen.xml). It restores nothing before the user confirmed it, and the question says what is restored,
 * and what of the page is not.
 */
final class RestoreDefaults {

    private RestoreDefaults() {
    }

    /** Shows the button of a page made from layout_settings_screen.xml, or of another with the same button. */
    static void show(View screen, Runnable ask) {
        TextView button = screen.findViewById(R.id.popup_restore);
        AccentPainter.paintText(button);
        button.setVisibility(View.VISIBLE);
        button.setOnClickListener(v -> ask.run());
    }

    /** The question; {@code reset} runs once it is confirmed. */
    static AlertDialog ask(Context context, int message, Runnable reset) {
        return SettingsDialogs.builder(context)
                .setTitle(R.string.popup_default)
                .setMessage(message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.bar_order_reset_confirm, (dialog, which) -> reset.run())
                .show();
    }
}
