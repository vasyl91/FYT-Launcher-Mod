package com.android.launcher66.settings;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.LayoutRes;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.PreferenceDialogFragmentCompat;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.R;
import com.android.launcher66.ThemeAccent;

/**
 * The look of the settings' dialogs.
 *
 * <p>The rule: <b>every dialog of the settings has the colours of the settings</b> (the owner, 2026-11-20): their
 * dark surface ({@code dark_surface}) in a frame of the dividers' grey, white text, grey secondary text and hints,
 * and the settings' accent for the buttons and the active field. The theme is
 * {@code R.style.SettingsDialog}; every dialog is built with {@link #builder(Context)} (or that theme, for a plain
 * Dialog), so there is one place for it. They were light AppCompat dialogs over the dark settings before. A dialog
 * built with a builder of its own is the system's light one: the bar order's "Default" question had white text on white
 * on the 7862 (the owner, 2026-12-03); {@code SettingsDialogsGuardTest} finds such a builder in the settings' sources.
 *
 * <p>A field made with the settings' own context (not the dialog's) takes its colours from
 * {@link #styleField(EditText)}, since that context's theme is not the dialog's.
 */
public final class SettingsDialogs {

    /** The theme of a settings dialog, also for a plain {@code Dialog} (ProgressDialog). */
    public static final int THEME = R.style.SettingsDialog;

    private SettingsDialogs() {
    }

    /** A builder of a settings dialog; inflate its views with {@code builder.getContext()}. */
    public static AlertDialog.Builder builder(Context context) {
        return new AccentBuilder(context);
    }

    /** Plain progress windows can be created long before they are shown. */
    static Dialog progress(Context context, @LayoutRes int layout) {
        Dialog dialog = new Dialog(context, THEME);
        dialog.setContentView(layout);
        dialog.setCancelable(false);
        AccentPainter.watch(dialog);
        return dialog;
    }

    /** Shared by the two layout editors and the wallpaper save result. */
    static void showToast(Context context, String message) {
        View layout = LayoutInflater.from(context).inflate(R.layout.toast, null);
        AccentPainter.paint(layout);
        TextView text = layout.findViewById(R.id.toast_text);
        text.setText(message);
        text.setTextSize(30);
        Toast toast = new Toast(context);
        toast.setDuration(Toast.LENGTH_LONG);
        toast.setView(layout);
        toast.setGravity(Gravity.CENTER, 0, 0);
        toast.show();
    }

    /** Keep the app tiles translucent so icons remain visible over the selection. */
    static int appSelection(Context context) {
        return ThemeAccent.withAlpha(ThemeAccent.color(context), 90);
    }

    /** The builder of a settings dialog: the dialog it makes is painted with the accent when it is shown (AccentPainter). */
    private static final class AccentBuilder extends AlertDialog.Builder {
        AccentBuilder(Context context) {
            super(context, THEME);
        }

        @Override
        public AlertDialog create() {
            AlertDialog dialog = super.create();
            AccentPainter.watch(dialog);
            return dialog;
        }
    }

    /** AndroidX ListPreference creates its own dialog, including when restoring a saved selection. */
    static void watchPreferences(FragmentManager manager) {
        manager.registerFragmentLifecycleCallbacks(new FragmentManager.FragmentLifecycleCallbacks() {
            @Override public void onFragmentStarted(FragmentManager fm, Fragment fragment) {
                if (fragment instanceof PreferenceDialogFragmentCompat preference
                        && preference.getDialog() instanceof AlertDialog dialog) {
                    AccentPainter.watch(dialog);
                }
            }
        }, true);
    }

    /** White text, grey hint and the current accent for editing. */
    public static void styleField(EditText field) {
        Context context = field.getContext();
        int accent = ThemeAccent.color(context);
        field.setTextColor(ContextCompat.getColor(context, R.color.white));
        field.setHintTextColor(ContextCompat.getColor(context, R.color.gray_medium));
        field.setBackgroundTintList(ColorStateList.valueOf(accent));
        field.setHighlightColor(ThemeAccent.withAlpha(accent, 0x66));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Drawable cursor = field.getTextCursorDrawable();
            if (cursor != null) field.setTextCursorDrawable(tinted(cursor, accent));
            Drawable handle = field.getTextSelectHandle();
            if (handle != null) field.setTextSelectHandle(tinted(handle, accent));
            Drawable left = field.getTextSelectHandleLeft();
            if (left != null) field.setTextSelectHandleLeft(tinted(left, accent));
            Drawable right = field.getTextSelectHandleRight();
            if (right != null) field.setTextSelectHandleRight(tinted(right, accent));
        }
    }

    private static Drawable tinted(Drawable drawable, int accent) {
        Drawable copy = drawable.mutate();
        copy.setTint(accent);
        return copy;
    }
}
