package com.android.launcher66;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.AnimationDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import androidx.constraintlayout.widget.ConstraintLayout;
import com.android.launcher66.settings.Keys;
import com.android.recycler.AppListBean;
import com.fyt.car.IUiRefresher;
import com.fyt.car.LauncherNotify;
import com.fyt.car.MusicService;
import com.fyt.car.StockKindArbiter;
import com.fyt.car.StockSources;
import com.fyt.car.StockTitles;
import com.fyt.skin.SkinUtils;
import com.syu.car.CarStates;
import com.syu.util.Id3Info;
import com.syu.util.Lrc;
import com.syu.util.Utils;
import com.syu.util.WindowUtil;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import share.Config;
import share.ResValue;

/**
 * The music widget on the home screen and the music bar: what LauncherNotify reports (title,
 * artist, cover, progress, playing state, stock player or MediaSession), the prev / play-pause /
 * next / favorite buttons and the remembered title, artist and cover. Split out of Launcher, which
 * keeps the entry points Workspace and CellLayout call.
 */
final class LauncherMusicWidget {

    // Not final: field initializers below use it in lambdas, which javac rejects for a blank final.
    private Launcher mLauncher;

    LauncherMusicWidget(Launcher launcher) {
        mLauncher = launcher;
    }

    String mediaSource = "fyt";

    AudioManager mAudioManager;

    String activeController;

    String musictitle = null;

    public ImageView ivALbumBg;

    public ImageView ivALbumBgTwo;

    public ImageView ivMusicScore;

    public ImageView ivMusicScore2;

    Button mMusicNextButton;

    Button mMusicNextButtonTwo;

    Button mMusicPrevButton;

    Button mMusicPrevButtonTwo;

    Button mMusicFavoriteButton;

    Button mMusicFavoriteButtonTwo;

    private static final long YT_MUSIC_CONFIRM_TIMEOUT_MS = 3000L;
    private String pendingFavoritePackage;
    private String pendingFavoriteTitle;
    private int expectedFavoriteState;
    private final Runnable favoriteConfirmationTimeout = () -> {
        pendingFavoritePackage = null;
        updateFavoriteButtonState();
    };

    ProgressBar musicProgress;

    SeekBar musicSeekBar;

    /** The position slider in place of musicProgress (PositionSlider). */
    SeekBar musicPosition;
    private boolean mPositionDragging;
    private long mPositionTotalMs;
    /** The slider's state as last drawn; null: draw it again. */
    private PositionSlider.Mode mPositionMode;
    /** The track the session's seeking was last asked for (player, title, play state), and the answer. */
    private String mSeekAskedFor;
    private boolean mSeekAnswer;
    /** The session the slider moves now; null: com.syu.media's file, or nothing. */
    private String mSeekPackage;

    Button mPlayPauseButton;

    Button mPlayPauseButtonTwo;

    TextView tvAlbum;

    TextView tvAritst;

    TextView tvAritstTwo;

    TextView tvCurTime;

    TextView tvMusicName;

    TextView tvMusicNameTwo;

    TextView tvTotalTime;


    /**
     * Longest wait for AudioManager.isMusicActive() on the main thread. The answer normally takes a
     * few ms; while the audioserver hangs (at boot on this ROM) the last known one is used instead.
     */
    static final long AUDIO_STATE_WAIT_MS = 100L;

    int barTint = ViewTint.NONE;

    int widgetTint = ViewTint.NONE;

    static final String PREF_LAST_ALBUM_ART = "last_album_art_bitmap";

    static final String PREF_LAST_ALBUM_PATH = "last_album_path";

    /**
     * The title of the track the saved cover belongs to. A track without a cover left the
     * previous one's in the file, and a restart showed it under the new title.
     */
    static final String PREF_LAST_ALBUM_TITLE = "last_album_title";

    static final String MUSIC_TITLE_PREF = "music_title_pref";

    static final String ARTIST_PREF = "artist_pref";

    String lastProcessedPath = null;

    ConstraintLayout prevLayout;

    ConstraintLayout playPauseLayout;

    ConstraintLayout nextLayout;

    ConstraintLayout favoriteLayout;

    View prevLayoutTwo;

    View playPauseLayoutTwo;

    View nextLayoutTwo;

    View favoriteLayoutTwo;

    String lastpath = null;

    /** The two lines as last set (normalized; empty means none), drawn by render(). */
    private String mTitle = "";

    private String mSecond = "";

    /** One-line mode of the home widget / the bar, set by the sizer when the widget is small. */
    boolean mHomeCompact = false;

    boolean mBarCompact = false;

    private String mZeroDurationKey;

    private long mZeroDurationSinceMs;

    private final Runnable mLiveConfirm = this::redrawLastRefresh;

    private MusicWidgetSizer mHomeSizer;

    private MusicWidgetSizer mBarSizer;

