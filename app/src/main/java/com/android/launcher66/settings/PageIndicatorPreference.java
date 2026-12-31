package com.android.launcher66.settings;

import android.content.Context;
import android.util.AttributeSet;

/**
 * "Page indicator" (the owner, 2026-12-23): a switch, and while it is on a row that says "Tap to set up the indicator" and
 * opens the dialog of the indicator's look ({@link SwitchDialogPreference}).
 */
public final class PageIndicatorPreference extends SwitchDialogPreference {

    public PageIndicatorPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }
}
