package com.android.launcher66;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.widget.Toast;

final class PopupOperations {
    static void perform(Launcher launcher,String pkg,ItemMenuRows.Action action) {
        if(pkg==null) return;
        try {
            switch(action) {
                case STORE:
                    launcher.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+Uri.encode(pkg))));
                    break;
                case SAVE:
                    launcher.startActivity(new Intent(launcher,ApkExportActivity.class).putExtra("package",pkg));
                    break;
                case UNINSTALL:
                    launcher.startActivity(new Intent(Intent.ACTION_DELETE,Uri.fromParts("package",pkg,null)));
                    break;
                case CLOSE: case RELAUNCH:
                    Intent start = launcher.getPackageManager().getLaunchIntentForPackage(pkg);
                    if (pkg.equals(launcher.getPackageName()) || (action==ItemMenuRows.Action.RELAUNCH && start==null)
                            || launcher.checkSelfPermission("android.permission.FORCE_STOP_PACKAGES")
                            != android.content.pm.PackageManager.PERMISSION_GRANTED) { unavailable(launcher);return; }
                    ActivityManager manager=launcher.getSystemService(ActivityManager.class);
                    try {
                        ActivityManager.class.getMethod("forceStopPackage",String.class).invoke(manager,pkg);
                        int flags=launcher.getPackageManager().getApplicationInfo(pkg,0).flags;
                        if ((flags & android.content.pm.ApplicationInfo.FLAG_STOPPED)==0) {
                            message(launcher,R.string.stop_failed);return;
                        }
                    } catch (ReflectiveOperationException | android.content.pm.PackageManager.NameNotFoundException | RuntimeException e) {
                        message(launcher,R.string.stop_failed);return;
                    }
                    if(action==ItemMenuRows.Action.RELAUNCH) {
                        try { launcher.startActivity(start); }
                        catch (RuntimeException e) { message(launcher,R.string.relaunch_failed); }
                    } else message(launcher,R.string.app_stopped);
                    break;
                default: break;
            }
        } catch(RuntimeException e) { unavailable(launcher); }
    }
    private static void message(Context c,int text) { Toast.makeText(c,text,Toast.LENGTH_LONG).show(); }
    static void unavailable(Context c) { Toast.makeText(c,R.string.action_unavailable,Toast.LENGTH_LONG).show(); }
}
