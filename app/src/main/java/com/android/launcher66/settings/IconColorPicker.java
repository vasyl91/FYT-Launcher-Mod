package com.android.launcher66.settings;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;

import androidx.constraintlayout.widget.ConstraintLayout;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.IconColors;
import com.android.launcher66.IconStyle;
import com.android.launcher66.R;
import com.android.launcher66.colorpicker.ColorPicker;

import java.util.Collections;
import java.util.List;

/**
 * One picker, two layers. Only Select commits the pair to the page that opened it: a pack's own colours, those of the apps
 * a pack does not have (LayoutSettings), or those of one icon (ShortcutEditor).
 */
public final class IconColorPicker extends ColorPicker {
    public static final String TAG = "IconColorPicker";

    /** The fragment the picker stands on, also after a turn of the screen. */
    public interface Page {
        /** Calls {@link #showSamples} with the icons to try the colours on, now or once they are loaded. */
        void bindIconSamples(IconColorPicker picker);

        void saveIconColors(String id, IconColors colors);
    }

    private IconColors colors;
    private boolean background;
    private LinearLayout samples;
    private List<Drawable> pictures = Collections.emptyList();

    /** @param id which colours these are, for the page: {@link #storeKey} gives it back */
    public static IconColorPicker create(String pack, IconColors initial) {
        IconColorPicker picker = new IconColorPicker();
        picker.storesUnder(pack, null);
        picker.requireArguments().putInt("ink", initial.ink());
        picker.requireArguments().putInt("paper", initial.paper());
        return picker;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Bundle draft = state == null ? requireArguments() : state;
        colors = new IconColors(draft.getInt("ink"), draft.getInt("paper"));
        background = draft.getBoolean("background");
        setAllowDefault(true);
    }

    @Override public void onViewCreated(View view, Bundle state) {
        setColor(background ? colors.paper() : colors.ink());
        super.onViewCreated(view, state);
        Context context = view.getContext();
        boolean landscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        // Use the picker's swatch area, leaving a strip of the current colour below the examples.
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundResource(R.drawable.settings_dialog_panel);
        ConstraintLayout.LayoutParams area = new ConstraintLayout.LayoutParams(0, 0);
        area.leftToLeft = area.rightToRight = area.topToTop = area.bottomToBottom = R.id.colorView;
        area.bottomMargin = dp(6);
        ((ConstraintLayout) view).addView(panel, area);
        samples = new LinearLayout(context);
        samples.setGravity(Gravity.CENTER);
        samples.setId(R.id.icon_pack_samples);
        samples.setOrientation(landscape ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        panel.addView(samples, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        samples.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> sizeSamples());

        LinearLayout layers = new LinearLayout(context);
        layers.setOrientation(landscape ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        RadioButton ink = layer(layers, R.string.icon_foreground_color, landscape);
        RadioButton paper = layer(layers, R.string.popup_background, landscape);
        ink.setChecked(!background);
        paper.setChecked(background);
        View.OnClickListener change = button -> {
            background = button == paper;
            ink.setChecked(!background);
            paper.setChecked(background);
            setColor(background ? colors.paper() : colors.ink());
            initUi();
        };
        ink.setOnClickListener(change);
        paper.setOnClickListener(change);
        AccentPainter.paint(layers);
        panel.addView(layers);

        Page page = (Page) requireParentFragment();
        enablePreview(color -> {
            colors = background ? new IconColors(colors.ink(), color) : new IconColors(color, colors.paper());
            colors.updateSamples(pictures);
        });
        setDefaultCallback(() -> {
            colors = IconColors.defaults(context);
            setColor(background ? colors.paper() : colors.ink());
            initUi();
            colors.updateSamples(pictures);
        });
        setCallback(color -> {
            page.saveIconColors(storeKey(), colors);
            dismiss();
        });
        page.bindIconSamples(this);
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private RadioButton layer(LinearLayout layers, int title, boolean landscape) {
        RadioButton button = new RadioButton(layers.getContext());
        button.setText(title);
        button.setTextColor(Color.WHITE);
        button.setMinHeight(dp(48));
        DialogText.body(button);
        layers.addView(button, new LinearLayout.LayoutParams(landscape ? MATCH_PARENT : 0, WRAP_CONTENT, landscape ? 0 : 1));
        return button;
    }

    public void showSamples(List<Drawable> originals, String shape) {
        pictures = colors.samples(originals);
        samples.removeAllViews();
        for (Drawable picture : pictures) {
            ImageView icon = new ImageView(samples.getContext());
            icon.setPadding(dp(4), dp(4), dp(4), dp(4));
            InlineChoice.showSample(icon, IconStyle.liveSample(picture, shape));
            samples.addView(icon, dp(64), dp(64));
        }
        sizeSamples();
    }

    private void sizeSamples() {
        int count = samples.getChildCount();
        if (count == 0) return;
        boolean vertical = samples.getOrientation() == LinearLayout.VERTICAL;
        int side = Math.min(dp(72), Math.min(samples.getWidth() / (vertical ? 1 : count),
                samples.getHeight() / (vertical ? count : 1)));
        for (int i = 0; i < count; i++) {
            View icon = samples.getChildAt(i);
            if (icon.getLayoutParams().width != side) icon.setLayoutParams(new LinearLayout.LayoutParams(side, side));
        }
    }

    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("ink", colors.ink());
        state.putInt("paper", colors.paper());
        state.putBoolean("background", background);
    }

    @Override public void onDestroyView() {
        pictures = Collections.emptyList();
        samples = null;
        super.onDestroyView();
    }
}
