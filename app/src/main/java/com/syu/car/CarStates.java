package com.syu.car;

import android.content.Context;

import com.android.launcher66.DeviceIdentity;
import com.android.launcher66.settings.HeadlightNightMode;
import com.fyt.car.StockSources;
import com.syu.ipc.data.FinalCanbus;
import com.syu.ipc.data.FinalMain;
import com.syu.remote.Callback;
import com.syu.remote.RemoteTools;
import com.syu.util.JTools;

import java.util.ArrayList;
import java.util.List;

public class CarStates {
    public static int mCanbusType;
    static CarStates mCar;
    Context mContext;
    public RemoteTools mTools;
    public static int mAppID = 0;
    public static int mAccState = 0;
    /** FinalMain.U_BLACK_SCREEN: the screen blanked with the device on, not a sleep (WakeSignals). */
    public static volatile int mBlackScreen = 0;
    /** FinalMain.U_BACKCAR: reverse gear, i.e. the reversing camera is up (HomeFrontGuard). */
    public static volatile int mBackcarState = 0;
    public static int mExistCarRadio = 0;
    /**
     * com.syu.ms reports only the codes registered here. U_BLACK_SCREEN and U_BACKCAR are kept
     * below; U_MCU_ON, U_STANDBY and U_ARM_SLEEP_WAKEUP are only logged by WakeSignals, as no
     * capture has shown yet what they report around a sleep.
     */
    final int[] MAIN_LOOK_CODE = {0, 28, 39, 50, 4, 101, FinalMain.U_BLACK_SCREEN, FinalMain.U_BACKCAR,
            FinalMain.U_MCU_ON, FinalMain.U_STANDBY, FinalMain.U_ARM_SLEEP_WAKEUP};
    final int[] TV_LOOK_CODE = new int[0];
    final int[] CANBUS_LOOK_CODE = {1000, FinalCanbus.U_EXIST_CAR_RADIO};
    /** 13 (RDS text) and 26 (station name, RDS PS) are the radio source of the music widget (StockSources). */
    final int[] RADIO_LOOK_CODE = {0, 1, 2, 20, 23, 21, 13, 26};
    final int[] BT_LOOK_CODE = {0, 1, 2, 28, 26, 13, 9};
    final int[] SOUND_LOOK_CODE = {2, 3};
    /** Reported by com.syu.ms (FinalMain.U_NAVI_PACKAGE); empty until it has. */
    volatile String mNaviPkg = "";
    int mTvStyle = 0;
    List<String> mHideApps = new ArrayList<>();
    List<String> mShowApps = new ArrayList<>();

    /** Only FYT firmware provides the MCU. A phone must never start the toolkit worker. */
    @androidx.annotation.Nullable
    public static CarStates getCar(Context context) {
        if (!DeviceIdentity.isFyt()) return null;
        if (mCar == null) {
            mCar = new CarStates(context);
        }
        return mCar;
    }

    /** Shared by legacy buttons and the navigation fallback, also present on phones. */
    public static void sendInt(Context context, int module, int code, int value) {
        CarStates car = getCar(context);
        if (car != null) car.mTools.sendInt(module, code, value);
    }

    private CarStates(Context context) {
        this.mContext = context;
        this.mTools = new RemoteTools(this.mContext);
        setupMainModule(this.mTools);
        setupTvModule(this.mTools);
        setupcanbusModule(this.mTools);
        setupRadioModule(this.mTools);
        setupBtModule(this.mTools);
        this.mTools.bind();
    }

    void setupMainModule(RemoteTools tools) {
        if (tools != null) {
            tools.enableModule(0, this.MAIN_LOOK_CODE);
            tools.enableModule(4, this.SOUND_LOOK_CODE);
            tools.addRefreshLisenter(0, new Callback.OnRefreshLisenter() { 
                @Override
                public void onRefresh(int updateCode, int[] ints, float[] flts, String[] strs) {
                    if (updateCode == 0 && JTools.check(ints, 1)) {
                        if (ints != null && ints.length > 0) {
                            CarStates.mAppID = ints[0];
                            StockSources.onAppIdChanged(ints[0]);
                            return;
                        }
                        return;
                    }
                    if (updateCode == 50 && ints != null && ints.length > 0) {
                        CarStates.mAccState = ints[0];
                        return;
                    }
                    if (updateCode == FinalMain.U_BLACK_SCREEN && ints != null && ints.length > 0) {
                        CarStates.mBlackScreen = ints[0];
                        return;
                    }
                    if (updateCode == FinalMain.U_BACKCAR && ints != null && ints.length > 0) {
                        CarStates.mBackcarState = ints[0];
                        return;
                    }
                    // The navigation app picked in the system settings.
                    if (updateCode == FinalMain.U_NAVI_PACKAGE) {
                        mNaviPkg = strs != null && strs.length > 0 && strs[0] != null ? strs[0].trim() : "";
                        return;
                    }
                    if (updateCode == FinalMain.U_LAMPLET && ints != null && ints.length > 0) {
                        HeadlightNightMode.onLightsReported(mContext, ints[0]);
                    }
                }
            }, 0, FinalMain.U_NAVI_PACKAGE, 39, 50, FinalMain.U_LAMPLET, FinalMain.U_BLACK_SCREEN,
                    FinalMain.U_BACKCAR);
        }
    }

    void setupcanbusModule(RemoteTools tools) {
        if (tools != null) {
            tools.enableModule(7, this.CANBUS_LOOK_CODE);
            tools.addRefreshLisenter(7, new Callback.OnRefreshLisenter() { 
                @Override
                public void onRefresh(int updateCode, int[] ints, float[] flts, String[] strs) {
                    if (updateCode == 1000 && JTools.check(ints, 1)) {
                        CarStates.mCanbusType = ints[0];
                    } else if (updateCode == 1016 && JTools.check(ints, 1)) {
                        CarStates.mExistCarRadio = ints[0];
                    }
                }
            }, 1000, FinalCanbus.U_EXIST_CAR_RADIO);
        }
    }

    void setupTvModule(RemoteTools tools) {
        if (tools != null) {
            tools.enableModule(6, this.TV_LOOK_CODE);
        }
    }

    void setupRadioModule(RemoteTools tools) {
        if (tools != null) {
            tools.enableModule(1, this.RADIO_LOOK_CODE);
        }
    }

    void setupBtModule(RemoteTools tools) {
        if (tools != null) {
            tools.enableModule(2, this.BT_LOOK_CODE);
        }
    }

    public void setTvStyle(int style) {
        this.mTvStyle = style;
    }

    public int getmTvStyle() {
        return this.mTvStyle;
    }

    public void setmNaviPkg(String mNaviPkg) {
        this.mNaviPkg = mNaviPkg;
    }

    public String getmNaviPkg() {
        return this.mNaviPkg;
    }

    public List<String> getHideApps() {
        return this.mHideApps;
    }

    public List<String> getShowApps() {
        return this.mShowApps;
    }

    public RemoteTools getTools() {
        return this.mTools;
    }

    public void addHideApp(String app) {
        if (!this.mHideApps.contains(app)) {
            this.mHideApps.add(app);
        }
    }

    public void removeHideApp(String app) {
        this.mHideApps.remove(app);
    }

    public void addShowApp(String app) {
        if (!this.mShowApps.contains(app)) {
            this.mShowApps.add(app);
        }
    }

    public void removeShowApp(String app) {
        this.mShowApps.remove(app);
    }
}
