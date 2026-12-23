package com.android.launcher66;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.core.content.ContextCompat;

import com.android.launcher66.settings.SettingsDialogs;

/**
 * The search field of the app drawer (and of the widget list): at the top of the drawer's content, always in view whatever the
 * list has scrolled to, in rounded colours of the settings with a magnifying glass on its left. The keyboard comes only
 * when the field is touched (it takes the focus no sooner), and the filter follows every change of the text
 * ({@link AppSearch}). Closing the drawer clears it ({@link #clear}). Main thread.
 */
public final class AppSearchBar extends FrameLayout {

    /** Told every change of the text. */
    public interface Listener {
        void onQuery(String query);
    }

    private final EditText mField;
    private Listener mListener;
    private boolean mSilent;

    public AppSearchBar(Context context) {
        this(context, null);
    }

    /**
     * The measure of the drawer's top on this screen (DrawerTopGeometry): from the display's real size, the same in both
     * orientations, or a unit of one dp when it is not known.
     */
    static DrawerTopGeometry topGeometry(Context context) {
        android.util.DisplayMetrics dm = context.getResources().getDisplayMetrics();
        android.graphics.Point real = LauncherApplication.getRealScreenSize();
        int width = real.x > 0 && real.y > 0 ? real.x : dm.widthPixels;
        int height = real.x > 0 && real.y > 0 ? real.y : dm.heightPixels;
        return DrawerTopGeometry.of(width, height, dm.density);
    }

    public AppSearchBar(Context context, AttributeSet attrs) {
        super(context, attrs);
        float density = context.getResources().getDisplayMetrics().density;
        // Every size in the units of the drawer's top: as on the A55 on every screen (the owner, 2026-12-02)
        DrawerTopGeometry top = topGeometry(context);
        int pad = top.gap();
        setPadding(top.px(16f), pad, top.px(16f), pad);
        GradientDrawable background = new GradientDrawable();
        background.setColor(ContextCompat.getColor(context, R.color.dark_surface));
        background.setStroke(Math.max(1, Math.round(density)), ContextCompat.getColor(context, R.color.gray_medium));
        background.setCornerRadius(top.box() / 2f);
        FrameLayout box = new FrameLayout(context);
        box.setBackground(background);
        addView(box, new LayoutParams(LayoutParams.MATCH_PARENT, top.box()));

        ImageView glass = new ImageView(context);
        glass.setImageResource(R.drawable.ic_search);
        glass.setColorFilter(ContextCompat.getColor(context, R.color.gray_medium));
        LayoutParams glassParams = new LayoutParams(top.px(DrawerTopGeometry.BOX / 2f),
                top.px(DrawerTopGeometry.BOX / 2f), Gravity.CENTER_VERTICAL | Gravity.START);
        glassParams.setMarginStart(top.px(14f));
        box.addView(glass, glassParams);

        mField = new EditText(context);
        mField.setBackground(null);
        mField.setSingleLine(true);
        mField.setHint(R.string.search_apps_hint);
        mField.setHintTextColor(ContextCompat.getColor(context, R.color.gray_medium));
        mField.setTextColor(Color.WHITE);
        mField.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                top.textPx(context.getResources().getConfiguration().fontScale));
        mField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        mField.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        // No focus, and so no keyboard, until the field is touched
        mField.setFocusableInTouchMode(false);
        mField.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                mField.setFocusableInTouchMode(true);
                mField.requestFocus();
                InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.showSoftInput(mField, InputMethodManager.SHOW_IMPLICIT);
                }
            }
            return false;
        });
        mField.setOnEditorActionListener((v, actionId, event) -> {
            hideKeyboard();
            return true;
        });
        mField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (!mSilent && mListener != null) {
                    mListener.onQuery(s.toString());
                }
            }
        });
        LayoutParams fieldParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
        fieldParams.setMarginStart(top.px(46f));
        fieldParams.setMarginEnd(top.px(14f));
        box.addView(mField, fieldParams);
    }

    /** The app selection screen uses the settings' cursor and text selection colours. */
    public void applySettingsTheme() {
        SettingsDialogs.styleField(mField);
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    /** The hint of the field: applications, widgets or shortcuts. */
    public void setHint(int resource) {
        mField.setHint(resource);
    }

    public String query() {
        return mField.getText().toString();
    }

    /** Empties the field (without telling the listener twice) and takes the keyboard away. */
    void clear() {
        if (mField.getText().length() > 0) {
            mField.setText("");
        }
        hideKeyboard();
        mField.setFocusableInTouchMode(false);
        mField.clearFocus();
    }

    /** Restores the query without opening the keyboard. */
    public void type(String text) {
        mField.setText(text);
    }

    public void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(mField.getWindowToken(), 0);
        }
    }
}
