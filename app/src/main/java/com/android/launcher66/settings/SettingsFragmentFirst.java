package com.android.launcher66.settings;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Dialog;
import android.app.WallpaperManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Html;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;
import androidx.preference.TwoStatePreference;
import androidx.recyclerview.widget.RecyclerView;

import com.android.async.AsyncTask;
import com.android.launcher66.ColdStart;
import com.android.launcher66.DeviceIdentity;
import com.android.launcher66.LauncherApplication;
import com.android.launcher66.MediaFavoriteController;
import com.android.launcher66.R;
import com.android.launcher66.perf.BaselineProfileCompiler;
import com.syu.util.WindowHostVdClient;
import com.fyt.skin.SkinAttribute;
import com.fyt.skin.SkinUtils;

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

public class SettingsFragmentFirst extends PreferenceFragmentCompat implements Preference.OnPreferenceClickListener, PropertyChangeListener {

    // Fragment for the first window in the settings

    private SharedPreferences sharedPrefs;
    private SharedPreferences.Editor editor;
    private Context mContext;
    private final Helpers helpers = new Helpers();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private View rootView;
    private final PropertyChangeClass mPropertyChangeClass = new PropertyChangeClass();
    private ProgressDialog progressDialog;
    private CustomPreferenceColorAdapter customAdapter;
    private static final String TAG = "SettingsFragmentFirst";
    private int padding;
    private boolean initLayout;
    private boolean userLayoutBool;
    private boolean initFyt;
    private boolean userFytBool;
    private boolean nightModeBool;
    private boolean defaultWallpapersBool;
    private boolean wallpaperSet = false;
    /** The row for an OpenWeather key of the user's own (WeatherKeyRow). */
    private WeatherKeyRow weatherKeyRow;
    private boolean brightnessBool;
    /** Something that affects the brightness was changed on this screen; applied in onStop(). */
    private boolean brightnessDirty = false;
    private boolean logcatServiceBool;
    private boolean logcatServiceWakeBool;
    private boolean tickRunnableBool = false;
    private Preference settingsSecondFragment;
    private Preference oauthForYoutubeRevanced;
    private Preference youtubeRevancedKids;
    private AlertDialog alertClientIdDialog;
    private EditText clientIdEditText;
    private Preference clientIdPreference;
    private Preference oauthForSpotify;
    private WeakReference<AppListCacheDialogFragment> appListCacheDialog;
    private WeakReference<AppListAutostartDialogFragment> appListAutostartDialog;
    private Preference nightMode;
    private Preference nightModeLights;
    private PreferenceCategory wallpapersCategory;
    private SwitchPreferenceCompat defaultWallpapers;
    private Preference saveDayWallpaper;
    private Preference saveNightWallpaper;
    private SwitchPreferenceCompat brightnessPref;
    private PreferenceCategory brightnessCategory;
    private Preference dayTitle;
    private Preference nightTitle;
    private BrightnessSeekBarPreference daySeekBar;
    private BrightnessSeekBarPreference nightSeekBar;
    private PreferenceCategory correctionCategory;
    private Preference sunriseTitleAndSummary;
    private Preference sunsetTitleAndSummary;
    private CorrectionSeekBarPreference sunriseCorrectionSeekBar;
    private CorrectionSeekBarPreference sunsetCorrectionSeekBar;
    private PreferenceCategory resetNightModeCategory;
    private Preference resetNightMode;
    private Dialog loadingDialog;
    private AlertDialog alertUpdateDialog;

    /** Where Shizuku Next is released; GitHub redirects to the latest release. */
    private static final String SHIZUKU_NEXT_RELEASES_URL =
            "https://github.com/rushiranpise/Shizuku-Next/releases/latest";
    private Preference shizukuDownload;
    private Preference logcatLocationsInfo;

    private static final String KEY_BASELINE_PROFILE_SUMMARY = "baseline_profile_summary";
    private static final String KEY_BASELINE_PROFILE_RESET = "baseline_profile_reset";
    /** The second dialog of the reset, which no row opens: its name across a turn (SettingsDialogMemory). */
    private static final String TURN_BASELINE_FULL_RESET = "baseline_profile_reset_full";
    /** The offer to choose a wallpaper, which no row opens: its name across a turn (SettingsDialogMemory). */
    private static final String TURN_WALLPAPER_PICK = "wallpaper_pick_offer";
    /**
     * The plain dialogs of this screen that are open again after a turn of the screen (SettingsDialogMemory), a
     * dialog that opens over another one before that one.
     */
    private static final String[] TURN_DIALOGS = {
            TURN_BASELINE_FULL_RESET, KEY_BASELINE_PROFILE_RESET, Keys.SPOTIFY_CLIENT_ID,
            Keys.LOGCAT_SERVICE_TIMEOUT, Keys.APP_VERSION_UPDATE, Keys.OPENWEATHER_API_KEY, TURN_WALLPAPER_PICK
    };
    /** The download of an update, through a turn of the screen (HandedWork has the rule); package-private for its test. */
    static final HandedWork<VersionChecker, SettingsFragmentFirst> DOWNLOAD = new HandedWork<>();
    /** The save of the day's or the night's wallpaper, through a turn of the screen (HandedWork). */
    private static final HandedWork<SaveWallpaperTask, SettingsFragmentFirst> WALLPAPER_SAVE = new HandedWork<>();
    /** The offer to choose a wallpaper, and the time of day it is for. */
    private AlertDialog alertWallpaperPickDialog;
    private String wallpaperPickDaytime;
    private Preference baselineProfileSummary;
    private AlertDialog alertBaselineResetDialog;
    private AlertDialog alertBaselineFullResetDialog;
    private Preference logcatService;
    private Preference logcatServiceWake;
    private Preference logcatRun;
    private Preference logcatServiceTimeout;
    private AlertDialog alertLogcatServiceTimeoutDialog;
    private EditText logcatServiceTimeoutEditText;
    private CountDownTimer countDownTimer;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private VersionChecker versionChecker;
    private String latestAppVersion;
    private InputMethodManager imm;
    private RecyclerView recyclerView;

    private final LogcatWorker.StateListener logcatStateListener = (success, message) -> {
        if (!isAdded() || logcatRun == null) return;
        removeTickRunnable();
        cancelCountDownTimer();
        logcatRun.setEnabled(true);
        logcatRun.setSummary(getString(R.string.logcat_service_run_summary));
    }; 

    /**
     * A capture ended without this screen asking for it: by the time limit, or by the stop button over the
     * screens (LogcatStopButton). Told twice (when it ends and when the file is finished).
     */
    private final LogcatWorker.CaptureEndListener logcatCaptureEndListener = () -> {
        if (isAdded() && logcatRun != null) {
            showLogcatStoppedUi();
        }
    };

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        rootView = super.onCreateView(inflater, container, savedInstanceState);

        imm = (InputMethodManager) requireActivity().getSystemService(Context.INPUT_METHOD_SERVICE);

        ActionBar actionBar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (actionBar != null) {
            actionBar.setTitle(getString(R.string.launcher_settings)); 
        }

        if (loadingDialog != null && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }

        loadingDialog = new Dialog(requireContext(), SettingsDialogs.THEME);
        loadingDialog.setContentView(R.layout.dialog_loading); 
        loadingDialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        loadingDialog.setCancelable(false); // Prevent dismissing by touching outside

        return rootView;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mPropertyChangeClass.addObserver(Keys.DOWNLOAD_PERCENTAGE, this);
        // The accent of the settings (ThemeAccent) on every row as it is attached
        com.android.launcher66.AccentPainter.attach(getListView());
        // Back from a window this screen was left for: where it was (SettingsScrollMemory)
        SettingsScroll.restore(this, 1);
        if (accessibilityShortcut()) scrollToPreference(Keys.ACCESSIBILITY_SETTINGS);
        // Created again for a turn of the screen: the dialog that was open is open again (SettingsDialogMemory),
        // and a download or a save that goes on shows its dialog here (HandedWork)
        handler.post(this::reopenAfterTurn);
        handler.post(this::takeOverWork);

        setDivider(null);
        setDividerHeight(0);

