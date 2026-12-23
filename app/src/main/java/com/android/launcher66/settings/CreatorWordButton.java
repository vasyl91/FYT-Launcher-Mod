package com.android.launcher66.settings;

import android.content.Context;
import android.graphics.Paint;
import android.text.Layout;
import android.util.AttributeSet;
import android.util.TypedValue;

import androidx.appcompat.widget.AppCompatButton;

/**
 * A button of the creators' controls whose text is made smaller until it lies in the button whole, broken between words
 * only ({@link ButtonTextFit#wordsPx}). The auto size of the platform counts lines and not words: it kept a size at which
 * the last letter of a word went to the next line (the owner's phone, 2026-12-23).
 *
 * <p>For a button whose bounds do not follow from its text. The size of the layout is the largest it takes.
 */
public final class CreatorWordButton extends AppCompatButton {

    private final float wantedPx;

    public CreatorWordButton(Context context, AttributeSet attrs) {
        super(context, attrs);
        wantedPx = getTextSize();
        // Lines are filled word by word, as the arithmetic counts them
        setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
        setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        fit(MeasureSpec.getSize(widthSpec) - getCompoundPaddingLeft() - getCompoundPaddingRight(),
                MeasureSpec.getSize(heightSpec) - getCompoundPaddingTop() - getCompoundPaddingBottom());
        super.onMeasure(widthSpec, heightSpec);
    }

    private void fit(int width, int height) {
        // As it is drawn: the style writes the text of a button in capitals
        CharSequence shown = getText();
        if (getTransformationMethod() != null) shown = getTransformationMethod().getTransformation(shown, this);
        if (shown == null || width <= 0 || height <= 0) return;
        Paint paint = new Paint(getPaint());
        paint.setTextSize(100f);
        Paint.FontMetrics metrics = paint.getFontMetrics();
        String[] words = shown.toString().trim().split("\\s+");
        float[] ratios = new float[words.length];
        for (int i = 0; i < words.length; i++) ratios[i] = paint.measureText(words[i]) / 100f;
        float px = ButtonTextFit.wordsPx(wantedPx, height, (metrics.descent - metrics.ascent) / 100f, width, ratios,
                paint.measureText(" ") / 100f, Math.max(1, getMaxLines()));
        if (px != getTextSize()) setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
    }
}
