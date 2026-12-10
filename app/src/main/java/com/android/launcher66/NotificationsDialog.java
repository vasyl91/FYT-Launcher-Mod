package com.android.launcher66;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Point;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * The dialog with all of an app's notifications (round 35), opened from a notification of the item menu.
 *
 * <p>The rules (the owner, 2026-12-03):
 * <ul>
 *   <li>Its size and place are {@link ItemMenuSize#dialog}: 90 % of the screen's width, right under the status bar plus
 *       5 % of the shorter side, at least half and at most 70 % of the safe area tall. Its content is
 *       {@link NotificationsPanel}.</li>
 *   <li>A touch outside or Back closes it; so do leaving the home screen and a new loading of the items. A new size of
 *       the screen places it again.</li>
 *   <li>It follows the badges' model while it is open: what comes is added, what goes is taken out. What the user took
 *       away stays out until the model no longer has it ({@link DismissedKeys}), so an older reading does not bring it
 *       back.</li>
 *   <li>"Clear" takes away every notification of the app that can be cleared, with the summaries of the groups it
 *       empties ({@link AppNotifications#keysToCancel}), then closes the dialog. Notifications that cannot be cleared
 *       stay, as in the system's shade.</li>
 *   <li>A swipe to the right takes one notification away by the same rule; the dialog stays open, also when it is
 *       then empty.</li>
 *   <li>A tap opens what the notification opens ({@link NotificationClick}, {@link NotificationActions#open}); the
 *       dialog closes only when that worked. One tap at a time: a second tap while the first is on its way does
 *       nothing.</li>
 *   <li>Without the notification listener the list is empty and nothing is asked for.</li>
 * </ul>
 * Main thread only.
 */
final class NotificationsDialog {

    private static final String TAG = "NotificationsDialog";
    /** The dim behind the dialog, as behind the dialogs of the settings. */
    static final float DIM = 0.6f;

    private final Launcher mLauncher;
    private final String mPackage;
    private final DismissedKeys mDismissed = new DismissedKeys();
    private final Runnable mOnModel = this::refresh;
    private Dialog mDialog;
    private NotificationsPanel mPanel;
    /** A tap is on its way to the listener service. */
    private boolean mOpening;

    NotificationsDialog(Launcher launcher, String packageName) {
        mLauncher = launcher;
        mPackage = packageName;
    }

    String packageName() {
        return mPackage;
    }

    boolean isShowing() {
        return mDialog != null;
    }

    /** Shows the dialog with this title (the app's name); false when the launcher's window is going away. */
    boolean show(CharSequence title) {
        mPanel = new NotificationsPanel(mLauncher);
        mPanel.setTitle(title);
        mPanel.setListener(new NotificationsPanel.Listener() {
            @Override
            public void onClear() {
                clear();
            }

            @Override
            public void onOpen(String key) {
                open(key);
            }

            @Override
            public void onSwiped(String key) {
                swiped(key);
            }
        });
        mPanel.setRows(rows());

        Dialog dialog = new Dialog(mLauncher, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(mPanel);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnDismissListener(d -> {
            if (d == mDialog) {
                forget();
            }
        });
        Window window = dialog.getWindow();
        if (window == null) {
            return false;
        }
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setElevation(0f);
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        WindowManager.LayoutParams params = window.getAttributes();
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.dimAmount = DIM;
        params.windowAnimations = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.setFitInsetsTypes(0);
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        place(params);
        window.setAttributes(params);
        mDialog = dialog;
        try {
            dialog.show();
        } catch (RuntimeException e) {
            Log.w(TAG, "The dialog could not be shown: " + e);
            mDialog = null;
            return false;
        }
        BadgeModel.get().addListener(mOnModel);
        Log.i(TAG, "Shown with " + mPanel.rows().size() + " notifications at " + params.x + "," + params.y + " "
                + params.width + "x" + params.height);
        return true;
    }

    /** The app's notifications the badge counts, without those the user took away and the model still has. */
    private List<AppNotifications.Row> rows() {
        return mDismissed.filter(BadgeModel.get().notifications().shown(mPackage));
    }

    /** Sizes and places the window for the screen and the list as they are now. */
    private void place(WindowManager.LayoutParams params) {
        DisplayMetrics dm = mLauncher.getResources().getDisplayMetrics();
        Point real = LauncherApplication.getRealScreenSize();
        int screenWidth = real.x > 0 && real.y > 0 ? real.x : dm.widthPixels;
        int screenHeight = real.x > 0 && real.y > 0 ? real.y : dm.heightPixels;
        View root = mLauncher.getDragLayer().getRootView();
        int[] at = new int[2];
        root.getLocationOnScreen(at);
        int width = root.getWidth() > 0 ? root.getWidth() : screenWidth;
        int height = root.getHeight() > 0 ? root.getHeight() : screenHeight;
        Insets insets = Insets.NONE;
        WindowInsetsCompat windowInsets = ViewCompat.getRootWindowInsets(root);
        if (windowInsets != null) {
            insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
        }
        ItemMenuSize.Dialog box = ItemMenuSize.dialog(screenWidth, screenHeight, at[0] + insets.left,
                at[1] + insets.top, at[0] + width - insets.right, at[1] + height - insets.bottom);
        params.x = box.x;
        params.y = box.y;
        params.width = box.width;
        params.height = box.height(mPanel.naturalHeight(box.width));
    }

    /** The model changed: the list follows it, and the window its height. */
    private void refresh() {
        Dialog dialog = mDialog;
        if (dialog == null || dialog.getWindow() == null) {
            return;
        }
        List<AppNotifications.Row> next = rows();
        if (sameRows(mPanel.rows(), next)) {
            return;
        }
        mPanel.setRows(next);
        relayout();
    }

    private static boolean sameRows(List<AppNotifications.Row> a, List<AppNotifications.Row> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            AppNotifications.Row x = a.get(i);
            AppNotifications.Row y = b.get(i);
            if (!x.key.equals(y.key) || x.postTime != y.postTime || !x.text.title.equals(y.text.title)
                    || !x.text.fullText.equals(y.text.fullText) || !x.text.text.equals(y.text.text)
                    || x.clearable != y.clearable || !java.util.Objects.equals(x.progress, y.progress)) {
                return false;
            }
        }
        return true;
    }

    /** Places the window again: the screen's size or the list changed. */
    void relayout() {
        Dialog dialog = mDialog;
        if (dialog == null || dialog.getWindow() == null) {
            return;
        }
        WindowManager.LayoutParams params = dialog.getWindow().getAttributes();
        place(params);
        dialog.getWindow().setAttributes(params);
    }

    /** "Clear": every notification of the app that can be cleared goes, and the dialog with them. */
    private void clear() {
        List<String> keys = new ArrayList<>();
        for (AppNotifications.Row row : mPanel.rows()) {
            keys.add(row.key);
        }
        Collection<String> cancel = BadgeModel.get().notifications().keysToCancel(mPackage, keys);
        Log.i(TAG, "Clear: " + cancel.size() + " of " + keys.size());
        mDismissed.add(cancel);
        NotificationActions.cancel(cancel);
        close();
    }

    /** A tap on a notification: what it opens is opened, then the dialog closes. */
    private void open(final String key) {
        if (mOpening || mDialog == null) {
            return;
        }
        mOpening = true;
        Collection<String> cancel = BadgeModel.get().notifications().keysToCancel(mPackage,
                Collections.singletonList(key));
        NotificationActions.open(mLauncher, key, cancel, result -> {
            mOpening = false;
            if (mDialog == null) {
                return;
            }
            if (NotificationClick.closesDialog(result)) {
                close();
            } else if (NotificationClick.dropsRow(result)) {
                mDismissed.add(Collections.singletonList(key));
                refresh();
            }
        });
    }

    /** A notification was swiped away: it goes from the system's panel too, and with it a group's emptied summary. */
    private void swiped(String key) {
        Collection<String> cancel = BadgeModel.get().notifications().keysToCancel(mPackage,
                Collections.singletonList(key));
        Log.i(TAG, "Swiped away: " + cancel.size() + " to cancel");
        mDismissed.add(cancel);
        NotificationActions.cancel(cancel);
        // A row the model no longer lets go comes back here; the height follows the shorter list
        refresh();
        relayout();
    }

    void close() {
        Dialog dialog = mDialog;
        forget();
        if (dialog != null) {
            try {
                dialog.dismiss();
            } catch (RuntimeException e) {
                Log.w(TAG, "The dialog could not be dismissed: " + e);
            }
        }
    }

    private void forget() {
        BadgeModel.get().removeListener(mOnModel);
        mDialog = null;
        mOpening = false;
    }
}
