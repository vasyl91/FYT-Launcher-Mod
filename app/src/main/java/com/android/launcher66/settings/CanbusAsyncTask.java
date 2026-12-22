package com.android.launcher66.settings;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;


import com.android.async.AsyncTask;
import com.android.launcher66.HomePrefs;
import com.android.launcher66.LauncherApplication;
import com.android.launcher66.R;
import com.android.launcher66.ServiceIntentGate;
import com.syu.canbus.FuncMain;
import com.syu.module.canbus.DataCanbus;
import com.syu.module.main.FinalShare;

public class CanbusAsyncTask extends AsyncTask<Void, Void, Void> {

	// Runs the canbus service in background
	
    private final Context mContext;
    private final SharedPreferences mPrefs;

    public CanbusAsyncTask(Context context) {
        this.mContext = context;
        mPrefs = HomePrefs.of(context);
    }

    @Override
    protected Void doInBackground(Void[] input) throws Exception {
    	launchCanbus();
        return null;
    }

    @Override
    protected void onProgress(Void[] progress) {
        //
    }

    @Override
    protected void onBackgroundError(Exception e) {
    	launchCanbus();
    }
    
    public void launchCanbus() {
        boolean userStats = mPrefs.getBoolean(Keys.USER_STATS, false);
        boolean userLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        if (userLayout && userStats) {
            if (LauncherApplication.isFytDevice() && (DataCanbus.DATA[1000] == 76 || DataCanbus.DATA[1000] == 67)) {
                if (DataCanbus.DATA[11] != 13 && DataCanbus.DATA[11] != 14 && FinalShare.CUSTOMER_ID != 31) {
                    FuncMain.tips(this.mContext.getString(R.string.vehicle_not_exist));
                    return;
                } else {
                    startCanbusService();
                    return;
                }
            }
            startCanbusService();
        }
        
    }

    public void startCanbusService() {
        new Handler(Looper.getMainLooper()).postDelayed(() -> start(mContext, mPrefs), 1000);
    }

    /** The phone's page and fallback have already observed the delay. Recheck the settings. */
    public static boolean startPhoneStats(Context context) {
        SharedPreferences prefs = HomePrefs.of(context);
        return prefs.getBoolean(Keys.USER_LAYOUT, false) && prefs.getBoolean(Keys.USER_STATS, false)
                && start(context, prefs);
    }

    private static boolean start(Context context, SharedPreferences prefs) {
        Intent intent = new Intent(context, CanbusService.class);
        Bundle extras = new Bundle();
        extras.putInt("fuel", Integer.parseInt(prefs.getString("fuel_code_int", "0")));
        extras.putInt("range", Integer.parseInt(prefs.getString("range_code_int", "0")));
        extras.putInt("rpm", Integer.parseInt(prefs.getString("rpm_code_int", "0")));
        extras.putInt("speed", Integer.parseInt(prefs.getString(Keys.SPEED_CODE, "0")));
        intent.putExtras(extras);
        return ServiceIntentGate.startIfAvailable(context, intent, "async canbus");
    }
}
