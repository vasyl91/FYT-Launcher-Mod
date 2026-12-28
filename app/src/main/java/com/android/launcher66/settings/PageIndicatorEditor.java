package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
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
 * button of the colour stands in the place of "Selected". The strip of the controls is as high as the home screen's
 * horizontal bar while "Resizable horizontal bar" is on, as in the screen creator (the owner, 2026-12-28); with it off the
 * layout keeps its height. It stays at the bottom, also for a bar at the top. Back leaves by the back stack: the list comes back with the
 * dialog that opened this screen (PageIndicatorDialog).
 *
 * <p>The rule of that way back: nothing of the list is shown before Back is done. The back stack on its own makes the
 * screen below ready as soon as the gesture of Back begins (Android 14 and later), and the dialog in it took the focus of
 * the window, for which the system cancelled the gesture: Back went through only when it was quicker than the dialog (the
 * owner's log, 2026-12-23). A callback without the steps of the gesture ({@link #onAttach}) leaves only the last one.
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
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        requireActivity().getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                FragmentManager fragments = getParentFragmentManager();
                if (!fragments.isStateSaved()) fragments.popBackStack();
            }
        });
    }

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
        if (HorizontalBarDimensions.isResizable(prefs)) {
            HorizontalBarDimensions.applyExactHeight(root.findViewById(R.id.creator_bar),
                    HorizontalBarDimensions.boxBarHeight(context, prefs));
        }
        canvas = new PageIndicatorCanvas(context, prefs, root);
        SettingsActivity.bindCreatorControls(root, canvas);
        StatsArrows.show(root, true);
        // Unseen and not gone: the four arrows share the room and are drawn at one scale
        root.findViewById(R.id.stats_left).setVisibility(View.INVISIBLE);
        root.findViewById(R.id.stats_right).setVisibility(View.INVISIBLE);
        bindColor(own, root.findViewById(R.id.creator_bar));
        screen.addView(canvas, new ConstraintLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void bindColor(LayoutInflater inflater, ViewGroup controls) {
        // Unseen and not gone: the button takes its place by it
        controls.findViewById(R.id.creator_selection).setVisibility(View.INVISIBLE);
        TextView button = (TextView) inflater.inflate(R.layout.creator_color_button, controls, false);
        int accent = ThemeAccent.color(requireContext());
        button.setBackgroundColor(accent);
        button.setTextColor(ThemeAccent.onButton(accent));
        button.setOnClickListener(view -> pickColor());
        controls.addView(button);
    }

    private void pickColor() {
        FragmentManager fragments = getChildFragmentManager();
        if (fragments.isStateSaved() || ColorPickerTargets.find(fragments, ColorPickerTargets.TAG_PAGE_INDICATOR) != null) {
            return;
        }
        ColorPicker picker = ColorPicker.newBackgroundInstance(PageIndicatorLook.of(requireContext(), prefs).color, true);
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
