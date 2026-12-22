package com.android.launcher66;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.PorterDuff;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.AbsSeekBar;
import android.widget.CheckedTextView;
import android.widget.CompoundButton;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.widget.CompoundButtonCompat;
import androidx.recyclerview.widget.RecyclerView;

/**
 * Colours a tree of views with the one accent colour of the settings ({@link ThemeAccent}).
 *
 * <p>The rules (the owner, 2026-11-25, D-86):
 * <ul>
 *   <li>What the layouts and the themes colour with the default accent ({@code R.color.colorAccent}) is coloured with
 *       the chosen one: a text in that colour, a progress or a thumb tinted with it, a background or a drawable
 *       (also inside a layer list) that is that colour, a view tagged {@code @string/tag_accent}. The colour a view
 *       was painted with is kept in it ({@code R.id.accent_painted}, separately {@code R.id.accent_text} for labels),
 *       so that a later change finds what the
 *       last one painted: a colour counts as the accent when it is the default or the last painted one.</li>
 *   <li>Every switch of the settings is in the accent ({@link #paintSwitch}): the thumb when on, a lighter tone of
 *       it, half transparent, for the track; off, a light grey thumb on a grey track. Check boxes and radio buttons
 *       have the mark in the accent when checked.</li>
 *   <li>The colour is the user's only with the creator on ({@link ThemeAccent#color}); with "Stock layout" the
 *       default comes back.</li>
 * </ul>
 * Painting is a walk over the views with a few compares; it is done when a row of a list is attached, when a
 * dialog is shown and when the colour changes. Main thread only.
 */
public final class AccentPainter {

    private static final int DEFAULT = ThemeAccent.DEFAULT;

    private AccentPainter() {
    }

    /** Paints the views under {@code root} with the accent now. */
    public static void paint(View root) {
        if (root != null) {
            paint(root, ThemeAccent.color(root.getContext()));
        }
    }

    /** Paints the views under {@code root} with this colour. */
    public static void paint(View root, int accent) {
        if (root == null) {
            return;
        }
        paint(root, accent, false);
    }

