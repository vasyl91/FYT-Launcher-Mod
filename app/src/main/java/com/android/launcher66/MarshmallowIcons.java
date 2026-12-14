package com.android.launcher66;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.drawable.Drawable;

final class MarshmallowIcons {
    static final String PACK="builtin:marshmallow";
    static final String[] NAMES={"Mail","Camera","Clock","Phone","Contacts","Calculator","Messages","Downloads","Settings","Calendar"};
    static final int[] ICONS={R.drawable.mm_mail,R.drawable.mm_camera,R.drawable.mm_clock,R.drawable.mm_phone,
            R.drawable.mm_contacts,R.drawable.mm_calculator,R.drawable.mm_messages,R.drawable.mm_downloads,
            R.drawable.mm_settings,R.drawable.mm_calendar};
    static Drawable mapped(Context c,ComponentName id) {
        String pkg=id.getPackageName();
        int i;
        switch(pkg) {
            case "com.google.android.gm": case "com.android.email": i=0;break;
            case "com.android.camera": case "com.android.camera2": case "com.google.android.GoogleCamera": i=1;break;
            case "com.android.deskclock": case "com.google.android.deskclock": i=2;break;
            case "com.android.dialer": case "com.google.android.dialer": i=3;break;
            case "com.android.contacts": case "com.google.android.contacts": i=4;break;
            case "com.android.calculator2": case "com.google.android.calculator": i=5;break;
            case "com.android.mms": case "com.google.android.apps.messaging": i=6;break;
            case "com.android.providers.downloads.ui": i=7;break;
            case "com.android.settings": i=8;break;
            case "com.android.calendar": case "com.google.android.calendar": i=9;break;
            default:return null;
        }
        return c.getDrawable(ICONS[i]);
    }
}
