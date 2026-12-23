package com.android.launcher66.settings;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.GestureInput;
import com.android.launcher66.GestureSettings;
import com.android.launcher66.R;

/**
 * What one gesture or the Home button does: the screen a row of "Gestures and input" opens, under the name of the gesture.
 *
 * <p>The rule: a tap on an entry stores it and goes back to the page, after what the entry asks for first
 * ({@link GestureSetup}). Back leaves the choice as it is.
 */
public final class GestureChoiceFragment extends Fragment {

    private static final String INPUT = "input";

    private GestureSetup setup;

    static void open(FragmentManager manager, GestureInput input) {
        GestureChoiceFragment screen = new GestureChoiceFragment();
        Bundle args = new Bundle();
        args.putString(INPUT, input.key);
        screen.setArguments(args);
        manager.beginTransaction().replace(android.R.id.content, screen).addToBackStack(input.key).commit();
    }

    private GestureInput input() {
        return GestureInput.of(requireArguments().getString(INPUT));
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_gesture_choice, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(requireContext());
        GestureInput input = input();
        setup = new GestureSetup(this, prefs);
        ((TextView) view.findViewById(R.id.layout_settings_title)).setText(GestureLooks.name(input));

        RecyclerView actions = view.findViewById(R.id.gesture_actions);
        GestureActionList list = new GestureActionList(prefs, GestureSettings.chosen(prefs, input),
                action -> setup.choose(input, action, this::done), setup::openLockMethod);
        actions.setLayoutManager(new LinearLayoutManager(requireContext()));
        actions.setAdapter(list);
        if (state == null && list.position() >= 0) actions.scrollToPosition(list.position());
        SettingsSystemBars.subpage(this, view);
    }

    private void done() {
        if (isAdded()) getParentFragmentManager().popBackStack();
    }

    @Override
    public void onDestroyView() {
        setup.dismiss();
        super.onDestroyView();
    }
}
