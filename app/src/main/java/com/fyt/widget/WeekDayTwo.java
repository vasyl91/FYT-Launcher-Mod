package com.fyt.widget;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.VisibleForTesting;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.preference.PreferenceManager;

import com.android.launcher66.LauncherApplication;
import com.android.launcher66.settings.Keys;
import com.syu.widget.util.TimeUtil;

/**
 * The week day of the widget bar (next to {@link DateTwo}). TimeUpdateReceiver calls {@link #setDateTwo()} every
 * minute, also for hours while another app is in front and the launcher draws nothing.
 *
 * <p>Rules (round 32, the launcher slowing down after hours): the view registers nothing per call. There is one fit
 * runnable, taken off the queue before it is posted again, so any number of calls between two frames gives one fit;
 * no {@code OnPreDrawListener} is used (one per call used to pile up while nothing was drawn and then ran a fit on
 * every frame for good). The text is set only when it changes, and a fit is scheduled only for a new text or a parent
 * of another size. The parent's layout listener is the one listener, added on attach and removed on detach together
 * with the runnable and the preference listener. The parent's size does not follow the text (the bar layouts give it
 * 0dp and constraints), so a fit cannot set off another one.
 *
 * <p>The size is the largest whose layout fits this view's share of the parent height ('Large text' gives a larger
 * share), searched by {@link TextSizeSearch} in the parent's width (see {@link #getAvailableTextWidth}).
 */
public class WeekDayTwo extends AppCompatTextView implements SharedPreferences.OnSharedPreferenceChangeListener {
    /** Parent size changes up to this many px are layout noise, not a reason to refit. */
    private static final int REFIT_TOLERANCE_PX = 2;
    /** Floor for the text size: the week day can never end up invisible. */
    private static final float MIN_TEXT_SP = 8f;

    private static WeekDayTwo mWeekDayTwo;
    private final Context mContext;
    private SharedPreferences mPrefs;
    private int mDefaultTextColor;

    /** Parent the layout listener is registered on; null while detached. */
    private View mObservedParent;
    /** Parent size the current text size was fitted to; -1 = not fitted yet. */
    private int mFittedParentWidth = -1;
    private int mFittedParentHeight = -1;
    /** Fits done, for the test that one fit follows any number of calls. */
    private int mFits;

    private final Runnable mFitRunnable = this::fitTextSize;

    private final View.OnLayoutChangeListener mParentLayoutListener =
            (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if (parentChanged(right - left, bottom - top)) {
                    // Posted, not run from inside the layout pass: a new text size requests another layout.
                    scheduleFit();
                }
            };

    public WeekDayTwo(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        this.mContext = context;
        init();
    }

    public static WeekDayTwo getWeekDayTwo() {
        return mWeekDayTwo;
    }

    public WeekDayTwo(Context context, AttributeSet attrs) {
        super(context, attrs);
        this.mContext = context;
        init();
    }

    public WeekDayTwo(Context context) {
        super(context);
        this.mContext = context;
        init();
    }

