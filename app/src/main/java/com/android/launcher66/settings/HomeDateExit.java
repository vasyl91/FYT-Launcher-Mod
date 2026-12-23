package com.android.launcher66.settings;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/**
 * Home belongs to Android. When it clears the settings above the singleTask launcher, reopen the
 * editor without an animation so the decision is still made over the draft, before revealing Home.
 * Only an in-process draft can open the confirmation. No layout is accepted from an external intent.
 */
public final class HomeDateExit {
    private static final String CONFIRM = "com.android.launcher66.confirm_date_exit";
    static final String SCROLL = "date_scroll";
    static Bundle pending;
    private static Bundle returning;

    private HomeDateExit() {}

    static void remember(Bundle draft, int scroll) {
        pending = draft;
        pending.putInt(SCROLL, scroll);
    }

    public static boolean onHome(Activity launcher) {
        if (pending == null || launcher.isFinishing() || launcher.isDestroyed()) return false;
        returning = pending;
        pending = null;
        launcher.startActivity(new Intent(launcher, SettingsActivity.class)
                .setAction(CONFIRM).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
        return true;
    }

    static HomeWidgetFragment<?> take(Intent opened) {
        if (returning == null || opened == null || !CONFIRM.equals(opened.getAction())) return null;
        HomeWidgetFragment<?> editor;
        if (returning.containsKey(Keys.HOME_MUSIC_LAYOUT)) editor = new MusicWidgetFragment();
        else if (returning.containsKey(Keys.HOME_RADIO_LAYOUT)) editor = new RadioWidgetFragment();
        else if (returning.containsKey(Keys.BAR_MUSIC_LAYOUT)) editor = new BarMusicFragment();
        else editor = new HomeDateFragment();
        editor.setArguments(returning);
        returning = null;
        return editor;
    }
}
