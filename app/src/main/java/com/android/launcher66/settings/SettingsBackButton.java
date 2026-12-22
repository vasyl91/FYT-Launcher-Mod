package com.android.launcher66.settings;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;

import androidx.activity.ComponentActivity;
import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.R;
import com.android.launcher66.ThemeAccent;

/**
 * The back button at the end of a title bar of the settings, for a hidden status bar (the owner, 2026-12-22). The rules:
 * <ul>
 *   <li>It is there while the user hides the status bar ("Show notification bar" off) and the bar is not on the screen.
 *       It goes when the bar is shown for a while, which lies over the title bar then, and has no place at all while the
 *       bar always stands ({@link SettingsStatusBar#follow}).</li>
 *   <li>It does what the system's back does ({@link #back}): it closes the keyboard first, then asks the page, whose own
 *       steps back and questions count as ever.</li>
 *   <li>It has the look of "ADJUST" and "PAGE": a fill of the global colour with an arrow that is white, or black on a
 *       really light colour ({@link ThemeAccent#onButton}).</li>
 *   <li>It never makes its title bar higher, so the page does not move when it comes or goes: the box is level with the
 *       title, grows with its text and ends before the edges of the bar. The whole height of the bar takes its touches,
 *       and so does the room beside the box.</li>
 * </ul>
 */
public final class SettingsBackButton extends View {

    /** The text of a title, sp (the style SettingsHeading). */
    private static final float TITLE = 20f;
    /** The height of the box to the title's text. Not a height in sp: from Android 14 a larger number of sp grows less. */
    private static final float BOX = 1.8f;
    /** The width of the box to its height. */
    private static final float WIDE = 1.5f;
    /** The arrow's side to the height of the box. */
    private static final float ARROW = 0.7f;
    /** The least room between the box and the upper and lower edge of the title bar, dp. */
    private static final float EDGE = 2f;
    /** The corner, dp, as on the buttons of the rows; at most half the height. */
    private static final float CORNER = 12f;

    private final GradientDrawable fill;
    private final GradientDrawable mask = new GradientDrawable();
    private final RippleDrawable ripple;
    private final Drawable arrow;
    private final Rect box = new Rect();
    private int arrowColor;

    public SettingsBackButton(Context context, AttributeSet attrs) {
        super(context, attrs);
        fill = new AccentPainter.AccentFill(ThemeAccent.DEFAULT);
        mask.setColor(Color.WHITE);
        ripple = new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), fill, mask);
        arrow = context.getDrawable(R.drawable.ic_settings_back).mutate();
        paint();
        setBackground(ripple);
        setClickable(true);
        setFocusable(true);
    }

    /** Does what the system's back does in this window. */
    static void back(ComponentActivity activity, View view) {
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(view);
        WindowInsetsControllerCompat controller = ViewCompat.getWindowInsetsController(view);
        if (controller != null && insets != null && insets.isVisible(WindowInsetsCompat.Type.ime())) {
            controller.hide(WindowInsetsCompat.Type.ime());
            return;
        }
        activity.getOnBackPressedDispatcher().onBackPressed();
    }

    /**
     * @param hidden  whether the user hides the status bar
     * @param peeking whether the hidden bar is shown for a while now; the title keeps its width meanwhile
     */
    void show(boolean hidden, boolean peeking) {
        paint();
        setVisibility(!hidden ? GONE : peeking ? INVISIBLE : VISIBLE);
    }

    private void paint() {
        int accent = ThemeAccent.color(getContext());
        arrowColor = ThemeAccent.onButton(accent);
        fill.setColor(accent);
        arrow.setTint(arrowColor);
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = Math.round(boxHeight() * WIDE) + getPaddingLeft() + getPaddingRight();
        setMeasuredDimension(resolveSize(width, widthMeasureSpec), getDefaultSize(0, heightMeasureSpec));
    }

    private float boxHeight() {
        return BOX * TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, TITLE, getResources().getDisplayMetrics());
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        float density = getResources().getDisplayMetrics().density;
        float middle = getPaddingTop() + (h - getPaddingTop() - getPaddingBottom()) / 2f;
        float half = Math.max(0, Math.min(boxHeight() / 2, Math.min(middle, h - middle) - EDGE * density));
        box.set(getPaddingLeft(), Math.round(middle - half), w - getPaddingRight(), Math.round(middle + half));
        float corner = Math.min(CORNER * density, half);
        fill.setCornerRadius(corner);
        mask.setCornerRadius(corner);
        for (int i = 0; i < ripple.getNumberOfLayers(); i++) {
            ripple.setLayerInset(i, box.left, box.top, w - box.right, h - box.bottom);
        }
        int side = Math.round(2 * half * ARROW);
        int left = box.centerX() - side / 2;
        int top = box.centerY() - side / 2;
        arrow.setBounds(left, top, left + side, top + side);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        arrow.setLayoutDirection(getLayoutDirection());
        arrow.draw(canvas);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return Button.class.getName();
    }

    /** The painted button within the view, px; the rest only takes touches. */
    Rect box() {
        return box;
    }

    int arrowColor() {
        return arrowColor;
    }
}