    public IUiRefresher refreshMusic = new IUiRefresher() {
        @Override
        public void onRefresh(int[] ints, long[] lngs, float[] flts, String[] strs, byte[] byts, String source) {
            invalidateStartupPlayback();
            mLastRefresh = new Object[] { ints, lngs, flts, strs, byts, source };
            mAudioManager = (AudioManager) mLauncher.getSystemService(Context.AUDIO_SERVICE);
            mediaSource = source; 
            if (mediaSource == null) {
                mediaSource = "fyt";
            }
            if (strs == null || strs.length < 6) {
                musictitle = null;
                activeController = null;
                mLauncher.state = null;
                restoreLastTrack();
                showPosition(0, 0, false);
                // The initial empty notification can precede both sets of controls.
                // preSetMusicWidgets reads the live sessions when the views are bound.
                if (mPlayPauseButton != null || mPlayPauseButtonTwo != null
                        || LauncherApplication.isFytDevice()) {
                    setPlayPauseIcon(false);
                }
                return;
            }
            musictitle = strs[0];
            String artist = "null".equals(strs[1]) ? strs[3] : strs[1];
            mLauncher.state = strs[2];
            String album = strs[3];
            String path = strs[4];
            activeController = strs[5];
            if (path == null || path.isEmpty()) {
                // Some apps produce null path - we need a value to properly save a bitmap
                path = String.valueOf(Arrays.hashCode(byts));
            }
            if ("mediaController".equals(mediaSource)) {
                if (!hasControllableSession(activeController)) {
                    restoreLastTrack();
                    if (mPlayPauseButton != null) {
                        mPlayPauseButton.setBackground(SkinUtils.getDrawable(ResValue.getInstance().music_pause_icon));
                        setWidgetButtonsTint(mPlayPauseButton);
                    }
                    if (mPlayPauseButtonTwo != null) {
                        mPlayPauseButtonTwo.setBackground(SkinUtils.getDrawable(ResValue.getInstance().music_pause_icon));
                        setBarButtonsTint(mPlayPauseButtonTwo);
                    }
                    if (tvAlbum != null) {
                        tvAlbum.setText(R.string.music_album);
                    }  
                    if (tvCurTime != null) {
                        tvCurTime.setText("00:00");
                    }
                    if (tvTotalTime != null) {
                        tvTotalTime.setText("00:00");
                    }
                    if (musicProgress != null) {
                        musicProgress.setProgress(0);
                    }
                    showPosition(0, 0, false);
                    if (musicSeekBar != null) {
                        musicSeekBar.setOnSeekBarChangeListener(mLauncher.new OnSeekBarChangeListenerImp(mLauncher, null));
                    }
                    updateFavoriteButtonState(MediaFavoriteController.FAVORITE_STATE_UNKNOWN);
                    return;         
                }
            }

            updateFavoriteButtonState();
            setPlayPauseIcon(false);

            if ("true".equals(mLauncher.state)) {
                mPausedCoverKey = null;
                boolean coverPending = !isId3Read(path);
                byte[] dataPic = coverPending ? null : mId3Pic;
                if (dataPic == null) {
                    dataPic = byts;
                }
                if (coverPending && (dataPic == null || dataPic.length == 0)) {
                    // The file's own cover is being read: the one shown stays until it lands
                } else if (dataPic != null && dataPic.length > 0) {
                    Bitmap bp = BitmapFactory.decodeByteArray(dataPic, 0, dataPic.length);
                    if (bp != null) {
                        if (LauncherApplication.sApp.getResources().getBoolean(R.bool.music_bitmap_circular)) {
                            if (Utils.getNameToBool("isRoundedCorner")) {
                                bp = Launcher.GetRoundedCornerBitmap(bp);
                            } else {
                                bp = Launcher.makeRoundCorner(bp);
                            }
                        }
                        
                        // Only save if this is a new path
                        if (!path.equals(lastProcessedPath)) {
                            saveBitmapToPreferences(bp, path);
                        }
                        
                        Drawable drawable = new BitmapDrawable(mLauncher.getApplicationContext().getResources(), bp);
                        if (ivALbumBg != null) {
                            ivALbumBg.setImageDrawable(drawable);
                        }
                        if (ivALbumBgTwo != null) {
                            ivALbumBgTwo.setImageDrawable(drawable);
                        }
                    }
                } else if ("mediaController".equals(mediaSource)
                        && playerIcon(activeController) != null) {
                    // No cover, a third-party session: the player's icon, as for every other app.
                    // The stock players (com.syu.music, com.syu.media) are deliberately left out so
                    // they fall through to music_album_def below, not their app icon.
                    //
                    // Shown and kept under this track's title (the path names both, so the next
                    // track of the same player is saved again).
                    lastpath = null;
                    String player = activeController;
                    Bitmap icon = playerIcon(player);
                    saveBitmapToPreferences(icon, "icon:" + player + ":" + normalizeMediaText(musictitle));
                    Drawable drawable = new BitmapDrawable(mLauncher.getApplicationContext().getResources(), icon);
                    if (ivALbumBg != null) {
                        ivALbumBg.setImageDrawable(drawable);
                    }
                    if (ivALbumBgTwo != null) {
                        ivALbumBgTwo.setImageDrawable(drawable);
                    }
                } else {
                    lastpath = null;
                    lastProcessedPath = null; // Reset when no image data
                    
                    // The saved cover only stands in for this same file (read failing this time);
                    // a track without a cover gets the default, not the previous track's cover.
                    Bitmap savedBitmap = path != null
                            && path.equals(mLauncher.mPrefs.getString(PREF_LAST_ALBUM_PATH, ""))
                            ? getBitmapFromPreferences() : null;
                    if (savedBitmap != null) {
                        Drawable drawable = new BitmapDrawable(mLauncher.getApplicationContext().getResources(), savedBitmap);
                        if (ivALbumBg != null) {
                            ivALbumBg.setImageDrawable(drawable);
                        }
                        if (ivALbumBgTwo != null) {
                            ivALbumBgTwo.setImageDrawable(drawable);
                        }
                    } else {
                        // Use default if no saved bitmap
                        if (ivALbumBg != null) {
                            ivALbumBg.setImageResource(ResValue.getInstance().music_album_def);
                        }
                        if (ivALbumBgTwo != null) {
                            ivALbumBgTwo.setImageResource(ResValue.getInstance().music_album_def);
                        }
                    }
                }
                if (ivMusicScore != null) {
                    ((AnimationDrawable) ivMusicScore.getDrawable()).start();
                }
                if (ivMusicScore2 != null) {
                    ((AnimationDrawable) ivMusicScore2.getDrawable()).start();
                }

                String title = normalizeMediaText(musictitle);
                long curProgress = lngs != null && lngs.length > 1 ? lngs[1] : 0;
                long totalProgress = lngs != null && lngs.length > 1 ? lngs[0] : 0;
                boolean live = false;
                if (lngs != null && lngs.length > 1 && "mediaController".equals(mediaSource)) {
                    live = trackZeroDuration(totalProgress, title);
                } else {
                    cancelLiveConfirm();
                }
                // Only a track with no position and no length is a radio's "tuned to" line
                boolean radio = StockSources.radioShown() && curProgress == 0 && totalProgress == 0
                        && lngs != null && lngs.length > 1;
                showPlayerTrack(title, artist, radio, live);
                if (album != null && !album.isEmpty() && !album.trim().isEmpty() && tvAlbum != null) {
                    tvAlbum.setText(album);
                }
                if (lngs != null && lngs.length > 1) {
                    showPosition(curProgress, totalProgress, live);
                    if (totalProgress > 0) {
                        if (curProgress < 0) {
                            curProgress = 0;
                        }
                        int progressPercent = (int) ((1000 * curProgress) / totalProgress);
                        if (progressPercent < 5) {
                            if (musicSeekBar != null) {
                                musicSeekBar.setProgress(5);
                            }
                            if (musicProgress != null) {
                                musicProgress.setProgress(progressPercent);
                            }
                        } else {
                            if (musicSeekBar != null) {
                                musicSeekBar.setProgress(progressPercent);
                            }
                            if (musicProgress != null) {
                                musicProgress.setProgress(progressPercent);
                            }
                        }
                    }
                    if (curProgress == 0 && totalProgress == 0) {
                        if (musicProgress != null) {
                            musicProgress.setProgress(0);
                        }
                    }
                    String cur = mLauncher.timeParse(curProgress);
                    String total = mLauncher.timeParse(totalProgress);
                    if (tvCurTime != null && cur != null) {
                        tvCurTime.setText(cur);
                    }
                    if (tvTotalTime != null && total != null) {
                        tvTotalTime.setText(total);
                        return;
                    }
                    return;
                }
                return;
            }
            if (LauncherApplication.isFytDevice() && stockChannelLeft()
                    && ("fyt".equals(mediaSource) || activeController == null)) {
                if (canShowIdleStockTrack()
                        && MusicService.music_path != null && MusicService.music_path.contains("/")) {
                    if (mLauncher.fytData) { // from metadata
                        musictitle = MusicService.music_name;
                    } else if (StockSources.isSyuMediaUnit()) {
                        // A stream has no file name to take the title from
                        musictitle = StockTitles.displayTitle(true, MusicService.music_path, MusicService.music_name);
                    } else { // from file title
                        File file = new File(MusicService.music_path);
                        String filename = file.getName();
                        int extension = filename.lastIndexOf(".");
                        musictitle = extension > 0 ? filename.substring(0, extension) : filename;
                    }
                    // radio = false: this branch showed the placeholder for a track without an artist
                    String stockArtist = MusicService.author_name != null ? MusicService.author_name : "";
                    showPlayerTrack(musictitle, stockArtist, false, false);
                } else {
                    restoreLastTrack();
                }

                Utils.setTextStr(tvCurTime, "00:00");
                Utils.setTextStr(tvTotalTime, "00:00");
                if (musicSeekBar != null) {
                    musicSeekBar.setProgress(0);
                }
                if (musicProgress != null) {
                    musicProgress.setProgress(0);
                }
                if (mPlayPauseButton != null) {
                    mPlayPauseButton.setBackground(SkinUtils.getDrawable(ResValue.getInstance().music_pause_icon));
                    setWidgetButtonsTint(mPlayPauseButton);
                    return;
                }
                if (mPlayPauseButtonTwo != null) {
                    mPlayPauseButtonTwo.setBackground(SkinUtils.getDrawable(ResValue.getInstance().music_pause_icon));
                    setBarButtonsTint(mPlayPauseButtonTwo);
                    return;
                }
                return;
            }
            if (ivMusicScore != null) {
                ((AnimationDrawable) ivMusicScore.getDrawable()).selectDrawable(0);
                ((AnimationDrawable) ivMusicScore.getDrawable()).stop();
            }
            if (ivMusicScore2 != null) {
                ((AnimationDrawable) ivMusicScore2.getDrawable()).selectDrawable(0);
                ((AnimationDrawable) ivMusicScore2.getDrawable()).stop();
            }
            /*if (mPlayPauseButton != null) {
                mPlayPauseButton.setBackground(SkinUtils.getDrawable(ResValue.getInstance().music_pause_icon));
            }
            if (mPlayPauseButtonTwo != null) {
                mPlayPauseButtonTwo.setBackground(SkinUtils.getDrawable(ResValue.getInstance().music_pause_icon));
            }*/
            if (lngs != null && lngs.length > 1) {
                // The slider follows a pause too: where the track stopped
                showPosition(lngs[1], lngs[0], false);
            }
            StockKindArbiter.Kind shownKind = StockSources.shownKind();
            if (PausedCover.applies(StockSources.isSyuMediaUnit(), shownKind != null && shownKind.isSyuMediaKind(),
                    false)) {
                // The 7870's player or BT in a pause: its cover stays drawn (PausedCover)
                drawPausedCover(path, byts);
            }
            if ("mediaController".equals(mediaSource) || canShowIdleStockTrack()) {
                showPlayerTrack(musictitle, artist, false, false);
            } else {
                restoreLastTrack();
            }
        }
    };

