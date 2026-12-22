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
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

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
 *   <li>The notifications' section starts with a line of 3 dp across the whole menu, then "Notifications: N" and the
 *       newest notifications, each its title in white and its text in {@code gray_medium} on one line, all at 115 % of
 *       the label times the font scale and parted like the actions. A tap on one opens all of them.</li>
 *   <li>The user's size of the menu multiplies the texts, the icons and the margins ({@link PopupMenuSize}); the lines
 *       of one dp stay.</li>
 * </ul>
 */
final class ItemMenuContent {

    /** What a tap on an action row does. */
    interface Listener {
        void onAction(ItemMenuRows.Action action);
    }

    /** What a tap on a notification of the menu does. */
    interface NotificationListener {
        void onNotification(String key);
    }

    /** The name an app's notification is prefixed with (a folder's rows). */
    interface AppNames {
        CharSequence nameOf(String packageName);
    }

    static final float SECTION_DIVIDER_DP = 3f;

    static final float ACTION_DIVIDER_SHARE = 0.9f;
    static final float ICON_SHARE = 1.25f;

    private ItemMenuContent() {
    }

    /**
     * The label of a grid icon in pixels, never below 12 dp (a broken setting must not hide the menu's texts). Away from
     * FYT units the setting is taken in the reference phone's pixels, as the same share of this screen's shorter side
     * as the row's padding ({@link #dp}); a FYT unit keeps its own density, so there it is the label as the grid draws
     * it ({@link ItemMenuSize#labelPx}), at most what keeps the texts no larger than the settings' own
     * ({@link ItemMenuSize#fytLabelCap}). Either way it is 30 % larger on a 2000 x 1200 screen
     * ({@link ItemMenuSize#screenTextScale}).
     */
    static float labelPx(Context context) {
        float configured = 34f;
        try {
            configured = Float.parseFloat(HomePrefs.of(context).getString("workspace_textSize", "34"));
        } catch (NumberFormatException ignored) {}
        android.graphics.Point screen = com.android.launcher66.settings.HomeWallpaperSource.screenSize(context);
        float screenScale = ItemMenuSize.screenTextScale(screen.x, screen.y);
        if (!ScreenScale.applies()) {
            float density = context.getResources().getDisplayMetrics().density;
            return screenScale * Math.min(ItemMenuSize.labelPx(configured, 1f, density),
                    ItemMenuSize.fytLabelCap(density));
        }
        float share = Math.min(screen.x, screen.y) / (float) ScreenScale.REFERENCE_SHORT_SIDE_PX;
        return screenScale * ItemMenuSize.labelPx(configured, share, ScreenScale.REFERENCE_DENSITY_DPI / 160f * share);
    }

    /** The user's font scale (1 when unknown). */
    static float fontScale(Context context) {
        float scale = context.getResources().getConfiguration().fontScale;
        return scale > 0f ? scale : 1f;
    }

    /**
     * {@code dp} in pixels: a reference-phone dp as the same share of the screen away from FYT units, the unit's own dp
     * on them (ScreenScale.referenceDensity).
     */
    static int dp(Context context, float dp) {
        return Math.round(dp * ScreenScale.referenceDensity(context.getResources()));
    }

    /** The user's size of the menu ({@link PopupMenuSize}). */
    static float menuFactor(Context context) {
        return PopupMenuSize.factor(PopupAppearance.size(context));
    }

    /** {@link #dp} at the user's size of the menu: for the menu's own lengths, not for the notifications' dialog. */
    static int menuDp(Context context, float dp) {
        return dp(context, dp * menuFactor(context));
    }

