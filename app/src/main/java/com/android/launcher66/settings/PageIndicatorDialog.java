package com.android.launcher66.settings;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowMetrics;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.PreferenceManager;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.PageIndicatorGeometry;
import com.android.launcher66.PageIndicatorLook;
import com.android.launcher66.PageIndicatorStyle;
import com.android.launcher66.R;
import com.android.launcher66.ThemeAccent;

/**
 * The dialog of "Page indicator" (the owner, 2026-12-23): its looks, each with a check and a sample, the size, and the way
 * to the screen that places and colours it.
 *
 * <p>The rules:
 * <ul>
 *   <li>It is as large as the colour picker (SettingsDialogSize), and its content scrolls between the title and the two
 *       buttons in the lower corners.</li>
 *   <li>One look is always checked, and its row has a faint glow of the accent behind it, as wide as the dialog. Every
 *       choice and every step of the slider is stored at once and shown in all the samples, so OK only closes the dialog,
 *       as Back does.</li>
 *   <li>It belongs to the list it is opened from (its child FragmentManager), so it goes with the list while the screen of
 *       the place is open and is there again, scrolled to where it was, on the way back.</li>
 * </ul>
 */
public final class PageIndicatorDialog extends DialogFragment {

    static final String TAG = "PageIndicatorDialog";
    /**
     * The strength of the glow behind the chosen row, of 255: a breath of the accent (the owner, 2026-12-23: really
     * subtle). Even, as a fade shows bands.
     */
    static final int GLOW = 0x1E;

    private SharedPreferences prefs;
    private LinearLayout choices;