    // set play/pause icon for stock and other music players
    public void setPlayPauseIcon(boolean wait) {
        if (wait) {
            mLauncher.mHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    setPlayPauseIcon();
                }
            }, 300);
        } else {
           setPlayPauseIcon();
        }
    }

    /**
     * Whether anything is playing right now, decided from whichever source
     * currently owns the widget.
     *
     * MusicService.state cannot answer this on its own: it is only ever set
     * from intents sent by com.syu.music, so once that package is force
     * stopped the last value it published stays behind. isMusicActive() is no
     * better on its own either, since it still reports true for a moment after
     * a pause.
     */
    boolean isMediaPlayingNow() {
        return isMediaPlayingNow(mediaSource, activeController, "true".equals(mLauncher.state));
    }

    private boolean isMediaPlayingNow(String source, String controllerPackage, boolean lastState) {
        if ("mediaController".equals(source)) {
            // The session itself first: the snapshot is only as fresh as the last callback the
            // listener got, and after a long sleep (listener reconnected, PAUSED missed) a play
            // could leave it saying paused while the music played.
            List<MediaController> sessions = activeSessions();
            Boolean live = isSessionPlaying(findSession(sessions, controllerPackage));
            if (live != null) {
                return live;
            }
            if (sessions != null) {
                // The sessions could be read and none is its own (after a restart, say): the
                // snapshot and the saved state still say what played before.
                return false;
            }
            MediaWidgetState.Snapshot snapshot = MediaWidgetState.getExternalSnapshot();
            if (snapshot != null) {
                return snapshot.playing;
            }
            return lastState;
        }
        if (!LauncherApplication.isFytDevice()) {
            // No stock player: the source a restart starts with. Whatever else makes a sound
            // (navigation, say) is not what the widget shows; a session that plays is.
            List<MediaController> controllers = activeSessions();
            if (controllers != null) {
                for (MediaController controller : controllers) {
                    try {
                        PlaybackState state = controller.getPlaybackState();
                        if (state != null && MediaWidgetState.isPlaybackActive(state.getState())) {
                            return true;
                        }
                    } catch (RuntimeException ignored) {
                        // the session went away meanwhile
                    }
                }
                return false;
            }
        }
        if (StockSources.shownOverlay() != null) {
            // The radio's sound is the MCU's, not an Android player the audioserver would report
            return StockSources.isShownPlaying();
        }
        if (StockSources.isSyuMediaUnit() && MusicService.isSyuMediaSource()) {
            // The player's own state, read over its binder: isMusicActive() goes on saying
            // "playing" for a moment after a pause, and for the sound of any other app
            return MusicService.state.booleanValue();
        }
        // Not mAudioManager.isMusicActive() directly: see AudioStateCache.
        return MusicService.state.booleanValue()
                || AudioStateCache.isMusicActive(mLauncher, AUDIO_STATE_WAIT_MS);
    }

    /**
     * Whether the stock source the widget shows is off its channel (paused, say): com.syu.music's
     * channel is 8; the 7870's players have their own (music 8, internet radio 7); the radio (BT)
     * the widget shows as an overlay is always taken to be on it, being what it shows.
     */
    private boolean stockChannelLeft() {
        if (StockSources.shownOverlay() != null) {
            return false;
        }
        int channel = StockSources.isSyuMediaUnit() ? StockSources.shownChannel() : 8;
        return CarStates.mAppID != channel;
    }

    /** The play state the widget's stock source reports, for the icon a press is about to change. */
    private boolean stockPlayingForIcon() {
        return StockSources.shownOverlay() != null
                ? StockSources.isShownPlaying() : MusicService.state.booleanValue();
    }

    /** The state of that player's session right now; null if it has none or it cannot be read. */
    private Boolean isSessionPlaying(MediaController controller) {
        if (controller == null) {
            return null;
        }
        try {
            PlaybackState state = controller.getPlaybackState();
            return state != null && MediaWidgetState.isPlaybackActive(state.getState());
        } catch (RuntimeException e) {
            return null; // the session went away meanwhile
        }
    }

    /** That player's active session; null if it has none or the sessions cannot be read. */
    private MediaController findSession(String packageName) {
        return findSession(activeSessions(), packageName);
    }

    private MediaController findSession(List<MediaController> controllers, String packageName) {
        if (controllers == null || packageName == null || packageName.isEmpty()) {
            return null;
        }
        for (MediaController controller : controllers) {
            if (packageName.equals(controller.getPackageName())) {
                return controller;
            }
        }
        return null;
    }

    /** The active sessions; null if they cannot be read (no notification access). */
    private List<MediaController> activeSessions() {
        try {
            MediaSessionManager msm = (MediaSessionManager) mLauncher.getSystemService(Context.MEDIA_SESSION_SERVICE);
            return msm != null
                    ? msm.getActiveSessions(new ComponentName(mLauncher, NotificationListener.class)) : null;
        } catch (RuntimeException e) {
            return null; // SecurityException
        }
    }

    /** The tap that waits for the player's answer, and the symbol the button shows meanwhile (PlayPauseRequest). */
    private final PlayPauseRequest mPlayPauseRequest = new PlayPauseRequest();

    /** The state the player reports, as a tap and the symbol of a tap read it. */
    private boolean playingForPlayPause() {
        return "fyt".equals(mediaSource) && LauncherApplication.isFytDevice()
                ? stockPlayingForIcon() : isMediaPlayingNow();
    }

    private int mIconLogState = -1;
    private String mIconLogWhy = "";
    private StartupPlayback mStartupPlayback;
    private boolean mColdBindingEnded;

    void beginColdBinding() {
        mColdBindingEnded = false;
        mStartupPlayback = new StartupPlayback();
    }

    void invalidateStartupPlayback() {
        if (mStartupPlayback != null) mStartupPlayback.invalidate();
    }

    // Both the page and its persistent window are inflated during binding. Reading the
    // session service from their pre-draw callback used to stall traversal on phones.
    public void setPlayPauseIcon() {
        if (mStartupPlayback == null || mColdBindingEnded || !mLauncher.mWorkspaceLoading || mLauncher.mPaused) {
            invalidateStartupPlayback();
            showPlayback(isMediaPlayingNow());
            return;
        }
        String source = mediaSource;
        String controller = activeController;
        boolean last = "true".equals(mLauncher.state);
        if (!mStartupPlayback.hasAnswer()) drawPlayPauseSymbol(mIconLogState >= 0 ? mIconLogState == 1 : last);
        mStartupPlayback.request(ID3_READER, mLauncher.mHandler::post, () -> {
            try {
                return isMediaPlayingNow(source, controller, last);
            } catch (RuntimeException unavailable) {
                Log.w(TAG_ICON, "Initial playback state unavailable", unavailable);
                return last;
            }
        }, playing -> {
            if (mLauncher != Launcher.getLauncher() || mLauncher.mPaused
                    || mLauncher.isDestroyed() || mLauncher.isFinishing()) return;
            showPlayback(playing);
        });
    }

    void endColdBinding() {
        // A pending read can still populate the controls unless a newer event supersedes it.
        mColdBindingEnded = true;
    }

    private void showPlayback(boolean playing) {
        // The state the tap is measured by: the stock player's own for the stock player (as at the tap)
        boolean player = "fyt".equals(mediaSource) && LauncherApplication.isFytDevice() ? stockPlayingForIcon() : playing;
        playing = mPlayPauseRequest.waiting(SystemClock.elapsedRealtime(), player) ? !player : playing;
        logIcon(playing);
        drawPlayPauseSymbol(playing);
    }

    /** Both play/pause buttons, the home screen's widget's and the bar's, show the same symbol. */
    private void drawPlayPauseSymbol(boolean playing) {
        if (this.mPlayPauseButton != null) {
            if (playing) {
                this.mPlayPauseButton.setBackground(SkinUtils.getDrawable(ResValue.getInstance().music_playpause_icon));
                setWidgetButtonsTint(mPlayPauseButton);
            } else {
                this.mPlayPauseButton.setBackground(SkinUtils.getDrawable(ResValue.getInstance().music_pause_icon));
                setWidgetButtonsTint(mPlayPauseButton);
            }
        }
        if (this.mPlayPauseButtonTwo != null) {
            if (playing) {
                this.mPlayPauseButtonTwo.setBackground(SkinUtils.getDrawable(ResValue.getInstance().music_playpause_icon));
                setBarButtonsTint(mPlayPauseButtonTwo);
            } else {
                this.mPlayPauseButtonTwo.setBackground(SkinUtils.getDrawable(ResValue.getInstance().music_pause_icon));
                setBarButtonsTint(mPlayPauseButtonTwo);
            }
        }         
    }

    /** The slider's scale and what a move of it does: the player goes to that position (PositionSlider.SEEK). */
    private void bindPositionSlider() {
        if (musicPosition == null) {
            return;
        }
        mPositionMode = null;
        musicPosition.setMax(PositionSlider.MAX);
        musicPosition.setEnabled(false);
        musicPosition.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                mPositionDragging = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                mPositionDragging = false;
                if (mPositionMode == PositionSlider.Mode.SEEK && !openLastPlayerIfNoSession()) {
                    seekTo(PositionSlider.position(seekBar.getProgress(), mPositionTotalMs));
                }
            }
        });
    }

    /**
     * Whether the player shown can be told to go to a position (PositionSlider.SEEK): com.syu.media's own file on the
     * 7870, or the media session of the app shown, or com.syu.music's session if it keeps one that seeks. The session
     * is asked once per track and play state, not at every update; one log line per answer that changes.
     */
    private boolean canSeekNow() {
        StockKindArbiter.Kind kind = StockSources.shownKind();
        boolean session = "mediaController".equals(mediaSource);
        if (PositionSlider.syuMediaFileSeekable(StockSources.isSyuMediaUnit(),
                kind == StockKindArbiter.Kind.MEDIA_MUSIC && !session)) {
            mSeekPackage = null;
            return true;
        }
        String pkg = session ? getPreferredMediaControllerPackage()
                : LauncherApplication.isFytDevice() && !StockSources.isSyuMediaUnit()
                        && StockSources.shownOverlay() == null ? MediaTransportController.STOCK_MUSIC_PACKAGE : null;
        if (pkg == null) {
            mSeekPackage = null;
            return false;
        }
        String key = pkg + "\n" + musictitle + "\n" + mLauncher.state;
        if (!key.equals(mSeekAskedFor)) {
            boolean answer = MediaTransportController.canSeek(mLauncher, pkg);
            if (mSeekAskedFor == null || answer != mSeekAnswer || !mSeekAskedFor.startsWith(pkg + "\n")) {
                Log.i(TAG_ICON, "slider " + pkg + " " + (answer ? "seek" : "show") + " (its session)");
            }
            mSeekAskedFor = key;
            mSeekAnswer = answer;
        }
        mSeekPackage = mSeekAnswer ? pkg : null;
        return mSeekAnswer;
    }

    /** The slider was let go at {@code ms}: the player shown goes there. */
    private void seekTo(long ms) {
        if (mSeekPackage != null) {
            MediaTransportController.seekToPosition(mLauncher, mSeekPackage, ms);
        } else {
            MusicService.seekSyuMedia(ms);
        }
    }

    /**
     * The slider: the position of what plays or pauses, with a knob where it can be moved, grey where there is no
     * position (PositionSlider). Not while the user drags it.
     */
    private void showPosition(long curMs, long totalMs, boolean live) {
        if (musicPosition == null) {
            return;
        }
        mPositionTotalMs = totalMs;
        PositionSlider.Mode mode = PositionSlider.mode(totalMs, live, totalMs > 0 && !live && canSeekNow());
        if (mode != mPositionMode) {
            mPositionMode = mode;
            boolean seek = mode == PositionSlider.Mode.SEEK;
            musicPosition.setEnabled(seek);
            Drawable knob = musicPosition.getThumb();
            if (knob != null) {
                knob.setAlpha(seek ? 255 : 0);
            }
            musicPosition.invalidate();
        }
        if (!mPositionDragging) {
            musicPosition.setProgress(mode == PositionSlider.Mode.GREY ? 0 : PositionSlider.value(curMs, totalMs));
        }
    }

    /** What drawPausedCover() drew last (the track and the picture's kind); null: draw again. */
    private String mPausedCoverKey;

    /**
     * The 7870's player or BT while it does not play: the file's cover, the published one or the one saved for this
     * track; with none of them the picture shown stays (PausedCover). Drawn once per track and picture.
     */
    private void drawPausedCover(String path, byte[] published) {
        boolean pending = !isId3Read(path);
        byte[] file = pending ? null : mId3Pic;
        boolean saved = path != null && path.equals(mLauncher.mPrefs.getString(PREF_LAST_ALBUM_PATH, ""));
        PausedCover.Pick pick = PausedCover.pick(file != null && file.length > 0,
                published != null && published.length > 0, saved);
        if (pick == PausedCover.Pick.KEEP) {
            return;
        }
        String key = path + "|" + pick;
        if (key.equals(mPausedCoverKey)) {
            return;
        }
        Bitmap bp;
        if (pick == PausedCover.Pick.SAVED) {
            // Saved as it was drawn, corners included
            bp = getBitmapFromPreferences();
        } else {
            byte[] picture = pick == PausedCover.Pick.FILE ? file : published;
            bp = BitmapFactory.decodeByteArray(picture, 0, picture.length);
            if (bp != null && LauncherApplication.sApp.getResources().getBoolean(R.bool.music_bitmap_circular)) {
                bp = Utils.getNameToBool("isRoundedCorner") ? Launcher.GetRoundedCornerBitmap(bp)
                        : Launcher.makeRoundCorner(bp);
            }
        }
        if (bp == null) {
            return;
        }
        mPausedCoverKey = key;
        Drawable drawable = new BitmapDrawable(mLauncher.getApplicationContext().getResources(), bp);
        if (ivALbumBg != null) {
            ivALbumBg.setImageDrawable(drawable);
        }
        if (ivALbumBgTwo != null) {
            ivALbumBgTwo.setImageDrawable(drawable);
        }
    }

    /** The last onRefresh() arguments, to draw them again once a file's cover has been read. */
    private Object[] mLastRefresh;
    /** The file whose cover was read last (main thread), the cover (null for none), and whether it has been. */
    private String mId3Path;
    private byte[] mId3Pic;
    private boolean mId3Read;
    /** The file whose read could not open it, and how often it was read (FileCoverRetry). */
    private String mId3RetryPath;
    private String mId3TriedPath;
    private int mId3Tries;

    /**
     * The cover in a track's file is read off the main thread, once per file: read there it took
     * about 30 ms of every update, once a second while the stock player played (StrictMode,
     * capture 18-10-2026 23:18:46). False while it is being read; the widget is drawn again then.
     */
    private boolean isId3Read(String path) {
        if (path.equals(mId3Path) && !path.equals(mId3RetryPath)) {
            return mId3Read;
        }
        mId3RetryPath = null;
        mId3Path = path;
        mId3Pic = null;
        if (!StockTitles.isLocalFile(path)
                && (StockSources.isSyuMediaUnit() || StockSources.shownOverlay() != null)) {
            // A stream's URL or a station: there is no file to read the tags of
            mId3Read = true;
            return true;
        }
        mId3Read = false;
        // The 7870's player: the file's picture as com.syu.media reads it, any format (FileCover). The 7862 and
        // the other units keep the launcher's ID3 reader.
        final boolean retriever = StockSources.isSyuMediaUnit();
        final int tries = path.equals(mId3TriedPath) ? mId3Tries : 0;
        ID3_READER.execute(() -> {
            byte[] pic = null;
            boolean opened = true;
            if (retriever) {
                FileCover.Result read = FileCover.read(path);
                pic = read.picture;
                opened = read.opened;
            } else {
                try {
                    Id3Info info = new Lrc().getId3Info(path);
                    pic = info != null ? info.dataPic : null;
                } catch (RuntimeException e) {
                    Log.w(Launcher.TAG, "Unreadable tags: " + path, e);
                }
            }
            byte[] cover = pic;
            boolean fileOpened = opened;
            mLauncher.mHandler.post(() -> {
                if (!path.equals(mId3Path)) {
                    return; // another track meanwhile
                }
                mId3Pic = cover;
                mId3Read = true;
                mId3TriedPath = path;
                mId3Tries = tries + 1;
                if (FileCoverRetry.readAgain(fileOpened, mId3Tries)) {
                    // Not opened (not there yet): no answer, read once more at the next update
                    mId3RetryPath = path;
                }
                redrawLastRefresh();
            });
        });
        return false;
    }

    /** One line per change of the symbol or of the way the state was found, not per draw. */
    private void logIcon(boolean playing) {
        StockKindArbiter.Kind shown = StockSources.shownKind();
        String via;
        if ("mediaController".equals(mediaSource)) {
            via = "session";
        } else if (StockSources.shownOverlay() != null) {
            via = "overlay";
        } else if (StockSources.isSyuMediaUnit() && MusicService.isSyuMediaSource()) {
            via = "syu-media";
        } else {
            via = "audio";
        }
        int state = playing ? 1 : 0;
        if (state == mIconLogState && via.equals(mIconLogWhy)) {
            return;
        }
        mIconLogState = state;
        mIconLogWhy = via;
        Log.i(TAG_ICON, "icon " + (playing ? "playing" : "paused") + " via " + via + " (src " + mediaSource
                + ", shown " + shown + ", bt " + (StockSources.isBtPlayingNow() ? 1 : 0)
                + ", channel " + CarStates.mAppID + ")");
    }

    private static final String TAG_ICON = "MusicWidget";

    private void redrawLastRefresh() {
        Object[] a = mLastRefresh;
        if (a != null) {
            refreshMusic.onRefresh((int[]) a[0], (long[]) a[1], (float[]) a[2],
                    (String[]) a[3], (byte[]) a[4], (String) a[5]);
        }
    }

    /**
     * Counts how long the session has reported no duration under the same title and answers
     * whether that makes it a YouTube live stream. While a YouTube video may still be only at its
     * start (duration 0 for a moment), draws again once the confirmation time is over: YouTube
     * will not necessarily send another update by itself.
     */
    private boolean trackZeroDuration(long totalProgress, String title) {
        if (totalProgress > 0) {
            mZeroDurationKey = null;
            cancelLiveConfirm();
            return false;
        }
        String key = activeController + "\n" + title;
        long now = SystemClock.elapsedRealtime();
        if (!key.equals(mZeroDurationKey)) {
            mZeroDurationKey = key;
            mZeroDurationSinceMs = now;
        }
        long zeroFor = now - mZeroDurationSinceMs;
        boolean live = MusicWidgetText.isYoutubeLive(activeController, totalProgress, zeroFor);
        cancelLiveConfirm();
        if (!live && activeController != null
                && MusicWidgetText.YOUTUBE_PACKAGES.contains(activeController)) {
            // A little over, so the redraw does not land just short of the limit
            mLauncher.mHandler.postDelayed(mLiveConfirm, MusicWidgetText.LIVE_CONFIRM_MS - zeroFor + 20L);
        }
        return live;
    }

    private void cancelLiveConfirm() {
        mLauncher.mHandler.removeCallbacks(mLiveConfirm);
    }

    private static final ExecutorService ID3_READER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "MusicId3");
        t.setDaemon(true);
        return t;
    });

    private String mPlayerIconPackage;
    private Bitmap mPlayerIcon;

    /** The player's icon as a cover (a track without one), kept per package; null without it. */
    private Bitmap playerIcon(String packageName) {
        if (packageName == null || packageName.isEmpty()) {
            return null;
        }
        if (packageName.equals(mPlayerIconPackage)) {
            return mPlayerIcon;
        }
        Bitmap icon = null;
        try {
            Drawable drawable = mLauncher.getPackageManager().getApplicationIcon(packageName);
            icon = Bitmap.createBitmap(PLAYER_ICON_SIZE, PLAYER_ICON_SIZE, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(icon);
            drawable.setBounds(0, 0, PLAYER_ICON_SIZE, PLAYER_ICON_SIZE);
            drawable.draw(canvas);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            icon = null;
        }
        mPlayerIconPackage = packageName;
        mPlayerIcon = icon;
        return icon;
    }

    private static final int PLAYER_ICON_SIZE = 256;

    /** The app the last track played in; see openLastPlayerIfNoSession(). */
    static final String PREF_LAST_PLAYER = "last_music_player";
    private static final String PREF_TRACK_PLAYER = "last_track_player";

    private boolean canShowIdleStockTrack() {
        String saved = mLauncher.mPrefs.getString(PREF_LAST_PLAYER, null);
        return saved == null || saved.equals(getTransportTargetPackage());
    }

    private boolean hasControllableSession(String packageName) {
        MediaController session = findSession(packageName);
        if (session == null) return false;
        try {
            PlaybackState state = session.getPlaybackState();
            return state != null && (state.getState() == PlaybackState.STATE_PAUSED
                    || MediaWidgetState.isPlaybackActive(state.getState()));
        } catch (RuntimeException e) {
            return false; // the session closed during the refresh or tap
        }
    }

    /** A paused session can still receive controls. A stopped or missing one needs its app opened. */
    private boolean openLastPlayerIfNoSession() {
        String packageName = mLauncher.mPrefs.getString(PREF_LAST_PLAYER, null);
        if (packageName == null || packageName.isEmpty()) {
            return false;
        }
        if ("fyt".equals(mediaSource) && LauncherApplication.isFytDevice()
                && (stockPlayingForIcon() || (packageName.equals(getTransportTargetPackage())
                        && CarStates.mAppID == StockSources.shownChannel() && TitleTag.isValue(musictitle)
                        && mLauncher.state != null))) {
            return false;
        }
        String current = getPreferredMediaControllerPackage();
        if (hasControllableSession(current != null ? current : packageName)) {
            return false;
        }
        Intent launchIntent;
        if (MusicService.MUSIC_PKG.equals(packageName)) {
            launchIntent = MediaTransportController.getStockMusicIntent(mLauncher);
        } else {
            launchIntent = launchIntentIfInstalled(packageName);
            if (launchIntent == null && MusicService.MEDIA_PKG.equals(packageName)) {
                launchIntent = StockSources.mediaPage(MusicService.MUSIC_PKG);
            }
        }
        if (launchIntent == null || !mLauncher.canStart(launchIntent, "music")) {
            return false;
        }
        Log.i(Launcher.TAG, "Music widget: no session of " + packageName + ", opening it");
        WindowUtil.removePip();
        refreshLeftCycleForIntent(launchIntent);
        mLauncher.startActivitySafely(null, launchIntent, "music");
        return true;
    }

    /** Its launch intent; null if it is not installed (or has nothing to open). */
    private Intent launchIntentIfInstalled(String packageName) {
        if (packageName == null || packageName.isEmpty()) {
            return null;
        }
        PackageManager pm = mLauncher.getPackageManager();
        try {
            pm.getApplicationInfo(packageName, 0);
            return pm.getLaunchIntentForPackage(packageName);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return null;
        }
    }

    public void preSetMusicWidgets() {
        restoreLastTrack();

        Bitmap savedBitmap = getBitmapFromPreferences();
        // Only under its own track's title (saved before the title key existed: as before).
        String coverTitle = mLauncher.mPrefs.getString(PREF_LAST_ALBUM_TITLE, null);
        if (savedBitmap != null && coverTitle != null && !coverTitle.equals(mTitle)) {
            savedBitmap = null;
        }
        if (savedBitmap != null) {
            Drawable drawable = new BitmapDrawable(mLauncher.getApplicationContext().getResources(), savedBitmap);
            if (this.ivALbumBg != null) {
                this.ivALbumBg.setImageDrawable(drawable);
            }
            if (this.ivALbumBgTwo != null) {
                this.ivALbumBgTwo.setImageDrawable(drawable);
            }
        } else {
            // Use default if no saved bitmap
            if (this.ivALbumBg != null) {
                this.ivALbumBg.setImageResource(ResValue.getInstance().music_album_def);
            }
            if (this.ivALbumBgTwo != null) {
                this.ivALbumBgTwo.setImageResource(ResValue.getInstance().music_album_def);
            }
        }

        mAudioManager = (AudioManager) mLauncher.getSystemService(Context.AUDIO_SERVICE);
        // The same decision as every other icon update (the session, then what the stock player
        // and the audioserver say): this one used to go by the stock player's last value alone,
        // and it is what a wake from sleep shows.
        setPlayPauseIcon();

        StockKindArbiter.Kind kind = StockSources.shownKind();
        if (StockSources.isSyuMediaUnit() && kind != null && kind.isSyuMediaKind() && mLastRefresh != null) {
            // 7870: a widget built again gets the last state of what plays or pauses at once, its cover with it;
            // a paused player sends nothing more by itself (PausedCover)
            mPausedCoverKey = null;
            mLauncher.mHandler.post(this::redrawLastRefresh);
        }
    }

    static String normalizeMediaText(String value) {
        String valid = TitleTag.valid(value);
        return valid == null ? "" : valid;
    }

    private void restoreLastTrack() {
        setTrack(normalizeMediaText(mLauncher.mPrefs.getString(MUSIC_TITLE_PREF,
                        mLauncher.mPrefs.getString(PREF_LAST_ALBUM_TITLE, null))),
                normalizeMediaText(mLauncher.mPrefs.getString(ARTIST_PREF, null)));
    }

    /** Sets both lines at once and draws them (one render instead of two). */
    void setTrack(String title, String second) {
        mTitle = title == null ? "" : title;
        mSecond = second == null ? "" : second;
        render();
    }

    /**
     * The only place that writes the four text views. Normal mode: title above, artist below (the
     * placeholder for either that is missing). One-line mode of a small widget: "artist \u2013 title"
     * on the first line and the second one gone.
     */
    void render() {
        if (tvMusicName != null && tvMusicName.getParent() instanceof HomeMusicWidget home) {
            WidgetBarLines.Text lines = home.lines();
            if (tvMusicName.getVisibility() == View.VISIBLE) {
                renderPair(tvMusicName, tvAritst, lines.oneLine(), lines == WidgetBarLines.Text.TITLE_ARTIST);
            }
        } else {
            renderPair(tvMusicName, tvAritst, mHomeCompact, false);
        }
        if (tvMusicNameTwo != null && tvMusicNameTwo.getParent() instanceof BarMusicBox box) {
            if (box.showsTrack()) renderPair(tvMusicNameTwo, tvAritstTwo, box.oneLine(), box.titleFirst());
        } else {
            renderPair(tvMusicNameTwo, tvAritstTwo, mBarCompact, barTitleFirst());
        }
    }

    private void onCompactChanged(boolean bar, boolean compact) {
        if (bar) {
            // initMusicBarView already rendered the current state on this root.
            if (mBarCompact == compact) return;
            mBarCompact = compact;
            renderPair(tvMusicNameTwo, tvAritstTwo, compact, barTitleFirst());
            return;
        }
        mHomeCompact = compact;
        render();
    }

    void releaseBarSizer() {
        if (mBarSizer != null) mBarSizer.detach();
        mBarSizer = null;
    }

    /**
     * Lets go of every view of the bar that is bound (its cover, title and artist, buttons and their layouts, its sizer):
     * the bar's window is removed while this object lives on with the launcher, and a view of the window it still held
     * kept the whole window in memory (LeakCanary on the A55, 2026-11-28: favoriteLayoutTwo after the bar on every page
     * was taken away). The page's own bar is bound again afterwards (Workspace.refreshWidgetBarAfterWake).
     */
    void releaseBarViews() {
        releaseBarTexts();
        releaseBarSizer();
        ivALbumBgTwo = null;
        mPlayPauseButtonTwo = null;
        mMusicPrevButtonTwo = null;
        mMusicNextButtonTwo = null;
        mMusicFavoriteButtonTwo = null;
        prevLayoutTwo = null;
        playPauseLayoutTwo = null;
        nextLayoutTwo = null;
        favoriteLayoutTwo = null;
    }

    /** Lets go of the bar's title and artist views; a bar that is no longer bound does not scroll (MarqueeRestart). */
    void releaseBarTexts() {
        MarqueeRestart.release(tvMusicNameTwo, null);
        MarqueeRestart.release(tvAritstTwo, null);
        tvMusicNameTwo = null;
        tvAritstTwo = null;
    }

    /** Sizes the widgets again, for after a wake and a rebuilt bar. */
    void refreshSizes() {
        if (mHomeSizer != null) {
            mHomeSizer.refresh();
        }
        if (mBarSizer != null) {
            mBarSizer.refresh();
        }
    }

    /** The bar's one line reads "title - artist" when the user chose that order (see WidgetBarLines). */
    private boolean barTitleFirst() {
        return WidgetBarLayout.lineText(mLauncher.mPrefs) == WidgetBarLines.Text.TITLE_ARTIST;
    }

    private void renderPair(TextView first, TextView second, boolean compact, boolean titleFirst) {
        if (first == null && second == null) {
            return;
        }
        String firstText;
        String secondText = null;
        if (compact) {
            firstText = MusicWidgetText.compactLine(mTitle, mSecond,
                    mLauncher.getString(R.string.music_name), titleFirst);
        } else if (mLauncher.mPrefs != null && mLauncher.mPrefs.getBoolean(Keys.MUSIC_ONLY_KNOWN_TEXT, false)) {
            // Only what is known, one text on one line (MusicWidgetText.knownLines)
            String[] lines = MusicWidgetText.knownLines(mTitle, mSecond, mLauncher.getString(R.string.music_name));
            firstText = lines[0];
            secondText = lines[1];
        } else {
            firstText = mTitle.isEmpty() ? mLauncher.getString(R.string.music_name) : mTitle;
            secondText = mSecond.isEmpty() ? mLauncher.getString(R.string.music_author) : mSecond;
        }
        boolean changed = false;
        if (first != null) {
            if (!first.getText().toString().equals(firstText)) {
                changed = true;
                first.setText(firstText);
            } else if (mediaSource != null && !mediaSource.equals(mLauncher.helpers.returnMediaSourcePre())) {
                // restarts the marquee when the source changed but the text did not
                mLauncher.helpers.setMediaSourcePre(mediaSource);
                first.setText("\u0020" + firstText + "\u0020");
            }
            first.setSelected(true);
        }
        if (second != null) {
            if (compact || secondText == null) {
                second.setVisibility(View.GONE);
            } else {
                second.setVisibility(View.VISIBLE);
                if (!second.getText().toString().equals(secondText)) {
                    changed = true;
                    second.setText(secondText);
                }
                second.setSelected(true);
            }
        }
        // A single-line TextView may keep its old measured bounds after a text change.
        if (changed && first != null && first.getParent() instanceof HomeMusicWidget home) home.requestLayout();
    }

    private void showPlayerTrack(String rawTitle, String rawArtist, boolean radio, boolean live) {
        String title = normalizeMediaText(rawTitle);
        String artist = normalizeMediaText(rawArtist);
        SharedPreferences prefs = mLauncher.mPrefs;
        String player = getTransportTargetPackage();
        String lastPlayer = prefs.getString(PREF_LAST_PLAYER, null);
        String trackPlayer = prefs.getString(PREF_TRACK_PLAYER, lastPlayer);
        if (title.isEmpty() && artist.isEmpty()) {
            if ("true".equals(mLauncher.state) && player != null && !player.equals(lastPlayer)) {
                // Playback can start before the new app publishes any track metadata.
                prefs.edit().putString(PREF_TRACK_PLAYER, trackPlayer == null ? "" : trackPlayer)
                        .putString(PREF_LAST_PLAYER, player).apply();
            }
            restoreLastTrack();
            return;
        }
        String savedTitle = prefs.getString(MUSIC_TITLE_PREF, "");
        String savedArtist = prefs.getString(ARTIST_PREF, "");
        boolean samePlayer = android.text.TextUtils.equals(player, trackPlayer);
        if (title.isEmpty() && samePlayer && artist.equals(savedArtist)) {
            title = savedTitle;
        }
        boolean sameTrack = samePlayer && title.equals(savedTitle);
        if (sameTrack && artist.isEmpty()) {
            artist = savedArtist;
        }
        if (!sameTrack || !artist.equals(savedArtist) || !android.text.TextUtils.equals(player, lastPlayer)) {
            prefs.edit().putString(MUSIC_TITLE_PREF, title).putString(ARTIST_PREF, artist)
                    .putString(PREF_TRACK_PLAYER, player).putString(PREF_LAST_PLAYER, player).apply();
        }
        setTrack(title, MusicWidgetText.secondLine(radio, artist, live));
    }

    void saveBitmapToPreferences(Bitmap bitmap, String currentPath) {
        if (bitmap == null || currentPath == null) return;
        
        // Check if this is the same path we just processed
        if (currentPath.equals(lastProcessedPath)) {
            return;
        }
        // Here, on the main thread, where it is read: set on the saving thread, a quick track
        // change could check against an old value.
        lastProcessedPath = currentPath;
        final String coverTitle = normalizeMediaText(musictitle);

        // One thread, in order: the last track's cover is the one left in the file (four
        // threads could finish two quick saves the other way round).
        ALBUM_ART_SAVER.execute(() -> {
            try {
                // Double-check with persisted path
                String lastSavedPath = mLauncher.mPrefs.getString(PREF_LAST_ALBUM_PATH, "");
                if (currentPath.equals(lastSavedPath)) {
                    return; // Already saved for this path
                }

                ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.PNG, 80, byteArrayOutputStream);
                if (!writeAlbumArt(mLauncher, byteArrayOutputStream.toByteArray())) {
                    return;
                }
                synchronized (ALBUM_ART_LOCK) {
                    sAlbumArt = bitmap;
                    sAlbumArtLoaded = true;
                }

                // The cover is a file: only its track's path and title are preferences.
                mLauncher.mPrefs.edit()
                        .putString(PREF_LAST_ALBUM_PATH, currentPath)
                        .putString(PREF_LAST_ALBUM_TITLE, coverTitle)
                        .remove(PREF_LAST_ALBUM_ART)
                        .apply();
            } catch (Exception e) {
                Log.e(Launcher.TAG, "saveBitmapToPreferences: " + e.getMessage());
            }
        });
    }

    /** Saves the covers, one after the other; see saveBitmapToPreferences(). */
    private static final java.util.concurrent.ExecutorService ALBUM_ART_SAVER =
            java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "AlbumArtSave");
                t.setDaemon(true);
                return t;
            });
    private static final Object ALBUM_ART_LOCK = new Object();

    Bitmap getBitmapFromPreferences() {
        if (sAlbumArtLoaded) return sAlbumArt;
        // Not read yet by the start-up warm-up (preloadAlbumArt()): read here, once.
        preloadAlbumArt(mLauncher);
        return sAlbumArt;
    }

    /** The last cover, kept: read from its file once, off the main thread at a start. */
    private static volatile Bitmap sAlbumArt;
    private static volatile boolean sAlbumArtLoaded;

    /** Reads the last cover into memory; called by the start-up warm-up thread. */
    static void preloadAlbumArt(Context context) {
        if (sAlbumArtLoaded) return;
        Bitmap read = null;
        try {
            File file = albumArtFile(context);
            read = file.isFile() ? BitmapFactory.decodeFile(file.getPath()) : null;
        } catch (Exception e) {
            Log.w(Launcher.TAG, "album art not read: " + e);
        }
        synchronized (ALBUM_ART_LOCK) {
            // A cover saved (or moved) meanwhile is newer than the one just read
            if (!sAlbumArtLoaded) {
                sAlbumArt = read;
                sAlbumArtLoaded = true;
            }
        }
    }

    /** The last cover, as a PNG file of its own. */
    private static File albumArtFile(Context context) {
        return new File(context.getFilesDir(), "last_album_art.png");
    }

    /** Writes the cover through a temporary file, so a half-written one is never read. */
    private static boolean writeAlbumArt(Context context, byte[] png) {
        File file = albumArtFile(context);
        File tmp = new File(file.getPath() + ".tmp");
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(tmp)) {
            out.write(png);
        } catch (java.io.IOException e) {
            Log.w(Launcher.TAG, "album art not saved: " + e);
            tmp.delete();
            return false;
        }
        if (!tmp.renameTo(file)) {
            tmp.delete();
            return false;
        }
        return true;
    }

    /**
     * Moves a cover kept in the default preferences (as Base64, a quarter of a megabyte) to its
     * file. In the preferences it made reading them take two seconds at a cold start, and every
     * write of any setting write it all again. Off the main thread; once.
     */
    static void migrateAlbumArt(Context context, SharedPreferences prefs) {
        if (!prefs.contains(PREF_LAST_ALBUM_ART)) return;
        try {
            String encoded = prefs.getString(PREF_LAST_ALBUM_ART, null);
            if (encoded != null) {
                byte[] png = Base64.decode(encoded, Base64.DEFAULT);
                if (writeAlbumArt(context, png)) {
                    Bitmap moved = BitmapFactory.decodeByteArray(png, 0, png.length);
                    synchronized (ALBUM_ART_LOCK) {
                        sAlbumArt = moved;
                        sAlbumArtLoaded = true;
                    }
                }
            }
        } catch (RuntimeException e) {
            Log.w(Launcher.TAG, "album art not moved: " + e);
        }
        prefs.edit().remove(PREF_LAST_ALBUM_ART).apply();
    }

    public void initMusicWidgetView(View musicWidgetView) {
        if (musicWidgetView != null) {
            mPlayPauseButton = musicWidgetView.findViewById(ResValue.getInstance().musicbutton_playpause);
            mMusicPrevButton = musicWidgetView.findViewById(ResValue.getInstance().musicbutton_prev);
            mMusicNextButton = musicWidgetView.findViewById(ResValue.getInstance().musicbutton_next);
            mMusicFavoriteButton = musicWidgetView.findViewById(ResValue.getInstance().musicbutton_favorite);
            setWidgetButtonsTint(mPlayPauseButton);
            setWidgetButtonsTint(mMusicPrevButton);
            setWidgetButtonsTint(mMusicNextButton);
            updateFavoriteButtonState(MediaFavoriteController.FAVORITE_STATE_UNKNOWN);
            tvMusicName = musicWidgetView.findViewById(ResValue.getInstance().tv_musicName);
            ivALbumBg = musicWidgetView.findViewById(ResValue.getInstance().iv_album_bg);
            ivMusicScore = musicWidgetView.findViewById(ResValue.getInstance().music_score);
            ivMusicScore2 = musicWidgetView.findViewById(ResValue.getInstance().music_score2);
            tvAritst = musicWidgetView.findViewById(ResValue.getInstance().tv_artist);
            tvAlbum = musicWidgetView.findViewById(ResValue.getInstance().tv_album);
            tvCurTime = musicWidgetView.findViewById(ResValue.getInstance().music_cur_time);
            tvTotalTime = musicWidgetView.findViewById(ResValue.getInstance().music_total_time);
            mLauncher.mTvMusic = musicWidgetView.findViewById(ResValue.getInstance().tv_music);
            musicSeekBar = musicWidgetView.findViewById(ResValue.getInstance().music_seekbar);
            musicProgress = musicWidgetView.findViewById(ResValue.getInstance().music_progress);
            musicPosition = musicWidgetView.findViewById(R.id.music_position);
            bindPositionSlider();
            widgetTint = WidgetStyler.widgetsTint(mLauncher.mPrefs);
            ViewTint.tintProgress(musicProgress, widgetTint);
            PositionSliderLook.tint(musicPosition, widgetTint);
            ViewTint.tintText(musicWidgetView.findViewById(ResValue.getInstance().tv_musicName), widgetTint);
            ViewTint.tintText(musicWidgetView.findViewById(ResValue.getInstance().tv_artist), widgetTint);
            mLauncher.putCustomView(Config.WS_Music, musicWidgetView.findViewById(ResValue.getInstance().rl_music));
            View root = mLauncher.getCustomView(Config.WS_Music);
            if (root instanceof HomeMusicWidget home) {
                mHomeSizer = null;
                home.bind(mLauncher, this::render);
            } else {
                if (root != null) root.setOnClickListener(mLauncher);
                mHomeSizer = MusicWidgetSizer.attach(root, false, this::onCompactChanged);
                render();
            }
        }
    }

    public void initMusicBarView(View musicBarView) {
        if (musicBarView != null) {
            mPlayPauseButtonTwo = musicBarView.findViewById(ResValue.getInstance().musicbutton_playpause_two);
            mMusicPrevButtonTwo = musicBarView.findViewById(ResValue.getInstance().musicbutton_prev_two);
            mMusicNextButtonTwo = musicBarView.findViewById(ResValue.getInstance().musicbutton_next_two);
            mMusicFavoriteButtonTwo = musicBarView.findViewById(ResValue.getInstance().musicbutton_favorite_two);
            setBarButtonsTint(mPlayPauseButtonTwo);
            setBarButtonsTint(mMusicPrevButtonTwo);
            setBarButtonsTint(mMusicNextButtonTwo);
            updateFavoriteButtonState(MediaFavoriteController.FAVORITE_STATE_UNKNOWN);
            // The bar that was bound before (the page's own, or its window) stops scrolling its texts
            TextView titleBefore = tvMusicNameTwo;
            TextView artistBefore = tvAritstTwo;
            tvMusicNameTwo = musicBarView.findViewById(ResValue.getInstance().tv_musicName_two);
            // A hidden cover is not set at all: every place that sets the bar's cover skips a null view
            ivALbumBgTwo = mLauncher.mPrefs.getBoolean(com.android.launcher66.settings.Keys.WIDGET_BAR_NO_COVER, false)
                    ? null : musicBarView.findViewById(ResValue.getInstance().iv_album_bg_two);
            tvAritstTwo = musicBarView.findViewById(ResValue.getInstance().tv_artist_two);
            View musicWidget = musicBarView.findViewById(ResValue.getInstance().rl_music_two);
            if (musicWidget != null) {
                musicWidget.setOnClickListener(this::openActiveMusicPlayer);
            }
            // The page and the overlay have different roots. Only the active
            // bar may change the shared compact mode after a handover.
            releaseBarSizer();
            // The user's own arrangement sizes itself while it is measured (BarMusicBox)
            if (BarMusicBox.in(musicWidget) == null) {
                mBarSizer = MusicWidgetSizer.attach(musicWidget, true, this::onCompactChanged);
            }
            render();
            // The texts scroll in the bar that is bound, from the start, and in no other (MarqueeRestart)
            MarqueeRestart.release(titleBefore, tvMusicNameTwo);
            MarqueeRestart.release(artistBefore, tvAritstTwo);
            MarqueeRestart.watch(tvMusicNameTwo);
            MarqueeRestart.watch(tvAritstTwo);
            if (titleBefore != tvMusicNameTwo) {
                Log.d(Launcher.TAG, "Bar music texts bound to another bar: scrolling restarted there"
                        + (titleBefore == null ? "" : ", stopped in the one before"));
            }
        }
    }

    public void bindMusicWidgetOnclickListener(View musicWidgetView) {
        mAudioManager = (AudioManager) mLauncher.getSystemService(Context.AUDIO_SERVICE);

        prevLayout = musicWidgetView.findViewById(R.id.constraint_layout_prev);
        playPauseLayout = musicWidgetView.findViewById(R.id.constraint_layout_playpause);
        nextLayout = musicWidgetView.findViewById(R.id.constraint_layout_next);
        favoriteLayout = musicWidgetView.findViewById(R.id.constraint_layout_favorite);
        
        // Set up previous button
        View.OnClickListener prevClickListener = v -> onPrevButtonClicked(false);
        prevLayout.setOnClickListener(prevClickListener);
        if (mMusicPrevButton != null) {
            mMusicPrevButton.setOnClickListener(prevClickListener);
        }
        
        // Set up play/pause button
        View.OnClickListener playPauseClickListener = v -> onPlayPauseButtonClicked(false);
        playPauseLayout.setOnClickListener(playPauseClickListener);
        if (mPlayPauseButton != null) {
            mPlayPauseButton.setOnClickListener(playPauseClickListener);
        }
        
        // Set up next button
        View.OnClickListener nextClickListener = v -> onNextButtonClicked(false);
        nextLayout.setOnClickListener(nextClickListener);
        if (mMusicNextButton != null) {
            mMusicNextButton.setOnClickListener(nextClickListener);
        }

        View.OnClickListener favoriteClickListener = v -> onFavoriteButtonClicked(false);
        if (favoriteLayout != null) {
            favoriteLayout.setOnClickListener(favoriteClickListener);
        }
        if (mMusicFavoriteButton != null) {
            mMusicFavoriteButton.setOnClickListener(favoriteClickListener);
            mMusicFavoriteButton.setClickable(mMusicFavoriteButton.isEnabled());
        }
        
        // Make layouts clickable
        prevLayout.setClickable(true);
        playPauseLayout.setClickable(true);
        nextLayout.setClickable(true);
        if (favoriteLayout != null) {
            favoriteLayout.setClickable(true);
        }
        
        prevLayout.setFocusable(true);
        playPauseLayout.setFocusable(true);
        nextLayout.setFocusable(true);
        if (favoriteLayout != null) {
            favoriteLayout.setFocusable(true);
        }
    }

    public void bindMusicBarOnclickListener(View musicBarView) {
        mAudioManager = (AudioManager) mLauncher.getSystemService(Context.AUDIO_SERVICE);

        prevLayoutTwo = musicBarView.findViewById(R.id.constraint_layout_prev_two);
        playPauseLayoutTwo = musicBarView.findViewById(R.id.constraint_layout_playpause_two);
        nextLayoutTwo = musicBarView.findViewById(R.id.constraint_layout_next_two);
        favoriteLayoutTwo = musicBarView.findViewById(R.id.constraint_layout_favorite_two);
        
        // Set up previous button
        View.OnClickListener prevClickListener = v -> onPrevButtonClicked(true);
        prevLayoutTwo.setOnClickListener(prevClickListener);
        if (mMusicPrevButtonTwo != null) {
            mMusicPrevButtonTwo.setOnClickListener(prevClickListener);
        }
        
        // Set up play/pause button
        View.OnClickListener playPauseClickListener = v -> onPlayPauseButtonClicked(true);
        playPauseLayoutTwo.setOnClickListener(playPauseClickListener);
        if (mPlayPauseButtonTwo != null) {
            mPlayPauseButtonTwo.setOnClickListener(playPauseClickListener);
        }
        
        // Set up next button
        View.OnClickListener nextClickListener = v -> onNextButtonClicked(true);
        nextLayoutTwo.setOnClickListener(nextClickListener);
        if (mMusicNextButtonTwo != null) {
            mMusicNextButtonTwo.setOnClickListener(nextClickListener);
        }

        View.OnClickListener favoriteClickListener = v -> onFavoriteButtonClicked(true);
        if (favoriteLayoutTwo != null) {
            favoriteLayoutTwo.setOnClickListener(favoriteClickListener);
        }
        if (mMusicFavoriteButtonTwo != null) {
            mMusicFavoriteButtonTwo.setOnClickListener(favoriteClickListener);
            mMusicFavoriteButtonTwo.setClickable(mMusicFavoriteButtonTwo.isEnabled());
        }
        
        // Make LayoutTwos clickable
        prevLayoutTwo.setClickable(true);
        playPauseLayoutTwo.setClickable(true);
        nextLayoutTwo.setClickable(true);
        if (favoriteLayoutTwo != null) {
            favoriteLayoutTwo.setClickable(true);
        }
        
        prevLayoutTwo.setFocusable(true);
        playPauseLayoutTwo.setFocusable(true);
        nextLayoutTwo.setFocusable(true);
        if (favoriteLayoutTwo != null) {
            favoriteLayoutTwo.setFocusable(true);
        }
    }

    public void onFavoriteButtonClicked(boolean barView) {
        if (barView && mLauncher.mWorkspace != null) {
            mLauncher.mWorkspace.scheduleAutoHide();
        }
        if (openLastPlayerIfNoSession()) {
            return;
        }
        String preferredPackage = getPreferredMediaControllerPackage();
        // Both button containers are also click targets, even when their buttons are disabled.
        if (waitingForFavoriteConfirmation(preferredPackage)) {
            return;
        }
        if (MediaFavoriteController.isFavoriteTemporarilyDisabledPackage(preferredPackage)) {
            // Logged: from the outside a press refused here does nothing at all.
            Log.i(Launcher.TAG, "Favorite press ignored: " + preferredPackage + " not ready (status or video id)");
            updateFavoriteButtonState(MediaFavoriteController.FAVORITE_STATE_UNKNOWN, false);
            return;
        }
        int stateBefore = MediaFavoriteController.getCurrentFavoriteState(mLauncher, preferredPackage);
        boolean sent = MediaFavoriteReceiver.handleFavoriteAction(mLauncher, preferredPackage);
        if (sent) {
            if (MediaFavoriteController.isYouTubeMusicPackage(preferredPackage)) {
                pendingFavoritePackage = preferredPackage;
                pendingFavoriteTitle = mTitle;
                expectedFavoriteState = stateBefore == MediaFavoriteController.FAVORITE_STATE_FAVORITED
                        ? MediaFavoriteController.FAVORITE_STATE_NOT_FAVORITED
                        : MediaFavoriteController.FAVORITE_STATE_FAVORITED;
                mLauncher.mHandler.postDelayed(favoriteConfirmationTimeout, YT_MUSIC_CONFIRM_TIMEOUT_MS);
                updateFavoriteButtonState();
            } else if (stateBefore == MediaFavoriteController.FAVORITE_STATE_FAVORITED) {
                updateFavoriteButtonState(MediaFavoriteController.FAVORITE_STATE_NOT_FAVORITED);
            } else if (stateBefore == MediaFavoriteController.FAVORITE_STATE_NOT_FAVORITED) {
                updateFavoriteButtonState(MediaFavoriteController.FAVORITE_STATE_FAVORITED);
            } else {
                updateFavoriteButtonState(MediaFavoriteController.getCurrentFavoriteState(mLauncher, preferredPackage));
            }
            mLauncher.mHandler.postDelayed(this::updateFavoriteButtonState, 700);
        }
    }

    void updateFavoriteButtonState() {
        String preferredPackage = getPreferredMediaControllerPackage();
        if (MediaFavoriteController.isFavoriteTemporarilyDisabledPackage(preferredPackage)) {
            // Greyed out and not pressable; FM of com.syu.media still shows the state the app has
            int shown = preferredPackage == null
                    ? MediaFavoriteController.getReadOnlyFavoriteState()
                    : MediaFavoriteController.FAVORITE_STATE_UNKNOWN;
            updateFavoriteButtonState(shown, false);
            return;
        }
        updateFavoriteButtonState(MediaFavoriteController.getCurrentFavoriteState(mLauncher, preferredPackage));
    }

    void updateFavoriteButtonState(int favoriteState) {
        updateFavoriteButtonState(favoriteState, true);
    }

    /** The track shown is liked: its heart keeps its red inside, its outline takes the buttons' colour (HeartTint). */
    private boolean mHeartLiked;

    private boolean waitingForFavoriteConfirmation(String preferredPackage) {
        if (pendingFavoritePackage == null) {
            return false;
        }
        if (pendingFavoritePackage.equals(preferredPackage) && pendingFavoriteTitle.equals(mTitle)) {
            return true;
        }
        clearFavoriteConfirmation();
        return false;
    }

    private void clearFavoriteConfirmation() {
        pendingFavoritePackage = null;
        mLauncher.mHandler.removeCallbacks(favoriteConfirmationTimeout);
    }

    void updateFavoriteButtonState(int favoriteState, boolean enabled) {
        if (waitingForFavoriteConfirmation(getPreferredMediaControllerPackage())) {
            if (favoriteState == expectedFavoriteState) {
                clearFavoriteConfirmation();
            } else {
                enabled = false;
            }
        }
        mHeartLiked = favoriteState == MediaFavoriteController.FAVORITE_STATE_FAVORITED;
        int drawable = mHeartLiked
                ? R.drawable.music_favorite_p
                : R.drawable.btn_ic_favorite;
        setFavoriteButtonBackground(mMusicFavoriteButton, drawable, false, enabled);
        setFavoriteButtonBackground(mMusicFavoriteButtonTwo, drawable, true, enabled);
    }

    void setFavoriteButtonBackground(Button button, int drawable, boolean barView, boolean enabled) {
        if (button == null) {
            return;
        }
        button.setEnabled(enabled);
        // A disabled heart lets its container receive the tap and open an idle player.
        button.setClickable(enabled);
        button.setAlpha(enabled ? 1f : 0.45f);
        button.setBackground(SkinUtils.getDrawable(drawable));
        if (barView) {
            barTint = WidgetStyler.barTint(mLauncher.mPrefs);
            tintHeart(button, mHeartLiked, barTint);
        } else {
            widgetTint = WidgetStyler.widgetsTint(mLauncher.mPrefs);
            tintHeart(button, mHeartLiked, widgetTint);
        }
    }

    /**
     * The heart in the buttons' colour (HeartTint): the heart not liked tinted whole, a liked one only on its outline
     * layer, after the view's tint, which is handed to every layer. Again after every new background: the layer's
     * colour is not carried to the next one.
     */
    static void tintHeart(View button, boolean liked, int tint) {
        ViewTint.tintBackground(button, HeartTint.viewTint(liked, tint));
        ViewTint.tintBackgroundLayer(button, R.id.heart_outline, HeartTint.outlineTint(liked, tint));
    }

    /**
     * Where the transport buttons go: the session's app, or on an FYT unit the stock player whose
     * track the widget shows (its play state does not matter, see dispatchToStockPlayer()).
     */
    String getTransportTargetPackage() {
        if ("fyt".equals(mediaSource) && LauncherApplication.isFytDevice()) {
            String overlay = StockSources.overlayPackage();
            if (overlay != null) {
                return overlay;
            }
            return MusicService.isSyuMediaSource() || StockSources.isSyuMediaUnit()
                    ? MusicService.MEDIA_PKG : MusicService.MUSIC_PKG;
        }
        return getPreferredMediaControllerPackage();
    }

    String getPreferredMediaControllerPackage() {
        if ("mediaController".equals(mediaSource) && activeController != null && !activeController.isEmpty()) {
            return activeController;
        }
        return null;
    }

    void refreshLeftCycleForIntent(Intent launchIntent) {
        if (launchIntent == null || launchIntent.getComponent() == null) {
            return;
        }

        final ComponentName componentName = launchIntent.getComponent();
        // The title is in the launcher's own app list; reading the label from the APK is a disk
        // read (it opened com.syu.media's APK on the main thread at every tap on the widget).
        // An app that is not in the list gets its label in the background.
        String listed = LauncherAppState.getInstance().getIconCache().getCachedTitle(componentName);
        if (listed != null) {
            applyLeftCycle(componentName, listed);
            return;
        }
        final PackageManager pm = mLauncher.getPackageManager();
        new Thread(() -> {
            try {
                ApplicationInfo appInfo = pm.getApplicationInfo(componentName.getPackageName(), 0);
                String appTitle = appInfo.loadLabel(pm).toString();
                mLauncher.mHandler.post(() -> applyLeftCycle(componentName, appTitle));
            } catch (PackageManager.NameNotFoundException e) {
                Log.w(Launcher.TAG, "Unable to refresh music app cycle", e);
            }
        }, "MusicWidgetLabel").start();
    }

    private void applyLeftCycle(ComponentName componentName, String appTitle) {
        AppListBean bean = new AppListBean(appTitle, componentName.getPackageName(), componentName.getClassName());
        mLauncher.mAppBars.refreshLeftCycle(bean);
        mLauncher.cleanWidgetBar();
    }

    void openActiveMusicPlayer(View v) {
        if (v != null && v.getId() == R.id.rl_music_two) BarMusicActions.tap(v, this::openPlayer);
        else openPlayer(v);
    }

    /** The bar's music widget, before a touch that came down reaches it (BarMusicActions). */
    void onBarTouchDown() {
        BarMusicActions.armLongPress(tvMusicNameTwo, this::openPlayer);
    }

    private void openPlayer(View v) {
        if (openLastPlayerIfNoSession()) {
            return;
        }
        Intent launchIntent = MediaTransportController.getActivePlayerLaunchIntent(
                mLauncher,
                getPreferredMediaControllerPackage()
        );
        // The panes go only for a player that will open (WidgetLaunchRule): with no player to open they stay
        if (launchIntent == null || !mLauncher.canStart(launchIntent, "music")) {
            return;
        }
        WindowUtil.removePip();
        refreshLeftCycleForIntent(launchIntent);
        mLauncher.startActivitySafely(v, launchIntent, "music");
    }

    public void onPrevButtonClicked(boolean barView) {
        Log.d(TAG_ICON, "previous tap on the " + (barView ? "bar" : "home screen") + " (src " + mediaSource + ")");
        if (barView) {
            mLauncher.mWorkspace.scheduleAutoHide();
        }
        if (openLastPlayerIfNoSession()) {
            return;
        }

        if (mLauncher.mRadioWidget.isRadioPlaying() && "mediaController".equals(mediaSource)) {
            openActiveMusicPlayer(null);
            return;
        }

        MediaTransportController.handleAction(
                mLauncher,
                MediaTransportController.ACTION_PREVIOUS,
                getTransportTargetPackage()
        );
    }

    public void onPlayPauseButtonClicked(boolean barView) {
        // From the first tap use live responses, including the optimistic tap symbol.
        endColdBinding();
        invalidateStartupPlayback();
        if (barView) {
            mLauncher.mWorkspace.scheduleAutoHide();
        }
        if (openLastPlayerIfNoSession()) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        boolean playingAtTap = playingForPlayPause();
        if (!mPlayPauseRequest.tap(now, playingAtTap)) {
            // The tap before still waits for the player: a second one would toggle it back (PlayPauseRequest)
            Log.d(TAG_ICON, "play/pause tap on the " + (barView ? "bar" : "home screen")
                    + " not taken: the one before waits for the player");
            return;
        }
        Log.d(TAG_ICON, "play/pause tap on the " + (barView ? "bar" : "home screen") + ": "
                + (playingAtTap ? "pause" : "play") + " (src " + mediaSource + ")");
        // The tap's symbol at once, on both buttons; the redraws keep it until the player answers
        drawPlayPauseSymbol(!playingAtTap);
        // The state may never change (the command was lost): the live state is drawn again then
        mLauncher.mHandler.postDelayed(this::redrawLastRefresh, PlayPauseRequest.HOLD_MS + 50);
        if ("fyt".equals(mediaSource) && !LauncherApplication.isFytDevice()) {
            // The source a restart starts with; no stock player to ask on another device:
            // the session the system would send the key to.
            MediaTransportController.handleAction(mLauncher,
                    MediaTransportController.ACTION_PLAY_PAUSE, getPreferredMediaControllerPackage());
        } else if ("fyt".equals(mediaSource)) {
            // com.syu.music, or com.syu.media on the 7870 (which takes no intents)
            MediaTransportController.dispatchToStockPlayer(mLauncher,
                    MediaTransportController.ACTION_PLAY_PAUSE);
        } else if ("mediaController".equals(mediaSource)) {
            boolean activeControllerAppRunning = false;
            List<MediaController> controllers = activeSessions();
            if (controllers != null) {
                for (MediaController controller : controllers) {
                    if (controller.getPackageName().equals(activeController)) {
                        activeControllerAppRunning = true;
                        PlaybackState state = controller.getPlaybackState();
                        int playbackState = (state != null) ? state.getState() : PlaybackState.STATE_NONE;
                        // Buffering is playing too: a play sent to it again would be lost. At once, not
                        // after a delay: the symbol already shows the tap.
                        if (MediaWidgetState.isPlaybackActive(playbackState)) {
                            controller.getTransportControls().pause();
                        } else {
                            controller.getTransportControls().play();
                        }
                        break;
                    }
                }
            }
            if (!activeControllerAppRunning || mLauncher.mRadioWidget.isRadioPlaying()) {
                // Uninstalled meanwhile: nothing to open (it used to crash here)
                Intent launchIntent = launchIntentIfInstalled(activeController);
                if (launchIntent != null) {
                    WindowUtil.removePip();
                    refreshLeftCycleForIntent(launchIntent);
                    mLauncher.startActivitySafely(null, launchIntent, "music");
                }
            }
        }

        // The real state once more, for a player slow to answer (after a long sleep, say); while the tap
        // waits these keep its symbol
        mLauncher.mHandler.postDelayed(this::setPlayPauseIcon, 500);
        mLauncher.mHandler.postDelayed(this::setPlayPauseIcon, PLAY_PAUSE_RECHECK_MS);
    }

    /** After a tap: the second look at the real state, see onPlayPauseButtonClicked(). */
    private static final long PLAY_PAUSE_RECHECK_MS = 1500L;

    public void onNextButtonClicked(boolean barView) {
        Log.d(TAG_ICON, "next tap on the " + (barView ? "bar" : "home screen") + " (src " + mediaSource + ")");
        if (barView) {
            mLauncher.mWorkspace.scheduleAutoHide();
        }
        if (openLastPlayerIfNoSession()) {
            return;
        }

        if (mLauncher.mRadioWidget.isRadioPlaying() && "mediaController".equals(mediaSource)) {
            openActiveMusicPlayer(null);
            return;
        }

        MediaTransportController.handleAction(
                mLauncher,
                MediaTransportController.ACTION_NEXT,
                getTransportTargetPackage()
        );
    }

    void setBarButtonsTint(Button button) {
        if (button == null) {
            return;
        }
        barTint = WidgetStyler.barTint(mLauncher.mPrefs);
        ViewTint.tintBackground(button, barTint);
    }

    void setWidgetButtonsTint(Button button) {
        if (button == null) {
            return;
        }
        widgetTint = WidgetStyler.widgetsTint(mLauncher.mPrefs);
        ViewTint.tintBackground(button, widgetTint);
    }

    /**
     * The look of the music widget and of the music part of the bar on the views that are on the screen now
     * (WidgetStyler): the buttons, the progress bar and the titles, each by the setting of its own, in both directions.
     *
     * @param count incremented by the views that were styled
     */
    void applyStyle(WidgetStyle style, int[] count) {
        widgetTint = style.tint(WidgetStyle.Role.WIDGET_BUTTON);
        barTint = style.tint(WidgetStyle.Role.BAR_BUTTON);
        for (Button button : new Button[] {mPlayPauseButton, mMusicPrevButton, mMusicNextButton}) {
            ViewTint.tintBackground(button, widgetTint);
            count[0] += button != null ? 1 : 0;
        }
        for (Button button : new Button[] {mPlayPauseButtonTwo, mMusicPrevButtonTwo, mMusicNextButtonTwo}) {
            ViewTint.tintBackground(button, barTint);
            count[0] += button != null ? 1 : 0;
        }
        // A liked heart keeps its red inside; its outline takes the buttons' colour (HeartTint)
        tintHeart(mMusicFavoriteButton, mHeartLiked, widgetTint);
        tintHeart(mMusicFavoriteButtonTwo, mHeartLiked, barTint);
        count[0] += (mMusicFavoriteButton != null ? 1 : 0) + (mMusicFavoriteButtonTwo != null ? 1 : 0);
        ViewTint.tintProgress(musicProgress, style.tint(WidgetStyle.Role.WIDGET_PROGRESS));
        // The slider's played part and its knob take the same colour (the knob is not a progress layer)
        PositionSliderLook.tint(musicPosition, style.tint(WidgetStyle.Role.WIDGET_PROGRESS));
        ViewTint.tintText(tvMusicName, style.tint(WidgetStyle.Role.WIDGET_TEXT));
        ViewTint.tintText(tvAritst, style.tint(WidgetStyle.Role.WIDGET_TEXT));
        ViewTint.tintText(tvMusicNameTwo, style.tint(WidgetStyle.Role.BAR_TEXT));
        ViewTint.tintText(tvAritstTwo, style.tint(WidgetStyle.Role.BAR_TEXT));
        count[0] += (musicProgress != null ? 1 : 0) + (tvMusicName != null ? 1 : 0) + (tvAritst != null ? 1 : 0)
                + (tvMusicNameTwo != null ? 1 : 0) + (tvAritstTwo != null ? 1 : 0);
    }
}
