package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.PreferenceManager;

import com.android.launcher66.PageIndicatorLook;
import com.android.launcher66.R;
import com.android.launcher66.ThemeAccent;
import com.android.launcher66.colorpicker.ColorPicker;

/**
 * The screen that places the page indicator and gives it its colour, a twin of "Set in-app stats window position"
 * (CreatorAppStats; the owner, 2026-12-23): the same grey screen, controls and gestures, with {@link PageIndicatorCanvas}
 * for the rectangle.
 *
 * <p>What differs: the indicator is as wide as the screen, so the arrows to the left and right are not there, and the
 * button of the colour stands in the place of "Selected". Back leaves by the back stack: the list comes back with the
 * dialog that opened this screen (PageIndicatorDialog).
 */
public final class PageIndicatorEditor extends Fragment {

    static final String TAG = "page_indicator_editor";

    private SharedPreferences prefs;
    private PageIndicatorCanvas canvas;
    /** Held here, as the preferences keep their listeners weakly: the picker's colour is shown as soon as it is stored. */
    private final SharedPreferences.OnSharedPreferenceChangeListener changes = (stored, key) -> {
        if (canvas != null && Keys.PAGE_INDICATOR_COLOR.equals(key)) canvas.reload();
    };

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, @Nullable Bundle state) {
        ActionBar bar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (bar != null) bar.hide();
        prefs = PreferenceManager.getDefaultSharedPreferences(requireContext());
        // Drawn to the launcher's scale: "Settings text size" is not for this screen (SettingsTextScale)
        Context context = SettingsActivity.withoutTextScale(container.getContext());
        LayoutInflater own = inflater.cloneInContext(context);
        View root = own.inflate(R.layout.creator_screen, container, false);
        ConstraintLayout screen = root.findViewById(R.id.creator_screen);
        canvas = new PageIndicatorCanvas(context, prefs, root);
        SettingsActivity.bindCreatorControls(root, canvas);
        StatsArrows.show(root, true);
        // Unseen and not gone: the four arrows share the room and are drawn at one scale
        root.findViewById(R.id.stats_left).setVisibility(View.INVISIBLE);
        root.findViewById(R.id.stats_right).setVisibility(View.INVISIBLE);
        bindColor(own, root.findViewById(R.id.creator_selection));
        screen.addView(canvas, new ConstraintLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void bindColor(LayoutInflater inflater, ViewGroup selection) {
        for (int i = 0; i < selection.getChildCount(); i++) selection.getChildAt(i).setVisibility(View.GONE);
        TextView button = (TextView) inflater.inflate(R.layout.creator_color_button, selection, false);
        int accent = ThemeAccent.color(requireContext());
        button.setBackgroundColor(accent);
        button.setTextColor(ThemeAccent.onButton(accent));
        button.setOnClickListener(view -> pickColor());
        selection.addView(button);
    }

    private void pickColor() {
        FragmentManager fragments = getChildFragmentManager();
        if (fragments.isStateSaved() || ColorPickerTargets.find(fragments, ColorPickerTargets.TAG_PAGE_INDICATOR) != null) {
            return;
        }
        ColorPicker picker = ColorPicker.newBackgroundInstance(PageIndicatorLook.of(requireContext(), prefs).color);
        picker.enableAutoClose();
        ColorPickerTargets.bindPageIndicator(picker, prefs);
        picker.showNow(fragments, ColorPickerTargets.TAG_PAGE_INDICATOR);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        // A picker that came back after a turn of the screen stores its colour as before
        ColorPickerTargets.rebind(getChildFragmentManager(), prefs, requireContext().getApplicationContext());
        prefs.registerOnSharedPreferenceChangeListener(changes);
    }

    @Override
    public void onDestroyView() {
        prefs.unregisterOnSharedPreferenceChangeListener(changes);
        canvas = null;
        super.onDestroyView();
    }
}
