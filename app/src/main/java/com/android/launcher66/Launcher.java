package com.android.launcher66;

import com.android.launcher66.settings.FytCompat;
import android.SystemProperties;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.ActivityOptions;
import android.app.KeyguardManager;
import android.app.SearchManager;
import android.app.Service;
import android.app.WallpaperManager;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PaintFlagsDrawFilter;
import android.graphics.Point;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.AnimationDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.icu.text.DecimalFormat;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Selection;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.method.TextKeyListener;
import android.text.style.RelativeSizeSpan;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import androidx.core.view.OneShotPreDrawListener;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.Advanceable;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.async.AsyncTask;
import com.android.launcher66.settings.AppListPipDialogFragment;
import com.android.launcher66.settings.AppListStatsDialogFragment;
import com.android.launcher66.settings.HorizontalBarDimensions;
import com.android.launcher66.settings.CrashLoopGuard;
import com.android.launcher66.settings.WidgetMetrics;
import com.android.launcher66.settings.CanbusAsyncTask;
import com.android.launcher66.settings.CanbusService;
import com.android.launcher66.settings.FabOverlayService;
import com.android.launcher66.settings.ForegroundAppTracker;
import com.android.launcher66.settings.FytRating;
import com.android.launcher66.settings.FytRatingBridgeStarter;
import com.android.launcher66.settings.Helpers;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.DrawerAppsFragment;
import com.android.launcher66.settings.VerticalBarDimensions;
import com.android.launcher66.settings.MainViewModel;
import com.android.launcher66.settings.NightModeService;
import com.android.launcher66.settings.SessionPrefs;
import com.android.launcher66.settings.HomeDateExit;
import com.android.launcher66.settings.SettingsActivity;
import com.android.launcher66.settings.SyuMusicLibrary;
import com.android.launcher66.settings.StatusBarSwipeDetector;
import com.android.launcher66.settings.WakeDetection;
import com.android.recycler.AppListAdapter;
import com.android.recycler.AppListBean;
import com.android.recycler.AppListDialogFragment;
import com.android.recycler.AppMultiple;
import com.android.recycler.VerticalAppListAdapter;
import com.android.recycler.LeftAppMultiple;
import com.android.recycler.SimpleDividerDecoration;
import com.fyt.car.IUiRefresher;
import com.fyt.car.LauncherNotify;
import com.fyt.car.MapConfig;
import com.fyt.car.MusicService;
import com.fyt.car.StockSources;
import com.fyt.car.StockTitles;
import com.fyt.skin.SkinUtils;
import com.fyt.widget.RadioRuler;
import com.fyt.widget.TurntableView3;
import com.syu.car.CarStates;
import com.syu.log.LogPreview;
import com.syu.popwindow.PopWindowBright;
import com.syu.remote.Callback;
import com.syu.remote.RemoteTools;
import com.syu.util.AppUtil;
import com.syu.util.FytPackage;
import com.syu.util.Id3Info;
import com.syu.util.JLog;
import com.syu.util.Lrc;
import com.syu.util.Utils;
import com.syu.util.WeatherUtils;
import com.syu.util.WindowHost;
import com.syu.util.WindowHostActivityView;
import com.syu.util.WindowHostAvReaper;
import com.syu.util.WindowUtil;
import com.syu.utils.W3Utils;
import com.syu.weather.WeatherDescription;
import com.syu.weather.WeatherManager;
import com.syu.widget.TimeUpdateReceiver;

import org.litepal.LitePal;

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import cn.kuwo.autosdk.api.KWAPI;
import cn.kuwo.autosdk.api.OnPlayerStatusListener;
import cn.kuwo.autosdk.api.PlayState;
import cn.kuwo.autosdk.api.PlayerStatus;
import cn.kuwo.autosdk.bean.Music;
import share.Config;
import share.ResValue;

public class Launcher extends AppCompatActivity implements View.OnClickListener, View.OnLongClickListener, LauncherModel.Callbacks, View.OnTouchListener, PropertyChangeListener, LauncherAppWidgetHost.OnWidgetClickListener {
    /** Opening the wallpaper picker; see that class. */
    final LauncherWallpaperPicker mWallpaperPicker = new LauncherWallpaperPicker(this);

    /** The radio widget; see that class. */
    final LauncherRadioWidget mRadioWidget = new LauncherRadioWidget(this);

    /** The music widget and the music bar; see that class. */
    final LauncherMusicWidget mMusicWidget = new LauncherMusicWidget(this);

    /** The bottom and left app bars; see that class. */
    final LauncherAppBars mAppBars = new LauncherAppBars(this);

    /** The PiP swap buttons (FabOverlayService); see that class. */
    final LauncherFab mFab = new LauncherFab(this);

    /** Asks the user for the permissions, one step per resume; see that class. */
    final LauncherPermissionFlow mPermissionFlow = new LauncherPermissionFlow(this);

    /** Starts the PiP panes from the launcher's side; see that class. */
    final LauncherPipStarter mPipStarter = new LauncherPipStarter(this);
    volatile PipStartupCoordinator mColdPip;

    /** What the launcher does when the device wakes; see that class. */
    final LauncherWake mDeviceWake = new LauncherWake(this);

    /** Repairs the home screen layout after home, focus and wake; see that class. */
    final HomeLayoutRecovery mHomeRecovery = new HomeLayoutRecovery(this);

    /** Weather on the home screen; see that class. */
    final LauncherWeather mHomeWeather = new LauncherWeather(this);

    private NextViewPass pendingDraw;
    static final boolean DEBUG_RESUME_TIME = false;
    static final boolean DEBUG_WIDGETS = true;
    static final String DUMP_STATE_PROPERTY = "launcher_dump_state";
    private static final int EXIT_SPRINGLOADED_MODE_LONG_TIMEOUT = 600;
    static final String INTENT_EXTRA_IGNORE_LAUNCH_ANIMATION = "com.android.launcher66.intent.extra.shortcut.INGORE_LAUNCH_ANIMATION";
    static final boolean LOGD = false;
    private static final String PREFERENCES = "launcher.preferences";
    private static final int REQUEST_BIND_APPWIDGET = 11;
    private static final int REQUEST_FOLDER_APPS = 12;
    private Intent mPendingFolderApps;
    private static final int REQUEST_CREATE_APPWIDGET = 5;
    private static final int REQUEST_CREATE_SHORTCUT = 1;
    private static final int REQUEST_PICK_APPLICATION = 6;
    private static final int REQUEST_PICK_APPWIDGET = 9;
    private static final int REQUEST_PICK_SHORTCUT = 7;
    private static final int REQUEST_PICK_WALLPAPER = 10;
    private static final String RUNTIME_STATE = "launcher.state";
    private static final String RUNTIME_STATE_CURRENT_SCREEN = "launcher.current_screen";
    private static final String RUNTIME_STATE_PENDING_HALF_CELL = "launcher.add_half_cell";
    private static final String RUNTIME_STATE_PENDING_ADD_CELL_X = "launcher.add_cell_x";
    private static final String RUNTIME_STATE_PENDING_ADD_CELL_Y = "launcher.add_cell_y";
    private static final String RUNTIME_STATE_PENDING_ADD_CONTAINER = "launcher.add_container";
    private static final String RUNTIME_STATE_PENDING_ADD_SCREEN = "launcher.add_screen";
    private static final String RUNTIME_STATE_PENDING_ADD_SPAN_X = "launcher.add_span_x";
    private static final String RUNTIME_STATE_PENDING_ADD_SPAN_Y = "launcher.add_span_y";
    private static final String RUNTIME_STATE_PENDING_ADD_WIDGET_INFO = "launcher.add_widget_info";
    private static final String RUNTIME_STATE_PENDING_FOLDER_RENAME = "launcher.rename_folder";
    private static final String RUNTIME_STATE_PENDING_FOLDER_RENAME_ID = "launcher.rename_folder_id";
    private static final String RUNTIME_STATE_PENDING_ADD_WIDGET_ID = "launcher.add_widget_id";
    static final int SCREEN_COUNT = 5;
    public static final String SHOW_WEIGHT_WATCHER = "debug.show_mem";
    private static final long SERVICE_RUNNING_CACHE_MS = 15000L;
    private static final long FAST_HOME_RESUME_DEFER_MS = 450L;
    private static final long FAST_HOME_PIP_DEFER_MS = 1000L;
    /** The pauses this long after a wake say in the log what took the screen (the 7870's ROM pauses the launcher often then). */
    private static final long PAUSE_AFTER_WAKE_LOG_MS = 30000L;
    private static final long WORKSPACE_NULL_LOADER_THROTTLE_MS = 1200L;
    static final String TAG = "Launcher";
    private static boolean sKwapiSkipLogged;
    /** The night bits of the configuration the launcher last saw; see onConfigurationChanged(). */
    private int mUiNightMode;
    private static final String TOOLBAR_ICON_METADATA_NAME = "com.android.launcher.toolbar_icon";
    private static final String TOOLBAR_VOICE_SEARCH_ICON_METADATA_NAME = "com.android.launcher.toolbar_voice_search_icon";
    String state;
    boolean userLayout;
    boolean verticalBar;
    private KWAPI kwAPi;
    public TextView mAllAppView;
    /** The current instance. Also read by ColdStart from its guard thread, hence volatile. */
    public static volatile Launcher mLauncher;
    public LauncherModel mModel;
    public Workspace mWorkspace;
    public boolean sNightMode;
    public View wallpaperButton;
    public View widgetButton;
    public View settingsButton;
    public View wallpaperButtonWidgets;
    public View settingsButtonWidgets;
    LauncherApplication app;
    private ProgressBar btavProgress;
    public int carSpeed;
    RelativeLayout firstLayout;
    private Button kuwomusic_next;
    private Button kuwomusic_playpause;
    private Button kuwomusic_prev;
    View mAllAppsButton;
    private LauncherAppWidgetHost mAppWidgetHost;
    private AppWidgetManager mAppWidgetManager;
    private AppsCustomizePagedView mAppsCustomizeContent;
    private long mDrawerOpeningAt = -1;

    void noteDrawerTransition(boolean toWorkspace) {
        if (BuildConfig.DEBUG) mDrawerOpeningAt = toWorkspace ? -1 : SystemClock.uptimeMillis();
    }

    void drawerIconDrawn(View icon) {
        if (mDrawerOpeningAt < 0 || !icon.isShown() || !isAppsCustomizeVisibleOrOpening()) return;
        long now = SystemClock.uptimeMillis();
        Log.d(TAG, "Drawer first icon drawn " + (now - mDrawerOpeningAt) + " ms after opening (uptime " + now + ")");
        mDrawerOpeningAt = -1;
    }
    public AppsCustomizeTabHost mAppsCustomizeTabHost;
    private long mAutoAdvanceSentTime;
    private MyAutoMapReceiver mAutoMap;
    private int mBrightLevel;
    private TextView mBtavAlbum;
    private TextView mBtavAritst;
    private View mBtavIcon;
    private TextView mBtavName;
    private Button mBtavNextButton;
    private Button mBtavPlayPauseButton;
    private Button mBtavPrevButton;
    private View mBtavView;
    private ImageView mCamera_DisImageView;
    private TextView mCamera_DisView;
    private ImageView mCarLightView;
    private TextView mCurCityView;
    public WeatherDescription mCurDescription;
    private TextView mCurDis_AllView;
    private TextView mCurDis_RemainView;
    private TextView mCurDis_SurplusView;
    private TextView mCurRemainTimeView;
    private TextView mCurRoadNameView;
    private TextView mCurSpeedView;
    public DragController mDragController;
    DragLayer mDragLayer;
    /** Round 35: the menu of a long-pressed item; made at the first long press. */
    private ItemMenu mItemMenu;
    /** Round 35: the dialog with all of an app's notifications, while it is open. */
    private NotificationsDialog mNotificationsDialog;
    private ImageView mDynamicTrailView;
    private Bitmap mFolderIconBitmap;
    private Canvas mFolderIconCanvas;
    private ImageView mFolderIconImageView;
    private FolderInfo mFolderInfo;
    final Folder.CellMeasurements folderCells = new Folder.CellMeasurements();
    private View.OnTouchListener mHapticFeedbackTouchListener;
    public Hotseat mHotseat;
    private TextView mHotseatApps;
    private IconCache mIconCache;
    private LayoutInflater mInflater;
    private View mInitNaviInfoView;
    private TextView mKwArtist;
    private TextView mKwMusicName;
    public boolean mKwPlayState;
    private View mLauncherView;
    boolean mHorizontalBarSnapshotSaved;
    long mSavedHorizontalBarSnapshotSignature;
     private ImageView mMapbgUnitView;
    private TextView mMiuDrive;
    private View mMusicIcon;
    private ImageView mNaviMycar;
    private View mNaviRunView;
    private View mNaviView;
    private TextView mNextRoadNameView;
    private boolean mOnResumeNeedsLoad;
    private View mOverviewPanel;
    private View mPageBTAV;
    private View mPageMusic;
    private View mPageRadio;
    private View mPageTime;
    boolean mPaused;
    private AppWidgetProviderInfo mPendingAddWidgetInfo;    
    private int mPendingAddWidgetId = -1;
    /**
     * No longer created. It was never given a data source nor started (only stop/reset/release and
     * a seekTo() fallback that did nothing on an idle player), yet every onResume() created one and
     * every onPause()/onStop() released it -- two calls into the audioserver per round, which block
     * the main thread while the audioserver hangs at boot. The null-checked uses below stay no-ops.
     */
    private MediaPlayer mPlayer;
    private View mQsbBar;
    View mRadioIcon;
    private boolean mRestoring;
    private Bundle mSavedInstanceState;
    private Bundle mSavedState;
    private SearchDropTargetBar mSearchDropTargetBar;
    private AnimatorSet mStateAnimation;
    private Stats mStats;
    private ImageView mTurnIconView;
    private TurntableView3 mTurntableView;
    private TextView mTvApps;
    private TextView mTvAux;
    private TextView mTvBt;
    private TextView mTvBtPhoneName;
    private TextView mTvCalculator;
    private TextView mTvCanbus;
    private TextView mTvCar;
    private TextView mTvDVR;
    private TextView mTvEq;
    private TextView mTvFile;
    private TextView mTvGallery;
    private TextView mTvGuide;
    private TextView mTvMovie;
    TextView mTvMusic;
    private TextView mTvNavi;
    private TextView mTvPerson;
    TextView mTvRadio;
    private TextView mTvSettings;
    private TextView mTvSpeed;
    private String mVideoPlayState;
    private boolean mWaitingForResult;
    private BubbleTextView mWaitingForResume;
    private View mWeather;
    private View mWeightWatcher;
    private ArrayList<Object> mWidgetsAndShortcuts;
    public View pipViews;
    long preOnResumeTime;
    public boolean showKuwoContent;
    RemoteTools tools;
    private TextView tvBtavCurTime;
    private TextView tvBtavTotalTime;
    private Button video_next;
    private Button video_playpause;
    private Button video_prev;
    TextView weatherCity;
    public TextView weatherCity1;
    ImageView weatherImg;
    public ImageView weatherImg1;
    TextView weatherTemp;
    public TextView weatherTemp1;
    TextView weatherTempRange;
    TextView weatherTempRange1;
    TextView weatherWeather;
    public TextView weatherWeather1;
    TextView weatherWind;
    /** The widget host's id: the same in every start (WidgetHostId), a constant that no start order can change. */
    static final int APPWIDGET_HOST_ID = WidgetHostId.ID;
    private static final Object sLock = new Object();
    private static final Object sServiceRunningCacheLock = new Object();
    private static final Map<String, Boolean> sServiceRunningCache = new HashMap<>();
    private static final Map<String, Long> sServiceRunningCacheTime = new HashMap<>();
    private static int sScreen = 0;
    private static int NEW_APPS_PAGE_MOVE_DELAY = HttpURLConnection.HTTP_INTERNAL_ERROR;
    private static int NEW_APPS_ANIMATION_INACTIVE_TIMEOUT_SECONDS = 5;
    private static int NEW_APPS_ANIMATION_DELAY = HttpURLConnection.HTTP_INTERNAL_ERROR;
    private static boolean sPausedFromUserAction = false;
    private static LocaleConfiguration sLocaleConfiguration = null;
    private static HashMap<Long, FolderInfo> sFolders = new HashMap<>();
    private static Drawable.ConstantState[] sGlobalSearchIcon = new Drawable.ConstantState[2];
    private static Drawable.ConstantState[] sVoiceSearchIcon = new Drawable.ConstantState[2];
    private static Drawable.ConstantState[] sAppMarketIcon = new Drawable.ConstantState[2];
    static final ArrayList<String> sDumpLogs = new ArrayList<>();
    private static ArrayList<ComponentName> mIntentsOnWorkspaceFromUpgradePath = null;
    private static ArrayList<PendingAddArguments> sPendingAddList = new ArrayList<>();
    static final String FORCE_ENABLE_ROTATION_PROPERTY = "launcher_force_rotate";
    public static boolean sForceEnableRotation = isPropertyEnabled(FORCE_ENABLE_ROTATION_PROPERTY);
    public int mainState = 0;
    private int count = 0;
    public int btTotalTime = 0;
    public int btCurTime = 0;
    public String btName = null;
    public String btArtist = null;
    public int btavState = 0;
    public int phoneState = 0;
    boolean isfirstlayout = false;
    public State mState = State.WORKSPACE;
    private BroadcastReceiver mCloseSystemDialogsReceiver = new CloseSystemDialogsIntentReceiver(this, null);
    private final ContentObserver mWidgetObserver = new AppWidgetResetObserver();
    public Handler handler = new Handler(Looper.getMainLooper());
    private ItemInfo mPendingAddInfo = new ItemInfo();
    private int[] mTmpAddItemCellCoordinates = new int[2];
    private Map<String, View> customViewMap = new HashMap<>();
    private boolean mAutoAdvanceRunning = false;
    private State mOnResumeState = State.NONE;
    /**
     * The keys typed on the home screen. Made with the activity, not in onCreate(): a relaunch that keeps its window
     * (recreate() on the A55, 2026-12-14) attaches the views inside setContentView(), and the Workspace's
     * onWindowVisibilityChanged() clears this text there, before onCreate() reached the line that used to make it.
     * No storage is read here, so it may be a field initializer (DirectBootPlan).
     */
    private final SpannableStringBuilder mDefaultKeySsb = new SpannableStringBuilder();
    boolean mWorkspaceLoading = true;
    private int mWidgetProviderHits, mWidgetProviderReads;
    private ArrayList<Runnable> mBindOnResumeCallbacks = new ArrayList<>();
    private ArrayList<Runnable> mOnResumeCallbacks = new ArrayList<>();
    private boolean mUserPresent = true;
    private boolean mVisible = false;
    public boolean mHasFocus = false;
    private boolean mAttached = false;
    private long mAutoAdvanceTimeLeft = -1;
    private HashMap<View, AppWidgetProviderInfo> mWidgetsToAdvance = new HashMap<>();

    /**
     * Host views already inflated, keyed by widget id.
     *
     * Not stored on LauncherAppWidgetInfo, because bindWorkspace() begins with
     * unbindWorkspaceItemsOnMainThread(), which calls item.unbind() and nulls item.hostView on
     * every widget -- so the item cannot remember anything across a load. This cache is owned by
     * the activity and is dropped in startBinding(), i.e. exactly when removeAllWorkspaceScreens()
     * makes the views invalid.
     */
    private final android.util.SparseArray<AppWidgetHostView> mBoundWidgetViews =
            new android.util.SparseArray<>();
    private final ArrayList<Integer> mSynchronouslyBoundPages = new ArrayList<>();
    private Rect mRectForFolderAnimation = new Rect();
    SharedPreferences mPrefs;
    /** The screen of every custom element, from the last screen plan of the model. */
    private EnumMap<CustomElement, Long> mCustomElementScreens;
	boolean fytData = true;  
    // Request codes of the permission flow, see PermissionStep.
    static final int REQUEST_CODE_WRITE_SETTINGS = 1003;
    static final int REQUEST_CODE_STORAGE = 1004;
    static final int REQUEST_CODE_OVERLAY = 1006;
    static final int REQUEST_CODE_NOTIFICATION_ACCESS = 1007;
    static final int REQUEST_CODE_INSTALL_PACKAGES = 1008;
    static final int REQUEST_CODE_ALL_FILES = 1009;
    static final int REQUEST_CODE_ACCESSIBILITY = 1010;
    Helpers helpers = new Helpers();
    LinearLayout bottomButtons;
    LinearLayout bottomButtonsWidgets;
    private MainViewModel mViewModel;
    private final AtomicBoolean atomicOnCreate = new AtomicBoolean(false);
    /**
     * Times the first Launcher of the process from the end of Application.onCreate() to its first
     * frame on screen, logged in one line (see logFirstFrame()); null for later instances and
     * once that frame is out.
     */
    private StartupSteps mStartupSteps;
    StartupTiming.Layout startupLayout;
    public boolean onResumePip = false;
    public boolean allowPip = false;
    private volatile WindowHost mWindowHost;
    boolean onBackPip = false;
    boolean onWorkspacePip = false;
    // Status bar swipe strip (StatusBarSwipeDetector): runs only while the launcher is resumed.
    // onResume() and onPause() both (re)schedule this one runnable, so the latest state wins.
    private static final long SWIPE_DETECTOR_SYNC_DELAY_MS = 500L;
    private final Runnable mSyncStatusBarSwipeDetector = this::syncStatusBarSwipeDetector;
    private boolean mNightModeServiceStartPending = false;
    private boolean mCanbusServiceStartPending = false;
    private boolean isRecreateActive = false;
    private boolean mHomeButtonPressed = false;
    /**
     * Startup work the first screen does not need waits until this ROM's boot-time stall is over
     * (see ColdStart.BOOT_STALL_OVER_UPTIME_MS); 0 when the launcher is not booting.
     */
    /** Delay after bindAllApplications() before the widget list is sorted. */
    private static final long WIDGET_SORT_DELAY_MS = 5000L;
    /** The widget list is sorted at the latest this long after onCreate(). */
    private static final long WIDGET_SORT_BACKSTOP_MS = 30_000L;

    private static final long WIDGET_CHANGE_BATCH_MS = 500L;
    private final OnePending mWidgetList = new OnePending();
    private final Runnable mStartWidgetSortRunnable = () -> startWidgetSort("scheduled");

    /**
     * Every HealthLine.INTERVAL_MS one line of the process's health in the log, from counters in memory only (round
     * 32: the launcher got slower after hours; the lines before a restart show what grew).
     */
    private final Runnable mHealthLine = new Runnable() {
        @Override
        public void run() {
            Runtime runtime = Runtime.getRuntime();
            WidgetPreviewLoader previews = mAppsCustomizeContent != null
                    ? mAppsCustomizeContent.mWidgetPreviewLoader : null;
            Log.i(TAG, HealthLine.format(
                    android.os.SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime(),
                    runtime.totalMemory() - runtime.freeMemory(), runtime.maxMemory(),
                    android.os.Debug.getNativeHeapAllocatedSize(), Thread.activeCount(),
                    previews != null ? previews.cachedBytes() : -1, mAppBars.mAppIconBitmapCache.size()));
            mHandler.postDelayed(this, HealthLine.INTERVAL_MS);
        }
    };

    /**
     * Only the picker needs this list. Its first query covers package and provider changes during
     * boot. Opening the picker or the item menu can start it ahead of the timer.
     * Started right at onCreate() it was costly: getInstalledProviders() unparcels hundreds of
     * providers under the global Parcel creator lock and the comparator creates every package's
     * Resources, and a MIN_PRIORITY thread holding that lock made main, RenderThread and the
     * loader wait (4x "Long monitor contention", up to 609 ms, in the first seconds of a boot).
     * Later notifications share a short wait. OnePending keeps queries from overlapping.
     */
    private void startWidgetSort(String reason) {
        if (isDestroyed() || isFinishing() || mAppsCustomizeContent == null) return;
        if ("scheduled".equals(reason)) {
            long delay = mWidgetList.scheduledDelay(SystemClock.uptimeMillis(), DrawerIcons.preparingFirstPictures());
            if (delay > 0) {
                mHandler.removeCallbacks(mStartWidgetSortRunnable);
                mHandler.postDelayed(mStartWidgetSortRunnable, delay);
                return;
            }
        }
        if (!mWidgetList.start()) return;
        mHandler.removeCallbacks(mStartWidgetSortRunnable);
        Thread widgetSort = new Thread(() -> {
            long start = SystemClock.uptimeMillis();
            try {
                ArrayList<Object> sorted = LauncherModel.getSortedWidgetsAndShortcuts(Launcher.this);
                Log.d(TAG, "Widget list sorted (" + reason + ") in " + (SystemClock.uptimeMillis() - start) + " ms");
                runOnUiThread(() -> finishWidgetSort(sorted));
            } catch (RuntimeException e) {
                Log.w(TAG, "Could not load the widget picker", e);
                runOnUiThread(() -> finishWidgetSort(null));
            }
        }, "LauncherWidgetSort");
        widgetSort.setPriority(Thread.MIN_PRIORITY);
        widgetSort.start();
    }

    @Override
    public void onWidgetListChanged() {
        if (mModel != null) mModel.widgetProvidersChanged();
        mWidgetList.changedAt(SystemClock.uptimeMillis());
        if (!isDestroyed() && !isFinishing() && mWidgetList.request()) {
            mHandler.postDelayed(mStartWidgetSortRunnable, WIDGET_CHANGE_BATCH_MS);
        }
    }

    private void finishWidgetSort(ArrayList<Object> sorted) {
        if (isDestroyed() || isFinishing()) return;
        if (mWidgetList.finish(sorted != null)) {
            mHandler.postDelayed(mStartWidgetSortRunnable, WIDGET_CHANGE_BATCH_MS);
        }
        if (sorted != null) bindPackagesUpdated(sorted);
    }

    static long bootStallDelayMs() {
        return ColdStart.bootStallDelayMs();
    }

    /** Blocks LauncherNotify re-registration once onDestroy() has run. */
    private volatile boolean mNotifyRefreshersReleased = false;
    private boolean mHomeWorkspaceRefreshHandled = false;
    private boolean mHomeFromAllAppsPending = false;
    private boolean mFastHomeResumePending = false;
    private boolean mRefreshersRegistered = false;
    private long mLastWorkspaceNullLoaderMs = 0L;
    private long mLastForceReloadMs = 0L;
    private static final long FORCE_RELOAD_THROTTLE_MS = 1500L;
    private Runnable mFastHomeDeferredResumeRunnable;
    private Runnable mFastHomeDeferredPipRunnable;
    boolean widgetBar = false;
    private DeviceProfile grid;
    private static final AtomicLong LAST_PROCESSED_NONCE = new AtomicLong(-1L);
    final Executor bg = Executors.newSingleThreadExecutor();
    int orientation;
    boolean floatingButton = false;
    private boolean statusBarSwipeDetection = false;

    public static int calculatedStatsWidth;
    public static int calculatedStatsHeight;
    public static int calculatedPipMinHeight;
    public static int calculatedPipMinWidth;
    public static int calculatedDateMinHeight; 
    public static int calculatedDateMinWidth;
    public static int calculatedMusicMinHeight;
    public static int calculatedMusicMinWidth;
    public static int calculatedRadioMinHeight;
    public static int calculatedRadioMinWidth;
    public static int calculatedVerticalBarWidth;
    /** The orientation {@link #calculatedVerticalBarWidth} was worked out for. */
    static boolean sLayoutPortrait;
    public static int orientationDimension;
    public static int orientedWidth;
    public static int screenWidth;
    public static int screenHeight;
    public static int textSizeBasic;
    public static int widgetTextSizeBasic;
    public static int textSizeTitle;
    public static int textSizeArtist;
    public static int textSizeWorkspace;
    public static int radioButtonHeight;
    public static int radioButtonWidth;
    public static int radioTextFrequency;
    public static int analogwidth;
    public static int analogheight;
    public static int digit_clock_width;
    public static int digit_clock_height;
    public static int dot_clock_width;
    public static int dot_clock_height;
    public static int app_icon_size;
    public static int icon_size;
    public static int apps_customize_page_view_margin_top;
    public static int apps_customize_page_view_margin_bottom;
    public static int verticalBarIconMargin;
    public static int horizontalBarIconMargin;
    public static int workspaceIconAndFolderSize;
    public static int workspaceTopPadding;    
    public static int allAppsIconTextSize;
    public static int mainScreenIconTextSize;

    public DeviceProfile getDeviceProfile() {
        return grid;
    }

    private Runnable mBuildLayersRunnable = new Runnable() { 
        @Override
        public void run() {
            if (Launcher.this.mWorkspace != null) {
                Launcher.this.mWorkspace.buildPageHardwareLayers();
            }
        }
    };

    Runnable runnable_register = new Runnable() { 
        @Override
        public void run() {
            TimeUpdateReceiver.register(Launcher.mLauncher);
            SysCalls.sendBroadcast(Launcher.this, new Intent(TimeUpdateReceiver.SHOW_TIME));
        }
    };

    private OnPlayerStatusListener onRefreshKwStatus = new OnPlayerStatusListener() { 
        private int[] $SWITCH_TABLE$cn$kuwo$autosdk$api$PlayerStatus;

            int[] $SWITCH_TABLE$cn$kuwo$autosdk$api$PlayerStatus() {
            int[] iArr = $SWITCH_TABLE$cn$kuwo$autosdk$api$PlayerStatus;
            if (iArr == null) {
                iArr = new int[PlayerStatus.values().length];
                try {
                    iArr[PlayerStatus.BUFFERING.ordinal()] = 3;
                } catch (NoSuchFieldError e) {
                }
                try {
                    iArr[PlayerStatus.INIT.ordinal()] = 1;
                } catch (NoSuchFieldError e2) {
                }
                try {
                    iArr[PlayerStatus.PAUSE.ordinal()] = 4;
                } catch (NoSuchFieldError e3) {
                }
                try {
                    iArr[PlayerStatus.PLAYING.ordinal()] = 2;
                } catch (NoSuchFieldError e4) {
                }
                try {
                    iArr[PlayerStatus.STOP.ordinal()] = 5;
                } catch (NoSuchFieldError e5) {
                }
                $SWITCH_TABLE$cn$kuwo$autosdk$api$PlayerStatus = iArr;
            }
            return iArr;
        }

        @Override
        public void onPlayerStatus(PlayerStatus status, Music music) {
            if (status != null) {
                switch ($SWITCH_TABLE$cn$kuwo$autosdk$api$PlayerStatus()[status.ordinal()]) {
                    case 2:
                        Launcher.this.mKwPlayState = true;
                        Launcher.this.showKuwoContent = true;
                        break;
                    case 3:
                    default:
                        Launcher.this.mKwPlayState = false;
                        Launcher.this.showKuwoContent = false;
                        break;
                    case 4:
                        Launcher.this.mKwPlayState = false;
                        Launcher.this.showKuwoContent = true;
                        break;
                }
            }
            if (Launcher.this.kuwomusic_playpause != null) {
                if (Launcher.this.mKwPlayState) {
                    Launcher.this.kuwomusic_playpause.setBackgroundResource(ResValue.getInstance().music_playpause_icon);
                } else {
                    Launcher.this.kuwomusic_playpause.setBackgroundResource(ResValue.getInstance().music_pause_icon);
                }
            }
            if (music == null) {
                return;
            }
            if (Launcher.this.mKwMusicName != null) {
                if (Launcher.this.showKuwoContent) {
                    Launcher.this.mKwMusicName.setText(music.name);
                } else {
                    Launcher.this.mKwMusicName.setText(R.string.car_kuwo);
                }
            }
            if (Launcher.this.mKwArtist != null) {
                if (Launcher.this.showKuwoContent) {
                    Launcher.this.mKwArtist.setText(music.artist);
                } else {
                    Launcher.this.mKwArtist.setText(R.string.music_author);
                }
            }
        }
    };
    public String str_toast = "";
    private BroadcastReceiver removeMusic = new BroadcastReceiver() { 
        @Override 
        public void onReceive(Context arg0, Intent intent) {
            String action = intent.getAction();
            if (("fyt".equals(mMusicWidget.mediaSource) || mMusicWidget.activeController == null) && "com.fyt.systemui.remove".equals(action)) {
                Bundle bundle = intent.getExtras();
                String packageName = bundle.getString("pkg");
                if ("com.syu.music".equals(packageName)) {
                    MusicService.state = false;
                    Launcher.this.handler.postDelayed(new Runnable() { 
                        @Override 
                        public void run() {
                            String[] strArr = new String[5];
                            if (MusicService.music_path != null && !MusicService.music_path.isEmpty() && MusicService.music_path.lastIndexOf("/") >= 0) {
                                if (fytData) { // from metadata
                                    strArr[0] = MusicService.music_name;
                                } else { // from file title
                                    File file = new File(MusicService.music_path);
                                    String filename = file.getName();
                                    mMusicWidget.musictitle = filename.substring(0, filename.lastIndexOf("."));
                                    strArr[0] = mMusicWidget.musictitle;
                                }
                                strArr[1] = MusicService.author_name;
                                strArr[2] = MusicService.state.toString();
                                strArr[3] = MusicService.album;
                                strArr[4] = MusicService.music_path;                                
                            } else {
                                strArr[0] = LauncherApplication.sApp.getResources().getString(R.string.music_name);
                                strArr[1] = LauncherApplication.sApp.getResources().getString(R.string.music_author);
                                strArr[2] = MusicService.state.toString();
                                strArr[4] = "/" + LauncherApplication.sApp.getResources().getString(R.string.music_author);             
                            }
                            LauncherNotify.NOTIFIER_MUSIC.set(null, new long[2], new float[]{0.0f, 0.0f}, strArr, MusicService.album_cover, mMusicWidget.mediaSource);
                        }
                    }, 1000L);
                } else if (FytPackage.GaodeACTION.equals(packageName)) {
                    Launcher.this.handler.postDelayed(new Runnable() { 
                        @Override
                        public void run() {
                            if (Launcher.this.mInitNaviInfoView != null && Launcher.this.mNaviRunView != null) {
                                Launcher.this.mInitNaviInfoView.setVisibility(View.VISIBLE);
                                Launcher.this.mNaviRunView.setVisibility(View.GONE);
                            }
                            if (Launcher.this.mTurnIconView != null) {
                                Launcher.this.mTurnIconView.setImageResource(ResValue.getInstance().default_icon);
                            }
                            if (Launcher.this.mCurCityView != null) {
                                Launcher.this.mCurCityView.setText("");
                            }
                            if (Launcher.this.mCurDis_RemainView != null) {
                                Launcher.this.mCurDis_RemainView.setText(Utils.getNameToStr("car_distance"));
                            }
                            if (Launcher.this.mCurDis_AllView != null) {
                                Launcher.this.mCurDis_AllView.setText("0");
                            }
                            if (Launcher.this.mCurDis_SurplusView != null) {
                                Launcher.this.mCurDis_SurplusView.setText("0km");
                            }
                            if (Launcher.this.mCamera_DisView != null) {
                                Launcher.this.mCamera_DisView.setText("");
                            }
                            if (Launcher.this.mCamera_DisImageView != null) {
                                Launcher.this.mCamera_DisImageView.setVisibility(View.GONE);
                            }
                            if (Launcher.this.mCurRemainTimeView != null) {
                                Launcher.this.mCurRemainTimeView.setText("");
                            }
                            if (Launcher.this.mNextRoadNameView != null) {
                                Launcher.this.mNextRoadNameView.setText(Utils.getNameToStr("car_realnavi"));
                            }
                            if (Launcher.this.mNaviMycar != null) {
                                Launcher.this.mNaviMycar.setVisibility(View.VISIBLE);
                            }
                            if (Launcher.this.mCurSpeedView != null) {
                                Launcher.this.mCurSpeedView.setText("0km/h");
                            }
                        }
                    }, 1000L);
                }
            }
        }
    };
    private IUiRefresher refreshBtav = new IUiRefresher() { 
        @Override
        public void onRefresh(int[] ints, long[] lngs, float[] flts, String[] strs, byte[] byts, String source) {
            String musicName = null;
            String artist = null;
            if (strs != null && strs.length > 1) {
                musicName = strs[0];
                artist = strs[1];
            }
            if (musicName != null && !musicName.equals("") && !musicName.trim().equals("") && Launcher.this.mBtavName != null) {
                Launcher.this.mBtavName.setText(musicName);
            }
            if (artist != null && !artist.equals("") && Launcher.this.mBtavAritst != null) {
                Launcher.this.mBtavAritst.setText(artist);
            }
        }
    };
    IUiRefresher refreshDvr = new IUiRefresher() { 
        @Override
        public void onRefresh(int[] ints, long[] lngs, float[] flts, String[] strs, byte[] byts, String source) {
            if (ints != null && ints.length > 0) {
                int mDvrRecState = ints[0];
                if (mDvrRecState == 1) {
                    if (Launcher.this.getCustomView(Config.WS_Dvr_Rec) != null) {
                        Launcher.this.getCustomView(Config.WS_Dvr_Rec).setBackgroundResource(ResValue.getInstance().dvr_stop_btn);
                    }
                } else if (mDvrRecState == 0 && Launcher.this.getCustomView(Config.WS_Dvr_Rec) != null) {
                    Launcher.this.getCustomView(Config.WS_Dvr_Rec).setBackgroundResource(ResValue.getInstance().dvr_rec_btn);
                }
            }
        }
    };
    private IUiRefresher refreshNaviState = new IUiRefresher() { 
        @Override
        public void onRefresh(int[] ints, long[] lngs, float[] flts, String[] strs, byte[] byts, String source) {
            Launcher.this.handleNaviState();
        }
    };
    private IUiRefresher refreshNaviView = new IUiRefresher() { 
        @Override
        public void onRefresh(int[] ints, long[] lngs, float[] flts, String[] strs, byte[] byts, String source) {
            Launcher.this.handleView();
        }
    };
    private int volume = -1;
    private Callback.OnRefreshLisenter refreshMain = new Callback.OnRefreshLisenter() {
        @Override 
        public void onRefresh(int updateCode, int[] ints, float[] flts, String[] strs) {
            if (updateCode == 0) {
                if (ints != null && ints.length > 0) {
                    NotificationListener mediaListener = NotificationListener.getInstance();
                    if (mediaListener != null) {
                        mediaListener.onMcuChannelChanged(ints[0]);
                    }
                    if (Launcher.this.mRadioWidget.mRadioPauseButton != null) {
                        if (ints[0] == 1) {
                            Launcher.this.mRadioWidget.mRadioPauseButton.setBackgroundResource(ResValue.getInstance().radio_playpause_icon);
                        } else {
                            Launcher.this.mRadioWidget.mRadioPauseButton.setBackgroundResource(ResValue.getInstance().radio_pause_icon);
                        }
                    }
                    if (LauncherApplication.sApp.getResources().getBoolean(R.bool.worksapce_switch_widget)) {
                        switch (ints[0]) {
                            case 1:
                                if (Launcher.this.mPageRadio != null && Launcher.this.mPageRadio.getVisibility() != View.VISIBLE) {
                                    LogPreview.show("mPageRadio != null");
                                    Launcher.this.mPageRadio.setVisibility(View.VISIBLE);
                                    if (Launcher.this.mPageTime != null) {
                                        Launcher.this.mPageTime.setVisibility(View.GONE);
                                    }
                                    if (Launcher.this.mPageMusic != null) {
                                        Launcher.this.mPageMusic.setVisibility(View.GONE);
                                    }
                                    if (Launcher.this.mPageBTAV != null) {
                                        Launcher.this.mPageBTAV.setVisibility(View.GONE);
                                        break;
                                    }
                                }
                                break;
                            case 3:
                                if (Launcher.this.mPageBTAV != null && Launcher.this.mPageBTAV.getVisibility() != View.VISIBLE) {
                                    LogPreview.show("mPageBTAV != null");
                                    Launcher.this.mPageBTAV.setVisibility(View.VISIBLE);
                                    if (Launcher.this.mPageTime != null) {
                                        Launcher.this.mPageTime.setVisibility(View.GONE);
                                    }
                                    if (Launcher.this.mPageRadio != null) {
                                        Launcher.this.mPageRadio.setVisibility(View.GONE);
                                    }
                                    if (Launcher.this.mPageMusic != null) {
                                        Launcher.this.mPageMusic.setVisibility(View.GONE);
                                        break;
                                    }
                                }
                                break;
                            case 8:
                                if (Launcher.this.mPageMusic != null && Launcher.this.mPageMusic.getVisibility() != View.VISIBLE) {
                                    LogPreview.show("mPageMusic != null");
                                    Launcher.this.mPageMusic.setVisibility(View.VISIBLE);
                                    if (Launcher.this.mPageTime != null) {
                                        Launcher.this.mPageTime.setVisibility(View.GONE);
                                    }
                                    if (Launcher.this.mPageRadio != null) {
                                        Launcher.this.mPageRadio.setVisibility(View.GONE);
                                    }
                                    if (Launcher.this.mPageBTAV != null) {
                                        Launcher.this.mPageBTAV.setVisibility(View.GONE);
                                        break;
                                    }
                                }
                                break;
                            default:
                                if (Launcher.this.mPageTime != null && Launcher.this.mPageTime.getVisibility() != View.VISIBLE) {
                                    Launcher.this.mPageTime.setVisibility(View.VISIBLE);
                                    if (Launcher.this.mPageRadio != null) {
                                        Launcher.this.mPageRadio.setVisibility(View.GONE);
                                    }
                                    if (Launcher.this.mPageMusic != null) {
                                        Launcher.this.mPageMusic.setVisibility(View.GONE);
                                    }
                                    if (Launcher.this.mPageBTAV != null) {
                                        Launcher.this.mPageBTAV.setVisibility(View.GONE);
                                        break;
                                    }
                                }
                                break;
                        }
                        return;
                    }
                    return;
                }
                return;
            }
            if (updateCode == 50) {
                if (ints != null && ints.length > 0 && ints[0] == 0) {
                    if (Launcher.this.mInitNaviInfoView != null && Launcher.this.mNaviRunView != null) {
                        Launcher.this.mInitNaviInfoView.setVisibility(View.VISIBLE);
                        Launcher.this.mNaviRunView.setVisibility(View.GONE);
                    }
                    if (Launcher.this.mTurnIconView != null) {
                        Launcher.this.mTurnIconView.setImageResource(ResValue.getInstance().default_icon);
                    }
                    if (Launcher.this.mCurCityView != null) {
                        Launcher.this.mCurCityView.setText("");
                    }
                    if (Launcher.this.mCurDis_RemainView != null) {
                        Launcher.this.mCurDis_RemainView.setText(Utils.getNameToStr("car_distance"));
                    }
                    if (Launcher.this.mCurDis_AllView != null) {
                        Launcher.this.mCurDis_AllView.setText("0");
                    }
                    if (Launcher.this.mCurDis_SurplusView != null) {
                        Launcher.this.mCurDis_SurplusView.setText("0km");
                    }
                    if (Launcher.this.mCamera_DisView != null) {
                        Launcher.this.mCamera_DisView.setText("");
                    }
                    if (Launcher.this.mCurRemainTimeView != null) {
                        Launcher.this.mCurRemainTimeView.setText("");
                    }
                    if (Launcher.this.mCurRemainTimeView != null) {
                        Launcher.this.mCurRemainTimeView.setText("");
                    }
                    if (Launcher.this.mNextRoadNameView != null) {
                        Launcher.this.mNextRoadNameView.setText(Utils.getNameToStr("car_realnavi"));
                    }
                    if (Launcher.this.mNaviMycar != null) {
                        Launcher.this.mNaviMycar.setVisibility(View.VISIBLE);
                    }
                    if (Launcher.this.mCurSpeedView != null) {
                        Launcher.this.mCurSpeedView.setText("0km/h");
                        return;
                    }
                    return;
                }
                return;
            }
            if (updateCode == 4) {
                if (ints != null && ints.length > 0) {
                    if (ints[0] == 1) {
                        if (Launcher.this.mCarLightView != null) {
                            Launcher.this.mCarLightView.setBackgroundResource(ResValue.getInstance().navi_mycar2);
                            return;
                        }
                        return;
                    } else {
                        if (Launcher.this.mCarLightView != null) {
                            Launcher.this.mCarLightView.setBackgroundResource(ResValue.getInstance().navi_mycar1);
                            return;
                        }
                        return;
                    }
                }
                return;
            }
            if (updateCode == 101) {
                if (ints != null && ints.length > 0) {
                    Launcher.this.carSpeed = ints[0];
                    if (Launcher.this.carSpeed == 1) {
                        Launcher.this.carSpeed = 0;
                    }
                    if (Launcher.this.mTurntableView != null) {
                        Launcher.this.mTurntableView.setTargetWithAnim(Launcher.this.carSpeed * 100);
                    }
                    if (Launcher.this.mTvSpeed != null) {
                        Launcher.this.mTvSpeed.setText(String.valueOf(LauncherApplication.sApp.getResources().getString(R.string.car_speed)) + Launcher.this.carSpeed);
                    }
                    return;
                }
                return;
            }
            if (updateCode == 3) {
                if (ints != null && ints.length > 0) {
                    if (ints[0] == 0 && Launcher.this.volume > 0) {
                        Launcher.this.setSoundBtn();
                        return;
                    } else {
                        Launcher.this.setSoundCloseBtn();
                        return;
                    }
                }
                return;
            }
            if (updateCode == 2) {
                if (ints != null && ints.length > 0) {
                    Launcher.this.volume = ints[0];
                    if (Launcher.this.volume > 0) {
                        Launcher.this.setSoundBtn();
                        return;
                    } else {
                        Launcher.this.setSoundCloseBtn();
                        return;
                    }
                }
                return;
            }
            if (updateCode == 1000) {
                if (ints != null && ints.length > 0) {
                    int i = ints[0];
                    return;
                }
                return;
            }
            if (updateCode == 31 && ints != null && ints.length > 0) {
                Launcher.this.mBrightLevel = ints[0];
            }
        }
    };
    QSBScroller mQsbScroller = new QSBScroller() { 
        int scrollY = 0;

        @Override
        public void setScrollY(int scroll) {
            scrollY = scroll;
            if (Launcher.this.mWorkspace == null || Launcher.this.mSearchDropTargetBar == null) {
                return;
            }
            if (Launcher.this.mWorkspace.isOnOrMovingToCustomContent()) {
                Launcher.this.mSearchDropTargetBar.setTranslationY(-scrollY);
                Launcher.this.getQsbBar().setTranslationY(-scrollY);
            }
        }
    };
    private int[] images = {ResValue.getInstance().num00, ResValue.getInstance().num01, ResValue.getInstance().num02, ResValue.getInstance().num03, ResValue.getInstance().num04, ResValue.getInstance().num05, ResValue.getInstance().num06, ResValue.getInstance().num07, ResValue.getInstance().num08, ResValue.getInstance().num09};


    private IUiRefresher refreshVideo = new IUiRefresher() { 
        @Override
        public void onRefresh(int[] ints, long[] lngs, float[] flts, String[] strs, byte[] byts, String source) { 
            if (strs != null && strs.length > 0) {
                Launcher.this.mVideoPlayState = strs[0];
                if (Launcher.this.video_playpause != null && Launcher.this.mVideoPlayState != null) {
                    if ("true".equals(Launcher.this.mVideoPlayState)) {
                        Launcher.this.video_playpause.setBackgroundResource(ResValue.getInstance().music_playpause_icon);
                    } else if ("false".equals(Launcher.this.mVideoPlayState)) {
                        Launcher.this.video_playpause.setBackgroundResource(ResValue.getInstance().music_pause_icon);
                    }
                }
            }
        }
    };
    boolean bClear = false;
    Callback.OnRefreshLisenter refreshBtInfo = new Callback.OnRefreshLisenter() { 
        @Override
        public void onRefresh(int updateCode, int[] ints, float[] flts, String[] strs) {
            if (updateCode == 0) {
                if (strs != null && strs.length > 0) {
                    Launcher.this.btName = strs[0];
                    if (Launcher.this.mBtavName != null) {
                        if (Launcher.this.btName == null || Launcher.this.btName.isEmpty()) {
                            Launcher.this.mBtavName.setText(R.string.car_bt_music);
                        } else {
                            Launcher.this.mBtavName.setText(Launcher.this.btName);
                        }
                    }
                }
            } else if (updateCode == 1) {
                if (strs != null && strs.length > 0) {
                    Launcher.this.btArtist = strs[0];
                    if (Launcher.this.mBtavAritst != null) {
                        if (Launcher.this.btArtist == null || Launcher.this.btArtist.isEmpty()) {
                            Launcher.this.mBtavAritst.setText(R.string.music_author);
                        } else {
                            Launcher.this.mBtavAritst.setText(Launcher.this.btArtist);
                        }
                    }
                }
            } else if (updateCode == 26) {
                if (strs != null && strs.length > 0) {
                    String btAlbum = strs[0];
                    if (Launcher.this.mBtavAlbum != null) {
                        if (btAlbum == null || btAlbum.isEmpty()) {
                            Launcher.this.mBtavAlbum.setText(R.string.music_album);
                        } else {
                            Launcher.this.mBtavAlbum.setText(btAlbum);
                        }
                    }
                }
            } else if (updateCode == 2) {
                if (ints != null && ints.length > 0) {
                    Launcher.this.btTotalTime = ints[0];
                    String bttotal = Launcher.this.timeChangeParse(Launcher.this.btTotalTime);
                    if (Launcher.this.tvBtavTotalTime != null) {
                        if (bttotal == null || bttotal.isEmpty()) {
                            Launcher.this.tvBtavTotalTime.setText("00:00:00");
                        } else {
                            Launcher.this.tvBtavTotalTime.setText(bttotal);
                        }
                    }
                }
            } else if (updateCode == 28) {
                if (ints != null && ints.length > 0) {
                    Launcher.this.btCurTime = ints[0];
                    String btcur = Launcher.this.timeChangeParse(Launcher.this.btCurTime);
                    if (Launcher.this.tvBtavCurTime != null) {
                        if (btcur == null || btcur.equals("")) {
                            Launcher.this.tvBtavCurTime.setText("00:00:00");
                        } else {
                            Launcher.this.tvBtavCurTime.setText(btcur);
                        }
                    }
                    if (Launcher.this.btTotalTime <= 0) {
                        if (Launcher.this.btavProgress != null) {
                            Launcher.this.btavProgress.setProgress(0);
                        }
                    } else {
                        if (Launcher.this.btCurTime < 0) {
                            Launcher.this.btCurTime = 0;
                        }
                        int progressPercent = (Launcher.this.btCurTime * 1000) / Launcher.this.btTotalTime;
                        if (progressPercent < 5) {
                            if (Launcher.this.btavProgress != null) {
                                Launcher.this.btavProgress.setProgress(5);
                            }
                        } else if (Launcher.this.btavProgress != null) {
                            Launcher.this.btavProgress.setProgress(progressPercent);
                        }
                    }
                }
            } else if (updateCode == 13) {
                if (ints != null && ints.length > 0) {
                    Launcher.this.btavState = ints[0];
                    if (Launcher.this.btavState == 1) {
                        if (Launcher.this.mBtavPlayPauseButton != null) {
                            Launcher.this.mBtavPlayPauseButton.setBackgroundResource(ResValue.getInstance().btav_playpause_icon);
                        }
                    } else if (Launcher.this.mBtavPlayPauseButton != null) {
                        Launcher.this.mBtavPlayPauseButton.setBackgroundResource(ResValue.getInstance().btav_pause_icon);
                    }
                }
            } else if (updateCode == 9) {
                if (ints != null && ints.length > 0) {
                    Launcher.this.phoneState = ints[0];
                    if (ints[0] == 0) {
                        Launcher.this.bClear = true;
                        if (Launcher.this.btavProgress != null) {
                            Launcher.this.btavProgress.setProgress(0);
                        }
                        if (Launcher.this.tvBtavCurTime != null) {
                            Launcher.this.tvBtavCurTime.setText("00:00:00");
                        }
                        if (Launcher.this.tvBtavTotalTime != null) {
                            Launcher.this.tvBtavTotalTime.setText("00:00:00");
                        }
                    } else if (Launcher.this.bClear) {
                        if (Launcher.this.tools != null) {
                            Launcher.this.tools.notify(2, 2, 28);
                        }
                        Launcher.this.bClear = false;
                    }
                }
            } else if (updateCode == 7 && strs != null && strs.length > 0) {
                String btName2 = strs[0];
                if (Launcher.this.mTvBtPhoneName != null) {
                    if (btName2 == null || btName2.equals("")) {
                        Launcher.this.mTvBtPhoneName.setText(R.string.car_bt_notconnect);
                    } else {
                        String btNameend = String.valueOf(Launcher.this.getResources().getString(R.string.car_bt_connected)) + "\n" + btName2;
                        Launcher.this.mTvBtPhoneName.setText(btNameend);
                    }
                }
            }
        }
    };

    private BroadcastReceiver mReceiver = new BroadcastReceiver() { 
        @Override 
        public void onReceive(Context context, Intent intent) {
            if (intent != null && Intent.ACTION_WALLPAPER_CHANGED.equals(intent.getAction())) {
                prepareDrawerWallpaper(true);
                return;
            }
            if (intent.getAction() != null) {
                switch (intent.getAction()) {
                    case "android.intent.action.SCREEN_OFF":
                        Launcher.this.mUserPresent = false;
                        // The receiver is unregistered in onStop and can miss USER_PRESENT.
                        mDeviceWake.mWidgetBarWakeRefreshPending = true;
                        if (Launcher.this.mDragLayer != null) {
                            Launcher.this.mDragLayer.clearAllResizeFrames();
                        }
                        Launcher.this.updateRunning();
                        if (Launcher.this.mAppsCustomizeTabHost != null && Launcher.this.mPendingAddInfo.container == -1) {
                            Launcher.this.showWorkspace(true);
                        }
                        break;  
                    case Intent.ACTION_USER_PRESENT:
                        Launcher.this.mUserPresent = true;
                        Launcher.this.updateRunning();
                        mDeviceWake.scheduleWidgetBarWakeRefresh("userPresent");
                        break;                     
                    case WakeDetection.ACTION_WAKE_REFRESH:
                        mHomeRecovery.onWake(intent.getStringExtra("phase"));
                        break;
                    case Intent.ACTION_CLOSE_SYSTEM_DIALOGS:
                        String reason = intent.getStringExtra(Keys.SYSTEM_DIALOG_REASON_KEY);
                        if (reason != null) {
                            if (reason.equals(Keys.SYSTEM_DIALOG_REASON_HOME_KEY)) {
                                if (homeActionDone(DrawerHomeRule.Signal.HOME_KEY)) return;
                                mHomeButtonPressed = true;
                                // Before the drawer is closed below
                                homeKeepsPage(DrawerHomeRule.Signal.HOME_KEY);
                                mHomeWorkspaceRefreshHandled = false;
                                mHomeFromAllAppsPending = isAllAppsVisible()
                                        || (mAppsCustomizeTabHost != null
                                        && mAppsCustomizeTabHost.getVisibility() == View.VISIBLE);
                                AppListDialogFragment.dismissListDialog(getSupportFragmentManager());
                                AppListStatsDialogFragment.dismissListDialog(getSupportFragmentManager());
                                AppListPipDialogFragment.dismissListDialog(getSupportFragmentManager());
                                if (isOnMainWorkspaceScreen()) {
                                    mHomeFromAllAppsPending = false;
                                    mHomeWorkspaceRefreshHandled = mHomeRecovery.refreshWorkspaceAfterHome();
                                    mHomeRecovery.check("homeBroadcastMain", true);
                                    return;
                                }
                                // Only run the complex logic if we're not already on main workspace
                                if (!helpers.isInRecent() && !helpers.isListOpen()) {
                                    helpers.setPipStarted(true);
                                } 
                                helpers.setInAllApps(false);
                                helpers.setInWidgets(false);
                                helpers.setForegroundAppOpened(false);
                                if (helpers.isListOpen() || helpers.isInOverviewMode()) {
                                    helpers.setWasInRecents(false);
                                } else {
                                    helpers.setWasInRecents(true);
                                }
                                registerMusicRefresher();
                                
                                if (mWorkspace != null && mWorkspace.isInOverviewMode()) {
                                    showHotseat(true, true);
                                    mWorkspace.exitOverviewMode(true);
                                    updateWallpaperVisibility(true);
                                    helpers.setInOverviewMode(false);
                                }
                                mHomeWorkspaceRefreshHandled = mHomeRecovery.refreshWorkspaceAfterHome();
                                mHomeRecovery.check("homeBroadcast", true);
                                if (mHomeFromAllAppsPending && mHomeWorkspaceRefreshHandled) {
                                    mOnResumeState = State.NONE;
                                }
                            } else if (reason.equals(Keys.SYSTEM_DIALOG_REASON_RECENT_APPS)) {
                                helpers.setPipStarted(false);
                                helpers.setInAllApps(false);
                                helpers.setInWidgets(false);
                                registerMusicRefresher();
                            }                        
                        }
                        break; 
                    case "pause.button":
                        mMusicWidget.setPlayPauseIcon(true);   
                        break;          
                }
            }
        }
    };

    private boolean isOnMainWorkspaceScreen() {
        if (mWorkspace == null || mDragController == null) {
            return false;
        }
        return mState == State.WORKSPACE &&
               mWorkspace.getVisibility() == View.VISIBLE &&
               !mWorkspace.isInOverviewMode() && 
               !isAllAppsVisible() && 
               mWorkspace.getOpenFolder() == null &&
               !mDragController.isDragging() &&
               mWorkspace.getCurrentPage() == getStartPageIndex();
    }

    int getStartPageIndex() {
        // The creator's setting (the stock layout starts on its first page, D-85), and the page the workspace starts on
        // (StartPageRule): a page that does not exist is the first, or the home screen was never "the main one"
        int pages = mWorkspace != null ? mWorkspace.getChildCount() : 0;
        return com.android.launcher66.settings.StartPageRule.effective(
                CreatorPrefs.of(mPrefs).getString(Keys.START_PAGE, "1"), pages) - 1;
    }

    @Override public boolean isAppsCustomizeVisibleOrOpening() {
        return mState == State.APPS_CUSTOMIZE
                || mState == State.APPS_CUSTOMIZE_SPRING_LOADED
                || isAllAppsVisible()
                || (mAppsCustomizeTabHost != null
                && mAppsCustomizeTabHost.getVisibility() == View.VISIBLE);
    }












    void requestWorkspaceReloadFromRecovery(String source) {
        requestWorkspaceLoader(source, true);
    }


    /**
     * startBinding() / requestWorkspaceLoader() set mWorkspaceLoading, and only
     * finishBindingItems() clears it. A bind that is cut off in between (loader stopped, activity
     * state change) would leave it set for good, and everything that waits for the load to end
     * - custom elements, empty screen stripping, recreateView()'s reload - would wait with it.
     */
    private static final long WORKSPACE_LOADING_WATCHDOG_MS = 30000L;
    private final Runnable mWorkspaceLoadingWatchdog = this::onWorkspaceLoadingWatchdog;

    /** Every bind step proves the load is alive, so the watchdog only fires after silence. */
    /**
     * R2: a setting of look works on the views that are on the screen, whatever the launcher is doing: this listener
     * (kept in a field, registered in onCreate and removed in onDestroy, called on the main thread, also while the
     * launcher is paused) is the one place that asks WidgetStyler to put the look on them. It does not wait for the
     * rebuild after the settings, which can be skipped or late (see recreateView()).
     */
    private final SharedPreferences.OnSharedPreferenceChangeListener mWidgetStyleListener =
            (prefs, key) -> {
                // A fast HOME return can skip processPendingUpdateOnResume.
                if (Launcher.this.mSystemBars != null && ("transparent_navigation".equals(key)
                        || Keys.STATUS_BAR_BACKGROUND.equals(key) || Keys.STATUS_BAR_ICONS.equals(key)
                        || "show_status_bar".equals(key) || Keys.USER_LAYOUT.equals(key))) {
                    applySystemBarSettings();
                }
                if (WidgetStyler.isLookSetting(key)) {
                    WidgetStyler.apply(Launcher.this, "setting " + key);
                }
                // "App drawer: Rows / Columns" (F1): the pages are made again for the new grid
                if (mAppsCustomizeContent != null && (Keys.ALL_APPS_GRID_LONG.equals(key)
                        || Keys.ALL_APPS_GRID_SHORT.equals(key) || Keys.ALL_APPS_TEXT_SIZE.equals(key)
                        || GridMargins.DRAWER.owns(key)
                        || "drawer_icon_scale".equals(key) || IconLabels.DRAWER.equals(key)
                        || Keys.DRAWER_SCROLLBAR.equals(key) || IconPlace.DRAWER.equals(key)
                        || IconTarget.DRAWER.owns(key) || Keys.ALL_APPS_TEXT_COLOR.equals(key)
                        || Keys.BADGES_ENABLED.equals(key) || Keys.BADGES_POSITION.equals(key)
                        || Keys.USER_LAYOUT.equals(key))) {
                    // Refresh after BadgeModel has received the same preference change.
                    mAppsCustomizeContent.post(mAppsCustomizeContent::refreshGrid);
                }
                // "Icon shape" and its "Apply for horizontal/vertical bar": the bars bind their icons again
                if (IconTarget.HOME.owns(key) || Keys.ICON_SHAPE_HORIZONTAL_BAR.equals(key)
                        || Keys.ICON_SHAPE_VERTICAL_BAR.equals(key)
                        || Keys.USER_LAYOUT.equals(key)) {
                    mAppBars.refreshIconShapes();
                }
                // the tabs, the hidden apps, "Tab bar placement" (F4, F5, F6): the strip and the apps are made again
                if (mAppsCustomizeContent != null && (Keys.DRAWER_TABS.equals(key) || Keys.DRAWER_FOLDERS.equals(key)
                        || Keys.DRAWER_TAB_BAR_POSITION.equals(key) || Keys.USER_LAYOUT.equals(key))) {
                    mAppsCustomizeContent.syncTabs();
                }
                // "Allow widgets to overlap" and "Freeform widgets": the cells taken are counted anew; with the first
                // turned off the widgets that overlap are put on the grid again
                if (mWorkspace != null && (Keys.WIDGET_OVERLAP.equals(key) || Keys.WIDGET_FREEFORM.equals(key)
                        || Keys.USER_LAYOUT.equals(key))) {
                    if (Keys.WIDGET_OVERLAP.equals(key) && !FreeformWidgets.overlapOn(Launcher.this)) {
                        mWorkspace.refitWidgetsToGrid();
                    }
                    mWorkspace.onWidgetRulesChanged();
                }
            };

    private void noteWorkspaceBindProgress() {
        if (mWorkspaceLoading) {
            armWorkspaceLoadingWatchdog();
        }
    }

    private void armWorkspaceLoadingWatchdog() {
        mHandler.removeCallbacks(mWorkspaceLoadingWatchdog);
        mHandler.postDelayed(mWorkspaceLoadingWatchdog, WORKSPACE_LOADING_WATCHDOG_MS);
    }

    /**
     * What the watchdog has done for this return from the settings (WorkspaceLoadWatch decides): how often it
     * started the load again and how often it waited for a load that was alive. Both start over with each
     * reload asked for by recreateView().
     */
    private int mLoadWatchRestarts;
    private int mLoadWatchExtraWaits;
    /** A reload that recreateView() skipped because a load was binding, and when (uptimeMillis; 0 if none). */
    private long mSkippedReloadAtMs;

    /**
     * R1 (the loading state of the workspace): the model owns the fact that a load is running; this flag is the
     * launcher's own view of it, and it is set and cleared in these two methods only, each saying why in the log.
     * A load that stops binding is started again (restartWorkspaceLoad) and not just let go, a reload that was
     * skipped is not lost (mSkippedReloadAtMs), and every stop of a load says why in the log (LauncherModel).
     */
    private void beginWorkspaceLoading(String reason) {
        if (!mWorkspaceLoading) {
            Log.d(TAG, "Workspace loading begins (" + reason + ")");
        }
        mWorkspaceLoading = true;
        if (mColdPip != null) mColdPip.loading();
        armWorkspaceLoadingWatchdog();
    }

    private void endWorkspaceLoading(String reason) {
        if (mWorkspaceLoading) {
            Log.d(TAG, "Workspace loading ends (" + reason + ")");
        }
        mWorkspaceLoading = false;
        mMusicWidget.endColdBinding();
        if (startupLayout != null) {
            startupLayout.finish();
            startupLayout = null;
        }
        mAppBars.startupPackages = null;
        mAppBars.firstSetup.release();
        mStartupShortcuts.pending(false);
        mStartupShortcuts.releaseSplash();
        mAppBars.shortcutsPending(false);
        if (mColdPip != null) mColdPip.workspaceBound();
        if (LauncherApplication.isFytDevice()) CanbusService.workspaceBound(this);
        mHandler.removeCallbacks(mWorkspaceLoadingWatchdog);
    }

    private void onWorkspaceLoadingWatchdog() {
        if (!mWorkspaceLoading || isDestroyed() || isFinishing() || mWorkspace == null) {
            return;
        }
        if (mPaused) {
            // The bind finishes on resume (waitUntilResume()); nothing is stuck yet.
            armWorkspaceLoadingWatchdog();
            return;
        }
        final WorkspaceLoadWatch.Snapshot snapshot = mModel != null ? mModel.loadSnapshot() : null;
        if (snapshot == null) {
            endWorkspaceLoading("watchdog, no model");
            return;
        }
        Log.w(TAG, "Workspace load silent for " + WORKSPACE_LOADING_WATCHDOG_MS + " ms, " + snapshot
                + "; worker thread: " + workerStack());
        switch (WorkspaceLoadWatch.decide(snapshot, mLoadWatchRestarts, mLoadWatchExtraWaits)) {
            case WAIT_MORE:
                mLoadWatchExtraWaits++;
                Log.w(TAG, "Workspace load " + snapshot.loadId + " still running on the worker thread, waiting");
                armWorkspaceLoadingWatchdog();
                break;
            case RESTART:
                mLoadWatchRestarts++;
                Log.w(TAG, "Workspace load " + snapshot.loadId + " made no progress for "
                        + WORKSPACE_LOADING_WATCHDOG_MS + " ms, starting it again");
                restartWorkspaceLoad("watchdog, load " + snapshot.loadId + " silent");
                break;
            default:
                Log.e(TAG, "Workspace load " + snapshot.loadId + " made no progress after " + mLoadWatchRestarts
                        + " restarts, the bind never finished: releasing the loading state; " + snapshot);
                endWorkspaceLoading("watchdog release");
                placeCustomElements("workspaceLoadingWatchdog");
                mWorkspace.onWorkspaceLoadFinished();
                break;
        }
    }

    /** The top frames of the worker thread's stack: what the loader waits behind, if it waits. */
    private static String workerStack() {
        try {
            Thread worker = LauncherModel.getWorkerThread();
            if (worker == null) {
                return "no worker thread";
            }
            StackTraceElement[] stack = worker.getStackTrace();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(8, stack.length); i++) {
                if (i > 0) {
                    sb.append(" < ");
                }
                sb.append(stack[i].getClassName().substring(stack[i].getClassName().lastIndexOf('.') + 1))
                        .append('.').append(stack[i].getMethodName()).append(':').append(stack[i].getLineNumber());
            }
            return sb.length() == 0 ? "empty" : sb.toString();
        } catch (RuntimeException e) {
            return "unavailable (" + e + ")";
        }
    }

    /**
     * Loads the workspace again from the database, without loading all the apps again if they are loaded: the
     * state of the load is reset (the workspace only) and a load is started, with the flag and the watchdog.
     */
    private void restartWorkspaceLoad(String reason) {
        if (mModel == null) {
            endWorkspaceLoading("restart without a model");
            return;
        }
        beginWorkspaceLoading(reason);
        mModel.resetLoadedState(false, true, reason);
        mModel.startLoader(true, -1, reason);
    }

    private void requestWorkspaceLoader(String source, boolean throttle) {
        if (mModel == null) {
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (throttle && now - mLastWorkspaceNullLoaderMs < WORKSPACE_NULL_LOADER_THROTTLE_MS) {
            Log.d(TAG, "Workspace reload already pending, skipping " + source);
            return;
        }
        mLastWorkspaceNullLoaderMs = now;
        beginWorkspaceLoading(source);
        Log.w(TAG, "Starting workspace loader from " + source);
        mModel.startLoader(true, -1, source);
    }









    /**
     * Hands every page the custom elements the model assigned to it (see bindScreenPlan()); each page
     * places them when it has its size. It is cheap and does nothing for what is already on a page,
     * so the recovery and the resume may call it whenever something looks wrong. It does not wait
     * for anything but the bind: the pages are built from the model's plan, so there is nothing to
     * compute from the views.
     */
    void placeCustomElements(String source) {
        if (CrashLoopGuard.isSafeMode()) {
            return;
        }
        if (mWorkspace == null || mWorkspaceLoading || mCustomElementScreens == null) {
            return;
        }
        SharedPreferences prefs = mPrefs != null
                ? mPrefs
                : HomePrefs.of(this);
        if (!prefs.getBoolean(Keys.USER_LAYOUT, false)) {
            return;
        }
        HashMap<Long, EnumSet<CustomElement>> byScreen = new HashMap<>();
        for (Map.Entry<CustomElement, Long> entry : mCustomElementScreens.entrySet()) {
            EnumSet<CustomElement> set = byScreen.get(entry.getValue());
            if (set == null) {
                set = EnumSet.noneOf(CustomElement.class);
                byScreen.put(entry.getValue(), set);
            }
            set.add(entry.getKey());
        }
        HashSet<CellLayout> assigned = new HashSet<>();
        int count = 0;
        for (Map.Entry<Long, EnumSet<CustomElement>> entry : byScreen.entrySet()) {
            CellLayout page = mWorkspace.getScreenWithId(entry.getKey());
            if (page == null) {
                Log.w(TAG, "Custom elements " + entry.getValue() + " belong to screen " + entry.getKey()
                        + ", which the workspace does not have: the model and the pages disagree");
                continue;
            }
            assigned.add(page);
            page.setCustomElements(entry.getValue());
            count += entry.getValue().size();
        }
        // A page that lost its elements (they live on another page now) lets go of the assignment.
        for (int i = 0; i < mWorkspace.getChildCount(); i++) {
            View child = mWorkspace.getChildAt(i);
            if (child instanceof CellLayout && !assigned.contains(child)) {
                if (((CellLayout) child).hostsCustomElements()) {
                    ((CellLayout) child).setCustomElements(null);
                }
                // No element to place there: the page looks for items sharing a cell now (CellOverlap);
                // a page with elements does it once they are placed
                ((CellLayout) child).resolveOverlappingItems(source);
            }
        }
        if (count > 0) {
            Log.d(TAG, "Custom elements placed (" + source + "): " + assigned.size() + " pages");
        }
    }



















    Handler mHandler = new Handler(Looper.getMainLooper()) {
        @Override
        public void handleMessage(Message msg) {
            if (msg.what == 1) {
                int i = 0;
                for (View key : Launcher.this.mWidgetsToAdvance.keySet()) {
                    final View v = key.findViewById(((AppWidgetProviderInfo) Launcher.this.mWidgetsToAdvance.get(key)).autoAdvanceViewId);
                    int delay = i * 250;
                    if (v instanceof Advanceable) {
                        postDelayed(new Runnable() { 
                            @Override
                            public void run() {
                                ((Advanceable) v).advance();
                            }
                        }, delay);
                    }
                    i++;
                }
                Launcher.this.sendAdvanceMessage(20000L);
            }
        }
    };
    private final StartupShortcuts mStartupShortcuts = new StartupShortcuts(mHandler, () -> {
        if (isDestroyed() || isFinishing() || getLauncher() != this) return false;
        return CanbusService.isRunning() || CanbusAsyncTask.startPhoneStats(getApplicationContext());
    });

    void startWorkspaceStats() {
        if (LauncherApplication.isFytDevice()) {
            new CanbusAsyncTask(LauncherApplication.sApp).execute();
        } else {
            mStartupShortcuts.scheduleStats(false);
        }
    }

    @Override public void startupBarPackages(WorkspacePackages.Enabled packages, boolean hiddenBatches) {
        mAppBars.startupPackages = packages;
        mAppBars.firstSetup.begin(hiddenBatches);
    }

    @Override public void startupShortcuts(boolean pending) {
        if (!pending && mPaused && waitUntilResume(() -> startupShortcuts(false))) return;
        boolean finished = !pending && mStartupShortcuts.binding();
        mStartupShortcuts.pending(pending);
        if (finished && mColdPip != null) mColdPip.shortcutsBound();
        if (finished && startupLayout != null) startupLayout.awaitWidget();
        if (finished) mAppBars.firstSetup.joinLayout(true);
    }

    @Override public void startupPageDrawn() {
        if (mColdPip != null) mColdPip.pageFrame();
    }

    /** Also called by host attach and recovery workers, before taking any rebuild claim. */
    public boolean deferColdPip(String source, boolean force) {
        return deferColdPip(source, force, 0);
    }

    public boolean deferColdPip(String source, boolean force, int delayMs) {
        PipStartupCoordinator cold = mColdPip;
        if (cold == null) return false;
        if (delayMs <= 0 && Looper.myLooper() == mHandler.getLooper()) {
            cold.request(source, force);
        } else {
            cold.postRequest(source, force, delayMs);
        }
        return true;
    }

    public boolean coldPanesReady() {
        return mColdPip == null || mColdPip.canBuild();
    }

    boolean startingColdHost(long now) {
        return mColdPip != null && !LauncherApplication.isFytDevice()
                && com.syu.util.WindowHostVdClient.startingShizukuHost(now);
    }

    public WindowHost takePreparedWindowHost() {
        return mColdPip == null ? null : mColdPip.takePrepared();
    }

    public boolean finishColdPipStart() {
        if (mColdPip == null) return false;
        boolean hosted = !mColdPip.system7862;
        mColdPip.stop();
        mColdPip = null;
        return hosted;
    }

    public boolean deferStartupPanes(Runnable start) {
        return mStartupShortcuts.deferPanes(start);
    }

    boolean bindingStartupShortcuts() {
        return mStartupShortcuts != null && mStartupShortcuts.binding();
    }

    boolean success = false;
    private Runnable mBindPackagesUpdatedRunnable = new Runnable() { 
        @Override
        public void run() {
            Launcher.this.bindPackagesUpdated(Launcher.this.mWidgetsAndShortcuts);
            Launcher.this.mWidgetsAndShortcuts = null;
        }
    };

    public interface CustomContentCallbacks {
        void onHide();

        void onScrollProgressChanged(float f);

        void onShow();
    }

    public interface QSBScroller {
        void setScrollY(int i);
    }

    public enum State {
        NONE,
        WORKSPACE,
        APPS_CUSTOMIZE,
        APPS_CUSTOMIZE_SPRING_LOADED;

        /* renamed from: values, reason: to resolve conflict with enum method */
        public static State[] valuesCustom() {
            State[] valuesCustom = values();
            int length = valuesCustom.length;
            State[] stateArr = new State[length];
            System.arraycopy(valuesCustom, 0, stateArr, 0, length);
            return stateArr;
        }
    }

    private static class PendingAddArguments {
        int cellX;
        int cellY;
        long container;
        Intent intent;
        int requestCode;
        int halfCell;
        long screenId;

        private PendingAddArguments() {
        }

        /* synthetic */ PendingAddArguments(PendingAddArguments pendingAddArguments) {
            this();
        }
    }

    private SpannableString setSpan(String str) {
        SpannableString msp = new SpannableString(str);
        msp.setSpan(new RelativeSizeSpan(1.0f), str.length() - 1, str.length(), 33);
        return msp;
    }

    public String getPrintSize(long size) {
        if (size < 1000) {
            return String.valueOf(size) + "M";
        }
        if (size >= 1000 && size < 1048576) {
            DecimalFormat decimalFormat = new DecimalFormat("0.00");
            float num = ((float) size) / 1024.0f;
            return String.valueOf(decimalFormat.format(num)) + "G";
        }
        if (size >= 1048576 && size < 1073741824) {
            DecimalFormat decimalFormat2 = new DecimalFormat("0.00");
            float num2 = (((float) size) / 1024.0f) / 1024.0f;
            return String.valueOf(decimalFormat2.format(num2)) + "t";
        }
        return "";
    }

    private static boolean isPropertyEnabled(String propertyName) {
        if (propertyName != null) {
            return Log.isLoggable(propertyName, Log.VERBOSE);
        } else return false;
    }

    /**
     * True while this activity is shown before the user's first unlock (direct boot, see DirectBootPlan): it only
     * shows the wallpaper through its theme and waits for the unlock, and every override below that would touch
     * the home screen, the model or the preferences stops at its first line.
     */
    private boolean mLockedBoot;
    private BroadcastReceiver mLockedBootReceiver;
    /** The wallpaper-only home's view, its hand-off at the unlock and when the unlock was seen (DirectBootPlan). */
    private LockedHomeView mLockedHomeView;
    private Handler mLockedHandler;
    private Runnable mHandOffCheck;
    private boolean mHandedOff;
    private long mUnlockSeenAt;
    /** When the system said the user is present (the lock screen has gone), 0 before; and its receiver. */
    private long mPresentSeenAt;
    private BroadcastReceiver mPresentReceiver;
    private final DirectBootPlan.LockScreen mHandOffLockScreen = new DirectBootPlan.LockScreen();
    private boolean mLockScreenWaitLogged;
    /** The next home was asked to replace this wallpaper-only one (DirectBootPlan.replaceInPlace), and its time limit. */
    private boolean mReplaceAsked;
    private Runnable mReplaceBackstop;

    /**
     * The start of an activity whose user has not unlocked the device: no storage of the app can be read, so no
     * preferences, no database and no service. An empty window with the theme's wallpaper (LockedHomeView). At the
     * unlock it ends once its window is shown, has drawn and the lock screen has gone (startHandOff), and the next
     * home completes the start: it never ends with StrictMode on (DirectBootPlan).
     */
    private void onCreateLocked() {
        mLockedBoot = true;
        super.onCreate(null);
        mLockedHomeView = new LockedHomeView(this);
        setContentView(mLockedHomeView);
        mLockedHandler = new Handler(Looper.getMainLooper());
        mHandOffCheck = this::checkHandOff;
        LauncherApplication.onWallpaperOnlyHome(this, true);
        Log.i("Launcher", "Launcher: direct boot, waiting for the user's unlock");
        mLockedBootReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                unregisterLockedBootReceiver();
                if (DirectBootPlan.finishActivityOnUnlock(DirectBootPlan.Start.WALLPAPER_ONLY)) {
                    // It ends first, before the start is completed (by the next home): DirectBootPlan
                    startHandOff();
                } else {
                    LauncherApplication.completeStartAfterUnlock(Launcher.this);
                }
            }
        };
        IntentFilter filter = new IntentFilter(Intent.ACTION_USER_UNLOCKED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(mLockedBootReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(mLockedBootReceiver, filter);
        }
        // The lock screen's end, for the hand-off's wait (DirectBootPlan.HAND_OFF_PRESENT_NOT_SHOWN_MS). From here,
        // not from the unlock: the two broadcasts can come in either order.
        mPresentReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (mPresentSeenAt == 0L) {
                    mPresentSeenAt = SystemClock.uptimeMillis();
                    Log.i("Launcher", "Launcher: the lock screen has gone (the user is present)");
                }
                if (mUnlockSeenAt != 0L && mLockedHandler != null && mHandOffCheck != null) {
                    mLockedHandler.post(mHandOffCheck);
                }
            }
        };
        IntentFilter present = new IntentFilter(Intent.ACTION_USER_PRESENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(mPresentReceiver, present, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(mPresentReceiver, present);
        }
        // Unlocked between the check at the start and the registration: the broadcast is not coming. Posted:
        // an activity is not made again from inside its own onCreate.
        if (LauncherApplication.isUserUnlocked(this)) {
            new Handler(Looper.getMainLooper()).post(() -> {
                BroadcastReceiver receiver = mLockedBootReceiver;
                if (receiver != null) {
                    receiver.onReceive(Launcher.this, new Intent(Intent.ACTION_USER_UNLOCKED));
                }
            });
        }
    }

    /**
     * The unlock: this wallpaper-only home ends once its window is shown, has drawn and the lock screen has gone for
     * good (it came back once after the SIM card's PIN on the A55). A window that is not shown yet is waited for (the
     * lock screen leaves on its own time), and the deadlines are DirectBootPlan's. Posted, so that
     * what came with the unlock (the window shown again) runs first. Any failure ends it at once, as before.
     */
    private void startHandOff() {
        try {
            mUnlockSeenAt = SystemClock.uptimeMillis();
            if (mLockedHomeView != null) {
                // Hears the window shown again and its frames; the check sets its next deadline itself
                mLockedHomeView.setOnFrameShown(mHandOffCheck);
            }
            mLockedHandler.post(mHandOffCheck);
        } catch (Throwable e) {
            Log.w("Launcher", "Launcher: the wallpaper-only home's hand-off failed, it ends now", e);
            handOff("failed");
        }
    }

    private void checkHandOff() {
        if (mHandedOff) {
            return;
        }
        try {
            LockedHomeView view = mLockedHomeView;
            boolean shown = view != null && view.isWindowShown();
            boolean drawn = view != null && view.drewSinceShown();
            long now = SystemClock.uptimeMillis();
            long sinceUnlock = now - mUnlockSeenAt;
            long sinceShown = shown ? now - Math.max(view.shownAt(), mUnlockSeenAt) : 0L;
            long sincePresent = mPresentSeenAt == 0L ? DirectBootPlan.NOT_PRESENT
                    : now - Math.max(mPresentSeenAt, mUnlockSeenAt);
            // Asked only while the wallpaper is on the screen: the lock screen can come back before it has gone
            // (after the SIM card's PIN on the A55), and the hand-off waits for its end (DirectBootPlan.LockScreen)
            boolean goneNow = shown && drawn && lockScreenGone();
            long goneForMs = mHandOffLockScreen.goneForMs(goneNow, shown ? view.shownGeneration() : 0, now);
            if (shown && drawn && !goneNow && !mLockScreenWaitLogged) {
                mLockScreenWaitLogged = true;
                Log.i("Launcher", "Launcher: the wallpaper-only home has drawn; it waits for the lock screen to go");
            }
            if (DirectBootPlan.handOffNow(shown, drawn, goneForMs, sinceUnlock, sinceShown, sincePresent)) {
                handOff(shown && drawn ? (goneForMs >= DirectBootPlan.LOCK_SCREEN_CHECK_MS
                                ? "shown and drawn, the lock screen gone"
                                : "shown and drawn, lock screen wait limit after " + sinceShown + " ms")
                        : shown ? "shown, not drawn"
                        : mPresentSeenAt != 0L ? "never shown, the lock screen has gone"
                        : "never shown, the lock screen stayed");
            } else {
                // Again when the window is shown or draws (the view's listener), when the lock screen goes, and at
                // the next deadline
                mLockedHandler.removeCallbacks(mHandOffCheck);
                mLockedHandler.postDelayed(mHandOffCheck, DirectBootPlan.nextDeadlineInMs(shown, drawn, goneForMs,
                        sinceUnlock, sinceShown, sincePresent));
            }
        } catch (Throwable e) {
            Log.w("Launcher", "Launcher: the wallpaper-only home's hand-off failed, it ends now", e);
            handOff("failed");
        }
    }

    /**
     * Whether the system says the lock screen has gone (KeyguardManager.isKeyguardLocked() is false; it stays true
     * while the lock screen leaves, until it has gone for good). A binder call to the window manager, before the full
     * start turns StrictMode on. Gone when it cannot be asked: the hand-off then waits for the frame only, as before.
     */
    private boolean lockScreenGone() {
        try {
            KeyguardManager keyguard = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            return keyguard == null || !keyguard.isKeyguardLocked();
        } catch (RuntimeException e) {
            Log.w("Launcher", "Launcher: the lock screen's state could not be read; the hand-off does not wait for it", e);
            return true;
        }
    }

    private void handOff(String why) {
        if (mHandedOff) {
            return;
        }
        mHandedOff = true;
        if (mLockedHandler != null) {
            mLockedHandler.removeCallbacks(mHandOffCheck);
        }
        if (mLockedHomeView != null) {
            mLockedHomeView.setOnFrameShown(null);
        }
        unregisterPresentReceiver();
        long handOffAt = SystemClock.uptimeMillis();
        long sinceUnlock = handOffAt - mUnlockSeenAt;
        if (BuildConfig.DEBUG) {
            StartupTiming.rememberHandOff(handOffAt, mUnlockSeenAt, mPresentSeenAt,
                    mLockedHomeView == null ? -1 : mLockedHomeView.shownAt(), why);
        }
        if (replaceWithNextHome(mLockedHomeView != null && mLockedHomeView.isWindowShown())) {
            Log.i("Launcher", "Launcher: unlocked, the wallpaper-only home hands off " + sinceUnlock
                    + " ms after the unlock (" + why + "); the next home replaces it once it has drawn"
                    + " (uptime " + handOffAt + ")");
            return;
        }
        Log.i("Launcher", "Launcher: unlocked, the wallpaper-only home hands off " + sinceUnlock
                + " ms after the unlock (" + why + "); the system starts the chosen home (uptime " + handOffAt + ")");
        finish();
    }

    /**
     * Asks for this launcher's next home in place of this wallpaper-only one, when the home the user chose is this
     * launcher and this window is on the screen (DirectBootPlan.replaceInPlace). Started with the task cleared, the
     * system keeps this window, the wallpaper, until the new home has drawn, and then ends this activity; ended with
     * finish(), its window went at once and the screen was black until the next home drew (the A55, 2026-12-19). No
     * animation: the new home's first frame takes the wallpaper's place. Before the full start, so StrictMode is off
     * for the request and for this activity's pause. False when it was not asked: the caller ends this home as before.
     */
    private boolean replaceWithNextHome(boolean windowShown) {
        if (!windowShown) {
            return false;
        }
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo chosen =
                    getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            ActivityInfo info = chosen == null ? null : chosen.activityInfo;
            String chosenActivity = info == null ? null
                    : info.targetActivity != null ? info.targetActivity : info.name;
            if (!DirectBootPlan.replaceInPlace(true, info == null ? null : info.packageName, chosenActivity,
                    getPackageName(), Launcher.class.getName())) {
                return false;
            }
            home.setPackage(getPackageName());
            home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(home, ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle());
        } catch (RuntimeException e) {
            Log.w("Launcher", "Launcher: the next home could not be asked to replace the wallpaper-only home", e);
            return false;
        }
        mReplaceAsked = true;
        mReplaceBackstop = () -> {
            if (!isDestroyed() && !isFinishing() && mLauncher == null) {
                Log.w("Launcher", "Launcher: no next home " + DirectBootPlan.REPLACE_MAX_WAIT_MS
                        + " ms after it was asked for; the wallpaper-only home ends, the system starts the chosen home");
                finish();
            }
        };
        mLockedHandler.postDelayed(mReplaceBackstop, DirectBootPlan.REPLACE_MAX_WAIT_MS);
        return true;
    }

    private void unregisterPresentReceiver() {
        BroadcastReceiver receiver = mPresentReceiver;
        mPresentReceiver = null;
        if (receiver != null) {
            try {
                unregisterReceiver(receiver);
            } catch (IllegalArgumentException alreadyGone) {
                // not registered any more
            }
        }
    }

    private void unregisterLockedBootReceiver() {
        BroadcastReceiver receiver = mLockedBootReceiver;
        mLockedBootReceiver = null;
        if (receiver != null) {
            try {
                unregisterReceiver(receiver);
            } catch (IllegalArgumentException alreadyGone) {
                // not registered any more
            }
        }
    }

    /**
     * Through the application's context: the same files, but it already knows their paths (read
     * off the main thread at the start, see LauncherApplication), while this activity's own
     * context would look each one up on disk again.
     */
    @Override
    public SharedPreferences getSharedPreferences(String name, int mode) {
        return getApplicationContext().getSharedPreferences(name, mode);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (!LauncherApplication.isUserUnlocked(this)) {
            onCreateLocked();
            return;
        }
        // Normally done already; after a start that began locked it is done here if no broadcast told the application
        LauncherApplication.completeStartAfterUnlock(this);
        mUiNightMode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        long appCreated = LauncherApplication.takeOnCreateEnd();
        if (appCreated > 0) {
            if (BuildConfig.DEBUG) {
                StartupTiming.reportHandOff();
                startupLayout = new StartupTiming.Layout();
            }
            mStartupSteps = new StartupSteps(appCreated);
            // Class loading and the constructor (field initialisers, Helpers).
            markStartup("instantiate");
        }
        super.onCreate(savedInstanceState);
        markStartup("super");
        Log.i("onCreate", "onCreate----->");
        allowPip = true;
        atomicOnCreate.set(true);

        if (customViewMap == null) {
            customViewMap = new HashMap<>();
        }

        SessionPrefs.get().edit().clear().apply();
        helpers = new Helpers();
        // The application's context: the preferences are read there already (attachBaseContext),
        // where this activity's own context would look its folder up on disk first.
        mPrefs = HomePrefs.of(getApplicationContext());  
        mPrefs.registerOnSharedPreferenceChangeListener(mWidgetStyleListener);
        markStartup("prefs");

        boolean firstHome = mStartupSteps != null && savedInstanceState == null;
        if (firstHome && !LauncherApplication.isFytDevice()) {
            if (mPrefs.getBoolean(Keys.USER_LAYOUT, false) && mPrefs.getBoolean(Keys.DISPLAY_PIP, true)) {
                mColdPip = new PipStartupCoordinator(this);
            }
        } else {
            WindowUtil.prewarmConfiguredPipPackages(this);
            if (firstHome && PipStartupCoordinator.systemPath(DeviceIdentity.chipset(),
                    Build.VERSION.SDK_INT, android.os.Process.myUid() == android.os.Process.SYSTEM_UID)
                    && mPrefs.getBoolean(Keys.USER_LAYOUT, false) && mPrefs.getBoolean(Keys.DISPLAY_PIP, true)) {
                mColdPip = new PipStartupCoordinator(this, true);
            }
        }

        calculateLayoutDimensions();       
        markStartup("dimensions");

        applySystemBarSettings();
        markStartup("systemBars");

        fytData = mPrefs.getBoolean("fyt_data", true);   
        userLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        verticalBar = mPrefs.getBoolean(Keys.VERTICAL_BAR, false);
        widgetBar = mPrefs.getBoolean(Keys.USER_LAYOUT, false); 

        if (!userLayout) {
            WindowUtil.restartPinnedPipApp();
        }
        markStartup("pinnedPip");

        getWindow().addFlags(Integer.MIN_VALUE);

        float density = getResources().getDisplayMetrics().density;
        LogPreview.show("------------------->>> density:" + density);

        checkForLocaleChange();
        markStartup("locale");

        mSavedState = savedInstanceState;
        long startedAt = StartupTiming.begin("Home.initVariable");
        long variableCpu = StartupTiming.cpuMillis();
        try {
            initVariable();
        } finally {
            StartupTiming.end("Home.initVariable", startedAt, variableCpu);
        }
        markStartup("variables");

        mAppWidgetManager = AppWidgetManager.getInstance(LauncherApplication.sApp);
        mAppWidgetHost = new LauncherAppWidgetHost(LauncherApplication.sApp, this, APPWIDGET_HOST_ID);
        mAppWidgetHost.setOnWidgetClickListener(this);
        if (mStartupSteps != null && savedInstanceState == null) {
            // The first window has no widgets yet. Keep the synchronous call into the widget
            // service off its draw path. An early bind can still start listening immediately.
            runAfterFirstFrame(() -> {
                if (isDestroyed() || isFinishing() || mAppWidgetHost == null) return;
                long start = SystemClock.uptimeMillis();
                mAppWidgetHost.startListeningIfNeeded();
                Log.d(TAG, "Widget host ready after first draw or timeout in "
                        + (SystemClock.uptimeMillis() - start) + " ms");
            });
        } else {
            mAppWidgetHost.startListening();
        }
        markStartup("widgetHost");

        registerContentObservers();

        restoreState(mSavedState);
        markStartup("restore");

        // The widget list is sorted after the start (see startWidgetSort()), not here: at boot the
        // sort held the Parcel creator lock, which main, RenderThread and the loader then waited on.
        // A backstop starts it even if the app list is never bound; the picker starts it at once.
        if (mStartupSteps != null && savedInstanceState == null && !LauncherApplication.isFytDevice()) {
            mWidgetList.coldStart(SystemClock.uptimeMillis() + WIDGET_SORT_BACKSTOP_MS);
            mMusicWidget.beginColdBinding();
        }
        mHandler.postDelayed(mStartWidgetSortRunnable, WIDGET_SORT_BACKSTOP_MS);

        if (!mRestoring) {
            if (sPausedFromUserAction) {
                // If the user leaves launcher, then we should just load items asynchronously when
                // they return.
                mModel.startLoader(true, -1, "launcher created");
            } else {
                // We only load the page synchronously if the user rotates (or triggers a
                // configuration change) while launcher is in the foreground
                mModel.startLoader(true, mWorkspace.getCurrentPage(), "launcher created, page bound at once");
            }
        }
        markStartup("loader");

        // For handling default keys (the builder is a field, see mDefaultKeySsb)
        Selection.setSelection(mDefaultKeySsb, 0);
        
        // The first window has no clocks yet. Avoid two calls into system_server
        // before its traversal. Reuse the existing first-frame callback and timeout.
        boolean deferClock = mStartupSteps != null && savedInstanceState == null
                && !LauncherApplication.isFytDevice();
        if (!deferClock) mHandler.post(runnable_register);
        
        // The first onResume hides the search controls before drawing. Avoid
        // walking the freshly inflated hierarchy twice on a cold custom Home.
        if (!deferClock || !userLayout) updateGlobalIcons();
        markStartup("globalIcons");
        
        // On large interfaces, we want the screen to auto-rotate based on the current orientation
        unlockScreenOrientation(true);
        
        // Three binder calls into system_server, which is busy right after a boot (up to 0.1 s
        // there): none of these receivers is needed to show the home screen.
        runAfterFirstFrame(() -> {
            if (deferClock && mLauncher == this && !isDestroyed() && !isFinishing()) {
                runnable_register.run();
            }
            initRegisterReceiver();
        });
        
        markStartup("widgetUpdate");
		
        onBackPressedX();
        mHandler.postDelayed(mHealthLine, HealthLine.INTERVAL_MS);
        markStartup("onCreateEnd");
    }

    /** When runAfterFirstFrame() runs its work if no frame was drawn by then (keyguard). */
    private static final long AFTER_FIRST_FRAME_BACKSTOP_MS = 1000;

    /**
     * Runs work the first frame does not need once that frame is drawn, or after
     * AFTER_FIRST_FRAME_BACKSTOP_MS when the window is not drawn by then.
     */
    private void runAfterFirstFrame(Runnable work) {
        final boolean[] done = {false};
        final Runnable once = () -> {
            if (!done[0]) {
                done[0] = true;
                work.run();
            }
        };
        final View decor = getWindow().getDecorView();
        OneShotPreDrawListener.add(decor, () -> mHandler.post(once));
        mHandler.postDelayed(once, AFTER_FIRST_FRAME_BACKSTOP_MS);
    }

    private void markStartup(String step) {
        if (mStartupSteps != null) {
            mStartupSteps.mark(step);
        }
    }

    /**
     * Logs the first start's steps once its first frame is drawn: what happens between onResume()
     * and that frame (posted work, then measure and layout) and the frame itself count too.
     */
    private void logFirstFrame() {
        final StartupSteps steps = mStartupSteps;
        if (steps == null) {
            return;
        }
        mStartupSteps = null;
        final View decor = getWindow().getDecorView();
        final StartupTiming.Layout profile = startupLayout;
        final Runnable report = () -> {
            steps.mark("draw");
            // The start's watch ends a little after this frame (StartupWatchPlan)
            StartupWatch.onHomeDrawn();
            if (WidgetBootRefresh.schedule(LauncherApplication.startedAtBoot(), sWidgetBootRefreshScheduled)) {
                sWidgetBootRefreshScheduled = true;
                mHandler.postDelayed(mWidgetBootRefresh, WidgetBootRefresh.DELAY_MS);
            }
            Log.d(TAG, "first frame: " + (SystemClock.elapsedRealtime()
                    - android.os.Process.getStartElapsedRealtime())
                    + "ms after the process start" + steps + " (uptime " + SystemClock.uptimeMillis() + ")");
            if (profile != null) profile.reportFrame();
            if (mColdPip != null) mColdPip.firstFrame();
        };
        if (profile != null) {
            profile.beforeDraw = SystemClock.uptimeMillis();
            profile.beforeCpu = StartupTiming.cpuMillis();
        }
        OneShotPreDrawListener.add(decor, () -> {
            steps.mark("untilDraw");
            if (profile != null) profile.frame();
            // A window the system does not show yet (the keyguard going away after the PIN) is laid out but not drawn:
            // the time from here to its first real draw is "hidden", so that "draw" is the drawing alone. On the A55
            // "draw 2205" was such a wait (2026-12-19). StartupSteps reports it only when it is 20 ms or more.
            final ViewTreeObserver.OnDrawListener[] firstDraw = new ViewTreeObserver.OnDrawListener[1];
            firstDraw[0] = () -> {
                ViewTreeObserver.OnDrawListener self = firstDraw[0];
                if (self == null) {
                    return;
                }
                firstDraw[0] = null;
                steps.mark("hidden");
                // Not from inside onDraw(): the observer refuses it there
                decor.post(() -> decor.getViewTreeObserver().removeOnDrawListener(self));
            };
            decor.getViewTreeObserver().addOnDrawListener(firstDraw[0]);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                decor.getViewTreeObserver().registerFrameCommitCallback(report);
            } else {
                decor.post(report);
            }
        });
    }

    /** Whether this process has scheduled the widgets' refresh after a boot (WidgetBootRefresh): once. */
    private static boolean sWidgetBootRefreshScheduled;
    private final Runnable mWidgetBootRefresh = this::refreshWidgetsAfterBoot;
    /** The first start has its own initial listen. Later starts also collect any missed updates. */
    private boolean mStartedBefore;
    private final Runnable mWidgetsListenAgain = this::widgetsListenAgain;

    /**
     * At a return to the home screen the widget host listens again (LauncherAppWidgetHost.listenAgain()): the
     * updates the system kept back since it last could not deliver one are applied now, not at the next start.
     */
    private void widgetsListenAgain() {
        final LauncherAppWidgetHost host = mAppWidgetHost;
        if (host == null || isDestroyed() || isFinishing()) {
            return;
        }
        try {
            int kept = host.listenAgain();
            if (kept > 0) {
                Log.i("WidgetUpdate", "back on the home screen: the host listened again, " + kept
                        + " widget updates the system had kept back");
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "widgets: the host did not listen again: " + e);
        }
    }

    /**
     * After a boot (WidgetBootRefresh): the host asks the system again for the updates it missed - the system stops
     * sending them to a host after one it could not deliver, until startListening(), as recreateView() and
     * onAppWidgetReset() do - and the app of every widget shown that the host owns is asked to draw its widget
     * again, off the main thread. A widget shown that another host id owns (WidgetHostId) is logged.
     */
    private void refreshWidgetsAfterBoot() {
        final LauncherAppWidgetHost host = mAppWidgetHost;
        if (host == null || isDestroyed() || isFinishing()) {
            return;
        }
        try {
            int kept = host.listenAgain();
            Log.i("WidgetUpdate", "after the boot: the host listened again, " + kept
                    + " widget updates the system had kept back");
        } catch (RuntimeException e) {
            Log.w(TAG, "widgets after the boot: the host did not listen again: " + e);
        }
        final Context app = getApplicationContext();
        final int[] shown = host.shownIds();
        new Thread(() -> {
            try {
                int[] owned = null;
                try {
                    owned = host.getAppWidgetIds();
                } catch (RuntimeException e) {
                    Log.w("WidgetUpdate", "after the boot: the host's widgets not read, all are asked: " + e);
                }
                for (int id : WidgetBootRefresh.notOwned(shown, owned)) {
                    Log.w("WidgetUpdate", "widget " + id + " is shown but host " + APPWIDGET_HOST_ID
                            + " does not own it: its app's updates go to another host; remove it and add it again");
                }
                LauncherAppWidgetHostView.askToRedrawAfterBoot(app, WidgetBootRefresh.idsToAsk(shown, owned),
                        shown.length);
            } catch (RuntimeException e) {
                Log.w(TAG, "widgets after the boot: not refreshed: " + e);
            }
        }, "WidgetBootRefresh").start();
    }

    private void calculateLayoutDimensions() {
        screenWidth = LauncherApplication.getScreenWidth(); 
        screenHeight = LauncherApplication.getScreenHeight(); 
        if (screenWidth <= 0 || screenHeight <= 0) {
            // calculateDimension() throws for a zero size; the display metrics always have one.
            DisplayMetrics metrics = getResources().getDisplayMetrics();
            screenWidth = metrics.widthPixels;
            screenHeight = metrics.heightPixels;
        }

        orientation = getResources().getConfiguration().orientation;
        if (orientation == Configuration.ORIENTATION_PORTRAIT) {
            orientationDimension = screenHeight;
            // Only feeds calculatedVerticalBarWidth (the collapsed auto-hide button width), not the bar
            // itself: left as is. The vertical bar's HEIGHT follows the bar through its XML constraint
            // (rl_vertical_bar -> top of iv_list_bg); the bar height is getHorizontalBarHeight().
            orientedWidth = screenWidth;
        } else {
            // Landscape, and ORIENTATION_UNDEFINED / SQUARE: those left both values at 0 (first
            // instance of the process) and calculateDimension() below threw from onCreate().
            orientationDimension = screenWidth;
            orientedWidth = screenHeight;
        } 
        sLayoutPortrait = orientation == Configuration.ORIENTATION_PORTRAIT;
        // The old 7.1 % unless "Resizable vertical bar" says otherwise (VerticalBarDimensions)
        refreshVerticalBarWidth(mPrefs);

        calculatedStatsWidth = calculateDimension(orientationDimension, 21.75);
        calculatedStatsHeight = calculateDimension(orientationDimension, 5.0);
        // Minimum PiP / widget sizes and the widget content scale from the short edge, so the
        // result does not depend on the orientation (SettingsActivity uses the same class).
        WidgetMetrics.Metrics wm = WidgetMetrics.compute(screenWidth, screenHeight);
        calculatedPipMinHeight = wm.pipMinHeight;
        calculatedPipMinWidth = wm.pipMinWidth;
        calculatedDateMinHeight = wm.dateMinHeight;
        calculatedDateMinWidth = wm.dateMinWidth;
        calculatedMusicMinHeight = wm.musicMinHeight;
        calculatedMusicMinWidth = wm.musicMinWidth;
        calculatedRadioMinHeight = wm.radioMinHeight;
        calculatedRadioMinWidth = wm.radioMinWidth;

        // Text size
        // textSizeBasic also feeds All Apps (DynamicGrid) and the stats widget, which keep the
        // long-edge scale; the date/radio widgets use widgetTextSizeBasic.
        textSizeBasic = calculateAdaptiveTextSize(orientationDimension, 18);
        widgetTextSizeBasic = wm.textSizeBasic;
        textSizeTitle = wm.textSizeTitle;
        textSizeArtist = wm.textSizeArtist;
        textSizeWorkspace = calculateAdaptiveTextSize(orientationDimension, 32);
        // The font and the widths of the statistics window, worked out once for this language and screen
        if (mPrefs != null) {
            com.android.launcher66.settings.StatsWindowSize.ensureSaved(this, mPrefs);
        }

        // RecyclerView
        verticalBarIconMargin = calculateDimension(screenHeight, 3.2);
        horizontalBarIconMargin = calculateDimension(screenWidth, 2.0);

        // Radio widget
        radioButtonHeight = wm.radioButtonHeight;
        radioButtonWidth = wm.radioButtonWidth;
        radioTextFrequency = wm.radioTextFrequency;

        // Integers
        analogwidth = wm.analogWidth;
        analogheight = wm.analogHeight;
        digit_clock_width = wm.digitClockWidth;
        digit_clock_height = wm.digitClockHeight;
        dot_clock_width = wm.dotClockWidth;
        dot_clock_height = wm.dotClockHeight;

        // Dimens
        app_icon_size = calculateDimension(orientationDimension, 6.6);
        icon_size = calculateDimension(orientationDimension, 3.5);
        apps_customize_page_view_margin_top = calculateDimension(orientationDimension, 2.0);
        apps_customize_page_view_margin_bottom = calculateDimension(orientationDimension, 2.0);

        // Workspace
        workspaceIconAndFolderSize = calculateDimension(orientationDimension, 6.5);
        workspaceTopPadding = calculateDimension(orientationDimension, 0.8);

        // Icons - different sizes on different resolutions
        SharedPreferences.Editor editor = mPrefs.edit();
        editor = mPrefs.edit();
        if (!helpers.allAppsTextSizeBoolean()) {
            allAppsIconTextSize = calculateAdaptiveTextSize(orientationDimension, 18);
            editor.putString("all_apps_textSize", String.valueOf(allAppsIconTextSize));
        }
        if (!helpers.workspaceTextSizeBoolean()) {
            mainScreenIconTextSize = calculateAdaptiveTextSize(orientationDimension, 28);
            editor.putString("workspace_textSize", String.valueOf(mainScreenIconTextSize));
        }
        editor.apply();
    }

    public int getActionBarHeight() {
        TypedValue tv = new TypedValue();
        if (this.getTheme().resolveAttribute(android.R.attr.actionBarSize, tv, true)) {
            int height = TypedValue.complexToDimensionPixelSize(tv.data, getResources().getDisplayMetrics());
            Log.i(TAG, "ActionBar height: " + height);
            return height;
        }
        Log.i(TAG, "ActionBar height: 0 (not found)");
        return 0;
    }

    /**
     * Works out {@link #calculatedVerticalBarWidth} again from the preferences, for the orientation the launcher
     * was last laid out in (VerticalBarDimensions). Called when the launcher lays itself out, before it rebuilds
     * its pages after the settings, and by the settings when the width changes there, so that the creators of
     * the same process count with the new width at once. "Resizable vertical bar" counts only in the user
     * layout, the one its row belongs to.
     */
    public static void refreshVerticalBarWidth(SharedPreferences prefs) {
        if (orientationDimension <= 0) {
            return;
        }
        boolean portrait = sLayoutPortrait;
        boolean resizable = false;
        float share = VerticalBarDimensions.defaultShare(portrait);
        if (prefs != null) {
            try {
                resizable = prefs.getBoolean(Keys.USER_LAYOUT, false)
                        && prefs.getBoolean(Keys.RESIZABLE_VERTICAL_BAR, false);
                share = prefs.getFloat(VerticalBarDimensions.widthKey(portrait), share);
            } catch (ClassCastException e) {
                Log.w(TAG, "Vertical bar width: a stored value of another type, the default is used: " + e);
            }
        }
        int width = VerticalBarDimensions.width(portrait, orientationDimension, resizable, share);
        if (width != calculatedVerticalBarWidth) {
            Log.i(TAG, "Vertical bar width: " + calculatedVerticalBarWidth + " -> " + width + " px ("
                    + (portrait ? "portrait" : "landscape") + ", long edge " + orientationDimension
                    + (resizable ? ", share " + share : ", the default") + ")");
            calculatedVerticalBarWidth = width;
        }
    }

    public int calculateDimension(int dimension, double percentage) {
        if (dimension <= 0 || percentage < 0 || percentage > 100) {
            throw new IllegalArgumentException("Invalid input: dimension must be positive, and percentage must be between 0 and 100.");
        }
        double result = (percentage / 100.0) * dimension;
        return (int) result;
    }

    /** The window's system bars as "System bars" in the settings asks (SystemBars, SystemBarRules). */
    private SystemBars mSystemBars;

    /**
     * How long the status bar's colours wait at most for the home's first bind: the bind ended 6.2 s after the first
     * frame on the A55 at a restart (2026-12-19 21:18). A bind that does not end does not leave the bar unstyled.
     */
    static final long STATUS_BAR_HOLD_MAX_MS = 15_000L;
    private final Runnable mStatusBarStyleBackstop = () -> releaseStatusBarStyle("its time limit");

    /** The home is stable (or the time limit has come): the status bar's colour and its icons' tint come, once. */
    private void releaseStatusBarStyle(String why) {
        mHandler.removeCallbacks(mStatusBarStyleBackstop);
        SystemBars bars = mSystemBars;
        if (bars != null && bars.styleHeld()) {
            Log.i(TAG, "Status bar: its colours come now (" + why + ")");
            bars.releaseStyle();
        }
    }

    private SystemBars systemBars() {
        if (mSystemBars == null) {
            mSystemBars = new SystemBars(getWindow());
            // The status bar's colours wait for the stable home (StatusBarStyle.hold): its first bind, at the latest
            // STATUS_BAR_HOLD_MAX_MS from here
            mSystemBars.holdStyleUntilStable();
            mHandler.postDelayed(mStatusBarStyleBackstop, STATUS_BAR_HOLD_MAX_MS);
            mSystemBars.setWallpaperColor(mDrawerWallpaper.wallpaperColor());
            mSystemBars.sampler().panes = () -> {
                WindowHost host = getWindowHost();
                return host == null ? java.util.Collections.emptyList() : host.shownPaneSurfaces();
            };
            mSystemBars.sampler().wallpaper = (strip, pixels) -> {
                float offset = mWorkspace == null || mWorkspace.mWallpaperOffset == null
                        ? .5f : mWorkspace.mWallpaperOffset.getCurrX();
                mDrawerWallpaper.sampleStrip(offset, strip, pixels);
            };
            // The hidden edge and the surface below a temporarily shown bar share a gesture owner.
            mSurfaceWindows = new StatusBarSurfaceWindows(this,
                    (x, y) -> mWorkspace != null ? mWorkspace.statusTarget(x, y)
                            : new TouchHandOn.Target(getWindow().getDecorView(), "launcher"),
                    () -> {
                        WindowHost host = getWindowHost();
                        return host != null ? host.paneRects() : java.util.Collections.emptyList();
                    },
                    this::onTopGesture,
                    () -> LauncherApplication.hasSystemPrivileges() && mPrefs != null
                            && mPrefs.getBoolean(Keys.SWIPE_DETECTOR, false) && mWorkspace != null
                            && mWorkspace.canPageFromExternalSwipe() ? mWorkspace : null);
            mSurfaceWindows.setOnEdgeDown(mSystemBars.sampler()::prepareReveal);
            mSystemBars.peek().setSurfaceWindows(mSurfaceWindows);
        }
        return mSystemBars;
    }

    /** The windows of the surface under the shown status bar over the PiP panes (StatusBarSurfaceWindows). */
    private StatusBarSurfaceWindows mSurfaceWindows;

    /** A pane can receive a new touch directly during a status bar transition. */
    public static FrameLayout newPaneRoot(Activity owner) {
        if (owner instanceof Launcher launcher && launcher.mSurfaceWindows != null) {
            return launcher.mSurfaceWindows.newPaneRoot();
        }
        return new FrameLayout(owner);
    }

    /** The user has touched the screen since this activity's home was bound; see {@link #onUserTouchEnded}. */
    private volatile boolean mHomeTouched;

    /**
     * A finger was lifted, anywhere on the screen (UserTouches' monitor, on its thread; system devices only). The first
     * one after the home is bound turns the windows that take the touches of the status bar's place into input
     * monitors, which leave taps and long presses to whatever lies there (the owner, 2026-12-22). They are not made
     * earlier: the launcher's start is not to change (claude/STARTUP_PROTECTION.md). Until then a tap there may still
     * be the window's.
     */
    public static void onUserTouchEnded() {
        Launcher launcher = mLauncher;
        if (homeBound() && !launcher.mHomeTouched) {
            launcher.mHandler.post(launcher::onHomeTouched);
        }
    }

    /** Whether there is a launcher whose home is bound. Any thread. */
    static boolean homeBound() {
        Launcher launcher = mLauncher;
        return launcher != null && !launcher.mWorkspaceLoading;
    }

    private void onHomeTouched() {
        if (mHomeTouched || mWorkspaceLoading || isDestroyed() || mSystemBars == null || mSystemBars.styleHeld()) return;
        mHomeTouched = true;
        if (mSurfaceWindows != null) mSurfaceWindows.onHomeTouched();
        StatusBarSwipeDetector.onHomeTouched();
    }

    /** Whether the user has touched the bound home of the launcher there is now (StatusBarSwipeDetector). */
    public static boolean homeTouched() {
        Launcher launcher = mLauncher;
        return launcher != null && launcher.mHomeTouched;
    }

    /** Whether nothing is in front of the launcher (StatusBarSurfaceWindows). */
    boolean homeInFront() {
        return mWorkspace != null && mWorkspace.hostVisible();
    }

    /** Whether a touch that goes down at {@code y} is watched by the hidden status bar's monitor (HomeGestures). */
    boolean hiddenEdgeMonitored(float y) {
        return mSurfaceWindows != null && mSurfaceWindows.monitorOwns(y);
    }

    /** The panes may have moved or gone (the pages, the drawer, the overview): the surface's windows follow them. */
    void refreshStatusBarSurface(String why) {
        if (mSystemBars != null) {
            mSystemBars.peek().refreshSurface(why);
        }
    }

    /** Whether "Show notification bar" is off: the home screen's first swipe down brings the bar (HomeGestures). */
    boolean statusBarHiddenBySetting() {
        return mSystemBars != null && mSystemBars.statusBarHidden();
    }

    /** Whether the status bar the user hides is shown for a while now (StatusBarPeek). */
    boolean statusBarPeeking() {
        return mSystemBars != null && mSystemBars.peek().peeking();
    }

    /** Shows the status bar the user hides for a while: the home screen's first swipe down (StatusBarPeek). */
    void peekStatusBar(String why) {
        if (mSystemBars != null) {
            mSystemBars.peek().peek(why);
        }
    }

    /**
     * "Toggle notification bar" of a gesture (GestureActions): the status bar the user hides is shown for a while, or goes
     * at once. False while the bar is not hidden.
     */
    boolean toggleStatusBarPeek(String why) {
        if (!statusBarHiddenBySetting()) return false;
        if (statusBarPeeking()) mSystemBars.peek().hidePeek(why);
        else peekStatusBar(why);
        return true;
    }

    /**
     * The home screen's first swipe down, from the move that made it a swipe: the hidden status bar follows the finger
     * (StatusBarPeek.followDown, D-145). False where it cannot: the swipe shows the bar as before.
     */
    boolean followStatusBarDown(float rawY, long time) {
        return mSystemBars != null && mSystemBars.peek().followDown(rawY, time);
    }

    /** A move or the end of the home screen's swipe that moves the status bar (StatusBarPeek.followTouch). */
    void followStatusBar(int action, float rawY, long time) {
        if (mSystemBars != null) {
            mSystemBars.peek().followTouch(action, rawY, time);
        }
    }

    void endStatusPeek(String reason) {
        if (mSystemBars != null) mSystemBars.peek().onContentChanged(reason);
    }

    private void applySystemBarSettings() {
        systemBars().apply(mPrefs.getBoolean("show_status_bar", true),
                StatusBarStyle.background(CreatorPrefs.of(mPrefs)),
                mPrefs.getString(Keys.STATUS_BAR_ICONS, StatusBarStyle.AUTO),
                mPrefs.getBoolean("transparent_navigation", false),
                mPrefs.getInt(Keys.STATUS_BAR_HIDE_TIMEOUT, Keys.STATUS_BAR_HIDE_TIMEOUT_DEFAULT));
    }

    public int calculateAdaptiveTextSize(int screenWidth, double baseSize) {
        if (screenWidth <= 0 || baseSize <= 0) {
            throw new IllegalArgumentException("Invalid input parameters");
        }

        double ratio = screenWidth / 2000.0;
        double scaleFactor = Math.pow(ratio, 0.5); 
        
        return (int) (baseSize * scaleFactor);
    }

    /** The configuration before the one onConfigurationChanged() gets, to say what changed. */
    private Configuration mLastConfiguration;

    // Android can bring a stopped Launcher task back without creating another
    // activity. Hand the pane host over on that path just as on a fresh start.
    void claimLauncher() {
        Launcher previous = mLauncher;
        if (previous != null && previous != this) {
            WindowUtil.onLauncherReplaced();
            WindowHost oldHost = previous.getWindowHost();
            if (oldHost != null) {
                previous.setWindowHost(null);
                try {
                    oldHost.retireActivityViews();
                } catch (Throwable t) {
                    Log.w(TAG, "retiring the previous WindowHost failed", t);
                }
            }
        }
        mLauncher = this;
    }

    /** A fresh home has no view state to restore before the model supplies its screens. */
    boolean deferWorkspaceScreens() {
        return mStartupSteps != null && mSavedState == null && userLayout && !LauncherApplication.isFytDevice();
    }

    private void initVariable() {
        mLastConfiguration = new Configuration(getResources().getConfiguration());
        claimLauncher();
        app = LauncherApplication.sApp;
                
        W3Utils.addFilterApp(FytPackage.browserAction);

        LauncherAppState.setApplicationContext(getApplicationContext());
        LauncherAppState app = LauncherAppState.getInstance();
        markStartup("appState");

        
        // Determine the dynamic grid properties
        Point smallestSize = new Point();
        Point largestSize = new Point();
        Point realSize = new Point();
        Display display = getWindowManager().getDefaultDisplay();
        display.getCurrentSizeRange(smallestSize, largestSize);
        display.getRealSize(realSize);
        DisplayMetrics dm = new DisplayMetrics();
        display.getMetrics(dm);
        // Lazy-initialize the dynamic grid
        grid = app.initDynamicGrid(this,
                Math.min(smallestSize.x, smallestSize.y),
                Math.min(largestSize.x, largestSize.y),
                realSize.x, realSize.y,
                dm.widthPixels, dm.heightPixels);
        markStartup("grid");

        mModel = app.setLauncher(this);
        mIconCache = app.getIconCache();
        mIconCache.flushInvalidIcons(grid);
        mDragController = new DragController(this);
        mInflater = getLayoutInflater();

        mViewModel = new ViewModelProvider(this).get(MainViewModel.class);
        mViewModel.setFirstUse(mModel.mFirstUse.forActivity());
        markStartup("model");
        
        if (startupLayout != null) {
            startupLayout.inflateAt = SystemClock.uptimeMillis();
            startupLayout.inflateCpu = StartupTiming.cpuMillis();
        }
        setContentView(R.layout.launcher);
        markStartup("inflate");
        if (startupLayout != null) {
            long total = SystemClock.uptimeMillis() - startupLayout.inflateAt;
            Log.d("Launcher.Startup", "Home.inflate elapsed=" + total
                    + " cpuMs=" + (StartupTiming.cpuMillis() - startupLayout.inflateCpu)
                    + " workspaceCtorMs=" + startupLayout.workspaceInflated
                    + " drawerCtorMs=" + startupLayout.drawerInflated);
        }
        
        setupViews();
        markStartup("setupViews");
        grid.layout(this);
        mAppBars.prefetchBarSnapshots(mIconCache);
        markStartup("gridLayout");

        mStats = new Stats(this);

        // Kuwo's car music SDK, as FYT's launcher has it: an FYT unit's, and a system app's only
        // (the system build on another device, a ROM made with the same key, leaves it out).
        if (LauncherApplication.isFytDevice() && LauncherApplication.hasSystemPrivileges()) {
            try {
                kwAPi = KWAPI.createKWAPI(this, "fangyitong");
                if (kwAPi != null) {
                    kwAPi.registerPlayerStatusListener(this, onRefreshKwStatus);
                }
            } catch (RuntimeException e) {
                Log.w(TAG, "KWAPI not created: " + e);
                FytCompat.report("kwapi", e);
            }
        } else {
            // True on the 7870 (an FYT unit, but the standard build, no system rights): nothing is
            // wrong there, so once per process and not a warning.
            if (!sKwapiSkipLogged) {
                sKwapiSkipLogged = true;
                Log.d(TAG, "Not the system launcher of an FYT unit, KWAPI can not be created.");
            }
        }
    }

    private void onBackPressedX() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                Log.d(TAG, "onBackPressed----->");
                if (mDragLayer != null && mDragLayer.closeFolderMenu(-1)) return;
                // Round 35: the item menu lies over everything, so Back closes it first
                if (isItemMenuShowing()) {
                    closeItemMenu();
                    return;
                }
                if (mAppsCustomizeContent != null && mAppsCustomizeContent.dismissDrawerFolder()) return;
                // Android 11+ panes: Back meant for the app the user is working in (see there).
                if (com.syu.util.WindowHostVdView.forwardBackToFocusedPane()) return;
                if (isAllAppsVisible()) {
                    if (Launcher.this.mAppsCustomizeContent != null && (Launcher.this.mAppsCustomizeContent.getContentType() == AppsCustomizePagedView.ContentType.Applications || Launcher.this.mAppsCustomizeContent.getContentType() == AppsCustomizePagedView.ContentType.Widgets)) {
                        helpers.setInAllApps(false);
                        onBackPip = true;
                        showWorkspace(true);
                        mPipStarter.initPip("showWorkspace", null, false);
                    } else {
                        setButtonVisible(true);
                        if (Launcher.this.mAllAppsButton != null) {
                            Launcher.this.mAllAppsButton.setVisibility(android.view.View.VISIBLE);
                        }
                        showOverviewMode(true);
                    }
                } else if (mWorkspace != null && mWorkspace.isInOverviewMode()) {
                    showHotseat(true, true);
                    mWorkspace.exitOverviewMode(true);
                    updateWallpaperVisibility(true);
                } else if (mWorkspace != null && mWorkspace.getOpenFolder() != null) {
                    Folder openFolder = mWorkspace.getOpenFolder();
                    if (openFolder.isEditingName()) {
                        openFolder.dismissEditingName();
                    } else {
                        closeFolder();
                    }
                } else if (mWorkspace != null) {
                    mWorkspace.exitWidgetResizeMode();
                    mWorkspace.showOutlinesTemporarily(true);
                }
                Launcher.this.stopVoice();
                if (Launcher.this.mWaitingForResume != null) {
                    Launcher.this.mWaitingForResume.setStayPressed(false);
                }
                if (Launcher.this.mAppsCustomizeContent != null) {
                    Launcher.this.mAppsCustomizeContent.resetDrawableState();
                }
                if (Launcher.this.firstLayout != null) {
                    Launcher.this.firstLayout.setVisibility(android.view.View.VISIBLE);
                }
            }
        });        
    }

    /** How long onStop() waits before removing the panes; see onStop(). */
    private static final long STOP_REMOVE_PIP_GRACE_MS = 600L;
    private boolean mStopRemovePipPending = false;
    private final Runnable mDeferredStopRemovePip = () -> {
        if (!mStopRemovePipPending) return;
        mStopRemovePipPending = false;
        // The global remove would dismiss the new activity's panes 600 ms after this one stopped.
        if (mLauncher != this) return;
        Log.d("onStop", "removePip");
        // The home screen's statistics leave with the home screen, whether or not there are panes to remove
        CanbusService.onLauncherStopped();
        WindowUtil.removePip();
    };

    /** Whether the dynamic receivers should be registered right now (set by onStart/onStop). */
    private boolean mReceiversWanted = false;
    private HomeReceivers mHomeReceivers;

    private void stopHomeReceivers() {
        mReceiversWanted = false;
        if (mHomeReceivers != null) {
            mHomeReceivers.stop();
            mHomeReceivers = null;
        }
    }

    @Override
    protected void onStart() {
        if (mLockedBoot) {
            super.onStart();
            return;
        }
        super.onStart();
        claimLauncher();
        Log.d(TAG, "---->>> onStart");
        if (mStartedBefore) {
            // Posted: the return's first frame does not wait for the binder call
            mHandler.removeCallbacks(mWidgetsListenAgain);
            mHandler.post(mWidgetsListenAgain);
        }
        mStartedBefore = true;
        // The shown status bar's monitor runs while the launcher is on the screen, focused or not (D-144)
        systemBars().peek().setOnScreen(true);
        prepareDrawerWallpaper(false);
        if (mStopRemovePipPending) {
            mStopRemovePipPending = false;
            mHandler.removeCallbacks(mDeferredStopRemovePip);
            Log.i(TAG, "onStart: brief stop, keeping the PiP panes");
        }
        mReceiversWanted = true;
        if (mHomeReceivers == null) {
            mHomeReceivers = new HomeReceivers(this, mReceiver, mCloseSystemDialogsReceiver);
        }
        boolean userLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        if (userLayout) {
            WindowUtil.initDefaultApp();
        }
        // HiCar and the 360° camera take the panes away; see onPause() and PaneYieldWatcher.
        com.syu.util.PaneYieldWatcher.start();
        FirstFrameAnimatorHelper.setIsVisible(true);
        markStartup("onStart");
    }





    @Override
    protected void onResume() {
        if (mLockedBoot) {
            super.onResume();
            return;
        }
        super.onResume();
        // A newly created launcher receives Home through its initial intent.
        if (getIntent() != null && getIntent().hasCategory(Intent.CATEGORY_HOME)) HomeDateExit.onHome(this);
        // Fast HOME can skip the settings refresh and a translucent activity need not stop us.
        systemBars().peek().onResume();
        showCrashToastOnce();
        // The GPS of the fuel statistics, if the permission came after the service started
        CanbusService.onLauncherResumed();
        mWallpaperPicker.hideWallpaperPickerIndicator();
        if (LauncherApplication.isFytDevice()) {
            // A like changed in the stock player's own screen: read before the hearts are drawn
            if (StockSources.isSyuMediaUnit()) MusicService.requestSyuMediaRefresh();
            else SyuMusicLibrary.onLauncherResumed(this);
            StockSources.onLauncherResumed();
        }
        // The starter wakes the activity of fYT Rating only through a resumed launcher
        FytRatingBridgeStarter.onLauncherResumed(this);
        // Deferred until the panes are up; see mFytRatingWake.
        mDeviceWake.scheduleFytRatingWake();
        scheduleStatusBarSwipeDetectorSync();
        allowPip = true;
        onWorkspacePip = false;
        boolean homeButtonResume = mHomeButtonPressed;
        boolean homeRefreshAlreadyHandled = mHomeWorkspaceRefreshHandled;
        boolean fastHomeFromAllApps = mHomeFromAllAppsPending
                && (homeRefreshAlreadyHandled || mState == State.WORKSPACE);
        boolean fastHomeFromApp = homeButtonResume
                && !fastHomeFromAllApps
                && (homeRefreshAlreadyHandled || mState == State.WORKSPACE)
                && !mRestoring
                && !mOnResumeNeedsLoad;
        mHomeButtonPressed = false;
        mHomeWorkspaceRefreshHandled = false;
        if (homeButtonResume && !homeRefreshAlreadyHandled) {
            Log.d(TAG, "Home button resume - forcing workspace refresh");
            mHomeWorkspaceRefreshHandled = mHomeRecovery.refreshWorkspaceAfterHome();
            fastHomeFromAllApps = mHomeFromAllAppsPending && mHomeWorkspaceRefreshHandled;
            fastHomeFromApp = !fastHomeFromAllApps
                    && mHomeWorkspaceRefreshHandled
                    && !mRestoring
                    && !mOnResumeNeedsLoad;
        }
        if (fastHomeFromAllApps) {
            mOnResumeState = State.NONE;
        }
        isRecreateActive = false;
        Log.d(TAG, "onResume----->");

        // broadcast for CanbusService
        if (mAppsCustomizeTabHost.getVisibility() == View.VISIBLE) {
            Intent intent = new Intent(Keys.ALL_APPS_VISIBLE);
            SysCalls.sendBroadcast(Launcher.this, intent);
        }
        helpers = new Helpers();
        helpers.setOpenedFromOverviewBoolean(false);
        helpers.setSettingsOpenedBoolean(false);
        fytData = mPrefs.getBoolean("fyt_data", true); 
        preOnResumeTime = System.currentTimeMillis();
        if (helpers.shouldAllAppsBeVisible()) {
            mAppsCustomizeTabHost.setVisibility(View.VISIBLE);
            helpers.setAllAppsShouldBeVisible(false);
        }
        markStartup("resumeStart");
        handleView();
        markStartup("handleView");
        if (mOnResumeState == State.WORKSPACE) {
            LogPreview.show("mOnResumeState == State.WORKSPACE");
            showWorkspace(true);
        } else if (mOnResumeState == State.APPS_CUSTOMIZE) {
            showAllApps(true, AppsCustomizePagedView.ContentType.Applications, false);
        }
        mOnResumeState = State.NONE;
        setWorkspaceBackground(mState == State.WORKSPACE);
        mPaused = false;
        if (mColdPip != null) mColdPip.request("resume", false);
        sPausedFromUserAction = false;
        if (mDeviceWake.mWidgetBarWakeRefreshPending) {
            mDeviceWake.scheduleWidgetBarWakeRefresh("onResume");
        }
        final Workspace resumedWorkspace = mWorkspace;
        if (resumedWorkspace != null) {
            // Cheap check: refits only bar texts that were never fitted or whose parent changed.
            resumedWorkspace.post(() -> resumedWorkspace.verifyWidgetBarText("onResume"));
        }
        if (mRestoring || mOnResumeNeedsLoad) {
            requestWorkspaceLoader("onResumeNeedsLoad", false);
            mRestoring = false;
            mOnResumeNeedsLoad = false;
        }
        if (mBindOnResumeCallbacks.size() > 0) {
            if (mAppsCustomizeContent != null) {
                mAppsCustomizeContent.setBulkBind(true);
            }
            for (int i = 0; i < mBindOnResumeCallbacks.size(); i++) {
                try {
                    mBindOnResumeCallbacks.get(i).run();
                } catch (Exception e) {
                    Log.e(TAG, "Error BindOnResumeCallbacks: " + e.getMessage());
                }
            }
            if (mAppsCustomizeContent != null) {
                mAppsCustomizeContent.setBulkBind(false);
            }
            mBindOnResumeCallbacks.clear();
        }
        if (mOnResumeCallbacks.size() > 0) {
            for (int i2 = 0; i2 < mOnResumeCallbacks.size(); i2++) {
                mOnResumeCallbacks.get(i2).run();
            }
            mOnResumeCallbacks.clear();
        }
        applyFolderApps();
        if (mWaitingForResume != null) {
            mWaitingForResume.setStayPressed(false);
        }
        if (fastHomeFromAllApps || fastHomeFromApp) {
            mFastHomeResumePending = true;
            InstallShortcutReceiver.disableAndFlushInstallQueue(this);
            if (mWorkspace != null) {
                mWorkspace.updateInteractionForState();
                mWorkspace.onResume();
            }
            scheduleFastHomeDeferredResumeWork(true);
            mHomeRecovery.check("fastHomeResume", true);
            return;
        }
        if (mAppsCustomizeContent != null) {
            mAppsCustomizeContent.resetDrawableState();
        }
        InstallShortcutReceiver.disableAndFlushInstallQueue(this);
        updateVoiceButtonProxyVisible(false);
        updateGlobalIcons();
        if (mWorkspace != null) {
            mWorkspace.reinflateWidgetsIfNecessary();
        } else {
            Log.e(TAG, "Workspace is null in onResume");
            requestWorkspaceReloadFromRecovery("onResume");
            return;
        }
        if (mWorkspace.getCustomContentCallbacks() != null && mWorkspace.isOnOrMovingToCustomContent()) {
            mWorkspace.getCustomContentCallbacks().onShow();
        }
        mWorkspace.updateInteractionForState();
        mWorkspace.onResume();
        markStartup("workspaceResume");
        registerResumeRefreshersAndNotify();
        restoreResumeMediaState();
        markStartup("refreshers");

        mMusicWidget.setPlayPauseIcon(true);

        processPendingUpdateOnResume();

        // The home screen without the drawer on it: a gate left shut by a way out of the drawer that did not pass
        // its close would keep the panes away for good (D-134)
        if (!isAllAppsVisible() && mState == State.WORKSPACE && DrawerPipGate.settle(
                mAppsCustomizeTabHost != null && mAppsCustomizeTabHost.getVisibility() == View.VISIBLE)) {
            Log.w(TAG, "PiP: the drawer's gate was still shut on the home screen, opened");
        }

        if (isAllAppsVisible()) {
            WindowUtil.removePip();
        } else {
            if (atomicOnCreate.get()) {
                atomicOnCreate.set(false);
                // Proceed without initPip because it starts inside initializeAppList()
                mAppBars.triggerAppData();
            } else {
                if (!onWorkspacePip) {
                    onResumePip = true;
                    if (!isRecreateActive || !helpers.onWidgetDropPipBool()) {
                        mPipStarter.initPip("onResume", null, false);
                    }
                }
                onWorkspacePip = false;
                onBackPip = false;
            }
        }
        mHomeRecovery.check("onResume", !isAllAppsVisible());
        mPipStarter.schedulePipWatchdog("onResume");
        markStartup("onResumeEnd");
        logFirstFrame();
    }

    private void scheduleFastHomeDeferredResumeWork(boolean processPendingUpdate) {
        if (mFastHomeDeferredResumeRunnable != null) {
            mHandler.removeCallbacks(mFastHomeDeferredResumeRunnable);
        }
        if (mFastHomeDeferredPipRunnable != null) {
            mHandler.removeCallbacks(mFastHomeDeferredPipRunnable);
            mFastHomeDeferredPipRunnable = null;
        }

        mFastHomeDeferredResumeRunnable = () -> {
            mFastHomeDeferredResumeRunnable = null;
            if (mPaused || mWorkspace == null) {
                mHomeFromAllAppsPending = false;
                mFastHomeResumePending = false;
                return;
            }

            if (mAppsCustomizeContent != null) {
                mAppsCustomizeContent.resetDrawableState();
            }
            updateVoiceButtonProxyVisible(false);
            updateGlobalIcons();
            mWorkspace.reinflateWidgetsIfNecessary();
            if (mWorkspace.getCustomContentCallbacks() != null && mWorkspace.isOnOrMovingToCustomContent()) {
                mWorkspace.getCustomContentCallbacks().onShow();
            }
            registerResumeRefreshersAndNotify();
            restoreResumeMediaState();
            mMusicWidget.setPlayPauseIcon(true);
            if (processPendingUpdate) {
                processPendingUpdateOnResume();
            }
            // The Home button's action may have opened the overview meanwhile
            mHomeRecovery.check("fastHomeDeferred", !mWorkspace.isInOverviewMode());
            scheduleFastHomeDeferredPip();
            mHomeFromAllAppsPending = false;
            mFastHomeResumePending = false;
        };
        mHandler.postDelayed(mFastHomeDeferredResumeRunnable, FAST_HOME_RESUME_DEFER_MS);
    }

    /**
     * Once per process, when the previous run ended in a crash: tells the user what happened and
     * where the report is. In the safe mode it also says that the custom elements are off.
     */
    private void showCrashToastOnce() {
        if (!CrashLoopGuard.takeToast()) {
            return;
        }
        String error = CrashLoopGuard.previousCrash();
        String report = CrashLoopGuard.reportPath();
        String message = CrashLoopGuard.isSafeMode()
                ? getString(R.string.crash_safe_mode_toast, CrashLoopGuard.crashesAtStart(), error, report)
                : getString(R.string.crash_restarted_toast, error, report);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void processPendingUpdateOnResume() {
        // Poll any pending updateOnce that the app-level receiver saved while launcher was stopped.
        long pending = PendingUpdateStore.pollPendingAndClear(this);
        if (pending <= 0) {
            return;
        }

        Log.d("onResume", "Found pending updateOnce: " + pending);
        if (shouldProcessUpdateOnce(pending)) {
            Log.d("onResume", "Pending updateOnce was duplicate/older; skipping.");
            return;
        }
        // The settings were left (that is what posts this update): the elements and panes the safe
        // mode kept off come back with the rebuild below.
        final boolean leavingSafeMode = CrashLoopGuard.isSafeMode();
        if (leavingSafeMode) {
            CrashLoopGuard.leaveSafeMode("settings left");
        }

        Log.d("Recreate page", "Started (onResume pending)");
        isRecreateActive = true;
        boolean currentUserLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        boolean displayPip = mPrefs.getBoolean(Keys.DISPLAY_PIP, true);
        // Before the PiPs are restarted: a bar that got taller in the settings now covers widgets
        // and PiPs, and this moves them out of it. Restarting first would re-create the PiP windows
        // at the old positions and the corrected ones would only appear after the next restart.
        // The width of the vertical bar may have been changed in the settings: the check below and the rebuild
        // count with the new one
        refreshVerticalBarWidth(mPrefs);
        boolean layoutChanged = helpers.checkAndResetIfOverlappingOnScreen(-1);
        if (currentUserLayout && displayPip && !atomicOnCreate.get()) {
            if (helpers.hasLayoutTypeChanged()) {
                // The panes are rebuilt from scratch for a different layout type anyway.
                Log.i("Recreate page", "user layout, layout type changed");
                WindowUtil.releasePaneHost();
                WindowUtil.restartPinnedPipApp();
            }
            // layoutChanged: a screen number changed in the settings can put elements on one page,
            // and the overlap check then cuts or moves them. The panes need the new corners even
            // though neither the layout type nor the bars changed.
            if (layoutChanged || helpers.hasLayoutTypeChanged() || helpers.hasBarSettingsChanged()
                    || helpers.hasUserOpenedCreator()) {
                // Only the geometry may have changed. Rebuild the panes the non-destructive way so
                // their apps keep running (a released host would kill e.g. the Maps route). A pinned
                // PiP notices a changed rectangle itself in openAsPinnedPip().
                Log.i("Recreate page", "user layout, PiP geometry may have changed");
                WindowUtil.onPipGeometryChanged();
            }
        }

        if (mPrefs.getBoolean(Keys.NIGHT_MODE, false)) {
            Intent nightModeServiceIntent = new Intent(LauncherApplication.sApp, NightModeService.class);
            if (isServiceRunning(NightModeService.class)) {
                SysCalls.stopService(Launcher.this, nightModeServiceIntent);
                setServiceRunningCache(NightModeService.class, false);
            }
            if (ServiceIntentGate.startIfAvailable(this, nightModeServiceIntent, "resume night mode")) {
                setServiceRunningCache(NightModeService.class, true);
            }
        }

        if (helpers.hasCorrectionChanged()) {
            SysCalls.sendBroadcast(Launcher.this, new Intent(Keys.RECREATE));
            helpers.setCorrectionChanged(false);
        }

        helpers.setUserOpenedCreator(false);
        helpers.setBarSettingsChanged(false);
        helpers.setLayoutTypeChanged(false);

        getWindow().addFlags(Integer.MIN_VALUE);
        applySystemBarSettings();

        if (atomicOnCreate.get()) {
            Log.d("Recreate page", "Skipping recreateView — activity was recreated, loader already running");
            isRecreateActive = false;
            placeCustomElements("onResumePendingFreshCreate");
            return;
        }

        recreateView(currentUserLayout);
        if (leavingSafeMode) {
            placeCustomElements("safeModeLeft");
        }
    }

    private void cancelFastHomeDeferredWork() {
        if (mFastHomeDeferredResumeRunnable != null) {
            mHandler.removeCallbacks(mFastHomeDeferredResumeRunnable);
            mFastHomeDeferredResumeRunnable = null;
        }
        if (mFastHomeDeferredPipRunnable != null) {
            mHandler.removeCallbacks(mFastHomeDeferredPipRunnable);
            mFastHomeDeferredPipRunnable = null;
        }
        mHomeFromAllAppsPending = false;
        mFastHomeResumePending = false;
    }

    private void scheduleFastHomeDeferredPip() {
        mFastHomeDeferredPipRunnable = () -> {
            mFastHomeDeferredPipRunnable = null;
            if (mPaused || mWorkspace == null || isAllAppsVisible()) {
                return;
            }
            onResumePip = false;
            onBackPip = false;
            mPipStarter.initPip("fastHomeFromAllApps", null, false);
            mPipStarter.schedulePipWatchdog("fastHomeFromAllApps");
        };
        mHandler.postDelayed(mFastHomeDeferredPipRunnable, FAST_HOME_PIP_DEFER_MS);
    }

    /**
     * The LauncherNotify.NOTIFIER_* channels are static, so every entry lives as long as
     * the process and keeps this$0 == Launcher alive. Only a live Activity may register:
     * after onDestroy() the flag blocks late callbacks (broadcasts, postDelayed) that
     * would otherwise resurrect the leak.
     */
    private void registerNotifyRefreshers() {
        if (!canRegisterNotifyRefreshers()) {
            return;
        }
        LauncherNotify.NOTIFIER_MUSIC.addUiRefresher(mMusicWidget.refreshMusic, true);
        LauncherNotify.NOTIFIER_VIDEO.addUiRefresher(refreshVideo, true);
        LauncherNotify.NOTIFIER_BTAV.addUiRefresher(refreshBtav, true);
        LauncherNotify.NOTIFIER_DVR.addUiRefresher(refreshDvr, true);
        LauncherNotify.NOTIFIER_NAVIVIEW.addUiRefresher(refreshNaviView, false);
        LauncherNotify.NOTIFIER_NAVISTATE.addUiRefresher(refreshNaviState, false);
    }

    /** Unregisters this instance from every LauncherNotify channel. */
    private void unregisterNotifyRefreshers() {
        LauncherNotify.NOTIFIER_MUSIC.removeUiRefresher(mMusicWidget.refreshMusic);
        LauncherNotify.NOTIFIER_VIDEO.removeUiRefresher(refreshVideo);
        LauncherNotify.NOTIFIER_BTAV.removeUiRefresher(refreshBtav);
        LauncherNotify.NOTIFIER_DVR.removeUiRefresher(refreshDvr);
        LauncherNotify.NOTIFIER_NAVIVIEW.removeUiRefresher(refreshNaviView);
        LauncherNotify.NOTIFIER_NAVISTATE.removeUiRefresher(refreshNaviState);
    }

    /**
     * Music channel only, called from the broadcast receiver after HOME/RECENTS.
     *
     * Was going through the static mLauncher, so after an Activity restart the old
     * instance's receiver registered the new instance's refresher, or hit an NPE once
     * mLauncher had been cleared. Uses this instance's own field now.
     */
    private void registerMusicRefresher() {
        if (!canRegisterNotifyRefreshers()) {
            return;
        }
        LauncherNotify.NOTIFIER_MUSIC.addUiRefresher(mMusicWidget.refreshMusic, true);
    }

    private boolean canRegisterNotifyRefreshers() {
        if (mNotifyRefreshersReleased) {
            Log.d(TAG, "registerNotifyRefreshers: skipped, Activity already destroyed");
            return false;
        }
        if (isFinishing() || isDestroyed()) {
            Log.d(TAG, "registerNotifyRefreshers: skipped, isFinishing/isDestroyed");
            return false;
        }
        return true;
    }

    private void registerResumeRefreshersAndNotify() {
        registerNotifyRefreshers();

        // com.syu.ms (radio, MCU, Bluetooth): an FYT unit's only. Elsewhere tools stays null.
        CarStates car = CarStates.getCar(app);
        if (car == null) return;
        tools = car.getTools();

        if (!mRefreshersRegistered) {
            mRefreshersRegistered = true;
            tools.addRefreshLisenter(1, mRadioWidget.refreshRadioBand, 0);
            tools.addRefreshLisenter(1, mRadioWidget.refreshRadioFreq, 1, 2);
            tools.addRefreshLisenter(0, refreshMain, 0, 50, 60, 101, 31, 4);
            tools.addRefreshLisenter(4, refreshMain, 2, 3);
            tools.addRefreshLisenter(7, refreshMain, 1000);
            tools.addRefreshLisenter(2, refreshBtInfo, 0, 1, 2, 28, 26, 13, 9, 7);
        }

        tools.notify(0, 0, 50, 60, 101, 31);
        tools.notify(1, 0);
        tools.notify(1, 1);
        tools.notify(7, 1000);
        tools.notify(2, 0, 1, 2, 28, 26, 13, 9, 7);
    }

    private void restoreResumeMediaState() {
        if (firstLayout != null && !isfirstlayout) {
            firstLayout.setVisibility(View.VISIBLE);
        }
        isfirstlayout = false;
        mMusicWidget.lastpath = null;
        if (showKuwoContent && !AppUtil.isInTheTaskbar(getApplicationContext(), FytPackage.KWACTION)) {
            showKuwoContent = false;
            if (kuwomusic_playpause != null) {
                kuwomusic_playpause.setBackgroundResource(ResValue.getInstance().music_pause_icon);
            }
            if (mKwMusicName != null) {
                mKwMusicName.setText(R.string.car_kuwo);
            }
            if (mKwArtist != null) {
                mKwArtist.setText(R.string.music_author);
            }
        }
    }

    private boolean shouldProcessUpdateOnce(long updateOnce) {
        if (updateOnce < 0) {
            return false; // no updateOnce supplied -> let caller decide (not a duplicate)
        }

        long prev = LAST_PROCESSED_NONCE.get();
        if (updateOnce <= prev) {
            // duplicate/older -> skip
            android.util.Log.d("shouldProcessUpdateOnce", "Duplicate/older updateOnce, skipping. prev: " + prev + " updateOnce: " + updateOnce);
            return true;
        }

        // Try to CAS the new updateOnce; if CAS succeeds, this thread should process it.
        while (true) {
            boolean cas = LAST_PROCESSED_NONCE.compareAndSet(prev, updateOnce);
            android.util.Log.d("shouldProcessUpdateOnce", "CAS attempt: " + cas + ", prev: " + prev + ", updateOnce: " + updateOnce);
            if (cas) {
                // we recorded the new updateOnce -> this is the processor
                return false;
            }
            prev = LAST_PROCESSED_NONCE.get();
            if (updateOnce <= prev) {
                android.util.Log.d("shouldProcessUpdateOnce", "After retry, updateOnce <= prev. skipping. prev: " + prev + " updateOnce: " + updateOnce);
                return true;
            }
            // else retry CAS
        }
    }

    void recreateView(boolean userLayout) {
        interruptDrawer(true);
        Log.d(TAG, "recreateView");

        if (mModel == null || mWorkspace == null) {
            Log.w(TAG, "recreateView: model or workspace null — aborting reload");
            return;
        }

        // The rebind below starts by removing every page, the user page included, and bindScreens()
        // builds that page again. Building it here as well showed the launcher rebuilding twice on
        // the way back from the settings, the second time with empty app bars.
        boolean rebindRebuildsUserPage = false;
        try {
            long nowReload = SystemClock.uptimeMillis();
            // The flag is the launcher's; whether a load really runs is the model's to say (R1)
            final WorkspaceLoadWatch.Snapshot snapshot = mModel.loadSnapshot();
            final boolean liveLoad = snapshot.alive();
            if (mWorkspaceLoading && !liveLoad) {
                Log.w(TAG, "Loading flag set without a live load, reloading (" + snapshot + ")");
            }
            if ((mWorkspaceLoading && liveLoad) || nowReload - mLastForceReloadMs < FORCE_RELOAD_THROTTLE_MS) {
                if (mWorkspaceLoading && liveLoad) {
                    // Not lost: when that load has finished, it is run again if it began to bind before this request
                    mSkippedReloadAtMs = nowReload;
                    Log.d(TAG, "recreateView: load " + snapshot.loadId
                            + " in flight, the reload is kept until it has finished");
                } else {
                    Log.d(TAG, "recreateView: reload asked for a moment ago, skipping forceReload()");
                }
            } else {
                mLastForceReloadMs = nowReload;
                mSkippedReloadAtMs = 0L;
                mLoadWatchRestarts = 0;
                mLoadWatchExtraWaits = 0;
                Log.d(TAG, "recreateView: forceReload()");
                // Loading from here, not only from startBinding(): the reload takes a few dozen ms
                // on the loader thread first, and the layout checks of this same resume used to
                // judge the freshly created, still empty bar in that gap (as requestWorkspaceLoader()
                // does; the watchdog covers a bind that never comes).
                beginWorkspaceLoading("recreateView");
                mModel.forceReload("recreateView");
                rebindRebuildsUserPage = LauncherApplication.sApp.getResources().getBoolean(R.bool.apps_custom_page);
            }
        } catch (Exception e) {
            Log.e(TAG, "recreateView: forceReload failed", e);
        }

        mAppBars.mIsInitializingAppData = false;

        try {
            if (rebindRebuildsUserPage) {
                Log.d(TAG, "recreateView: user page left to the rebind");
            } else {
                mWorkspace.createUserPage();
            }
            mAppWidgetHost.startListening();
            if (!rebindRebuildsUserPage) {
                initViews();
            }
            setupViews();
            bindOnclickListener();
            restoreState(mSavedState);
        } catch (Exception e) {
            Log.e(TAG, "recreateView: setup failed", e);
        }

        // --- Restore visibility of bottom panels ---
        if (userLayout) {
            bottomButtons.setVisibility(View.GONE);
            bottomButtonsWidgets.setVisibility(View.VISIBLE);
        } else {
            bottomButtons.setVisibility(View.VISIBLE);
            bottomButtonsWidgets.setVisibility(View.GONE);
        }

        // --- Restore interaction (fix for immovable shortcuts/widgets) ---
        try {
            // Make workspace focusable & touch-enabled
            mWorkspace.setFocusable(true);
            mWorkspace.setClickable(true);
            mWorkspace.setLongClickable(true);

            // Rebind stale workspace references without rebuilding the whole DragLayer.
            if (mDragLayer != null && mWorkspace.getParent() != mDragLayer) {
                View existingWorkspace = mDragLayer.findViewById(R.id.workspace);
                if (existingWorkspace instanceof Workspace) {
                    mWorkspace = (Workspace) existingWorkspace;
                    Log.w(TAG, "recreateView: rebound stale workspace reference");
                } else {
                    ViewParent parent = mWorkspace.getParent();
                    if (parent instanceof ViewGroup) {
                        ((ViewGroup) parent).removeView(mWorkspace);
                    }
                    if (mWorkspace.getParent() == null) {
                        mDragLayer.addView(mWorkspace, 0);
                        Log.w(TAG, "recreateView: workspace reattached without clearing drag layer");
                    }
                }
            }

            if (mDragController != null) {
                mDragController.setDragScoller(mWorkspace);
                mDragController.setScrollView(mDragLayer);
                mDragController.setMoveTarget(mWorkspace);
                Log.d(TAG, "recreateView: drag controller relinked");
            }
        } catch (Exception e) {
            Log.w(TAG, "recreateView: drag setup skipped", e);
        }

        // --- Re-register UI elements ---
        registerMusicRefresher();

        if (isServiceRunning(FabOverlayService.class)) {
            Intent serviceIntent = new Intent(LauncherApplication.sApp, FabOverlayService.class);
            SysCalls.stopService(Launcher.this, serviceIntent);
            setServiceRunningCache(FabOverlayService.class, false);
        }

        mHandler.postDelayed(() -> {
            helpers.setFirstPreferenceWindow(false);
            helpers.setWallpaperWindow(false);
            helpers.setWasInRecents(false);
            closeSystemDialogs();
        }, 250);

        mHandler.postDelayed(() -> {
            SessionPrefs.get().edit().clear().apply();
        }, 350);

        mAppBars.triggerAppData();

        // --- Post layout stabilization ---
        mHandler.postDelayed(() -> {
            try {
                mWorkspace.requestLayout();
                mWorkspace.invalidate();
                Log.d(TAG, "recreateView: layout refresh done");
            } catch (Exception e) {
                Log.w(TAG, "recreateView: post layout refresh failed", e);
            }
        }, 200);
        mHomeRecovery.check("recreateView", true);
    }


    @Override
    protected void onPostResume() {
        if (mLockedBoot) {
            super.onPostResume();
            return;
        }
        super.onPostResume();
        helpers.setWidgetDropPip(false);

        // Back in front, whichever path below is taken: the permission flow goes on with its next
        // step once the resume has settled (see schedulePermissionFlow()).
        mPermissionFlow.schedulePermissionFlow();

        if (mHomeFromAllAppsPending) {
            mAppBars.requestPostResumeAppDataRefresh();
            mHomeWeather.scheduleWeatherCheckAfterHome();
            mHandler.postDelayed(() -> {
                onBackPip = false;
                onResumePip = false;
            }, 1500);
            return;
        }

        if (mFastHomeResumePending) {
            mFastHomeResumePending = false;
            mAppBars.requestPostResumeAppDataRefresh();
            mHomeWeather.scheduleWeatherCheckAfterHome();
            mHandler.postDelayed(() -> {
                onBackPip = false;
                onResumePip = false;
            }, 1500);
            return;
        }

        boolean currentUserLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        if (mPrefs.getBoolean("user_init_layout", !currentUserLayout) != currentUserLayout) {
            mPrefs.edit().putBoolean("user_init_layout", currentUserLayout).apply();
        }

        // The status bar swipe strip is started from onResume() (scheduleStatusBarSwipeDetectorSync()):
        // the two early returns above (home from all apps, fast home) used to skip it here.

        if (!mNightModeServiceStartPending
                && !isServiceRunning(NightModeService.class)
                && mPrefs.getBoolean(Keys.NIGHT_MODE, false)
                && helpers.displayStateBoolean()) {
            mNightModeServiceStartPending = true;
            mHandler.postDelayed(() -> {
                mNightModeServiceStartPending = false;
                Intent nightModeServiceIntent = new Intent(LauncherApplication.sApp, NightModeService.class);
                if (ServiceIntentGate.startIfAvailable(this, nightModeServiceIntent, "delayed night mode")) {
                    setServiceRunningCache(NightModeService.class, true);
                }
            }, Math.max(7000L, bootStallDelayMs())); // 7 s after a boot resume lands in the stall
        }

        if (!LauncherApplication.isFytDevice()) {
            if (!CanbusService.isRunning()) mStartupShortcuts.scheduleStats(true);
        } else if (!mCanbusServiceStartPending && !isServiceRunning(CanbusService.class)) {
            mCanbusServiceStartPending = true;
            mHandler.postDelayed(() -> {
                new CanbusAsyncTask(LauncherApplication.sApp).execute();
                mCanbusServiceStartPending = false;
            }, 7100); 
        }

        // PinnedPipFocus: false whenever the pinned PiP is shown, also right after the user touched
        // the launcher (PinnedPipFocus's window has the focus then), as before PinnedPipFocus.
        final boolean alreadyOnHome = mHasFocus;

        if (mWorkspace == null) {
            // Can be cases where mWorkspace is null, this prevents a NPE
            requestWorkspaceReloadFromRecovery("closeSystemDialogs");
            return;
        }
        Folder openFolder = mWorkspace.getOpenFolder();
        // In all these cases, only animate if we're already on home
        mWorkspace.exitWidgetResizeMode();
        if (alreadyOnHome && mState == State.WORKSPACE && !mWorkspace.isTouchActive() &&
                openFolder == null && !homeKeepsPage(DrawerHomeRule.Signal.RESUME)) {
            mWorkspace.moveToDefaultScreen(true);
        }

        mAppBars.requestPostResumeAppDataRefresh();

        mHomeWeather.scheduleWeatherCheckAfterHome();

        // Floating button
        floatingButton = mFab.checkIfFloatingButton();
        if (!floatingButton) {
            LauncherFab.sOverlayStepArmedForFab = false;
        } else if (hasOverlayPermission()) {
            mFab.startFabOverlayServiceAfterBootStall();
        } else if (!LauncherFab.sOverlayStepArmedForFab) {
            // The buttons need the overlay permission. Its screen used to be opened from here on
            // every resume, on top of whatever the permission flow had just opened, and leaving it
            // without granting reopened it at once. Now it is a step of the flow like everything
            // else: asked for the buttons (once more, if it was declined earlier), and not again
            // until they are switched off and on.
            LauncherFab.sOverlayStepArmedForFab = true;
            LauncherPermissionFlow.armOverlayStep();
        }

        mHandler.postDelayed(()-> {
            closeSystemDialogs();
        }, 250);

        mHandler.postDelayed(() -> {
            onBackPip = false;
            onResumePip = false; 
        }, 1500); 
    }













    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        if (mLockedBoot) {
            super.onRequestPermissionsResult(requestCode, permissions, grantResults);
            return;
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CODE_STORAGE) {
            mPermissionFlow.onRuntimeRequestResult(permissions, grantResults);
        }
    }










    @Override 
    protected void onPause() {
        if (mLockedBoot) {
            super.onPause();
            return;
        }
        HomeButton home = homeButton();
        if (home != null) home.pausing();
        closeItemMenu();
        if (mDragLayer != null) mDragLayer.closeFolderMenu(-1);
        if (mAppsCustomizeContent != null) mAppsCustomizeContent.dismissDrawerFolder();
        AppListDialogFragment.dismissListDialog(getSupportFragmentManager());
        AppListStatsDialogFragment.dismissListDialog(getSupportFragmentManager());
        AppListPipDialogFragment.dismissListDialog(getSupportFragmentManager());
        super.onPause();
        FytRatingBridgeStarter.onLauncherPaused(this);
        // Before the early return below: an overlay window, it would keep the focus from the next
        // activity.
        PinnedPipFocus.release("launcher paused");
        // The 7870's ROM pauses and resumes the launcher six times in the 16 s after a wake (capture
        // 26-10-2026 19:45:55); this says what took the screen each time. The app is the one
        // ForegroundAppTracker saw last, which needs no query here.
        long sinceWake = WakeDetection.msSinceWake();
        if (sinceWake >= 0L && sinceWake <= PAUSE_AFTER_WAKE_LOG_MS) {
            String front = ForegroundAppTracker.lastKnownPackage();
            Log.i(TAG, "onPause " + sinceWake / 1000L + " s after the wake, in front: "
                    + (front != null ? front : "unknown"));
        }
        allowPip = false;
        if (mColdPip != null) mColdPip.cancel();
        mPipStarter.cancelHostPreparation();
        // The bar on every page keeps its window and its views through a pause (BarViews)
        cleanWidgetBar();
        if (mWorkspace != null) {
            // Something else takes the screen - usually an app opened from the bottom or the side
            // bar: the auto-hide bar goes away now instead of waiting for its timeout. (Already
            // done above in widget bar mode; with the bar hidden this does nothing.)
            mWorkspace.hideAutoHideBarIfShown("launcher paused");
        }
        cancelFastHomeDeferredWork();
        if (mHomeButtonPressed && isOnMainWorkspaceScreen()) return;
        if (mWorkspace != null) {
            // The bar edge handle is an overlay window: it must not stay above the next activity.
            // (Skipped above for a home press on the home screen, where the launcher stays in front.)
            mWorkspace.setEdgeHandleHostVisible(false);
        }
        Log.d(TAG, "---->>> onPause");
        // Sees other apps' processes as the system launcher only; any other has PaneYieldWatcher.
        mHandler.postDelayed(()-> {
            if (mLauncher == this && (Utils.topApp(FytPackage.hicarAction)
                || Utils.topApp(FytPackage.fourcamera2Action))) {
                WindowUtil.removePip();
            }
        }, 100);        
        InstallShortcutReceiver.enableInstallQueue();
        mPaused = true;
        mMusicWidget.invalidateStartupPlayback();
        mDragController.cancelDrag();
        mDragController.resetLastGestureUpTime();
        unregisterNotifyRefreshers();
        clearGaoDeData();
        if (mWorkspace.getCustomContentCallbacks() != null) {
            mWorkspace.getCustomContentCallbacks().onHide();
        }
        if(mPlayer != null) {
            if(mPlayer.isPlaying()) {
                mPlayer.stop();
            }
            mPlayer.reset();
            mPlayer.release();
            mPlayer = null;
        }
        if (isServiceRunning(FabOverlayService.class)) {
            mFab.hideOverlayFab();
        }

        scheduleStatusBarSwipeDetectorSync();
    }

    @Override
    protected void onStop() {
        if (mLockedBoot) {
            super.onStop();
            return;
        }
        closeItemMenu();
        closeNotificationsDialog();
        super.onStop();
        Log.d(TAG, "---->>> onStop");
        if (mSystemBars != null) {
            mSystemBars.peek().setOnScreen(false);
        }
        interruptDrawer(true);
        if (mWorkspace != null) {
            // Safety net for the bar edge handle (an overlay window): onPause() leaves it up for a
            // home press on the home screen, but nothing of the launcher is visible any more now.
            mWorkspace.setEdgeHandleHostVisible(false);
        }
        // The wallpaper picker (or whatever came up instead) now covers the launcher.
        mWallpaperPicker.hideWallpaperPickerIndicator();
        NotificationListener mediaListener = NotificationListener.getInstance();
        if (mediaListener != null) {
            mediaListener.endPaneRestart();
        }
        // Deferred, and cancelled if onStart() follows quickly.
        //
        // During a wake the ROM brings its own activities up and the launcher goes through a full
        // stop/start within ~80 ms (onStop 55.303, onStart 55.385 in the capture). Removing the
        // panes on that stop tore down a rebuild that was already half done -- dual had both apps
        // started -- and onResume then built everything again from scratch, a second or two later.
        // The pane windows survive a stop: the activity's token stays valid and each ActivityView
        // only turns its VirtualDisplay off on surfaceDestroyed, so a brief stop costs nothing.
        // A real departure still removes them, just STOP_REMOVE_PIP_GRACE_MS later.
        mHandler.removeCallbacks(mDeferredStopRemovePip);
        mStopRemovePipPending = true;
        mHandler.postDelayed(mDeferredStopRemovePip, STOP_REMOVE_PIP_GRACE_MS);
        isfirstlayout = true;
        FirstFrameAnimatorHelper.setIsVisible(false);
        if(mPlayer != null) {
            if(mPlayer.isPlaying()) {
                mPlayer.stop();
            }
            mPlayer.reset();
            mPlayer.release();
            mPlayer = null;
        }
        stopHomeReceivers();
        mHomeWeather.cancelWeatherCallbacks();
    }

    @Override
    public void onDestroy() {
        if (mLockedBoot) {
            unregisterLockedBootReceiver();
            unregisterPresentReceiver();
            if (mLockedHandler != null) {
                mLockedHandler.removeCallbacks(mHandOffCheck);
                if (mReplaceBackstop != null) {
                    mLockedHandler.removeCallbacks(mReplaceBackstop);
                }
            }
            if (mLockedHomeView != null) {
                mLockedHomeView.setOnFrameShown(null);
            }
            LauncherApplication.onWallpaperOnlyHome(this, false);
            super.onDestroy();
            if (DirectBootPlan.completeAtHomesEnd(mHandedOff)) {
                // Ended after the unlock: StrictMode may come now. Nothing when the next home has completed it.
                final Context app = getApplicationContext();
                new Handler(Looper.getMainLooper()).post(() -> LauncherApplication.completeStartAfterUnlock(app));
            }
            return;
        }
        stopHomeReceivers();
        mStartupShortcuts.stop();
        mAppBars.firstSetup.cancel();
        finishColdPipStart();
        mMusicWidget.invalidateStartupPlayback();
        mPipStarter.cancelHostPreparation();
        closeItemMenu();
        closeNotificationsDialog();
        if (mPrefs != null) {
            mPrefs.unregisterOnSharedPreferenceChangeListener(mWidgetStyleListener);
        }
        mHomeRecovery.release();
        CanbusService.onLauncherDestroyed(this);
        if (mSystemBars != null) mSystemBars.release();
        if (mSurfaceWindows != null) {
            mSurfaceWindows.release();
        }
        if (mDrawerOverlay != null) {
            mDrawerOverlay.releaseNow();
        }
        super.onDestroy();
        mHandler.removeCallbacks(mStartWidgetSortRunnable);
        mHandler.removeCallbacks(mHealthLine);
        mHandler.removeCallbacks(mStatusBarStyleBackstop);
        // This activity's worker thread ends with it: what was handed to it still runs, nothing new is
        // (the only user is onStart(), which does not come after this)
        mDrawerWallpaper.clear();
        if (bg instanceof java.util.concurrent.ExecutorService) {
            ((java.util.concurrent.ExecutorService) bg).shutdown();
        }
        Log.d(TAG, "---->>> onDestroy");
        // Why a destroy that is a recreation: if it still happens after uiMode was declared, the
        // next capture names the change (assetsPaths would be an overlay, which cannot be declared).
        int changing = changingConfigurations();
        Log.i(TAG, "onDestroy: isChangingConfigurations=" + isChangingConfigurations()
                + ", changes=" + (changing == -1 ? "unknown" : "0x" + Integer.toHexString(changing)
                        + " (" + ConfigChanges.describe(changing) + ")"));
        mWallpaperPicker.hideWallpaperPickerIndicator();
        mPermissionFlow.onDestroy();
        if (mLauncher == this) {
            PinnedPipFocus.release("launcher destroyed");
        }
        // Unconditional, and before any field is cleared. onPause() returns early on
        // (mHomeButtonPressed && isOnMainWorkspaceScreen()), so leaving via HOME from the
        // main screen never unregistered the refreshers and the static NOTIFIER_* kept
        // Launcher$11 -> the whole Launcher alive (8.9 MB in the heap dump).
        mNotifyRefreshersReleased = true;
        unregisterNotifyRefreshers();
        LauncherNotify.releaseAllFor(this);

        // The panes go now; a removal still deferred from onStop() has nothing left to do.
        mStopRemovePipPending = false;
        mHandler.removeCallbacks(mDeferredStopRemovePip);
        // Recreated for a change the manifest cannot declare (a theme overlay after a change of the
        // wallpaper, say): the apps in the panes must not start from the beginning. Their displays are
        // handed over -- the views are taken off the panes, the displays marked as donors and parked
        // with the reaper -- before removePip() and cleanup() take the windows away; the new instance's
        // panes take them over (WindowHostVdView.takeDonorDisplay), and the reaper releases what nobody
        // took after its wait. A plain destroy works as it always did.
        final boolean panesHandedOver = isChangingConfigurations() && mWindowHost != null
                && LauncherApplication.canHostPips();
        if (panesHandedOver) {
            try {
                mWindowHost.retireActivityViews();
                Log.i(TAG, "onDestroy: panes handed over");
            } catch (Throwable t) {
                Log.w(TAG, "onDestroy: handing the panes over failed", t);
            }
        }
        if (mLauncher == this) {
            Log.d("onDestroy", "removePip");
            WindowUtil.removePip();
        }
        if (mWindowHost != null) {
            try {
                mWindowHost.cleanup();
            } catch (Throwable t) {
                Log.w(TAG, "onDestroy: WindowHost cleanup failed", t);
            }
            mWindowHost = null;
        }        
        if (tools != null) {
            tools.removeRefreshLisenter(0, refreshMain);
            tools.removeRefreshLisenter(4, refreshMain);
            tools.removeRefreshLisenter(7, refreshMain);
            tools.removeRefreshLisenter(2, refreshBtInfo);
            tools.removeRefreshLisenter(1, mRadioWidget.refreshRadioBand);
            tools.removeRefreshLisenter(1, mRadioWidget.refreshRadioFreq);
        }
        purgeMyRefreshListeners();
        mRefreshersRegistered = false;
        unregisterAllReceivers();
        if (kwAPi != null) {
            try {
                kwAPi.unRegisterPlayerStatusListener(this);
            } catch (Throwable t) {
                Log.w(TAG, "onDestroy: KWAPI unregister failed", t);
            }
            kwAPi = null;
        }        
        TimeUpdateReceiver.unregister(this);
        mHomeWeather.release();
        if (mHandler != null) {
            mHandler.removeMessages(1);
            mHandler.removeMessages(0);
            mHandler.removeCallbacksAndMessages(null);
        }
        if (handler != null) {
            handler.removeCallbacksAndMessages(null);
        }
        if (!panesHandedOver) {
            if (mLauncher == this) WindowHostAvReaper.releaseAll();
            // Synchronous, and after every other owner has let go: catches the ActivityViews the
            // panes and the reaper lost track of -- above all the previous host whose delayed
            // retireActivityViews() was just cleared from the handler -- before they pin this
            // Activity through their native TaskStackListener registration.
            WindowHostActivityView.releaseAllFor(this);
        }
        clearBarWidgetReferences();
        mWorkspace.removeCallbacks(mBuildLayersRunnable);
        removePendingOnDrawListener();
        LauncherAppState app = LauncherAppState.getInstance();
        if (isChangingConfigurations()) {
            // Check if the loader should be stopped (using ViewModel logic)
            if (mViewModel.shouldStopLoader()) {
                mModel.stopLoader("destroy, configuration change");
            }
            // Release UI resources
            if (mAppsCustomizeContent != null) {
                mAppsCustomizeContent.surrender();
            }
        } else {
            // Activity is permanently destroyed
            mModel.stopLoader("destroy");
            if (mAppsCustomizeContent != null) {
                mAppsCustomizeContent.surrender();
            }
        }
        if (mAppsCustomizeTabHost != null) {
            mAppsCustomizeTabHost.setOnTabChangedListener(null);
            mAppsCustomizeTabHost = null;
        }
        app.setLauncher(null);
        mHandler.removeCallbacks(mWidgetBootRefresh);
        mHandler.removeCallbacks(mWidgetsListenAgain);
        try {
            mAppWidgetHost.stopListening();
            mAppWidgetHost = null;
        } catch (NullPointerException ex) {
            Log.w(TAG, "problem while stopping AppWidgetHost during Launcher destruction", ex);
        }
        mWidgetsToAdvance.clear();
        TextKeyListener.getInstance().release();
        if (mModel != null) {
            mModel.unbindItemInfosAndClearQueuedBindRunnables();
        }
        getContentResolver().unregisterContentObserver(mWidgetObserver);
        mDragLayer.clearAllResizeFrames();
        ((ViewGroup) mWorkspace.getParent()).removeAllViews();
        mWorkspace.removeAllViews();
        mWorkspace.onWorkspaceDestroy();
        ImeAnchor.releaseFor(getWindowManager());
        mDragController = null;
        mWorkspace = null;
        mMusicWidget.ivALbumBg = null;
        mMusicWidget.ivALbumBgTwo = null;
        mMusicWidget.releaseBarTexts();
        weatherImg1 = null;
        weatherCity1 = null;
        weatherTemp = null;
        weatherWeather1 = null;
        clearAllCustomViews();
        LauncherAnimUtils.onDestroyActivity();
        stopServicesOnDestroy();
        // Clear static references to avoid memory leaks after Activity destruction
        if (mLauncher == this) {
            mLauncher = null;
        }
        mAllAppView = null;
        wallpaperButton = null;
        widgetButton = null;
        settingsButton = null;
        wallpaperButtonWidgets = null;
        settingsButtonWidgets = null;
    }

    /**
     * Removes every listener owned by this Activity from RemoteTools' Callback lists.
     *
     * removeRefreshLisenter() leaves one entry behind (channel 7 / refreshMain), which keeps
     * this$0 alive and leaks the whole launcher. This is a belt-and-braces sweep: it walks the
     * RemoteTools instance looking for Callback objects and drops any Lisenter whose target is
     * one of our listeners. Call it from onDestroy(), AFTER the regular removeRefreshLisenter()
     * calls, so the normal path stays in charge and this only mops up what it missed.
     */
    private void purgeMyRefreshListeners() {
        if (tools == null) return;
        try {
            java.util.Set<Object> mine = java.util.Collections.newSetFromMap(
                    new java.util.IdentityHashMap<Object, Boolean>());
            mine.add(refreshMain);
            mine.add(mRadioWidget.refreshRadioBand);
            mine.add(mRadioWidget.refreshRadioFreq);
            mine.add(refreshBtInfo);

            int removed = 0;
            for (java.lang.reflect.Field f : tools.getClass().getDeclaredFields()) {
                f.setAccessible(true);
                Object v = f.get(tools);
                if (v instanceof java.util.Map) {
                    for (Object o : ((java.util.Map<?, ?>) v).values()) removed += purgeCallback(o, mine);
                } else if (v instanceof java.util.Collection) {
                    for (Object o : (java.util.Collection<?>) v) removed += purgeCallback(o, mine);
                } else if (v instanceof Object[]) {
                    for (Object o : (Object[]) v) removed += purgeCallback(o, mine);
                } else {
                    removed += purgeCallback(v, mine);
                }
            }
            if (removed > 0) {
                Log.i(TAG, "purgeMyRefreshListeners: swept " + removed + " stale entry/entries");
            }
        } catch (Throwable t) {
            Log.w(TAG, "purgeMyRefreshListeners failed", t);
        }
    }

    /** Drops our listeners from a single Callback's mLisenters list. Returns how many were removed. */
    private static int purgeCallback(Object cb, java.util.Set<Object> mine) {
        if (!(cb instanceof com.syu.remote.Callback)) return 0;
        try {
            java.lang.reflect.Field fList =
                    com.syu.remote.Callback.class.getDeclaredField("mLisenters");
            fList.setAccessible(true);
            java.util.List<?> list = (java.util.List<?>) fList.get(cb);
            if (list == null) return 0;

            int removed = 0;
            java.lang.reflect.Field fTarget = null;
            // The list is touched from the binder thread too, so guard the iteration.
            synchronized (list) {
                for (java.util.Iterator<?> it = list.iterator(); it.hasNext(); ) {
                    Object entry = it.next();
                    if (entry == null) continue;
                    if (fTarget == null) {
                        fTarget = entry.getClass().getDeclaredField("lisenter");
                        fTarget.setAccessible(true);
                    }
                    if (mine.contains(fTarget.get(entry))) {
                        it.remove();
                        removed++;
                    }
                }
            }
            return removed;
        } catch (Throwable t) {
            Log.w(TAG, "purgeCallback failed", t);
            return 0;
        }
    }

    private void unregisterAllReceivers() {
        BroadcastReceiver[] receivers = {
            removeMusic,
            mAutoMap,
        };
        
        for (BroadcastReceiver receiver : receivers) {
            if (receiver != null) {
                try {
                    unregisterReceiver(receiver);
                } catch (IllegalArgumentException e) {
                    // Receiver wasn't registered
                }
            }
        }
        
        // Clear references
        removeMusic = null;
        mAutoMap = null;
        mReceiver = null;
        mCloseSystemDialogsReceiver = null;
    }      

    boolean hasOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return Settings.canDrawOverlays(this);
        }
        return true;
    }
    
    public static boolean isServiceRunning(Class<? extends Service> serviceClass) {
        // Services of this process know it themselves: no getRunningServices() round trip (all the
        // services of the system, on every resume once the cache had expired), and no stale cache
        // after WakeDetection stopped one behind this cache's back.
        if (serviceClass == NightModeService.class) {
            return NightModeService.isRunning();
        }
        if (serviceClass == CanbusService.class) {
            return CanbusService.isRunning();
        }
        if (serviceClass == FabOverlayService.class) {
            return FabOverlayService.isRunning();
        }
        String serviceName = serviceClass.getName();
        long now = SystemClock.uptimeMillis();
        synchronized (sServiceRunningCacheLock) {
            Long checkedAt = sServiceRunningCacheTime.get(serviceName);
            Boolean running = sServiceRunningCache.get(serviceName);
            if (checkedAt != null && running != null && now - checkedAt < SERVICE_RUNNING_CACHE_MS) {
                return running;
            }
        }

        ActivityManager activityManager = (ActivityManager) LauncherApplication.sApp.getSystemService(Context.ACTIVITY_SERVICE);
        boolean isRunning = false;
        if (activityManager != null) {
            List<ActivityManager.RunningServiceInfo> runningServices = activityManager.getRunningServices(Integer.MAX_VALUE);
            for (ActivityManager.RunningServiceInfo service : runningServices) {
                if (serviceName.equals(service.service.getClassName())) {
                    isRunning = true;
                    break;
                }
            }
        }
        setServiceRunningCache(serviceClass, isRunning);
        return isRunning;
    }

    static void setServiceRunningCache(Class<? extends Service> serviceClass, boolean isRunning) {
        synchronized (sServiceRunningCacheLock) {
            String serviceName = serviceClass.getName();
            sServiceRunningCache.put(serviceName, isRunning);
            sServiceRunningCacheTime.put(serviceName, SystemClock.uptimeMillis());
        }
    }

    /**
     * The configuration changes behind a recreation (Activity.getChangingConfigurations(), which is
     * not in the public SDK, so by reflection); -1 where that is refused.
     */
    private int changingConfigurations() {
        try {
            return (Integer) android.app.Activity.class.getMethod("getChangingConfigurations").invoke(this);
        } catch (Throwable t) {
            return -1;
        }
    }

    private void stopServicesOnDestroy() {
        // Not WakeDetectionService: sleep and wake are the process', not this activity's, and a
        // recreation of the activity used to end their handling for good (see WakeDetection).
        // Nor NightModeService on a recreation: its onDestroy() cancels the SunTask of the whole
        // process (the lights' too), the new instance's startService() finds it running and does
        // nothing (onStartCommand() is idempotent), and it came back 7.4 s late on the 7870.
        // CanbusService and FabOverlayService stay as they were: FabOverlayService adds overlay
        // views at its start, so starting it twice could add them twice.
        if (!isChangingConfigurations()) {
            SysCalls.stopService(Launcher.this, new Intent(LauncherApplication.sApp, NightModeService.class));
            setServiceRunningCache(NightModeService.class, false);
        }
        SysCalls.stopService(Launcher.this, new Intent(LauncherApplication.sApp, CanbusService.class));
        setServiceRunningCache(CanbusService.class, false);
        SysCalls.stopService(Launcher.this, new Intent(LauncherApplication.sApp, FabOverlayService.class));
        setServiceRunningCache(FabOverlayService.class, false);
        mHandler.removeCallbacks(mFab.mDeferredFabStart);
        mHandler.removeCallbacks(mAppBars.mApplyPendingBarSnapshots);
        mHandler.removeCallbacks(mSyncStatusBarSwipeDetector);
        // On recreation the new launcher can be created before this one is destroyed; the strip
        // then belongs to it and must not be stopped here.
        if (mLauncher == this || mLauncher == null) {
            SysCalls.stopService(Launcher.this, new Intent(LauncherApplication.sApp, StatusBarSwipeDetector.class));
            setServiceRunningCache(StatusBarSwipeDetector.class, false);
        }
    }

    private void scheduleStatusBarSwipeDetectorSync() {
        mHandler.removeCallbacks(mSyncStatusBarSwipeDetector);
        mHandler.postDelayed(mSyncStatusBarSwipeDetector, SWIPE_DETECTOR_SYNC_DELAY_MS);
    }

    /**
     * Brings the status bar swipe strip in line with the launcher: running while the launcher is
     * resumed and the option is on, stopped otherwise. Scheduled by both onResume() and onPause(),
     * so a quick pause/resume ends in the right state; the separate delayed start and stop used to
     * overtake each other. Starting a running service only delivers another onStartCommand() and
     * stopping a stopped one does nothing, so this does not trust the isServiceRunning() cache,
     * which could still say "running" while a stop was pending.
     */
    private void syncStatusBarSwipeDetector() {
        if (isDestroyed() || isFinishing()) {
            return; // stopServicesOnDestroy() takes care of it
        }
        statusBarSwipeDetection = mPrefs.getBoolean(Keys.SWIPE_DETECTOR, false);
        Intent intent = new Intent(LauncherApplication.sApp, StatusBarSwipeDetector.class);
        Context app = LauncherApplication.sApp;
        // The start or stop itself is a binder call into the activity manager, which waits for its
        // lock: on a pause while the panes were being started it held the main thread for 2 s
        // (capture 06-10 17:07), and the sound channel restore queued behind it came 2.9 s late.
        // One serial thread keeps the starts and stops in the order they were decided.
        // Auto-hide has its own full-width input strip, including horizontal paging.
        boolean overHiddenBar = statusBarHiddenBySetting();
        refreshStatusBarSurface("detector settings");
        if (!mPaused && statusBarSwipeDetection && !overHiddenBar && LauncherApplication.hasSystemPrivileges()) {
            setServiceRunningCache(StatusBarSwipeDetector.class, true);
            SWIPE_DETECTOR_EXEC.execute(() -> {
                if (!ServiceIntentGate.startIfAvailable(app, intent, "status bar swipe detector")) {
                    setServiceRunningCache(StatusBarSwipeDetector.class, false);
                }
            });
        } else {
            setServiceRunningCache(StatusBarSwipeDetector.class, false);
            SWIPE_DETECTOR_EXEC.execute(() -> {
                try {
                    SysCalls.stopService(app, intent);
                } catch (Throwable t) {
                    Log.w(TAG, "Could not stop the status bar swipe detector: " + t);
                }
            });
        }
    }

    /** Starts and stops StatusBarSwipeDetector off the main thread, in order; see above. */
    private static final Executor SWIPE_DETECTOR_EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "SwipeDetectorSync");
        t.setDaemon(true);
        return t;
    });

    // Handle widget click events
    @Override
    public void onWidgetClicked(int appWidgetId) {
        helpers.setWidgetClicked(true);
        handler.postDelayed(new Runnable() { 
            @Override
            public void run() {
                String widgetPkgName = Launcher.this.getWidgetPackageName(appWidgetId);
                
                ActivityManager activityManager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
                List<ActivityManager.RunningAppProcessInfo> appProcesses = activityManager.getRunningAppProcesses();
                for(ActivityManager.RunningAppProcessInfo appProcess : appProcesses) {
                    if (appProcess.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND 
                    && appProcess.importanceReasonCode == ActivityManager.RunningAppProcessInfo.REASON_UNKNOWN) { 
                        if (appProcess.processName.contains(":")) {
                            appProcess.processName = appProcess.processName.substring(0, appProcess.processName.indexOf(":"));
                        }

                        if (widgetPkgName.contains(appProcess.processName)) {
                            //Log.d("WidgetClick", "Clicked Widget ID: " + appWidgetId + " package name: " + widgetPkgName + " foreground activity: " + appProcess.processName);
                            Intent launchIntent = getPackageManager().getLaunchIntentForPackage(widgetPkgName);
                            try {
                                ComponentName componentName = launchIntent.getComponent();
                                PackageManager pm = getPackageManager();
                                ApplicationInfo appInfo = pm.getApplicationInfo(componentName.getPackageName(), 0);
                                String appTitle = appInfo.loadLabel(pm).toString();
                                AppListBean bean = new AppListBean(appTitle, componentName.getPackageName(), componentName.getClassName());
                                Launcher.this.mAppBars.refreshLeftCycle(bean);
                                cleanWidgetBar();
                            } catch (PackageManager.NameNotFoundException e) {
                                throw new RuntimeException(e);
                            }
                        }
                    }
                }
                helpers.setWidgetClicked(false);
            }
        }, 1000);
    }

    public String getWidgetPackageName(int widgetId) {
        AppWidgetProviderInfo providerInfo = mAppWidgetManager.getAppWidgetInfo(widgetId);
        
        if (providerInfo != null) {
            ComponentName provider = providerInfo.provider;
            if (provider != null) {
                return provider.getPackageName();
            }
        }
        return ""; 
    }

    /** The top logged last by getPageTopOnScreen(), so that the line comes once per change. */
    private int mPageTopLogged = Integer.MIN_VALUE;

    /**
     * Where the home screen's pages begin on the screen, in px from its top: the first page's box as measured
     * (Workspace.barBoxOnScreen(), else the window's top inset, else the status bar's resource). The rule: an
     * element placed by its distance from the page's top (the statistics window, the panes, the pinned PiP's
     * rectangle) is put that far below this, which is where the creator shows it. The status bar's resource is
     * not that place: in landscape on the A55 it is higher than the inset the window really has, and the
     * statistics window lay that much lower than in the creator (the owner, 2026-11-18).
     */
    public int getPageTopOnScreen() {
        int top = mWorkspace != null ? mWorkspace.barBoxOnScreen().top : getPageStatusBarHeight();
        if (top != mPageTopLogged) {
            mPageTopLogged = top;
            Log.i(TAG, "The pages begin " + top + " px from the top of the screen (status bar resource "
                    + getStatusBarHeight() + " px)");
        }
        return top;
    }

    public int getStatusBarHeight() { 
          int result = 0;
          int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");
          if (resourceId > 0) {
              result = getResources().getDimensionPixelSize(resourceId);
          } 
          return result;
    }

    /**
     * The status bar's room at the top of the page, px: {@link #getStatusBarHeight()}, none while the user hides the
     * bar (the page takes the whole height then, DragLayer). What the bar maths takes off the screen in landscape, as the
     * screen creator counts the page's box (HorizontalBarDimensions.pageStatusBarHeight).
     */
    public int getPageStatusBarHeight() {
        return HorizontalBarDimensions.pageStatusBarHeight(!statusBarHiddenBySetting(), getStatusBarHeight());
    }

    /**
     * Current horizontal bar height in px - the same value Workspace uses for the regular bar and the
     * auto-hide overlay. Shortest-edge rule (portrait: screen width, landscape: screen height minus
     * the status bar); the user multiplier when Keys.RESIZABLE_HORIZONTAL_BAR is on, the hardcoded
     * 0.142 / 0.1638 otherwise. Computed on demand, so a changed preference applies immediately.
     */
    public int getHorizontalBarHeight() {
        SharedPreferences prefs = mPrefs != null ? mPrefs : HomePrefs.of(this);
        boolean portrait = getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;
        int statusBarHeight = portrait ? 0 : getPageStatusBarHeight();
        return HorizontalBarDimensions.computeBarHeight(prefs, portrait, screenWidth, screenHeight, statusBarHeight);
    }

    public void pipOverview() {
        screenWidth = getResources().getDisplayMetrics().widthPixels;
        userLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        boolean userStats = mPrefs.getBoolean(Keys.USER_STATS, false);
        if (userLayout && userStats) {
            helpers.setPipStarted(true);
            helpers.setForegroundAppOpened(false);
            // On openPip()'s worker thread: a drawer opened meanwhile is still open (D-134)
            if (!DrawerPipGate.blocks()) {
                helpers.setInAllApps(false);
            }
            helpers.setInWidgets(false);
            helpers.setInRecent(false);
            helpers.setInOverviewMode(false);
            Intent intentpip = new Intent(Keys.PIP_STARTED);
            SysCalls.sendBroadcast(Launcher.this, intentpip);
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private void initRegisterReceiver() {
        // Runs after the first frame (see onCreate()): unregisterAllReceivers() may have run first.
        if (isDestroyed() || removeMusic == null) {
            return;
        }
        // Both matter on FYT units only: FYT's SystemUI sends com.fyt.systemui.remove (for
        // com.syu.music), and MyAutoMapReceiver ignores AutoNavi until com.syu.ms has reported
        // the ACC state. Elsewhere they cost two binder calls, and every AutoNavi broadcast a
        // getRunningTasks() call.
        if (!LauncherApplication.isFytDevice()) {
            return;
        }
        IntentFilter musicFilter = new IntentFilter();
        musicFilter.addAction("com.fyt.systemui.remove");
        this.mAutoMap = new MyAutoMapReceiver();
        IntentFilter amapFilter = new IntentFilter();
        amapFilter.addAction("AUTONAVI_STANDARD_BROADCAST_SEND");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(this.removeMusic, musicFilter, Context.RECEIVER_EXPORTED);
            registerReceiver(this.mAutoMap, amapFilter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(this.removeMusic, musicFilter);
            registerReceiver(this.mAutoMap, amapFilter);
        }
    }

    public void updateView() {
        if (mTvSettings != null) {
            mTvSettings.setText(R.string.car_settings);
        }
        if (mTvCar != null) {
            mTvCar.setText(R.string.car_car);
        }
        if (mTvNavi != null) {
            mTvNavi.setText(R.string.car_navi);
        }
        if (mTvMusic != null) {
            mTvMusic.setText(R.string.car_music);
        }
        if (mTvRadio != null) {
            mTvRadio.setText(R.string.car_radio);
        }
        if (mMiuDrive != null) {
            mMiuDrive.setText(R.string.car_miu_drive);
        }
        if (mTvAux != null) {
            mTvAux.setText(R.string.car_aux);
        }
        if (mTvBt != null) {
            mTvBt.setText(R.string.car_bt);
        }
        if (mTvMovie != null) {
            mTvMovie.setText(R.string.car_video);
        }
        if (mTvFile != null) {
            mTvFile.setText(R.string.car_file);
        }
        if (mTvGallery != null) {
            mTvGallery.setText(R.string.car_gallery);
        }
        if (mTvDVR != null) {
            mTvDVR.setText(R.string.car_dvr);
        }
        if (mTvApps != null) {
            mTvApps.setText(R.string.car_app);
        }
        if (mKwMusicName != null) {
            mKwMusicName.setText(R.string.car_kuwo);
        }
        if (mKwArtist != null) {
            mKwArtist.setText(R.string.music_author);
        }
        if (mTvBtPhoneName != null) {
            mTvBtPhoneName.setText(R.string.car_bt_notconnect);
        }
        if (mTvCanbus != null) {
            mTvCanbus.setText(R.string.car_canbus);
        }
        if (mTvGuide != null) {
            mTvGuide.setText(Utils.getNameToStr("car_guide"));
        }
        if (mTvCalculator != null) {
            mTvCalculator.setText(Utils.getNameToStr("car_calculator"));
        }
        if (mTvEq != null) {
            mTvEq.setText(R.string.car_eq);
        }
    }








    @Override
    protected void onUserLeaveHint() {
        if (mLockedBoot) {
            super.onUserLeaveHint();
            return;
        }
        super.onUserLeaveHint();
        sPausedFromUserAction = true;
    }

    protected boolean hasCustomContentToLeft() {
        return false;
    }

    protected void addCustomContentToLeft() {
    }

    protected void invalidateHasCustomContentToLeft() {
        if (mWorkspace != null && !mWorkspace.getScreenOrder().isEmpty()) {
            if (!mWorkspace.hasCustomContent() && hasCustomContentToLeft()) {
                mWorkspace.createCustomContentPage();
                addCustomContentToLeft();
            } else if (mWorkspace.hasCustomContent() && !hasCustomContentToLeft()) {
                mWorkspace.removeCustomContentPage();
            }
        }
    }

    private void updateGlobalIcons() {
        boolean searchVisible = false;
        boolean voiceVisible = false;
        int coi = getCurrentOrientationIndexForGlobalIcons();
        if (sGlobalSearchIcon[coi] == null || sVoiceSearchIcon[coi] == null || sAppMarketIcon[coi] == null) {
            searchVisible = updateGlobalSearchIcon();
            voiceVisible = updateVoiceSearchIcon(searchVisible);
        }
        if (sGlobalSearchIcon[coi] != null) {
            updateGlobalSearchIcon(sGlobalSearchIcon[coi]);
            searchVisible = true;
        }
        if (sVoiceSearchIcon[coi] != null) {
            updateVoiceSearchIcon(sVoiceSearchIcon[coi]);
            voiceVisible = true;
        }
        if (mSearchDropTargetBar != null) {
            mSearchDropTargetBar.onSearchPackagesChanged(searchVisible, voiceVisible);
        }
    }

    private void checkForLocaleChange() {
        if (sLocaleConfiguration == null) {
            new AsyncTask<Void, Void, LocaleConfiguration>() {
                @Override
                protected LocaleConfiguration doInBackground(Void[] unused) {
                    LocaleConfiguration localeConfiguration = new LocaleConfiguration();
                    readConfiguration(Launcher.this, localeConfiguration);
                    return localeConfiguration;
                }

                @Override
                protected void onProgress(Void[] progress) {
                    //
                }

                @Override
                protected void onPostExecute(LocaleConfiguration result) {
                    sLocaleConfiguration = result;
                    checkForLocaleChange();  // recursive, but now with a locale configuration
                }

                @Override
                protected void onBackgroundError(Exception e) {
                    //
                }
            }.execute();
            return;
        }

        final Configuration configuration = getResources().getConfiguration();

        final String previousLocale = sLocaleConfiguration.locale;
        final String locale = configuration.locale.toString();

        final int previousMcc = sLocaleConfiguration.mcc;
        final int mcc = configuration.mcc;

        final int previousMnc = sLocaleConfiguration.mnc;
        final int mnc = configuration.mnc;

        boolean localeChanged = !locale.equals(previousLocale) || mcc != previousMcc || mnc != previousMnc;

        if (localeChanged) {
            sLocaleConfiguration.locale = locale;
            sLocaleConfiguration.mcc = mcc;
            sLocaleConfiguration.mnc = mnc;

            // Only another language throws the icons away, not the SIM card's network, which a boot often changes
            // (LocaleCheck)
            boolean flush = LocaleCheck.flushesIcons(previousLocale, locale);
            Log.i(TAG, "Since the last start: " + LocaleCheck.describe(previousLocale, locale, previousMcc, mcc,
                    previousMnc, mnc) + (flush ? "; the icons and their names are read again" : "; the icons stay"));
            if (flush) {
                mIconCache.flush();
            }

            final LocaleConfiguration localeConfiguration = sLocaleConfiguration;
            new Thread("WriteLocaleConfiguration") {
                @Override
                public void run() {
                    writeConfiguration(Launcher.this, localeConfiguration);
                }
            }.start();
        }
    }

    private static class LocaleConfiguration {
        public String locale;
        public int mcc = -1;
        public int mnc = -1;
    }

    private static void readConfiguration(Context context, LocaleConfiguration configuration) {
        DataInputStream in = null;
        try {
            in = new DataInputStream(context.openFileInput(PREFERENCES));
            configuration.locale = in.readUTF();
            configuration.mcc = in.readInt();
            configuration.mnc = in.readInt();
        } catch (FileNotFoundException e) {
            // Ignore
        } catch (IOException e) {
            // Ignore
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException e) {
                    // Ignore
                }
            }
        }
    }

    private static void writeConfiguration(Context context, LocaleConfiguration configuration) {
        DataOutputStream out = null;
        try {
            out = new DataOutputStream(context.openFileOutput(PREFERENCES, MODE_PRIVATE));
            out.writeUTF(configuration.locale);
            out.writeInt(configuration.mcc);
            out.writeInt(configuration.mnc);
            out.flush();
        } catch (FileNotFoundException e) {
            // Ignore
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            context.getFileStreamPath(PREFERENCES).delete();
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException e) {
                    // Ignore
                }
            }
        }
    }

    public Stats getStats() {
        return mStats;
    }

    public LayoutInflater getInflater() {
        return mInflater;
    }

    public View getAllAppsButton() {
        return mAllAppsButton;
    }

    public DragLayer getDragLayer() {
        return mDragLayer;
    }

    public boolean isDraggingEnabled() {
        return !mModel.isLoadingWorkspace();
    }

    static int getScreen() {
        int i;
        synchronized (sLock) {
            i = sScreen;
        }
        return i;
    }

    static void setScreen(int screen) {
        synchronized (sLock) {
            sScreen = screen;
        }
    }

    /**
     * Returns whether we should delay spring loaded mode -- for shortcuts and widgets that have
     * a configuration step, this allows the proper animations to run after other transitions.
     */
    private boolean completeAdd(PendingAddArguments args) {
        boolean result = false;
        switch (args.requestCode) {
            case REQUEST_PICK_APPLICATION:
                completeAddApplication(args.intent, args.container, args.screenId, args.cellX,
                        args.cellY);
                break;
            case REQUEST_PICK_SHORTCUT:
                processShortcut(args.intent);
                break;
            case REQUEST_CREATE_SHORTCUT:
                completeAddShortcut(args.intent, args.container, args.screenId, args.cellX,
                        args.cellY, args.halfCell);
                result = true;
                break;
            case REQUEST_CREATE_APPWIDGET:
                Log.i("WIDGET", "REQUEST_CREATE_APPWIDGET");
                int appWidgetId = args.intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
                completeAddAppWidget(appWidgetId, args.container, args.screenId, null, null);
                result = true;
                break;
        }
        // Before adding this resetAddInfo(), after a shortcut was added to a workspace screen,
        // if you turned the screen off and then back while in All Apps, Launcher would not
        // return to the workspace. Clearing mAddInfo.container here fixes this issue
        resetAddInfo();      
        return result;
    }

    public byte[] getbyte(String str) {
        byte[] b_return = new byte[32];
        for (int i = 0; i < str.length(); i++) {
            char a = str.charAt(i);
            b_return[i] = (byte) a;
        }
        return b_return;
    }

    void selectFolderApps(long id, boolean home, String name, java.util.Set<String> apps) {
        startActivityForResult(DrawerAppsFragment.folderIntent(this, id, home, name, apps), REQUEST_FOLDER_APPS);
    }

    /** A configuration change may have replaced the original folder view while the picker was open. */
    private void applyFolderApps() {
        Intent result = mPendingFolderApps;
        if (result == null) return;
        long id = result.getLongExtra(DrawerAppsFragment.FOLDER_ID, -1);
        ArrayList<String> selection = result.getStringArrayListExtra(DrawerAppsFragment.FOLDER_APPS);
        if (selection == null || id < 0) {
            mPendingFolderApps = null;
            return;
        }
        if (result.getBooleanExtra(DrawerAppsFragment.HOME_FOLDER, false)) {
            if (mWorkspaceLoading || mWorkspace == null) return;
            FolderInfo info = sFolders.get(id);
            View icon = info == null ? null : mWorkspace.getViewForTag(info);
            if (icon instanceof FolderIcon) {
                ((FolderIcon) icon).getFolder().applySelection(new HashSet<>(selection));
            }
        } else {
            HomePrefs prefs = HomePrefs.of(this);
            DrawerFolders folders = DrawerFolders.load(prefs, DrawerTabsStore.load(prefs, null));
            DrawerFolders.Entry entry = folders.get((int) id);
            if (entry != null) {
                entry.select(selection);
                folders.save(prefs);
            }
        }
        mPendingFolderApps = null;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (mLockedBoot) {
            super.onActivityResult(requestCode, resultCode, data);
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_FOLDER_APPS) {
            if (resultCode == RESULT_OK) mPendingFolderApps = data;
            return;
        }
        if (requestCode == StartNotices.REQUEST_HOME) return;
        if (LauncherPermissionFlow.isPermissionFlowRequest(requestCode)) {
            // Only logged here: the next step starts from onPostResume(), once the launcher is
            // really back in front. These results used to fall through into the widget and
            // shortcut handling below as well, which strips empty screens on RESULT_CANCELED -
            // what a Settings screen returns when it is left with "back".
            mPermissionFlow.onPermissionScreenResult(requestCode);
            return;
        }
        mWaitingForResult = false;
        int pendingAddWidgetId = mPendingAddWidgetId;
        mPendingAddWidgetId = -1;

        if (requestCode == REQUEST_BIND_APPWIDGET) {
            Log.i("WIDGET", "REQUEST_BIND_APPWIDGET");
            int appWidgetId = data != null ?
                    data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) : -1;


            if (resultCode == RESULT_CANCELED) {
                completeTwoStageWidgetDrop(RESULT_CANCELED, appWidgetId);
            } else if (resultCode == RESULT_OK) {
                addAppWidgetImpl(appWidgetId, mPendingAddInfo, null, mPendingAddWidgetInfo);
            }
            return;
        } else if (requestCode == REQUEST_PICK_WALLPAPER) {
            if (resultCode == RESULT_OK && mWorkspace.isInOverviewMode()) {
                mWorkspace.exitOverviewMode(false);
            }
            return;
        }

        boolean delayExitSpringLoadedMode = false;
        boolean isWidgetDrop = (requestCode == REQUEST_PICK_APPWIDGET ||
                requestCode == REQUEST_CREATE_APPWIDGET);

        // We have special handling for widgets
        if (isWidgetDrop) {
            Log.i("WIDGET", "isWidgetDrop");
            int appWidgetId = data != null ?
                    data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) : -1;
            if (appWidgetId < 0) {
                appWidgetId = pendingAddWidgetId;
                try {
                    completeTwoStageWidgetDrop(resultCode, appWidgetId);
                } catch (Exception e) {
                    Log.e(TAG, "appWidgetId (EXTRA_APPWIDGET_ID) was not returned from the widget configuration activity. Error: " + e.getMessage());
                    completeTwoStageWidgetDrop(RESULT_CANCELED, appWidgetId);                    
                }
            } else {
                completeTwoStageWidgetDrop(resultCode, appWidgetId);
            }
            mWorkspace.triggerStripEmptyScreens("Launcher, onActivityResult(), 1", false);
            return;
        }

        // A shortcut from the tray: added below or cancelled, its screen is no longer awaited
        mWorkspace.releaseScreenForAdd();

        // The pattern used here is that a user PICKs a specific application,
        // which, depending on the target, might need to CREATE the actual target.

        // For example, the user would PICK_SHORTCUT for "Music playlist", and we
        // launch over to the Music app to actually CREATE_SHORTCUT.
        if (resultCode == RESULT_OK && mPendingAddInfo.container != ItemInfo.NO_ID) {
            final PendingAddArguments args = new PendingAddArguments();
            args.requestCode = requestCode;
            args.intent = data;
            args.container = mPendingAddInfo.container;
            args.screenId = mPendingAddInfo.screenId;
            args.cellX = mPendingAddInfo.cellX;
            args.cellY = mPendingAddInfo.cellY;
            args.halfCell = mPendingAddInfo.halfCell;
            if (isWorkspaceLocked()) {
                sPendingAddList.add(args);
            } else {
                delayExitSpringLoadedMode = completeAdd(args);
            }
        } else if (resultCode == RESULT_CANCELED) {
            mWorkspace.triggerStripEmptyScreens("Launcher, onActivityResult(), 2", false);
        }
        mDragLayer.clearAnimatedView();
        // Exit spring loaded mode if necessary after cancelling the configuration of a widget
        exitSpringLoadedDragModeDelayed((resultCode != RESULT_CANCELED), delayExitSpringLoadedMode,
                null);
    }
    
    private void completeTwoStageWidgetDrop(final int resultCode, final int appWidgetId) {
        CellLayout cellLayout =
                (CellLayout) mWorkspace.getScreenWithId(mPendingAddInfo.screenId);
        Runnable onCompleteRunnable = null;
        int animationType = 0;

        AppWidgetHostView boundWidget = null;
        if (resultCode == RESULT_OK) {
            animationType = Workspace.COMPLETE_TWO_STAGE_WIDGET_DROP_ANIMATION;
            final AppWidgetHostView layout = mAppWidgetHost.createView(LauncherApplication.sApp, appWidgetId,
                    mPendingAddWidgetInfo);
            boundWidget = layout;
            onCompleteRunnable = new Runnable() {
                @Override
                public void run() {
                    Log.i("WIDGET", "completeTwoStageWidgetDrop");
                    completeAddAppWidget(appWidgetId, mPendingAddInfo.container,
                            mPendingAddInfo.screenId, layout, null);
                    exitSpringLoadedDragModeDelayed((resultCode != RESULT_CANCELED), false,
                            null);
                }
            };
        } else if (resultCode == RESULT_CANCELED) {
            animationType = Workspace.CANCEL_TWO_STAGE_WIDGET_DROP_ANIMATION;
            mWorkspace.releaseScreenForAdd();
            onCompleteRunnable = new Runnable() {
                @Override
                public void run() {
                    exitSpringLoadedDragModeDelayed((resultCode != RESULT_CANCELED), false,
                            null);
                }
            };
        }
        if (mDragLayer.getAnimatedView() != null) {
            mWorkspace.animateWidgetDrop(mPendingAddInfo, cellLayout,
                    (DragView) mDragLayer.getAnimatedView(), onCompleteRunnable,
                    animationType, boundWidget, true);
        } else {
            // The animated view may be null in the case of a rotation during widget configuration
            if (onCompleteRunnable != null) {
                final Runnable completeR = onCompleteRunnable;
                Runnable r = new Runnable() {
                    private int mCountDown = 20;
                    @Override
                    public void run() {
                        if (mCountDown-- > 0) {
                            if (mWorkspace != null) {
                                if (mWorkspace.getScreenWithId(mPendingAddInfo.screenId) == null) {
                                    mWorkspace.postDelayed(this, 200);
                                } else {
                                    completeR.run();
                                }
                            }
                        } else {
                            Log.e(TAG, String.format("after about %d ms, workspace still not ready for insert widget."
                                    , 20 * 200));
                        }
                    }
                };
                r.run();
            }
        }
    }

    public void setSoundBtn() {
        if (getCustomView(Config.SOUND) != null) {
            Objects.requireNonNull(getCustomView(Config.SOUND)).setBackgroundResource(R.drawable.car_sound_icon);
        }
        if (getCustomView(Config.CLOLSESOUND) != null) {
            Objects.requireNonNull(getCustomView(Config.CLOLSESOUND)).setBackgroundResource(R.drawable.car_sound_icon);
        }
        if (getCustomView(Config.WS_SOUND) != null) {
            Objects.requireNonNull(getCustomView(Config.WS_SOUND)).setBackgroundResource(R.drawable.car_sound_icon);
        }
        if (getCustomView(Config.WS_CLOSESOUND) != null) {
            Objects.requireNonNull(getCustomView(Config.WS_CLOSESOUND)).setBackgroundResource(R.drawable.car_sound_icon);
        }
    }

    public void setSoundCloseBtn() {
        if (getCustomView(Config.SOUND) != null) {
            Objects.requireNonNull(getCustomView(Config.SOUND)).setBackgroundResource(R.drawable.car_sound_close_icon);
        }
        if (getCustomView(Config.CLOLSESOUND) != null) {
            Objects.requireNonNull(getCustomView(Config.CLOLSESOUND)).setBackgroundResource(R.drawable.car_sound_close_icon);
        }
        if (getCustomView(Config.WS_SOUND) != null) {
            Objects.requireNonNull(getCustomView(Config.WS_SOUND)).setBackgroundResource(R.drawable.car_sound_close_icon);
        }
        if (getCustomView(Config.WS_CLOSESOUND) != null) {
            Objects.requireNonNull(getCustomView(Config.WS_CLOSESOUND)).setBackgroundResource(R.drawable.car_sound_close_icon);
        }
    }

    protected void onFinishBindingItems() {
        if (mWorkspace != null && hasCustomContentToLeft() && mWorkspace.hasCustomContent()) {
            addCustomContentToLeft();
        }
    }

    public void resetQSBScroll() {
        mSearchDropTargetBar.animate().translationY(0.0f).start();
        getQsbBar().animate().translationY(0.0f).start();
    }

    protected void startSettings() {
        endStatusPeek("settings");
    }

    public QSBScroller addToCustomContentPage(View customContent, CustomContentCallbacks callbacks, String description) {
        mWorkspace.addToCustomContentPage(customContent, callbacks, description);
        return mQsbScroller;
    }

    public int getTopOffsetForCustomContent() {
        return mWorkspace.getPaddingTop();
    }

    /**
     * Any touch on the launcher; see UserTouches. Not from onUserInteraction(): Android calls that
     * from performUserLeaving() as well, whenever an activity is started over the launcher -- by
     * com.syu.ms at a wake too -- and every such app looked tapped (captures 12-10-2026: each
     * wake's HomeFrontGuard ended on it, "the user opened something").
     */
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (mLockedBoot) {
            return super.dispatchTouchEvent(ev);
        }
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_UP) {
            com.syu.util.UserTouches.note();
        }
        if (action == MotionEvent.ACTION_DOWN) {
            com.syu.util.WindowHostVdView.noteLauncherInteraction();
            mMusicWidget.onBarTouchDown();
            // FYT's pinned PiP keeps the focus from this window: the keyboard and the keys follow
            // the touch through PinnedPipFocus's window instead.
            PinnedPipFocus.onLauncherTouchDown(this);
            if (mSystemBars != null) {
                // For the log, while the status bar is shown for a while only: on the surface under it or not
                mSystemBars.peek().noteTouchDown(ev.getRawY());
            }
        }
        // A swipe down from the top edge that brings the hidden status bar is the system's, not a tap, and a swipe up or
        // down under the bar shown for a while is the surface's there (TopEdgeSwipe)
        boolean down = action == MotionEvent.ACTION_DOWN;
        TopEdgeSwipe.Verdict edge = topEdgeSwipe().onTouch(action, ev.getRawX(), ev.getRawY(), ev.getEventTime(),
                down ? topEdgeSwipeZone() : 0, down ? topSurfaceBottom() : 0);
        if (edge == TopEdgeSwipe.Verdict.CANCEL) {
            TopEdgeSwipe.Action fired = topEdgeSwipe().firedAction();
            Log.i(TAG, fired == TopEdgeSwipe.Action.NONE
                    ? "A swipe down from the top edge brings the status bar: the home screen's views do not get it"
                    : "A swipe under the shown status bar (" + fired + "): the home screen's views do not get it");
            MotionEvent cancel = MotionEvent.obtain(ev);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            dispatchBelowEdge(cancel);
            cancel.recycle();
            onTopGesture(edge, fired, action, ev.getRawY(), ev.getEventTime());
            return true;
        }
        if (edge == TopEdgeSwipe.Verdict.SWALLOW) {
            // The rest of that swipe: the status bar follows it (StatusBarPeek.onTopGesture)
            onTopGesture(edge, topEdgeSwipe().firedAction(), action, ev.getRawY(), ev.getEventTime());
            return true;
        }
        return dispatchBelowEdge(ev);
    }

    private boolean dispatchBelowEdge(MotionEvent ev) {
        if (mWorkspace == null) return super.dispatchTouchEvent(ev);
        return mWorkspace.homeGestures().dispatch(ev, super::dispatchTouchEvent);
    }

    /** The launcher's window: a swipe down from the top edge that brings a hidden status bar is no tap. */
    private TopEdgeSwipe mTopEdgeSwipe;

    private TopEdgeSwipe topEdgeSwipe() {
        if (mTopEdgeSwipe == null) {
            mTopEdgeSwipe = new TopEdgeSwipe(android.view.ViewConfiguration.get(this).getScaledTouchSlop(),
                    android.view.ViewConfiguration.getLongPressTimeout());
        }
        return mTopEdgeSwipe;
    }

    /**
     * The height of the top edge from which a swipe down brings the hidden status bar, px; 0 while the bar is shown
     * (TopEdgeSwipe). For the launcher's window and the bars' windows, at the down of a touch.
     */
    int topEdgeSwipeZone() {
        if (mSurfaceWindows != null && mSurfaceWindows.ownsDown()) return 0;
        return mSystemBars == null ? 0 : mSystemBars.peek().edgeZone();
    }

    /** {@link #topEdgeSwipeZone()} of the launcher there is now, 0 without one: for the bars' windows. */
    static int topEdgeSwipeZoneNow() {
        Launcher launcher = getLauncher();
        return launcher == null ? 0 : launcher.topEdgeSwipeZone();
    }

    /**
     * The bottom of the surface under the status bar shown for a while that the launcher's windows watch, px; 0 while the
     * bar is not shown or an input monitor watches the surface (StatusBarPeek.watchedSurfaceBottom).
     */
    int topSurfaceBottom() {
        return mSystemBars == null ? 0 : mSystemBars.peek().watchedSurfaceBottom();
    }

    /** {@link #topSurfaceBottom()} of the launcher there is now, 0 without one: for the bars' windows. */
    static int topSurfaceBottomNow() {
        Launcher launcher = getLauncher();
        return launcher == null ? 0 : launcher.topSurfaceBottom();
    }

    /**
     * The bottom of the surface under the status bar shown for a while, watched by a monitor or not, px; 0 while the bar
     * is not shown. A touch that goes down above it is the surface's, not a gesture of the home screen (HomeGestures).
     */
    int statusBarSurfaceBottom() {
        return mSystemBars == null ? 0 : mSystemBars.peek().surfaceBottom();
    }

    /**
     * A swipe the top's watcher cancelled the views for (TopEdgeSwipe: its start, CANCEL, and the rest of it, SWALLOW;
     * {@code fired} is TopEdgeSwipe.firedAction): from the top edge, the bar the system brings becomes the window's own
     * (NONE), or over the surface under the shown bar, the bar hidden or the notifications. From Android 11 the bar
     * follows the finger from the start (StatusBarPeek.onTopGesture, D-145).
     *
     * @param action the event's masked action
     */
    void onTopGesture(TopEdgeSwipe.Verdict verdict, TopEdgeSwipe.Action fired, int action, float rawY, long time) {
        if (mSystemBars != null) {
            mSystemBars.peek().onTopGesture(verdict, fired, action, rawY, time);
        }
    }

    /** {@link #onTopGesture} for the launcher there is now: for the bars' windows. */
    static void topGestureNow(TopEdgeSwipe.Verdict verdict, TopEdgeSwipe.Action fired, int action, float rawY,
                              long time) {
        Launcher launcher = getLauncher();
        if (launcher != null) {
            launcher.onTopGesture(verdict, fired, action, rawY, time);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        if (mLockedBoot) {
            super.onWindowFocusChanged(hasFocus);
            return;
        }
        super.onWindowFocusChanged(hasFocus);
        // PinnedPipFocus: while the pinned PiP is shown this window has no focus, whatever the user
        // touches; PinnedPipFocus's window has it on the launcher's behalf. Not called then, and
        // mHasFocus stays false, as before PinnedPipFocus.
        mHasFocus = hasFocus;
        systemBars().onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            com.syu.util.WindowHostVdView.noteLauncherInteraction();
            mHomeRecovery.check("focus", false);
            if (mColdPip != null) mColdPip.request("focus", false);
        }
    }

    private boolean acceptFilter() {
        InputMethodManager inputManager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        return !inputManager.isFullscreenMode();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (mLockedBoot) {
            return super.onKeyDown(keyCode, event);
        }
        int uniChar = event.getUnicodeChar();
        boolean handled = super.onKeyDown(keyCode, event);
        boolean isKeyNotWhitespace = uniChar > 0 && !Character.isWhitespace(uniChar);
        if (!handled && acceptFilter() && isKeyNotWhitespace) {
            boolean gotKey = TextKeyListener.getInstance().onKeyDown(mWorkspace, mDefaultKeySsb, keyCode, event);
            if (gotKey && mDefaultKeySsb != null && mDefaultKeySsb.length() > 0) {
                return onSearchRequested();
            }
        }
        if (keyCode == 82 && event.isLongPress()) {
            return true;
        }
        return handled;
    }

    private String getTypedText() {
        return mDefaultKeySsb.toString();
    }

    private void clearTypedText() {
        mDefaultKeySsb.clear();
        mDefaultKeySsb.clearSpans();
        Selection.setSelection(mDefaultKeySsb, 0);
    }

    private static State intToState(int stateOrdinal) {
        State state = State.WORKSPACE;
        State[] stateValues = State.valuesCustom();
        for (int i = 0; i < stateValues.length; i++) {
            if (stateValues[i].ordinal() == stateOrdinal) {
                State state2 = stateValues[i];
                return state2;
            }
        }
        return state;
    }

    private void restoreState(Bundle savedState) {
        if (savedState != null) {
            State state = intToState(savedState.getInt(RUNTIME_STATE, State.WORKSPACE.ordinal()));
            if (state == State.APPS_CUSTOMIZE) {
                mOnResumeState = State.APPS_CUSTOMIZE;
            }
            int currentScreen = savedState.getInt(RUNTIME_STATE_CURRENT_SCREEN, PagedView.INVALID_RESTORE_PAGE);
            if (currentScreen != -1001) {
                mWorkspace.setRestorePage(currentScreen);
            }
            long pendingAddContainer = savedState.getLong(RUNTIME_STATE_PENDING_ADD_CONTAINER, -1L);
            long pendingAddScreen = savedState.getLong(RUNTIME_STATE_PENDING_ADD_SCREEN, -1L);
            if (pendingAddContainer != -1 && pendingAddScreen > -1) {
                mPendingAddInfo.container = pendingAddContainer;
                mPendingAddInfo.screenId = pendingAddScreen;
                mPendingAddInfo.cellX = savedState.getInt(RUNTIME_STATE_PENDING_ADD_CELL_X);
                mPendingAddInfo.cellY = savedState.getInt(RUNTIME_STATE_PENDING_ADD_CELL_Y);
                mPendingAddInfo.halfCell = savedState.getInt(RUNTIME_STATE_PENDING_HALF_CELL);
                mPendingAddInfo.spanX = savedState.getInt(RUNTIME_STATE_PENDING_ADD_SPAN_X);
                mPendingAddInfo.spanY = savedState.getInt(RUNTIME_STATE_PENDING_ADD_SPAN_Y);
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    mPendingAddWidgetInfo = savedState.getParcelable(
                        RUNTIME_STATE_PENDING_ADD_WIDGET_INFO, 
                        AppWidgetProviderInfo.class
                    );
                } else {
                    mPendingAddWidgetInfo = savedState.getParcelable(
                        RUNTIME_STATE_PENDING_ADD_WIDGET_INFO
                    );
                }
                mPendingAddWidgetId = savedState.getInt(RUNTIME_STATE_PENDING_ADD_WIDGET_ID);
                mWaitingForResult = true;
                mRestoring = true;
            }
            boolean renameFolder = savedState.getBoolean(RUNTIME_STATE_PENDING_FOLDER_RENAME, false);
            if (renameFolder) {
                long id = savedState.getLong(RUNTIME_STATE_PENDING_FOLDER_RENAME_ID);
                mFolderInfo = mModel.getFolderById(this, sFolders, id);
                mRestoring = true;
            }
            if (mAppsCustomizeTabHost != null) {
                String curTab = savedState.getString("apps_customize_currentTab");
                if (curTab != null) {
                    mAppsCustomizeTabHost.setContentTypeImmediate(mAppsCustomizeTabHost.getContentTypeForTabTag(curTab));
                    mAppsCustomizeContent.loadAssociatedPages(mAppsCustomizeContent.getCurrentPage());
                }
                int currentIndex = savedState.getInt("apps_customize_currentIndex");
                mAppsCustomizeContent.restorePageForIndex(currentIndex);
            }
        }
    }

    public void putCustomView(String key, View view) {
        if (view == null) return;
        customViewMap.put(key, view);
    }

    @Nullable
    public View getCustomView(String key) {
        if (customViewMap == null) return null; 
        return customViewMap.get(key);
    }

    public void clearAllCustomViews() {
        try {
            Map<String, View> map = this.customViewMap;
            if (map == null || map.isEmpty()) return;
            for (Iterator<Map.Entry<String, View>> it = map.entrySet().iterator(); it.hasNext();) {
                Map.Entry<String, View> e = it.next();
                View v = e.getValue();
                if (v != null) {
                    try {
                        v.setOnClickListener(null);
                        v.setOnLongClickListener(null);
                        v.setOnTouchListener(null);
                    } catch (Throwable ignored) {}
                    if (v.getParent() instanceof ViewGroup) {
                        try {
                            ((ViewGroup) v.getParent()).removeView(v);
                        } catch (Throwable ignored) {}
                    }
                }
                it.remove();
            }
            map.clear();
        } catch (Throwable t) {
            Log.w("Launcher", "clearAllCustomViews failed", t);
        }
    }

    public void removeCustomView(String key) {
        if (key == null) return;
        try {
            Map<String, View> map = this.customViewMap; // adjust name if different
            if (map == null) return;
            View v = map.remove(key);
            if (v != null) {
                // detach listeners we may have added from Launcher side (best-effort)
                try {
                    v.setOnClickListener(null);
                    v.setOnLongClickListener(null);
                    v.setOnTouchListener(null);
                } catch (Throwable ignored) {}

                // remove from parent if any
                if (v.getParent() instanceof ViewGroup) {
                    try {
                        ((ViewGroup) v.getParent()).removeView(v);
                    } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable t) {
            Log.w("Launcher", "removeCustomView failed for key=" + key, t);
        }
    }

    private void initHashMap() {
        if (mHotseat != null) {
            putCustomView(Config.NAVI, mHotseat.findViewById(ResValue.getInstance().m_navi_btn));
            putCustomView(Config.VOICE, mHotseat.findViewById(ResValue.getInstance().m_voice_btn));
            putCustomView(Config.SETTING, mHotseat.findViewById(ResValue.getInstance().m_set_btn));
            putCustomView(Config.VIDEO, mHotseat.findViewById(ResValue.getInstance().m_video_btn));
            putCustomView(Config.BT, mHotseat.findViewById(ResValue.getInstance().m_bt_btn));
            putCustomView(Config.RADIO, mHotseat.findViewById(ResValue.getInstance().m_radio_btn));
            putCustomView(Config.MUSIC, mHotseat.findViewById(ResValue.getInstance().m_music_btn));
            putCustomView(Config.BTAV, mHotseat.findViewById(ResValue.getInstance().m_btav_btn));
            putCustomView(Config.ECAR, mHotseat.findViewById(ResValue.getInstance().m_ecar_btn));
            putCustomView(Config.SOS, mHotseat.findViewById(ResValue.getInstance().m_sos_btn));
            putCustomView(Config.KUWO, mHotseat.findViewById(ResValue.getInstance().m_kuwo_btn));
            putCustomView(Config.UNICAR, mHotseat.findViewById(ResValue.getInstance().m_unicar_btn));
            putCustomView(Config.KLFM, mHotseat.findViewById(ResValue.getInstance().m_klfm_btn));
            putCustomView(Config.HONGFANS, mHotseat.findViewById(ResValue.getInstance().m_hongfans_btn));
            putCustomView(Config.DVR, mHotseat.findViewById(ResValue.getInstance().m_dvr_btn));
            putCustomView(Config.LIGHT, mHotseat.findViewById(ResValue.getInstance().m_light_btn));
            putCustomView(Config.CLOLSESCREEN, mHotseat.findViewById(ResValue.getInstance().m_screen_btn));
            putCustomView(Config.WIFI, mHotseat.findViewById(ResValue.getInstance().m_wifi_btn));
            putCustomView(Config.SOUND, mHotseat.findViewById(ResValue.getInstance().m_sound_btn));
            putCustomView(Config.CLOLSESOUND, mHotseat.findViewById(ResValue.getInstance().m_closesound_btn));
            putCustomView(Config.BRIGHT, mHotseat.findViewById(ResValue.getInstance().m_bright_btn));
            putCustomView(Config.EQ, mHotseat.findViewById(ResValue.getInstance().m_eq_btn));
            putCustomView(Config.TIME, mHotseat.findViewById(ResValue.getInstance().m_time_btn));
            putCustomView(Config.ALLAPP, mHotseat.findViewById(ResValue.getInstance().m_allapp_btn));
            putCustomView(Config.BROWSER, mHotseat.findViewById(ResValue.getInstance().m_browser_btn));
            putCustomView(Config.NEWEYE, mHotseat.findViewById(ResValue.getInstance().m_neweye_btn));
            putCustomView(Config.CANBUS, mHotseat.findViewById(ResValue.getInstance().m_canbus_btn));
            putCustomView(Config.FILE, mHotseat.findViewById(ResValue.getInstance().m_file_btn));
            mHotseatApps = (TextView) mHotseat.findViewById(ResValue.getInstance().hotseat_apps);
            if (LauncherApplication.sApp.getResources().getBoolean(R.bool.weather_show)) {
                weatherImg = (ImageView) mHotseat.findViewById(ResValue.getInstance().weather_imge);
                weatherCity = (TextView) mHotseat.findViewById(ResValue.getInstance().weather_city);
                weatherWeather = (TextView) mHotseat.findViewById(ResValue.getInstance().weather_weather);
                weatherTemp = (TextView) mHotseat.findViewById(ResValue.getInstance().weather_temp);
                weatherTempRange = (TextView) mHotseat.findViewById(ResValue.getInstance().weather_temp_range);
                weatherTempRange1 = (TextView) mHotseat.findViewById(ResValue.getInstance().weather_temp_range1);
                weatherWind = (TextView) mHotseat.findViewById(ResValue.getInstance().weather_wind);
            }
            if (getCustomView(Config.NAVI) != null) {
                getCustomView(Config.NAVI).setOnClickListener(this);
            }
            if (getCustomView(Config.VOICE) != null) {
                getCustomView(Config.VOICE).setOnClickListener(this);
            }
            if (getCustomView(Config.SETTING) != null) {
                getCustomView(Config.SETTING).setOnClickListener(this);
            }
            if (getCustomView(Config.VIDEO) != null) {
                getCustomView(Config.VIDEO).setOnClickListener(this);
            }
            if (getCustomView(Config.BRIGHT) != null) {
                getCustomView(Config.BRIGHT).setOnClickListener(this);
            }
            if (getCustomView(Config.BT) != null) {
                getCustomView(Config.BT).setOnClickListener(this);
            }
            if (getCustomView(Config.RADIO) != null) {
                getCustomView(Config.RADIO).setOnClickListener(this);
            }
            if (getCustomView(Config.MUSIC) != null) {
                getCustomView(Config.MUSIC).setOnClickListener(this);
            }
            if (getCustomView(Config.BTAV) != null) {
                getCustomView(Config.BTAV).setOnClickListener(this);
            }
            if (getCustomView(Config.ECAR) != null) {
                getCustomView(Config.ECAR).setOnClickListener(this);
            }
            if (getCustomView(Config.SOS) != null) {
                getCustomView(Config.SOS).setOnClickListener(this);
            }
            if (getCustomView(Config.KUWO) != null) {
                getCustomView(Config.KUWO).setOnClickListener(this);
            }
            if (getCustomView(Config.UNICAR) != null) {
                getCustomView(Config.UNICAR).setOnClickListener(this);
            }
            if (getCustomView(Config.KLFM) != null) {
                getCustomView(Config.KLFM).setOnClickListener(this);
            }
            if (getCustomView(Config.HONGFANS) != null) {
                getCustomView(Config.HONGFANS).setOnClickListener(this);
            }
            if (getCustomView(Config.DVR) != null) {
                getCustomView(Config.DVR).setOnClickListener(this);
            }
            if (getCustomView(Config.LIGHT) != null) {
                getCustomView(Config.LIGHT).setOnClickListener(this);
            }
            if (getCustomView(Config.CLOLSESCREEN) != null) {
                getCustomView(Config.CLOLSESCREEN).setOnClickListener(this);
            }
            if (getCustomView(Config.WIFI) != null) {
                getCustomView(Config.WIFI).setOnClickListener(this);
            }
            if (getCustomView(Config.SOUND) != null) {
                getCustomView(Config.SOUND).setOnClickListener(this);
            }
            if (getCustomView(Config.CLOLSESOUND) != null) {
                getCustomView(Config.CLOLSESOUND).setOnClickListener(this);
            }
            if (getCustomView(Config.EQ) != null) {
                getCustomView(Config.EQ).setOnClickListener(this);
            }
            if (getCustomView(Config.TIME) != null) {
                getCustomView(Config.TIME).setOnClickListener(this);
            }
            if (getCustomView(Config.ALLAPP) != null) {
                getCustomView(Config.ALLAPP).setOnClickListener(this);
            }
            if (getCustomView(Config.BROWSER) != null) {
                getCustomView(Config.BROWSER).setOnClickListener(this);
            }
            if (getCustomView(Config.CANBUS) != null) {
                getCustomView(Config.CANBUS).setOnClickListener(this);
            }
            if (getCustomView(Config.FILE) != null) {
                getCustomView(Config.FILE).setOnClickListener(this);
            }
            if (getCustomView(Config.NEWEYE) != null) {
                getCustomView(Config.NEWEYE).setOnClickListener(this);
            }
        }
    }

    public void initBarWeatherView(View barWeatherView) {
        if (barWeatherView == null) {
            return;
        }
        weatherImg1 = (ImageView) barWeatherView.findViewById(ResValue.getInstance().weather_imge1);
        weatherCity1 = (TextView) barWeatherView.findViewById(ResValue.getInstance().weather_city1);
        weatherWeather1 = (TextView) barWeatherView.findViewById(ResValue.getInstance().weather_weather1);
        weatherTemp1 = (TextView) barWeatherView.findViewById(ResValue.getInstance().weather_temp1);
    }

    private void setupViews() {
        final DragController dragController = mDragController;

        mLauncherView = findViewById(R.id.launcher);
        mDragLayer = (DragLayer) findViewById(R.id.drag_layer);
        mWorkspace = (Workspace) mDragLayer.findViewById(R.id.workspace);

        // The page under both bars, and the status bar hidden when the user wants it so (SystemBars).
        systemBars().attach(mLauncherView, mDragLayer);

        // Setup the drag layer
        mDragLayer.setup(this, dragController);

        // Setup the hotseat
        mHotseat = (Hotseat) findViewById(R.id.hotseat);
        if (mHotseat != null) {
            mHotseat.setup(this);
            mHotseat.setOnLongClickListener(this);
            mAllAppsButton = mHotseat.findViewById(ResValue.getInstance().syu_app_button);
        }

        mOverviewPanel = findViewById(R.id.overview_panel);
        userLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        bottomButtons = findViewById(R.id.bottom_buttons);
        bottomButtonsWidgets = findViewById(R.id.bottom_buttons_widgets);
        if (userLayout) {
            bottomButtons.setVisibility(android.view.View.GONE); 
            bottomButtonsWidgets.setVisibility(android.view.View.VISIBLE); 
        } else {
            bottomButtons.setVisibility(android.view.View.VISIBLE); 
            bottomButtonsWidgets.setVisibility(android.view.View.GONE);
        }

        initHashMap();

        if (mAllAppsButton != null) {
            mAllAppsButton.setOnClickListener(arg0 -> onClickAllAppsButton());
            mAllAppsButton.setOnTouchListener(getHapticFeedbackTouchListener());
        } 

        wallpaperButton = findViewById(ResValue.getInstance().wallpaper_button);
        if (wallpaperButton != null) {
            wallpaperButton.setOnClickListener(arg0 -> mWallpaperPicker.onClickWallpaperPicker(arg0));
            wallpaperButton.setOnTouchListener(getHapticFeedbackTouchListener());
        }

        widgetButton = findViewById(R.id.widget_button);
        if (widgetButton != null) {
            widgetButton.setOnClickListener(arg0 -> showAllApps(true, AppsCustomizePagedView.ContentType.Widgets, true));
            widgetButton.setOnTouchListener(getHapticFeedbackTouchListener());
        }
        
        settingsButton = findViewById(ResValue.getInstance().settings_button);
        if (settingsButton != null) {
            settingsButton.setOnClickListener(arg0 -> {
                onClickSettingsButton(arg0); //startSettings();
            });
            settingsButton.setOnTouchListener(getHapticFeedbackTouchListener());
        }

        wallpaperButtonWidgets = findViewById(ResValue.getInstance().wallpaper_button_widgets);
        if (wallpaperButtonWidgets != null) {
            wallpaperButtonWidgets.setOnClickListener(arg0 -> mWallpaperPicker.onClickWallpaperPicker(arg0));
            wallpaperButtonWidgets.setOnTouchListener(getHapticFeedbackTouchListener());
        }

        
        settingsButtonWidgets = findViewById(ResValue.getInstance().settings_button_widgets);
        if (settingsButtonWidgets != null) {
            settingsButtonWidgets.setOnClickListener(arg0 -> onClickSettingsButton(arg0));
            settingsButtonWidgets.setOnTouchListener(getHapticFeedbackTouchListener());
        }

        mOverviewPanel.setAlpha(0f);

        // Setup the workspace
        long setupAt = startupLayout == null ? 0 : SystemClock.uptimeMillis();
        mWorkspace.setHapticFeedbackEnabled(false);
        mWorkspace.setOnLongClickListener(this);
        mWorkspace.setup(dragController);
        dragController.addDragListener(mWorkspace);

        // Get the search/delete bar
        mSearchDropTargetBar = (SearchDropTargetBar) mDragLayer.findViewById(R.id.qqsb_bar);

        // Setup AppsCustomize
        long drawerAt = startupLayout == null ? 0 : SystemClock.uptimeMillis();
        mAppsCustomizeTabHost = (AppsCustomizeTabHost) findViewById(R.id.apps_customize_pane);
        mAppsCustomizeTabHost.setDrawerWallpaper(mDrawerWallpaper);
        mAppsCustomizeContent = (AppsCustomizePagedView) mAppsCustomizeTabHost.findViewById(R.id.apps_customize_pane_content);
        mAppsCustomizeContent.setup(this, dragController);
        long controllersAt = startupLayout == null ? 0 : SystemClock.uptimeMillis();

        // Setup the drag controller (drop targets have to be added in reverse order in priority)
        dragController.setDragScoller(mWorkspace);
        dragController.setScrollView(mDragLayer);
        dragController.setMoveTarget(mWorkspace);
        dragController.addDropTarget(mWorkspace);
        if (mSearchDropTargetBar != null) {
            mSearchDropTargetBar.setup(this, dragController);
        }
        if (startupLayout != null) Log.d("Launcher.Startup", "Home.setup workspaceMs="
                + (drawerAt - setupAt) + " drawerMs=" + (controllersAt - drawerAt)
                + " controllersMs=" + (SystemClock.uptimeMillis() - controllersAt));

        if (getResources().getBoolean(R.bool.debug_memory_enabled)) {
            Log.v(TAG, "adding WeightWatcher");
            mWeightWatcher = new WeightWatcher(this);
            mWeightWatcher.setAlpha(0.5f);
            ((FrameLayout) mLauncherView).addView(mWeightWatcher,
                    new FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            Gravity.BOTTOM)
            );

            boolean show = shouldShowWeightWatcher();
            mWeightWatcher.setVisibility(show ? View.VISIBLE : View.GONE);
        }
        
        firstLayout = (RelativeLayout) findViewById(ResValue.getInstance().first_layout);
        ImageView firstClickApp = (ImageView) findViewById(ResValue.getInstance().first_app);
        if (firstClickApp != null) {
            firstClickApp.setOnClickListener(arg0 -> {
                if (this.firstLayout != null) {
                    this.firstLayout.setVisibility(View.GONE);
                }
            });
        }
        if (firstLayout != null) {
            firstLayout.setOnClickListener(arg0 -> {
            });
        }
    }










    public Rect getViewBounds(View v) {
        int[] pos = new int[2];
        v.getLocationOnScreen(pos);
        return new Rect(pos[0], pos[1], pos[0] + v.getWidth(), pos[1] + v.getHeight());
    }

    public void onClickSettingsButton(View v) {
        endStatusPeek("settings");
        if (LOGD) Log.d(TAG, "onClickSettingsButton");
        helpers.setOpenedFromOverviewBoolean(true);
        if (mWorkspace.isInOverviewMode()) {
            mWorkspace.exitOverviewMode(true);
        }
        WindowUtil.removePip();
        Intent settingsIntent = new Intent(this, SettingsActivity.class);
        try {
            ComponentName componentName = settingsIntent.getComponent();
            PackageManager pm = getPackageManager();
            ApplicationInfo appInfo = pm.getApplicationInfo(componentName.getPackageName(), 0);
            String appTitle = appInfo.loadLabel(pm).toString();
            AppListBean bean = new AppListBean(appTitle, componentName.getPackageName(), componentName.getClassName());
            mAppBars.refreshLeftCycle(bean);
            cleanWidgetBar();
        } catch (PackageManager.NameNotFoundException e) {
            throw new RuntimeException(e);
        }
        settingsIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(settingsIntent);
    }

    public void initDateWidgetView(View dateWidgeView) {
        if (dateWidgeView != null) {
            putCustomView(Config.WS_Time, dateWidgeView.findViewById(ResValue.getInstance().ll_time));
            // HomeDateWidget owns its click and long-click listeners, including after reattachment.
        }
    }




    /**
     * Re-points the widget bar references at the views that are actually on screen and pushes
     * the current data into them. Used by Workspace.refreshWidgetBarAfterWake().
     *
     * initMusicBarView() resets the favorite button to "unknown", so the real state is read
     * back afterwards instead of leaving the heart empty until the next track change.
     */
    public void rebindBarWidgetsAfterWake(View musicBarView, View barWeatherView) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        if (musicBarView != null) {
            mMusicWidget.initMusicBarView(musicBarView);
        }
        if (barWeatherView != null) {
            initBarWeatherView(barWeatherView);
        }
        try {
            mMusicWidget.preSetMusicWidgets();
            mMusicWidget.updateFavoriteButtonState();
        } catch (Exception e) {
            Log.w(TAG, "rebindBarWidgetsAfterWake: music state refresh failed", e);
        }
        if (mHomeWeather.weatherManager == null) {
            mHomeWeather.updateWeather();        // creates the manager and shows what it already has
        } else {
            mHomeWeather.showWeatherInfo();      // pushes the cached weather into the rebound views
        }
    }

    public void clearBarWidgetReferences() {
        // Music bar: every view of it, the layouts of its buttons too (they held the removed window, LeakCanary)
        mMusicWidget.releaseBarViews();
        
        // Weather bar
        weatherCity1 = null;
        weatherImg1 = null;
        weatherWeather1 = null;
        weatherTemp1 = null;
    }

    public void initViews() {
        if (mWorkspace != null) {
            mTvNavi = mWorkspace.findViewById(ResValue.getInstance().tv_navi);
            mTvSettings = mWorkspace.findViewById(ResValue.getInstance().tv_settings);
            mTvCar = mWorkspace.findViewById(ResValue.getInstance().tv_car);
            mMiuDrive = mWorkspace.findViewById(ResValue.getInstance().tv_miudrive);
            mTvAux = mWorkspace.findViewById(ResValue.getInstance().tv_aux);
            mTvApps = mWorkspace.findViewById(ResValue.getInstance().tv_apps);
            mTvBt = mWorkspace.findViewById(ResValue.getInstance().tv_bt);
            mTvBtPhoneName = mWorkspace.findViewById(ResValue.getInstance().tv_btphone_name);
            mTvCanbus = mWorkspace.findViewById(ResValue.getInstance().tv_canbus);
            mTvMovie = mWorkspace.findViewById(ResValue.getInstance().tv_video);
            mTvFile = mWorkspace.findViewById(ResValue.getInstance().tv_file);
            mTvGallery = mWorkspace.findViewById(ResValue.getInstance().tv_gallery);
            mTvDVR = mWorkspace.findViewById(ResValue.getInstance().tv_dvr);
            mTvPerson = mWorkspace.findViewById(ResValue.getInstance().tv_person);
            mTvGuide = mWorkspace.findViewById(ResValue.getInstance().tv_guide);
            mTvCalculator = mWorkspace.findViewById(ResValue.getInstance().tv_calculator);
            mTvEq = mWorkspace.findViewById(ResValue.getInstance().tv_eq);
            mTurntableView = mWorkspace.findViewById(ResValue.getInstance().turntableview);
            mTvSpeed = mWorkspace.findViewById(ResValue.getInstance().tv_speed);
            putCustomView(Config.WS_Video, mWorkspace.findViewById(ResValue.getInstance().rl_video));
            putCustomView(Config.WS_Bt, mWorkspace.findViewById(ResValue.getInstance().rl_bt));
            putCustomView(Config.WS_Navi, mWorkspace.findViewById(ResValue.getInstance().rl_navi));
            putCustomView(Config.WS_Settings, mWorkspace.findViewById(ResValue.getInstance().rl_settings));
            putCustomView(Config.WS_Time, mWorkspace.findViewById(ResValue.getInstance().ll_time));
            putCustomView(Config.WS_Allapps, mWorkspace.findViewById(ResValue.getInstance().rl_allapps));
            putCustomView(Config.WS_Showbar, mWorkspace.findViewById(ResValue.getInstance().show_bar));
        }
        String initTitle = "";
        if ((mMusicWidget.tvMusicName != null || mMusicWidget.tvMusicNameTwo != null)
                && MusicService.music_path != null && !MusicService.music_path.isEmpty()
                && MusicService.music_path.lastIndexOf("/") >= 0) {
            if (fytData) { // from metadata
                initTitle = MusicService.music_name;
            } else if (StockSources.isSyuMediaUnit()) {
                // A stream has no file name; a name without a dot is the whole name
                mMusicWidget.musictitle = StockTitles.displayTitle(true, MusicService.music_path, MusicService.music_name);
                initTitle = mMusicWidget.musictitle;
            } else { // from file title
                File file = new File(MusicService.music_path);
                String filename = file.getName();
                mMusicWidget.musictitle = filename.substring(0, filename.lastIndexOf("."));
                initTitle = mMusicWidget.musictitle;
            }
        }
        // No artist yet: the placeholder
        mMusicWidget.setTrack(initTitle, "");
        if (mMusicWidget.tvCurTime != null) {
            mMusicWidget.tvCurTime.setText("00:00");
        }
        if (mMusicWidget.tvTotalTime != null) {
            mMusicWidget.tvTotalTime.setText("00:00");
        }
        if (mMusicWidget.musicSeekBar != null) {
            mMusicWidget.musicSeekBar.setOnSeekBarChangeListener(new OnSeekBarChangeListenerImp(this, null));
        }
        /*if (mPlayPauseButton != null) {
            if (MusicService.state.booleanValue()) {
                mPlayPauseButton.setBackground(SkinUtils.getDrawable(ResValue.getInstance().music_playpause_icon));
            } else {
                mPlayPauseButton.setBackground(SkinUtils.getDrawable(ResValue.getInstance().music_pause_icon));
            }
        }*/
        if (mMusicWidget.tvAlbum != null) {
            mMusicWidget.tvAlbum.setText(R.string.music_album);
        }
        if (mBtavView != null) {
            mBtavView.setOnClickListener(this);
        }
        if (mBtavName != null) {
            mBtavName.setText(R.string.car_bt_music);
        }
        if (mBtavAritst != null) {
            mBtavAritst.setText(R.string.music_unknown);
        }
        if (mRadioWidget.tvCurFreq != null) {
            mRadioWidget.tvCurFreq.setText("87.50");
        }
        if (mRadioWidget.tvUnit != null) {
            mRadioWidget.tvUnit.setText("MHz");
        }
        if (mRadioWidget.tvBand != null) {
            if (mRadioWidget.tvBand.getBackground() != null) {
                mRadioWidget.tvBand.setBackgroundResource(ResValue.getInstance().fm);
            } else {
                mRadioWidget.tvBand.setText("FM");
            }
        }
        if (getCustomView(Config.WS_Bt) != null) {
            getCustomView(Config.WS_Bt).setOnClickListener(this);
        }
        if (getCustomView(Config.WS_Navi) != null) {
            getCustomView(Config.WS_Navi).setOnClickListener(this);
        }
        if (getCustomView(Config.WS_Settings) != null) {
            getCustomView(Config.WS_Settings).setOnClickListener(this);
        }
        if (getCustomView(Config.WS_Allapps) != null) {
            getCustomView(Config.WS_Allapps).setOnClickListener(this);
        }
        if (getCustomView(Config.WS_Showbar) != null) {
            getCustomView(Config.WS_Showbar).setOnClickListener(this);
        }
        if (getCustomView(Config.WS_Time) != null
                && !(getCustomView(Config.WS_Time) instanceof com.fyt.widget.HomeDateWidget)) {
            getCustomView(Config.WS_Time).setOnClickListener(this);
        }
        updateView();
    }









































    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        if (mLockedBoot) {
            super.onConfigurationChanged(newConfig);
            return;
        }
        long started = StartupTiming.duringShortcuts(this);
        if (startupLayout != null) startupLayout.source = StartupTiming.Layout.CONFIG;
        super.onConfigurationChanged(newConfig);
        // Declared in the manifest (uiMode): the 7870's ROM flips the night mode with the car's
        // lights, and the Activity was destroyed and rebuilt 72 ms after "Lights on" each time.
        // Everything that changed, in one line (not only the night mode): which bit it is says what to
        // declare in the manifest, or that nothing can be (a theme overlay).
        int changedBits = ConfigChanges.diff(mLastConfiguration, newConfig);
        Log.i(TAG, "onConfigurationChanged: changed=" + (changedBits == -1 ? "unknown"
                : "0x" + Integer.toHexString(changedBits) + " (" + ConfigChanges.describe(changedBits) + ")"));
        mLastConfiguration = new Configuration(newConfig);
        int night = newConfig.uiMode & Configuration.UI_MODE_NIGHT_MASK;
        if (night != mUiNightMode) {
            Log.i(TAG, "uiMode night 0x" + Integer.toHexString(mUiNightMode) + " -> 0x"
                    + Integer.toHexString(night) + ", the launcher stays");
            mUiNightMode = night;
        }
        
        // Refresh decorations when orientation changes
        mAppBars.markAppDataDirty();
        mAppBars.requestPostResumeAppDataRefresh();
        mAppBars.refreshRecyclerViewDecorations();
        mHomeRecovery.check("configuration", !isAllAppsVisible());
        StartupTiming.reportDuringShortcuts("Home.configuration", started);
        if (startupLayout != null) startupLayout.source = StartupTiming.Layout.OTHER;
    }

















    private void initAnim() {
    }

    class OnSeekBarChangeListenerImp implements SeekBar.OnSeekBarChangeListener {
        private OnSeekBarChangeListenerImp() {
        }

        OnSeekBarChangeListenerImp(Launcher launcher, OnSeekBarChangeListenerImp onSeekBarChangeListenerImp) {
            this();
        }

        @Override
        public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            if (fromUser) {
                boolean handled = false;
                if ("mediaController".equals(Launcher.this.mMusicWidget.mediaSource)) {
                    handled = MediaTransportController.seekToProgress(
                            Launcher.this,
                            Launcher.this.mMusicWidget.getPreferredMediaControllerPackage(),
                            progress,
                            seekBar.getMax()
                    );
                }
                if (!handled && Launcher.this.mPlayer != null) {
                    Launcher.this.mPlayer.seekTo(progress);
                }
                if (Launcher.this.mMusicWidget.musicSeekBar != null) {
                    Launcher.this.mMusicWidget.musicSeekBar.setProgress(progress);
                }
            }
        }

        @Override
        public void onStartTrackingTouch(SeekBar seekBar) {
        }

        @Override
        public void onStopTrackingTouch(SeekBar seekBar) {
        }
    }

    
    public void needStartKuwo() {
        if (!AppUtil.isInTheTaskbar(getApplicationContext(), FytPackage.KWACTION)) {
            startActivitySafely(getCustomView(Config.WS_Kuwo), FytPackage.getIntent(this, FytPackage.KWACTION), "music");
        }
        switchSoundChannelThirdPlayer();
    }

    private void switchSoundChannelThirdPlayer() {
        CarStates car = CarStates.getCar(getApplicationContext());
        if (car != null && car.getTools().getInt(0, 0, 0, 0) != 10) {
            car.getTools().sendInt(0, 0, 10);
        }
    }







    









    public void bindOnclickListener() {
        if (kuwomusic_playpause != null) {
            kuwomusic_playpause.setOnClickListener(v -> {
                if (this.kwAPi != null) {
                    this.needStartKuwo();
                    if (this.mKwPlayState) {
                        this.kwAPi.setPlayState(Launcher.mLauncher, PlayState.STATE_PAUSE);
                    } else {
                        this.kwAPi.setPlayState(Launcher.mLauncher, PlayState.STATE_PLAY);
                    }
                }
            });
        }
        if (kuwomusic_prev != null) {
            kuwomusic_prev.setOnClickListener(v -> {
                if (this.kwAPi != null) {
                    this.needStartKuwo();
                    this.kwAPi.setPlayState(this.getApplicationContext(), PlayState.STATE_PRE);
                }
            });
        }
        if (kuwomusic_next != null) {
            kuwomusic_next.setOnClickListener(v -> {
                if (this.kwAPi != null) {
                    this.needStartKuwo();
                    this.kwAPi.setPlayState(this.getApplicationContext(), PlayState.STATE_NEXT);
                }
            });
        }
        if (mBtavPrevButton != null) {
            mBtavPrevButton.setOnClickListener(v -> {
                Intent intent = new Intent();
                intent.setAction("com.syu.bt.byav.widgetPrev");
                intent.setPackage("com.syu.bt");
                if (!ServiceIntentGate.startIfAvailable(this, intent, "btav prev")) {
                    // 7870: no com.syu.bt; com.syu.media plays BT audio, controlled through com.syu.ms
                    StockSources.controlBt(MediaTransportController.ACTION_PREVIOUS);
                }
            });
        }
        if (mBtavNextButton != null) {
            mBtavNextButton.setOnClickListener(v -> {
                Intent intent = new Intent();
                intent.setAction("com.syu.bt.byav.widgetNext");
                intent.setPackage("com.syu.bt");
                if (!ServiceIntentGate.startIfAvailable(this, intent, "btav next")) {
                    StockSources.controlBt(MediaTransportController.ACTION_NEXT);
                }
            });
        }
        if (mBtavPlayPauseButton != null) {
            mBtavPlayPauseButton.setOnClickListener(v -> {
                Intent intent = new Intent();
                intent.setAction("com.syu.bt.byav.widgetPlayPause");
                intent.setPackage("com.syu.bt");
                if (!ServiceIntentGate.startIfAvailable(this, intent, "btav playpause")) {
                    StockSources.controlBt(MediaTransportController.ACTION_PLAY_PAUSE);
                }
            });
        }
        if (mBtavIcon != null) {
            mBtavIcon.setOnClickListener(v -> openBtAvPage());
        }
        if (mRadioIcon != null) {
            mRadioIcon.setOnClickListener(v -> {
                if (!openMediaPageInPlaceOf("com.syu.radio", v, "bt")) {
                    this.startActivitySafely(v, FytPackage.getIntent(Launcher.mLauncher, "com.syu.radio"), "bt");
                }
            });
        }
        if (mMusicIcon != null) {
            mMusicIcon.setOnClickListener(v -> {
                if (!openMediaPageInPlaceOf("com.syu.music", v, "bt")) {
                    this.startActivitySafely(v, FytPackage.getIntent(Launcher.mLauncher, "com.syu.music"), "bt");
                }
            });
        }
        if (mNaviView != null) {
            mNaviView.setOnClickListener(v -> {
                Intent launchIntent = new Intent();
                launchIntent.setComponent(new ComponentName(FytPackage.GaodeACTION, "com.autonavi.auto.remote.fill.UsbFillActivity"));
                this.startActivitySafely(v, launchIntent, "bt");
            });
        }
        if (video_playpause != null) {
            video_playpause.setOnClickListener(v -> {
                if (this.mVideoPlayState != null) {
                    if (this.mVideoPlayState.equals("true")) {
                        CarStates.sendInt(this.getApplicationContext(), 0, 20, 2);
                    } else {
                        CarStates.sendInt(this.getApplicationContext(), 0, 20, 1);
                    }
                }
            });
        }
        if (video_prev != null) {
            video_prev.setOnClickListener(v -> CarStates.sendInt(this.getApplicationContext(), 0, 20, 10));
        }
        if (video_next != null) {
            video_next.setOnClickListener(v -> CarStates.sendInt(this.getApplicationContext(), 0, 20, 11));
        }
    }

    public void handleNaviState() {
        if (CarStates.mAccState != 0) {
            switch (MyAutoMapReceiver.mCurState) {
                case 2:
                case 12:
                    clearGaoDeData();
                    return;
                case 3:
                case 5:
                case 6:
                case 7:
                case 11:
                default:
                    return;
                case 4:
                    MyAutoMapReceiver.mCurSpeed = 0;
                    break;
                case 8:
                case 10:
                    if (mInitNaviInfoView != null) {
                        mInitNaviInfoView.setVisibility(android.view.View.GONE);
                    }
                    if (mNaviRunView != null) {
                        mNaviRunView.setVisibility(android.view.View.VISIBLE);
                        return;
                    }
                    return;
                case 9:
                    break;
            }
            MyAutoMapReceiver.mCurSpeed = 0;
        }
    }

    private void clearGaoDeData() {
        if (mCurCityView != null) {
            mCurCityView.setText("");
        }
        if (mInitNaviInfoView != null) {
            mInitNaviInfoView.setVisibility(android.view.View.VISIBLE);
        }
        if (mNaviRunView != null) {
            mNaviRunView.setVisibility(android.view.View.GONE);
        }
        if (mTurnIconView != null) {
            mTurnIconView.setImageResource(ResValue.getInstance().default_icon);
        }
        if (mCurDis_RemainView != null) {
            mCurDis_RemainView.setText(Utils.getNameToStr("car_distance"));
        }
        if (mCurRemainTimeView != null) {
            mCurRemainTimeView.setText("");
        }
        if (mCurDis_AllView != null) {
            mCurDis_AllView.setText("0");
        }
        if (mCurDis_SurplusView != null) {
            mCurDis_SurplusView.setText("0km");
        }
        if (mCamera_DisView != null) {
            mCamera_DisView.setText("");
        }
        if (mCamera_DisImageView != null) {
            mCamera_DisImageView.setVisibility(android.view.View.GONE);
        }
        if (mCurRemainTimeView != null) {
            mCurRemainTimeView.setText("");
        }
        if (mNextRoadNameView != null) {
            mNextRoadNameView.setText(Utils.getNameToStr("car_realnavi"));
        }
        if (mNaviMycar != null) {
            mNaviMycar.setVisibility(android.view.View.VISIBLE);
        }
        if (mCurSpeedView != null) {
            mCurSpeedView.setText("0km/h");
        }
    }

    private void needStartAmap() {
        if (!AppUtil.isInTheTaskbar(getApplicationContext(), FytPackage.GaodeACTION)) {
            startActivitySafely(getCustomView(Config.WS_Gaode), FytPackage.getIntent(this, FytPackage.GaodeACTION), "amap");
        }
    }

    public void updateLoadAnima() {
        if (mDynamicTrailView != null) {
            if (MyAutoMapReceiver.mCurSpeed >= 10) {
                mDynamicTrailView.setBackgroundResource(ResValue.getInstance().map_bg1 + count);
                count++;
                if (count == getResources().getInteger(R.integer.apps_widget_pic_sum)) {
                    count = 0;
                    return;
                }
                return;
            }
            mDynamicTrailView.setBackgroundResource(ResValue.getInstance().map_bg1);
        }
    }

    public void handleView() {
        String str;
        if (CarStates.mAccState != 0) {
            if (mInitNaviInfoView != null && mNaviRunView != null) {
                mInitNaviInfoView.setVisibility(android.view.View.GONE);
                mNaviRunView.setVisibility(android.view.View.VISIBLE);
            }
            if (MyAutoMapReceiver.mTurnIcon <= 0) {
                clearGaoDeData();
                return;
            }
            if (mTurnIconView != null) {
                switch (MyAutoMapReceiver.mTurnIcon) {
                    case 2:
                        mTurnIconView.setImageResource(ResValue.getInstance().turn_left);
                        break;
                    case 3:
                        mTurnIconView.setImageResource(ResValue.getInstance().turn_right);
                        break;
                    case 4:
                        mTurnIconView.setImageResource(ResValue.getInstance().turn_left_up);
                        break;
                    case 5:
                        mTurnIconView.setImageResource(ResValue.getInstance().turn_right_up);
                        break;
                    case 6:
                        mTurnIconView.setImageResource(ResValue.getInstance().turn_leftdown);
                        break;
                    case 7:
                        mTurnIconView.setImageResource(ResValue.getInstance().turn_rightdown);
                        break;
                    case 8:
                        mTurnIconView.setImageResource(ResValue.getInstance().turn_leftback);
                        break;
                    case 9:
                        mTurnIconView.setImageResource(ResValue.getInstance().straight);
                        break;
                    case 10:
                        mTurnIconView.setImageResource(ResValue.getInstance().turn_mid_dest);
                        break;
                    case 11:
                        mTurnIconView.setImageResource(ResValue.getInstance().trun_island_right);
                        break;
                    case 12:
                        mTurnIconView.setImageResource(ResValue.getInstance().trun_island_right_line);
                        break;
                    case 13:
                        mTurnIconView.setImageResource(ResValue.getInstance().turn_park);
                        break;
                    case 14:
                        mTurnIconView.setImageResource(ResValue.getInstance().turn_charge);
                        break;
                    case 15:
                        mTurnIconView.setImageResource(ResValue.getInstance().turn_dest);
                        break;
                    case 16:
                        mTurnIconView.setImageResource(ResValue.getInstance().tunnel);
                        break;
                    case 17:
                        mTurnIconView.setImageResource(ResValue.getInstance().trun_island_left);
                        break;
                    case 18:
                        mTurnIconView.setImageResource(ResValue.getInstance().trun_island_left_line);
                        break;
                    case 19:
                        mTurnIconView.setImageResource(ResValue.getInstance().turn_rightback);
                        break;
                    case 20:
                        mTurnIconView.setImageResource(ResValue.getInstance().truen_slow_down);
                        break;
                }
            }
            if (mMapbgUnitView != null) {
                if (MyAutoMapReceiver.mCurDis_Remain > 1500) {
                    mMapbgUnitView.setImageResource(ResValue.getInstance().map_distance_bgunit2);
                } else {
                    mMapbgUnitView.setImageResource(ResValue.getInstance().map_distance_bgunit);
                }
            }
            if (mCurDis_RemainView != null) {
                if (MyAutoMapReceiver.mCurDis_Remain > 1500) {
                    float dis = MyAutoMapReceiver.mCurDis_Remain / 1000.0f;
                    str = String.format("%1$.1f", Float.valueOf(dis));
                    if (mMapbgUnitView == null) {
                        str = String.valueOf(str) + "KM";
                    }
                } else {
                    str = new StringBuilder(String.valueOf(MyAutoMapReceiver.mCurDis_Remain)).toString();
                    if (mMapbgUnitView == null) {
                        str = String.valueOf(str) + "M";
                    }
                }
                LogPreview.show("str:" + str);
                mCurDis_RemainView.setText(str);
            }
            if (mCurSpeedView != null) {
                mCurSpeedView.setText(String.valueOf(MyAutoMapReceiver.mCurSpeed) + "km/h");
            }
            if (mCurDis_AllView != null) {
                float dis2 = MyAutoMapReceiver.mCurDis_All / 1000.0f;
                String str2 = String.format("%1$.1f", Float.valueOf(dis2));
                mCurDis_AllView.setText(String.valueOf(str2) + "km");
            }
            if (mCurDis_SurplusView != null) {
                float dis3 = MyAutoMapReceiver.mREMAINDis / 1000.0f;
                String str3 = String.format("%1$.1f", Float.valueOf(dis3));
                mCurDis_SurplusView.setText(String.valueOf(str3) + "km");
            }
            if (mCamera_DisView != null) {
                if (MyAutoMapReceiver.mCameraDis == -1) {
                    mCamera_DisView.setText("");
                } else {
                    mCamera_DisView.setText(String.valueOf(MyAutoMapReceiver.mCameraDis) + "m");
                }
            }
            if (mCamera_DisImageView != null) {
                if (MyAutoMapReceiver.mCameraDis == -1) {
                    mCamera_DisImageView.setVisibility(android.view.View.GONE);
                } else {
                    mCamera_DisImageView.setVisibility(android.view.View.VISIBLE);
                }
            }
            if (mCurRemainTimeView != null) {
                int mREMAINTime = MyAutoMapReceiver.mREMAINTime;
                String time = formatDuration(mREMAINTime);
                mCurRemainTimeView.setText(String.valueOf(time) + getApplicationContext().getResources().getString(ResValue.getInstance().getId("tv_road", "string")));
            }
            if (mCurRoadNameView != null) {
                mCurRoadNameView.setText(MyAutoMapReceiver.mCurRoadName);
                mCurRoadNameView.setVisibility(android.view.View.VISIBLE);
            }
            if (mNextRoadNameView != null) {
                mNextRoadNameView.setText("进入  " + MyAutoMapReceiver.mNextRoadName);
                mNextRoadNameView.setVisibility(android.view.View.VISIBLE);
            }
            if (mNaviMycar != null) {
                mNaviMycar.setVisibility(android.view.View.GONE);
            }
        }
    }

    public static String formatDuration(int duration) {
        if (duration <= 0) {
            return "00:00:00";
        }
        int min = (duration / 60) % 60;
        int hour = (duration / 60) / 60;
        int second = duration % 60;
        return String.format("%02d:%02d:%02d", Integer.valueOf(hour), Integer.valueOf(min), Integer.valueOf(second));
    }

    public String timeParse(long duration) {
        String time = "";
        long minute = duration / 60000;
        long seconds = duration % 60000;
        long second = Math.round(((float) seconds) / 1000.0f);
        if (minute < 10) {
            time = String.valueOf("") + "0";
        }
        String time2 = String.valueOf(time) + minute + ":";
        if (second < 10) {
            time2 = String.valueOf(time2) + "0";
        }
        return String.valueOf(time2) + second;
    }

    public static Bitmap makeRoundCorner(Bitmap bitmap) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int left = 0;
        int top = 0;
        int right = width;
        int bottom = height;
        float roundPx = height / 2;
        if (width > height) {
            left = (width - height) / 2;
            top = 0;
            right = left + height;
            bottom = height;
        } else if (height > width) {
            left = 0;
            top = (height - width) / 2;
            right = width;
            bottom = top + width;
            roundPx = width / 2;
        }
        Bitmap output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        canvas.setDrawFilter(new PaintFlagsDrawFilter(0, 3));
        Rect rect = new Rect(left, top, right, bottom);
        RectF rectF = new RectF(rect);
        Paint paint = new Paint();
        paint.setAntiAlias(true);
        paint.setDither(true);
        paint.setAntiAlias(true);
        paint.setFilterBitmap(true);
        paint.setFlags(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.parseColor("#ffffffff"));
        canvas.drawARGB(0, 0, 0, 0);
        canvas.drawRoundRect(rectF, roundPx, roundPx, paint);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(bitmap, rect, rect, paint);
        return output;
    }

    public static Bitmap GetRoundedCornerBitmap(Bitmap bitmap) {
        try {
            Bitmap output = Bitmap.createBitmap(bitmap.getWidth(), bitmap.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(output);
            Paint paint = new Paint();
            Rect rect = new Rect(0, 0, bitmap.getWidth(), bitmap.getHeight());
            RectF rectF = new RectF(new Rect(0, 0, bitmap.getWidth(), bitmap.getHeight()));
            paint.setAntiAlias(true);
            canvas.drawARGB(0, 0, 0, 0);
            canvas.setDrawFilter(new PaintFlagsDrawFilter(0, 3));
            paint.setColor(ViewCompat.MEASURED_STATE_MASK);
            canvas.drawRoundRect(rectF, 35.0f, 35.0f, paint);
            paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
            Rect src = new Rect(0, 0, bitmap.getWidth(), bitmap.getHeight());
            canvas.drawBitmap(bitmap, src, rect, paint);
            return output;
        } catch (Exception e) {
            return bitmap;
        }
    }


    

    public String timeChangeParse(long duration) {
        long hour = duration / 3600;
        long min = (duration / 60) % 60;
        long sec = duration % 60;
        String time = String.format("%02d:%02d:%02d", Long.valueOf(hour), Long.valueOf(min), Long.valueOf(sec));
        return time;
    }

    protected void startLiveWallpaper() {
        Intent pickWallpaper = new Intent("android.intent.action.SET_WALLPAPER");
        pickWallpaper.setComponent(mWallpaperPicker.getWallpaperPickerComponent());
        pickWallpaper.putExtra("live_wallpaper", 1);
        startActivityForResult(pickWallpaper, 10);
        mWallpaperPicker.showWallpaperPickerIndicator();
    }

    View createShortcut(ShortcutInfo info) {
        return createShortcut(R.layout.application, (ViewGroup) mWorkspace.getChildAt(mWorkspace.getCurrentPage()), info);
    }

    View createShortcut(int layoutResId, ViewGroup parent, ShortcutInfo info) {
        BubbleTextView favorite = (BubbleTextView) mInflater.inflate(layoutResId, parent, false);
        StartupTiming.Layout profile = BuildConfig.DEBUG && startupLayout != null
                && startupLayout.source == StartupTiming.Layout.SHORTCUT ? startupLayout : null;
        if (profile != null) profile.viewInflated();
        favorite.applyFromShortcutInfo(info, mIconCache, profile);
        favorite.setOnClickListener(this);
        return favorite;
    }

    void completeAddApplication(Intent data, long container, long screenId, int cellX, int cellY) {
        final int[] cellXY = mTmpAddItemCellCoordinates;
        final CellLayout layout = getCellLayout(container, screenId);

        // First we check if we already know the exact location where we want to add this item.
        if (cellX >= 0 && cellY >= 0) {
            cellXY[0] = cellX;
            cellXY[1] = cellY;
        } else if (!layout.findCellForSpan(cellXY, 1, 1)) {
            showOutOfSpaceMessage(isHotseatLayout(layout));
            return;
        }

        final ShortcutInfo info = mModel.getShortcutInfo(getPackageManager(), data, this);

        if (info != null) {
            info.setActivity(this, data.getComponent(), Intent.FLAG_ACTIVITY_NEW_TASK |
                    Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            info.container = ItemInfo.NO_ID;
            mWorkspace.addApplicationShortcut(info, layout, container, screenId, cellXY[0], cellXY[1],
                    isWorkspaceLocked(), cellX, cellY);
        } else {
            Log.e(TAG, "Couldn't find ActivityInfo for selected application: " + data);
        }
    }

    private void completeAddShortcut(Intent data, long container, long screenId, int cellX,
            int cellY, int halfCell) {
        int[] cellXY = mTmpAddItemCellCoordinates;
        int[] touchXY = mPendingAddInfo.dropPos;
        CellLayout layout = getCellLayout(container, screenId);

        boolean foundCellSpan = false;

        ShortcutInfo info = mModel.infoFromShortcutIntent(this, data, null);
        if (info == null) {
            return;
        }
        final View view = createShortcut(info);

        // First we check if we already know the exact location where we want to add this item.
        if (cellX >= 0 && cellY >= 0 && (halfCell == 0
                || layout.slotVacant(HalfGrid.bounds(cellX, cellY, 1, 1, halfCell), null))) {
            info.halfCell = halfCell;
            cellXY[0] = cellX;
            cellXY[1] = cellY;
            foundCellSpan = true;

            // If appropriate, either create a folder or add to an existing folder
            if (mWorkspace.createUserFolderIfNecessary(view, container, layout, cellXY, 0,
                    true, null,null)) {
                return;
            }
            DropTarget.DragObject dragObject = new DropTarget.DragObject();
            dragObject.dragInfo = info;
            if (mWorkspace.addToExistingFolderIfNecessary(view, layout, cellXY, 0, dragObject,
                    true)) {
                return;
            }
        } else if (touchXY != null) {
            // when dragging and dropping, just find the closest free spot
            int[] result = layout.findNearestVacantArea(touchXY[0], touchXY[1], 1, 1, cellXY);
            foundCellSpan = result != null && result[0] >= 0 && result[1] >= 0;
        } else {
            foundCellSpan = layout.findCellForSpan(cellXY, 1, 1);
        }

        if (!foundCellSpan) {
            showOutOfSpaceMessage(isHotseatLayout(layout));
            return;
        }

        LauncherModel.addItemToDatabase(this, info, container, screenId, cellXY[0], cellXY[1], false);

        if (!mRestoring) {
            mWorkspace.addInScreen(view, container, screenId, cellXY[0], cellXY[1], 1, 1,
                    isWorkspaceLocked());
        }
    }

    static int[] getSpanForWidget(Context context, ComponentName component, int minWidth,
            int minHeight) {
        Rect padding = AppWidgetHostView.getDefaultPaddingForWidget(LauncherApplication.sApp, component, null);
        // We want to account for the extra amount of padding that we are adding to the widget
        // to ensure that it gets the full amount of space that it has requested
        int requiredWidth = minWidth + padding.left + padding.right;
        int requiredHeight = minHeight + padding.top + padding.bottom;
        return CellLayout.rectToCell(requiredWidth, requiredHeight, null);
    }

    static int[] getSpanForWidget(Context context, AppWidgetProviderInfo info) {
        fillWidgetSize(info);
        return getSpanForWidget(context, info.provider, info.minWidth, info.minHeight);
    }

    static int[] getMinSpanForWidget(Context context, AppWidgetProviderInfo info) {
        fillWidgetSize(info);
        return getSpanForWidget(context, info.provider, info.minResizeWidth, info.minResizeHeight);
    }

    /** The cells a widget that gives no size of its own gets: it can be resized from there. */
    private static final int DEFAULT_WIDGET_SPAN = 2;

    /**
     * Gives info a size where it has none (minWidth or minHeight 0: many Samsung and some Google
     * widgets, made for launchers that size them in cells), so it can be listed and added: the
     * cells it asks for (Android 12+), else two cells, or its smallest resized size if that is
     * larger. (The smallest size alone made Samsung's alarm clock 2x1, where it shows its
     * smallest layout, the word "Alarm".) The pixels are a hair under the cells, so rectToCell()
     * comes to exactly those cells. Widgets with a size of their own are left alone; calling it
     * again changes nothing.
     */
    static void fillWidgetSize(AppWidgetProviderInfo info) {
        if (info == null || (info.minWidth > 0 && info.minHeight > 0)) return;
        int cell = CellLayout.widgetCellSize();
        if (cell <= 0) return;
        Rect padding = AppWidgetHostView.getDefaultPaddingForWidget(LauncherApplication.sApp,
                info.provider, null);
        int targetX = 0;
        int targetY = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            targetX = info.targetCellWidth;
            targetY = info.targetCellHeight;
        }
        if (info.minWidth <= 0) {
            info.minWidth = widgetSide(targetX, info.minResizeWidth, cell,
                    padding.left + padding.right);
        }
        if (info.minHeight <= 0) {
            info.minHeight = widgetSide(targetY, info.minResizeHeight, cell,
                    padding.top + padding.bottom);
        }
        if (info.minResizeWidth <= 0 || info.minResizeWidth > info.minWidth) {
            info.minResizeWidth = info.minWidth;
        }
        if (info.minResizeHeight <= 0 || info.minResizeHeight > info.minHeight) {
            info.minResizeHeight = info.minHeight;
        }
        // Once per widget: the sizes are asked for again and again, on fresh copies of info.
        if (sSizedWidgets.add(info.provider)) {
            Log.d(TAG, "Widget " + info.provider + " gives no size, sized "
                    + info.minWidth + "x" + info.minHeight + " px");
        }
    }

    private static final java.util.Set<ComponentName> sSizedWidgets =
            java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    private static int widgetSide(int targetCells, int minResize, int cell, int padding) {
        int cells = targetCells > 0 ? targetCells : DEFAULT_WIDGET_SPAN;
        int side = Math.max(1, cells * cell - padding - 1);
        return targetCells > 0 ? side : Math.max(side, minResize);
    }

    static int[] getSpanForWidget(Context context, PendingAddWidgetInfo info) {
        return getSpanForWidget(context, info.componentName, info.minWidth, info.minHeight);
    }

    static int[] getMinSpanForWidget(Context context, PendingAddWidgetInfo info) {
        return getSpanForWidget(context, info.componentName, info.minResizeWidth,
                info.minResizeHeight);
    }

    private void deleteAppWidgetIdAsync(final int appWidgetId) {
        if (appWidgetId == -1) {
            return;
        }
        // Deleting an app widget ID is a void call but writes to disk before returning
        // to the caller...
        new Thread("deleteAppWidgetId") {
            public void run() {
                if (mAppWidgetHost != null) {
                    mAppWidgetHost.deleteAppWidgetId(appWidgetId);
                }
                WidgetFit.forget(Launcher.this, appWidgetId);
                WidgetFrames.remove(Launcher.this, appWidgetId);
            }
        }.start();
    }

    private void completeAddAppWidget(final int appWidgetId, long container, long screenId, AppWidgetHostView hostView, AppWidgetProviderInfo appWidgetInfo) {
        Log.i("WIDGET", "completeAddAppWidget");
        // Added or not, the screen is no longer awaited: the strip at the end may take it if empty
        mWorkspace.releaseScreenForAdd();
        if (appWidgetInfo == null) {
            // Expected after a configure activity: completeTwoStageWidgetDrop() passes no info.
            Log.d("WIDGET", "No AppWidgetProviderInfo passed for ID " + appWidgetId + ", looking it up");
            appWidgetInfo = mAppWidgetManager.getAppWidgetInfo(appWidgetId);
            if (appWidgetInfo == null) {
                // The provider went away meanwhile (uninstalled or updated during the configure
                // activity); the span lookups below would throw on it.
                Log.w("WIDGET", "Widget provider for ID " + appWidgetId + " is gone, dropping the widget");
                deleteAppWidgetIdAsync(appWidgetId);
                return;
            }
        }

        // Calculate the grid spans needed to fit this widget
        CellLayout layout = getCellLayout(container, screenId);

        int[] minSpanXY = getMinSpanForWidget(this, appWidgetInfo);
        int[] spanXY = getSpanForWidget(this, appWidgetInfo);

        // Try finding open space on Launcher screen
        // We have saved the position to which the widget was dragged-- this really only matters
        // if we are placing widgets on a "spring-loaded" screen
        int[] cellXY = mTmpAddItemCellCoordinates;
        int[] touchXY = mPendingAddInfo.dropPos;
        int[] finalSpan = new int[2];
        boolean foundCellSpan = false;
        boolean keepSlot = PageFit.inGrid(mPendingAddInfo.cellX, mPendingAddInfo.cellY, mPendingAddInfo.spanX,
                mPendingAddInfo.spanY, layout.getCountX(), layout.getCountY())
                && (mPendingAddInfo.halfCell == 0 || layout.slotVacant(HalfGrid.bounds(mPendingAddInfo.cellX,
                mPendingAddInfo.cellY, mPendingAddInfo.spanX, mPendingAddInfo.spanY, mPendingAddInfo.halfCell), null));
        if (mPendingAddInfo.cellX >= 0 && mPendingAddInfo.cellY >= 0
                && !keepSlot) {
            // Kept since the drop (or a rotation): in this grid the widget would reach past the page (PageFit)
            Log.w(TAG, "completeAddAppWidget: " + mPendingAddInfo.spanX + "x" + mPendingAddInfo.spanY + " at "
                    + mPendingAddInfo.cellX + "," + mPendingAddInfo.cellY + " does not lie in the grid "
                    + layout.getCountX() + "x" + layout.getCountY() + ", a place is searched for");
        }
        if (keepSlot) {
            cellXY[0] = mPendingAddInfo.cellX;
            cellXY[1] = mPendingAddInfo.cellY;
            spanXY[0] = mPendingAddInfo.spanX;
            spanXY[1] = mPendingAddInfo.spanY;
            foundCellSpan = true;
        } else if (touchXY != null) {
            // when dragging and dropping, just find the closest free spot
            int[] result = layout.findNearestVacantArea(
                    touchXY[0], touchXY[1], minSpanXY[0], minSpanXY[1], spanXY[0],
                    spanXY[1], cellXY, finalSpan);
            spanXY[0] = finalSpan[0];
            spanXY[1] = finalSpan[1];
            // No place comes back as -1,-1, not as null (CellLayout.findNearestArea)
            foundCellSpan = result != null && DropSpan.usable(result[0], result[1], finalSpan[0], finalSpan[1]);
        } else if (layout.findCellForSpan(cellXY, spanXY[0], spanXY[1])) {
            foundCellSpan = true;
        } else {
            // The place was found for the smallest size: that is the size the widget gets. It was saved with the
            // full one, which could reach past the grid from that place (PageFit)
            foundCellSpan = layout.findCellForSpan(cellXY, minSpanXY[0], minSpanXY[1]);
            spanXY[0] = minSpanXY[0];
            spanXY[1] = minSpanXY[1];
        }
        if (!foundCellSpan) {
            deleteAppWidgetIdAsync(appWidgetId);
            showOutOfSpaceMessage(isHotseatLayout(layout));
            return;
        }

        // Build Launcher-specific widget info and save to database
        LauncherAppWidgetInfo launcherInfo = new LauncherAppWidgetInfo(appWidgetId,
                appWidgetInfo.provider);
        launcherInfo.halfCell = keepSlot ? mPendingAddInfo.halfCell : 0;
        launcherInfo.spanX = spanXY[0];
        launcherInfo.spanY = spanXY[1];
        launcherInfo.minSpanX = mPendingAddInfo.minSpanX;
        launcherInfo.minSpanY = mPendingAddInfo.minSpanY;
        Log.d("WIDGET_SPAN", "Min Span: " + minSpanXY[0] + "x" + minSpanXY[1]);
        Log.d("WIDGET_SPAN", "Target Span: " + spanXY[0] + "x" + spanXY[1]);

        try {
            LauncherModel.addItemToDatabase(this, launcherInfo,
                container, screenId, cellXY[0], cellXY[1], false);
        } catch (Exception e) {
            Log.e("WIDGET_DB", "Failed to add widget to database", e);
        }

        if (!mRestoring) {
            if (hostView == null) {
                // Perform actual inflation because we're live
                launcherInfo.hostView = mAppWidgetHost.createView(LauncherApplication.sApp, appWidgetId, appWidgetInfo);
                launcherInfo.hostView.setAppWidget(appWidgetId, appWidgetInfo);
            } else {
                // The AppWidgetHostView has already been inflated and instantiated
                launcherInfo.hostView = hostView;
            }

            launcherInfo.hostView.setTag(launcherInfo);
            launcherInfo.hostView.setVisibility(View.VISIBLE);
            launcherInfo.notifyWidgetSizeChanged(this);

            mWorkspace.addInScreen(launcherInfo.hostView, container, screenId, cellXY[0], cellXY[1],
                    launcherInfo.spanX, launcherInfo.spanY, isWorkspaceLocked());
            // "Freeform widgets": free from the start, with the frame of its cells
            if (container == LauncherSettings.Favorites.CONTAINER_DESKTOP
                    && launcherInfo.hostView instanceof LauncherAppWidgetHostView) {
                FreeformWidgets.frameNew(layout, (LauncherAppWidgetHostView) launcherInfo.hostView, cellXY[0],
                        cellXY[1], launcherInfo.spanX, launcherInfo.spanY);
            }

            addWidgetToAutoAdvanceIfNeeded(launcherInfo.hostView, appWidgetInfo);
        }
        resetAddInfo();
        WindowUtil.removePip();
        mWorkspace.triggerStripEmptyScreens("Launcher, completeAddAppWidget()", true);
        if (container == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
            showScreenOfAddedWidget(screenId);
        }
    }

    /**
     * Once the tray has closed (see exitSpringLoadedDragModeDelayed()), the screen the widget went
     * to, should anything have moved the workspace meanwhile: a strip of the still empty new
     * screen at the end used to leave it on the one before (see Workspace.mScreenAwaitingAdd).
     */
    private void showScreenOfAddedWidget(final long screenId) {
        mHandler.postDelayed(() -> {
            if (mWorkspace == null) return;
            int index = mWorkspace.getPageIndexForScreenId(screenId);
            if (index >= 0 && index != mWorkspace.getNextPage()) {
                Log.i("WIDGET", "showing the added widget's screen " + screenId + " (page " + index + ")");
                mWorkspace.snapToPage(index);
            }
        }, EXIT_SPRINGLOADED_MODE_LONG_TIMEOUT + 300);
    }

    @Override
    public void onAttachedToWindow() {
        if (mLockedBoot) {
            super.onAttachedToWindow();
            return;
        }
        super.onAttachedToWindow();
        FirstFrameAnimatorHelper.initializeDrawListener(getWindow().getDecorView());
        mAttached = true;
        mVisible = true;
    }

    @Override
    public void onDetachedFromWindow() {
        if (mLockedBoot) {
            super.onDetachedFromWindow();
            return;
        }
        super.onDetachedFromWindow();
        mVisible = false;
        mAttached = false;
        updateRunning();
        // The launcher's window goes: the views of every bar are let go (BarViews)
        releaseWidgetBar(true);
    }

    /**
     * An app is opened or the launcher pauses: the bar's widgets let go of their views, unless the bar's window
     * stays (BarViews): then they stay bound, as nothing binds them again on the return.
     */
    public void cleanWidgetBar() {
        releaseWidgetBar(false);
    }

    /** @param windowGone the launcher's window goes (BarViews) */
    private void releaseWidgetBar(boolean windowGone) {
        boolean autoHideHorizontalBar = mPrefs.getBoolean(Keys.AUTO_HIDE_HORIZONTAL_BAR, false);
        boolean everyPage = mPrefs.getBoolean(Keys.HORIZONTAL_BAR_EVERY_PAGE, false);
        if (BarViews.release(autoHideHorizontalBar, everyPage, widgetBar, windowGone)) {
            if (mWorkspace != null) {
                if (autoHideHorizontalBar) {
                    // Not for the persistent bar: this would also disable the page's own recycler.
                    mWorkspace.hideOverlayHorizontalBar();
                }
                mWorkspace.cancelPendingAutoHide();
                mWorkspace.clearWidgetReferences();
            }
            mMusicWidget.ivALbumBgTwo = null;
            mMusicWidget.releaseBarTexts();
            weatherImg1 = null;
            weatherCity1 = null;
            // Was "weatherTemp = null": that cleared the hotseat weather widget's temperature on
            // every onPause() and left the bar field pointing at the removed overlay view.
            weatherTemp1 = null;
            weatherWeather1 = null;
            cleanupViewRecursively(mMusicWidget.prevLayoutTwo);
            cleanupViewRecursively(mMusicWidget.playPauseLayoutTwo);
            cleanupViewRecursively(mMusicWidget.nextLayoutTwo);
            cleanupViewRecursively(mMusicWidget.favoriteLayoutTwo);
            cleanupViewRecursively(mMusicWidget.mMusicNextButtonTwo);
            cleanupViewRecursively(mMusicWidget.mMusicPrevButtonTwo);
            cleanupViewRecursively(mMusicWidget.mPlayPauseButtonTwo);
            cleanupViewRecursively(mMusicWidget.mMusicFavoriteButtonTwo);
            mMusicWidget.prevLayoutTwo = null;
            mMusicWidget.playPauseLayoutTwo = null;
            mMusicWidget.nextLayoutTwo = null;
            mMusicWidget.favoriteLayoutTwo = null;
            mMusicWidget.mMusicNextButtonTwo = null;
            mMusicWidget.mMusicPrevButtonTwo = null;
            mMusicWidget.mPlayPauseButtonTwo = null;
            mMusicWidget.mMusicFavoriteButtonTwo = null;
            removeCustomView("WS_Music_Two");
        }
    }    

    private void cleanupViewRecursively(View view) {
        if (view == null) return;
        
        // Clear listeners from the parent
        view.setOnClickListener(null);
        view.setOnTouchListener(null);
        view.setOnLongClickListener(null);
    }

    public void onWindowVisibilityChanged(int visibility) {
        mVisible = visibility == 0;
        updateRunning();
        if (mVisible) {
            if (mAppsCustomizeTabHost != null) {
                mAppsCustomizeTabHost.onWindowVisible();
            }
            if (!mWorkspaceLoading && mWorkspace != null) {
                // The Workspace of this activity instance is held instead of going through
                // Launcher.getLauncher(): once the activity is recreated, the static mLauncher
                // already points to the new instance, and the old listener was never removed.
                final Workspace workspace = mWorkspace;
                final Runnable buildLayers = mBuildLayersRunnable;
                removePendingOnDrawListener();
                pendingDraw = NextViewPass.draw(workspace, () -> {
                    pendingDraw = null;
                    workspace.postDelayed(buildLayers, 500L);
                });
            }
            clearTypedText();
        }
    }

    /**
     * Removes a pending OnDrawListener, if any, from the Workspace's ViewTreeObserver.
     * Called before a new one is registered and from onDestroy().
     */
    private void removePendingOnDrawListener() {
        if (pendingDraw != null) pendingDraw.cancel();
        pendingDraw = null;
    }

    public void sendAdvanceMessage(long delay) {
        mHandler.removeMessages(1);
        Message msg = mHandler.obtainMessage(1);
        mHandler.sendMessageDelayed(msg, delay);
        // uptimeMillis(), the clock the handler counts the delay in; the wall clock steps after
        // boot and wake on this unit, and a step back stopped widget auto-advance for its size.
        mAutoAdvanceSentTime = SystemClock.uptimeMillis();
    }

    
    public void updateRunning() {
        boolean autoAdvanceRunning = mVisible && mUserPresent && !mWidgetsToAdvance.isEmpty();
        if (autoAdvanceRunning != mAutoAdvanceRunning) {
            mAutoAdvanceRunning = autoAdvanceRunning;
            if (autoAdvanceRunning) {
                long delay = mAutoAdvanceTimeLeft != -1 ? mAutoAdvanceTimeLeft : 20000L;
                sendAdvanceMessage(delay);
            } else {
                if (!mWidgetsToAdvance.isEmpty()) {
                    mAutoAdvanceTimeLeft = Math.max(0L, 20000 - (SystemClock.uptimeMillis() - mAutoAdvanceSentTime));
                }
                mHandler.removeMessages(1);
                mHandler.removeMessages(0);
            }
        }
    }

    void addWidgetToAutoAdvanceIfNeeded(View hostView, AppWidgetProviderInfo appWidgetInfo) {
        if (appWidgetInfo == null || appWidgetInfo.autoAdvanceViewId == -1) return;
        View v = hostView.findViewById(appWidgetInfo.autoAdvanceViewId);
        if (v instanceof Advanceable) {
            mWidgetsToAdvance.put(hostView, appWidgetInfo);
            ((Advanceable) v).fyiWillBeAdvancedByHostKThx();
            updateRunning();
        }
    }

    void removeWidgetToAutoAdvance(View hostView) {
        if (mWidgetsToAdvance.containsKey(hostView)) {
            mWidgetsToAdvance.remove(hostView);
            updateRunning();
        }
    }

    public void removeAppWidget(LauncherAppWidgetInfo launcherInfo) {
        removeWidgetToAutoAdvance(launcherInfo.hostView);
        mBoundWidgetViews.remove(launcherInfo.appWidgetId);
        launcherInfo.hostView = null;
    }

    void showOutOfSpaceMessage(boolean isHotseatLayout) {
        int strId = isHotseatLayout ? R.string.hotseat_out_of_space : R.string.out_of_space;
        Toast.makeText(this, getString(strId), Toast.LENGTH_SHORT).show();
    }

    public LauncherAppWidgetHost getAppWidgetHost() {
        return mAppWidgetHost;
    }

    public LauncherModel getModel() {
        return mModel;
    }

    public void closeSystemDialogs() {
        getWindow().closeAllPanels();
        mWaitingForResult = false;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        if (mLockedBoot) {
            super.onNewIntent(intent);
            if (mReplaceAsked && !isFinishing()) {
                // The next home came to this activity instead of a new one: it ends, as before the replacement
                Log.w("Launcher", "Launcher: the next home was given to the wallpaper-only home itself; it ends, the"
                        + " system starts the chosen home");
                finish();
            }
            return;
        }
        closeItemMenu();
        closeNotificationsDialog();
        long startTime = 0;
        if (DEBUG_RESUME_TIME) {
            startTime = System.currentTimeMillis();
        }
        super.onNewIntent(intent);

        // Close the menu
        if (Intent.ACTION_MAIN.equals(intent.getAction())) {
            // Android can already have removed Settings. Recreate the pending decision before
            // switching pages or showing widgets from the last saved layout.
            if (HomeDateExit.onHome(this)) {
                mOnResumeState = State.WORKSPACE;
                return;
            }
            // also will cancel mWaitingForResult.
            closeSystemDialogs();
            if (homeActionDone(DrawerHomeRule.Signal.INTENT)) return;
            final boolean keepPage = homeKeepsPage(DrawerHomeRule.Signal.INTENT, intent.getFlags());

            if (mHomeFromAllAppsPending
                    && (mHomeWorkspaceRefreshHandled || mState == State.WORKSPACE)) {
                mOnResumeState = State.NONE;
                if (mAppsCustomizeTabHost != null) {
                    mAppsCustomizeTabHost.setVisibility(View.GONE);
                }
                mHomeRecovery.refreshWorkspaceAfterHome();
                mHomeRecovery.check("newIntentFast", true);
                return;
            }

            // PinnedPipFocus: mHasFocus is false whenever the pinned PiP is shown, also right after
            // the user touched the launcher (PinnedPipFocus's window has the focus then).
            final boolean alreadyOnHome = mHasFocus && ((intent.getFlags() &
                    Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT)
                    != Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT);

            if (mWorkspace == null) {
                // Can be cases where mWorkspace is null, this prevents a NPE
                requestWorkspaceReloadFromRecovery("newIntent");
                return;
            }
            Folder openFolder = mWorkspace.getOpenFolder();
            // In all these cases, only animate if we're already on home
            mWorkspace.exitWidgetResizeMode();
            if (alreadyOnHome && mState == State.WORKSPACE && !mWorkspace.isTouchActive() &&
                    openFolder == null && !keepPage) {
                mWorkspace.moveToDefaultScreen(true);
            }

            closeFolder();
            exitSpringLoadedDragMode();

            // If we are already on home, then just animate back to the workspace,
            // otherwise, just wait until onResume to set the state back to Workspace
            if (alreadyOnHome) {
                showWorkspace(true);
                mHomeRecovery.check("newIntent", true);
            } else {
                mOnResumeState = State.WORKSPACE;
            }

            final View v = getWindow().peekDecorView();
            if (v != null && v.getWindowToken() != null) {
                // PinnedPipFocus: does nothing while PinnedPipFocus's window has the input method
                // (this window's token is not its). That window closes the keyboard itself once
                // the folder's name gives its focus up (closeFolder() above, onPause()).
                InputMethodManager imm = (InputMethodManager)getSystemService(
                        INPUT_METHOD_SERVICE);
                imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
            }

            // Reset the apps customize page
            if (mAppsCustomizeTabHost != null) {
                mAppsCustomizeTabHost.reset();
            }
        }

        if (DEBUG_RESUME_TIME) {
            Log.d(TAG, "Time spent in onNewIntent: " + (System.currentTimeMillis() - startTime));
        }
    }

    private HomeButton mHomeButton;

    /** The Home button's action; null while it has none or the pages are loading, and no more than that is asked then. */
    private HomeButton homeButton() {
        if (mWorkspaceLoading || !HomePrefs.of(this).contains(Keys.INPUT_HOME)
                || TouchSettings.gesture(this, GestureInput.HOME_BUTTON).none()) return null;
        if (mHomeButton == null) mHomeButton = new HomeButton(this);
        return mHomeButton;
    }

    /** Whether this signal is of a Home press that has had its action already ({@link HomeButtonRule#done}). */
    private boolean homeActionDone(DrawerHomeRule.Signal signal) {
        HomeButton home = homeButton();
        return home != null && home.done(signal);
    }

    /** Home from the app drawer; null until the first Home with the drawer open. */
    private DrawerHomeRule mDrawerHome;

    private boolean homeKeepsPage(DrawerHomeRule.Signal signal) {
        return homeKeepsPage(signal, 0);
    }

    /**
     * Whether this signal of a Home press leaves the pages where they are: for the action of the Home button
     * ({@link HomeButton}), or on the page the app drawer was opened from ({@link DrawerHomeRule}). To be asked before the
     * drawer is closed.
     *
     * @param flags the home intent's
     */
    private boolean homeKeepsPage(DrawerHomeRule.Signal signal, int flags) {
        HomeButton home = homeButton();
        if (home != null && home.acts(signal, flags)) return true;
        boolean drawer = isAllAppsVisible() && mAppsCustomizeContent != null
                && mAppsCustomizeContent.getContentType() == AppsCustomizePagedView.ContentType.Applications;
        if (mDrawerHome == null) {
            if (!drawer) return false;
            mDrawerHome = new DrawerHomeRule();
        }
        boolean keeps = mDrawerHome.keepsPage(signal, drawer,
                HomePrefs.of(this).getBoolean(Keys.DRAWER_HOME_RETURN, true), SystemClock.uptimeMillis());
        if (keeps) {
            Log.i(TAG, "Home from the app drawer (" + signal + "): staying on page "
                    + (mWorkspace == null ? -1 : mWorkspace.getCurrentPage()));
        }
        return keeps;
    }

    @Override
    public void onRestoreInstanceState(Bundle state) {
        if (mLockedBoot) {
            super.onRestoreInstanceState(state);
            return;
        }
        super.onRestoreInstanceState(state);
        Iterator<Integer> it = mSynchronouslyBoundPages.iterator();
        while (it.hasNext()) {
            int page = it.next().intValue();
            mWorkspace.restoreInstanceStateForChild(page);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (mLockedBoot) {
            super.onSaveInstanceState(outState);
            return;
        }
        if (mWorkspace != null && mWorkspace.getChildCount() > 0) {
            outState.putInt(RUNTIME_STATE_CURRENT_SCREEN, mWorkspace.getRestorePage());
        }
        super.onSaveInstanceState(outState);
        outState.putInt(RUNTIME_STATE, mState.ordinal());
        closeFolder();
        if (mPendingAddInfo.container != -1 && mPendingAddInfo.screenId > -1 && mWaitingForResult) {
            outState.putLong(RUNTIME_STATE_PENDING_ADD_CONTAINER, mPendingAddInfo.container);
            outState.putLong(RUNTIME_STATE_PENDING_ADD_SCREEN, mPendingAddInfo.screenId);
            outState.putInt(RUNTIME_STATE_PENDING_ADD_CELL_X, mPendingAddInfo.cellX);
            outState.putInt(RUNTIME_STATE_PENDING_ADD_CELL_Y, mPendingAddInfo.cellY);
            outState.putInt(RUNTIME_STATE_PENDING_HALF_CELL, mPendingAddInfo.halfCell);
            outState.putInt(RUNTIME_STATE_PENDING_ADD_SPAN_X, mPendingAddInfo.spanX);
            outState.putInt(RUNTIME_STATE_PENDING_ADD_SPAN_Y, mPendingAddInfo.spanY);
            outState.putParcelable(RUNTIME_STATE_PENDING_ADD_WIDGET_INFO, mPendingAddWidgetInfo);
            outState.putInt(RUNTIME_STATE_PENDING_ADD_WIDGET_ID, mPendingAddWidgetId);
        }
        if (mFolderInfo != null && mWaitingForResult) {
            outState.putBoolean(RUNTIME_STATE_PENDING_FOLDER_RENAME, true);
            outState.putLong(RUNTIME_STATE_PENDING_FOLDER_RENAME_ID, mFolderInfo.id);
        }
        if (mAppsCustomizeTabHost != null) {
            String currentTabTag = mAppsCustomizeTabHost.getCurrentTabTag();
            if (currentTabTag != null) {
                outState.putString("apps_customize_currentTab", currentTabTag);
            }
            int currentIndex = mAppsCustomizeContent.getSaveInstanceStateIndex();
            outState.putInt("apps_customize_currentIndex", currentIndex);
        }
    }

    public DragController getDragController() {
        return mDragController;
    }

    @Override
    public void startSearch(String initialQuery, boolean selectInitialQuery, Bundle appSearchData, boolean globalSearch) {
        if (mLockedBoot) {
            return;
        }
        showWorkspace(true);
        if (initialQuery == null) {
            initialQuery = getTypedText();
        }
        if (appSearchData == null) {
            appSearchData = new Bundle();
            appSearchData.putString("source", "launcher-search");
        }
        Rect sourceBounds = new Rect();
        if (mSearchDropTargetBar != null) {
            sourceBounds = mSearchDropTargetBar.getSearchBarBounds();
        }
        startSearch(initialQuery, selectInitialQuery, appSearchData, sourceBounds);
    }

    public void startSearch(String initialQuery, boolean selectInitialQuery, Bundle appSearchData, Rect sourceBounds) {
        startGlobalSearch(initialQuery, selectInitialQuery, appSearchData, sourceBounds);
    }

    private void startGlobalSearch(String initialQuery, boolean selectInitialQuery, Bundle appSearchData, Rect sourceBounds) {
        Bundle appSearchData2;
        SearchManager searchManager = (SearchManager) getSystemService(Context.SEARCH_SERVICE);
        ComponentName globalSearchActivity = searchManager.getGlobalSearchActivity();
        if (globalSearchActivity == null) {
            Log.w(TAG, "No global search activity found.");
            return;
        }
        Intent intent = new Intent("android.search.action.GLOBAL_SEARCH");
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.setComponent(globalSearchActivity);
        if (appSearchData == null) {
            appSearchData2 = new Bundle();
        } else {
            appSearchData2 = new Bundle(appSearchData);
        }
        if (!appSearchData2.containsKey("source")) {
            appSearchData2.putString("source", getPackageName());
        }
        intent.putExtra("app_data", appSearchData2);
        if (!TextUtils.isEmpty(initialQuery)) {
            intent.putExtra("query", initialQuery);
        }
        if (selectInitialQuery) {
            intent.putExtra("select_query", selectInitialQuery);
        }
        intent.setSourceBounds(sourceBounds);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Log.e(TAG, "Global search activity not found: " + globalSearchActivity);
        }
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        if (mLockedBoot) {
            return super.onPrepareOptionsMenu(menu);
        }
        super.onPrepareOptionsMenu(menu);
        if (!mWorkspace.isInOverviewMode()) {
            mWorkspace.enterOverviewMode();
            return false;
        }
        return false;
    }

    @Override
    public boolean onSearchRequested() {
        if (mLockedBoot) {
            return false;
        }
        startSearch((String) null, false, (Bundle) null, true);
        return true;
    }

    public boolean isWorkspaceLocked() {
        return mWorkspaceLoading || mWaitingForResult;
    }

    /**
     * True from startBinding() until finishBindingItems(), and from onCreate() until the first
     * bind has finished. The screens are incomplete then: nothing may judge them as empty, strip
     * them or write the screen order to the database.
     */
    public boolean isWorkspaceLoading() {
        return mWorkspaceLoading;
    }

    public void resetAddInfo() {
        mPendingAddInfo.container = -1L;
        mPendingAddInfo.halfCell = 0;
        mPendingAddInfo.screenId = -1L;
        ItemInfo itemInfo = mPendingAddInfo;
        mPendingAddInfo.cellY = -1;
        itemInfo.cellX = -1;
        ItemInfo itemInfo2 = mPendingAddInfo;
        mPendingAddInfo.spanY = -1;
        itemInfo2.spanX = -1;
        ItemInfo itemInfo3 = mPendingAddInfo;
        mPendingAddInfo.minSpanY = -1;
        itemInfo3.minSpanX = -1;
        mPendingAddInfo.dropPos = null;
    }

    void addAppWidgetImpl(final int appWidgetId, ItemInfo info, AppWidgetHostView boundWidget,
                          AppWidgetProviderInfo appWidgetInfo) {
        if (appWidgetInfo.configure != null) {
            mPendingAddWidgetInfo = appWidgetInfo;
            mPendingAddWidgetId = appWidgetId;
            // Its configuration first, opened by the system for the widget's host (WidgetConfigure)
            if (!startWidgetConfiguration(appWidgetId, appWidgetInfo)) {
                onWidgetConfigurationFailed(appWidgetId, info, boundWidget, appWidgetInfo);
            }
        } else {
            // Otherwise just add it
            completeAddAppWidget(appWidgetId, info.container, info.screenId, boundWidget,
                    appWidgetInfo);
            // Exit spring loaded mode if necessary after adding the widget
            exitSpringLoadedDragModeDelayed(true, false, null);
        }
    }

    /**
     * Opens the widget's configuration screen through the system, as the widget's host (WidgetConfigure): the
     * screen may be one its app does not export. The result comes back as REQUEST_CREATE_APPWIDGET.
     *
     * @return false when the system could not open it
     */
    private boolean startWidgetConfiguration(int appWidgetId, AppWidgetProviderInfo appWidgetInfo) {
        Bundle options = null;
        int mode = WidgetConfigure.backgroundStartMode(Build.VERSION.SDK_INT);
        if (mode != WidgetConfigure.NO_MODE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            options = ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(mode).toBundle();
        }
        try {
            mAppWidgetHost.startAppWidgetConfigureActivityForResult(this, appWidgetId, 0,
                    REQUEST_CREATE_APPWIDGET, options);
            Log.i("WIDGET", "Configuration of widget " + appWidgetId + " (" + appWidgetInfo.provider
                    .flattenToShortString() + ") opened through the system");
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            Log.w("WIDGET", "Configuration of widget " + appWidgetId + " (" + appWidgetInfo.configure
                    .flattenToShortString() + ") could not be opened: " + e);
            return false;
        }
    }

    /**
     * The configuration could not be opened (WidgetConfigure.onFailure): a widget whose configuration is optional
     * is added without it; any other one is dropped as if its configuration had been cancelled, its id is freed
     * and the user is told that its settings could not be opened.
     */
    private void onWidgetConfigurationFailed(int appWidgetId, ItemInfo info, AppWidgetHostView boundWidget,
                                             AppWidgetProviderInfo appWidgetInfo) {
        boolean optional = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && (appWidgetInfo.widgetFeatures & AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0;
        mPendingAddWidgetId = -1;
        if (WidgetConfigure.onFailure(optional) == WidgetConfigure.Failure.ADD_WITHOUT_IT) {
            Log.i("WIDGET", "Widget " + appWidgetId + " added without its configuration (optional)");
            completeAddAppWidget(appWidgetId, info.container, info.screenId, boundWidget, appWidgetInfo);
            exitSpringLoadedDragModeDelayed(true, false, null);
            return;
        }
        Toast.makeText(this, R.string.widget_configuration_unavailable, Toast.LENGTH_SHORT).show();
        deleteAppWidgetIdAsync(appWidgetId);
        // After the drop that started it has finished, the way a cancelled configuration ends
        mHandler.post(() -> completeTwoStageWidgetDrop(RESULT_CANCELED, appWidgetId));
    }

    protected void moveToCustomContentScreen(boolean animate) {
        closeFolder();
        mWorkspace.moveToCustomContentScreen(animate);
    }

    void processShortcutFromDrop(ComponentName componentName, long container, long screenId, int[] cell, int[] loc, int halfCell) {
        resetAddInfo();
        mPendingAddInfo.halfCell = halfCell;
        mPendingAddInfo.container = container;
        mPendingAddInfo.screenId = screenId;
        mPendingAddInfo.dropPos = loc;
        if (cell != null) {
            mPendingAddInfo.cellX = cell[0];
            mPendingAddInfo.cellY = cell[1];
        }
        Intent createShortcutIntent = new Intent("android.intent.action.CREATE_SHORTCUT");
        createShortcutIntent.setComponent(componentName);
        processShortcut(createShortcutIntent);
    }

    void addAppWidgetFromDrop(PendingAddWidgetInfo info, long container, long screenId, int[] cell, int[] span, int[] loc) {
        Log.i("WIDGET", "addAppWidgetFromDrop");
        resetAddInfo();
        mPendingAddInfo.halfCell = info.halfCell;
        mPendingAddInfo.container = info.container = container;
        mPendingAddInfo.screenId = info.screenId = screenId;
        mPendingAddInfo.dropPos = loc;
        mPendingAddInfo.minSpanX = info.minSpanX;
        mPendingAddInfo.minSpanY = info.minSpanY;

        if (cell != null) {
            mPendingAddInfo.cellX = cell[0];
            mPendingAddInfo.cellY = cell[1];
        }
        if (span != null) {
            mPendingAddInfo.spanX = span[0];
            mPendingAddInfo.spanY = span[1];
        }

        AppWidgetHostView hostView = info.boundWidget;
        int appWidgetId;
        if (hostView != null) {
            appWidgetId = hostView.getAppWidgetId();
            addAppWidgetImpl(appWidgetId, info, hostView, info.info);
        } else {
            // In this case, we either need to start an activity to get permission to bind
            // the widget, or we need to start an activity to configure the widget, or both.
            appWidgetId = getAppWidgetHost().allocateAppWidgetId();
            Bundle options = info.bindOptions;

            boolean success = false;
            if (options != null) {
                success = mAppWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId,
                        info.componentName, options);
            } else {
                success = mAppWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId,
                        info.componentName);
            }
            if (success) {
                addAppWidgetImpl(appWidgetId, info, null, info.info);
            } else {
                mPendingAddWidgetInfo = info.info;
                Intent intent = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
                intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
                intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.componentName);
                // TODO: we need to make sure that this accounts for the options bundle.
                // intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, options);
                startActivityForResult(intent, REQUEST_BIND_APPWIDGET);
            }
        }
    }

    void processShortcut(Intent intent) {
        // Handle case where user selected "Applications"
        String applicationName = getResources().getString(R.string.group_applications);
        String shortcutName = intent.getStringExtra(Intent.EXTRA_SHORTCUT_NAME);

        if (applicationName != null && applicationName.equals(shortcutName)) {
            Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
            mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

            Intent pickIntent = new Intent(Intent.ACTION_PICK_ACTIVITY);
            pickIntent.putExtra(Intent.EXTRA_INTENT, mainIntent);
            pickIntent.putExtra(Intent.EXTRA_TITLE, getText(R.string.title_select_application));
            Utilities.startActivityForResultSafely(this, pickIntent, REQUEST_PICK_APPLICATION);
        } else {
            Utilities.startActivityForResultSafely(this, intent, REQUEST_CREATE_SHORTCUT);
        }
    }

    void processWallpaper(Intent intent) {
        startActivityForResult(intent, REQUEST_PICK_WALLPAPER);
    }

    FolderIcon addFolder(CellLayout layout, long container, final long screenId, int cellX,
            int cellY, int halfCell) {
        final FolderInfo folderInfo = new FolderInfo();
        folderInfo.halfCell = halfCell;
        folderInfo.title = getText(R.string.folder_name);

        // Update the model
        LauncherModel.addItemToDatabase(this, folderInfo, container, screenId, cellX, cellY,
                false);
        sFolders.put(folderInfo.id, folderInfo);

        // Create the view
        FolderIcon newFolder =
            FolderIcon.fromXml(R.layout.folder_icon, this, layout, folderInfo, mIconCache);
        mWorkspace.addInScreen(newFolder, container, screenId, cellX, cellY, 1, 1,
                isWorkspaceLocked());
        // Force measure the new folder icon
        CellLayout parent = mWorkspace.getParentCellLayoutForView(newFolder);
        parent.getShortcutsAndWidgets().measureChild(newFolder);
        return newFolder;
    }

    void saveDrawerFolder(FolderInfo folder, long container, long screenId, int x, int y) {
        sFolders.put(folder.id, folder);
        DrawerFolderCopy.save(this, folder, container, screenId, x, y);
    }

    void removeFolder(FolderInfo folder) {
        sFolders.remove(folder.id);
    }

    /**
     * Registers various content observers. The current implementation registers
     * only a favorites observer to keep track of the favorites applications.
     */
    private void registerContentObservers() {
        ContentResolver resolver = getContentResolver();
        resolver.registerContentObserver(LauncherProvider.CONTENT_APPWIDGET_RESET_URI,
                true, mWidgetObserver);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (mLockedBoot) {
            return super.dispatchKeyEvent(event);
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            com.syu.util.UserTouches.note();    // a key on the launcher; see dispatchTouchEvent()
            switch (event.getKeyCode()) {
                case KeyEvent.KEYCODE_HOME:
                    return true;
                case KeyEvent.KEYCODE_VOLUME_DOWN:
                    if (isPropertyEnabled(DUMP_STATE_PROPERTY)) {
                        dumpState();
                        return true;
                    }
                    break;
            }
        } else if (event.getAction() == KeyEvent.ACTION_UP) {
            switch (event.getKeyCode()) {
                case KeyEvent.KEYCODE_HOME:
                    return true;
            }
        }

        return super.dispatchKeyEvent(event);
    }

    public void setButtonVisible(boolean flag) {
        if (wallpaperButton == null || widgetButton == null || settingsButton == null || wallpaperButtonWidgets == null || settingsButtonWidgets == null) { 
            wallpaperButton = findViewById(ResValue.getInstance().wallpaper_button);
            widgetButton = findViewById(ResValue.getInstance().widget_button);
            settingsButton = findViewById(ResValue.getInstance().settings_button);
            
            wallpaperButtonWidgets = findViewById(ResValue.getInstance().wallpaper_button_widgets);
            settingsButtonWidgets = findViewById(ResValue.getInstance().settings_button_widgets);
        }
        if (flag) {
            if (wallpaperButton != null) {
                wallpaperButton.setVisibility(View.VISIBLE);
            }
            if (widgetButton != null) {
                widgetButton.setVisibility(View.VISIBLE);
            }
            if (settingsButton != null) {
                settingsButton.setVisibility(View.VISIBLE);
            }
            if (wallpaperButtonWidgets != null) {
                wallpaperButtonWidgets.setVisibility(View.VISIBLE);
            }
            if (settingsButtonWidgets != null) {
                settingsButtonWidgets.setVisibility(View.VISIBLE);
            }
            return;
        }
        if (wallpaperButton != null) {
            wallpaperButton.setVisibility(android.view.View.GONE);
        }
        if (widgetButton != null) {
            widgetButton.setVisibility(android.view.View.GONE);
        }
        if (settingsButton != null) {
            settingsButton.setVisibility(android.view.View.GONE);
        }
        if (wallpaperButtonWidgets != null) {
            wallpaperButtonWidgets.setVisibility(android.view.View.GONE);
        }
        if (settingsButtonWidgets != null) {
            settingsButtonWidgets.setVisibility(android.view.View.GONE);
        }
    }
    
    public void onAppWidgetReset() {
        if (mAppWidgetHost != null) {
            mAppWidgetHost.startListening();
        }
    }

    @Override
    public void onClick(View v) {
        if (v.getWindowToken() != null && mWorkspace.isFinishedSwitchingState()) {
            if (v instanceof Workspace) {
                showHotseat(true, true);
                updateWallpaperVisibility(true);
                if (mWorkspace.isInOverviewMode()) {
                    mWorkspace.exitOverviewMode(true);
                    return;
                }
                return;
            }
            if (v instanceof CellLayout) {
                if (mWorkspace.isInOverviewMode()) {
                    mWorkspace.exitOverviewMode(mWorkspace.indexOfChild(v), true);
                }
                showHotseat(true, true);
                updateWallpaperVisibility(true);
            }
            Object tag = v.getTag();
            if (tag instanceof ShortcutInfo shortcut) {
                Intent intent = shortcut.intent;
                if (intent.getComponent() != null) {
                    String shortcutClass = intent.getComponent().getClassName();
                    if (shortcutClass.equals(WidgetAdder.class.getName())) {
                        showAllApps(true, AppsCustomizePagedView.ContentType.Widgets, true);
                        return;
                    }
                    if (shortcutClass.equals(MemoryDumpActivity.class.getName())) {
                        MemoryDumpActivity.startDump(this);
                        return;
                    } else if (shortcutClass.equals(ToggleWeightWatcher.class.getName())) {
                        toggleShowWeightWatcher();
                        return;
                    } else if (shortcutClass.equals(AppAct.class.getName())) {
                        onClickAllAppsButton();
                        return;
                    } else if (shortcutClass.contains("com.syu.radio")) {
                        stopMusic();
                    } 
                }
                int[] pos = new int[2];
                v.getLocationOnScreen(pos);
                intent.setSourceBounds(new Rect(pos[0], pos[1], pos[0] + v.getWidth(), pos[1] + v.getHeight()));
                try {
                    ComponentName componentName = intent.getComponent();
                    PackageManager pm = getPackageManager();
                    ApplicationInfo appInfo = pm.getApplicationInfo(componentName.getPackageName(), 0);
                    String appTitle = appInfo.loadLabel(pm).toString();
                    AppListBean bean = new AppListBean(appTitle, componentName.getPackageName(), componentName.getClassName());
                    mAppBars.refreshLeftCycle(bean);
                    if (componentName.getClassName().equals("com.android.launcher66.settings.SettingsActivity")) {
                        Intent settingsIntent = new Intent(this, SettingsActivity.class);
                        settingsIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        startActivity(settingsIntent);
                    }
                    cleanWidgetBar();
                } catch (PackageManager.NameNotFoundException e) {
                    throw new RuntimeException(e);
                }
                boolean successShortcut = startActivitySafely(v, intent, tag);
                if (successShortcut && (v instanceof BubbleTextView mBubbleTextView)) {
                    mBubbleTextView.setStayPressed(false);
                    return;
                }
                return;
            }
            if (tag instanceof FolderInfo) {
                if (v instanceof FolderIcon) {
                    FolderIcon fi = (FolderIcon) v;
                    handleFolderClick(fi);
                    return;
                }
                return;
            }
            if (v == mAllAppsButton || v == getCustomView(Config.WS_Allapps) || v == getCustomView(Config.ALLAPP)) {
                if (isAllAppsVisible()) {
                    showWorkspace(true);
                    return;
                } else {
                    onClickAllAppsButton();
                    return;
                }
            }
            if (v == getCustomView(Config.WS_Showbar)) {
                onClickShowBarButton();
            }
            if (v == getCustomView(Config.NAVI)) {
                openNavigation(v);
                return;
            }
            if (v == getCustomView(Config.VOICE)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.voiceAction), "bt");
                return;
            }
            if (v == getCustomView(Config.BT)) {
                startThenRemovePips(v, getIntent("com.syu.bt", "com.syu.bt.BtAct"), "bt");
                return;
            }
            if (v == getCustomView(Config.RADIO)) {
                openRadio(v, "bt", false);
                return;
            }
            if (v == getCustomView(Config.WS_Radio)) {
                openRadio(v, "music", true);
                return;
            }
            if (v == getCustomView(Config.WS_Music) || v == getCustomView(Config.WS_Music_Two) || v == getCustomView(Config.WS_Music3)) {
                mMusicWidget.openActiveMusicPlayer(v);
                return;
            }
            if (v == getCustomView(Config.WS_Maps)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.mapsAction), "maps");
                return;
            }
            if (v == getCustomView(Config.WS_Spotify)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.spotifyAction), "spotify");
                return;
            }
            if (v == getCustomView(Config.WS_YouTube)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.youtubeAction), "youtube");
                return;
            }
            if (v == getCustomView(Config.WS_Chrome)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.chromeAction), "chrome");
                return;
            }
            if (v == getCustomView(Config.WS_MusicIV)) {
                if (openMediaPageInPlaceOf("com.syu.music", v, "music")) {
                    return;
                }
                startActivitySafely(v, FytPackage.getIntent(this, "com.syu.music"), "music");
                return;
            }
            if (v == getCustomView(Config.WS_Video)) {
                Intent video = FytPackage.getIntent(this, "com.syu.video");
                if (canStart(video, "music")) {
                    WindowUtil.removePip();
                    startActivitySafely(v, video, "music");
                }
                return;
            }
            if (v == getCustomView(Config.WS_Gallery)) {
                startThenRemovePips(v, FytPackage.getIntent(this, FytPackage.galleryAction), "galleryAction");
                return;
            }
            if (v == getCustomView(Config.WS_Miudrive)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.miudriveAction), "miudriveAction");
                return;
            }
            if (v == getCustomView(Config.WS_Aux)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.auxAction), "auxAction");
                return;
            }
            if (v == getCustomView(Config.WS_Bt) || v == mBtavView) {
                startThenRemovePips(v, getIntent("com.syu.bt", "com.syu.bt.BtAct"), "bt");
                return;
            }
            if (v == getCustomView(Config.WS_Navi)) {
                openNavigation(v);
                return;
            }
            if (v == getCustomView(Config.WS_Gaode)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.GaodeACTION), "music");
                return;
            }
            if (v == getCustomView(Config.WS_KLFM)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.KLFMACTION), "music");
                return;
            }
            if (v == getCustomView(Config.WS_Kuwo)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.KWACTION), "music");
                return;
            }
            if (v == getCustomView(Config.WS_Dvr)) {
                if (Utils.getNameToBool("iscamera360")) {
                    startActivitySafely(v, FytPackage.getIntent(this, "com.syu.camera360"), "camera360");
                    return;
                } else {
                    startActivitySafely(v, FytPackage.getIntent(this, FytPackage.INNER_DVR), "music");
                    return;
                }
            }
            if (v == getCustomView(Config.WS_Dvd)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.dvdAction), "music");
                return;
            }
            if (v == getCustomView(Config.WS_Steer)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.steerACTION), "music");
                return;
            }
            if (v == getCustomView(Config.WS_Easyconn)) {
                startActivitySafely(v, FytPackage.getIntent(this, "net.easyconn"), "music");
                return;
            }
            if (v == getCustomView(Config.WS_Recharge)) {
                startActivitySafely(v, FytPackage.getIntent(this, "com.syu.unicar"), "music");
                return;
            }
            if (v == getCustomView(Config.WS_Voice)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.voiceAction), "music");
                return;
            }
            if (v == getCustomView(Config.WS_File) || v == getCustomView(Config.FILE)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.filemanagerAction), "music");
                return;
            }
            if (v == getCustomView(Config.WS_Car)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.carAction), "music");
                return;
            }
            if (v == getCustomView(Config.WS_Tire)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.extireAction), "music");
                return;
            }
            if (v == getCustomView(Config.SETTING) || v == getCustomView(Config.WS_Settings)) {
                startActivitySafely(v, FytPackage.getIntent(this, "com.syu.settings"), "music");
                return;
            }
            if (v == getCustomView(Config.VIDEO)) {
                startThenRemovePips(v, FytPackage.getIntent(this, "com.syu.video"), "music");
                return;
            }
            if (v == getCustomView(Config.BTAV)) {
                openBtAvPage();
                return;
            }
            if (v == getCustomView(Config.ECAR)) {
                Intent intent3 = new Intent();
                intent3.setComponent(new ComponentName(FytPackage.ecarAction, FytPackage.ecarOnlineClassName));
                intent3.addCategory("android.intent.category.MAIN");
                intent3.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                startActivity(intent3);
                return;
            }
            if (v == getCustomView(Config.SOS)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.sosAction), "music");
                return;
            }
            if (v == getCustomView(Config.KUWO)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.KWACTION), "music");
                return;
            }
            if (v == getCustomView(Config.UNICAR)) {
                startActivitySafely(v, FytPackage.getIntent(this, "com.syu.unicar"), "unicar");
                return;
            }
            if (v == getCustomView(Config.MUSIC)) {
                startThenRemovePips(v, FytPackage.getIntent(this, "com.syu.music"), "music");
                return;
            }
            if (v == getCustomView(Config.KLFM)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.KLFMACTION), "music");
                return;
            }
            if (v == getCustomView(Config.HONGFANS)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.hongfansAction), "hongfansAction");
                return;
            }
            if (v == getCustomView(Config.DVR)) {
                if (Utils.getNameToBool("iscamera360")) {
                    startActivitySafely(v, FytPackage.getIntent(this, "com.syu.camera360"), "camera360");
                    return;
                } else {
                    startActivitySafely(v, FytPackage.getIntent(this, FytPackage.INNER_DVR), "INNER_DVR");
                    return;
                }
            }
            if (v == getCustomView(Config.LIGHT)) {
                CarStates.sendInt(getApplicationContext(), 0, 10, -3);
                return;
            }
            if (v == getCustomView(Config.CLOLSESCREEN) || v == getCustomView(Config.WS_CLOLSESCREEN)) {
                CarStates.sendInt(getApplicationContext(), 0, 18, 1);
                return;
            }
            if (v == getCustomView(Config.WIFI)) {
                startActivitySafely(v, new Intent("android.settings.WIFI_SETTINGS"), "settings");
                return;
            }
            if (v == getCustomView(Config.SOUND) || v == getCustomView(Config.WS_SOUND)) {
                CarStates.sendInt(getApplicationContext(), 4, 0, -6);
                return;
            }
            if (v == getCustomView(Config.CLOLSESOUND) || v == getCustomView(Config.WS_CLOSESOUND)) {
                CarStates.sendInt(getApplicationContext(), 4, 0, -6);
                CarStates.sendInt(getApplicationContext(), 4, 0, -5);
                return;
            }
            if (v == getCustomView(Config.EQ) || v == getCustomView(Config.WS_EQ)) {
                startThenRemovePips(v, FytPackage.getIntent(this, FytPackage.eqACTION), "eq");
                return;
            }
            if (v == getCustomView(Config.WS_Time) || v == getCustomView(Config.WS_Time_Two)) {
                Intent mIntent = new Intent("android.settings.DATE_SETTINGS");
                startActivitySafely(v, mIntent, "date");
                return;
            }
            if (v == getCustomView(Config.TIME)) {
                Intent mIntent2 = new Intent("android.settings.DATE_SETTINGS");
                startActivitySafely(v, mIntent2, "date");
                return;
            }
            if (v == getCustomView(Config.WS_Dvr_Rec)) {
                Intent intent4 = new Intent(FytPackage.DVRSERVICE);
                intent4.setAction(FytPackage.RECACTION);
                intent4.setPackage(FytPackage.INNER_DVR);
                ServiceIntentGate.startIfAvailable(this, intent4, "dvr record");
                return;
            }
            if (v == getCustomView(Config.WS_Dvr_Lock)) {
                Intent intent5 = new Intent(FytPackage.DVRSERVICE);
                intent5.setAction(FytPackage.LOCKACTION);
                intent5.setPackage(FytPackage.INNER_DVR);
                ServiceIntentGate.startIfAvailable(this, intent5, "dvr lock");
                return;
            }
            if (v == getCustomView(Config.WS_Dvr_Catch)) {
                Intent intent6 = new Intent(FytPackage.DVRSERVICE);
                intent6.setAction(FytPackage.PHOTOACTION);
                intent6.setPackage(FytPackage.INNER_DVR);
                ServiceIntentGate.startIfAvailable(this, intent6, "dvr photo");
                return;
            }
            if (v == getCustomView(Config.WS_BRIGHT) || v == getCustomView(Config.BRIGHT)) {
                new PopWindowBright(mLauncher, mBrightLevel).showPopupWindow(mDragLayer);
                return;
            }
            if (v == getCustomView(Config.WS_BROWSER) || v == getCustomView(Config.BROWSER)) {
                LogPreview.show("Config.WS_BROWSER");
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.browserAction), "music");
                return;
            }
            if (v == getCustomView(Config.WS_GUIDE)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.guideAction), "music");
                return;
            }
            if (v == getCustomView(Config.WS_CALCULATOR)) {
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.calculatorAction), "music");
                return;
            }
            if (v == getCustomView(Config.NEWEYE)) {
                startActivitySafely(v, FytPackage.getIntent(this, "com.newsmy.ncarmanagerclient"), "newsmy");
                return;
            }
            if (v == getCustomView(Config.WS_CANBUS) || v == getCustomView(Config.CANBUS)) {
                LogPreview.show("Config.WS_CANBUS");
                startActivitySafely(v, FytPackage.getIntent(this, FytPackage.carBus), "canbus");
            } else if (v == getCustomView(Config.WS_360)) {
                if (SystemProperties.getInt("persist.sys.inner360", 0) == 0) {
                    startActivitySafely(v, FytPackage.getIntent(this, FytPackage.INNER360), "360");
                } else {
                    startActivitySafely(v, FytPackage.getIntent(this, "com.syu.camera360"), "360");
                }
            }
        }
    }

    public void stopMusic() {
        if ("mediaController".equals(mMusicWidget.mediaSource)) {
            if (mMusicWidget.mPlayPauseButton != null) {
                mMusicWidget.mPlayPauseButton.setBackground(SkinUtils.getDrawable(ResValue.getInstance().music_pause_icon));
                mMusicWidget.setWidgetButtonsTint(mMusicWidget.mPlayPauseButton);
            }
            if (mMusicWidget.mPlayPauseButtonTwo != null) {
                mMusicWidget.mPlayPauseButtonTwo.setBackground(SkinUtils.getDrawable(ResValue.getInstance().music_pause_icon));
                mMusicWidget.setBarButtonsTint(mMusicWidget.mPlayPauseButtonTwo);
            }
            SysCalls.sendBroadcast(Launcher.this, new Intent("media.play.pause")); 
        }
    }

    private Intent getIntent(String packageName, String className) {
        Intent intent = new Intent("android.intent.action.MAIN");
        intent.addCategory("android.intent.category.LAUNCHER");
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        ComponentName cn2 = new ComponentName(packageName, className);
        intent.setComponent(cn2);
        return intent;
    }

    private void startTrafficApp(Context context) {
        Intent intent = new Intent();
        intent.setAction("com.mapgoo.broadcast.recv.renchexing");
        intent.putExtra(MapConfig.KEY_TYPE, 10000);
        intent.putExtra("EXTRA_TAB", 1);
        intent.putExtra("SOURCE_APP", "qingcheji");
        intent.setFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
        SysCalls.sendBroadcast(context, intent);
    }

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        return false;
    }

    public void onClickSearchButton(View v) {
        v.performHapticFeedback(1);
        onSearchRequested();
    }

    public void onClickVoiceButton(View v) {
        v.performHapticFeedback(1);
        startVoice();
    }

    public void startVoice() {
        try {
            SearchManager searchManager = (SearchManager) getSystemService(android.content.Context.SEARCH_SERVICE);
            ComponentName activityName = searchManager.getGlobalSearchActivity();
            Intent intent = new Intent("android.speech.action.WEB_SEARCH");
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (activityName != null) {
                intent.setPackage(activityName.getPackageName());
            }
            startActivity(null, intent, "onClickVoiceButton");
        } catch (ActivityNotFoundException e) {
            Intent intent2 = new Intent("android.speech.action.WEB_SEARCH");
            intent2.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivitySafely(null, intent2, "onClickVoiceButton");
        }
    }

    public void onClickAllAppsButton() {
        this.showAllApps(true, AppsCustomizePagedView.ContentType.Applications, true);
    }

    public void onClickShowBarButton() {
        mWorkspace.toggleHorizontalBar();
        HomePageIndicator.barToggled();
    }

    public void onTouchDownAllAppsButton(View v) {
        v.performHapticFeedback(1);
    }

    public void performHapticFeedbackOnTouchDown(View v) {
        v.performHapticFeedback(1);
    }

    public View.OnTouchListener getHapticFeedbackTouchListener() {
        if (mHapticFeedbackTouchListener == null) {
            mHapticFeedbackTouchListener = new View.OnTouchListener() { 
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    if ((event.getAction() & 255) == 0) {
                        v.performHapticFeedback(1);
                        return false;
                    }
                    return false;
                }
            };
        }
        return mHapticFeedbackTouchListener;
    }

    public void onClickAppMarketButton(View v) {
    }

    protected void onInteractionEnd() {
    }

    protected void onInteractionBegin() {
    }

    void startApplicationDetailsActivity(ComponentName componentName) {
        startApplicationDetailsActivity(componentName.getPackageName());
    }

    /** The system's page of an app (its "App info"). */
    void startApplicationDetailsActivity(String packageName) {
        Intent intent = new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.fromParts("package", packageName, null));
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        startActivitySafely(null, intent, "startApplicationDetailsActivity");
    }

    boolean startApplicationUninstallActivity(ComponentName componentName, int flags) {
        if ((flags & 1) == 0) {
            Toast.makeText(this, R.string.uninstall_system_app_text, android.widget.Toast.LENGTH_SHORT).show();
            return false;
        }
        String packageName = componentName.getPackageName();
        String className = componentName.getClassName();
        Intent intent = new Intent("android.intent.action.DELETE", Uri.fromParts("package", packageName, className));
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        startActivity(intent);
        return true;
    }

    // UnsupportedOperationException
    boolean startActivity(View v, Intent intent, Object tag) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        try {
            // Only launch using the new animation if the shortcut has not opted out (this is a
            // private contract between launcher and may be ignored in the future).
            boolean useLaunchAnimation = (v != null) &&
                    !intent.hasExtra(INTENT_EXTRA_IGNORE_LAUNCH_ANIMATION);
            if (useLaunchAnimation) {
                ActivityOptions opts = ActivityOptions.makeScaleUpAnimation(v, 0, 0,
                        v.getMeasuredWidth(), v.getMeasuredHeight());

                startActivity(intent, opts.toBundle());
            } else {
                startActivity(intent);
            }
            // An open folder's window lies over every window: it goes now, not at the launcher's stop after the app's
            // opening animation, over which it hung (round 37)
            Folder openFolder = mWorkspace != null ? mWorkspace.getOpenFolder() : null;
            if (openFolder != null) {
                openFolder.yieldOverlayToApp();
            }
            return true;
        } catch (SecurityException e) {
            Toast.makeText(this, R.string.activity_not_found, Toast.LENGTH_SHORT).show();
            Log.e(TAG, "Launcher does not have the permission to launch " + intent +
                    ". Make sure to create a MAIN intent-filter for the corresponding activity " +
                    "or use the exported attribute for this activity. "
                    + "tag="+ tag + " intent=" + intent, e);
        }
        return false;
    }

    private void testRemoveTask(String packagename) {
        ActivityManager mActivityManager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        List<ActivityManager.RunningTaskInfo> task = mActivityManager.getRunningTasks(32);
        for (ActivityManager.RunningTaskInfo amTask : task) {
            Log.i("test", "RunningTaskInfo " + amTask.baseActivity);
            String pkg = amTask.baseActivity.getPackageName();
            if (pkg.startsWith(packagename)) {
                mActivityManager.moveTaskToFront(amTask.id, ActivityManager.MOVE_TASK_NO_USER_ACTION);
            }
        }
    }

    private void openNavigation(View v) {
        String navigationPackage = FytPackage.resolveNavigationPackage(this);
        if (!TextUtils.isEmpty(navigationPackage)) {
            Intent navigationIntent = FytPackage.getLaunchIntent(this, navigationPackage);
            if (navigationIntent != null && startActivitySafely(v, navigationIntent, navigationPackage)) {
                return;
            }
        }

        CarStates.sendInt(getApplicationContext(), 0, 24, 0);
    }

    /**
     * Whether an activity answers the intent, so that a tap opens something (WidgetLaunchRule). The bare
     * ACTION_MAIN that FytPackage.getIntent() gives for a package it cannot find names nothing. A package
     * manager that cannot be asked counts as "yes": only a definite "nothing there" may swallow a tap.
     */
    boolean canStart(Intent intent, Object tag) {
        boolean startable;
        if (intent == null || !WidgetLaunchRule.namesTarget(intent.getComponent() != null,
                intent.getPackage() != null, intent.getCategories() != null && !intent.getCategories().isEmpty(),
                Intent.ACTION_MAIN.equals(intent.getAction()))) {
            startable = false;
        } else {
            try {
                startable = intent.resolveActivity(getPackageManager()) != null;
            } catch (RuntimeException e) {
                Log.w(TAG, "Cannot ask whether " + intent + " can be started: " + e);
                startable = true;
            }
        }
        if (!startable) {
            Log.i(TAG, "Nothing to open for '" + tag + "': the tap changes nothing, the panes stay");
        }
        return startable;
    }

    /** Starts the app and then removes the panes it covers; neither when nothing can be started. */
    private boolean startThenRemovePips(View v, Intent intent, Object tag) {
        if (!canStart(intent, tag)) {
            return false;
        }
        startActivitySafely(v, intent, tag);
        WindowUtil.removePip();
        return true;
    }

    /**
     * The radio widget and the radio button: the car's radio, the radio app or the media app's page, in the
     * order of WidgetLaunchRule.radio(). Where none of them exists (a phone, a unit without com.syu.radio)
     * nothing is done at all: the music keeps playing and the panes stay.
     *
     * @param stopsMusic the widget stops the music for the radio, the button of the bar does not
     */
    private void openRadio(View v, String tag, boolean stopsMusic) {
        Intent carRadio = FytPackage.getIntent(this, FytPackage.CARRADIOACTION);
        Intent radioApp = helpers.isPackageInstalled("com.syu.radio") ? FytPackage.getIntent(this, "com.syu.radio") : null;
        Intent page = StockSources.mediaPage("com.syu.radio");
        boolean mcuCarRadio = CarStates.mExistCarRadio == 1;
        WidgetLaunchRule.Radio target = WidgetLaunchRule.radio(mcuCarRadio,
                mcuCarRadio && canStart(carRadio, tag),
                !mcuCarRadio && radioApp != null && canStart(radioApp, tag),
                !mcuCarRadio && page != null && canStart(page, tag));
        if (target == WidgetLaunchRule.Radio.NONE) {
            Log.i(TAG, "Radio tap: no radio on this device, nothing opened");
            return;
        }
        if (stopsMusic) {
            stopMusic();
        }
        switch (target) {
            case CAR_RADIO:
                startActivitySafely(v, carRadio, "bt");
                break;
            case RADIO_APP:
                refreshLeftCycleForStockMusic();
                startActivitySafely(v, radioApp, tag);
                break;
            default:
                // 7870: the radio is a page of com.syu.media
                openMediaPage(v, "com.syu.radio", tag);
                break;
        }
        WindowUtil.removePip();
    }

    /**
     * What the radio's start always did for the vertical bar's cycle: the stock music app takes its place
     * in it. Skipped where com.syu.music is not installed (it used to end in a NullPointerException there).
     */
    private void refreshLeftCycleForStockMusic() {
        Intent launchIntent = getPackageManager().getLaunchIntentForPackage("com.syu.music");
        ComponentName componentName = launchIntent == null ? null : launchIntent.getComponent();
        if (componentName == null) {
            return;
        }
        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo appInfo = pm.getApplicationInfo(componentName.getPackageName(), 0);
            String appTitle = appInfo.loadLabel(pm).toString();
            AppListBean bean = new AppListBean(appTitle, componentName.getPackageName(), componentName.getClassName());
            mAppBars.refreshLeftCycle(bean);
            cleanWidgetBar();
        } catch (PackageManager.NameNotFoundException e) {
            Log.w(TAG, "The stock music app went away while the radio was opened: " + e);
        }
    }

    /**
     * A page of com.syu.media, the 7870's stock radio / music / BT player, which has no app of
     * com.syu.radio or com.syu.music.
     *
     * @return false off a 7870
     */
    private boolean openMediaPage(View v, String action, String tag) {
        Intent page = StockSources.mediaPage(action);
        if (page == null) {
            return false;
        }
        Log.d(TAG, "Opening the " + action + " page of " + MusicService.MEDIA_PKG);
        startActivitySafely(v, page, tag);
        return true;
    }

    /** openMediaPage() for the app of a 7862 that is not installed: false where it is (or off a 7870). */
    private boolean openMediaPageInPlaceOf(String packageName, View v, String tag) {
        return StockSources.isSyuMediaUnit() && !helpers.isPackageInstalled(packageName)
                && openMediaPage(v, packageName, tag);
    }

    /**
     * The BT audio page: com.syu.bt's where it is, a page of com.syu.media on a 7870. Where there
     * is neither nothing happens (it used to be an ActivityNotFoundException).
     */
    private void openBtAvPage() {
        Intent intent = new Intent();
        intent.setComponent(new ComponentName("com.syu.bt", "com.syu.bt.act.ActBtAvStart"));
        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivity(intent);
            return;
        }
        Intent page = StockSources.btPage();
        if (page != null) {
            Log.d(TAG, "Opening the BT music page of " + MusicService.MEDIA_PKG);
            startActivitySafely(null, page, "bt");
            return;
        }
        Log.w(TAG, "No BT audio page here (no com.syu.bt, no com.syu.media)");
    }

    public boolean startActivitySafely(final View v, final Intent intent, final Object tag) {
        if (intent == null) {
            Toast.makeText(getApplicationContext(), R.string.activity_not_found, Toast.LENGTH_LONG).show();
            return success;
        }
        if (intent.getComponent() == null && v != null
                && ((v == getCustomView(Config.WS_Dvr) || v == getCustomView(Config.DVR))
                && !Utils.getNameToBool("iscamera360"))) {
            Toast.makeText(getApplicationContext(), R.string.dvr_switch, android.widget.Toast.LENGTH_LONG).show();
            return success;
        }
        if (intent != null && intent.getComponent() != null) {
            if ("net.easyconn".equals(intent.getComponent().getPackageName())) {
                if (SystemProperties.get("sys.bdcl.enable").equals("0") && SystemProperties.get("service.adbec.enable").equals("1")) {
                    boolean start = start(v, intent, tag);
                    success = start;
                    return start;
                }
                testRemoveTask("com.baidu.carlifevehicle");
                SystemProperties.set("sys.bdcl.enable", "0");
                handler.postDelayed(new Runnable() { 
                    @Override
                    public void run() {
                        LogPreview.show("easyconnACTION");
                        Launcher.this.success = Launcher.this.start(v, intent, tag);
                    }
                }, 500L);
                SystemProperties.set("service.adbec.enable", "1");
            } else if ("com.baidu.carlifevehicle".equals(intent.getComponent().getPackageName())) {
                if (SystemProperties.get("sys.bdcl.enable").equals("1") && SystemProperties.get("service.adbec.enable").equals("0")) {
                    boolean start2 = start(v, intent, tag);
                    success = start2;
                    return start2;
                }
                testRemoveTask("net.easyconn");
                SystemProperties.set("service.adbec.enable", "0");
                handler.postDelayed(new Runnable() { 
                    @Override
                    public void run() {
                        LogPreview.show("carlifeACTION");
                        Launcher.this.success = Launcher.this.start(v, intent, tag);
                    }
                }, 500L);
                SystemProperties.set("sys.bdcl.enable", "1");
            }
        }
        success = start(v, intent, tag);
        return success;
    }

    public void stopVoice() {
        LogPreview.show("stopVoice");
        Intent intent = new Intent("com.syu.cancle_tts");
        intent.setPackage(FytPackage.voiceAction);
        ServiceIntentGate.startIfAvailable(this, intent, "voice cancel");
    }

    boolean start(View v, Intent intent, Object tag) {
        try {
            boolean success2 = startActivity(v, intent, tag);
            return success2;
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.activity_not_found, android.widget.Toast.LENGTH_SHORT).show();
            Log.e(TAG, "Unable to launch. tag=" + tag + " intent=" + intent, e);
            return false;
        }
    }

    private void handleFolderClick(FolderIcon folderIcon) {
        FolderInfo info = folderIcon.getFolderInfo();
        Folder openFolder = mWorkspace.getFolderForTag(info);
        if (info.opened && openFolder == null) {
            Log.d(TAG, "Folder info marked as open, but associated folder is not open. Screen: " + info.screenId + " (" + info.cellX + ", " + info.cellY + ")");
            info.opened = false;
        }
        if (!info.opened && !folderIcon.getFolder().isDestroyed()) {
            closeFolder();
            openFolder(folderIcon);
        } else if (openFolder != null) {
            int folderScreen = mWorkspace.getPageForView(openFolder);
            closeFolder(openFolder);
            if (folderScreen != mWorkspace.getCurrentPage()) {
                closeFolder();
                openFolder(folderIcon);
            }
        }
    }

    private void copyFolderIconToImage(FolderIcon fi) {
        DragLayer.LayoutParams lp;
        int width = fi.getMeasuredWidth();
        int height = fi.getMeasuredHeight();
        if (mFolderIconImageView == null) {
            mFolderIconImageView = new ImageView(this);
        }
        if (mFolderIconBitmap == null || mFolderIconBitmap.getWidth() != width || mFolderIconBitmap.getHeight() != height) {
            mFolderIconBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            mFolderIconCanvas = new Canvas(mFolderIconBitmap);
        }
        if (mFolderIconImageView.getLayoutParams() instanceof DragLayer.LayoutParams) {
            lp = (DragLayer.LayoutParams) mFolderIconImageView.getLayoutParams();
        } else {
            lp = new DragLayer.LayoutParams(width, height);
        }
        float scale = mDragLayer.getDescendantRectRelativeToSelf(fi, mRectForFolderAnimation);
        lp.customPosition = true;
        lp.x = mRectForFolderAnimation.left;
        lp.y = mRectForFolderAnimation.top;
        lp.width = (int) (width * scale);
        lp.height = (int) (height * scale);
        mFolderIconCanvas.drawColor(0, PorterDuff.Mode.CLEAR);
        fi.draw(mFolderIconCanvas);
        mFolderIconImageView.setImageBitmap(mFolderIconBitmap);
        if (fi.getFolder() != null) {
            mFolderIconImageView.setPivotX(fi.getFolder().getPivotXForIconAnimation());
            mFolderIconImageView.setPivotY(fi.getFolder().getPivotYForIconAnimation());
        }
        if (mDragLayer.indexOfChild(mFolderIconImageView) != -1) {
            mDragLayer.removeView(mFolderIconImageView);
        }
        mDragLayer.addView(mFolderIconImageView, lp);
        if (fi.getFolder() != null) {
            fi.getFolder().bringToFront();
        }
    }

    private void growAndFadeOutFolderIcon(FolderIcon fi) {
        if (fi != null) {
            PropertyValuesHolder alpha = PropertyValuesHolder.ofFloat("alpha", 0.0f);
            PropertyValuesHolder scaleX = PropertyValuesHolder.ofFloat("scaleX", 1.5f);
            PropertyValuesHolder scaleY = PropertyValuesHolder.ofFloat("scaleY", 1.5f);
            FolderInfo info = (FolderInfo) fi.getTag();
            if (info.container == -101) {
                CellLayout cl = (CellLayout) fi.getParent().getParent();
                CellLayout.LayoutParams lp = (CellLayout.LayoutParams) fi.getLayoutParams();
                cl.setFolderLeaveBehindCell(lp.cellX, lp.cellY);
            }
            copyFolderIconToImage(fi);
            fi.setVisibility(android.view.View.INVISIBLE);
            ObjectAnimator oa = LauncherAnimUtils.ofPropertyValuesHolder(mFolderIconImageView, alpha, scaleX, scaleY);
            oa.setDuration(getResources().getInteger(R.integer.config_folderAnimDuration));
            oa.start();
        }
    }

    private void shrinkAndFadeInFolderIcon(final FolderIcon fi) {
        if (fi != null) {
            PropertyValuesHolder alpha = PropertyValuesHolder.ofFloat("alpha", 1.0f);
            PropertyValuesHolder scaleX = PropertyValuesHolder.ofFloat("scaleX", 1.0f);
            PropertyValuesHolder scaleY = PropertyValuesHolder.ofFloat("scaleY", 1.0f);
            final CellLayout cl = (CellLayout) fi.getParent().getParent();
            mDragLayer.removeView(mFolderIconImageView);
            copyFolderIconToImage(fi);
            ObjectAnimator oa = LauncherAnimUtils.ofPropertyValuesHolder(mFolderIconImageView, alpha, scaleX, scaleY);
            oa.setDuration(getResources().getInteger(R.integer.config_folderAnimDuration));
            oa.addListener(new AnimatorListenerAdapter() { 
                @Override
                public void onAnimationEnd(Animator animation) {
                    if (cl != null) {
                        cl.clearFolderLeaveBehind();
                        if (Launcher.this.mDragLayer != null) {
                            Launcher.this.mDragLayer.removeView(Launcher.this.mFolderIconImageView);
                        }
                        fi.setVisibility(android.view.View.VISIBLE);
                    }
                }
            });
            oa.start();
        }
    }

    public void openFolder(FolderIcon folderIcon) {
        endStatusPeek("folder opened");
        closeItemMenu();
        Folder folder = folderIcon.getFolder();
        FolderInfo info = folder.mInfo;
        info.opened = true;
        if (folder.getParent() == null) {
            mDragLayer.addView(folder);
            mDragController.addDropTarget(folder);
        } else {
            Log.w(TAG, "Opening folder (" + folder + ") which already has a parent (" + folder.getParent() + ").");
        }
        folder.animateOpen();
        growAndFadeOutFolderIcon(folderIcon);
        // The bar of every page lies over the folder: it steps aside while the folder is open.
        mWorkspace.updatePersistentBar();

        // Notify the accessibility manager that this folder "window" has appeared and occluded
        // the workspace items
        folder.sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);
        getDragLayer().sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
    }

    public void closeFolder() {
        // A touch on the folder that closes an icon's menu keeps the folder, one beside it closes both: the DragLayer
        // decides (an open folder is the frame of the touch, DragLayer.folderTouchDown), not a time after the menu
        Folder folder = mWorkspace.getOpenFolder();
        if (folder != null) {
            if (folder.isEditingName()) {
                folder.dismissEditingName();
            }
            closeFolder(folder);
        }
    }

    void closeFolder(Folder folder) {
        endStatusPeek("folder closed");
        if (mItemMenu != null && mItemMenu.isFromFolder()) {
            // The menu of an icon of the folder does not outlive it
            mItemMenu.close();
        }
        folder.getInfo().opened = false;
        ViewGroup parent = (ViewGroup) folder.getParent().getParent();
        if (parent != null) {
            FolderIcon fi = (FolderIcon) mWorkspace.getViewForTag(folder.mInfo);
            shrinkAndFadeInFolderIcon(fi);
        }
        folder.animateClosed();
        mWorkspace.updatePersistentBar();

        // Notify the accessibility manager that this folder "window" has disappeard and no
        // longer occludeds the workspace items
        getDragLayer().sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);
    }

    @Override
    public boolean onLongClick(View v) {
        if (!isDraggingEnabled()) return false;
        if (isWorkspaceLocked()) return false;
        if (mState != State.WORKSPACE) return false;

        if (v instanceof Workspace) {
            if (!mWorkspace.isInOverviewMode()) {
                if (mWorkspace.enterOverviewMode()) {
                    hideHotseat(true, true);
                    mWorkspace.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS,
                            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
                    return true;
                }
                showHotseat(true, true);
                updateWallpaperVisibility(true);
                return false;
            }
        }

        if (!(v instanceof CellLayout)) {
            v = (View) v.getParent().getParent();
        } else if (!mWorkspace.isInOverviewMode()) {
            if (mWorkspace.enterOverviewMode()) {
                hideHotseat(true, true);
                mWorkspace.performHapticFeedback(0, 1);
                return true;
            }
            showHotseat(true, true);
            updateWallpaperVisibility(true);
            return false;
        }

        resetAddInfo();
        CellLayout.CellInfo longClickCellInfo = (CellLayout.CellInfo) v.getTag();
        // This happens when long clicking an item with the dpad/trackball
        if (longClickCellInfo == null) {
            return true;
        }

        // The hotseat touch handling does not go through Workspace, and we always allow long press
        // on hotseat items.
        final View itemUnderLongClick = longClickCellInfo.cell;
        // Round 35: the long-press check calls this twice in one gesture; the second call of the gesture that opened
        // the item's menu opens nothing
        if (itemUnderLongClick != null && mDragLayer.menuDragArmedFor(itemUnderLongClick)) {
            return true;
        }
        boolean allowLongPress = isHotseatLayout(v) || mWorkspace.allowLongPress();
        if (itemUnderLongClick != null && mDragLayer.touchClosedMenuOf(itemUnderLongClick)) {
            // The owner, 2026-12-19: a long press on the item whose menu this touch closed picks it up at once, as a
            // long press did before the menu (its frame goes with the pick-up)
            if (allowLongPress && !mDragController.isDragging() && !(itemUnderLongClick instanceof Folder)) {
                mWorkspace.startDrag(longClickCellInfo);
                hideHotseat(true, true);
            }
            return true;
        }
        if (allowLongPress && !mDragController.isDragging()) {
            if (itemUnderLongClick == null) {
                // User long pressed on empty space
                mWorkspace.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS,
                        HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
                // Disabling reordering until we sort out some issues.
                if (mWorkspace.isInOverviewMode()) {
                    mWorkspace.startReordering(v);
                } else {
                    mWorkspace.enterOverviewMode();
                }
            } else {
                if (!(itemUnderLongClick instanceof Folder)) {
                    // User long pressed on an item. Round 35: on the home screen it gets its menu, and the drag
                    // starts only when the finger moves on (DragLayer, MenuDragGate)
                    if (!mWorkspace.isInOverviewMode() && openItemMenu(longClickCellInfo)) {
                        return true;
                    }
                    mWorkspace.startDrag(longClickCellInfo);
                    hideHotseat(true, true);
                }
            }
        }

        return true;
    }

    boolean isHotseatLayout(View layout) {
        return false;
    }

    // ------------------------------------------------------------------ round 35: the item menu (ItemMenu)

    /** Opens the menu of a long-pressed item; false when it has none (the item is then dragged as before). */
    private boolean openItemMenu(CellLayout.CellInfo longClickCellInfo) {
        if (mItemMenu == null) {
            mItemMenu = new ItemMenu(this);
        }
        // A copy: the page reuses its cell info for every touch
        CellLayout.CellInfo info = new CellLayout.CellInfo();
        info.cell = longClickCellInfo.cell;
        info.cellX = longClickCellInfo.cellX;
        info.cellY = longClickCellInfo.cellY;
        info.spanX = longClickCellInfo.spanX;
        info.spanY = longClickCellInfo.spanY;
        info.screenId = longClickCellInfo.screenId;
        info.container = longClickCellInfo.container;
        boolean fingerDown = mDragLayer.isFingerDown();
        if (!mItemMenu.show(info, fingerDown)) {
            return false;
        }
        endStatusPeek("item menu");
        info.cell.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
        if (fingerDown) {
            mDragLayer.armMenuDrag(info.cell);
        }
        return true;
    }

    /** Opens the menu of a long-pressed icon of the app drawer; false when it has none. */
    boolean openDrawerItemMenu(View icon) {
        if (mItemMenu == null) {
            mItemMenu = new ItemMenu(this);
        }
        boolean fingerDown = mDragLayer.isFingerDown();
        if (!mItemMenu.showForDrawer(icon, fingerDown)) {
            return false;
        }
        endStatusPeek("item menu");
        icon.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
        if (fingerDown) {
            mDragLayer.armMenuDrag(icon);
        }
        return true;
    }

    /**
     * Opens the menu of a long-pressed icon inside an open folder: the rows of an icon of the home screen. The folder
     * stays open. False when the icon has none (it is then dragged as before).
     */
    boolean openFolderItemMenu(View icon) {
        if (mItemMenu == null) {
            mItemMenu = new ItemMenu(this);
        }
        if (mDragLayer.menuDragArmedFor(icon)) {
            return true;
        }
        boolean fingerDown = mDragLayer.isFingerDown();
        if (!mItemMenu.showForFolder(icon, fingerDown)) {
            return false;
        }
        endStatusPeek("item menu");
        icon.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
        if (fingerDown) {
            mDragLayer.armMenuDrag(icon);
        }
        return true;
    }

    boolean isItemMenuShowing() {
        return mItemMenu != null && mItemMenu.isShowing();
    }

    // A slide owns both windows for its entire life, even when the finger reverses (D-147).
    private DrawerDrag mDrawerDrag;
    private DrawerSlide mDrawerSlide;
    private DrawerOverlay mDrawerOverlay;
    private final DrawerWallpaper mDrawerWallpaper = new DrawerWallpaper();

    void updateBarBackdrop() {
        if (mSystemBars == null || mWorkspace == null) return;
        float offset = mWorkspace.mWallpaperOffset == null ? 0.5f : mWorkspace.mWallpaperOffset.getCurrX();
        mSystemBars.setBackdrop(mDrawerWallpaper.topColor(offset, mSystemBars.peek().barHeight()));
    }

    private DrawerWallpaper.Backdrop drawerBackdrop() {
        float offset = mWorkspace == null || mWorkspace.mWallpaperOffset == null
                ? .5f : mWorkspace.mWallpaperOffset.getCurrX();
        return mDrawerWallpaper.snapshot(offset);
    }

    private void prepareDrawerWallpaper(boolean changed) {
        if (mLockedBoot || isDestroyed() || isFinishing()) return;
        View decor = getWindow().getDecorView();
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        mDrawerWallpaper.prepare(this, bg,
                decor.getWidth() > 0 ? decor.getWidth() : metrics.widthPixels,
                decor.getHeight() > 0 ? decor.getHeight() : metrics.heightPixels, changed, () -> {
                    if (mSystemBars != null) mSystemBars.setWallpaperColor(mDrawerWallpaper.wallpaperColor());
                    updateBarBackdrop();
                    drawerBackdrop();
                    if (mAppsCustomizeTabHost != null) mAppsCustomizeTabHost.invalidate();
                });
        if (changed && mAppsCustomizeTabHost != null) mAppsCustomizeTabHost.invalidate();
    }

    private final DrawerPanes mDrawerPanes = new DrawerPanes();

    private DrawerDrag drawerDrag() {
        if (mDrawerDrag == null) {
            mDrawerDrag = new DrawerDrag(new DrawerDrag.Host() {
                @Override
                public boolean start(boolean fromOpen) {
                    if (mDrawerSlide != null || mAppsCustomizeTabHost == null || mWorkspace == null
                            || mState != (fromOpen ? State.APPS_CUSTOMIZE : State.WORKSPACE)) {
                        return false;
                    }
                    cancelStateAnimation();
                    mDrawerSlide = new DrawerSlide(fromOpen);
                    mDrawerSlide.start();
                    return true;
                }

                @Override
                public float takeOpening() {
                    DrawerSlide slide = mDrawerSlide;
                    if (slide == null || !canCatchOpeningDrawer()) return -1f;
                    // Keep the first-frame fence alive. Only the obsolete settle or final cover
                    // callback must go when the next finger takes over the same slide.
                    slide.afterFirstFrame = null;
                    if (slide.carried && slide.pendingTarget != null) mDrawerOverlay.cancelCover();
                    slide.pendingTarget = null;
                    slide.takenDown = true;
                    return slide.position;
                }

                @Override
                public boolean showAt(float open) {
                    if (mDrawerSlide == null) return false;
                    mDrawerSlide.move(open);
                    return true;
                }

                @Override
                public void whenReady(boolean target, Runnable settle) {
                    DrawerSlide slide = mDrawerSlide;
                    if (slide != null && slide.preparing && target != slide.fromOpen) {
                        // A fling can finish before the first traversal after returning from settings.
                        // Start its animation clock only once the overlay has a submitted frame.
                        slide.afterFirstFrame = settle;
                    } else {
                        settle.run();
                    }
                }

                @Override
                public void finish(boolean open) {
                    if (mDrawerSlide != null) mDrawerSlide.finish(open);
                }
            }, getResources().getDisplayMetrics().density);
        }
        return mDrawerDrag;
    }

    int drawerTravel() {
        View decor = getWindow().getDecorView();
        return decor.getHeight() > 0 ? decor.getHeight() : getResources().getDisplayMetrics().heightPixels;
    }

    boolean beginAllAppsDrag(float rawY, long time) {
        clearWidgetFramesForDrawer();
        return drawerDrag().begin(false, rawY, time, drawerTravel());
    }

    /**
     * The app drawer comes over the home screen: a widget's resize frame would stay over it. A gesture that began beside
     * the frame put it away at its finger down; this is for one that began inside it (ResizeFrameTouch).
     */
    private void clearWidgetFramesForDrawer() {
        DragLayer frames = mDragLayer;
        if (frames != null) {
            frames.clearResizeFrames("the app drawer opens");
        }
    }

    boolean beginAllAppsCloseDrag(float rawY, long time) {
        return drawerDrag().begin(true, rawY, time, drawerTravel());
    }

    /** A DOWN may miss the moving list or land on a bar. Keep observing through the live frame. */
    boolean canCatchOpeningDrawer() {
        if (mState != State.APPS_CUSTOMIZE) return false;
        if (mDrawerSlide == null) return mDrawerOverlay != null && mDrawerOverlay.onScreen();
        return (mDrawerDrag != null && mDrawerDrag.opening()) || Boolean.TRUE.equals(mDrawerSlide.pendingTarget);
    }

    void openAllAppsBySwipe() {
        clearWidgetFramesForDrawer();
        drawerDrag().animate(false);
    }

    void closeAllAppsBySwipe() {
        drawerDrag().animate(true);
    }

    void dragAllApps(MotionEvent event) {
        if (mDrawerDrag != null && event.getHistorySize() > 0 && event.getActionMasked() != MotionEvent.ACTION_CANCEL) {
            mDrawerDrag.history(event);
        }
        dragAllApps(event.getActionMasked(), event.getRawY(), event.getEventTime());
    }

    void dragAllApps(int action, float rawY, long time) {
        if (mDrawerDrag == null) return;
        if (action == MotionEvent.ACTION_MOVE) {
            mDrawerDrag.move(rawY, time);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            mDrawerDrag.end(rawY, time, action == MotionEvent.ACTION_UP);
        }
    }

    boolean allAppsFollowing() {
        return mDrawerDrag != null && mDrawerDrag.following();
    }

    boolean drawerSliding() {
        return mDrawerSlide != null;
    }

    boolean drawerKeepsItsPlace() {
        return drawerSliding() && mDrawerSlide.fromOpen;
    }

    boolean homeUnderDrawer() {
        return drawerSliding() && mDrawerSlide.home;
    }

    /** The drawer's picture is or will be above the launcher's windows; else the drawer moves in its own, under them. */
    boolean drawerPictureAbove() {
        return mDrawerOverlay != null && mDrawerOverlay.active();
    }

    /** Pictures of the drawer's icons came, maybe while it slides in as a picture above the panes (DrawerIcons). */
    void drawerPicturesArrived() {
        if (mDrawerOverlay != null) mDrawerOverlay.refresh();
    }

    /** Every app of the drawer, not to be changed; none until the list came and the icons in view were bound. */
    List<AppInfo> drawerApps() {
        return mAppsCustomizeContent == null ? java.util.Collections.emptyList() : mAppsCustomizeContent.boundApps();
    }

    /** Whether the launcher is not in front yet, as in onResume() while it gives the drawer back that was open before. */
    boolean comingToFront() {
        return mPaused;
    }

    private void removePanesForDrawer() {
        // Retire the stats window before handing the overlay off to the in-activity drawer.
        CanbusService.hideStatsForDrawer(false);
        mDrawerPanes.remove(WindowUtil::removePipForDrawer);
    }

    private void cancelStateAnimation() {
        if (mStateAnimation != null) {
            mStateAnimation.setDuration(0L);
            mStateAnimation.cancel();
            mStateAnimation = null;
        }
    }

    private void interruptDrawer(boolean restoreOrigin) {
        if (mDrawerDrag != null) mDrawerDrag.cancel();
        DrawerSlide slide = mDrawerSlide;
        if (slide != null) {
            slide.interrupt(restoreOrigin);
        }
        if (mDrawerOverlay != null) mDrawerOverlay.releaseNow();
        if (mAppsCustomizeTabHost != null) mAppsCustomizeTabHost.clearHandoff();
    }

    private final class DrawerSlide {
        final AppsCustomizeTabHost drawer = mAppsCustomizeTabHost;
        final boolean fromOpen;
        final int travel = drawerTravel();
        final boolean pinned = WindowUtil.checkIfPinned();
        int generation;
        boolean home;
        boolean panesBack;
        boolean takenDown;
        WindowHost coveredPanes;
        boolean preparing;
        boolean carried;
        int coverGeneration;
        Runnable afterFirstFrame;
        Boolean pendingTarget;
        float position;

        DrawerSlide(boolean fromOpen) {
            this.fromOpen = fromOpen;
            home = !fromOpen;
            position = fromOpen ? 1f : 0f;
        }

        void start() {
            if (fromOpen) endStatusPeek("closing drawer");
            if (!fromOpen) {
                closeItemMenu();
                mHomeRecovery.stop("drawer swipe");
                blockStarts();
                if (!DrawerOverlayRule.panesUnderOverlay(pinned)) removePanesForDrawer();
                else CanbusService.hideStatsForDrawer(true);
                helpers.setForegroundAppOpened(false);
                helpers.setInAllApps(true);
                helpers.setInWidgets(false);
                helpers.setInOverviewMode(false);
                helpers.setListOpen(false);
                drawer.reset();
                // Transition preparation already refreshes the tabs and vertical list. Avoid
                // invalidating the hidden pager as well on the first move of every swipe.
                if (mAppsCustomizeContent == null || mAppsCustomizeContent.pagerShown()
                        || mAppsCustomizeContent.getContentType() != AppsCustomizePagedView.ContentType.Applications) {
                    drawer.setContentTypeImmediate(AppsCustomizePagedView.ContentType.Applications);
                }
                mState = State.APPS_CUSTOMIZE;
                mUserPresent = false;
                updateRunning();
            }
            generation = DrawerPipGate.generation();
            if (!fromOpen) drawer.clearHandoff();
            drawer.setDrawnElsewhere(false);
            DrawerPosition.finish(drawer, true);
            DrawerPosition.apply(drawer, position, travel);
            dispatchOnLauncherTransitionPrepare(drawer, true, fromOpen);
            dispatchOnLauncherTransitionStart(drawer, true, fromOpen);
            if (!fromOpen) drawer.requestFocus();
            preparing = true;
            if (getWindow().getDecorView().isHardwareAccelerated()) {
                if (mDrawerOverlay == null) mDrawerOverlay = new DrawerOverlay(Launcher.this);
                DrawerWallpaper.Backdrop backdrop = fromOpen ? mDrawerWallpaper.staticBackdrop() : null;
                if (mDrawerOverlay.show(drawer, drawer::drawForOverlay, backdrop != null ? backdrop : drawerBackdrop(),
                        this::shown, this::failed)) {
                    move(position);
                    return;
                }
            }
            failed();
        }

        void blockStarts() {
            DrawerPipGate.opening();
            mPipStarter.cancelPendingInit();
            mPipStarter.cancelPipWatchdog();
        }

        void move(float open) {
            if (open >= 1f && position < 1f) endStatusPeek("drawer at top");
            position = open;
            if (preparing || carried) {
                // A close must cover the old, stationary icons before revealing the workspace.
                // Keep tracking the finger so the first frame after the handoff catches up.
                float displayed = fromOpen && preparing ? 1f : open;
                // The non-touchable overlay draws the icons. Keep the actual list under the
                // same screen coordinates so the next DOWN can reach it before handoff.
                if (carried) drawer.setTranslationY((1f - displayed) * travel);
                mDrawerOverlay.follow((1f - displayed) * travel, DrawerOverlayRule.sheetAlpha(displayed),
                        DrawerOverlayRule.shade(displayed, true));
            } else {
                DrawerPosition.apply(drawer, open, travel);
                drawer.setAlpha(DrawerOverlayRule.sheetAlpha(open));
            }
        }

        void shown() {
            if (mDrawerSlide != this) return;
            preparing = false;
            carried = true;
            drawer.setDrawnElsewhere(true);
            drawer.clearHandoff();
            if (!fromOpen && !pinned) {
                coveredPanes = getWindowHost();
                if (coveredPanes != null) coveredPanes.setDrawerAbove(true);
            }
            if (fromOpen) {
                bringHome(true);
                Log.d(TAG, "Workspace behind drawer, pinned=" + pinned + ", panels requested=" + panesBack);
            }
            move(position);
            resumeSlide();
        }

        void releasePaneTouches() {
            if (coveredPanes != null) coveredPanes.setDrawerAbove(false);
            coveredPanes = null;
        }

        void failed() {
            if (mDrawerSlide != this) return;
            releasePaneTouches();
            drawer.clearHandoff();
            preparing = false;
            carried = false;
            drawer.setDrawnElsewhere(false);
            if (fromOpen) bringHome(false);
            else hideHome();
            move(position);
            resumeSlide();
        }

        void resumeSlide() {
            Runnable settle = afterFirstFrame;
            afterFirstFrame = null;
            if (settle != null) settle.run();
            else if (pendingTarget != null) finish(pendingTarget);
        }

        void bringHome(boolean underOverlay) {
            if (!home) {
                home = true;
                drawer.revealWorkspace();
                mWorkspace.setVisibility(View.VISIBLE);
                mWorkspace.setAlpha(1f);
                mWorkspace.getChangeStateAnimation(Workspace.State.NORMAL, false);
                dispatchOnLauncherTransitionPrepare(mWorkspace, false, true);
                dispatchOnLauncherTransitionStart(mWorkspace, false, true);
                dispatchOnLauncherTransitionEnd(mWorkspace, false, true);
                showHotseat(false, true);
                mWorkspace.updateEdgeHandle("drawer leaving", 0L);
            }
            if (underOverlay && DrawerOverlayRule.panesUnderOverlay(pinned) && !panesBack) {
                panesBack = true;
                onDrawerGone(Workspace.State.NORMAL, generation, true);
            }
        }

        void hideHome() {
            if (!home) return;
            home = false;
            hideHotseat(false);
            mWorkspace.getChangeStateAnimation(Workspace.State.SMALL, false);
            dispatchOnLauncherTransitionPrepare(mWorkspace, false, false);
            dispatchOnLauncherTransitionStart(mWorkspace, false, false);
            dispatchOnLauncherTransitionEnd(mWorkspace, false, false);
            removePanesForDrawer();
            SysCalls.sendBroadcast(Launcher.this, new Intent(Keys.ALL_APPS));
            mWorkspace.updateEdgeHandle("drawer in", 0L);
        }

        void finish(boolean open) {
            pendingTarget = open;
            if (preparing && (fromOpen || open)) return;
            if (open && carried) {
                int cover = ++coverGeneration;
                mDrawerOverlay.whenCovered(() -> {
                    WindowHost host = home && !pinned ? getWindowHost() : null;
                    if (host == null) {
                        complete(true);
                        return;
                    }
                    host.prepareDrawerDismissal(() -> {
                        if (mDrawerSlide != this || cover != coverGeneration
                                || !Boolean.TRUE.equals(pendingTarget)) return false;
                        complete(true);
                        return true;
                    });
                });
            } else {
                complete(open);
            }
        }

        void interrupt(boolean restoreOrigin) {
            if (restoreOrigin) {
                complete(fromOpen || takenDown);
            } else {
                releasePaneTouches();
                // A normal Launcher transition (Back, Home or drag) now owns the state and the PiP gate.
                mDrawerSlide = null;
                drawer.setDrawnElsewhere(false);
                DrawerPosition.finish(drawer, true);
            }
        }

        void complete(boolean open) {
            if (mDrawerSlide != this) return;
            DrawerPosition.finish(drawer, open);
            drawer.setDrawnElsewhere(false);
            if (open) {
                if (!fromOpen) endStatusPeek("drawer opened");
                // Invalidate queued starts before any panel can rise above the final drawer.
                if (panesBack) blockStarts();
                helpers.setInAllApps(true);
                hideHome();
                if (mSearchDropTargetBar != null) mSearchDropTargetBar.hideSearchBar(false);
            } else {
                helpers.setInAllApps(false);
                mState = State.WORKSPACE;
                bringHome(false);
                if (!panesBack) {
                    onDrawerGone(Workspace.State.NORMAL, generation);
                } else if (!mPaused) {
                    // The panes started under the moving sheet. Only now is the drawer GONE.
                    CanbusService.onDrawerClosed();
                    // A long hold can outlast the first watchdog while the drawer still owns focus.
                    mPipStarter.schedulePipWatchdog(PipStartRule.START_AFTER_DRAWER);
                }
                if (mSearchDropTargetBar != null) mSearchDropTargetBar.showSearchBar(false);
                if (mAllAppsButton != null) mAllAppsButton.requestFocus();
                mUserPresent = true;
                updateRunning();
                updateWallpaperVisibility(true);
            }
            releasePaneTouches();
            dispatchOnLauncherTransitionEnd(drawer, true, !open);
            mDrawerSlide = null;
            mWorkspace.updateEdgeHandle("drawer settled", 0L);
            if (mDrawerOverlay != null) {
                if (open && carried) mDrawerOverlay.releaseAfter(drawer);
                else mDrawerOverlay.releaseNow();
            }
            if (open != fromOpen) getWindow().getDecorView()
                    .sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);
            Log.d(TAG, "Drawer settled open=" + open + " y=" + drawer.getTranslationY()
                    + " alpha=" + drawer.getAlpha() + " visible=" + drawer.getVisibility()
                    + " content=" + drawer.getContent().getVisibility());
        }
    }

    void closeItemMenu() {
        if (mItemMenu != null) {
            mItemMenu.close();
        }
    }

    /**
     * A touch went down on the launcher's window: closes the item menu. True when the touch closed it, here or as a
     * touch outside its window, so that it does nothing else.
     */
    boolean closeItemMenuForTouch(long downTime) {
        if (mItemMenu == null) {
            return false;
        }
        boolean closes = mItemMenu.isShowing() || mItemMenu.closedByTouch(downTime);
        mItemMenu.close();
        return closes;
    }

    /** The view whose item menu the touch that went down at this time closes or closed; null for none. */
    View itemMenuItemForTouch(long downTime) {
        return mItemMenu != null ? mItemMenu.anchorForTouch(downTime) : null;
    }

    /**
     * A finger went down on a window the DragLayer does not see: a bar's own window or the edge handle. Closes the item
     * menu, and puts a widget's resize frame away when the finger is outside its area (ResizeFrameTouch). True when it
     * closed either (the menu here or as a touch outside the menu's window): a single tap of that touch then does
     * nothing else on the window, anything else goes on (OutsideTap, the owner, 2026-12-19).
     */
    boolean touchDownOutsideHome(long downTime, float rawX, float rawY) {
        boolean closed = closeItemMenuForTouch(downTime);
        DragLayer dragLayer = mDragLayer;
        if (dragLayer != null && dragLayer.hasResizeFrames() && !dragLayer.isOnResizeFrame(rawX, rawY)) {
            closed |= dragLayer.clearResizeFrames("a touch on a bar");
        }
        return closed;
    }

    /** {@link #touchDownOutsideHome} of the launcher that is there; false without one. */
    static boolean touchDownOutsideHomeNow(long downTime, float rawX, float rawY) {
        Launcher launcher = getLauncher();
        return launcher != null && launcher.touchDownOutsideHome(downTime, rawX, rawY);
    }

    /**
     * Whether a finger down on a bar's window lies in a widget's resize frame: the bar then hands the gesture to the
     * launcher's window, where the frame is (ResizeFrameTouch).
     */
    static boolean isOnWidgetFrameNow(float rawX, float rawY) {
        Launcher launcher = getLauncher();
        DragLayer dragLayer = launcher != null ? launcher.mDragLayer : null;
        return dragLayer != null && dragLayer.isOnResizeFrame(rawX, rawY);
    }

    /** The finger of the menu's long press moved on: the menu goes, the item is dragged as before. */
    void dragFromItemMenu() {
        if (mItemMenu != null && mItemMenu.isFromFolder()) {
            // An icon of an open folder: it is dragged as a long press alone dragged it before
            View icon = mItemMenu.anchor();
            closeItemMenu();
            Folder folder = icon != null ? Folder.containing(icon) : null;
            if (folder != null && icon.getParent() != null && !mDragController.isDragging()) {
                folder.startDragFromMenu(icon);
            }
            return;
        }
        if (mItemMenu != null && mItemMenu.isFromDrawer()) {
            View icon = mItemMenu.anchor();
            closeItemMenu();
            if (icon != null && icon.getParent() != null && mState == State.APPS_CUSTOMIZE
                    && !mDragController.isDragging() && mAppsCustomizeContent != null) {
                mAppsCustomizeContent.beginDraggingFromMenu(icon);
            }
            return;
        }
        CellLayout.CellInfo info = mItemMenu != null ? mItemMenu.cellInfo() : null;
        closeItemMenu();
        if (info == null || info.cell == null || info.cell.getParent() == null) {
            return;
        }
        if (mState != State.WORKSPACE || mDragController.isDragging() || mWorkspace.isInOverviewMode()) {
            return;
        }
        mWorkspace.startDrag(info);
        hideHotseat(true, true);
    }

    /** The finger of the menu's long press was lifted where it went down: the menu stays. */
    void onItemMenuGestureKept() {
        if (mItemMenu != null) {
            mItemMenu.onGestureKept();
        }
    }

    /**
     * Whether an app has widgets or shortcuts to add, for the item menu's Widgets; null while the list of widgets is not
     * loaded, which is then started.
     */
    Boolean offersWidgets(String packageName) {
        if (mAppsCustomizeContent == null) {
            return null;
        }
        Boolean offers = mAppsCustomizeContent.offersWidgets(packageName);
        if (offers == null) {
            startWidgetSort("item menu");
        }
        return offers;
    }

    /** "Widgets" of the item menu: the widget picker of the widget button, with the app's row open at its top. */
    void showWidgetsFor(String packageName) {
        showAllApps(true, AppsCustomizePagedView.ContentType.Widgets, true);
        if (mAppsCustomizeContent != null && mState == State.APPS_CUSTOMIZE) {
            mAppsCustomizeContent.openWidgetsOf(packageName);
        }
    }

    /**
     * A notification of the item menu was tapped: the dialog with all of the app's notifications, under the app's name
     * (the drawer's, else the item's, else the package's).
     */
    void showNotificationsOf(String packageName, CharSequence itemTitle) {
        closeNotificationsDialog();
        CharSequence title = mAppsCustomizeContent != null ? mAppsCustomizeContent.appTitle(packageName) : null;
        if (title == null) {
            title = itemTitle != null && itemTitle.length() > 0 ? itemTitle : packageName;
        }
        NotificationsDialog dialog = new NotificationsDialog(this, packageName);
        if (dialog.show(title)) {
            endStatusPeek("notifications");
            mNotificationsDialog = dialog;
            // The open folder stays. Its overlay window (over the other windows) would cover the dialog, so it
            // gives way while the dialog is shown
            Folder openFolder = mWorkspace != null ? mWorkspace.getOpenFolder() : null;
            if (openFolder != null) {
                final NotificationsDialog shown = dialog;
                openFolder.yieldOverlayTo(new FolderOverlayWindow.Condition() {
                    @Override
                    public boolean holds() {
                        return mNotificationsDialog == shown && shown.isShowing();
                    }
                });
            }
        }
    }

    /** The name of an app as the drawer shows it, else its label, else the package's name. */
    CharSequence appNameOf(String packageName) {
        CharSequence title = mAppsCustomizeContent != null ? mAppsCustomizeContent.appTitle(packageName) : null;
        if (title == null || title.length() == 0) {
            try {
                android.content.pm.PackageManager pm = getPackageManager();
                title = pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0));
            } catch (android.content.pm.PackageManager.NameNotFoundException e) {
                title = packageName;
            }
        }
        return title;
    }

    boolean isNotificationsDialogShowing() {
        return mNotificationsDialog != null && mNotificationsDialog.isShowing();
    }

    void closeNotificationsDialog() {
        NotificationsDialog dialog = mNotificationsDialog;
        mNotificationsDialog = null;
        if (dialog != null) {
            dialog.close();
        }
    }

    /** The launcher's window has a new size: the menu goes, the dialog is placed again. */
    void onHomeSizeChanged() {
        refreshStatusBarSurface("home size");
        interruptDrawer(true);
        prepareDrawerWallpaper(false);
        closeItemMenu();
        if (mNotificationsDialog != null) {
            if (mNotificationsDialog.isShowing()) {
                mNotificationsDialog.relayout();
            } else {
                mNotificationsDialog = null;
            }
        }
    }

    /** "Remove" of the item menu: the item leaves the home screen as it does when dropped on Remove. */
    void removeFromItemMenu(View cell, ItemInfo item) {
        if (cell.getParent() == null || cell.getTag() != item) {
            return;
        }
        Folder folder = Folder.containing(cell);
        if (folder != null && item instanceof ShortcutInfo) {
            // An icon of an open folder: out of the folder, out of the database, as when it is dropped on Remove
            folder.removeItemFromMenu(cell, (ShortcutInfo) item);
            return;
        }
        removeHomeItem(item);
        mWorkspace.removeHomeItemView(cell, "Launcher, item menu Remove");
    }

    /**
     * Takes an item of the home screen or of a folder out of the model and the database: a shortcut, a folder with its
     * contents, or a widget with its id (deleted on a thread, with what the launcher keeps for it). The app is not
     * uninstalled. Used by the Remove drop target and by the item menu.
     */
    void removeHomeItem(ItemInfo item) {
        if (item instanceof ShortcutInfo) {
            LauncherModel.deleteItemFromDatabase(this, item);
        } else if (item instanceof FolderInfo) {
            FolderInfo folderInfo = (FolderInfo) item;
            removeFolder(folderInfo);
            LauncherModel.deleteFolderContentsFromDatabase(this, folderInfo);
        } else if (item instanceof LauncherAppWidgetInfo) {
            LauncherAppWidgetInfo widget = (LauncherAppWidgetInfo) item;
            removeAppWidget(widget);
            LauncherModel.deleteItemFromDatabase(this, widget);
            deleteAppWidgetIdAsync(widget.appWidgetId);
        }
    }

    Hotseat getHotseat() {
        return mHotseat;
    }

    View getOverviewPanel() {
        return mOverviewPanel;
    }

    public static Launcher getLauncher() {
        return mLauncher;
    }

    /** Main thread, after the VD service was requested on its worker. */
    public void onVdHostStarting() {
        if (mColdPip != null) {
            mColdPip.hostStarting();
            return;
        }
        mStartupShortcuts.releaseSplash();
        if (!LauncherApplication.isFytDevice()) mPipStarter.onVdHostStarting();
    }

    public WindowHost getWindowHost() {
        return mWindowHost;
    }

    public void setWindowHost(WindowHost host) {
        mWindowHost = host;
    }

    SearchDropTargetBar getSearchBar() {
        return mSearchDropTargetBar;
    }

    CellLayout getCellLayout(long container, long screenId) {
        if (container != -101) {
            return mWorkspace.getScreenWithId(screenId);
        }
        if (mHotseat != null) {
        }
        return null;
    }

    public Workspace getWorkspace() {
        return mWorkspace;
    }

    public boolean isAllAppsVisible() {
        return mState == State.APPS_CUSTOMIZE || mOnResumeState == State.APPS_CUSTOMIZE;
    }

    public boolean isReturningHomeFromAllApps() {
        return mHomeFromAllAppsPending;
    }

    
    public void setPivotsForZoom(View view, float scaleFactor) {
        view.setPivotX(view.getWidth() / 2.0f);
        view.setPivotY(view.getHeight() / 2.0f);
    }

    private void setWorkspaceBackground(boolean workspace) {
    }

    public void updateWallpaperVisibility(boolean visible) {
        int wpflags = visible ? WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER : 0;
        int curflags = getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER;
        if (wpflags != curflags) {
            getWindow().setFlags(wpflags, WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        }
        setWorkspaceBackground(visible);
    }

    private void dispatchOnLauncherTransitionPrepare(View v, boolean animated, boolean toWorkspace) {
        if (v instanceof LauncherTransitionable) {
            ((LauncherTransitionable) v).onLauncherTransitionPrepare(this, animated, toWorkspace);
        }
    }

    private void dispatchOnLauncherTransitionStart(View v, boolean animated, boolean toWorkspace) {
        if (v instanceof LauncherTransitionable) {
            ((LauncherTransitionable) v).onLauncherTransitionStart(this, animated, toWorkspace);
        }

        // Update the workspace transition step as well
        dispatchOnLauncherTransitionStep(v, 0f);
    }

    private void dispatchOnLauncherTransitionStep(View v, float t) {
        if (v instanceof LauncherTransitionable) {
            ((LauncherTransitionable) v).onLauncherTransitionStep(this, t);
        }
    }

    private void dispatchOnLauncherTransitionEnd(View v, boolean animated, boolean toWorkspace) {
        if (v instanceof LauncherTransitionable) {
            ((LauncherTransitionable) v).onLauncherTransitionEnd(this, animated, toWorkspace);
        }

        // Update the workspace transition step as well
        dispatchOnLauncherTransitionStep(v, 1f);
    }

    private void showAppsCustomizeHelper(boolean animated, boolean springLoaded) {
        AppsCustomizePagedView.ContentType contentType = mAppsCustomizeContent.getContentType();
        showAppsCustomizeHelper(animated, springLoaded, contentType);
    }

    private void showAppsCustomizeHelper(final boolean animated, boolean springLoaded, AppsCustomizePagedView.ContentType contentType) {
        interruptDrawer(false);
        drawerBackdrop();
        cancelStateAnimation();
        Resources res = getResources();
        int duration = res.getInteger(R.integer.config_appsCustomizeZoomInTime);
        int fadeDuration = res.getInteger(R.integer.config_appsCustomizeFadeInTime);
        final float scale = res.getInteger(R.integer.config_appsCustomizeZoomScaleFactor);
        final View fromView = mWorkspace;
        final AppsCustomizeTabHost toView = mAppsCustomizeTabHost;
        setPivotsForZoom(toView, scale);
        hideHotseat(false);
        Animator workspaceAnim = mWorkspace.getChangeStateAnimation(Workspace.State.SMALL, false);
        if (!AppsCustomizePagedView.DISABLE_ALL_APPS) {
            mAppsCustomizeTabHost.setContentTypeImmediate(contentType);
        }
        if (animated) {
            LauncherViewPropertyAnimator scaleAnim = new LauncherViewPropertyAnimator(toView);
            toView.setScaleX(scale);
            toView.setScaleY(scale);
            scaleAnim.scaleX(1.0f).scaleY(1.0f).setDuration(duration).setInterpolator(new Workspace.ZoomOutInterpolator());
            toView.setVisibility(android.view.View.VISIBLE);
            toView.setAlpha(0.0f);
            ObjectAnimator alphaAnim = LauncherAnimUtils.ofFloat(toView, "alpha", 0.0f, 1.0f).setDuration(fadeDuration);
            alphaAnim.setInterpolator(new DecelerateInterpolator(1.5f));
            alphaAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { 
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    if (animation == null) {
                        throw new RuntimeException("animation is null");
                    }
                    float t = ((Float) animation.getAnimatedValue()).floatValue();
                    dispatchOnLauncherTransitionStep(fromView, t);
                    dispatchOnLauncherTransitionStep(toView, t);
                }
            });
            mStateAnimation = LauncherAnimUtils.createAnimatorSet();
            mStateAnimation.play(scaleAnim);
            mStateAnimation.play(alphaAnim);
            mStateAnimation.addListener(new AnimatorListenerAdapter() { 
                @Override
                public void onAnimationStart(Animator animation) {
                    toView.setTranslationX(0.0f);
                    toView.setTranslationY(0.0f);
                    toView.setVisibility(android.view.View.VISIBLE);
                }

                @Override
                public void onAnimationEnd(Animator animation) {
                    dispatchOnLauncherTransitionEnd(fromView, animated, false);
                    Launcher.this.dispatchOnLauncherTransitionEnd(toView, animated, false);
                    if (Launcher.this.mSearchDropTargetBar != null) {
                        Launcher.this.mSearchDropTargetBar.hideSearchBar(false);
                    }
                }
            });
            if (workspaceAnim != null) {
                mStateAnimation.play(workspaceAnim);
            }
            boolean delayAnim = false;
            dispatchOnLauncherTransitionPrepare(fromView, animated, false);
            dispatchOnLauncherTransitionPrepare(toView, animated, false);
            if (toView.getContent().getMeasuredWidth() == 0 || mWorkspace.getMeasuredWidth() == 0 || toView.getMeasuredWidth() == 0) {
                delayAnim = true;
            }
            final AnimatorSet stateAnimation = mStateAnimation;
            final Runnable startAnimRunnable = new Runnable() { 
                @Override
                public void run() {
                    if (Launcher.this.mStateAnimation == stateAnimation) {
                        Launcher.this.setPivotsForZoom(toView, scale);
                        Launcher.this.dispatchOnLauncherTransitionStart(fromView, animated, false);
                        Launcher.this.dispatchOnLauncherTransitionStart(toView, animated, false);
                        LauncherAnimUtils.startAnimationAfterNextDraw(Launcher.this.mStateAnimation, toView);
                    }
                }
            };
            if (delayAnim) {
                NextViewPass.layout(toView, startAnimRunnable);
            } else {
                startAnimRunnable.run();
            }
        } else {
            toView.setTranslationX(0.0f);
            toView.setTranslationY(0.0f);
            toView.setScaleX(1.0f);
            toView.setScaleY(1.0f);
            toView.setAlpha(1.0f);
            toView.setVisibility(android.view.View.VISIBLE);
            if (!springLoaded && !LauncherAppState.getInstance().isScreenLarge() && mSearchDropTargetBar != null) {
                mSearchDropTargetBar.hideSearchBar(false);
            }
            dispatchOnLauncherTransitionPrepare(fromView, animated, false);
            dispatchOnLauncherTransitionStart(fromView, animated, false);
            dispatchOnLauncherTransitionEnd(fromView, animated, false);
            dispatchOnLauncherTransitionPrepare(toView, animated, false);
            dispatchOnLauncherTransitionStart(toView, animated, false);
            dispatchOnLauncherTransitionEnd(toView, animated, false);
        }
        if (contentType == AppsCustomizePagedView.ContentType.Widgets) {
            getOverviewPanel().setVisibility(android.view.View.VISIBLE);
        }
    }

    /**
     * The drawer is wholly gone (D-134): the panes may start again, and a close to the home screen starts them once,
     * now (PipStartRule.startsAfterDrawer). The start the close asked for itself (Back, the drawer's button, a swipe)
     * came while the drawer was still seen and was refused for it; after a swipe always, as its slide outlasts the
     * start's delay, so the panes came back only from the watchdog, 1.2 s later. A check still waiting for its delay
     * is taken back, so that this one is the start; any other start asked now is coalesced with it.
     *
     * <p>A drag out of the drawer (spring-loaded) keeps the gate shut: it ends in the drawer again (the drop failed,
     * exitSpringLoadedDragMode) or in the drawer's close to the home screen (showWorkspace), which passes here. A
     * start asked by the drop came 50 ms before the drawer was back.
     *
     * <p>A close cut by an opening (showAppsCustomizeHelper cancels the close's animation, whose end comes here after
     * the opening shut the gate) neither opens the gate nor starts the panes: {@code generation} is the gate's
     * count of openings at the start of the close (DrawerPipGate.closedSince).
     *
     * <p>The panes start only where they went for the drawer (DrawerOverlayRule.panesStartWhenDrawerGoes, D-146): an
     * opening by a swipe or the finger leaves them running under the drawer until its end, so one taken back before
     * its end opens the gate and starts nothing; the watchdog alone looks for a pane that is down for another reason.
     */
    private void onDrawerGone(Workspace.State toState, int generation) {
        onDrawerGone(toState, generation, false);
    }

    /**
     * @param underDrawer the close by a swipe or the finger brought the home screen back whole under the drawer, which
     *                    still slides away above the panes in its overlay (D-146): the panes start now. The drawer's
     *                    view is still shown, which the panes' own checks take for the drawer in front
     *                    (helpers.allAppsVisibility), so this start is forced; the gate, open now, still has the last
     *                    word, and an opening that takes the drawer back shuts it and takes the start back
     */
    private void onDrawerGone(Workspace.State toState, int generation, boolean underDrawer) {
        if (toState == Workspace.State.SPRING_LOADED) {
            return;
        }
        if (!DrawerPipGate.closedSince(generation)) {
            Log.d(TAG, "Drawer: a close cut by an opening, the panes wait");
            return;
        }
        boolean toHome = toState == Workspace.State.NORMAL;
        boolean panesWent = mDrawerPanes.takeRestart();
        if (mPaused) return; // resume owns the next start
        if (toHome && !underDrawer) CanbusService.onDrawerClosed();

        if (!DrawerOverlayRule.panesStartWhenDrawerGoes(panesWent, toHome, mHomeFromAllAppsPending)) {
            if (toHome && !panesWent && !mHomeFromAllAppsPending) {
                Log.d(TAG, "Drawer: the panes never went for it, they keep running");
                helpers.setInAllApps(false);
                // The start the close asked for itself (onWorkspaceShown) would find them up
                mPipStarter.cancelPendingInit();
                if (mColdPip != null) mColdPip.request("drawer closed", false);
                mPipStarter.schedulePipWatchdog(PipStartRule.START_AFTER_DRAWER);
            }
            return;
        }
        helpers.setInAllApps(false);
        mPipStarter.cancelPendingInit();
        if (underDrawer) {
            Log.d(TAG, "Drawer: the panes start under it, as it slides away");
        }
        mPipStarter.initPip(PipStartRule.START_AFTER_DRAWER, null, underDrawer);
        mPipStarter.schedulePipWatchdog(PipStartRule.START_AFTER_DRAWER);
    }
    
    public void hideAppsCustomizeHelper(Workspace.State toState, final boolean animatedRequested, boolean springLoaded, final Runnable onCompleteRunnable) {
        // An opening after this point cuts this close: its end then leaves the gate shut (D-134)
        final int drawerGeneration = DrawerPipGate.generation();
        interruptDrawer(false);
        cancelStateAnimation();
        Resources res = getResources();
        final boolean animated = animatedRequested;
        int duration = res.getInteger(R.integer.config_appsCustomizeZoomOutTime);
        int fadeOutDuration = res.getInteger(R.integer.config_appsCustomizeFadeOutTime);
        final float scale = res.getInteger(R.integer.config_appsCustomizeZoomScaleFactor);
        final View fromView = mAppsCustomizeTabHost;
        final Workspace workspace = mWorkspace;
        int startDelay = res.getInteger(R.integer.config_workspaceAppsCustomizeAnimationStagger);
        Animator workspaceAnim = null;
        if (toState == Workspace.State.NORMAL) {
            int stagger = res.getInteger(R.integer.config_appsCustomizeWorkspaceAnimationStagger);
            workspaceAnim = mWorkspace.getChangeStateAnimation(toState, animated, stagger, -1);
        } else if (toState == Workspace.State.SPRING_LOADED || toState == Workspace.State.OVERVIEW) {
            workspaceAnim = mWorkspace.getChangeStateAnimation(toState, animated);
        }
        setPivotsForZoom(fromView, scale);
        showHotseat(animated);
        if (animated) {
            workspace.setScaleX(scale);
            workspace.setScaleY(scale);
            LauncherViewPropertyAnimator scaleAnim = new LauncherViewPropertyAnimator(workspace);
            scaleAnim.scaleX(1.0f).scaleY(1.0f).setDuration(duration)
                    .setInterpolator(new Workspace.ZoomOutInterpolator());
            ValueAnimator alphaAnim = LauncherAnimUtils.ofFloat(workspace, "alpha", 0f, 1f)
                    .setDuration(fadeOutDuration);
            workspace.setAlpha(0f);
            alphaAnim.setInterpolator(new DecelerateInterpolator(1.5f));
            alphaAnim.addUpdateListener(animation -> {
                float t = (float) animation.getAnimatedValue();
                dispatchOnLauncherTransitionStep(fromView, t);
                dispatchOnLauncherTransitionStep(workspace, t);
            });
            dispatchOnLauncherTransitionPrepare(fromView, animated, true);
            dispatchOnLauncherTransitionPrepare(workspace, animated, true);
            mStateAnimation = LauncherAnimUtils.createAnimatorSet();
            mStateAnimation.play(scaleAnim).after(startDelay);
            mStateAnimation.play(alphaAnim).after(startDelay);
            mStateAnimation.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationStart(Animator animation) {
                    fromView.setVisibility(View.GONE);
                    onDrawerGone(toState, drawerGeneration);
                    workspace.setTranslationX(0f);
                    workspace.setTranslationY(0f);
                }
            });
            dispatchOnLauncherTransitionEnd(fromView, animated, true);
            dispatchOnLauncherTransitionEnd(workspace, animated, true);
            if (mSearchDropTargetBar != null) {
                mSearchDropTargetBar.showSearchBar(false);
            }
            if (workspaceAnim != null) {
                mStateAnimation.play(workspaceAnim);
            }
            boolean delayAnim = false;
            if (workspace.getContent().getMeasuredWidth() == 0 || mWorkspace.getMeasuredWidth() == 0 || workspace.getMeasuredWidth() == 0) {
                delayAnim = true;
            }
            final AnimatorSet stateAnimation = mStateAnimation;
            final Runnable startAnimRunnable = () -> {
                if (this.mStateAnimation == stateAnimation) {
                    this.setPivotsForZoom(workspace, scale);
                    this.dispatchOnLauncherTransitionStart(fromView, animated, true);
                    this.dispatchOnLauncherTransitionStart(workspace, animated, true);
                    LauncherAnimUtils.startAnimationAfterNextDraw(this.mStateAnimation, workspace);
                }
            };
            if (delayAnim) {
                NextViewPass.layout(workspace, startAnimRunnable);
                return;
            } else {
                startAnimRunnable.run();
                return;
            }
        }
        fromView.setVisibility(android.view.View.GONE);
        onDrawerGone(toState, drawerGeneration);   // wholly gone (D-134)
        dispatchOnLauncherTransitionPrepare(fromView, animated, true);
        dispatchOnLauncherTransitionStart(fromView, animated, true);
        dispatchOnLauncherTransitionEnd(fromView, animated, true);
        dispatchOnLauncherTransitionPrepare(workspace, animated, true);
        dispatchOnLauncherTransitionStart(workspace, animated, true);
        dispatchOnLauncherTransitionEnd(workspace, animated, true);
    }

    @Override
    public void onTrimMemory(int level) {
        if (mLockedBoot) {
            super.onTrimMemory(level);
            return;
        }
        super.onTrimMemory(level);
        // The widget previews the drawer keeps, by PreviewCachePolicy's levels
        if (mAppsCustomizeContent != null) {
            mAppsCustomizeContent.trimPreviews(level);
        }
        if (level >= 60) {
            mDrawerWallpaper.clear();
            mAppsCustomizeTabHost.onTrimMemory();
        }
    }

    public void showWorkspace(boolean animated) {
        showWorkspace(animated, null);
        showHotseat(true, true);
        updateWallpaperVisibility(true);
    }

    protected void showWorkspace() {
        showWorkspace(true);
    }

    void showWorkspace(boolean animated, Runnable onCompleteRunnable) {
        if (mAppsCustomizeContent != null) mAppsCustomizeContent.dismissDrawerFolder();
        endStatusPeek("workspace");
        if (mWorkspace.isInOverviewMode()) {
            mWorkspace.exitOverviewMode(animated);
        }
        showHotseat(animated);
        LauncherApplication.sApp.getResources().getBoolean(R.bool.apps_hotseat_hide);
        if (mState != State.WORKSPACE) {
            boolean wasInSpringLoadedMode = mState != State.WORKSPACE;
            mWorkspace.setVisibility(android.view.View.VISIBLE);
            hideAppsCustomizeHelper(Workspace.State.NORMAL, false, false, onCompleteRunnable);

            // Show the search bar (only animate if we were showing the drop target bar in spring
            // loaded mode)
            if (mSearchDropTargetBar != null) {
                mSearchDropTargetBar.showSearchBar(animated && wasInSpringLoadedMode);
            }

            // Set focus to the AppsCustomize button
            if (mAllAppsButton != null) {
                mAllAppsButton.requestFocus();
            }
        }

        // Change the state *after* we've called all the transition code
        mState = State.WORKSPACE;
        mWorkspace.updateEdgeHandle("showWorkspace");

        // Resume the auto-advance of widgets
        mUserPresent = true;
        updateRunning();

        // Send an accessibility event to announce the context change
        getWindow().getDecorView()
                .sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);

        onWorkspaceShown(animated);
    }

    void showOverviewMode(boolean animated) {
        endStatusPeek("overview");
        closeItemMenu();
        mWorkspace.setVisibility(android.view.View.VISIBLE);
        hideAppsCustomizeHelper(Workspace.State.OVERVIEW, false, false, null);
        mState = State.WORKSPACE;
        mWorkspace.updateEdgeHandle("showOverviewMode");
        onWorkspaceShown(animated);
    }

    public void onWorkspaceShown(boolean animated) {
        if (mHomeFromAllAppsPending) {
            return;                      // PiP will start from scheduleFastHomeDeferredPip()
        }
        if (((!onResumePip || onBackPip) && !isRecreateActive) || helpers.isInWidgets()) {
            helpers.setInWidgets(false);
            onWorkspacePip = mPipStarter.initPip("onWorkspaceShown()", null, false);
            mPipStarter.schedulePipWatchdog("onWorkspaceShown");
        }
    }

    void showAllApps(boolean animated, AppsCustomizePagedView.ContentType contentType, boolean resetPageToZero) {
        endStatusPeek("apps or widgets");
        closeItemMenu();
        clearWidgetFramesForDrawer();
        if (contentType == AppsCustomizePagedView.ContentType.Widgets) {
            startWidgetSort("widget picker opened");
        }
        mHomeRecovery.stop("showAllApps:" + contentType);
        if (mState == State.WORKSPACE) {
            // Button, widgets and restored state. DrawerSlide owns gesture transitions.
            DrawerPipGate.opening();
            mPipStarter.cancelPendingInit();
            mPipStarter.cancelPipWatchdog();
            removePanesForDrawer();
            helpers.setForegroundAppOpened(false);
            if (contentType == AppsCustomizePagedView.ContentType.Applications) {
                helpers.setInAllApps(true);
                helpers.setInWidgets(false);
            } else {
                helpers.setInAllApps(false);
            }
            if (contentType == AppsCustomizePagedView.ContentType.Widgets) {
                helpers.setInWidgets(true);
                helpers.setInAllApps(false);
            } else {
                helpers.setInWidgets(false);
            }
            helpers.setInOverviewMode(false);
            helpers.setListOpen(false);
            SysCalls.sendBroadcast(this, new Intent(Keys.ALL_APPS));
            if (resetPageToZero) {
                mAppsCustomizeTabHost.reset();
            }
            hideHotseat(false);
            LauncherApplication.sApp.getResources().getBoolean(R.bool.apps_hotseat_hide);
            showAppsCustomizeHelper(animated, true, contentType);
            mAppsCustomizeTabHost.requestFocus();
            mState = State.APPS_CUSTOMIZE;
            mWorkspace.updateEdgeHandle("showAllApps", 0L);
            mUserPresent = false;
            updateRunning();
            closeFolder();

            // Send an accessibility event to announce the context change
            getWindow().getDecorView()
                    .sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);
        }
    }

    void enterSpringLoadedDragMode() {
        if (isAllAppsVisible()) {
            hideAppsCustomizeHelper(Workspace.State.SPRING_LOADED, false, true, null);
            mState = State.APPS_CUSTOMIZE_SPRING_LOADED;
            showHotseat(true);
        }
    }

    void exitSpringLoadedDragModeDelayed(final boolean successfulDrop, boolean extendedDelay, final Runnable onCompleteRunnable) {
        if (successfulDrop) {
            // The tray is not coming back, and the item is on the workspace now. Left set until the
            // delayed showWorkspace() below, isInWidgets() made every openPip() of the drop
            // (animateWidgetDrop, onResume after a configure activity) give up, and the panes
            // came back only through the PiP watchdog, ~1.7 s later.
            helpers.setInWidgets(false);
            helpers.setInAllApps(false);
        }
        if (mState == State.APPS_CUSTOMIZE_SPRING_LOADED) {
            mHandler.postDelayed(new Runnable() { 
                @Override
                public void run() {
                    if (successfulDrop) {
                        if (Launcher.this.mAppsCustomizeTabHost != null) {
                            Launcher.this.mAppsCustomizeTabHost.setVisibility(android.view.View.GONE);
                        }
                        Launcher.this.showWorkspace(true, onCompleteRunnable);
                        Launcher.this.showHotseat(true, true);
                        return;
                    }
                    Launcher.this.exitSpringLoadedDragMode();
                }
            }, extendedDelay ? EXIT_SPRINGLOADED_MODE_LONG_TIMEOUT : 300);
        }
        if (!onResumePip) {
            helpers.setInAllApps(false);
            mPipStarter.initPip("exitSpringLoadedDragModeDelayed()", null, false);
        }
    }

    void exitSpringLoadedDragMode() {
        if (mState == State.APPS_CUSTOMIZE_SPRING_LOADED) {
            showAppsCustomizeHelper(false, true);
            mState = State.APPS_CUSTOMIZE;
        }
    }

    void showHotseat(boolean animated) {
        showHotseat(animated, false);
    }

    public void showHotseat(boolean animated, boolean hide) {
        if (mWorkspace != null && mWorkspace.isDrawerLeaving()) {
            // The drawer slides away (a swipe down): the hotseat comes back with it (revealHomeWithDrawer, D-133)
            mHotseat.setVisibility(android.view.View.VISIBLE);
            return;
        }
        if (LauncherApplication.sApp.getResources().getBoolean(R.bool.apps_hotseat_hide) || hide) {
            if (!LauncherAppState.getInstance().isScreenLarge()) {
                if (animated) {
                    int duration = 0;
                    if (mSearchDropTargetBar != null) {
                        duration = mSearchDropTargetBar.getTransitionInDuration();
                    }
                    mHotseat.animate().alpha(1.0f).setDuration(duration);
                    mHotseat.setVisibility(android.view.View.VISIBLE);
                } else {
                    mHotseat.setAlpha(1.0f);
                }
            }
            if (mHotseat.getAlpha() != 1.0f || mHotseat.getVisibility() != android.view.View.VISIBLE) {
                mHotseat.setAlpha(1.0f);
                mHotseat.setVisibility(android.view.View.VISIBLE);
            }
            mHotseat.clearAnimation();
            mHotseat.requestLayout();
            mHotseat.invalidate();
        }
    }

    void hideHotseat(boolean animated) {
        hideHotseat(animated, false);
    }

    void hideHotseat(boolean animated, boolean hide) {
        if (LauncherApplication.sApp.getResources().getBoolean(R.bool.apps_hotseat_hide) || hide) {
            if (!LauncherAppState.getInstance().isScreenLarge()) {
                if (animated) {
                    if (mHotseat.getAlpha() != 0.0f) {
                        int duration = 0;
                        if (mSearchDropTargetBar != null) {
                            duration = mSearchDropTargetBar.getTransitionOutDuration();
                        }
                        mHotseat.animate().alpha(0.0f).setDuration(duration);
                    }
                    mHotseat.setVisibility(android.view.View.GONE);
                } else {
                    mHotseat.setAlpha(0.0f);
                }
            }
            mHotseat.setVisibility(android.view.View.GONE);
        }
    }

    void addExternalItemToScreen(ItemInfo itemInfo, CellLayout layout) {
        if (!mWorkspace.addExternalItemToScreen(itemInfo, layout)) {
            showOutOfSpaceMessage(isHotseatLayout(layout));
        }
    }

    private int getCurrentOrientationIndexForGlobalIcons() {
        switch (getResources().getConfiguration().orientation) {
            case Configuration.ORIENTATION_LANDSCAPE:
                return 1;
            default:
                return 0;
        }
    }

    private Drawable getExternalPackageToolbarIcon(ComponentName activityName, String resourceName) {
        int iconResId;
        try {
            PackageManager packageManager = getPackageManager();
            Bundle metaData = packageManager.getActivityInfo(activityName, 128).metaData;
            if (metaData != null && (iconResId = metaData.getInt(resourceName)) != 0) {
                return ContextCompat.getDrawable(getApplicationContext(), iconResId);
            }
        } catch (PackageManager.NameNotFoundException e) {
            Log.w(TAG, "Failed to load toolbar icon; " + activityName.flattenToShortString() + " not found", e);
        } catch (Resources.NotFoundException nfe) {
            Log.w(TAG, "Failed to load toolbar icon from " + activityName.flattenToShortString(), nfe);
        }
        return null;
    }

    private Drawable.ConstantState updateTextButtonWithIconFromExternalActivity(int buttonId, ComponentName activityName, int fallbackDrawableId, String toolBaresourceName) {
        Drawable toolbarIcon = getExternalPackageToolbarIcon(activityName, toolBaresourceName);
        Resources r = getResources();
        int w = r.getDimensionPixelSize(R.dimen.toolbar_external_icon_width);
        int h = r.getDimensionPixelSize(R.dimen.toolbar_external_icon_height);
        TextView button = (TextView) findViewById(buttonId);
        if (toolbarIcon == null) {
            Drawable toolbarIcon2 = ContextCompat.getDrawable(getApplicationContext(), fallbackDrawableId);
            toolbarIcon2.setBounds(0, 0, w, h);
            if (button == null) {
                return null;
            }
            button.setCompoundDrawables(toolbarIcon2, null, null, null);
            return null;
        }
        toolbarIcon.setBounds(0, 0, w, h);
        if (button != null) {
            button.setCompoundDrawables(toolbarIcon, null, null, null);
        }
        return toolbarIcon.getConstantState();
    }

    private Drawable.ConstantState updateButtonWithIconFromExternalActivity(int buttonId, ComponentName activityName, int fallbackDrawableId, String toolBaresourceName) {
        ImageView button = (ImageView) findViewById(buttonId);
        Drawable toolbarIcon = getExternalPackageToolbarIcon(activityName, toolBaresourceName);
        if (button != null) {
            if (toolbarIcon == null) {
                button.setImageResource(fallbackDrawableId);
            } else {
                button.setImageDrawable(toolbarIcon);
            }
        }
        if (toolbarIcon != null) {
            return toolbarIcon.getConstantState();
        }
        return null;
    }

    private void updateTextButtonWithDrawable(int buttonId, Drawable d) {
        TextView button = (TextView) findViewById(buttonId);
        button.setCompoundDrawables(d, null, null, null);
    }

    private void updateButtonWithDrawable(int buttonId, Drawable.ConstantState d) {
        ImageView button = (ImageView) findViewById(buttonId);
        button.setImageDrawable(d.newDrawable(getResources()));
    }

    private void invalidatePressedFocusedStates(View container, View button) {
        if (container instanceof HolographicLinearLayout) {
            HolographicLinearLayout layout = (HolographicLinearLayout) container;
            layout.invalidatePressedFocusedStates();
        } else if (button instanceof HolographicImageView) {
            HolographicImageView view = (HolographicImageView) button;
            view.invalidatePressedFocusedStates();
        }
    }

    public View getQsbBar() {
        if (mQsbBar == null) {
            mQsbBar = mInflater.inflate(R.layout.search_bar, (ViewGroup) mSearchDropTargetBar, false);
            if (mSearchDropTargetBar != null) {
                mSearchDropTargetBar.addView(mQsbBar);
            }
        }
        return mQsbBar;
    }

    protected boolean updateGlobalSearchIcon() {
        View searchButtonContainer = findViewById(R.id.search_button_container);
        ImageView searchButton = (ImageView) findViewById(R.id.search_button);
        View voiceButtonContainer = findViewById(R.id.voice_button_container);
        View voiceButton = findViewById(R.id.voice_button);
        // The search bar is always hidden in this launcher. A getGlobalSearchActivity() call stood
        // here and threw its result away; SearchManager lives in system_server, and at boot that
        // one call held onCreate() for eleven seconds (capture 23:16).
        if (searchButtonContainer != null) {
            searchButtonContainer.setVisibility(View.GONE);
        }
        if (voiceButtonContainer != null) {
            voiceButtonContainer.setVisibility(android.view.View.GONE);
        }
        if (searchButton != null) {
            searchButton.setVisibility(android.view.View.GONE);
        }
        if (voiceButton != null) {
            voiceButton.setVisibility(android.view.View.GONE);
        }
        updateVoiceButtonProxyVisible(false);
        return false;
    }

    protected void updateGlobalSearchIcon(Drawable.ConstantState d) {
        View searchButtonContainer = findViewById(R.id.search_button_container);
        View searchButton = (ImageView) findViewById(R.id.search_button);
        updateButtonWithDrawable(R.id.search_button, d);
        invalidatePressedFocusedStates(searchButtonContainer, searchButton);
    }

    protected boolean updateVoiceSearchIcon(boolean searchVisible) {
        View voiceButtonContainer = findViewById(R.id.voice_button_container);
        View voiceButton = findViewById(R.id.voice_button);
        // Only ever shown next to a visible search button, so without one there is nothing to look
        // up: these were three calls into system_server for an answer that was then ignored.
        ComponentName activityName = null;
        if (searchVisible) {
            SearchManager searchManager = (SearchManager) getSystemService(Context.SEARCH_SERVICE);
            ComponentName globalSearchActivity = searchManager.getGlobalSearchActivity();
            if (globalSearchActivity != null) {
                Intent intent = new Intent("android.speech.action.WEB_SEARCH");
                intent.setPackage(globalSearchActivity.getPackageName());
                activityName = intent.resolveActivity(getPackageManager());
            }
            if (activityName == null) {
                activityName = new Intent("android.speech.action.WEB_SEARCH").resolveActivity(getPackageManager());
            }
        }
        if (searchVisible && activityName != null) {
            int coi = getCurrentOrientationIndexForGlobalIcons();
            sVoiceSearchIcon[coi] = updateButtonWithIconFromExternalActivity(R.id.voice_button, activityName, R.drawable.ic_home_voice_search_holo, TOOLBAR_VOICE_SEARCH_ICON_METADATA_NAME);
            if (sVoiceSearchIcon[coi] == null) {
                sVoiceSearchIcon[coi] = updateButtonWithIconFromExternalActivity(R.id.voice_button, activityName, R.drawable.ic_home_voice_search_holo, TOOLBAR_ICON_METADATA_NAME);
            }
            if (voiceButtonContainer != null) {
                voiceButtonContainer.setVisibility(android.view.View.VISIBLE);
            }
            voiceButton.setVisibility(android.view.View.VISIBLE);
            updateVoiceButtonProxyVisible(false);
            invalidatePressedFocusedStates(voiceButtonContainer, voiceButton);
            return true;
        }
        if (voiceButtonContainer != null) {
            voiceButtonContainer.setVisibility(android.view.View.GONE);
        }
        if (voiceButton != null) {
            voiceButton.setVisibility(android.view.View.GONE);
        }
        updateVoiceButtonProxyVisible(false);
        return false;
    }

    protected void updateVoiceSearchIcon(Drawable.ConstantState d) {
        View voiceButtonContainer = findViewById(R.id.voice_button_container);
        View voiceButton = findViewById(R.id.voice_button);
        updateButtonWithDrawable(R.id.voice_button, d);
        invalidatePressedFocusedStates(voiceButtonContainer, voiceButton);
    }

    public void updateVoiceButtonProxyVisible(boolean forceDisableVoiceButtonProxy) {
        View voiceButtonProxy = findViewById(R.id.voice_button_proxy);
        if (voiceButtonProxy != null) {
            boolean visible = !forceDisableVoiceButtonProxy && mWorkspace.shouldVoiceButtonProxyBeVisible();
            voiceButtonProxy.setVisibility(visible ? android.view.View.VISIBLE : android.view.View.GONE);
            voiceButtonProxy.bringToFront();
        }
    }

    public void disableVoiceButtonProxy(boolean disabled) {
        updateVoiceButtonProxyVisible(disabled);
    }

    private void updateAppMarketIcon() {
    }

    private void updateAppMarketIcon(Drawable.ConstantState d) {
    }

    @Override
    public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event) {
        if (mLockedBoot) {
            return super.dispatchPopulateAccessibilityEvent(event);
        }
        boolean result = super.dispatchPopulateAccessibilityEvent(event);
        List<CharSequence> text = event.getText();
        text.clear();
        if (mState == State.APPS_CUSTOMIZE) {
            text.add(mAppsCustomizeTabHost.getCurrentTabView().getContentDescription());
        } else {
            text.add(getString(R.string.all_apps_home_button_label));
        }
        return result;
    }

    private class CloseSystemDialogsIntentReceiver extends BroadcastReceiver {
        private CloseSystemDialogsIntentReceiver() {
        }

        CloseSystemDialogsIntentReceiver(Launcher launcher, CloseSystemDialogsIntentReceiver closeSystemDialogsIntentReceiver) {
            this();
        }

        @Override 
        public void onReceive(Context context, Intent intent) {
            if (mLauncher != Launcher.this) return;
            Log.d(TAG, "CloseSystemDialogsIntentReceiver");
            // FYT's framework sends com.lsec.pipdie whenever the pinned PiP app dies, also when the
            // launcher has force-stopped it to start it again. That restart must not take the user
            // away from the page the PiP is shown on: its start would then be refused there (log
            // 27-10-2026 23:31: 16.804, 23.633, 32.588, each "not on page 2" later).
            if ("com.lsec.pipdie".equals(intent.getAction())) {
                // No pinned PiP to keep the focus from the launcher's window any more.
                PinnedPipFocus.release("pinned PiP app died");
            }
            boolean ownPipRestart = "com.lsec.pipdie".equals(intent.getAction())
                    && WindowUtil.pipDieFromOwnForceStop();
            String reason = intent.getStringExtra(Keys.SYSTEM_DIALOG_REASON_KEY);
            if (ownPipRestart) {
                Log.i(TAG, "com.lsec.pipdie after the launcher's own restart of the pinned PiP app,"
                        + " staying on the page");
            } else if (!SystemDialogs.movesToDefaultPage(intent.getAction(), reason, false)) {
                // The recents open from the page they were pressed on (SystemDialogs)
                Log.i(TAG, "System dialogs closed for " + reason + ": staying on page "
                        + (mWorkspace == null ? -1 : mWorkspace.getCurrentPage()));
            } else if (mWorkspace != null && !homeKeepsPage(DrawerHomeRule.Signal.DIALOGS)) {
                mWorkspace.moveToDefaultScreen(true);
            }
            // On Samsung, resolving HOME reads enterprise policy storage via Binder.
            // Keep the immediate page change above and serialize the replies on bg.
            String action = intent.getAction();
            int generation = DrawerPipGate.generation();
            HomeReceivers session = mHomeReceivers;
            bg.execute(() -> {
                Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
                android.content.pm.ResolveInfo info = getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
                boolean isHome = info != null && info.activityInfo != null
                        && getPackageName().equals(info.activityInfo.packageName);
                runOnUiThread(() -> {
                    if (mLauncher != Launcher.this || !mReceiversWanted || session != mHomeReceivers
                            || generation != DrawerPipGate.generation()) return;
                    if (!isHome || helpers.settingsOpenedBoolean()) {
                        closeSystemDialogs();
                    } else if (HomeReceivers.CLOSE_PIP.equals(action)) {
                        WindowUtil.removePip();
                    } else if ("com.lsec.pipdie".equals(action) && CarStates.mAccState == 1) {
                        mPipStarter.initPip("CloseSystemDialogs", null, false);
                    }
                });
            });
        }
    }

    private class AppWidgetResetObserver extends ContentObserver {
        public AppWidgetResetObserver() {
            super(new Handler(Looper.getMainLooper()));
        }

        @Override
        public void onChange(boolean selfChange) {
            Launcher.this.onAppWidgetReset();
        }
    }

    private boolean waitUntilResume(Runnable run, boolean deletePreviousRunnables) {
        if (!mPaused) {
            return false;
        }
        Log.i(TAG, "Deferring update until onResume");
        if (deletePreviousRunnables) {
            while (mBindOnResumeCallbacks.remove(run)) {
            }
        }
        mBindOnResumeCallbacks.add(run);
        return true;
    }

    private boolean waitUntilResume(Runnable run) {
        return waitUntilResume(run, false);
    }

    public void addOnResumeCallback(Runnable run) {
        mOnResumeCallbacks.add(run);
    }

    @Override
    public boolean setLoadOnResume() {
        if (mLockedBoot) {
            return false;
        }
        if (!mPaused) {
            return false;
        }
        Log.i(TAG, "setLoadOnResume");
        mOnResumeNeedsLoad = true;
        return true;
    }

    @Override
    public int getCurrentWorkspaceScreen() {
        if (mWorkspace != null) {
            return mWorkspace.getCurrentPage();
        }
        return 2;
    }

    @Override
    public void startBinding() {
        mAppBars.startupPackages = null;
        mWidgetProviderHits = mWidgetProviderReads = 0;
        // Round 35: the items are bound anew, the long-pressed one with them
        closeItemMenu();
        // The screens are torn down here and rebuilt piece by piece until finishBindingItems(),
        // so the workspace is loading for the whole bind, whoever started it. Only binds started
        // through requestWorkspaceLoader() used to set this; a rebind from mModel.forceReload()
        // (recreateView(), on the way back from the settings) or from the model itself ran with
        // mWorkspaceLoading false, i.e. with isWorkspaceLocked() false and every guard that
        // relies on it open, while pages with not yet bound icons looked empty. Upstream Launcher3
        // does the same here (setWorkspaceLoading(true)). finishBindingItems() clears it.
        mAppBars.shortcutsPending(false);
        mAppBars.firstSetup.release();
        beginWorkspaceLoading("startBinding");
        mBindOnResumeCallbacks.clear();
        mWorkspace.clearDropTargets();
        mWorkspace.removeAllWorkspaceScreens();
        mWidgetsToAdvance.clear();
        // mBoundWidgetViews deliberately survives this.
        //
        // removeAllWorkspaceScreens() detaches the host views, it does not destroy them -- they stay
        // owned by mAppWidgetHost, and the reuse branch in bindAppWidget() re-parents a detached
        // view. Clearing here made every rebind pass start from scratch, which is why the capture
        // shows 70 inflations for 8 widgets and not a single reuse. Entries are dropped when a
        // widget is genuinely removed (removeAppWidget) or the activity is destroyed.
    }

    @Override
    public void bindScreenPlan(WorkspaceScreenPlan.Result plan) {
        // The page numbers change before bindScreens() builds the pages, so the number in a preference
        // and the index of the page stay in step.
        CustomElementPrefs.apply(mPrefs, plan.prefChanges);
        mCustomElementScreens = new EnumMap<>(CustomElement.class);
        mCustomElementScreens.putAll(plan.elementScreens);
    }

    @Override
    public void bindScreenStrip(WorkspaceScreenPlan.Result plan, ArrayList<Long> basedOn, String source) {
        if (mWorkspace != null) {
            mWorkspace.applyScreenStrip(plan, basedOn, source);
        }
    }

    @Override
    public void bindScreens(ArrayList<Long> orderedScreenIds) {
        noteWorkspaceBindProgress();
        bindAddScreens(orderedScreenIds);
        Log.i(TAG, "bindScreens order: " + orderedScreenIds);
        if (orderedScreenIds.size() == 0 && LauncherApplication.sApp.getResources().getBoolean(R.bool.apps_add_extarscreen)) {
            mWorkspace.addExtraEmptyScreen();
        }
        if (LauncherApplication.sApp.getResources().getBoolean(R.bool.apps_custom_page) && !mWorkspace.hasMyCustomContent()) {
            mWorkspace.createUserPage();
            initViews();
            bindOnclickListener();
            // The new page's app bars are empty, and initAppData() waits for the whole app list,
            // which a forceReload() loads again from scratch -- 10 s of icons after one return
            // from the settings. The adapters still hold the current bar apps: put them back now.
            if (mAppBars.mAppListAdapter != null && mAppBars.mAppListAdapter.getItemCount() > 0) {
                mHomeRecovery.restoreBottomRecyclerAfterHome("bindScreens");
            }
        }
        if (!mWorkspace.hasCustomContent() && hasCustomContentToLeft()) {
            mWorkspace.createCustomContentPage();
        }         
    }

    @Override
    public void bindAddScreens(ArrayList<Long> orderedScreenIds) {
        Log.d(TAG, "bindAddScreens");
        int count2 = orderedScreenIds.size();
        userLayout = mPrefs.getBoolean(Keys.USER_LAYOUT, false);
        if (userLayout) {
            for (int i = 0; i < count2; i++) {
                mWorkspace.insertNewWorkspaceScreenBeforeEmptyScreen(orderedScreenIds.get(i).longValue());
            }
        }
    }

    private boolean shouldShowWeightWatcher() {
        String spKey = LauncherAppState.getSharedPreferencesKey();
        SharedPreferences sp = getSharedPreferences(spKey, 0);
        boolean show = sp.getBoolean(SHOW_WEIGHT_WATCHER, false);
        return show;
    }

    private void toggleShowWeightWatcher() {
        String spKey = LauncherAppState.getSharedPreferencesKey();
        SharedPreferences sp = getSharedPreferences(spKey, 0);
        boolean show = !sp.getBoolean(SHOW_WEIGHT_WATCHER, true);
        SharedPreferences.Editor editor = sp.edit();
        editor.putBoolean(SHOW_WEIGHT_WATCHER, show);
        editor.apply();
        if (mWeightWatcher != null) {
            mWeightWatcher.setVisibility(show ? android.view.View.VISIBLE : android.view.View.GONE);
        }
    }

    @Override
    public void bindAppsAdded(final ArrayList<Long> newScreens, final ArrayList<ItemInfo> addNotAnimated, final ArrayList<ItemInfo> addAnimated, final ArrayList<AppInfo> addedApps) {
        Log.d(TAG, "bindAppsAdded");
        FytPackage.invalidatePackageCache();
        mAppBars.clearAppIconBitmapCache();
        Runnable r = new Runnable() { 
            @Override
            public void run() {
                Launcher.this.bindAppsAdded(newScreens, addNotAnimated, addAnimated, addedApps);
            }
        };
        if (!waitUntilResume(r)) {
            bindAddScreens(newScreens);
            if (!addNotAnimated.isEmpty()) {
                bindItems(addNotAnimated, 0, addNotAnimated.size(), false);
            }
            if (!addAnimated.isEmpty()) {
                bindItems(addAnimated, 0, addAnimated.size(), true);
            }
            mWorkspace.removeExtraEmptyScreen();
            if (!AppsCustomizePagedView.DISABLE_ALL_APPS && addedApps != null && mAppsCustomizeContent != null) {
                mAppsCustomizeContent.addApps(addedApps);
            }
            if (mAppBars.isAppInfoInHorizontalBar(addedApps)) {
                mAppBars.triggerAppData();
            }
        }
    }

    @Override
    public void bindItems(final ArrayList<ItemInfo> shortcuts, final int start, final int end, final boolean forceAnimateIcons) {
        noteWorkspaceBindProgress();
        CellLayout cl;
        Log.d(TAG, "bindItems");
        Runnable r = new Runnable() { 
            @Override
            public void run() {
                Launcher.this.bindItems(shortcuts, start, end, forceAnimateIcons);
            }
        };
        if (waitUntilResume(r)) return;
        Workspace workspace = mWorkspace;
        boolean groupLayout = !forceAnimateIcons && mWorkspaceLoading && mStartupShortcuts.binding()
                && workspace.canGroupShortcuts(shortcuts, start, end);
        StartupTiming.Layout profile = startupLayout;
        if (profile != null) profile.startBatch(start);
        if (groupLayout) workspace.beginHiddenBatch();
        try {
            boolean animateIcons = forceAnimateIcons && canRunNewAppsAnimation();
            final Collection<Animator> bounceAnims = animateIcons ? new ArrayList<>() : Collections.emptyList();
            long newShortcutsScreenId = -1;
            for (int i = start; i < end; i++) {
                ItemInfo item = shortcuts.get(i);
                if (startupLayout != null) startupLayout.source = item instanceof FolderInfo
                        ? StartupTiming.Layout.FOLDER : StartupTiming.Layout.SHORTCUT;
                if ((item.container != -101 || getResources().getBoolean(R.bool.hotseat_load_defualt_workspace)) && (item.container != -101 || mHotseat != null)) {
                    switch (item.itemType) {
                        case 0:
                        case 1:
                            try {
                                ShortcutInfo info = (ShortcutInfo) item;
                                if (profile != null) profile.startView();
                                View shortcut = createShortcut(info);
                                if (profile != null) profile.endView(false);
                                if (item.container == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                                    cl = mWorkspace.getScreenWithId(item.screenId);
                                    if (cl == null) {
                                        // Its screen id is missing from the screen list. Shown
                                        // anyway: Workspace.addInScreen() recreates the screen.
                                        Log.w(TAG, "bindItems: screen " + item.screenId
                                                + " missing, recreated for "
                                                + describeItemForLog(item, shortcut));
                                    } else if (cl.isOccupied(item.cellX, item.cellY)) {
                                        // Skipped as before (it stays in the database). This used
                                        // to throw "OCCUPIED" into the catch below and was logged
                                        // as "Invalid Item Type", which hid it among real errors.
                                        logItemNotShown(item, shortcut, "cell occupied by "
                                                + describeCellOccupant(cl, item.cellX, item.cellY));
                                        break;
                                    }
                                }
                                workspace.addInScreenFromBind(shortcut, item.container, item.screenId, item.cellX, item.cellY, 1, 1);
                                if (profile != null && shortcut.getParent() != null) profile.placed(false);
                                if (animateIcons) {
                                    shortcut.setAlpha(0.0f);
                                    shortcut.setScaleX(0.0f);
                                    shortcut.setScaleY(0.0f);
                                    bounceAnims.add(createNewAppBounceAnimation(shortcut, i));
                                    newShortcutsScreenId = item.screenId;
                                    break;
                                } else {
                                    break;
                                }
                            } catch (RuntimeException e) {
                                Log.e(TAG, "Invalid Item Type in bindItems, ShortcutInfo: " + e);
                                break;
                            }
                        case 2:
                            try {
                                if (profile != null) profile.startView();
                                FolderIcon newFolder = FolderIcon.fromXml(R.layout.folder_icon, this, (ViewGroup) workspace.getChildAt(workspace.getCurrentPage()), (FolderInfo) item, mIconCache);
                                if (profile != null) profile.endView(true);
                                if (item.container == LauncherSettings.Favorites.CONTAINER_DESKTOP
                                        && mWorkspace.getScreenWithId(item.screenId) == null) {
                                    Log.w(TAG, "bindItems: screen " + item.screenId
                                            + " missing, recreated for "
                                            + describeItemForLog(item, newFolder));
                                }
                                workspace.addInScreenFromBind(newFolder, item.container, item.screenId, item.cellX, item.cellY, 1, 1);
                                if (profile != null && newFolder.getParent() != null) profile.placed(true);
                                break;
                            } catch (RuntimeException e) {
                                Log.e(TAG, "Invalid Item Type in bindItems, FolderIcon: " + e);
                                break;
                            }
                        default:
                            Log.e(TAG, String.valueOf(new RuntimeException("Invalid Item Type")));
                    }
                }
            }
            if (animateIcons && newShortcutsScreenId > -1) {
                final AnimatorSet anim = LauncherAnimUtils.createAnimatorSet();
                long currentScreenId = mWorkspace.getScreenIdForPageIndex(mWorkspace.getNextPage());
                final int newScreenIndex = mWorkspace.getPageIndexForScreenId(newShortcutsScreenId);
                final Runnable startBounceAnimRunnable = new Runnable() { 
                    @Override
                    public void run() {
                        anim.playTogether(bounceAnims);
                        anim.start();
                    }
                };
                if (newShortcutsScreenId != currentScreenId) {
                    mWorkspace.postDelayed(new Runnable() { 
                        @Override
                        public void run() {
                            if (Launcher.this.mWorkspace == null) {
                                return;
                            }
                            Launcher.this.mWorkspace.snapToPage(newScreenIndex);
                            Launcher.this.mWorkspace.postDelayed(startBounceAnimRunnable, Launcher.NEW_APPS_ANIMATION_DELAY);
                        }
                    }, NEW_APPS_PAGE_MOVE_DELAY);
                } else {
                    mWorkspace.postDelayed(startBounceAnimRunnable, NEW_APPS_ANIMATION_DELAY);
                }
            }
            if (!groupLayout) {
                if (profile != null && end == shortcuts.size()) profile.source = StartupTiming.Layout.FINAL_BATCH;
                workspace.requestLayout();
            }
        } finally {
            if (startupLayout != null) startupLayout.source = StartupTiming.Layout.OTHER;
            if (groupLayout) workspace.endHiddenBatch();
        }
        if (mWorkspaceLoading && !LauncherApplication.isFytDevice()) {
            if (profile != null && groupLayout) profile.hiddenBatchFinished(workspace.isLayoutRequested());
            mAppBars.firstSetup.batchFinished(start, end, shortcuts.size(), groupLayout);
            mAppBars.shortcutsPending(end < shortcuts.size());
        }
    }

    /** One warning per workspace icon or folder that bindItems() does not put on screen. */
    private void logItemNotShown(ItemInfo item, View view, String reason) {
        Log.w(TAG, "bindItems: NOT shown (" + reason + "): " + describeItemForLog(item, view));
    }

    private static String describeItemForLog(ItemInfo item, View view) {
        CharSequence label = null;
        if (view instanceof TextView) {
            label = ((TextView) view).getText();
        } else if (item instanceof FolderInfo) {
            label = ((FolderInfo) item).title;
        }
        StringBuilder sb = new StringBuilder();
        sb.append('\'').append(label).append("' id=").append(item.id)
                .append(" type=").append(item.itemType)
                .append(" screen=").append(item.screenId)
                .append(" cell=").append(item.cellX).append(',').append(item.cellY);
        if (item instanceof ShortcutInfo && ((ShortcutInfo) item).intent != null) {
            ComponentName cn = ((ShortcutInfo) item).intent.getComponent();
            if (cn != null) {
                sb.append(' ').append(cn.flattenToShortString());
            }
        }
        return sb.toString();
    }

    /**
     * What covers a cell, for the log. Not every CellLayout child is a launcher item: some carry
     * other tags (an Intent, for one - see "Intent cannot be cast to ItemInfo" logged by
     * Workspace.updateShortcuts()), so the tag is described by its type instead of being cast.
     */
    private static String describeCellOccupant(CellLayout cl, int cellX, int cellY) {
        ViewGroup children = cl.getShortcutsAndWidgets();
        for (int i = 0; i < children.getChildCount(); i++) {
            View child = children.getChildAt(i);
            if (!(child.getLayoutParams() instanceof CellLayout.LayoutParams)) {
                continue;
            }
            CellLayout.LayoutParams lp = (CellLayout.LayoutParams) child.getLayoutParams();
            if (cellX < lp.cellX || cellX >= lp.cellX + lp.cellHSpan
                    || cellY < lp.cellY || cellY >= lp.cellY + lp.cellVSpan) {
                continue;
            }
            Object tag = child.getTag();
            String what;
            if (tag instanceof ItemInfo) {
                what = describeItemForLog((ItemInfo) tag, child);
            } else if (tag instanceof Intent) {
                Intent intent = (Intent) tag;
                ComponentName cn = intent.getComponent();
                what = "Intent " + (cn != null ? cn.flattenToShortString() : intent.getAction());
            } else if (tag == null) {
                what = "no tag";
            } else {
                what = tag.getClass().getSimpleName() + " " + tag;
            }
            return child.getClass().getSimpleName() + " [" + what + "]";
        }
        return "no child view there (occupied map out of sync with the views)";
    }

    @Override
    public void bindFolders(final HashMap<Long, FolderInfo> folders) {
        noteWorkspaceBindProgress();
        Runnable r = new Runnable() { 
            @Override
            public void run() {
                Launcher.this.bindFolders(folders);
            }
        };
        if (!waitUntilResume(r)) {
            sFolders.clear();
            sFolders.putAll(folders);
        }
    }

    /**
     * Add the views for a widget to the workspace.
     *
     * Implementation of the method from LauncherModel.Callbacks.
     */
    /**
     * True only when the view sits at the item's cell inside a CellLayout that is still a child of
     * the live workspace. A screen detached by removeAllWorkspaceScreens() does not count, however
     * well the cell coordinates match.
     */
    private boolean isLiveWidgetPlacement(AppWidgetHostView view, LauncherAppWidgetInfo item) {
        if (view == null || mWorkspace == null) return false;

        ViewParent p = view.getParent();
        if (!(p instanceof ViewGroup)) return false;
        ViewParent gp = p.getParent();
        if (!(gp instanceof CellLayout)) return false;
        CellLayout cl = (CellLayout) gp;

        // Widgets live on workspace screens; a CellLayout that is no longer a child of the
        // workspace is an orphan left behind by removeAllWorkspaceScreens().
        if (mWorkspace.indexOfChild(cl) < 0) return false;

        if (item.container == LauncherSettings.Favorites.CONTAINER_DESKTOP
                && mWorkspace.getIdForScreen(cl) != item.screenId) {
            return false;
        }

        if (!(view.getLayoutParams() instanceof CellLayout.LayoutParams)) return false;
        CellLayout.LayoutParams lp = (CellLayout.LayoutParams) view.getLayoutParams();
        return lp.cellX == item.cellX && lp.cellY == item.cellY
                && lp.cellHSpan == item.spanX && lp.cellVSpan == item.spanY;
    }

    /** The host view already on screen for this widget id, or null. Covers workspace and hotseat. */
    private AppWidgetHostView findAttachedWidgetHostView(int appWidgetId) {
        if (appWidgetId == LauncherAppWidgetInfo.NO_ID) return null;
        AppWidgetHostView found = findWidgetHostViewIn(mWorkspace, appWidgetId);
        if (found == null && mHotseat != null) found = findWidgetHostViewIn(mHotseat, appWidgetId);
        return found;
    }

    private AppWidgetHostView findWidgetHostViewIn(ViewGroup root, int appWidgetId) {
        if (root == null) return null;
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (child instanceof AppWidgetHostView) {
                if (((AppWidgetHostView) child).getAppWidgetId() == appWidgetId) {
                    return (AppWidgetHostView) child;
                }
            } else if (child instanceof ViewGroup) {
                AppWidgetHostView nested = findWidgetHostViewIn((ViewGroup) child, appWidgetId);
                if (nested != null) return nested;
            }
        }
        return null;
    }

    public void bindAppWidget(final LauncherAppWidgetInfo item) {
        bindAppWidget(item, null);
    }

    @Override
    public void bindAppWidget(final LauncherAppWidgetInfo item, LauncherModel.InitialProvider initial) {
        noteWorkspaceBindProgress();
        Runnable r = new Runnable() {
            public void run() {
                bindAppWidget(item);
            }
        };
        if (waitUntilResume(r)) {
            return;
        }

        if (startupLayout != null) {
            startupLayout.startWidget();
            startupLayout.source = StartupTiming.Layout.WIDGET;
        }
        try {
            bindWidgetNow(item, initial);
        } finally {
            if (startupLayout != null) {
                startupLayout.source = StartupTiming.Layout.OTHER;
                startupLayout.awaitWidget();
            }
        }
    }

    private void bindWidgetNow(LauncherAppWidgetInfo item, LauncherModel.InitialProvider initial) {
        final long start = DEBUG_WIDGETS ? SystemClock.uptimeMillis() : 0;
        if (DEBUG_WIDGETS) {
            Log.d(TAG, "bindAppWidget: " + item);
        }
        final Workspace workspace = mWorkspace;

        if (mAppWidgetHost == null || isDestroyed() || isFinishing()) return;
        final int appWidgetId = item.appWidgetId;
        mAppWidgetHost.startListeningIfNeeded();
        // A paused bind and every retry use the single-argument method and query the system again.
        AppWidgetProviderInfo checked = mModel == null ? null : mModel.initialProvider(initial, item, this);
        StartupTiming.Layout profile = BuildConfig.DEBUG && mWorkspaceLoading && checked == null
                ? startupLayout : null;
        long readStart = profile == null ? 0 : SystemClock.uptimeMillis();
        long readCpu = profile == null ? 0 : StartupTiming.cpuMillis();
        final AppWidgetProviderInfo appWidgetInfo = checked != null ? checked
                : mAppWidgetManager.getAppWidgetInfo(appWidgetId);
        if (profile != null) {
            profile.providerReadMs += SystemClock.uptimeMillis() - readStart;
            profile.providerReadCpuMs += StartupTiming.cpuMillis() - readCpu;
        }
        if (BuildConfig.DEBUG && mWorkspaceLoading) {
            if (initial == null) Log.d(TAG, "Widget provider refresh " + appWidgetId + ": no initial binding");
            mWidgetProviderReads++;
            if (checked != null) mWidgetProviderHits++;
        }

        if (appWidgetInfo == null) {
            Log.d(TAG, "bindAppWidget, can not get appWidgetInfo from widget id: " + appWidgetId + ", retrying...");
            mHandler.postDelayed(() -> bindAppWidget(item), 5000); 
            return;
        }

        if (DEBUG_WIDGETS) {
            Log.d(TAG, "bindAppWidget: id=" + item.appWidgetId + " belongs to component " + appWidgetInfo.provider);
        }

        // A widget saved with no cells was left out at every start (Workspace.addInScreen():
        // "Invalid spans: 0x0"): a drop over the PiP panes used to save 0x0 before it crashed.
        // It gets the cells it asks for again, saved, where it was.
        if (item.spanX < 1 || item.spanY < 1) {
            int[] span = getSpanForWidget(this, appWidgetInfo);
            int[] minSpan = getMinSpanForWidget(this, appWidgetInfo);
            item.spanX = Math.max(1, span[0]);
            item.spanY = Math.max(1, span[1]);
            item.minSpanX = Math.max(1, Math.min(item.spanX, minSpan[0]));
            item.minSpanY = Math.max(1, Math.min(item.spanY, minSpan[1]));
            Log.w(TAG, "bindAppWidget: id=" + item.appWidgetId + " was saved with no cells, now "
                    + item.spanX + "x" + item.spanY);
            LauncherModel.updateItemInDatabase(this, item);
        }

        // Reuse the host view if this widget already has one.
        //
        // mAppWidgetHost.createView() inflates the provider's RemoteViews across a process boundary
        // -- 150 to 1700 ms of main thread each on this hardware. bindAppWidget() is called again
        // for widgets that are already bound, and the old code created a second host view every
        // time. One wake capture bound six widgets twenty-four times: ~3.5 s of main thread,
        // immediately before the PiP panes were built.
        //
        // Order matters. mBoundWidgetViews is the only source that survives a rebind cycle:
        // bindWorkspace() hands out fresh LauncherAppWidgetInfo objects, so item.hostView is null,
        // and startBinding() detaches every screen, so the hierarchy search finds nothing. The other
        // two are kept as fallbacks for a view that exists but never made it into the cache.
        AppWidgetHostView existing = mBoundWidgetViews.get(appWidgetId);
        if (existing == null || existing.getAppWidgetId() != appWidgetId) {
            existing = item.hostView;
        }
        if (existing == null || existing.getAppWidgetId() != appWidgetId) {
            existing = findAttachedWidgetHostView(appWidgetId);
        }
        if (existing != null) {
            mBoundWidgetViews.put(appWidgetId, existing);
            item.hostView = existing;
            item.hostView.setTag(item);
            item.onBindAppWidget(this);

            // "Already in the right place" has to mean the LIVE workspace, not just matching cell
            // coordinates.
            //
            // startBinding() calls removeAllWorkspaceScreens(), which detaches the CellLayouts but
            // leaves each widget parented to its old, now-orphaned screen. Comparing only cellX/cellY
            // therefore said "same place" and skipped the re-attach, so after a rebind the widgets
            // were never added to the new screens -- and a screen holding nothing but widgets came
            // out empty and was dropped by stripEmptyScreens(). That is the screen that disappeared
            // on the way back from Settings and only returned after a restart.
            boolean samePlace = isLiveWidgetPlacement(existing, item);

            if (!samePlace) {
                // Re-parent the view we already have instead of inflating it again.
                ViewParent oldParent = existing.getParent();
                if (oldParent instanceof ViewGroup) ((ViewGroup) oldParent).removeView(existing);
                removeWidgetToAutoAdvance(existing);
                workspace.addInScreen(existing, item.container, item.screenId, item.cellX,
                        item.cellY, item.spanX, item.spanY, false);
                addWidgetToAutoAdvanceIfNeeded(existing, appWidgetInfo);
                workspace.requestLayout();
            }

            if (DEBUG_WIDGETS) {
                Log.d(TAG, "bound widget id=" + item.appWidgetId + " reused existing host view"
                        + (samePlace ? "" : " (re-parented)"));
            }
            return;
        }

        if (DEBUG_WIDGETS) {
            Log.d(TAG, "bindAppWidget: id=" + appWidgetId + " no reusable host view"
                    + " (cache=" + (mBoundWidgetViews.get(appWidgetId) != null)
                    + ", item.hostView=" + (item.hostView != null)
                    + "), inflating");
        }

        item.hostView = mAppWidgetHost.createView(LauncherApplication.sApp, appWidgetId, appWidgetInfo);
        mBoundWidgetViews.put(appWidgetId, item.hostView);

        item.hostView.setTag(item);
        item.onBindAppWidget(this);

        workspace.addInScreen(item.hostView, item.container, item.screenId, item.cellX,
                item.cellY, item.spanX, item.spanY, false);
        addWidgetToAutoAdvanceIfNeeded(item.hostView, appWidgetInfo);

        workspace.requestLayout();

        if (DEBUG_WIDGETS) {
            Log.d(TAG, "bound widget id="+item.appWidgetId+" in "
                    + (SystemClock.uptimeMillis()-start) + "ms, to screen ID: " + item.screenId);
        }
    }

    @Override
    public void onPageBoundSynchronously(int page) {
        mSynchronouslyBoundPages.add(Integer.valueOf(page));
    }

    @Override
    public void finishBindingItems(final boolean upgradePath) {
        Log.d(TAG, "finishBindingItems" + (BuildConfig.DEBUG && mWidgetProviderReads != 0
                ? ", widget providers reused " + mWidgetProviderHits + "/" + mWidgetProviderReads : ""));
        Runnable r = new Runnable() { 
            @Override
            public void run() {
                Launcher.this.finishBindingItems(upgradePath);
            }
        };
        if (!waitUntilResume(r)) {
            if (mWorkspace == null) {
                requestWorkspaceReloadFromRecovery("finishBindingItems");
                return;
            }
            if (mSavedState != null) {
                if (!mWorkspace.hasFocus()) {
                    mWorkspace.getChildAt(mWorkspace.getCurrentPage()).requestFocus();
                }
                mSavedState = null;
            }
            mWorkspace.restoreInstanceStateForRemainingPages();
            for (int i = 0; i < sPendingAddList.size(); i++) {
                completeAdd(sPendingAddList.get(i));
            }
            sPendingAddList.clear();
            endWorkspaceLoading("finishBindingItems");
            applyFolderApps();
            mLastWorkspaceNullLoaderMs = 0L;
            mLoadWatchRestarts = 0;
            mLoadWatchExtraWaits = 0;
            runSkippedReloadIfDue();
            if (upgradePath) {
                mWorkspace.getUniqueComponents(true, null);
                mIntentsOnWorkspaceFromUpgradePath = mWorkspace.getUniqueComponents(true, null);
            }
            mWorkspace.post(new Runnable() { 
                @Override
                public void run() {
                    Launcher.this.onFinishBindingItems();
                }
            });
            // The pages, their items and the bars' windows are in place: the status bar's colours come with the next
            // frame, once (StatusBarStyle.hold)
            mWorkspace.postOnAnimation(() -> releaseStatusBarStyle("the home is bound"));
            // Every screen and item is in place now, so the conflict handling of the custom elements
            // sees all of them.
            placeCustomElements("finishBindingItems");
            // And a strip of empty screens that was held back during the bind.
            mWorkspace.onWorkspaceLoadFinished();
            mHomeRecovery.check("finishBindingItems", !isAllAppsVisible());
            mPipStarter.onWorkspaceBound();
        }
    }

    /**
     * A reload that recreateView() kept while a load was binding runs now, once, when that load began to bind before
     * it was asked for (the bind then read the settings before they changed); a bind that began later has seen them.
     */
    private void runSkippedReloadIfDue() {
        final long skippedAt = mSkippedReloadAtMs;
        if (skippedAt == 0L || mModel == null) {
            return;
        }
        mSkippedReloadAtMs = 0L;
        final WorkspaceLoadWatch.Snapshot snapshot = mModel.loadSnapshot();
        if (!WorkspaceLoadWatch.mustRunSkippedReload(snapshot.bindStartedMs, skippedAt)) {
            Log.d(TAG, "Reload kept while load " + snapshot.loadId + " was binding dropped: the bind began after it");
            return;
        }
        mHandler.post(() -> {
            if (mModel == null || isDestroyed() || isFinishing()) {
                return;
            }
            Log.i(TAG, "Running the reload skipped while load " + snapshot.loadId + " was binding");
            mLastForceReloadMs = SystemClock.uptimeMillis();
            beginWorkspaceLoading("skipped reload");
            mModel.forceReload("skipped reload");
        });
    }

    @Override
    public boolean isAllAppsButtonRank(int rank) {
        if (mHotseat != null) {
        }
        return false;
    }

    private boolean canRunNewAppsAnimation() {
        long diff = System.currentTimeMillis() - mDragController.getLastGestureUpTime();
        return diff > ((long) (NEW_APPS_ANIMATION_INACTIVE_TIMEOUT_SECONDS * 1000));
    }

    private ValueAnimator createNewAppBounceAnimation(View v, int i) {
        ValueAnimator bounceAnim = LauncherAnimUtils.ofPropertyValuesHolder(v, PropertyValuesHolder.ofFloat("alpha", 1.0f), PropertyValuesHolder.ofFloat("scaleX", 1.0f), PropertyValuesHolder.ofFloat("scaleY", 1.0f));
        bounceAnim.setDuration(450L);
        bounceAnim.setStartDelay(i * 85);
        bounceAnim.setInterpolator(new SmoothPagedView.OvershootInterpolator());
        return bounceAnim;
    }

    @Override
    public void bindSearchablesChanged() {
        boolean searchVisible = updateGlobalSearchIcon();
        boolean voiceVisible = updateVoiceSearchIcon(searchVisible);
        if (mSearchDropTargetBar != null) {
            mSearchDropTargetBar.onSearchPackagesChanged(searchVisible, voiceVisible);
        }
    }

    @Override
    public void bindAllApplications(ArrayList<AppInfo> apps, boolean ordered) {
        Log.d(TAG, "bindAllApplications (uptime " + SystemClock.uptimeMillis() + ")");
        if (startupLayout == null) bindDrawerList(apps, ordered);
        else startupLayout.during(StartupTiming.Layout.DRAWER, () -> bindDrawerList(apps, ordered));
    }

    private void bindDrawerList(ArrayList<AppInfo> apps, boolean ordered) {
        if (AppsCustomizePagedView.DISABLE_ALL_APPS) {
            mIntentsOnWorkspaceFromUpgradePath = null;
        } else if (mAppsCustomizeContent != null) {
            if (ordered) {
                // The data can arrive between custom pages just after the workspace
                // finishes. Keep hidden view inflation at finishBindingApplications.
                mAppsCustomizeContent.setOrderedApps(apps, !isAppsCustomizeVisibleOrOpening());
            } else {
                mAppsCustomizeContent.setApps(apps);
            }
        }
    }

    @Override
    public void finishBindingApplications() {
        // A hidden drawer keeps its normal place in the queue for view inflation.
        // An earlier open has already populated the views.
        if (mAppsCustomizeContent != null) mAppsCustomizeContent.finishDrawerLayout();
        if (mColdPip != null) mColdPip.drawerBound();
        mHandler.postDelayed(mStartWidgetSortRunnable, Math.max(WIDGET_SORT_DELAY_MS, bootStallDelayMs()));
        if (mAppBars.mAwaitingAllAppsBind) {
            mAppBars.mAwaitingAllAppsBind = false;
            mAppBars.mAllAppsBackstopChecks = 0;
            mHandler.removeCallbacks(mAppBars.mAllAppsBindBackstop);
        } else if (mAppBars.barsUseFallbackIcons()) {
            Log.d(TAG, "Bars were built before the app list, rebuilding them with the launcher's icons");
        }
        // Exactly one refresh after the complete list, including bars built with fallback icons.
        mAppBars.triggerAppData();
    }

    @Override
    public void bindAppsUpdated(final ArrayList<AppInfo> apps) {
        FytPackage.invalidatePackageCache();
        mAppBars.clearAppIconBitmapCache();
        Runnable r = new Runnable() {
            public void run() {
                bindAppsUpdated(apps);
            }
        };
        if (waitUntilResume(r)) {
            return;
        }

        if (mWorkspace != null) {
            mWorkspace.updateShortcuts(apps);
        }

        if (!AppsCustomizePagedView.DISABLE_ALL_APPS &&
                mAppsCustomizeContent != null) {
            mAppsCustomizeContent.updateApps(apps);
        }

        // Refresh horizontal bar icons only if the changed apps are actually shown there
        if (mAppBars.isAppInfoInHorizontalBar(apps)) {
            mAppBars.triggerAppData();
        }
    }

    @Override
    public void bindComponentsRemoved(final ArrayList<String> packageNames, final ArrayList<AppInfo> appInfos, final boolean packageRemoved) {
        // Round 35: the long-pressed item may be one of them
        closeItemMenu();
        FytPackage.invalidatePackageCache();
        mAppBars.clearAppIconBitmapCache();
        Runnable r = new Runnable() {
            @Override
            public void run() {
                Launcher.this.bindComponentsRemoved(packageNames, appInfos, packageRemoved);
            }
        };
        if (!waitUntilResume(r)) {
            if (packageRemoved) {
                mWorkspace.removeItemsByPackageName(packageNames);
            } else {
                mWorkspace.removeItemsByApplicationInfo(appInfos);
            }
            mDragController.onAppsRemoved(appInfos, this);
            if (!AppsCustomizePagedView.DISABLE_ALL_APPS && mAppsCustomizeContent != null) {
                mAppsCustomizeContent.removeApps(appInfos);
            }
            // For update-triggered transient removals (packageRemoved=false) we skip all of
            // this to avoid wiping the bars while AllAppsList.data is momentarily incomplete.
            if (packageRemoved) {
                // 1. On-screen first, synchronously, so the tiles react in this frame
                //    instead of waiting for the delayed triggerAppData() rebuild.
                boolean horizontalBarChanged = mAppBars.pruneHorizontalBarBeans(packageNames);
                boolean leftBeansChanged = mAppBars.pruneVerticalBarBeans(packageNames);

                // 2. Then the database: drop + compact the vertical-bar rows, otherwise the
                //    stale row survives and comes back (as a placeholder) on the next
                //    rebuild. Horizontal-bar rows are intentionally kept - the slot stays.
                boolean leftRowsChanged = mAppBars.pruneVerticalBarRows(packageNames);

                if (horizontalBarChanged || leftBeansChanged || leftRowsChanged) {
                    mAppBars.mLastAppListSourceSignature = Long.MIN_VALUE;
                    mAppBars.mLastLeftAppListSourceSignature = Long.MIN_VALUE;
                    mAppBars.triggerAppData();
                }
            }
        }
    }

    private void bindPackagesUpdated(ArrayList<Object> widgetsAndShortcuts) {
        if (waitUntilResume(mBindPackagesUpdatedRunnable, true)) {
            mWidgetsAndShortcuts = widgetsAndShortcuts;
        } else if (!AppsCustomizePagedView.DISABLE_ALL_APPS && mAppsCustomizeContent != null) {
            mAppsCustomizeContent.onPackagesUpdated(widgetsAndShortcuts);
        }
    }

    private int mapConfigurationOriActivityInfoOri(int configOri) {
        Display d = getWindowManager().getDefaultDisplay();
        int naturalOri = 2;
        switch (d.getRotation()) {
            case Surface.ROTATION_0:
            case Surface.ROTATION_180:
                naturalOri = configOri;
                break;
            case Surface.ROTATION_90:
            case Surface.ROTATION_270:
                if (configOri != 2) {
                    naturalOri = 2;
                    break;
                } else {
                    naturalOri = 1;
                    break;
                }
        }
        int[] oriMap = {1, 0, 9, 8};
        int indexOffset = 0;
        if (naturalOri == 2) {
            indexOffset = 1;
        }
        return oriMap[(d.getRotation() + indexOffset) % 4];
    }

    public boolean isRotationEnabled() {
        return sForceEnableRotation || getResources().getBoolean(R.bool.allow_rotation);
    }

    public void lockScreenOrientation() {
        if (isRotationEnabled()) {
            setRequestedOrientation(mapConfigurationOriActivityInfoOri(getResources().getConfiguration().orientation));
        }
    }

    public void unlockScreenOrientation(boolean immediate) {
        if (isRotationEnabled()) {
            if (immediate) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            } else {
                mHandler.postDelayed(new Runnable() { 
                    @Override
                    public void run() {
                        Launcher.this.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                    }
                }, 500L);
            }
        }
    }

    public void setDefaultWallpaper() {
        WallpaperManager mWallpaperManager = WallpaperManager.getInstance(getApplicationContext());
        LauncherApplication.mAppWallPaper = true;
        SharedPreferences.Editor editor = Utils.getSp().edit();
        editor.putBoolean("mAppWallPaper", LauncherApplication.mAppWallPaper);
        editor.apply();
        try {
            if (ResValue.getInstance().def_bg != 0) {
                mWallpaperManager.setResource(ResValue.getInstance().def_bg);
            } else if (ResValue.getInstance().fyt_home_bk_00 != 0) {
                mWallpaperManager.setResource(ResValue.getInstance().fyt_home_bk_00);
            } else if (ResValue.getInstance().fyt_home_bk_01 != 0) {
                mWallpaperManager.setResource(ResValue.getInstance().fyt_home_bk_01);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void setDefaultWallpaper(String resName) {
        if (LauncherApplication.mWallPaperUpdate) {
            try {
                LauncherApplication.mAppWallPaper = true;
                SharedPreferences.Editor editor = Utils.getSp().edit();
                editor.putBoolean("mAppWallPaper", LauncherApplication.mAppWallPaper);
                editor.apply();
                WallpaperManager mWallpaperManager = WallpaperManager.getInstance(getApplicationContext());
                int resid = getResId(resName);
                try (BufferedInputStream wallpaperStream =
                        new BufferedInputStream(getResources().openRawResource(resid))) {
                    mWallpaperManager.setStream(wallpaperStream);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    public void setWallpaper(String name) {
        new Thread() { 
            @Override
            public void run() {
                Launcher.this.setDefaultWallpaper(name);
            }
        }.start();
    }

    public int getResId(String resName) {
        try {
            Field idField = R.drawable.class.getDeclaredField(resName);
            return idField.getInt(idField);
        } catch (Exception e) {
            return -1;
        }
    }

    public void dumpState() {
        Log.d(TAG, "BEGIN launcher66 dump state for launcher " + this);
        Log.d(TAG, "mSavedState=" + mSavedState);
        Log.d(TAG, "workspaceLoading: " + mWorkspaceLoading);
        Log.d(TAG, "mRestoring=" + mRestoring);
        Log.d(TAG, "mWaitingForResult=" + mWaitingForResult);
        Log.d(TAG, "mSavedInstanceState=" + mSavedInstanceState);
        Log.d(TAG, "sFolders.size=" + sFolders.size());
        mModel.dumpState();
        if (mAppsCustomizeContent != null) {
            mAppsCustomizeContent.dumpState();
        }
        Log.d(TAG, "END launcher66 dump state");
    }

    public void appTextVisible(boolean visible) {
        if (mHotseatApps != null) {
            mHotseatApps.setVisibility(visible ? android.view.View.VISIBLE : android.view.View.INVISIBLE);
        }
    }

    @Override
    public void dump(String prefix, FileDescriptor fd, PrintWriter writer, String[] args) {
        super.dump(prefix, fd, writer, args);
        synchronized (sDumpLogs) {
            writer.println(" ");
            writer.println("Debug logs: ");
            for (int i = 0; i < sDumpLogs.size(); i++) {
                writer.println("  " + sDumpLogs.get(i));
            }
        }
    }

    public static void dumpDebugLogsToConsole() {
    }

    public static void addDumpLog(String tag, String log, boolean debugLog) {
        if (debugLog) {
            Log.d(tag, log);
        }
    }

    @Override
    public void dumpLogsToLocalData() {
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        // Nothing to do: the launcher's own app widgets (date, music, radio, navi) are gone (round 28)
    }

    /**
     * The vertical bar's layout manager: spreads at most maxItems items evenly over the recycler's
     * height, and works out how many items that height has room for (BarCapacity.leftCapacity(),
     * from the visible icon, which follows the recycler's width), telling its listener when the answer changes.
     */
    public static class EvenVerticalLayoutManager extends LinearLayoutManager {
        static final String LM_TAG = "EvenVerticalLM";
        static final String LM_PREFS = "LauncherPrefs";
        // The height of an item depends on the orientation (item_left_app_list.xml is 1:1.7 in
        // portrait and 1:1 in landscape), so each has its own value. The old key held one height
        // for both and is not read any more; invalidateItemMetrics() removes it.
        private static final String KEY_ITEM_HEIGHT_LEGACY = "left_bar_item_height";
        private static final String KEY_ITEM_HEIGHT_PORT = "left_bar_item_height_port";
        private static final String KEY_ITEM_HEIGHT_LAND = "left_bar_item_height_land";
        // The capacity last worked out, per orientation: where the bar starts from before it is measured.
        // _v2: the old values were worked out from the item box and are not read any more.
        static final String KEY_CAPACITY_PORT = "left_bar_capacity_port_v2";
        private static final String KEY_CAPACITY_LAND = "left_bar_capacity_land_v2";
        private static final String KEY_CAPACITY_PORT_OLD = "left_bar_capacity_port";
        private static final String KEY_CAPACITY_LAND_OLD = "left_bar_capacity_land";

        private final BarLayoutPrefs mMeasurements;

        /** Told, on the main thread and never from inside a layout pass, that the capacity changed. */
        public interface CapacityListener {
            void onLeftCapacityChanged(int capacity);
        }

        private int mMaxItems;
        /** The slots the recycler's height has room for, last worked out; mMaxItems may be fewer (BarIconCount). */
        private int mMeasuredCapacity;
        private final Context mAppContext;
        private RecyclerView mHost;
        private int mNaturalItemHeight = -1;
        private int mSlotHeight = -1;
        private CapacityListener mCapacityListener;
        private boolean mCapacityCheckPending;
        private boolean mFollowsCapacity = true;
        private boolean mHeightCacheChecked;

        /** Looks at the settled height of the recycler, not at the size of one measure pass. */
        private final Runnable mCapacityCheck = new Runnable() {
            @Override
            public void run() {
                mCapacityCheckPending = false;
                if (mHost == null || mHost.getWidth() <= 0 || mHost.getHeight() <= 0) {
                    return;
                }
                int icon = iconSizeFor(mHost.getWidth());
                int capacity = BarCapacity.leftCapacity(mHost.getHeight(), icon);
                int shown = shownFor(capacity);
                if (capacity == mMeasuredCapacity && shown == mMaxItems) {
                    return;
                }
                Log.d(LM_TAG, "capacity " + mMeasuredCapacity + " -> " + capacity + ", shown " + mMaxItems
                        + " -> " + shown + " (W=" + mHost.getWidth() + " H=" + mHost.getHeight()
                        + " icon=" + icon + ")");
                setMaxItems(shown);
                if (capacity != mMeasuredCapacity) {
                    mMeasuredCapacity = capacity;
                    storeCapacity(capacity);
                }
                // The list may still use the fallback if the stored size arrived between
                // its creation and ours. The owner ignores a capacity it already uses.
                if (mCapacityListener != null) {
                    mCapacityListener.onLeftCapacityChanged(capacity);
                }
            }
        };

        public EvenVerticalLayoutManager(Context context, int maxItems) {
            super(context, RecyclerView.VERTICAL, false);
            mMaxItems = Math.max(1, maxItems);
            mAppContext = context.getApplicationContext();
            mMeasurements = BarLayoutPrefs.of(mAppContext);
            mNaturalItemHeight = loadNaturalItemHeight();
            mMeasuredCapacity = loadCapacity(mAppContext, isPortrait(context));
        }

        /** The items shown for a room of this many slots: fewer where the user chose fewer (BarIconCount). */
        private int shownFor(int capacity) {
            SharedPreferences prefs = HomePrefs.of(mAppContext);
            return BarIconCount.shown(BarCapacity.chosen(prefs, false, isPortrait(hostContext())), capacity);
        }

        public void setMaxItems(int maxItems) {
            int next = Math.max(1, maxItems);
            if (next == mMaxItems) {
                return;
            }
            mMaxItems = next;
            requestLayout();
        }

        public void setCapacityListener(CapacityListener listener) {
            mCapacityListener = listener;
        }

        /** The page can already have its final size before the first adapter is filled. */
        void checkBeforeFirstList() {
            if (!mFollowsCapacity || mHost == null || !mHost.isLaidOut() || mHost.isInLayout()
                    || mHost.isComputingLayout() || getItemCount() != 0) return;
            mHost.removeCallbacks(mCapacityCheck);
            mCapacityCheck.run();
        }

        // The first list already requests layout. Set the known padding now
        // instead of changing it while RecyclerView is measuring that list.
        void prepareFirstSpacing() {
            if (mFollowsCapacity && mHost != null && mHost.isLaidOut() && !mHost.isInLayout()
                    && !mHost.isComputingLayout() && mHost.getWidth() > 0 && mHost.getHeight() > 0
                    && getItemCount() > 0) {
                applySpacing(mHost.getHeight());
            }
        }

        /**
         * The bar in the window of the other pages shows the list of the first page's bar: its height may be
         * another one, and it must neither work out nor store a capacity of its own.
         */
        void setFollowsCapacity(boolean follows) {
            mFollowsCapacity = follows;
        }

        private static boolean isPortrait(Context context) {
            return context.getResources().getConfiguration().orientation
                    == Configuration.ORIENTATION_PORTRAIT;
        }

        /** The capacity stored for the orientation; BarCapacity.MIN_LEFT_SLOTS before the first measure. */
        static int loadCapacity(Context context, boolean portrait) {
            int stored = BarLayoutPrefs.of(context).get(portrait ? KEY_CAPACITY_PORT : KEY_CAPACITY_LAND,
                    BarCapacity.MIN_LEFT_SLOTS);
            return Math.max(BarCapacity.MIN_LEFT_SLOTS, Math.min(BarCapacity.LEFT_MEMORY, stored));
        }

        private void storeCapacity(int capacity) {
            mMeasurements.put(isPortrait(hostContext()) ? KEY_CAPACITY_PORT : KEY_CAPACITY_LAND, capacity);
        }

        /** The context whose configuration says which way the screen is turned now. */
        private Context hostContext() {
            return mHost != null ? mHost.getContext() : mAppContext;
        }

        /** Visible icon size for a recycler this wide; the LM sets only vertical padding. */
        private int iconSizeFor(int width) {
            int inner = width;
            if (mHost != null) {
                inner -= mHost.getPaddingLeft() + mHost.getPaddingRight();
            }
            return BarCapacity.leftIconSize(inner);
        }

        /**
         * A cached natural height that disagrees with icon * the XML ratio was measured with other
         * layouts or sizes: forget it once (this orientation only) so it is measured again.
         */
        private void verifyHeightCache(int width) {
            if (mHeightCacheChecked || mNaturalItemHeight <= 0 || width <= 0) {
                return;
            }
            mHeightCacheChecked = true;
            boolean portrait = isPortrait(hostContext());
            int expected = Math.round(iconSizeFor(width) * BarCapacity.leftItemRatio(portrait));
            if (Math.abs(mNaturalItemHeight - expected) > 2) {
                Log.w(LM_TAG, "cached item height " + mNaturalItemHeight + " != expected " + expected
                        + ", measuring again");
                mNaturalItemHeight = -1;
                mSlotHeight = -1;
                mMeasurements.remove(portrait ? KEY_ITEM_HEIGHT_PORT : KEY_ITEM_HEIGHT_LAND);
            }
        }

        private int loadNaturalItemHeight() {
            return mMeasurements.get(isPortrait(hostContext()) ? KEY_ITEM_HEIGHT_PORT : KEY_ITEM_HEIGHT_LAND, -1);
        }

        private void storeNaturalItemHeight(int height) {
            mMeasurements.put(isPortrait(hostContext()) ? KEY_ITEM_HEIGHT_PORT : KEY_ITEM_HEIGHT_LAND, height);
        }

        @Override
        public void onAttachedToWindow(RecyclerView view) {
            super.onAttachedToWindow(view);
            mHost = view;
        }

        @Override
        public void onDetachedFromWindow(RecyclerView view, RecyclerView.Recycler recycler) {
            super.onDetachedFromWindow(view, recycler);
            view.removeCallbacks(mCapacityCheck);
            mCapacityCheckPending = false;
            mHost = null;
        }

        @Override
        public void onMeasure(RecyclerView.Recycler recycler, RecyclerView.State state,
                              int widthSpec, int heightSpec) {
            applySpacing(View.MeasureSpec.getSize(heightSpec));
            super.onMeasure(recycler, state, widthSpec, heightSpec);
        }

        private boolean applySpacing(int total) {
            if (mNaturalItemHeight <= 0) {
                mNaturalItemHeight = loadNaturalItemHeight();
            }
            int width = getWidth() > 0 ? getWidth() : (mHost != null ? mHost.getMeasuredWidth() : 0);
            verifyHeightCache(width);
            checkCapacity(width, total);
            int count = Math.min(getItemCount(), mMaxItems);
            if (total <= 0 || count <= 0 || mNaturalItemHeight <= 0) {
                return false;
            }

            int free = total - count * mNaturalItemHeight;
            if (free <= 0) {
                mSlotHeight = total / count;
                return true;
            }

            int gap = free / (count + 1);
            int edge = gap / 2;
            mSlotHeight = mNaturalItemHeight + gap;

            if (mHost != null
                    && (mHost.getPaddingTop() != edge || mHost.getPaddingBottom() != edge)) {
                Log.d(LM_TAG, "H=" + total + " n=" + count + " h=" + mNaturalItemHeight
                        + " gap=" + gap + " slot=" + mSlotHeight + " edge=" + edge);
                mHost.setPadding(mHost.getPaddingLeft(), edge, mHost.getPaddingRight(), edge);
            }
            return true;
        }

        /**
         * Compares what this height has room for with the capacity in use. A different answer is
         * not acted on here (this runs inside measure and layout passes, whose heights can be
         * transient): one check is posted, and that one reads the height the recycler ended up with.
         */
        private void checkCapacity(int width, int height) {
            if (!mFollowsCapacity || mHost == null || mCapacityCheckPending || width <= 0 || height <= 0) {
                return;
            }
            int capacity = BarCapacity.leftCapacity(height, iconSizeFor(width));
            if (capacity != mMeasuredCapacity || shownFor(capacity) != mMaxItems) {
                mCapacityCheckPending = true;
                mHost.post(mCapacityCheck);
            }
        }

        @Override
        public void measureChildWithMargins(View child, int widthUsed, int heightUsed) {
            ViewGroup.LayoutParams lp = child.getLayoutParams();
            if (lp == null) {
                super.measureChildWithMargins(child, widthUsed, heightUsed);
                return;
            }

            if (mSlotHeight > 0) {
                lp.height = mSlotHeight;
                super.measureChildWithMargins(child, widthUsed, heightUsed);
                return;
            }

            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            super.measureChildWithMargins(child, widthUsed, heightUsed);
            int natural = child.getMeasuredHeight();
            if (natural > 0 && mNaturalItemHeight <= 0) {
                mNaturalItemHeight = natural;
                storeNaturalItemHeight(natural);
                if (applySpacing(getHeight()) && mSlotHeight > 0) {
                    lp.height = mSlotHeight;
                    super.measureChildWithMargins(child, widthUsed, heightUsed);
                }
            }
        }

        @Override
        public void onItemsChanged(RecyclerView recyclerView) {
            super.onItemsChanged(recyclerView);
            applySpacing(getHeight());
        }

        @Override
        public void onLayoutCompleted(RecyclerView.State state) {
            super.onLayoutCompleted(state);
            // The capacity can only be told once the recycler has its width and height.
            checkCapacity(getWidth(), getHeight());
        }

        public void invalidateItemMetrics() {
            mNaturalItemHeight = -1;
            mSlotHeight = -1;
            mMeasurements.remove(KEY_ITEM_HEIGHT_LEGACY, KEY_ITEM_HEIGHT_PORT, KEY_ITEM_HEIGHT_LAND,
                    KEY_CAPACITY_PORT_OLD, KEY_CAPACITY_LAND_OLD);
            requestLayout();
        }

        @Override
        public boolean canScrollVertically() {
            return getItemCount() > mMaxItems && super.canScrollVertically();
        }
    }

    public void updateWeather() {
        mHomeWeather.updateWeather();
    }

    public void showWeatherInfo() {
        mHomeWeather.showWeatherInfo();
    }

    public void onDeviceWake(String source) {
        mDeviceWake.onDeviceWake(source);
    }

    public void cancelPipWatchdog() {
        mPipStarter.cancelPipWatchdog();
    }

    public boolean canShowOverlayFab() {
        return mFab.canShowOverlayFab();
    }

    public void showOverlayFab() {
        mFab.showOverlayFab();
    }

    public void hideOverlayFab() {
        mFab.hideOverlayFab();
    }

    public void triggerAppData() {
        mAppBars.triggerAppData();
    }

    public void enableRecycler() {
        mAppBars.enableRecycler();
    }

    public void disableRecycler() {
        mAppBars.disableRecycler();
    }

    public boolean showBarItemMenu(View icon, AppListBean app, Runnable chooseApp) {
        if (mItemMenu == null) {
            mItemMenu = new ItemMenu(this);
        }
        Runnable remove = chooseApp == null
                ? () -> mAppBars.updateLeftCycle(app, true)
                : () -> mAppBars.clearHorizontalSlot(app.rowId);
        boolean opened = mItemMenu.showForBar(icon, app, remove, chooseApp);
        if (opened) endStatusPeek("bar menu");
        return opened;
    }

    public void refreshLeftCycle(AppListBean bean) {
        mAppBars.refreshLeftCycle(bean);
    }

    public void initMusicWidgetView(View musicWidgetView) {
        mMusicWidget.initMusicWidgetView(musicWidgetView);
    }

    public void refreshMusicSizes() {
        mMusicWidget.refreshSizes();
    }

    public void initMusicBarView(View musicBarView) {
        mMusicWidget.initMusicBarView(musicBarView);
    }

    public void bindMusicWidgetOnclickListener(View musicWidgetView) {
        mMusicWidget.bindMusicWidgetOnclickListener(musicWidgetView);
    }

    public void bindMusicBarOnclickListener(View musicBarView) {
        mMusicWidget.bindMusicBarOnclickListener(musicBarView);
    }

    public void preSetMusicWidgets() {
        mMusicWidget.preSetMusicWidgets();
    }

    public void initRadioWidgetView(View radioWidgetView) {
        mRadioWidget.initRadioWidgetView(radioWidgetView);
    }

    public void bindRadioWidgetOnclickListener() {
        mRadioWidget.bindRadioWidgetOnclickListener();
    }

    public void onClickWallpaperPicker(View v) {
        mWallpaperPicker.onClickWallpaperPicker(v);
    }

    /** Last radio frequency reported by the MCU, for the radio app widget. */
    public int getRadioFreqState() {
        return mRadioWidget.radioFreqState;
    }

    /** The same frequency as shown text ("87.50"). */
    public String getRadioFreq() {
        return mRadioWidget.radioFreq;
    }
}
