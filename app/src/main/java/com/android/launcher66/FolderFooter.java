package com.android.launcher66;

import android.content.Context;
import android.graphics.Point;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.FrameLayout;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;

import java.util.ArrayList;
import java.util.List;

/**
 * Name and menu share the contrast of the part of the background behind the footer.
 * The menu leaves outside touches with the folder window. The DragLayer decides which taps
 * only dismiss it, whether the popup or the folder sees the touch first.
 */
final class FolderFooter {
    private FolderFooter() {}

    static int ink(Drawable background) {
        if (background == null) return Color.WHITE;
        Rect old = background.copyBounds();
        Bitmap sample = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
        try {
            background.setBounds(0, 0, 32, 32);
            background.draw(new Canvas(sample));
            double light = 0;
            int weight = 0;
            for (int y = 23; y < 29; y++) {
                for (int x = 4; x < 28; x++) {
                    int pixel = sample.getPixel(x, y);
                    light += Color.luminance(pixel) * Color.alpha(pixel);
                    weight += Color.alpha(pixel);
                }
            }
            return light > weight * 0.179 ? Color.BLACK : Color.WHITE;
        } finally {
            background.setBounds(old);
            sample.recycle();
        }
    }

    static int style(View footer, Drawable background) {
        int color = ink(background);
        float density = footer.getResources().getDisplayMetrics().density;
        EditText name = footer.findViewById(R.id.folder_name);
        name.setTextColor(color);
        name.setHintTextColor((color & 0x00ffffff) | 0xb3000000);
        name.setHighlightColor((color & 0x00ffffff) | 0x44000000);
        GradientDrawable border = new GradientDrawable();
        border.setCornerRadius(8 * density);
        border.setStroke(Math.max(1, Math.round(density)), color);
        int horizontal = Math.round(8 * density);
        // setBackground replaces the editor's XML padding with the drawable's insets.
        int top = name.getPaddingTop();
        int bottom = name.getPaddingBottom();
        name.setBackground(new InsetDrawable(border, horizontal, nameTopInset(name),
                horizontal, nameBottomInset(name)));
        name.setPadding(horizontal * 2, top, horizontal * 2, bottom);
        ((ImageButton) footer.findViewById(R.id.folder_more)).setColorFilter(color);
        return color;
    }

    // Match the visible frame of folder_name_bg without changing the wrap-content editor.
    static int nameTopInset(View name) {
        return Math.round(2 * name.getResources().getDisplayMetrics().density);
    }

    static int nameBottomInset(View name) {
        return Math.round(4 * name.getResources().getDisplayMetrics().density);
    }

    /** ic_more_vert has a 24-unit viewport. The top dot starts at y=4, inside the
     * transparent part of the vector and the button's touch padding. */
    private static int firstDot(View anchor) {
        if (!(anchor instanceof ImageButton button) || button.getDrawable() == null) return 0;
        RectF image = new RectF(button.getDrawable().getBounds());
        button.getImageMatrix().mapRect(image);
        return button.getPaddingTop() + Math.round(image.top + image.height() * 4f / 24f);
    }

    /** Same rows, typography, screen-relative width and panel as the long-press menu. */
    static PopupWindow menu(View anchor, Runnable selectApps, Runnable edit) {
        Context context = anchor.getContext();
        List<ItemMenuRows.Action> actions = new ArrayList<>();
        actions.add(ItemMenuRows.Action.SELECT_APPS);
        if (edit != null) actions.add(ItemMenuRows.Action.EDIT_FOLDER);
        PopupWindow popup = new PopupWindow(context);
        float text = ItemMenuSize.textPx(ItemMenuContent.labelPx(context), ItemMenuSize.ACTION_TEXT,
                ItemMenuContent.fontScale(context));
        LinearLayout rows = ItemMenuContent.actions(context, actions, text, action -> {
            popup.dismiss();
            if (action == ItemMenuRows.Action.EDIT_FOLDER) edit.run();
            else selectApps.run();
        });
        PopupAppearance.applyContrast(rows);
        Point screen = LauncherApplication.getRealScreenSize();
        android.util.DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int width = ItemMenuSize.menuWidth(screen.x > 0 ? screen.x : metrics.widthPixels,
                screen.y > 0 ? screen.y : metrics.heightPixels);
        Rect safe = new Rect();
        anchor.getWindowVisibleDisplayFrame(safe);
        if (safe.isEmpty()) safe.set(0, 0, metrics.widthPixels, metrics.heightPixels);
        width = Math.min(width, safe.width());
        int stroke = Math.max(1, ItemMenuContent.dp(context, 1));
        int arrow = ItemMenuContent.dp(context, ItemMenuSize.ARROW_LENGTH);
        int base = ItemMenuContent.dp(context, ItemMenuSize.ARROW_BASE);
        rows.measure(View.MeasureSpec.makeMeasureSpec(Math.max(1, width - 2 * stroke), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.UNSPECIFIED);
        int[] at = new int[2];
        anchor.getLocationOnScreen(at);
        int center = at[0] + anchor.getWidth() / 2;
        // The rounded stroke of ItemMenuPanelDrawable ends half a stroke inside the window.
        int tip = at[1] + firstDot(anchor) + (stroke + 1) / 2;
        int left = Math.max(safe.left, Math.min(center - width / 2, safe.right - width));
        int body = Math.min(rows.getMeasuredHeight() + 2 * stroke,
                Math.max(rows.getChildAt(0).getMeasuredHeight() + 2 * stroke, tip - safe.top - arrow));
        int edge = Math.min(width / 2, Math.min(body / 2, PopupAppearance.radius(context)) + base / 2);
        ItemMenuPanelDrawable panel = PopupAppearance.panel(context);
        panel.setShape(ItemMenuPlacement.Side.ABOVE, new Rect(0, 0, width, body),
                Math.max(edge, Math.min(width - edge, center - left)), arrow, base);
        FrameLayout root = new FrameLayout(context);
        root.setBackground(panel);
        root.setPadding(stroke, stroke, stroke, stroke + arrow);
        ItemMenuContent.Scroll scroll = new ItemMenuContent.Scroll(context,
                Math.max(0, PopupAppearance.radius(context) - stroke));
        scroll.addView(rows);
        root.addView(scroll);
        popup.setContentView(root);
        popup.setWidth(width);
        popup.setHeight(body + arrow);
        // A non-focusable popup passes the original DOWN through, including on Android 8 and 9.
        // Back is handled by the launcher. Android may send ACTION_OUTSIDE before the layer sees DOWN.
        popup.setFocusable(false);
        popup.setOutsideTouchable(true);
        Folder folder = Folder.containing(anchor);
        if (folder != null) {
            popup.setTouchInterceptor((view, event) -> {
                if (event.getActionMasked() != MotionEvent.ACTION_OUTSIDE) return false;
                folder.onAppsMenuOutside(popup, event.getDownTime());
                return true;
            });
        }
        popup.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        // showAtLocation uses window coordinates, while the visible display frame is in screen coordinates.
        int top = Math.max(safe.top, tip - body - arrow);
        // Keep the mirror up so it can still receive the gesture over a pane. Attach the popup
        // to that window when present, converting both positions relative to the same parent.
        View parent = folder == null ? anchor : folder.appsMenuParent(anchor);
        parent.getLocationOnScreen(at);
        int x = at[0], y = at[1];
        parent.getLocationInWindow(at);
        popup.showAtLocation(parent, Gravity.TOP | Gravity.LEFT, left - x + at[0], top - y + at[1]);
        return popup;
    }
}
