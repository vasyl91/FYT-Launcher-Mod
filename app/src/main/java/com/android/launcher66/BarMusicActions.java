package com.android.launcher66;

import android.view.View;
import android.view.ViewParent;

import com.android.launcher66.settings.Keys;

/**
 * The gestures of the bar's music widget ("Bars: Music widget", the owner, 2026-12-23): a tap opens the last music app and
 * a long press the widget's settings, until the user chooses something else.
 *
 * <p>The bar is bound while the launcher starts, and nothing is added there (claude/STARTUP_PROTECTION.md). The tap comes
 * through the listener the bar has always had (LauncherMusicWidget.openActiveMusicPlayer), and the long press is given to
 * the widget by the first touch of a finger ({@link #armLongPress}), before the widget gets that touch.
 */
public final class BarMusicActions {
    public static final WidgetGestures GESTURES = new WidgetGestures(Keys.BAR_MUSIC_CLICK, Keys.BAR_MUSIC_LONG_CLICK,
            DateWidgetOptions.NONE, WidgetGestures.LAST, DateWidgetOptions.APP, DateWidgetOptions.EDIT);

    private BarMusicActions() {
    }

    static void tap(View widget, View.OnClickListener player) {
        DateWidgetActions.playerAction(widget, HomePrefs.of(widget.getContext()), player, GESTURES, GESTURES.click());
    }

    /** @param inside a view of the music widget of the bar that is bound, or null */
    static void armLongPress(View inside, View.OnClickListener player) {
        View widget = inside;
        while (widget != null && widget.getId() != R.id.rl_music_two) {
            ViewParent parent = widget.getParent();
            widget = parent instanceof View ? (View) parent : null;
        }
        if (widget == null || widget.isLongClickable()) return;
        widget.setOnLongClickListener(v -> {
            HomePrefs prefs = HomePrefs.of(v.getContext());
            // "Stock layout" has no settings of the bar: a long press stays a tap there
            if (!prefs.creatorOn()) return false;
            DateWidgetActions.playerAction(v, prefs, player, GESTURES, GESTURES.longClick());
            return true;
        });
    }
}