    private static void paint(View root, int accent, boolean parentFilled) {
        boolean filled = paintOne(root, accent);
        // Page labels, numbers and toast text sit inside the coloured container.
        if (!filled && parentFilled) {
            Drawable background = root.getBackground();
            filled = background == null || background instanceof ColorDrawable solid
                    && (solid.getColor() >>> 24) == 0;
        }
        if (filled && root instanceof TextView text) {
            text.setTextColor(ThemeAccent.onButton(accent));
        } else if (filled && root instanceof android.widget.ImageView image) {
            image.setImageTintList(ColorStateList.valueOf(ThemeAccent.onButton(accent)));
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                paint(group.getChildAt(i), accent, filled);
            }
        }
    }

    /**
     * Keeps the rows of a list painted: every row that comes onto the list is painted when it is attached (the
     * settings' lists bind their rows before they attach them), and the rows there now are painted at once.
     */
    public static void attach(final RecyclerView list) {
        if (list == null) {
            return;
        }
        list.addOnChildAttachStateChangeListener(new RecyclerView.OnChildAttachStateChangeListener() {
            @Override
            public void onChildViewAttachedToWindow(View view) {
                paint(view);
            }

            @Override
            public void onChildViewDetachedFromWindow(View view) {
            }
        });
        repaint(list);
    }

    /** The colour changed: the rows of the list are painted again, those off the screen when they come. */
    public static void repaint(RecyclerView list) {
        if (list == null) {
            return;
        }
        // A full rebind can reset titles and reuse the same attached holders. Update the
        // actual controls synchronously, including while the picker is closing.
        int accent = ThemeAccent.color(list.getContext());
        for (int i = 0; i < list.getChildCount(); i++) {
            paint(list.getChildAt(i), accent);
        }
    }

    /** A heading or action whose theme may supply a state list instead of the default blue. */
    public static void paintText(TextView text) {
        paintText(text, ThemeAccent.color(text.getContext()));
    }

    private static void paintText(TextView text, int accent) {
        text.setTextColor(accent);
        text.setTag(R.id.accent_text, accent);
    }

    /** A button fill created when a preference is sized, possibly after its first paint. */
    public static final class AccentFill extends GradientDrawable {
        public AccentFill(int accent) {
            setColor(accent);
        }
    }

    /** Paint a dialog without taking over its maker's show listener. */
    public static void watch(Dialog dialog) {
        Window window = dialog == null ? null : dialog.getWindow();
        if (window == null) {
            return;
        }
        final View decor = window.getDecorView();
        ListView list = dialog instanceof AlertDialog alert ? alert.getListView() : null;
        if (list != null) {
            // Choice rows are created during layout, including new ones on scroll.
            list.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
                @Override public void onChildViewAdded(View parent, View child) {
                    paint(child);
                }

                @Override public void onChildViewRemoved(View parent, View child) {}
            });
        }
        if (decor.isAttachedToWindow()) {
            paint(decor);
            return;
        }
        decor.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                paint(decor);
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
            }
        });
    }

    // ------------------------------------------------------------------ one view

    /** The colour this view was last painted with, 0 if never. */
    private static int last(View view, int key) {
        Object tag = view.getTag(key);
        return tag instanceof Integer ? (Integer) tag : 0;
    }

    private static boolean tagged(View view) {
        return "accent".equals(view.getTag());
    }

    /** Whether a colour is the accent as it was last painted on this view, or the default. */
    private static boolean isAccent(int color, int last) {
        return color == DEFAULT || (last != 0 && color == last);
    }

    private static boolean isAccent(ColorStateList list, int last) {
        return list != null && isAccent(list.getDefaultColor(), last);
    }

    private static boolean paintOne(View view, int accent) {
        boolean filled = false;
        int last = last(view, R.id.accent_painted);
        boolean tagged = tagged(view);
        boolean painted = false;

        if (view instanceof TextView) {
            TextView text = (TextView) view;
            if (tagged || isAccent(text.getCurrentTextColor(), last(view, R.id.accent_text))) {
                paintText(text, accent);
            }
        }

        if (view instanceof SwitchCompat) {
            paintSwitch((SwitchCompat) view, accent);
            painted = true;
        } else if (view instanceof CheckedTextView choice) {
            choice.setCheckMarkTintList(marks(choice.getContext(), accent));
            painted = true;
        } else if (view instanceof CompoundButton) {
            CompoundButton button = (CompoundButton) view;
            // A check box or a radio button has no tint of its own, the theme gives it its colours: the mark of one
            // that is checked is the accent
            CompoundButtonCompat.setButtonTintList(button, marks(button.getContext(), accent));
            painted = true;
        }

        if (view instanceof AbsSeekBar) {
            AbsSeekBar seek = (AbsSeekBar) view;
            if (tagged || isAccent(seek.getProgressTintList(), last)) {
                seek.setProgressTintList(ColorStateList.valueOf(accent));
                seek.setProgressTintMode(PorterDuff.Mode.SRC_IN);
                painted = true;
            }
            Drawable thumb = seek.getThumb();
            if (thumb != null && (tagged || isAccent(seek.getThumbTintList(), last) || recolor(thumb, accent, last))) {
                if (isAccent(seek.getThumbTintList(), last) || (tagged && !recolor(thumb, accent, last))) {
                    seek.setThumbTintList(ColorStateList.valueOf(accent));
                    seek.setThumbTintMode(PorterDuff.Mode.SRC_IN);
                }
                painted = true;
            }
        } else if (view instanceof ProgressBar) {
            ProgressBar bar = (ProgressBar) view;
            if (tagged || isAccent(bar.getProgressTintList(), last) || isAccent(bar.getIndeterminateTintList(), last)) {
                bar.setProgressTintList(ColorStateList.valueOf(accent));
                bar.setIndeterminateTintList(ColorStateList.valueOf(accent));
                painted = true;
            }
        }

        ColorStateList backgroundTint = ViewCompat.getBackgroundTintList(view);
        if (isAccent(backgroundTint, last)) {
            ViewCompat.setBackgroundTintList(view, ColorStateList.valueOf(accent));
            // An EditText tint normally paints its underline.
            filled = !(view instanceof android.widget.EditText);
            painted = true;
        }
        Drawable background = view.getBackground();
        if (background != null) {
            if (background instanceof ColorDrawable && (tagged || isAccent(((ColorDrawable) background).getColor(), last))) {
                view.setBackgroundColor(accent);
                filled = painted = true;
            } else if (!(background instanceof ColorDrawable) && recolor(background, accent, last)) {
                filled = painted = true;
            } else if (tagged && !(view instanceof TextView) && backgroundTint == null
                    && !(background instanceof ColorDrawable)) {
                ViewCompat.setBackgroundTintList(view, ColorStateList.valueOf(accent));
                painted = true;
            }
        }

        if (painted) {
            view.setTag(R.id.accent_painted, accent);
            view.invalidate();
        }
        return filled;
    }

    /**
     * Gives the plain fills of the accent inside a drawable (a shape, a layer list of shapes) the new colour; whether it
     * found any. The fills of other colours (a transparent one in the same layer list) stay.
     */
    static boolean recolor(Drawable drawable, int accent, int last) {
        if (drawable instanceof LayerDrawable) {
            LayerDrawable layers = (LayerDrawable) drawable;
            boolean any = false;
            for (int i = 0; i < layers.getNumberOfLayers(); i++) {
                if (layers.getId(i) != android.R.id.mask) any |= recolor(layers.getDrawable(i), accent, last);
            }
            return any;
        }
        if (drawable instanceof GradientDrawable) {
            GradientDrawable shape = (GradientDrawable) drawable;
            ColorStateList fill = shape.getColor();
            if (shape instanceof AccentFill || (fill != null && isAccent(fill.getDefaultColor(), last))) {
                ((GradientDrawable) shape.mutate()).setColor(accent);
                return true;
            }
            return false;
        }
        if (drawable instanceof ColorDrawable && isAccent(((ColorDrawable) drawable).getColor(), last)) {
            ((ColorDrawable) drawable.mutate()).setColor(accent);
            return true;
        }
        return false;
    }

    /** Checked in the accent, otherwise the colour the theme gives an unchecked control. */
    private static ColorStateList marks(Context context, int accent) {
        TypedValue normal = new TypedValue();
        int unchecked = 0xff808080;
        if (context.getTheme().resolveAttribute(androidx.appcompat.R.attr.colorControlNormal, normal, true)) {
            unchecked = normal.resourceId != 0 ? ContextCompat.getColor(context, normal.resourceId) : normal.data;
        }
        return new ColorStateList(
                new int[][] {new int[] {android.R.attr.state_checked}, new int[0]},
                new int[] {accent, unchecked});
    }

    // ------------------------------------------------------------------ switches (C2)

    /** The thumb of a switch that is off: a light grey. */
    static final int THUMB_OFF = 0xffececec;
    /** The track of a switch that is off: grey, translucent. */
    static final int TRACK_OFF = ThemeAccent.withAlpha(0xff808080, 0x60);
    /** The alpha of the track of a switch that is on, the accent made lighter. */
    static final int TRACK_ON_ALPHA = 0x80;

    /** The tints of a switch for an accent: {thumb on, thumb off, track on, track off}. */
    static int[] switchColors(int accent) {
        return new int[] {accent, THUMB_OFF, ThemeAccent.withAlpha(ThemeAccent.lighter(accent), TRACK_ON_ALPHA),
                TRACK_OFF};
    }

    /** Colours one switch: on in the accent, off grey. */
    public static void paintSwitch(SwitchCompat view, int accent) {
        int[] c = switchColors(accent);
        int[][] states = {new int[] {android.R.attr.state_checked}, new int[0]};
        view.setThumbTintList(new ColorStateList(states, new int[] {c[0], c[1]}));
        view.setThumbTintMode(PorterDuff.Mode.SRC_IN);
        view.setTrackTintList(new ColorStateList(states, new int[] {c[2], c[3]}));
        view.setTrackTintMode(PorterDuff.Mode.SRC_IN);
    }
}