    /** The size of the menu's text of this share of the label, with the font scale and the user's size of the menu. */
    static float menuTextPx(Context context, float share) {
        return ItemMenuSize.textPx(labelPx(context), share, fontScale(context)) * menuFactor(context);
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

    /**
     * Adds the notifications' section under the actions: the thick line, the header with the number and the previews.
     *
     * @param fallbackTitle the title of a notification that has neither a title nor a text (the item's name)
     */
    static void addNotifications(LinearLayout column, int count, java.util.List<AppNotifications.Row> previews,
            float textPx, CharSequence fallbackTitle, AppNames appNames, NotificationListener listener) {
        Context context = column.getContext();
        int divider = ContextCompat.getColor(context, R.color.settings_divider);
        column.addView(divider(context, 1f, Math.max(1, menuDp(context, SECTION_DIVIDER_DP)), divider));
        TextView header = text(context, context.getString(R.string.item_menu_notifications, count), textPx,
                Color.WHITE);
        header.setPadding(menuDp(context, 16f), menuDp(context, 12f), menuDp(context, 16f), menuDp(context, 12f));
        header.setSingleLine(true);
        header.setTag(SECTION_HEADER);
        column.addView(header);
        for (AppNotifications.Row row : previews) {
            column.addView(divider(context, ACTION_DIVIDER_SHARE, Math.max(1, dp(context, 1f)), divider));
            column.addView(notificationRow(context, row, textPx, fallbackTitle, appNames,
                    v -> listener.onNotification(row.key)));
        }
    }

    /** The tag of the section's header (a test finds it). */
    static final String SECTION_HEADER = "notifications";

    /** One notification of the menu: its title and, under it, its text on one line. */
    static View notificationRow(Context context, AppNotifications.Row row, float textPx, CharSequence fallbackTitle,
            AppNames appNames, View.OnClickListener click) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(menuDp(context, 16f), menuDp(context, 12f), menuDp(context, 16f), menuDp(context, 12f));
        box.setBackground(pressed());
        box.setClickable(true);
        box.setFocusable(false);
        box.setOnClickListener(click);
        box.setTag(row.key);
        CharSequence title = row.text.title;
        CharSequence body = row.text.text;
        CharSequence app = appNames != null ? appNames.nameOf(row.packageName) : null;
        if (app != null && app.length() > 0) {
            // a folder's row: "App: title", or just "App" when the notification has no title
            title = title.length() > 0 ? app + ": " + title : app;
        } else if (title.length() == 0 && body.length() == 0) {
            title = fallbackTitle == null ? "" : fallbackTitle;
        }
        if (title.length() > 0) {
            TextView titleView = text(context, title, textPx, Color.WHITE);
            titleView.setSingleLine(true);
            titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            box.addView(titleView);
        }
        if (body.length() > 0) {
            TextView bodyView = text(context, body, textPx, ContextCompat.getColor(context, R.color.gray_medium));
            bodyView.setSingleLine(true);
            bodyView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if (title.length() > 0) {
                bodyView.setPadding(0, menuDp(context, 4f), 0, 0);
            }
            box.addView(bodyView);
        }
        if (row.progress != null && row.progress.hasBar()) {
            ProgressBar bar = progressBar(context);
            bindProgress(bar, row.progress);
            box.addView(bar);
        }
        return box;
    }

    static ProgressBar progressBar(Context context) {
        return new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
    }

    static void bindProgress(ProgressBar bar, AppNotifications.Progress progress) {
        if (progress == null || !progress.hasBar()) {
            bar.setVisibility(View.GONE);
            return;
        }
        bar.setVisibility(View.VISIBLE);
        bar.setIndeterminate(progress.indeterminate());
        if (!progress.indeterminate()) {
            bar.setMax(progress.max());
            bar.setProgress(progress.value());
        }
    }

    /** One action: its icon and its text. */
    static View actionRow(Context context, ItemMenuRows.Action action, float textPx, View.OnClickListener click) {
        int icon;
        int text;
        switch (action) {
            case STORE:
                icon = R.drawable.ic_menu_store; text = R.string.action_store; break;
            case CLOSE:
                icon = R.drawable.ic_menu_close; text = R.string.action_close; break;
            case RELAUNCH:
                icon = R.drawable.ic_menu_relaunch; text = R.string.action_relaunch; break;
            case SAVE:
                icon = R.drawable.ic_menu_save; text = R.string.action_save; break;
            case EDIT:
                icon = R.drawable.ic_menu_edit; text = R.string.action_edit; break;
            case EDIT_FOLDER:
                icon = R.drawable.ic_menu_edit; text = R.string.drawer_folder_edit_action; break;
            case SELECT_APPS:
                icon = R.drawable.ic_menu_choose_app; text = R.string.select_apps; break;
            case CHOOSE_APP:
                icon = R.drawable.ic_menu_choose_app;
                text = R.string.title_select_application;
                break;
            case WIDGETS:
                icon = R.drawable.ic_menu_widgets;
                text = R.string.item_menu_widgets;
                break;
            case APP_INFO:
                icon = R.drawable.ic_menu_info;
                text = R.string.item_menu_app_info;
                break;
            case UNINSTALL:
                icon = R.drawable.ic_menu_uninstall;
                text = R.string.delete_target_uninstall_label;
                break;
            case HIDE:
                icon = R.drawable.ic_menu_hide;
                text = R.string.item_menu_hide;
                break;
            default:
                icon = R.drawable.ic_menu_remove;
                text = R.string.item_menu_remove;
                break;
        }
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(menuDp(context, 16f), menuDp(context, 12f), menuDp(context, 16f), menuDp(context, 12f));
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
        iconParams.setMarginEnd(menuDp(context, 16f));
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
    static RippleDrawable pressed() {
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