    static void show(Fragment list) {
        FragmentManager fragments = list.getChildFragmentManager();
        if (fragments.isStateSaved() || fragments.findFragmentByTag(TAG) != null) return;
        new PageIndicatorDialog().showNow(fragments, TAG);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        // The list's own look and text size, as the colour picker takes them
        Context context = requireParentFragment().requireContext();
        return inflater.cloneInContext(context).inflate(R.layout.page_indicator_dialog, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        prefs = PreferenceManager.getDefaultSharedPreferences(requireContext());
        AccentPainter.paint(view);
        DialogText.title(view.findViewById(R.id.page_indicator_title));
        for (int id : new int[] {R.id.page_indicator_message, R.id.page_indicator_size_title,
                R.id.page_indicator_size_value, R.id.page_indicator_position, R.id.page_indicator_ok}) {
            DialogText.body(view.findViewById(id));
        }
        choices = view.findViewById(R.id.page_indicator_choices);
        LayoutInflater inflater = LayoutInflater.from(view.getContext());
        for (PageIndicatorStyle style : PageIndicatorStyle.values()) {
            View row = inflater.inflate(R.layout.page_indicator_choice, choices, false);
            CheckBox check = row.findViewById(R.id.page_indicator_check);
            // The samples of all rows have the same ids: the look comes from what is stored, not from a view's state
            check.setSaveEnabled(false);
            check.setContentDescription(name(style));
            check.setOnClickListener(box -> choose(style));
            row.setOnClickListener(box -> choose(style));
            row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            choices.addView(row);
        }
        bindSize(view.findViewById(R.id.page_indicator_size), view.findViewById(R.id.page_indicator_size_value));
        Button position = view.findViewById(R.id.page_indicator_position);
        // The colour is chosen on that screen, and the way back from it makes this view again
        ColorMark.show(position, PageIndicatorLook.of(view.getContext(), prefs).color);
        position.setOnClickListener(button -> place());
        view.findViewById(R.id.page_indicator_ok).setOnClickListener(button -> dismiss());
        refresh();
    }

    @Override
    public void onStart() {
        super.onStart();
        Window window = requireDialog().getWindow();
        if (window == null) return;
        int[] size = size(requireActivity());
        window.setLayout(size[0], size[1]);
        window.setBackgroundDrawableResource(android.R.color.transparent);
    }

    /**
     * While the screen of the place is open this dialog lives on without its views, which its list's child FragmentManager
     * would keep through this field (the owner's leak report of 2026-12-25).
     */
    @Override
    public void onDestroyView() {
        choices = null;
        super.onDestroyView();
    }

    /** The colour picker's own size on this window (ColorPicker.onStart). */
    static int[] size(Activity activity) {
        int width;
        int height;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowMetrics metrics = activity.getWindowManager().getCurrentWindowMetrics();
            Insets bars = metrics.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.systemBars());
            Rect bounds = metrics.getBounds();
            width = bounds.width() + bars.left + bars.right;
            height = bounds.height() + bars.top + bars.bottom;
        } else {
            DisplayMetrics metrics = new DisplayMetrics();
            activity.getWindowManager().getDefaultDisplay().getRealMetrics(metrics);
            width = metrics.widthPixels;
            height = metrics.heightPixels;
        }
        return SettingsDialogSize.pixels(SettingsDialogSize.Kind.COLOR_PICKER, width, height);
    }

    private String name(PageIndicatorStyle style) {
        String shape = getString(switch (style.shape) {
            case DOT -> R.string.page_indicator_dots;
            case DIAMOND -> R.string.page_indicator_diamonds;
            case SQUARE -> R.string.page_indicator_squares;
            case LINE -> R.string.page_indicator_line;
        });
        if (style.isLine()) return shape;
        return getString(style.currentLarger ? R.string.page_indicator_larger : R.string.page_indicator_smaller, shape);
    }

    private void choose(PageIndicatorStyle style) {
        prefs.edit().putString(Keys.PAGE_INDICATOR_STYLE, style.id).apply();
        refresh();
    }

    private void refresh() {
        if (choices == null) return;
        Context context = choices.getContext();
        PageIndicatorLook look = PageIndicatorLook.of(context, prefs);
        int gray = context.getColor(R.color.gray_medium);
        for (PageIndicatorStyle style : PageIndicatorStyle.values()) {
            View row = choices.getChildAt(style.ordinal());
            CheckBox check = row.findViewById(R.id.page_indicator_check);
            boolean chosen = style == look.style;
            check.setChecked(chosen);
            row.setBackground(chosen ? new ColorDrawable(ColorUtils.setAlphaComponent(ThemeAccent.color(context), GLOW)) : null);
            if (chosen) AccentPainter.paint(check);
            else check.setButtonTintList(ColorStateList.valueOf(gray));
            PageIndicatorSample sample = row.findViewById(R.id.page_indicator_sample);
            sample.show(look.with(style));
        }
    }

    private void bindSize(SeekBar slider, TextView value) {
        slider.setSaveEnabled(false);
        slider.setMax((PageIndicatorGeometry.MAX_SIZE - PageIndicatorGeometry.MIN_SIZE) / PageIndicatorGeometry.SIZE_STEP);
        int size = PageIndicatorLook.of(slider.getContext(), prefs).size;
        slider.setProgress((size - PageIndicatorGeometry.MIN_SIZE) / PageIndicatorGeometry.SIZE_STEP);
        show(slider, value, size);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                int chosen = PageIndicatorGeometry.MIN_SIZE + progress * PageIndicatorGeometry.SIZE_STEP;
                show(bar, value, chosen);
                prefs.edit().putInt(Keys.PAGE_INDICATOR_SIZE, chosen).apply();
                refresh();
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
    }

    private static void show(SeekBar slider, TextView value, int size) {
        String text = size + "%";
        value.setText(text);
        // The slider counts steps; a screen reader is to say the size
        ViewCompat.setStateDescription(slider, text);
    }

    /** The screen of the place over the list; Back from it brings the list and this dialog back. */
    private void place() {
        FragmentManager screens = requireParentFragment().getParentFragmentManager();
        if (screens.isStateSaved() || screens.findFragmentByTag(PageIndicatorEditor.TAG) != null) return;
        screens.beginTransaction()
                .replace(android.R.id.content, new PageIndicatorEditor(), PageIndicatorEditor.TAG)
                .addToBackStack(PageIndicatorEditor.TAG)
                .commit();
    }
}
