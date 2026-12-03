package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceManager;

import java.util.List;

/**
 * The views of the item menu ({@code ItemMenu}): its rows, their dividers and the scrolling box they lie in.
 *
 * <p>The rules (the owner, 2026-12-03, round 35):
 * <ul>
 *   <li>An action row has its icon on the left in {@code gray_medium} and its text on the right in white; every text is
 *       bold. The action text is 130 % of the grid icon's label times the font scale ({@link ItemMenuSize}); the icon is
 *       a quarter larger than that text.</li>
 *   <li>The margins are those of the launcher's settings: 16 dp on the sides, 12 dp above and below a row, 16 dp between
 *       the icon and the text.</li>
 *   <li>The actions are parted by a line of one dp in {@code settings_divider}, 90 % of the menu's width and
 *       centred.</li>
 *   <li>The rows scroll in a box with the panel's rounded corners and the menu's scroll bar ({@link MenuScrollbar}).</li>
 * </ul>
 */
final class ItemMenuContent {

    /** What a tap on an action row does. */
    interface Listener {
        void onAction(ItemMenuRows.Action action);
    }

    static final float ACTION_DIVIDER_SHARE = 0.9f;
    static final float ICON_SHARE = 1.25f;

    private ItemMenuContent() {
    }

    /** The label of a grid icon in pixels, never below 12 dp (a broken setting must not hide the menu's texts). */
    static float labelPx(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        float px;
        try {
            px = BubbleTextView.labelTextPx(prefs);
        } catch (RuntimeException e) {
            px = Launcher.textSizeWorkspace;
        }
        float floor = 12f * context.getResources().getDisplayMetrics().density;
        return Math.max(floor, px);
    }

    /** The user's font scale (1 when unknown). */
    static float fontScale(Context context) {
        float scale = context.getResources().getConfiguration().fontScale;
        return scale > 0f ? scale : 1f;
    }

    static int dp(Context context, float dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    /** The rows of the actions, parted by dividers, in a vertical layout. */
    static LinearLayout actions(Context context, List<ItemMenuRows.Action> actions, float textPx,
            Listener listener) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < actions.size(); i++) {
            if (i > 0) {
                column.addView(divider(context, ACTION_DIVIDER_SHARE, Math.max(1, dp(context, 1f)),
                        ContextCompat.getColor(context, R.color.settings_divider)));
            }
            final ItemMenuRows.Action action = actions.get(i);
            column.addView(actionRow(context, action, textPx, v -> listener.onAction(action)));
        }
        return column;
    }

    /** One action: its icon and its text. */
    static View actionRow(Context context, ItemMenuRows.Action action, float textPx, View.OnClickListener click) {
        int icon;
        int text;
        switch (action) {
            case WIDGETS:
                icon = R.drawable.ic_menu_widgets;
                text = R.string.item_menu_widgets;
                break;
            case APP_INFO:
                icon = R.drawable.ic_menu_info;
                text = R.string.item_menu_app_info;
                break;
            default:
                icon = R.drawable.ic_menu_remove;
                text = R.string.item_menu_remove;
                break;
        }
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 16f), dp(context, 12f), dp(context, 16f), dp(context, 12f));
        row.setBackground(pressed());
        row.setClickable(true);
        row.setFocusable(false);
        row.setOnClickListener(click);
        row.setTag(action);

        ImageView image = new ImageView(context);
        image.setImageResource(icon);
        image.setColorFilter(ContextCompat.getColor(context, R.color.gray_medium));
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int side = Math.round(textPx * ICON_SHARE);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(side, side);
        iconParams.setMarginEnd(dp(context, 16f));
        row.addView(image, iconParams);

        TextView label = text(context, context.getString(text), textPx, Color.WHITE);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    /** A bold text of this size in pixels. */
    static TextView text(Context context, CharSequence value, float px, int color) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setIncludeFontPadding(false);
        return view;
    }

    /** A line across a share of the width, centred. */
    static View divider(Context context, float share, int height, int color) {
        Divider divider = new Divider(context, share, color);
        divider.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height));
        return divider;
    }

    /** The touch feedback of a row: a light ripple, as the settings' rows have on a dark background. */
    private static RippleDrawable pressed() {
        return new RippleDrawable(ColorStateList.valueOf(0x33ffffff), null, new ColorDrawable(Color.WHITE));
    }

    /** A centred line across a share of its width. */
    static final class Divider extends View {
        private final Paint mPaint = new Paint();
        final float share;

        Divider(Context context, float share, int color) {
            super(context);
            this.share = share;
            mPaint.setColor(color);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float side = getWidth() * (1f - share) / 2f;
            canvas.drawRect(side, 0f, getWidth() - side, getHeight(), mPaint);
        }
    }

    /** The scrolling box of the menu: clipped to the panel's corners, with the menu's scroll bar. */
    static final class Scroll extends ScrollView {
        private final MenuScrollbar mBar;
        private final float mRadius;

        Scroll(Context context, float radius) {
            super(context);
            mBar = new MenuScrollbar(context);
            mRadius = radius;
            setVerticalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_NEVER);
            setClipToOutline(true);
            setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), mRadius);
                }
            });
        }

        @Override
        public void draw(Canvas canvas) {
            super.draw(canvas);
            int y = getScrollY();
            mBar.draw(canvas, 0f, y + mRadius, getWidth(), y + getHeight() - mRadius, computeVerticalScrollOffset(),
                    computeVerticalScrollRange(), computeVerticalScrollExtent());
        }
    }
}