    void init() {
        mWeekDayTwo = this;
        mPrefs = PreferenceManager.getDefaultSharedPreferences(LauncherApplication.sApp);
        // Store the default text color for later use
        mDefaultTextColor = getCurrentTextColor();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // Register preference change listener
        mPrefs.registerOnSharedPreferenceChangeListener(this);
        observeParent();
        // A fresh fit for every attach: the parent may have another size by now.
        mFittedParentWidth = -1;
        mFittedParentHeight = -1;
        setDateTwo();
        updateTextColor();
        scheduleFit();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(mFitRunnable);
        stopObservingParent();

        // Unregister preference change listener
        mPrefs.unregisterOnSharedPreferenceChangeListener(this);

        // Clear static reference to prevent context leaks
        if (mWeekDayTwo == this) {
            mWeekDayTwo = null;
        }

        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == View.VISIBLE) {
            // Back on the screen: refit if the last fit is missing or the parent has changed since.
            verifyFit();
        }
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (Keys.BAR_TINT_COLOR.equals(key)) {
            updateTextColor();
        }
    }

    private void updateTextColor() {
        int blackTintWidgets = com.android.launcher66.WidgetStyler.barTint(mPrefs);
        // The chosen colour, or the colour the view had (ViewTint remembers it)
        com.android.launcher66.ViewTint.tintText(this, blackTintWidgets);
    }

    /**
     * Sets today's week day. Called on attach and by TimeUpdateReceiver every minute, so it only touches the text when
     * the day has changed and otherwise just checks the fit.
     */
    public void setDateTwo() {
        String weekDay = TimeUtil.getWeekDay(this.mContext);
        String text = weekDay.length() <= 3 ? weekDay : weekDay.substring(0, 3);

        if (!TextUtils.equals(getText(), text)) {
            setText(text);
            // Another text may need another size.
            mFittedParentWidth = -1;
            mFittedParentHeight = -1;
            scheduleFit();
        } else {
            verifyFit();
        }
    }

    /** Refits if the text was never fitted or the parent size has changed since. Cheap otherwise. */
    private void verifyFit() {
        View parent = mObservedParent;
        if (parent != null && parentChanged(parent.getWidth(), parent.getHeight())) {
            scheduleFit();
        }
    }

    private boolean parentChanged(int parentWidth, int parentHeight) {
        if (parentWidth <= 0 || parentHeight <= 0) {
            return false;
        }
        return mFittedParentWidth < 0 || mFittedParentHeight < 0
                || Math.abs(parentWidth - mFittedParentWidth) > REFIT_TOLERANCE_PX
                || Math.abs(parentHeight - mFittedParentHeight) > REFIT_TOLERANCE_PX;
    }

    private void scheduleFit() {
        if (!isAttachedToWindow()) {
            return; // onAttachedToWindow() schedules the fit
        }
        removeCallbacks(mFitRunnable);
        post(mFitRunnable);
    }

    private void observeParent() {
        View parent = getParent() instanceof View ? (View) getParent() : null;
        if (parent == mObservedParent) {
            return;
        }
        stopObservingParent();
        if (parent != null) {
            parent.addOnLayoutChangeListener(mParentLayoutListener);
            mObservedParent = parent;
        }
    }

    private void stopObservingParent() {
        if (mObservedParent != null) {
            mObservedParent.removeOnLayoutChangeListener(mParentLayoutListener);
            mObservedParent = null;
        }
    }

    @VisibleForTesting
    int fitsDone() {
        return mFits;
    }

    /**
     * Fits the text into this view's share of the parent height. Leaves the fit pending while the parent has no real
     * size yet: the parent's layout listener runs it again as soon as it has one.
     */
    private void fitTextSize() {
        final View parent = mObservedParent;
        if (parent == null || !isAttachedToWindow()) {
            return;
        }
        final int parentWidth = parent.getWidth();
        final int parentHeight = parent.getHeight();
        if (parentWidth <= 0 || parentHeight <= 0) {
            ensureVisibleTextSize();
            return;
        }

        // Count TextViews in parent
        int textViewCount = 0;
        if (parent instanceof ViewGroup) {
            ViewGroup parentGroup = (ViewGroup) parent;
            for (int i = 0; i < parentGroup.getChildCount(); i++) {
                if (parentGroup.getChildAt(i) instanceof TextView) {
                    textViewCount++;
                }
            }
        }
        if (textViewCount == 0) {
            return;
        }
        mFits++;
        String text = getText().toString();

        // Calculate target height for this TextView
        // 'Large text' of the widget bar: the same text, as large as the room allows
        float targetSize = mPrefs.getBoolean(Keys.WIDGET_BAR_LARGE_TEXT, false) ? 0.8f : 0.55f;
        int targetHeight = (int)((parentHeight / textViewCount) * targetSize);

        // Set max height to prevent overflow
        if (getMaxHeight() != targetHeight) {
            setMaxHeight(targetHeight);
        }

        DisplayMetrics dm = getResources().getDisplayMetrics();
        // Prepare density-based upper bound (in SP) so we don't pick absurdly large fonts
        float scaledDensity = dm.scaledDensity;
        float maxSpFromHeight = Math.max(MIN_TEXT_SP, targetHeight / Math.max(1f, scaledDensity));
        maxSpFromHeight = maxSpFromHeight * 0.9f;

        float maxSize = Math.min(500f, maxSpFromHeight);
        float startSize = Math.max(MIN_TEXT_SP, Math.min(getTextSize() / scaledDensity, maxSize));
        TextPaint paint = new TextPaint(getPaint());
        int width = getAvailableTextWidth(parentWidth);
        final float finalBestSize = TextSizeSearch.largest(MIN_TEXT_SP, maxSize, startSize, targetHeight, sp -> {
            paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, dm));
            return new StaticLayout(text, paint, width, Layout.Alignment.ALIGN_NORMAL, 1.0f, 0.0f, false).getHeight();
        }, MIN_TEXT_SP);
        final float finalBestPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, finalBestSize, dm);
        if (Math.abs(getTextSize() - finalBestPx) > 0.5f) {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, finalBestSize);
        }
        mFittedParentWidth = parentWidth;
        mFittedParentHeight = parentHeight;
    }

    /**
     * Width the text may use. The bar layouts give the week day a wrap_content width, which follows the text size:
     * a search within it could only keep the text as small as it already was (on the 7862 a first fit in a transient
     * parent left it small for good). The parent's width is the real limit then, as in {@link DateTwo}.
     */
    private int getAvailableTextWidth(int parentWidth) {
        int horizontalPadding = getPaddingLeft() + getPaddingRight();
        ViewGroup.LayoutParams lp = getLayoutParams();
        boolean wrapsWidth = lp != null && lp.width == ViewGroup.LayoutParams.WRAP_CONTENT;
        int width = wrapsWidth ? 0 : getWidth() - horizontalPadding;
        if (width <= 0) {
            width = parentWidth - horizontalPadding;
        }
        if (width <= 0) {
            width = getResources().getDisplayMetrics().widthPixels / 3;
        }
        return width;
    }

    /**
     * Until the first fit the text keeps its XML size (0sp for the bar texts). While the parent has no size it is
     * raised to MIN_TEXT_SP, so the week day stays on the screen even if a real layout never comes.
     */
    private void ensureVisibleTextSize() {
        float minPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, MIN_TEXT_SP,
                getResources().getDisplayMetrics());
        if (getTextSize() < minPx - 0.5f) {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, MIN_TEXT_SP);
        }
    }
}