        if (!LauncherApplication.isFytDevice()) {
            // Only the system bar insets: the proportions come from SettingsActivity's
            // reference density, before anything is inflated.
            recyclerView = findRecyclerView(view);
            PreferenceScaleHelper.applySystemBarInsets(recyclerView);
        }
    }

    private boolean accessibilityShortcut() {
        return getArguments() != null && getArguments().getBoolean(Keys.ACCESSIBILITY_SETTINGS);
    }

    private RecyclerView findRecyclerView(View view) {
        if (view instanceof RecyclerView) {
            return (RecyclerView) view;
        }
        if (view instanceof ViewGroup viewGroup) {
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                RecyclerView found = findRecyclerView(viewGroup.getChildAt(i));
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }


    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);

        OnBackPressedCallback callback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (accessibilityShortcut()) {
                    getParentFragmentManager().popBackStack();
                    return;
                }
                userLayoutBool = sharedPrefs.getBoolean(Keys.USER_LAYOUT, false);
                userFytBool = sharedPrefs.getBoolean(Keys.FYT_DATA, false);
                if (initLayout != userLayoutBool) {
                    helpers.setLayoutTypeChanged(true);
                }
                if (restartLauncher()) {
                    helpers.setBackFromCreator(false);
                }
                helpers.setFirstPreferenceWindow(true);
                // The brightness is applied in onStop(), which runs for every way out of this screen.
                long updateOnce = SystemClock.uptimeMillis();
                Log.d(TAG, "Saving pending updateOnce=" + updateOnce);
                mContext.getSharedPreferences("LauncherPrefs", Context.MODE_PRIVATE)
                    .edit()
                    .putLong(Keys.UPDATE_USER_PAGE, updateOnce)
                    .apply();
                requireActivity().finish();
            }
        };
        
        requireActivity().getOnBackPressedDispatcher().addCallback(this, callback);
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        this.mContext = this.getContext();
        helpers.setLayoutTypeChanged(false);
        sharedPrefs = PreferenceManager.getDefaultSharedPreferences(this.requireContext());
        editor = sharedPrefs.edit();
        initLayout = sharedPrefs.getBoolean(Keys.USER_INIT_LAYOUT, false);
        initFyt = sharedPrefs.getBoolean(Keys.FYT_DATA, false);
        addPreferencesFromResource(R.xml.launcher_preferences);
        LayoutSettings.bind(this);
        padding = SettingsActivity.dialogPadding;
        CustomNoSwitchPreference userLayout = findPreference(Keys.USER_LAYOUT);
        settingsSecondFragment = findPreference(Keys.CREATOR_FIRST);
        bindTextScale();

        Preference favoriteCache = findPreference(Keys.FAVORITE_CACHE);
        oauthForYoutubeRevanced = findPreference(Keys.OAUTH_FOR_YOUTUBE_REVANCED);
        youtubeRevancedKids = findPreference(Keys.YOUTUBE_REVANCED_KIDS);
        Preference copyPatchUrl = findPreference(Keys.COPY_PATCH_URL);
        Preference fytData = findPreference(Keys.FYT_DATA);
        if (fytData != null && !LauncherApplication.showsFytOptions()) {
            fytData.setVisible(false);
        }
        // The programme type comes from the FYT radio (com.syu.ms): there is none elsewhere
        Preference radioPty = findPreference(Keys.MUSIC_RADIO_PTY);
        if (radioPty != null && !LauncherApplication.showsFytOptions()) {
            radioPty.setVisible(false);
        }

        clientIdPreference = findPreference(Keys.SPOTIFY_CLIENT_ID);
        dialogClientIdEditText();
        oauthForSpotify = findPreference(Keys.OAUTH_FOR_SPOTIFY);
        Preference spotifyLogout = findPreference(Keys.SPOTIFY_LOGOUT);
        Preference spotifyUri = findPreference(Keys.SPOTIFY_COPY_URI);
        Preference spotifyInstruction = findPreference(Keys.SPOTIFY_INSTRUCTION);

        Preference deviceSettings = findPreference(Keys.DEVICE_SETTINGS);
        Preference notificationPreference = findPreference(Keys.NOTIFICATION_SETTINGS);
        Preference accessibilityPreference = findPreference(Keys.ACCESSIBILITY_SETTINGS);
        Preference notificationBadges = findPreference(Keys.NOTIFICATION_BADGES);
        Preference wallpaperPicker = findPreference(Keys.WALLPAPER_PICKER);
        CustomNoSwitchPreference wallpaperPickerSource = findPreference(Keys.WALLPAPER_PICKER_SOURCE);
        weatherKeyRow = new WeatherKeyRow(this, sharedPrefs);
        weatherKeyRow.bind();
        Preference launcherHomeWake = findPreference(Keys.LAUNCHER_HOME_WAKE);
        Preference launcherHomeColdStart = findPreference(Keys.LAUNCHER_HOME_COLD_START);
        Preference coldStartLastAppDelay = findPreference(Keys.COLD_START_LAST_APP_DELAY);

        baselineProfileSummary = findPreference(KEY_BASELINE_PROFILE_SUMMARY);
        Preference baselineProfileReset = findPreference(KEY_BASELINE_PROFILE_RESET);
        Preference appListAutostart = findPreference(Keys.AUTOSTART_APPS);
        Preference bootCompletedAutostart = findPreference(Keys.AUTOSTART_APPS_BY_BOOT_COMPLETED);
        Preference wakeAutostart = findPreference(Keys.WAKE_AUTOSTART_APPS);

        nightMode = findPreference(Keys.NIGHT_MODE);
        nightModeLights = findPreference(Keys.NIGHT_MODE_LIGHTS);
        wallpapersCategory = findPreference("wallpapers_category");
        defaultWallpapers = findPreference(Keys.DEFAULT_WALLPAPERS);
        saveDayWallpaper = findPreference(Keys.SAVE_DAY_WALLPAPER);
        saveNightWallpaper = findPreference(Keys.SAVE_NIGHT_WALLPAPER);
        brightnessPref = findPreference(Keys.BRIGHTNESS_PREF);
        brightnessCategory = findPreference("brightness_category");
        dayTitle = findPreference("day_title");
        nightTitle = findPreference("night_title");
        daySeekBar = findPreference(Keys.DAY_SEEK_BAR);
        nightSeekBar = findPreference(Keys.NIGHT_SEEK_BAR);
        correctionCategory = findPreference("correction_category");
        sunriseTitleAndSummary = findPreference("sunrise_title_and_summary");
        sunsetTitleAndSummary = findPreference("sunset_title_and_summary");
        sunriseCorrectionSeekBar = findPreference(Keys.SUNRISE_CORRECTION);
        sunsetCorrectionSeekBar = findPreference(Keys.SUNSET_CORRECTION);
        resetNightModeCategory = findPreference("reset_night_mode_category");
        resetNightMode = findPreference(Keys.RESET_NIGHT_MODE);

        PreferenceCategory logcatCategory = findPreference("logcat_category");
        logcatService = findPreference(Keys.LOGCAT_SERVICE);
        logcatServiceWake = findPreference(Keys.LOGCAT_SERVICE_WAKE);
        CustomNoSwitchPreference logcatFull = findPreference(Keys.LOGCAT_FULL);
        Preference logcatBoot = findPreference(Keys.BOOT_LOGCAT);
        logcatRun = findPreference(Keys.LOGCAT_SERVICE_RUN);
        logcatServiceTimeout = findPreference(Keys.LOGCAT_SERVICE_TIMEOUT);
        String logcatServiceTimeoutStr = sharedPrefs.getString(Keys.LOGCAT_SERVICE_TIMEOUT, "30");
        logcatServiceTimeout.setSummary(logcatServiceTimeoutStr);
        logcatServiceTimeoutEditText();

        versionChecker = new VersionChecker();
        PreferenceCategory appVersion = findPreference("app_version");
        Preference appVersionUpdate = findPreference(Keys.APP_VERSION_UPDATE);
        shizukuDownload = findPreference(Keys.SHIZUKU_DOWNLOAD);
        logcatLocationsInfo = findPreference(Keys.LOGCAT_LOCATIONS_INFO);

        if (userLayout != null) {
            userLayout.setOnPreferenceClickListener(this);
        }
        if (settingsSecondFragment != null) {
            settingsSecondFragment.setOnPreferenceClickListener(this);
            userLayoutBool = sharedPrefs.getBoolean(Keys.USER_LAYOUT, false);
            settingsSecondFragment.setEnabled(userLayoutBool);
            if (userLayoutBool) {
                String summaryText = getString(R.string.layout_summary_enabled);
                settingsSecondFragment.setSummary(Html.fromHtml(summaryText, Html.FROM_HTML_MODE_LEGACY));
            } else {
                String summaryText = getString(R.string.layout_summary_disabled);
                settingsSecondFragment.setSummary(Html.fromHtml(summaryText, Html.FROM_HTML_MODE_LEGACY));
            }
        }
        if (favoriteCache != null) {
            favoriteCache.setOnPreferenceClickListener(this);
        }
        if (oauthForYoutubeRevanced != null && youtubeRevancedKids != null) {
            oauthForYoutubeRevanced.setOnPreferenceClickListener(this);
            youtubeRevancedKids.setOnPreferenceClickListener(this);       
        }
        if (copyPatchUrl != null) {
            copyPatchUrl.setOnPreferenceClickListener(this);
        }
        if (clientIdPreference != null) {
            clientIdPreference.setOnPreferenceClickListener(this);
        }
        if (oauthForSpotify != null) {
            oauthForSpotify.setOnPreferenceClickListener(this);
        }
        if (spotifyLogout != null) {
            spotifyLogout.setOnPreferenceClickListener(this);
        }
        if (spotifyUri != null) {
            spotifyUri.setOnPreferenceClickListener(this);
        }
        if (spotifyInstruction != null) {
            spotifyInstruction.setOnPreferenceClickListener(this);
        }
        if (fytData != null) {
            fytData.setOnPreferenceClickListener(this);
        }
        if (deviceSettings != null) {
            deviceSettings.setOnPreferenceClickListener(this);
        }
        if (notificationPreference != null) {
            notificationPreference.setOnPreferenceClickListener(this);
        }
        if (accessibilityPreference != null) {
            accessibilityPreference.setOnPreferenceClickListener(this);
            // Not needed when the foreground app comes from the task stack (system privileges).
            accessibilityPreference.setVisible(accessibilityShortcut() || !ForegroundAppTracker.isActive());
        }
        if (notificationBadges != null) {
            notificationBadges.setOnPreferenceClickListener(this);
        }
        if (wallpaperPicker != null) {
            wallpaperPicker.setOnPreferenceClickListener(this);
        }
        if (wallpaperPickerSource != null) {
            wallpaperPickerSource.setOnPreferenceClickListener(this);
        }
        if (launcherHomeWake != null) {
            launcherHomeWake.setOnPreferenceClickListener(this);
        }
        if (launcherHomeColdStart != null) {
            launcherHomeColdStart.setOnPreferenceClickListener(this);
            // The last app is brought back only with the home screen not kept in front (ColdStart).
            // The delay is for the FYT apps that crash when opened too early: on an FYT unit, and in debug
            // builds, where every option is shown (LauncherApplication.showsFytOptions()).
            launcherHomeColdStart.setOnPreferenceChangeListener((preference, newValue) -> {
                if (coldStartLastAppDelay != null) {
                    coldStartLastAppDelay.setVisible(LauncherApplication.showsFytOptions()
                            && Boolean.FALSE.equals(newValue));
                }
                return true;
            });
        }
        if (coldStartLastAppDelay != null) {
            coldStartLastAppDelay.setVisible(LauncherApplication.showsFytOptions()
                    && !sharedPrefs.getBoolean(Keys.LAUNCHER_HOME_COLD_START, true));
        }
        // The compat reports are written by code made for FYT units: named only where they are shown
        Preference logcatNamesInfo = findPreference("logcat_names_info");
        if (logcatNamesInfo != null && !LauncherApplication.showsFytOptions()) {
            logcatNamesInfo.setSummary(
                    CompatInfoText.namesWithoutCompat(getString(R.string.logcat_names_info_summary)));
        }
        // statusText() blocks (ProfileVerifier), so it is loaded off the main thread.
        updateBaselineProfileSummary();
        if (baselineProfileReset != null) {
            baselineProfileReset.setOnPreferenceClickListener(this);
        }
        if (appListAutostart != null) {
            // What the note says about turning the apps off elsewhere depends on the device: an FYT unit has an autostart
            // in its own settings
            appListAutostart.setSummary(LauncherApplication.isFytDevice() ? R.string.autostart_apps_summary_fyt
                    : R.string.autostart_apps_summary_other);
            appListAutostart.setOnPreferenceClickListener(this);
        }
        if (wakeAutostart != null) {
            wakeAutostart.setOnPreferenceClickListener(this);
        }
        if (bootCompletedAutostart != null) {
            bootCompletedAutostart.setOnPreferenceClickListener(this);
            // BOOT_COMPLETED goes out as system, or through a VD host that may send it.
            bootCompletedAutostart.setVisible(
                    LauncherApplication.showsPrivilegedOption(ColdStart.canSendBootCompleted()));
        }
        nightMode();        
        if (logcatService != null) {
            logcatService.setOnPreferenceClickListener(this);
            logcatServiceBool = sharedPrefs.getBoolean(Keys.LOGCAT_SERVICE, LogcatDefaults.on(requireContext()));
            if (logcatServiceBool) {
                String summaryText = getString(R.string.logcat_service_summary);
                logcatService.setSummary(Html.fromHtml(summaryText, Html.FROM_HTML_MODE_LEGACY));
            } else {
                logcatService.setSummary(null);
            }
        }
        if (logcatServiceWake != null) {
            logcatServiceWake.setOnPreferenceClickListener(this);
            logcatServiceWakeBool = sharedPrefs.getBoolean(Keys.LOGCAT_SERVICE_WAKE, LogcatDefaults.on(requireContext()));
            if (logcatServiceWakeBool) {
                String summaryText = getString(LauncherApplication.isFytDevice()
                        ? R.string.logcat_service_wake_summary
                        : R.string.logcat_service_wake_summary_phone);
                logcatServiceWake.setSummary(Html.fromHtml(summaryText, Html.FROM_HTML_MODE_LEGACY));
            } else {
                logcatServiceWake.setSummary(null);
            }
        }
        if (logcatFull != null) {
            logcatFull.setOnPreferenceClickListener(this);
            // As system, or through a VD host (root or Shizuku), see LogcatWorker.
            logcatFull.setVisible(
                    LauncherApplication.showsPrivilegedOption(LogcatWorker.canCaptureAllLogs(requireContext())));
            // The boot log only works together with "log everything" (LogcatWorker), so it is
            // shown only while that is on.
            logcatFull.setOnPreferenceChangeListener((preference, newValue) -> {
                if (logcatBoot != null) {
                    logcatBoot.setVisible(LauncherApplication.showsPrivilegedOption(
                            LogcatWorker.canCaptureAllLogs(requireContext())) && Boolean.TRUE.equals(newValue));
                }
                return true;
            });
        }
        if (logcatBoot != null) {
            logcatBoot.setOnPreferenceClickListener(this);
            logcatBoot.setVisible(LauncherApplication.showsPrivilegedOption(
                    LogcatWorker.canCaptureAllLogs(requireContext())) && logcatFull != null && logcatFull.isChecked());
        }
        if (logcatRun != null) {
            logcatRun.setOnPreferenceClickListener(this);
            LogcatWorker.get().setStateListener(logcatStateListener);
            LogcatWorker.get().addCaptureEndListener(logcatCaptureEndListener);
            int delay = (int) LogcatWorker.get().getRemainingMillis();
            if (LogcatWorker.get().isActive() && delay > 0) {
                setCountDownTimer(delay);
                setTickRunnable(delay);
            } else if (LogcatWorker.get().isSaving()) {
                showLogcatSaving();
            } else {
                logcatRun.setSummary(getString(R.string.logcat_service_run_summary));
                helpers.setCountDownLogcat(0);
            }
        }
        if (logcatServiceTimeout != null) {
            logcatServiceTimeout.setOnPreferenceClickListener(this);
        }
        if (appVersion != null) {
            // Under the version: how the launcher runs here, the device and its Android, and the
            // kind of build. Which of the two apps it is shows on the update button, which names
            // the file it downloads.
            // The device line is system properties and Build fields only: no disk, no binder.
            String build = getString(com.android.launcher66.BuildConfig.DEBUG
                    ? R.string.build_type_debug : R.string.build_type_release);
            String buildLine = build;
            String deviceLine = DeviceIdentity.deviceLine();
            appVersion.setSummary(deviceLine + "\n" + buildLine);
            // The root check looks for su files on disk: off the main thread
            final Context appContext = requireContext().getApplicationContext();
            new Thread(() -> {
                final String appType = appTypeText(appContext);
                mHandler.post(() -> {
                    if (isAdded() && appVersion != null) {
                        appVersion.setSummary(appType + "\n" + buildLine + "\n" + deviceLine);
                    }
                });
            }, "AppTypeText").start();
            String currentVersion = Helpers.getAppVersion(LauncherApplication.sApp);
            appVersion.setTitle(getString(R.string.app_version, currentVersion));
            versionChecker.checkForUpdate(currentVersion, new VersionChecker.VersionCheckCallback() {
                @Override
                public void onUpdateAvailable(String latestVersion) {
                    if (isAdded()) { 
                        latestAppVersion = latestVersion;
                        if (com.android.launcher66.BuildConfig.DEBUG) {
                            // A debug build is offered the release (of the same version or a
                            // newer one) to install over it, not a newer version as such.
                            appVersion.setTitle(getString(R.string.app_version, currentVersion));
                            if (appVersionUpdate != null) {
                                appVersionUpdate.setTitle(getString(R.string.install_release_button_file,
                                        latestVersion, VersionChecker.updateFileName(latestVersion)));
                            }
                        } else {
                            appVersion.setTitle(getString(R.string.app_version_update, currentVersion, latestVersion));
                            if (appVersionUpdate != null) {
                                appVersionUpdate.setTitle(getString(R.string.update_version_button_file,
                                        VersionChecker.updateFileName(latestVersion)));
                            }
                        }
                        if (appVersionUpdate != null) {
                            appVersionUpdate.setVisible(true);
                        }
                    }
                }

                @Override
                public void onUpToDate() {
                    if (isAdded()) { 
                        appVersion.setTitle(getString(R.string.app_version, currentVersion));
                        if (appVersionUpdate != null) {
                            appVersionUpdate.setVisible(false);
                        }
                    }
                }

                @Override
                public void onError(String error) {
                    if (isAdded()) { 
                        appVersion.setTitle(getString(R.string.app_version, currentVersion));
                        if (appVersionUpdate != null) {
                            appVersionUpdate.setVisible(false);
                        }
                    }
                    Log.e(TAG, error); 
                }
            });
        }
        if (appVersionUpdate != null) {
            appVersionUpdate.setOnPreferenceClickListener(this);
        }
        if (shizukuDownload != null) {
            shizukuDownload.setOnPreferenceClickListener(this);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        // A list that was kept has its position; what was kept for it is not needed (SettingsScrollMemory)
        SettingsScrollMemory.takeFor(1);
        retryPendingWallpaperSave();
        if (oauthForYoutubeRevanced != null && youtubeRevancedKids != null) {
            FytRating.syncPreference(requireContext(), oauthForYoutubeRevanced, youtubeRevancedKids);
            // Drawn again after each answer of the starter (or its silence)
            FytRating.setStateListener(() -> {
                if (isAdded() && oauthForYoutubeRevanced != null) {
                    FytRating.syncPreference(requireContext(), oauthForYoutubeRevanced, youtubeRevancedKids);
                }
            });
            // Back from the bridge: its answer is asked for at once, and if it does not come the whole
            // sequence of the starter runs
            if (FytRating.consumeOpenedFromSettings()) {
                FytRatingBridgeStarter.start(requireContext(), "settings");
            }
        }
        // The browser is a task of its own, so coming back from the Spotify
        // sign-in lands here and nowhere else. Everything drawn is read from
        // SharedPreferences, so unlike the call above there is nothing to wait
        // for and no background refresh to start.
        SpotifyRating.syncPreference(requireContext(), clientIdPreference, oauthForSpotify);
        // The sign-in ends on a background thread, possibly after this screen was resumed: the
        // summary follows the tokens and the exchange instead of waiting for the next resume.
        SpotifyRating.setStateListener(() ->
                SpotifyRating.syncPreference(requireContext(), clientIdPreference, oauthForSpotify));
        PreferenceManager.getDefaultSharedPreferences(requireContext())
                .registerOnSharedPreferenceChangeListener(mSpotifyStateListener);
        updateShizukuDownload();
        updateLastCrashReport();
    }

    private final SharedPreferences.OnSharedPreferenceChangeListener mSpotifyStateListener =
            (sharedPreferences, key) -> {
                if (Keys.SPOTIFY_REFRESH_TOKEN.equals(key) || Keys.SPOTIFY_ACCESS_TOKEN.equals(key)
                        || Keys.SPOTIFY_TOKEN_EXPIRY.equals(key) || Keys.SPOTIFY_CLIENT_ID.equals(key)) {
                    if (isAdded()) {
                        SpotifyRating.syncPreference(requireContext(), clientIdPreference, oauthForSpotify);
                    }
                }
            };

    @Override
    public void onPause() {
        SettingsScroll.keep(this, 1);
        SpotifyRating.setStateListener(null);
        FytRating.setStateListener(null);
        if (getContext() != null) {
            PreferenceManager.getDefaultSharedPreferences(getContext())
                    .unregisterOnSharedPreferenceChangeListener(mSpotifyStateListener);
        }
        super.onPause();
    }

    @Override
    public void onStop() {
        super.onStop();
        // Every way out of this screen passes here: back, home, recents, another settings screen.
        // The brightness used to be set only on back, only when the launcher was not restarted, and
        // without checking the dynamic brightness switch. DayNightBrightness checks both switches.
        if (brightnessDirty) {
            brightnessDirty = false;
            DayNightBrightness.applyForCurrentState(LauncherApplication.sApp, "settings closed");
        }
    }

    private void nightMode() {
        if (nightNonNull()) {
            nightMode.setOnPreferenceClickListener(this);
            handler.post(updateSummary);
            nightModeBool = sharedPrefs.getBoolean(Keys.NIGHT_MODE, false);
            if (nightModeLights != null) {
                nightModeLights.setOnPreferenceClickListener(this);
                nightModeLights.setVisible(nightModeBool && LauncherApplication.showsFytOptions());
            }
            correctionCategory.setVisible(nightModeBool);
            sunriseCorrectionSeekBar.setVisible(nightModeBool);
            sunsetCorrectionSeekBar.setVisible(nightModeBool);
            sunriseTitleAndSummary.setVisible(nightModeBool);
            sunsetTitleAndSummary.setVisible(nightModeBool);
            correctionSeekBar(sunriseCorrectionSeekBar);
            correctionSeekBar(sunsetCorrectionSeekBar);
            wallpapersCategory.setVisible(nightModeBool);
            defaultWallpapers.setVisible(nightModeBool);
            brightnessCategory.setVisible(nightModeBool);            
        }
        if (wallpapersNonNull()) {
            defaultWallpapers.setOnPreferenceClickListener(this);
            saveDayWallpaper.setOnPreferenceClickListener(this);
            saveNightWallpaper.setOnPreferenceClickListener(this);
            defaultWallpapersBool = sharedPrefs.getBoolean(Keys.DEFAULT_WALLPAPERS, true);
            if (wallpaperBoolean()) {
                saveDayWallpaper.setVisible(true);
                saveNightWallpaper.setVisible(true);                
            } else {
                saveDayWallpaper.setVisible(false);
                saveNightWallpaper.setVisible(false);  
            }
        }
        if (brightnessNonNull()) {
            brightnessPref.setOnPreferenceClickListener(this);
            brightnessBool = sharedPrefs.getBoolean(Keys.BRIGHTNESS_PREF, false);
            daySeekBar.setVisible(brightnessBool);
            nightSeekBar.setVisible(brightnessBool);
            dayTitle.setVisible(brightnessBool);
            nightTitle.setVisible(brightnessBool);
            // Before the listeners are set, so that this does not count as a change by the user.
            storeBrightnessDefault(daySeekBar, Keys.DAY_SEEK_BAR, DayNightBrightness.DEFAULT_DAY);
            storeBrightnessDefault(nightSeekBar, Keys.NIGHT_SEEK_BAR, DayNightBrightness.DEFAULT_NIGHT);
            brightnessSeekBar(daySeekBar);
            brightnessSeekBar(nightSeekBar);
        }
        if (resetNightMode != null && resetNightModeCategory != null) {
            resetNightMode.setOnPreferenceClickListener(this);
            resetNightMode.setVisible(nightModeBool);
            resetNightModeCategory.setVisible(nightModeBool);
        }         
    }

    /**
     * "Settings text size" (SettingsTextScale): the title row shows the value while the slider moves; when it is let go
     * the settings are made again with the new size, at the place of the list they were at (the list keeps its place
     * through recreate()).
     */
    private void bindTextScale() {
        final Preference title = findPreference(SettingsTextScale.KEY + "_title");
        SettingsTextScaleSeekBarPreference slider = findPreference(SettingsTextScale.KEY);
        if (title == null || slider == null) {
            return;
        }
        title.setSummary(getString(R.string.settings_text_scale_value, slider.getValue()));
        slider.setListener(new SettingsTextScaleSeekBarPreference.Listener() {
            @Override
            public void onMoved(int percent) {
                title.setSummary(getString(R.string.settings_text_scale_value, percent));
            }

            @Override
            public void onChosen(int percent) {
                Log.i(TAG, "Settings text size: " + percent + " %, the settings are made again");
                if (getActivity() != null) {
                    getActivity().recreate();
                }
            }
        });
    }

    @NonNull
    @Override
    protected RecyclerView.Adapter onCreateAdapter(@NonNull PreferenceScreen preferenceScreen) {
        // The creator's row is off with "Stock layout": the adapter dims it as every row that is off (SettingsRowDim)
        customAdapter = new CustomPreferenceColorAdapter(this);
        return customAdapter;
    }

    @Override
    public boolean onPreferenceClick(@NonNull Preference preference) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 0, 80, 0);
        switch (preference.getKey()) {
            case Keys.USER_LAYOUT:
                userLayoutBool = sharedPrefs.getBoolean(Keys.USER_LAYOUT, false);
                settingsSecondFragment.setEnabled(userLayoutBool);
                if (userLayoutBool) {
                    String summaryText = getString(R.string.layout_summary_enabled);
                    settingsSecondFragment.setSummary(Html.fromHtml(summaryText, Html.FROM_HTML_MODE_LEGACY));
                } else {
                    String summaryText = getString(R.string.layout_summary_disabled);
                    settingsSecondFragment.setSummary(Html.fromHtml(summaryText, Html.FROM_HTML_MODE_LEGACY));
                    editor.putString(Keys.START_PAGE, "1");
                    editor.putInt(Keys.PIP_FIRST_SCREEN, 1);
                    editor.apply(); 
                }
                break;
            case Keys.CREATOR_FIRST:
                SettingsScrollMemory.betweenScreens();
                requireActivity().getSupportFragmentManager().beginTransaction().replace(android.R.id.content, new SettingsFragmentSecond()).commit();
                break;
            case Keys.NOTIFICATION_BADGES:
                requireActivity().getSupportFragmentManager().beginTransaction()
                        .replace(android.R.id.content, new NotificationBadgesFragment()).commit();
                break;
            case Keys.OAUTH_FOR_YOUTUBE_REVANCED:
                FytRating.handlePreferenceClick(requireActivity());
                break;
            case Keys.YOUTUBE_REVANCED_KIDS:
                MediaFavoriteController.refreshWidget(requireContext());
                break;
            case Keys.COPY_PATCH_URL:
                ClipboardManager clipboard = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData clip = ClipData.newPlainText("URL", "https://raw.githubusercontent.com/vasyl91/Expose-like-status-in-MediaSession/main/patches-bundle.json");
                if (clipboard != null) {
                    clipboard.setPrimaryClip(clip);
                    Toast.makeText(LauncherApplication.sApp, R.string.url_copied, Toast.LENGTH_SHORT).show();
                }
                break;
            case Keys.SPOTIFY_CLIENT_ID:
                alertClientIdDialog = displayClientIdDialog().create();

                alertClientIdDialog.setOnShowListener(dialog -> {
                    Button negativeButtonClientId = alertClientIdDialog.getButton(DialogInterface.BUTTON_NEGATIVE);
                    negativeButtonClientId.setLayoutParams(params);

                    ViewGroup.LayoutParams editClientIdTextParams = clientIdEditText.getLayoutParams();
                    if (editClientIdTextParams instanceof ViewGroup.MarginLayoutParams clientIdParams) {
                        clientIdParams.setMargins(padding, padding, padding, padding);
                        clientIdEditText.setLayoutParams(clientIdParams);
                    }

                    clientIdEditText.requestFocus();
                    imm.showSoftInput(clientIdEditText, InputMethodManager.SHOW_IMPLICIT);
                    clientIdEditText.setSelection(clientIdEditText.getText().length());
                });

                // One field: the keyboard opens with the dialog (DialogKeyboard)
                DialogKeyboard.openFor(alertClientIdDialog, clientIdEditText);
                alertClientIdDialog.show();
                break;                
            case Keys.OAUTH_FOR_SPOTIFY:
                // The missing Client ID check lives in SpotifyRating, not
                // here. startLogin has to repeat it anyway - it is public and
                // reachable from elsewhere - and two copies of one rule are
                // two copies that can drift.
                SpotifyRating.handlePreferenceClick(requireContext());
                break;
            case Keys.SPOTIFY_LOGOUT:
                SpotifyRating.logout(requireContext());
                SpotifyRating.syncPreference(requireContext(), clientIdPreference, oauthForSpotify);
                // The favorite button is drawn from the Spotify account while
                // one is linked, so it has to be redrawn now that none is.
                MediaFavoriteController.refreshWidget(requireContext());
                Toast.makeText(
                        LauncherApplication.sApp,
                        R.string.spotify_logged_out,
                        Toast.LENGTH_SHORT).show();
                break;            
            case Keys.SPOTIFY_COPY_URI:
                ClipboardManager clipboardUri = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData clipUri = ClipData.newPlainText("Spotify callback URI", "launcher66://spotify-callback");
                if (clipboardUri != null) {
                    clipboardUri.setPrimaryClip(clipUri);
                    Toast.makeText(LauncherApplication.sApp, R.string.uri_copied, Toast.LENGTH_SHORT).show();
                }
                break;            
            case Keys.SPOTIFY_INSTRUCTION:
                requireActivity().getSupportFragmentManager().beginTransaction().replace(android.R.id.content, new SpotifyGuide()).commit();
                break;
            case Keys.FAVORITE_CACHE:
                AppListCacheDialogFragment cachePrevious =
                        (appListCacheDialog != null) ? appListCacheDialog.get() : null;
                if (cachePrevious != null && cachePrevious.isShowing()) {
                    cachePrevious.dismiss();
                }
                AppListCacheDialogFragment cacheDialog = new AppListCacheDialogFragment();
                appListCacheDialog = new WeakReference<>(cacheDialog);
                cacheDialog.show(requireActivity().getSupportFragmentManager(),
                        AppListCacheDialogFragment.TAG);
                break;
            case Keys.DEVICE_SETTINGS:
                Intent intentSettings = new Intent(Settings.ACTION_SETTINGS);
                intentSettings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                startActivity(intentSettings);
                break;
            case Keys.NOTIFICATION_SETTINGS:
                Intent intentNoti = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
                intentNoti.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                startActivity(intentNoti);
                break;
            case Keys.ACCESSIBILITY_SETTINGS:
                Intent service = new Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
                        .putExtra(Intent.EXTRA_COMPONENT_NAME, new android.content.ComponentName(
                                requireContext(), StateAccessibilityService.class).flattenToString());
                try { startActivity(service); }
                catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
                    startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                }
                break;
            case Keys.WALLPAPER_PICKER:
                onClickWallpaperPicker(rootView);
                break;
            case Keys.AUTOSTART_APPS:
            case Keys.WAKE_AUTOSTART_APPS:
                // One dialog for both lists, one at a time; its argument names the list it edits.
                AppListAutostartDialogFragment autostartPrevious =
                        (appListAutostartDialog != null) ? appListAutostartDialog.get() : null;
                if (autostartPrevious != null && autostartPrevious.isShowing()) {
                    autostartPrevious.dismiss();
                }
                AppListAutostartDialogFragment autostartDialog = AppListAutostartDialogFragment.newInstance(
                        Keys.WAKE_AUTOSTART_APPS.equals(preference.getKey())
                                ? AppListAutostartDialogFragment.KEY_WAKE_AUTOSTART_APPS
                                : AppListAutostartDialogFragment.KEY_AUTOSTART_APPS);
                appListAutostartDialog = new WeakReference<>(autostartDialog);
                autostartDialog.show(requireActivity().getSupportFragmentManager(),
                        AppListAutostartDialogFragment.TAG);
                break;
            case Keys.NIGHT_MODE_LIGHTS:
                // Applied right away; on the way back from the settings NightModeService refreshes anyway.
                if (sharedPrefs.getBoolean(Keys.NIGHT_MODE_LIGHTS, false)) {
                    HeadlightNightMode.onSwitchChanged(requireContext());
                } else {
                    NightModeService.startSunTaskForSavedLocation(requireContext(), "lights switch off");
                }
                break;
            case Keys.NIGHT_MODE:
                brightnessDirty = true;
                nightModeBool = sharedPrefs.getBoolean(Keys.NIGHT_MODE, false);
                handler.post(updateSummary);
                if (nightModeLights != null) {
                    nightModeLights.setVisible(nightModeBool && LauncherApplication.showsFytOptions());
                }
                correctionCategory.setVisible(nightModeBool);
                sunriseTitleAndSummary.setVisible(nightModeBool);
                sunsetTitleAndSummary.setVisible(nightModeBool);
                sunriseCorrectionSeekBar.setVisible(nightModeBool);
                sunsetCorrectionSeekBar.setVisible(nightModeBool);
                wallpapersCategory.setVisible(nightModeBool);
                defaultWallpapers.setVisible(nightModeBool);
                defaultWallpapersBool = sharedPrefs.getBoolean(Keys.DEFAULT_WALLPAPERS, true);
                if (wallpaperBoolean()) {
                    saveDayWallpaper.setVisible(true);
                    saveNightWallpaper.setVisible(true);                
                } else {
                    saveDayWallpaper.setVisible(false);
                    saveNightWallpaper.setVisible(false);  
                } 
                brightnessCategory.setVisible(nightModeBool);
                brightnessPref.setVisible(nightModeBool);
                brightnessBool = sharedPrefs.getBoolean(Keys.BRIGHTNESS_PREF, false);
                dayTitle.setVisible(nightModeBool && brightnessBool);
                nightTitle.setVisible(nightModeBool && brightnessBool);
                daySeekBar.setVisible(nightModeBool && brightnessBool);
                nightSeekBar.setVisible(nightModeBool && brightnessBool);
                resetNightModeCategory.setVisible(nightModeBool);
                resetNightMode.setVisible(nightModeBool);
                break;
            case Keys.DEFAULT_WALLPAPERS:
                wallpaperSet = true;
                defaultWallpapersBool = sharedPrefs.getBoolean(Keys.DEFAULT_WALLPAPERS, true);
                if (wallpaperBoolean()) {
                    saveDayWallpaper.setVisible(true);
                    saveNightWallpaper.setVisible(true);                
                } else {
                    saveDayWallpaper.setVisible(false);
                    saveNightWallpaper.setVisible(false);  
                }
                break;
            case Keys.SAVE_DAY_WALLPAPER:
                helpers.setCorrectionChanged(true);
                wallpaperSet = true;
                startWallpaperSave("Day");
                break;
            case Keys.SAVE_NIGHT_WALLPAPER:
                helpers.setCorrectionChanged(true);
                wallpaperSet = true;
                startWallpaperSave("Night");
                break;
            case Keys.BRIGHTNESS_PREF:
                brightnessDirty = true;
                brightnessBool = sharedPrefs.getBoolean(Keys.BRIGHTNESS_PREF, false);
                dayTitle.setVisible(brightnessBool);
                nightTitle.setVisible(brightnessBool);
                daySeekBar.setVisible(brightnessBool);
                nightSeekBar.setVisible(brightnessBool);
                break;
            case Keys.RESET_NIGHT_MODE:
                sunriseCorrectionSeekBar.resetPosition();
                sunsetCorrectionSeekBar.resetPosition();
                daySeekBar.resetPosition(DayNightBrightness.DEFAULT_DAY);
                nightSeekBar.resetPosition(DayNightBrightness.DEFAULT_NIGHT);
                handler.post(updateSummary);
                helpers.setCorrectionChanged(true);
                helpers.setLayoutTypeChanged(true);
                // The titles used to stay visible above the hidden seek bars.
                dayTitle.setVisible(false);
                nightTitle.setVisible(false);
                daySeekBar.setVisible(false);
                nightSeekBar.setVisible(false);
                saveDayWallpaper.setVisible(false);
                saveNightWallpaper.setVisible(false); 
                defaultWallpapers.setChecked(true);
                brightnessPref.setChecked(false);
                break;
            case Keys.LOGCAT_SERVICE:
                logcatServiceBool = sharedPrefs.getBoolean(Keys.LOGCAT_SERVICE, LogcatDefaults.on(requireContext()));
                if (logcatServiceBool) {
                    String summaryText = getString(R.string.logcat_service_summary);
                    logcatService.setSummary(Html.fromHtml(summaryText, Html.FROM_HTML_MODE_LEGACY));
                } else {
                    logcatService.setSummary(null);
                }
                break;
            case Keys.LOGCAT_SERVICE_WAKE:
                logcatServiceWakeBool = sharedPrefs.getBoolean(Keys.LOGCAT_SERVICE_WAKE, LogcatDefaults.on(requireContext()));
                if (logcatServiceWakeBool) {
                    String summaryText = getString(LauncherApplication.isFytDevice()
                            ? R.string.logcat_service_wake_summary
                            : R.string.logcat_service_wake_summary_phone);
                    logcatServiceWake.setSummary(Html.fromHtml(summaryText, Html.FROM_HTML_MODE_LEGACY));
                } else {
                    logcatServiceWake.setSummary(null);
                }
                break;
            case Keys.LOGCAT_SERVICE_RUN:
                if (!LogcatWorker.get().isActive()) {
                    startLogcatRun();
                    int logcatTimeout = (int) LogcatWorker.get().getRemainingMillis();
                    if (logcatTimeout > 0) {
                        setCountDownTimer(logcatTimeout);
                        setTickRunnable(logcatTimeout);
                    }
                } else {
                    stopLogcatRun();
                }
                break;
            case Keys.LOGCAT_SERVICE_TIMEOUT:
                alertLogcatServiceTimeoutDialog = displayLogcatServiceTimeoutDialog().create();
                // One field: the keyboard opens with the dialog (DialogKeyboard)
                DialogKeyboard.openFor(alertLogcatServiceTimeoutDialog, logcatServiceTimeoutEditText);
                alertLogcatServiceTimeoutDialog.show();

                Button negativeButtonL = alertLogcatServiceTimeoutDialog.getButton(DialogInterface.BUTTON_NEGATIVE);
                negativeButtonL.setLayoutParams(params);

                ViewGroup.LayoutParams editLogcatTextParams = logcatServiceTimeoutEditText.getLayoutParams();
                if (editLogcatTextParams instanceof ViewGroup.MarginLayoutParams marginParams) {
                    marginParams.setMargins(padding, padding, padding, padding);
                    logcatServiceTimeoutEditText.setLayoutParams(marginParams);
                }

                logcatServiceTimeoutEditText.requestFocus();
                imm.showSoftInput(logcatServiceTimeoutEditText, InputMethodManager.SHOW_IMPLICIT);
                logcatServiceTimeoutEditText.setSelection(logcatServiceTimeoutEditText.getText().length());
                break;
            case KEY_BASELINE_PROFILE_RESET:
                showBaselineResetDialog();
                break;
            case Keys.SHIZUKU_DOWNLOAD:
                ReleasesPage.open(requireContext(), SHIZUKU_NEXT_RELEASES_URL, TAG);
                break;
            case Keys.APP_VERSION_UPDATE:
                alertUpdateDialog = displayDownloadConfirmationDialog().create();
                alertUpdateDialog.show();
                Button negativeUpdateButton = alertUpdateDialog.getButton(DialogInterface.BUTTON_NEGATIVE);
                LinearLayout.LayoutParams paramsUpdate = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
                paramsUpdate.setMargins(0, 0, 80, 0);
                negativeUpdateButton.setLayoutParams(paramsUpdate);
                break;
            default:
                break;
        }
        return false;
    }



    @Override
    public void onDestroyView() {
        // Gone for a turn of the screen: the dialog that is open comes back with the new screen
        DialogTurn.keep(this, 1, TURN_DIALOGS, this::turnDialog, this::turnArg);
        super.onDestroyView();
        handler.removeCallbacksAndMessages(null);
        mHandler.removeCallbacksAndMessages(null);
        // cancelAll() clears the callback references before trying to stop the tasks.
        // Those references (VersionChecker$1.val$callback -> SettingsFragmentFirst$2
        // -> this$0) held this fragment on the 'pool-4-thread-1' stack for as long as
        // the HTTP request ran. The download's callback holds no screen now (DownloadToScreen).
        boolean turning = getActivity() != null && getActivity().isChangingConfigurations();
        VersionChecker download = DOWNLOAD.job();
        if (versionChecker != null && versionChecker != download) {
            versionChecker.cancelAll();
        }
        if (download != null) {
            if (turning || download.isInstalling()) {
                // Ackpine needs its session listener until the install reaches a terminal state.
                download.cancelCheck();
                DOWNLOAD.leave(this);
            } else {
                download.cancelAll();
                DOWNLOAD.end();
            }
        }
        versionChecker = null;
        progressDialogDismiss();
        // A save goes on in any case; its end goes to a screen that is there then, or to none
        WALLPAPER_SAVE.leave(this);
        removeTickRunnable();
        cancelCountDownTimer();
        LogcatWorker.get().clearStateListener(logcatStateListener);
        LogcatWorker.get().removeCaptureEndListener(logcatCaptureEndListener);
        dismissDialogs();
        mPropertyChangeClass.deleteObserver(Keys.DOWNLOAD_PERCENTAGE, this);
        
        SkinAttribute skinAttribute = SkinUtils.getSkinAttr();
        if (skinAttribute != null) {
            skinAttribute.clear();
        }

        recyclerView = null;
        rootView = null;
    }

    @Override
    public void onDestroy() {
        clearPreferenceListeners(getPreferenceScreen());
        imm = null;
        super.onDestroy();
    }

    private void clearPreferenceListeners(PreferenceGroup group) {
        if (group == null) return;
        
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            Preference p = group.getPreference(i);
            p.setOnPreferenceClickListener(null);
            
            if (p instanceof PreferenceGroup) {
                clearPreferenceListeners((PreferenceGroup) p);
            }
        }
    }

    public void setCountDownTimer(int delay) {
        cancelCountDownTimer();
        final Context appContext = requireContext().getApplicationContext();

        countDownTimer = new CountDownTimer(delay, 1000) {
            public void onTick(long millisUntilFinished) {
                int remainingTime = (int) (millisUntilFinished / 1000);
                int hours = remainingTime / 3600;
                int remainingSeconds = remainingTime % 3600;
                int minutes = remainingSeconds / 60;
                int seconds = remainingSeconds % 60;
                String timeFormat = String.format("%02d:%02d:%02d", hours, minutes, seconds);

                // Use application context which is always available
                String summary = appContext.getString(
                        R.string.logcat_service_run_working,
                        timeFormat
                );

                // Only update UI if fragment is still active
                if (isAdded()) {
                    logcatRun.setSummary(summary);
                }
            }

            public void onFinish() {
                if (isAdded()) {
                    String summary = appContext.getString(
                            R.string.logcat_service_run_working,
                            "00:00:00"
                    );
                    logcatRun.setSummary(summary);
                }
            }
        }.start();
    }

    public void cancelCountDownTimer() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }
    }

    public void setTickRunnable(int delay) {
        if (!tickRunnableBool) {
            mHandler.postDelayed(tickRunnable, delay);
            tickRunnableBool = true;
        } 
    }

    public void removeTickRunnable() {
        if (tickRunnableBool) {
            mHandler.removeCallbacks(tickRunnable);
            tickRunnableBool = false; 
        } 
    }

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            cancelCountDownTimer();
            removeTickRunnable();
            if (LogcatWorker.get().isSaving()) {
                showLogcatSaving();
                return;
            }
            logcatRun.setEnabled(true);
            logcatRun.setSummary(getString(R.string.logcat_service_run_summary));
        }
    };

    /** The capture has ended and still writes what it read up to then; its listener re-enables. */
    private void showLogcatSaving() {
        logcatRun.setEnabled(false);
        logcatRun.setSummary(getString(R.string.logcat_service_saving));
    }

    public void startLogcatRun() {
        LogcatWorker.get().start(requireContext(), LogcatWorker.Mode.FROM_NOW, LogcatWorker.Trigger.MANUAL);
        // A capture started by hand only: the stop button over the screens the user goes on to try
        LogcatStopButton.show(requireContext().getApplicationContext());
    }

    public void stopLogcatRun() {
        LogcatWorker.get().stop(true, requireContext());
        showLogcatStoppedUi();
    }

    private void showLogcatStoppedUi() {
        removeTickRunnable();
        cancelCountDownTimer();
        if (LogcatWorker.get().isSaving()) {
            showLogcatSaving();
        } else {
            logcatRun.setSummary(getString(R.string.logcat_service_run_summary));
        }
    }

    private void logcatServiceTimeoutEditText() {
        logcatServiceTimeoutEditText = new EditText(this.getContext());
        logcatServiceTimeoutEditText.setInputType(InputType.TYPE_CLASS_NUMBER);
        logcatServiceTimeoutEditText.setImeOptions(EditorInfo.IME_ACTION_DONE);
        logcatServiceTimeoutEditText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                saveLogcatServiceTimeout();
                alertLogcatServiceTimeoutDialog.dismiss();
            }
            return false;
        });
    }
    
    private void brightnessSeekBar(BrightnessSeekBarPreference seekPreference) {
        // Applied once, when the user leaves this screen (onStop()), not while the bar is dragged.
        seekPreference.setOnSeekBarProgressChangeListener(progress -> brightnessDirty = true);
    }

    /**
     * BrightnessSeekBarPreference shows 0 for a value that was never saved (it ignores
     * android:defaultValue), while the brightness code used defaults of its own (70 for the day).
     * Saving the shared default once makes the bar show the value that is actually applied.
     */
    private void storeBrightnessDefault(BrightnessSeekBarPreference seekPreference, String key, int value) {
        if (!sharedPrefs.contains(key)) {
            seekPreference.resetPosition(value);
        }
    }
    
    private void correctionSeekBar(CorrectionSeekBarPreference seekPreference) {
        seekPreference.setOnSeekBarProgressChangeListener(progress -> {
            handler.post(updateSummary);
            helpers.setCorrectionChanged(true);
        });
    }

    private final Runnable updateSummary = new Runnable() {
        @Override
        public void run() {
            if (nightMode instanceof TwoStatePreference) {
                ((TwoStatePreference) nightMode).setSummaryOn(nightModeSumary());
            }
        }        

        private String nightModeSumary() {
            String sunriseStr = sharedPrefs.getString("sunrise", "");
            String sunsetStr = sharedPrefs.getString("sunset", "");
            String nightModeStr = getString(R.string.night_mode_summary, sunriseStr, sunsetStr);
            nightModeBool = sharedPrefs.getBoolean(Keys.NIGHT_MODE, false);
            if (nightModeBool) {
                long sunriseCorrectionValue = sharedPrefs.getInt(Keys.SUNRISE_CORRECTION, 0) * 60000L;
                long sunsetCorrectionValue = sharedPrefs.getInt(Keys.SUNSET_CORRECTION, 0) * 60000L;
                String correctionStr;
                if (sunriseCorrectionValue != 0 && sunsetCorrectionValue != 0) {
                    sunriseTitleAndSummary.setSummary(getString(R.string.user_sunrise, correctTime(sunriseStr, sunriseCorrectionValue)));
                    sunsetTitleAndSummary.setSummary(getString(R.string.user_sunset, correctTime(sunsetStr, sunsetCorrectionValue)));
                    correctionStr = nightModeStr + getString(R.string.summary_correction_sunrise, correctTime(sunriseStr, sunriseCorrectionValue)) + getString(R.string.summary_correction_sunset, correctTime(sunsetStr, sunsetCorrectionValue));
                    return correctionStr;
                } else if (sunriseCorrectionValue != 0 && sunsetCorrectionValue == 0) {
                    sunriseTitleAndSummary.setSummary(getString(R.string.user_sunrise, correctTime(sunriseStr, sunriseCorrectionValue)));
                    sunsetTitleAndSummary.setSummary(getString(R.string.user_sunset, sunsetStr));
                    correctionStr = nightModeStr + getString(R.string.summary_correction_sunrise, correctTime(sunriseStr, sunriseCorrectionValue));
                    return correctionStr;
                } else if (sunriseCorrectionValue == 0 && sunsetCorrectionValue != 0) {
                    sunriseTitleAndSummary.setSummary(getString(R.string.user_sunrise, sunriseStr));
                    sunsetTitleAndSummary.setSummary(getString(R.string.user_sunset, correctTime(sunsetStr, sunsetCorrectionValue)));
                    correctionStr = nightModeStr + getString(R.string.summary_correction_sunset, correctTime(sunsetStr, sunsetCorrectionValue));
                    return correctionStr;
                } else {
                    sunriseTitleAndSummary.setSummary(getString(R.string.user_sunrise, sunriseStr));
                    sunsetTitleAndSummary.setSummary(getString(R.string.user_sunset, sunsetStr));
                }
            }
            return nightModeStr;
        }
    };
    
    public static String correctTime(String time, long milliseconds) {
        String[] parts = time.split(":");
        int hours;
        int minutes;
        int seconds;
        try {
            hours = Integer.parseInt(parts[0]);
            minutes = Integer.parseInt(parts[1]);
            seconds = Integer.parseInt(parts[2]);
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
            // Times not calculated yet (""): this threw on the main thread from updateSummary.
            return time;
        }

        long totalTimeMillis = TimeUnit.HOURS.toMillis(hours)
                + TimeUnit.MINUTES.toMillis(minutes)
                + TimeUnit.SECONDS.toMillis(seconds);

        totalTimeMillis += milliseconds;
        
        totalTimeMillis = totalTimeMillis % TimeUnit.DAYS.toMillis(1); // Ensure it stays within 24 hours
        if (totalTimeMillis < 0) {
            totalTimeMillis += TimeUnit.DAYS.toMillis(1); // Handle negative values
        }

        long hoursResult = TimeUnit.MILLISECONDS.toHours(totalTimeMillis);
        long minutesResult = TimeUnit.MILLISECONDS.toMinutes(totalTimeMillis) % 60;
        long secondsResult = TimeUnit.MILLISECONDS.toSeconds(totalTimeMillis) % 60;

        return String.format("%02d:%02d:%02d", hoursResult, minutesResult, secondsResult);
    }

    private boolean wallpaperBoolean() {
        return nightModeBool && !defaultWallpapersBool;
    }

    private boolean nightNonNull() {
        return nightMode != null 
        && correctionCategory != null 
        && sunriseCorrectionSeekBar != null 
        && sunsetCorrectionSeekBar != null 
        && wallpapersCategory != null 
        && defaultWallpapers != null 
        && brightnessCategory != null;
    }

    private boolean wallpapersNonNull() {
        return defaultWallpapers != null
        && saveDayWallpaper != null
        && saveNightWallpaper != null;
    }

    private boolean brightnessNonNull() {
        return brightnessPref != null
        && daySeekBar != null
        && nightSeekBar != null;
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        if (evt.getPropertyName().equals(Keys.DOWNLOAD_PERCENTAGE)) {
            int progress = (int) evt.getNewValue();
            if (progressDialog != null) {
                progressDialog.updateProgress(progress);
            }
        } 
    }

    private void downloadAndInstall() {
        // Without leave to install unknown apps the download would end in a refused install:
        // the screen to give it first, then the update again.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !LauncherApplication.hasSystemPrivileges()
                && !requireContext().getPackageManager().canRequestPackageInstalls()) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        android.net.Uri.parse("package:" + requireContext().getPackageName())));
                Toast.makeText(LauncherApplication.sApp, R.string.update_allow_install, Toast.LENGTH_LONG).show();
                return;
            } catch (android.content.ActivityNotFoundException e) {
                Log.w(TAG, "No screen to allow installing unknown apps, trying the update anyway", e);
            }
        }
        if (DOWNLOAD.running()) {
            // One download at a time; its dialog is on the screen already
            return;
        }
        DOWNLOAD.start(versionChecker, latestAppVersion, this);
        versionChecker.downloadAndInstallApk(LauncherApplication.sApp, latestAppVersion,
                new DownloadToScreen(versionChecker));
    }

    /** The download's progress for the progress dialog. */
    private void showDownloadProgress(int progress) {
        mPropertyChangeClass.setInt(Keys.DOWNLOAD_PERCENTAGE, progress);
    }

    /**
     * The download's callbacks, held by the download for as long as it runs. They keep no screen: they ask DOWNLOAD
     * for the screen of now, which a turn of the screen replaces (HandedWork). Everything on the main thread.
     */
    static final class DownloadToScreen implements VersionChecker.DownloadCallback {
        private final Handler main = new Handler(Looper.getMainLooper());
        private final VersionChecker job;

        DownloadToScreen(VersionChecker job) {
            this.job = job;
        }

        /** The screen of now, while this download is the one that runs; null otherwise. */
        private SettingsFragmentFirst screen() {
            SettingsFragmentFirst screen = DOWNLOAD.job() == job ? DOWNLOAD.screen() : null;
            return screen != null && screen.isAdded() ? screen : null;
        }

        @Override
        public void onDownloadStarted(String fileName) {
            main.post(() -> {
                if (DOWNLOAD.job() == job) {
                    DOWNLOAD.progress(0);
                }
                SettingsFragmentFirst screen = screen();
                if (screen != null) {
                    screen.progrssDialogShow();
                }
            });
        }

        @Override
        public void onDownloadProgress(int progress) {
            main.post(() -> {
                if (DOWNLOAD.job() == job) {
                    DOWNLOAD.progress(progress);
                }
                SettingsFragmentFirst screen = screen();
                if (screen != null) {
                    screen.showDownloadProgress(progress);
                }
            });
        }

        @Override
        public void onInstallStarted() {
            SettingsFragmentFirst screen = screen();
            if (screen != null && screen.progressDialog != null) {
                screen.progressDialog.showInstalling();
            }
        }

        @Override
        public void onDownloadComplete() {
            main.post(() -> {
                SettingsFragmentFirst screen = screen();
                if (DOWNLOAD.job() == job) {
                    DOWNLOAD.end();
                }
                if (screen != null) {
                    screen.progressDialogDismiss();
                }
            });
        }

        @Override
        public void onDownloadError(String error) {
            main.post(() -> {
                SettingsFragmentFirst screen = screen();
                if (DOWNLOAD.job() == job) {
                    DOWNLOAD.end();
                }
                if (screen != null) {
                    // The dialog does not wait for a download that is over
                    screen.progressDialogDismiss();
                }
                Toast.makeText(LauncherApplication.sApp, error, Toast.LENGTH_LONG).show();
            });
        }
    }

    /**
     * The screen is new after a turn of the screen: a download or a save its predecessor started goes on, and its
     * dialog is shown here again with the last progress (HandedWork).
     */
    private void takeOverWork() {
        if (!isAdded()) {
            return;
        }
        if (WALLPAPER_SAVE.join(this) != null) {
            showLoading(WALLPAPER_SAVE.what());
        }
        if (DOWNLOAD.join(this) != null) {
            int[] progress = DOWNLOAD.lastProgress();
            if (progress != null) {
                // Started: its dialog with the percent reached so far
                progrssDialogShow();
                if (!DOWNLOAD.job().isInstalling()) {
                    showDownloadProgress(progress[0]);
                }
            }
        }
    }

    private void progrssDialogShow() {
        progressDialogDismiss();
        progressDialog = new ProgressDialog();
        progressDialog.setOnCancelListener(() -> {
            VersionChecker download = DOWNLOAD.job();
            if (download != null) {
                download.cancelDownload();
            }
            DOWNLOAD.end();
        });
        progressDialog.show(this.requireContext(), DOWNLOAD.what() != null ? DOWNLOAD.what() : latestAppVersion);
        if (DOWNLOAD.job() != null && DOWNLOAD.job().isInstalling()) {
            progressDialog.showInstalling();
        }
    }

    private void progressDialogDismiss() {
        if (progressDialog != null) {
            progressDialog.dismiss();
        }
    }

    private AlertDialog.Builder displayClientIdDialog() {
        AlertDialog.Builder builder = SettingsDialogs.builder(this.requireContext());
        builder.setTitle(R.string.spotify_client_id);
        builder.setMessage(R.string.spotify_client_id_dialog);
        if (clientIdEditText.getParent() != null) {
            ((ViewGroup) clientIdEditText.getParent()).removeView(clientIdEditText);
        }
        builder.setView(clientIdEditText);
        clientIdEditText.setText(clientIdPreference.getSharedPreferences().getString(Keys.SPOTIFY_CLIENT_ID, ""));
        SettingsDialogs.styleField(clientIdEditText);
        builder.setPositiveButton(R.string.set_btn, (dialog, which) -> saveClientId());
        builder.setNegativeButton(R.string.cancel_btn, (dialog, which) -> dialog.dismiss());
        return builder;
    }

    private void dialogClientIdEditText() {
        clientIdEditText = new EditText(this.getContext());
        clientIdEditText.setInputType(InputType.TYPE_CLASS_TEXT);
        clientIdEditText.setImeOptions(EditorInfo.IME_ACTION_DONE);
        clientIdEditText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                saveClientId();
                alertClientIdDialog.dismiss();
            }
            return false;
        });
    }

    private void saveClientId() {
        String newValue = clientIdEditText.getText().toString();
        String oldValue = clientIdPreference.getSharedPreferences()
                .getString(Keys.SPOTIFY_CLIENT_ID, "");

        if (newValue.equals(oldValue)) {
            return;
        }

        SpotifyRating.logout(requireContext());

        clientIdPreference.getSharedPreferences()
                .edit()
                .putString(Keys.SPOTIFY_CLIENT_ID, newValue)
                .apply();

        handler.post(() -> {
            if (isAdded()) {
                SpotifyRating.syncPreference(
                        requireContext(), clientIdPreference, oauthForSpotify);
            }
        });
    }

    private AlertDialog.Builder displayDownloadConfirmationDialog() {
        AlertDialog.Builder builder = SettingsDialogs.builder(this.requireContext());
        builder.setTitle(getString(R.string.confirmation_dialog, latestAppVersion));
        builder.setPositiveButton(R.string.update_btn, (dialog, which) -> downloadAndInstall());
        builder.setNegativeButton(R.string.cancel_btn, (dialog, which) -> dialog.dismiss());
        return builder;
    }

    private AlertDialog.Builder displayLogcatServiceTimeoutDialog () {
        AlertDialog.Builder builder = SettingsDialogs.builder(this.requireContext());
        builder.setTitle(R.string.logcat_service_timeout_str);
        if (logcatServiceTimeoutEditText.getParent() != null) {
            ((ViewGroup)logcatServiceTimeoutEditText.getParent()).removeView(logcatServiceTimeoutEditText);
        }
        builder.setView(logcatServiceTimeoutEditText);
        logcatServiceTimeoutEditText.setText(logcatServiceTimeout.getSummary());
        SettingsDialogs.styleField(logcatServiceTimeoutEditText);
        builder.setPositiveButton(R.string.set_btn, (dialog, which) -> saveLogcatServiceTimeout());
        builder.setNegativeButton(R.string.cancel_btn, (dialog, which) -> dialog.dismiss());
        return builder;
    }

    // =====================================================================================
    // BASELINE PROFILE
    // =====================================================================================

    /**
     * How the launcher runs here, under the version: as a system app, which needs nothing else,
     * or as a user app with what it can use instead -- root (and then whether the FYT VDHost
     * Magisk module is installed), or else Shizuku, when installed.
     */
    /** Any thread. */
    private static String appTypeText(Context context) {
        if (LauncherApplication.hasSystemPrivileges()) {
            return context.getString(R.string.app_type_system);
        }
        List<String> parts = new ArrayList<>();
        parts.add(context.getString(R.string.app_type_user));
        if (WindowHostVdClient.hasRoot()) {
            parts.add(context.getString(R.string.app_type_root));
            parts.add(context.getString(WindowHostVdClient.isModuleInstalled()
                    ? R.string.app_type_module_installed : R.string.app_type_module_missing));
        } else if (WindowHostVdClient.isShizukuInstalled(context)) {
            parts.add(context.getString(WindowHostVdClient.isShizukuRunning()
                    ? R.string.app_type_shizuku_running : R.string.app_type_shizuku_stopped));
        }
        return android.text.TextUtils.join(", ", parts);
    }

    /** Loads the Baseline Profile status off the main thread and shows it as the summary. */
    /**
     * Shows the button to download Shizuku Next in the standard version while Shizuku is not
     * installed, on a device without root: it is what hosts the PiP panes there without root.
     * Root and the system privileges of the system version do not need it. The checks are a binder
     * call and files, so they run off the main thread; onResume() calls it, so the button goes
     * away on coming back from installing it.
     */
    private void updateShizukuDownload() {
        if (shizukuDownload == null || !"standard".equals(com.android.launcher66.BuildConfig.FLAVOR)) {
            return;
        }
        final Context appContext = requireContext().getApplicationContext();
        new Thread(() -> {
            final boolean show = !LauncherApplication.hasSystemPrivileges()
                    && !WindowHostVdClient.hasRoot()
                    && !WindowHostVdClient.isShizukuInstalled(appContext);
            mHandler.post(() -> {
                if (isAdded() && shizukuDownload != null) {
                    shizukuDownload.setVisible(show);
                }
            });
        }, "ShizukuInstalled").start();
    }

    /**
     * Lists the places that hold logs and crash reports and, under it, the newest crash report. The
     * folders are listed off the main thread. The reports of versions up to 1.2.1 are in
     * /sdcard/crash (crash-yyyy-MM-dd-HH-mm-ss-...txt); since then they are in Launcher66_Logs
     * (crash_pid_...txt), or in the app's own folder while Download cannot be written.
     */
    private void updateLastCrashReport() {
        if (logcatLocationsInfo == null) {
            return;
        }
        final Context appContext = requireContext().getApplicationContext();
        final String locations = LauncherApplication.showsFytOptions()
                ? getString(R.string.logcat_locations_info_summary)
                : CompatInfoText.locationsWithoutCompat(getString(R.string.logcat_locations_info_summary));
        final String none = getString(R.string.logcat_no_crash);
        new Thread(() -> {
            String last = null;
            try {
                last = findLastCrashReport(appContext);
            } catch (Throwable t) {
                Log.w("SettingsFragmentFirst", "Could not look for the last crash report: " + t);
            }
            final String text = locations + "\n\n"
                    + (last != null ? appContext.getString(R.string.logcat_last_crash, last) : none);
            mHandler.post(() -> {
                if (isAdded() && logcatLocationsInfo != null) {
                    logcatLocationsInfo.setSummary(text);
                }
            });
        }, "LastCrashReport").start();
    }

    /** "dd-MM-yyyy HH:mm folder/name" of the newest crash report in any of the places, or null. */
    private static String findLastCrashReport(Context context) {
        File[] dirs = {
                LogcatWorker.usablePublicDir(context),
                LogcatWorker.resolveFallbackDir(context),
                new File("/sdcard/crash")};
        String[] labels = {
                "Download/Launcher66_Logs",
                fallbackLabel(context, dirs[1]),
                "/sdcard/crash"};
        File newest = null;
        String newestLabel = null;
        for (int i = 0; i < dirs.length; i++) {
            File[] files = dirs[i] == null ? null : dirs[i].listFiles();
            if (files == null) {
                continue;     // not there, or not readable (Android 11+ for /sdcard/crash)
            }
            for (File file : files) {
                String name = file.getName();
                if (name.startsWith("crash") && name.endsWith(".txt")
                        && (newest == null || file.lastModified() > newest.lastModified())) {
                    newest = file;
                    newestLabel = labels[i];
                }
            }
        }
        if (newest == null) {
            return null;
        }
        String time = new java.text.SimpleDateFormat("dd-MM-yyyy HH:mm", java.util.Locale.getDefault())
                .format(new java.util.Date(newest.lastModified()));
        return time + " " + newestLabel + "/" + newest.getName();
    }

    /** The app's folder for the reports, as LogcatWorker.resolveFallbackDir() chose it. */
    private static String fallbackLabel(Context context, File dir) {
        if (dir != null && dir.getAbsolutePath().startsWith(context.getFilesDir().getAbsolutePath())) {
            return "files/Launcher66_Logs";
        }
        return "Android/data/" + context.getPackageName() + "/files/Download/Launcher66_Logs";
    }

    private void updateBaselineProfileSummary() {
        if (baselineProfileSummary == null) {
            return;
        }
        final Context appContext = requireContext().getApplicationContext();
        new Thread(() -> {
            final String text = BaselineProfileCompiler.statusText(appContext);
            mHandler.post(() -> {
                if (isAdded() && baselineProfileSummary != null) {
                    baselineProfileSummary.setSummary(text);
                }
            });
        }, "BaselineProfileStatus").start();
    }

    /**
     * First dialog: explains the usage refreshes and offers two resets.
     * Positive - reset the refresh schedule only (collected data is kept).
     * Neutral  - full reset to the Baseline Profile (asks again in a second dialog).
     * Negative / touch outside / back - cancel.
     */
    private void showBaselineResetDialog() {
        if (!BaselineProfileCompiler.isSupported()) {
            Toast.makeText(LauncherApplication.sApp, R.string.baseline_reset_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        Context context = requireContext();
        String message = getString(R.string.baseline_reset_message,
                BaselineProfileCompiler.refreshesDone(context),
                BaselineProfileCompiler.refreshesTotal());

        AlertDialog.Builder builder = SettingsDialogs.builder(context);
        builder.setTitle(R.string.baseline_reset_title);
        builder.setMessage(message);
        builder.setCancelable(true);
        builder.setPositiveButton(R.string.baseline_reset_schedule_btn, (dialog, which) -> {
            BaselineProfileCompiler.resetUsageRefreshes(LauncherApplication.sApp);
            Toast.makeText(LauncherApplication.sApp, R.string.baseline_reset_schedule_done, Toast.LENGTH_LONG).show();
            updateBaselineProfileSummary();
        });
        builder.setNeutralButton(R.string.baseline_reset_full_btn, (dialog, which) -> showBaselineFullResetDialog());
        builder.setNegativeButton(R.string.cancel_btn, (dialog, which) -> dialog.dismiss());

        alertBaselineResetDialog = builder.create();
        alertBaselineResetDialog.setCanceledOnTouchOutside(true);
        alertBaselineResetDialog.show();
        applyNegativeButtonMargin(alertBaselineResetDialog);
    }

    /** Second dialog: confirms the full reset and warns about losing the collected data. */
    private void showBaselineFullResetDialog() {
        if (!isAdded()) {
            return;
        }
        AlertDialog.Builder builder = SettingsDialogs.builder(requireContext());
        builder.setTitle(R.string.baseline_reset_full_title);
        builder.setMessage(R.string.baseline_reset_full_message);
        builder.setCancelable(true);
        builder.setPositiveButton(R.string.baseline_reset_full_confirm_btn, (dialog, which) -> runBaselineFullReset());
        builder.setNegativeButton(R.string.cancel_btn, (dialog, which) -> dialog.dismiss());

        alertBaselineFullResetDialog = builder.create();
        alertBaselineFullResetDialog.setCanceledOnTouchOutside(true);
        alertBaselineFullResetDialog.show();
        applyNegativeButtonMargin(alertBaselineFullResetDialog);
        Button confirmButton = alertBaselineFullResetDialog.getButton(DialogInterface.BUTTON_POSITIVE);
        if (confirmButton != null) {
            confirmButton.setTextColor(Color.RED); // destructive action
        }
    }

    private void runBaselineFullReset() {
        final Context appContext = LauncherApplication.sApp;
        new Thread(() -> {
            // Normally never returns: clearing the profiles kills the launcher process, which
            // then restarts and recompiles from the Baseline Profile in the background.
            final BaselineProfileCompiler.ResetResult result =
                    BaselineProfileCompiler.resetToBaselineProfile(appContext);
            final int message;
            switch (result) {
                case CLEARED:
                    message = R.string.baseline_reset_full_started;
                    break;
                case BASELINE_REAPPLIED:
                    message = R.string.baseline_reset_reapplied;
                    break;
                default:
                    message = R.string.baseline_reset_failed;
                    break;
            }
            mHandler.post(() -> {
                Toast.makeText(appContext, message, Toast.LENGTH_LONG).show();
                if (isAdded()) {
                    updateBaselineProfileSummary();
                }
            });
        }, "BaselineProfileReset").start();
    }

    /** Same Cancel button spacing as the other dialogs of this screen. */
    private void applyNegativeButtonMargin(AlertDialog dialog) {
        Button negativeButton = dialog.getButton(DialogInterface.BUTTON_NEGATIVE);
        if (negativeButton == null) {
            return;
        }
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        layoutParams.setMargins(0, 0, 80, 0);
        negativeButton.setLayoutParams(layoutParams);
    }

    /** The dialog of this screen opened with that key (TURN_DIALOGS); null when it is not open. */
    private Dialog turnDialog(String key) {
        switch (key) {
            case TURN_BASELINE_FULL_RESET:
                return alertBaselineFullResetDialog;
            case KEY_BASELINE_PROFILE_RESET:
                return alertBaselineResetDialog;
            case Keys.SPOTIFY_CLIENT_ID:
                return alertClientIdDialog;
            case Keys.LOGCAT_SERVICE_TIMEOUT:
                return alertLogcatServiceTimeoutDialog;
            case Keys.APP_VERSION_UPDATE:
                return alertUpdateDialog;
            case Keys.OPENWEATHER_API_KEY:
                return weatherKeyRow != null ? weatherKeyRow.openDialog() : null;
            case TURN_WALLPAPER_PICK:
                return alertWallpaperPickDialog;
            default:
                return null;
        }
    }

    /** What the dialog with that key was opened for: the version to update to, the time of day of a wallpaper. */
    private String turnArg(String key) {
        switch (key) {
            case Keys.APP_VERSION_UPDATE:
                return latestAppVersion;
            case TURN_WALLPAPER_PICK:
                return wallpaperPickDaytime;
            default:
                return null;
        }
    }

    /** The screen was created again for a turn: the dialog that was open is opened as before, with its texts. */
    private void reopenAfterTurn() {
        SettingsDialogMemory.Kept kept = SettingsDialogMemory.takeFor(1);
        if (kept == null || !isAdded()) {
            return;
        }
        switch (kept.dialog) {
            case TURN_BASELINE_FULL_RESET:
                showBaselineFullResetDialog();
                break;
            case TURN_WALLPAPER_PICK:
                offerWallpaperPick(kept.arg);
                break;
            case Keys.APP_VERSION_UPDATE:
                // The new screen's check for an update may not have answered yet
                if (latestAppVersion == null) {
                    latestAppVersion = kept.arg;
                }
                DialogTurn.tap(findPreference(kept.dialog));
                break;
            default:
                DialogTurn.tap(findPreference(kept.dialog));
                break;
        }
        DialogTurn.fill(turnDialog(kept.dialog), kept.fields);
    }

    private void dismissDialogs() {
        // A DialogFragment comes back by itself after a turn of the screen: left open then. Removed without
        // executePendingTransactions(), which throws while the FragmentManager replaces this screen.
        boolean turning = getActivity() != null && getActivity().isChangingConfigurations();
        if (alertWallpaperPickDialog != null && alertWallpaperPickDialog.isShowing()) {
            alertWallpaperPickDialog.dismiss();
        }
        alertWallpaperPickDialog = null;
        if (appListCacheDialog != null) {
            AppListCacheDialogFragment cacheDialog = appListCacheDialog.get();
            if (!turning && cacheDialog != null && cacheDialog.isAdded()) {
                cacheDialog.dismissAllowingStateLoss();
            }
            appListCacheDialog = null;
        }
        if (appListAutostartDialog != null) {
            AppListAutostartDialogFragment autostartDialog = appListAutostartDialog.get();
            if (!turning && autostartDialog != null && autostartDialog.isAdded()) {
                autostartDialog.dismissAllowingStateLoss();
            }
            appListAutostartDialog = null;
        }
        if (alertClientIdDialog != null && alertClientIdDialog.isShowing()) {
            alertClientIdDialog.dismiss();
            alertClientIdDialog = null;
        } 
        if (loadingDialog != null && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
            loadingDialog = null;
        } 
        if (weatherKeyRow != null) {
            weatherKeyRow.dismiss();
        }
        if (alertLogcatServiceTimeoutDialog != null && alertLogcatServiceTimeoutDialog.isShowing()) {
            alertLogcatServiceTimeoutDialog.dismiss();
            alertLogcatServiceTimeoutDialog = null;
        }
        if (alertUpdateDialog != null && alertUpdateDialog.isShowing()) {
            alertUpdateDialog.dismiss();
            alertUpdateDialog = null;
        }
        if (alertBaselineResetDialog != null && alertBaselineResetDialog.isShowing()) {
            alertBaselineResetDialog.dismiss();
        }
        alertBaselineResetDialog = null;
        if (alertBaselineFullResetDialog != null && alertBaselineFullResetDialog.isShowing()) {
            alertBaselineFullResetDialog.dismiss();
        }
        alertBaselineFullResetDialog = null;
    }

    private void saveLogcatServiceTimeout() {
        String valueStr = logcatServiceTimeoutEditText.getText().toString();
        if (valueStr.isEmpty()) valueStr = "30";
        logcatServiceTimeout.setSummary(valueStr);
        editor.putString(Keys.LOGCAT_SERVICE_TIMEOUT, valueStr);
        editor.apply();
    }

    private boolean restartLauncher() {
        return (initLayout != userLayoutBool) 
        || initFyt != userFytBool 
        || helpers.isBackFromCreator() 
        || wallpaperSet 
        || helpers.hasCorrectionChanged();
    }

    /** "Wallpaper picker": the system's picker or the launcher's own, as "Wallpaper picker source" says. */
    public void onClickWallpaperPicker(View v) {
        WallpaperPickerLauncher.open(requireContext(), v);
    }

    public void showLoading(String state) {
        if (!loadingDialog.isShowing()) {
            TextView loadingDialogTextView = loadingDialog.findViewById(R.id.dialog_loading_text);
            if (state.equals("Day")) {
                loadingDialogTextView.setText(getString(R.string.save_day_wallpaper_dialog)); 
            } else {
                loadingDialogTextView.setText(getString(R.string.save_night_wallpaper_dialog)); 
            }
            
            loadingDialog.show();
        }
    }

    public void hideLoading() {
        if (loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
    }

    /** The home screen's wallpaper could not be read by any way this device has (HomeWallpaperSource). */
    private static final class WallpaperUnreadable extends Exception {
        WallpaperUnreadable() {
            super("the home screen's wallpaper cannot be read on this device");
        }
    }

    /** The mode ("Day" or "Night") whose wallpaper is saved once the user is back from the picker; null for none. */
    private String mPendingWallpaperMode;
    /** The id of the wallpaper that could not be read: the save is tried again only for another one. */
    private static volatile int sUnreadableWallpaperId = -1;

    /**
     * The wallpaper cannot be read here (from Android 13 an app needs access to all files for it, and no
     * privileged host gave it either): the user is told so and can choose a wallpaper in the wallpaper
     * picker of the settings. Nothing was saved and nothing was changed. Back from the picker, the save is
     * tried once more if the wallpaper is another one (onResume).
     */
    private void offerWallpaperPick(String daytime) {
        if (!isAdded() || daytime == null) {
            return;
        }
        if (alertWallpaperPickDialog != null && alertWallpaperPickDialog.isShowing()) {
            alertWallpaperPickDialog.dismiss();
        }
        // In a field: dismissed with the screen's view (it outlived it before) and kept across a turn
        wallpaperPickDaytime = daytime;
        alertWallpaperPickDialog = SettingsDialogs.builder(requireContext())
                .setMessage(getString(R.string.wallpaper_unreadable, daytime))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.pick_image_manually, (dialog, which) -> {
                    if (WallpaperPickerLauncher.open(requireContext(), null)) {
                        mPendingWallpaperMode = daytime;
                    }
                })
                .show();
    }

    /**
     * Back from the wallpaper picker that the offer above opened: if the wallpaper is another one now, it is
     * saved for the mode that was asked for. Once: a wallpaper that still cannot be read brings the offer
     * back by itself, and the same wallpaper as before means the user chose nothing.
     */
    private void retryPendingWallpaperSave() {
        final String mode = mPendingWallpaperMode;
        if (mode == null) {
            return;
        }
        mPendingWallpaperMode = null;
        final int before = sUnreadableWallpaperId;
        final Handler main = new Handler(Looper.getMainLooper());
        AsyncTask.THREAD_POOL_EXECUTOR.execute(() -> {
            int now;
            try {
                now = WallpaperManager.getInstance(LauncherApplication.sApp).getWallpaperId(WallpaperManager.FLAG_SYSTEM);
            } catch (RuntimeException e) {
                return;
            }
            if (now == before) {
                Log.i(TAG, "Back from the wallpaper picker with the same wallpaper: nothing saved for " + mode);
                return;
            }
            main.post(() -> {
                if (isAdded()) {
                    helpers.setCorrectionChanged(true);
                    wallpaperSet = true;
                    startWallpaperSave(mode);
                }
            });
        });
    }

    /** Saves the wallpaper of the mode ("Day" or "Night"), one save at a time; it goes on through a turn. */
    private void startWallpaperSave(String mode) {
        if (WALLPAPER_SAVE.running()) {
            return;
        }
        SaveWallpaperTask task = new SaveWallpaperTask(mode);
        WALLPAPER_SAVE.start(task, mode, this);
        showLoading(mode);
        task.execute(mode);
    }

    /**
     * Saves the home screen's wallpaper for a mode. It keeps no screen: its end goes to the screen of now, which a turn
     * of the screen replaces (WALLPAPER_SAVE, HandedWork); with no screen it ends unseen, as it did before.
     */
    private static final class SaveWallpaperTask extends AsyncTask<String, Void, Boolean> {
        private final WallpaperManager mWallpaperManager;
        private final String daytime;

        SaveWallpaperTask(String mode) {
            mWallpaperManager = WallpaperManager.getInstance(LauncherApplication.sApp);
            daytime = mode;
        }

        /** The picture to save: the home screen's wallpaper by the best way this device has; null when there is none. */
        private Bitmap sourceBitmap() {
            return HomeWallpaperSource.read(LauncherApplication.sApp);
        }

        @Override
        protected Boolean doInBackground(String[] input) throws Exception {
            saveWallpaper(input[0]);
            return true;
        }

        @Override
        protected void onProgress(Void[] progress) {
            //
        }

        private void saveWallpaper(String name) throws WallpaperUnreadable {
            // The home screen's wallpaper by the best way this device has, never the lock screen's, and never
            // an exception of the system as the result: where it cannot be read the user picks an image
            Bitmap mBitmap = sourceBitmap();
            if (mBitmap == null) {
                // Which wallpaper it was that could not be read: the save is tried again only for another one
                try {
                    sUnreadableWallpaperId = mWallpaperManager.getWallpaperId(WallpaperManager.FLAG_SYSTEM);
                } catch (RuntimeException e) {
                    sUnreadableWallpaperId = -1;
                }
                throw new WallpaperUnreadable();
            }
            File mFile = new File(LauncherApplication.sApp.getFilesDir(), "wallpaper_img"); // dir: /data/user/0/com.android.launcher66/files/wallpaper_img
            Log.i("dir", String.valueOf(LauncherApplication.sApp.getFilesDir()));
            boolean doSave = true;
            if (!mFile.exists()) {
                doSave = mFile.mkdirs();
            }            
            if (doSave) {
                saveBitmapToFile(mFile, name + ".webp", mBitmap);
            }  
            File image = new File(mFile, name + ".webp");
            Bitmap bitmap = BitmapFactory.decodeFile(image.getAbsolutePath());
            try {
                // setting wallpaper that has just been saved to file allows to get accurate hash code
                mWallpaperManager.setBitmap(bitmap);
                // The copy the launcher keeps of what it set, where it cannot read the wallpaper back
                OwnWallpaperCopy.note(LauncherApplication.sApp, image);
                // the hash of the wallpaper just saved and set (from the picture itself: reading the wallpaper
                // back is what the system refuses on newer Android versions)
                saveBitmapHash(daytime, bitmap);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
    
        public Bitmap normalizeBitmap(Bitmap bitmap) {
            Bitmap normalizedBitmap = Bitmap.createBitmap(bitmap.getWidth(), bitmap.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(normalizedBitmap);
            canvas.drawBitmap(bitmap, 0, 0, null);
            return normalizedBitmap;
        }

        public void saveBitmapHash(String name, Bitmap currentWallpaperBitmap) {
            Bitmap normalizedBitmap = normalizeBitmap(currentWallpaperBitmap);
            
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            normalizedBitmap.compress(getWebPFormat(), 100, byteArrayOutputStream);
            byte[] byteArray = byteArrayOutputStream.toByteArray();

            try {
                MessageDigest digest = MessageDigest.getInstance("MD5");
                byte[] hashBytes = digest.digest(byteArray);

                StringBuilder hexString = new StringBuilder();
                for (byte b : hashBytes) {
                    String hex = Integer.toHexString(0xff & b);
                    if (hex.length() == 1) hexString.append('0');
                    hexString.append(hex);
                }
                PreferenceManager.getDefaultSharedPreferences(LauncherApplication.sApp).edit()
                        .putString(name + "_hash", hexString.toString())
                        .apply();
            } catch (NoSuchAlgorithmException e) {
                e.printStackTrace();
            }
        }
        
        public void saveBitmapToFile(File dir, String fileName, Bitmap bm) {
            File imageFile = new File(dir, fileName);
            FileOutputStream out = null;
            try {
                out = new FileOutputStream(imageFile);
                Bitmap normalizedBitmap = normalizeBitmap(bm);
                normalizedBitmap.compress(getWebPFormat(), 100, out);
                out.close();
            }
            catch (IOException e) {
                Log.e(TAG, Objects.requireNonNull(e.getMessage()));
                if (out != null) {
                    try {
                        out.close();
                    } catch (IOException e1) {
                        e1.printStackTrace();
                    }
                }
            }
        }

        @SuppressLint("NewApi")
        private Bitmap.CompressFormat getWebPFormat() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                return Bitmap.CompressFormat.WEBP_LOSSLESS;
            } else {
                return Bitmap.CompressFormat.WEBP;
            }
        }
        
        @Override
        protected void onPostExecute(Boolean success) {
            if (success) {
                hideLoadingSafely(1, "");
                Log.d(TAG, "Wallpaper saved successfully.");
                
            } else {
                hideLoadingSafely(2, "");
                Log.d(TAG, "Wallpaper was not saved.");
                showToast(LauncherApplication.sApp.getString(R.string.wallpaper_not_set, daytime));
            }
        }
        
        @Override
        protected void onBackgroundError(Exception e) {
            Log.e("SettingsFragmentFirst", "Background error, wallpaper was not saved: " + e.getMessage());
            if (e instanceof WallpaperUnreadable) {
                // Not an error to show as text: the wallpaper cannot be read here, the user picks an image
                hideLoadingSafely(4, "");
                return;
            }
            hideLoadingSafely(3, String.valueOf(e.getMessage()));
        }

        private void showToast(String message) {
            LayoutInflater inflater = LayoutInflater.from(LauncherApplication.sApp);
            View toastLayout = inflater.inflate(R.layout.toast, null);
            TextView text = toastLayout.findViewById(R.id.toast_text);
            text.setText(message);
            text.setTextSize(30);
            Toast toast = Toast.makeText(LauncherApplication.sApp, message, Toast.LENGTH_LONG);
            toast.setGravity(Gravity.CENTER, 0, 0);
            toast.setView(toastLayout);
            toast.show();
        }

        /** On the main thread: the end of the save, shown on the screen of now; nothing without one. */
        private void hideLoadingSafely(int where, String e) {
            SettingsFragmentFirst screen = WALLPAPER_SAVE.job() == this ? WALLPAPER_SAVE.screen() : null;
            if (WALLPAPER_SAVE.job() == this) {
                WALLPAPER_SAVE.end();
            }
            Activity activity = screen != null ? screen.getActivity() : null;
            if (activity == null || activity.isFinishing() || activity.isDestroyed() || !screen.isAdded()) {
                return;
            }
            screen.hideLoading();
            if (where == 1) {
                showToast(LauncherApplication.sApp.getString(R.string.wallpaper_set, daytime));
            } else if (where == 2) {
                showToast(LauncherApplication.sApp.getString(R.string.wallpaper_not_set, daytime));
            } else if (where == 3) {
                showToast(LauncherApplication.sApp.getString(R.string.wallpaper_error, daytime) + e);
            } else if (where == 4) {
                screen.offerWallpaperPick(daytime);
            }
        }
    }

    public static class PropertyChangeClass {
        private int pInt = 0;
        private final PropertyChangeSupport mPropertyChangeSupport = new PropertyChangeSupport(this);

        public void setInt(String name, int value) {
            int old = pInt;
            pInt = value;
            mPropertyChangeSupport.firePropertyChange(name, old, value);
        }

        public void addObserver(String name, PropertyChangeListener listener) {
            mPropertyChangeSupport.addPropertyChangeListener(name, listener);
        }

        public void deleteObserver(String name, PropertyChangeListener listener) {
            mPropertyChangeSupport.removePropertyChangeListener(name, listener);
        }
    }
}
