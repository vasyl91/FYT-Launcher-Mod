package com.android.launcher66

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.MediaMetadata
import android.media.MediaMetadataRetriever
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.annotation.CallSuper
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.preference.PreferenceManager
import com.android.launcher66.settings.Helpers
import com.fyt.car.LauncherNotify
import com.fyt.car.MusicService
import com.fyt.car.StockKindArbiter
import com.fyt.car.StockRedraw
import com.fyt.car.StockSources
import com.fyt.car.StockTitles
import com.fyt.car.StockTrack
import com.syu.car.CarStates
import com.syu.remote.RemoteTools
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.lang.ref.WeakReference
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private const val ACTIVE_SESSION_POLL_MS = 250L

/** Panes are up ~1.5 s after the rebuild starts; the channel is taken right after that. */
private const val PANE_RESTART_GRACE_MS = 2500L
/** See isStockPlayerLeaving(): the channel goes within ~20 ms of the resume when it comes after it. */
private const val STOCK_LEAVE_WINDOW_MS = 500L

private const val MAX_CHANNEL_RESTORES = 6

/**
 * While the MCU completes a handover we asked for, it reports the stock channel once more.
 * Acting on that echo pauses the player that just started -- the "first click does nothing,
 * second one plays" bug.
 */
private const val HANDOVER_SETTLE_MS = 1500L

/** No two stock-channel sends closer than this, no matter which path asks. */
private const val STOCK_SEND_MIN_INTERVAL_MS = 400L

private const val RESUME_ONCE_DELAY_MS = 1200L

/** AudioPlaybackConfiguration.PLAYER_STATE_STARTED (hidden). */
private const val PLAYER_STATE_STARTED = 2

/**
 * Recovery for a channel steal.
 *
 * The restore itself is immediate -- the audible gap is our detection latency plus however long
 * the MCU takes to propagate the id back, roughly 150 ms in the captures, instead of the 1.1 s a
 * delayed restore produced (logcat 04:03:50.343 steal -> 51.100 restore -> 51.480 music back).
 *
 * What the original immediate version lacked was the cooldown below. It fired on EVERY stock -> 10
 * transition, including the one com.syu.ms sends in answer to our own restore, so the two of them
 * traded the channel three times in 200 ms. Treating anything inside the cooldown as our own echo
 * removes the ping-pong without slowing the first restore down.
 */
private const val IDLE_STEAL_COOLDOWN_MS = 1500L

/**
 * Why this cannot be zero.
 *
 * The channel change arrives BEFORE the playback signal that explains it: logcat 33.900
 * "MCU channel 8 -> 10" but 33.983 "Playback started by youtube" -- 83 ms later. Restoring
 * immediately therefore undoes a perfectly legitimate handover, com.syu.music comes back, and the
 * player that was just started has no channel, so it pauses. That is the "have to press play
 * several times" regression.
 *
 * 250 ms is the smallest delay that clears the observed lag with margin, and still puts the total
 * audible gap around 350 ms rather than the 1.1 s a 700 ms delay produced.
 */
private const val IDLE_STEAL_SETTLE_MS = 150L

/**
 * For this long after a pane rebuild finishes, a steal needs no settle delay at all.
 *
 * The settle exists only to tell a steal apart from the user pressing play -- the playback signal
 * arrives ~83 ms after the channel change, so acting sooner risks undoing a legitimate handover.
 * Right after a rebuild nobody is pressing anything. Keeping the delay there cost 241 ms of a
 * 919 ms silence (logcat 05:15:15.376 detection -> 15.617 send); the remaining 507 ms is
 * com.syu.music's own resume and 136 ms is how long the channel change takes to reach us.
 */
private const val POST_REBUILD_FAST_MS = 3000L

/**
 * A touch on the launcher or a pane this long before a channel change or a player starting makes
 * it the user's doing. com.syu.ms takes the channel alike when an app is tapped and when it comes
 * to the top by itself; only the touch tells the two apart. Generous on purpose: under load a
 * tapped Spotify started playing 3.2 s after the tap (capture 06-10 17:07:52), and a tap wrongly
 * taken for "by itself" pauses the user's player, which is worse than missing an auto-start.
 */
private const val USER_TOUCH_INTENT_MS = 6000L

/** After a tap, how long a steal waits for the tapped player to start before it is undone. */
private const val USER_PLAY_SETTLE_MS = 1500L

/**
 * After the panes are up, how long an app taking the channel or starting to play without a touch
 * is the pane coming up (Spotify resuming by itself), not a source switch.
 */
private const val AUTO_START_WINDOW_MS = 4000L

/** How recently the player must have started for the resume above to apply. */
private const val STOCK_TO_THIRD_PARTY_RESUME_WINDOW_MS = 4000L

/** The 250 ms session poll is far too slow to hide a channel steal. */
private const val PANE_WATCH_INTERVAL_MS = 40L

/**
 * How long an answer from getActiveSessions() is reused.
 *
 * That call is a binder round-trip into MediaSessionService, and a single steal asks for it from
 * isPaneChannelSteal(), scheduleIdleStealRecovery(), restoreStockChannel() and the verification
 * post in restoreChannelNow(). With the pane watchdog ticking every 40 ms that added up to dozens
 * of binder calls on the main thread inside the launch window. The cache is dropped explicitly
 * whenever a playback state actually changes, so the staleness never outlives a real transition.
 */
private const val EXTERNAL_PLAYING_TTL_MS = 120L

/** MCU audio channel identifiers - the same value space as
 * CarStates.mAppID, RemoteTools.getInt(0, 0, 0, x) and RemoteTools.sendInt(0, 0, x).
 * Read from the stock launcher code: switchSoundChannelThirdPlayer(),
 * mRadioPauseButton and refreshMain (mPageRadio / mPageBTAV / mPageMusic).
 */
private const val MCU_CH_ANDROID = 0
private const val MCU_CH_RADIO = 1
private const val MCU_CH_BTAV = 3
private const val MCU_CH_FYT_MUSIC = 8
private const val MCU_CH_THIRD_PARTY = 10
/** Internet radio of com.syu.media (7870); no other unit has this channel. */
private const val MCU_CH_ONLINE = 7

class NotificationListener : NotificationListenerService() {
    
    private lateinit var sessionListener: SessionListener
    private var contextRef = WeakReference<Context>(null)
    private var handler: Handler? = null
    private var handlerControllerTime: Handler? = null
    private var handlerFytTime: Handler? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    /** Last compressed album art, so the same bitmap is not re-encoded over and over. */
    private var lastArtBitmapRef: WeakReference<Bitmap>? = null
    private var lastArtBytes: ByteArray? = null
    private var mediaSessionManager: MediaSessionManager? = null
    private var settings: SharedPreferences? = null

    private var song: String? = ""
    private var songCur: String? = ""
    private var songFyt: String? = ""
    private var artist: String? = ""
    private var controllers: MutableList<MediaController>? = null
    private var mediaController: MediaController? = null
    private var meta: MediaMetadata? = null
    private var mState: Int? = 0
    private var count: Int = 0
    private var counter: Int = 0
    private var currentState: Int? = 0
    private var paused: Boolean = false
    private var componentName = ComponentName("com.android.launcher66", "com.android.launcher66.NotificationListener")
    private var helpers: Helpers = Helpers()

    private var fytState: Boolean = false
    private var fytSet: Boolean = false
    private var musicName: String? = ""
    private var authorName: String? = ""
    private var album: String? = ""
    private var fytData: Boolean = true
    private var isReceiverRegistered = false
    private var isSessionListenerRegistered = false
    private var isCleanedUp = false
    private var verifyIfLive = false
    private val destroyed = AtomicBoolean(false)

    // Sessions belonging to these packages are not third party players. com.syu.media (the 7870's
    // stock player) has a session for its media buttons only: its track comes through MusicService.
    private val ownSourcePackages = setOf("com.android.launcher66", "com.syu.radio", "com.syu.music",
            MusicService.MEDIA_PKG)

    // Edge detection so the arbitration runs once per transition into PLAYING,
    // not on every callback
    private val playingTokens = mutableSetOf<MediaSession.Token>()

    /** Package that legitimately owns the audio right now, MCU sources included. */
    @Volatile
    private var currentSourcePackage: String? = null

    /** Until when a session going PLAYING is a pane being restarted, not a user action. */
    @Volatile
    private var paneRestartUntil: Long = 0L

    /** Last MCU channel seen, so a change is acted on exactly once. */
    @Volatile
    private var lastMcuChannel: Int = -1

    /** MCU channel that has to survive the pane rebuild, MCU_CH_ANDROID when there is none. */
    @Volatile
    private var channelToRestore: Int = MCU_CH_ANDROID
    private var channelRestores: Int = 0
    private var pendingRestore: Runnable? = null
    private var paneWatchdog: Runnable? = null

    /** When the channel was last handed to a third party player on our own initiative. */
    @Volatile
    private var handoverAtMs: Long = 0L

    /**
     * Last external session seen going PLAYING, and when.
     *
     * onMcuChannelChanged() fires ~60 ms BEFORE pickController() catches up, so resolving the
     * player at transition time finds the stock session and gives up. The target is resolved at
     * check time instead, against this record.
     */
    /** Collapses a burst of channel steals into one recovery. */
    private var idleStealGeneration = 0
    private var lastIdleStealRestoreMs = 0L
    /** When the steal being recovered from was first seen, for the timing log below. */
    private var stealSeenAtMs = 0L
    /** Hard floor between two sends of a stock channel, whichever path asks for them. */
    private var lastStockSendMs = 0L
    /** When the last pane rebuild window closed; steals just after it are unambiguous. */
    private var paneRebuildEndedAtMs = 0L
    /** When the panes last came up with the launcher in front, 0 once it went to the background. */
    private var rebuildSettledAtMs = 0L
    /** When the current pane rebuild window was opened (the launcher back in front, mostly). */
    private var rebuildStartedAtMs = 0L
    /** The stock channel that was playing through that rebuild, MCU_CH_ANDROID for none. */
    private var rebuildStockChannel = MCU_CH_ANDROID

    @Volatile
    private var lastExternalPlayToken: MediaSession.Token? = null
    @Volatile
    private var lastExternalPlayAtMs: Long = 0L

    /** Cached answer of isAnyExternalSessionPlaying(); see EXTERNAL_PLAYING_TTL_MS. */
    @Volatile
    private var externalPlayingCachedAt: Long = 0L
    @Volatile
    private var externalPlayingCached: Boolean = false

    /**
     * Tag reading for the stock player.
     *
     * "titlesInternal" carries the playback position, so it arrives on every tick. The old code
     * ran File.exists() plus a full MediaMetadataRetriever pass on the main thread for each of
     * them -- 30-45 ms a time, landing in the middle of a pane rebuild. The file only changes when
     * the track does, so the result is cached and the read itself moved off the main thread.
     */
    @Volatile
    private var metaExec: ExecutorService? = null

    /** Recreated after a disconnect, since cleanupResources() shuts the old one down. */
    private fun metaExecutor(): ExecutorService {
        var e = metaExec
        if (e == null || e.isShutdown) {
            e = Executors.newSingleThreadExecutor { r ->
                Thread(r, "FytMetaReader").apply {
                    priority = Thread.MIN_PRIORITY
                    isDaemon = true
                }
            }
            metaExec = e
        }
        return e
    }

    private class FytMeta(
        val path: String,
        val title: String?,
        val artist: String?,
        val album: String,
        val duration: Long?,
        val pathName: String?
    )

    @Volatile
    private var lastFytMeta: FytMeta? = null
    @Volatile
    private var fytMetaInFlight: String? = null

    /**
     * The last track of a stock source other than com.syu.music (a com.syu.media player, the radio,
     * BT), as StockSources handed it over; main thread. It belongs to the published fields only
     * while its key is fytMusicPath, which com.syu.music's updates overwrite with a file path.
     */
    private var stockTrack: StockTrack? = null

    var musicState: String? = ""
    var musicNamePrev: String = ""
    var curMinutes: Long = 0
    var prevCurFyt: Long = 0
    var prevMinutes: Long = 0

    var totalMinutes: Long = 0
    var musicPath = ""
    var albumCover: ByteArray? = null
    var source = ""    

    var fytAlbum = ""
    var fytMusicPath = ""
    var pathName = ""
    var fytAlbumCover: ByteArray? = null
    var fytSource = ""
    var fytTotalMinutes: Long = 0
    var fytCurMinutes: Long = 0
    var activeControllerPackage = ""

    /**
     * Delayed work that backs out once the service has been cleaned up. Use this instead
     * of Handler(Looper.getMainLooper()).postDelayed, which outlives onDestroy().
     */
    private fun postDelayedIfAlive(delayMs: Long, block: () -> Unit) {
        if (destroyed.get() || isCleanedUp) return
        mainHandler.postDelayed({
            if (destroyed.get() || isCleanedUp) return@postDelayed
            block()
        }, delayMs)
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onListenerConnected() {    
        super.onListenerConnected() 
        // The numbers on the icons: all the notifications there are now (BadgeModel reads them on a thread of its own)
        BadgeModel.get().refresh(this)
        // Connected again without onListenerDisconnected() in between: start from a clean state,
        // otherwise the runTask / time loops of the first connection keep running next to the new
        // ones (each posts itself again), and the session poll runs twice as often.
        if (!isCleanedUp && handler != null) {
            cleanupResources()
        }
        isCleanedUp = false
        instance = this
        contextRef = WeakReference(this)
        paused = false

        settings = PreferenceManager.getDefaultSharedPreferences(applicationContext)

        handlerControllerTime = Handler(Looper.getMainLooper())
        handlerFytTime = Handler(Looper.getMainLooper())

        mediaSessionManager = getSystemService(MEDIA_SESSION_SERVICE) as? MediaSessionManager
        sessionListener = SessionListener(this)
        if (!destroyed.get() && !isSessionListenerRegistered) {
            try {
                mediaSessionManager?.addOnActiveSessionsChangedListener(sessionListener, componentName)
                isSessionListenerRegistered = true
            } catch (e: Exception) {
                Log.e("NotificationListener", "Error registering session listener: ${e.message}")
            }
        }
        controllers = try {
            mediaSessionManager?.getActiveSessions(componentName)
        } catch (e: SecurityException) {
            Log.w("NotificationListener", "getActiveSessions denied: ${e.message}")
            null
        }
        mediaController = pickController(controllers)
        mediaController?.let {
            it.registerCallback(callback)
            meta = it.metadata
            try {
                mState = it.playbackState?.state
            } catch (e: IllegalArgumentException) {
                e.printStackTrace()
            }
            // update widget if the music is already playing
            if (meta != null && mState == PlaybackState.STATE_PLAYING) {
                postDelayedIfAlive(2000) {
                    if (!helpers.returnControllerTimeBool()) {
                        helpers.updateControllerTimeBool(true)
                        handlerControllerTime?.post(updateControllerTime)
                    }
                    setStatus(2)
                }
            }
            if (MusicService.state && TitleTag.isValue(MusicService.music_name)) {
                postDelayedIfAlive(2000) {
                    startFytTimeLoop()
                    setStatus(1)
                }
            }
        }

        handler = Handler(Looper.getMainLooper())
        handler?.post(runTask)

        if (!isReceiverRegistered) {
            val intentFilter = IntentFilter().apply {
                addAction("dumpMediaDebug")
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    registerReceiver(mediaReceiver, intentFilter, RECEIVER_EXPORTED)
                } else {
                    registerReceiver(mediaReceiver, intentFilter)
                }
                isReceiverRegistered = true
            } catch (e: Exception) {
                Log.e("NotificationListener", "Error registering receiver: ${e.message}")
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        // The item menu and the notifications dialog drop what they show (the access taken away, the service stopped)
        BadgeModel.get().onListenerDisconnected()
        cleanupResources()
    }

    // The numbers on the icons (BadgeModel): any change of the notifications reads them again, off the main thread
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        BadgeModel.get().refresh(this)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        BadgeModel.get().refresh(this)
    }

    @CallSuper
    override fun onDestroy() {  
        destroyed.set(true)
        cleanupResources()  
        super.onDestroy()
    }

    private fun cleanupResources() { 
        if (isCleanedUp) return
        isCleanedUp = true

        if (instance === this) instance = null

        safeUnregisterReceiver()
        safeUnregisterSessionListener()

        mediaController?.unregisterCallback(callback)
        mediaController = null

        handler?.removeCallbacksAndMessages(null)
        handlerControllerTime?.removeCallbacksAndMessages(null)
        handlerFytTime?.removeCallbacksAndMessages(null)
        // Otherwise the one-shot 700 / 1800 / 2000 ms posts keep holding the service.
        mainHandler.removeCallbacksAndMessages(null)

        handler = null
        handlerControllerTime = null
        handlerFytTime = null

        controllers?.clear()
        controllers = null

        playingTokens.clear()
        currentSourcePackage = null
        paneRestartUntil = 0L
        lastMcuChannel = -1
        channelToRestore = MCU_CH_ANDROID
        channelRestores = 0
        pendingRestore?.let { handler?.removeCallbacks(it) }
        pendingRestore = null
        paneWatchdog?.let { handler?.removeCallbacks(it) }
        paneWatchdog = null

        helpers.updateControllerTimeBool(false)
        contextRef.clear()

        meta = null
        resetTrackState()
        albumCover = null
        fytAlbumCover = null
        lastArtBitmapRef?.clear()
        lastArtBitmapRef = null
        lastArtBytes = null
        MediaWidgetState.clearExternal()

        lastFytMeta = null
        fytMetaInFlight = null
        stockTrack = null
        externalPlayingCachedAt = 0L
        externalPlayingCached = false
        try { metaExec?.shutdownNow() } catch (e: Exception) { /* already down */ }
        metaExec = null

        mediaSessionManager = null
        settings = null
    }

    /**
     * The track and the playback state go back to the values they are declared with, the ones a new
     * instance starts from. The system can connect the same instance again after onListenerDisconnected()
     * (onListenerConnected() then starts from cleanupResources()); a cleanup that set the titles to null
     * left such a listener without any update, because setStatus() takes a source only while its title is
     * not null, and that title is set nowhere but behind that check.
     */
    private fun resetTrackState() {
        musicState = ""
        musicName = ""
        authorName = ""
        album = ""
        song = ""
        songCur = ""
        songFyt = ""
        artist = ""
        mState = 0
        currentState = 0
        fytState = false
        fytSet = false
        musicNamePrev = ""
        curMinutes = 0
        prevCurFyt = 0
        prevMinutes = 0
        totalMinutes = 0
        musicPath = ""
        source = ""
        fytAlbum = ""
        fytMusicPath = ""
        pathName = ""
        fytSource = ""
        fytTotalMinutes = 0
        fytCurMinutes = 0
        activeControllerPackage = ""
        verifyIfLive = false
    }

    private fun safeUnregisterReceiver() {
        if (isReceiverRegistered) {
            try {
                unregisterReceiver(mediaReceiver)
                isReceiverRegistered = false
            } catch (e: IllegalArgumentException) {
                Log.w("NotificationListener", "Receiver already unregistered: ${e.message}")
            }
        }
    } 

    private fun safeUnregisterSessionListener() {
        if (isSessionListenerRegistered) {
            try {
                mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionListener)
                isSessionListenerRegistered = false
            } catch (e: IllegalArgumentException) {
                Log.w("NotificationListener", "Session listener already removed or not registered: ${e.message}")
            } catch (e: Exception) {
                Log.e("NotificationListener", "Error removing session listener: ${e.message}")
            }
        }
    } 
   
    private val mediaReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            /** data from the stock music player (com.syu.music) handled by com.fyt.car.MusicService
            *   It is essential to use MediaMetadataRetriever because stock music player doesn't process
            *   characters specific to particular language (ö, ó, ü, ß, ñ etc) and sends chinese signs instead.
            */
            if (intent.action == "dumpMediaDebug") {
                MediaDebugDump.dumpAll()
                return
            }
        }
    }

    /** An update of the stock player, from MusicService (see onFytUpdate()). Main thread. */
    private fun handleFytUpdate(state: Boolean, path: String, source: String, curMinutes: Long) {
        if (destroyed.get() || isCleanedUp) return
        fytState = state
        fytMusicPath = path
        fytSource = source
        fytCurMinutes = curMinutes

        if (fytMusicPath.isEmpty()) return

        // Same track as last time: nothing to read, apply what we already have.
        val cached = lastFytMeta
        if (cached != null && cached.path == fytMusicPath) {
            applyFytMeta(cached)
            return
        }
        requestFytMeta(fytMusicPath)
    }

    /** Starts the stock player's position loop, replacing a running one instead of adding to it. */
    private fun startFytTimeLoop() {
        val h = handlerFytTime ?: return
        h.removeCallbacks(updateFytTime)
        h.post(updateFytTime)
    }

    /** Schedules one background tag read per distinct path. */
    private fun requestFytMeta(path: String) {
        if (destroyed.get() || isCleanedUp) return
        if (fytMetaInFlight == path) return
        fytMetaInFlight = path

        metaExecutor().execute {
            val meta = readFytMeta(path)
            mainHandler.post {
                if (fytMetaInFlight == path) fytMetaInFlight = null
                if (destroyed.get() || isCleanedUp) return@post
                if (meta == null) return@post
                lastFytMeta = meta
                // The player may have moved on while we were reading.
                if (fytMusicPath != path) return@post
                applyFytMeta(meta)
            }
        }
    }

    /**
     * Runs on metaExec. MediaMetadataRetriever is used rather than the bundle contents because the
     * stock player does not handle characters outside its own encoding (ö, ó, ü, ß, ñ) and sends
     * Chinese glyphs instead.
     */
    private fun readFytMeta(path: String): FytMeta? {
        val file = File(path)
        if (!file.exists()) return null

        val retriever = MediaMetadataRetriever()
        return try {
            try {
                FileInputStream(file).use { fis ->
                    retriever.setDataSource(fis.fd, 0, file.length())
                }
            } catch (e: IllegalArgumentException) {
                retriever.setDataSource(path)
            }

            val filename = file.name
            val base = if (filename.isNotEmpty() && filename.contains(".")) {
                filename.substring(0, filename.lastIndexOf("."))
            } else {
                null
            }

            FytMeta(
                path = path,
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: "",
                duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull(),
                pathName = base
            )
        } catch (e: Exception) {
            Log.w("NotificationListener", "Tag read failed for $path: ${e.message}")
            null
        } finally {
            try {
                retriever.release()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /** Main thread. Everything the old inline block did once the tags were available. */
    private fun applyFytMeta(m: FytMeta) {
        applyFytMeta(m, MusicService.MUSIC_PKG)
    }

    /**
     * A track of a stock source other than com.syu.music, with everything known about it (see
     * StockTrack): there is no file to read, so nothing is read. Main thread.
     *
     * The sound channel token is the one onMcuChannelChanged() uses for that source (radio:
     * "com.syu.radio", BT: "com.syu.bt", the com.syu.media players: MEDIA_PKG), or taking the
     * source for the MCU would alternate between two names on every update.
     */
    private fun handleStockSourceUpdate(t: StockTrack) {
        if (destroyed.get() || isCleanedUp) return
        val previous = stockTrack?.takeIf { it.key == fytMusicPath }
        stockTrack = t
        fytState = t.playing
        fytMusicPath = t.key
        fytSource = MusicService.SOURCE
        fytCurMinutes = t.positionMs
        val meta = FytMeta(
            path = t.key,
            title = t.title,
            artist = t.artist,
            album = t.album,
            duration = t.durationMs,
            pathName = if (t.localFile) StockTitles.fileBaseName(t.key) else null
        )
        applyFytMeta(meta, stockSourcePackage(t.kind))
        // The widget draws only when told to, and applyFytMeta() tells it once per title. The cover
        // of a BT song comes 1.5 to 6 s after the title, the play state at any time: each is drawn
        // when it arrives. The 500 ms loop only follows the position.
        if (StockSources.shownOverlay() == t.kind && StockRedraw.needsRedraw(previous, t)) {
            fytStatus()
        }
    }

    /**
     * The stock source stopped: the one publication that tells the widget so, since nothing is
     * published for a source that does not play (applyFytMeta()). Only while the widget shows a
     * stock source; a session's app that has it is not given a stock track.
     */
    private fun handleStockSourcePaused(t: StockTrack) {
        if (destroyed.get() || isCleanedUp) return
        // The radio and BT audio own the sound channel: a session's app or the 1.8 s after one of
        // its tracks is no reason to keep a pause away from the widget. The other stock sources
        // (com.syu.music, the com.syu.media players) still give way to a session.
        val overlay = StockSources.shownOverlay() == t.kind
        if (!overlay) {
            if (source != MusicService.SOURCE) return
            if (!helpers.isFytMusicAllowed()) return
        }
        val previous = stockTrack?.takeIf { it.key == fytMusicPath }
        if (overlay && !StockRedraw.needsRedraw(previous, t)) {
            stockTrack = t
            return
        }
        stockTrack = t
        fytState = false
        fytMusicPath = t.key
        fytSource = MusicService.SOURCE
        fytCurMinutes = t.positionMs
        musicName = t.title
        authorName = t.artist
        fytAlbum = t.album
        fytTotalMinutes = t.durationMs
        fytStatus()
    }

    /**
     * The radio gave the widget back to com.syu.music (7862). Its own update arrives by itself,
     * but only while it plays; paused, nothing would take the station off the widget.
     */
    private fun handleStockOverlayHidden() {
        if (destroyed.get() || isCleanedUp) return
        stockTrack = null
        if (MusicService.music_path.isEmpty()) return
        handleFytUpdate(MusicService.state, MusicService.music_path, MusicService.SOURCE, MusicService.CURMINUTES)
        val cached = lastFytMeta
        if (!fytState && source == MusicService.SOURCE && cached != null && cached.path == fytMusicPath) {
            fytStatus()
        }
    }

    /**
     * Whether the 500 ms loop has a position to draw: the state of the overlay the widget shows
     * (the radio, BT), else com.syu.music's or the com.syu.media player's, which is what
     * MusicService.state holds. BT audio plays while that player stands still.
     */
    private fun fytLoopPlaying(): Boolean {
        val stock = stockTrack
        if (stock != null && stock.key == fytMusicPath && StockSources.shownOverlay() == stock.kind) {
            return fytState
        }
        return MusicService.state
    }

    private fun stockSourcePackage(kind: StockKindArbiter.Kind): String = when (kind) {
        StockKindArbiter.Kind.RADIO -> "com.syu.radio"
        StockKindArbiter.Kind.MEDIA_BT -> "com.syu.bt"
        StockKindArbiter.Kind.SYU_MUSIC -> MusicService.MUSIC_PKG
        else -> MusicService.MEDIA_PKG
    }

    /** Main thread. Everything the old inline block did once the tags were available. */
    private fun applyFytMeta(m: FytMeta, sourcePackage: String) {
        musicName = m.title
        authorName = m.artist
        fytAlbum = m.album
        m.duration?.let { fytTotalMinutes = it }
        m.pathName?.let { pathName = it }

        val currentMusicName = musicName ?: ""
        if (musicNamePrev != currentMusicName) {
            musicNamePrev = currentMusicName
            prevCurFyt = 0
        }

        // The stock player has an audio channel, so MediaSession gives way -
        // once, rather than on every playback position tick.
        if (fytState) {
            takeSourceForMcu(sourcePackage)
        }

        // The whole title is compared: "Unknown Pleasures" is a title (TitleTag)
        val isValidMusicName = TitleTag.isValue(currentMusicName)

        if (isValidMusicName) {
            fytSet = false
        }

        if (fytState && !fytSet && helpers.isFytMusicAllowed() && isValidMusicName) {
            handlerControllerTime?.removeCallbacks(updateControllerTime)
            helpers.updateControllerTimeBool(false)
            fytSet = true
            setStatus(1)
            // Was a plain post(): every new track of the stock player started one more 500 ms
            // loop next to the ones already running, and only a MediaSession player stopped them.
            startFytTimeLoop()
        }
    }

    // ---------------------------------------------------------------------
    //  MCU audio channel
    //
    //  Apps in com.syu.* do not use MediaSession - they communicate with the MCU through
    //  com.syu.ms. This is why switching music <-> radio works correctly, while
    //  music/radio <-> a MediaSession player does not: these are two independent
    //  arbitration mechanisms that are unaware of each other.
    //
    //  The launcher can nevertheless participate in MCU arbitration - the stock code does this
    //  in switchSoundChannelThirdPlayer() before starting Kuwo. Setting the channel
    //  to MCU_CH_THIRD_PARTY is a "the Android application is taking over the audio"
    //  message; the MCU then stops the radio, stock player and BT audio
    //  exactly as when switching between them. Nothing is killed,
    //  so each of these sources can be resumed later.
    // ---------------------------------------------------------------------

    private fun mcuTools(): RemoteTools? {
        // The MCU and com.syu.ms: an FYT unit's only
        if (!LauncherApplication.isFytDevice()) return null
        val context = contextRef.get() ?: return null
        return try {
            CarStates.getCar(context)?.tools
        } catch (t: Throwable) {
            Log.w("NotificationListener", "RemoteTools unavailable: ${t.message}")
            null
        }
    }

    /** Maintained in the process by the syu library, so reading it costs nothing. */
    private fun mcuChannel(): Int = CarStates.mAppID

    private fun isMcuChannelPlaying(): Boolean {
        val channel = mcuChannel()
        return channel == MCU_CH_RADIO || channel == MCU_CH_BTAV || channel == MCU_CH_FYT_MUSIC
                || isOnlineChannel(channel)
    }

    /**
     * The 7870's internet radio (com.syu.media) is a stock source like the others: its channel has
     * to survive a pane rebuild, be taken back after a steal, and tell a player that left by
     * itself from one that was robbed. No other unit has this channel.
     */
    private fun isOnlineChannel(channel: Int): Boolean =
        channel == MCU_CH_ONLINE && StockSources.isSyuMediaUnit()

    private fun handOverToThirdPartyPlayer() {
        if (!LauncherApplication.isFytDevice()) return
        // com.syu.ms hands the channel over by itself as soon as it sees a third party player
        // start, so by the time we get here the MCU is normally already on 10. Sending it again
        // makes com.syu.ms re-run the whole source switch, and that second switch is what pauses
        // the player that just started. CarStates.mAppID is the value our own channel logging
        // uses, so it is the one to trust -- tools.getInt() did not report 10 even when it was.
        if (mcuChannel() == MCU_CH_THIRD_PARTY) {
            Log.d("NotificationListener", "MCU already on channel $MCU_CH_THIRD_PARTY - not switching again")
            return
        }

        val tools = mcuTools() ?: return
        try {
            tools.sendInt(0, 0, MCU_CH_THIRD_PARTY)
        } catch (t: Throwable) {
            Log.w("NotificationListener", "MCU handover failed: ${t.message}")
            return
        }
        // Not every MCU firmware reacts to channel 10. Channel 0 sends the stock radio
        // widget pause button, so it is a safe fallback.
        postDelayedIfAlive(900) {
            if (isMcuChannelPlaying()) {
                Log.d("NotificationListener", "MCU still on channel ${mcuChannel()} - releasing it")
                try {
                    mcuTools()?.sendInt(0, 0, MCU_CH_ANDROID)
                } catch (t: Throwable) {
                    Log.w("NotificationListener", "MCU release failed: ${t.message}")
                }
            }
        }
    }

    private fun pauseCurrentController(reason: String) {
        val controller = mediaController ?: return
        if (controller.playbackState?.state != PlaybackState.STATE_PLAYING) return
        Log.d("NotificationListener", "Pausing ${controller.packageName} - $reason")
        try {
            controller.transportControls.pause()
        } catch (e: Exception) {
            Log.w("NotificationListener", "Failed to pause ${controller.packageName}: ${e.message}")
        }
    }

    /** An MCU source took the sound channel, so whatever runs on a MediaSession gives way. */
    private fun takeSourceForMcu(packageName: String) {
        if (currentSourcePackage == packageName) return

        // The handover was our own decision; the stock channel showing up again right after it is
        // the MCU finishing that switch, not the user choosing the stock player. Pausing here is
        // what killed the first play.
        if (SystemClock.elapsedRealtime() - handoverAtMs < HANDOVER_SETTLE_MS) {
            Log.d("NotificationListener", "Ignoring $packageName - handover still settling")
            return
        }

        currentSourcePackage = packageName
        // Players hosted in the panes are never touched while the panes are being rebuilt.
        if (SystemClock.elapsedRealtime() < paneRestartUntil) return
        pauseCurrentController("$packageName took the sound channel")
    }

    /**
     * Mirror image of maybeStopOtherSources(). Called from the runTask loop every
     * ACTIVE_SESSION_POLL_MS; can also be called from Launcher.refreshMain (updateCode == 0).
     */
    fun onMcuChannelChanged(channel: Int) {
        if (destroyed.get() || isCleanedUp) return
        val previous = lastMcuChannel
        if (channel == previous) return
        lastMcuChannel = channel
        if (previous == -1) return
        Log.d("NotificationListener", "MCU channel $previous -> $channel")

        if (isStockPlayerLeaving(previous, channel)) {
            // Back in com.syu.music pauses it and gives its channel up, as the launcher comes
            // back to the front: the user's own stop. Restored at "Panes settled", it played
            // again 3 s later, but only when the channel went after the launcher's resume (on
            // the 7862, 18 ms after it once, 40-54 ms before it four times: capture 18-10-2026
            // 23:18:46, 23:29:09); the widget, buttons included, then followed whichever it was.
            Log.d("NotificationListener", "Stock channel $previous given up by its player - not restored")
            channelToRestore = MCU_CH_ANDROID
            pendingRestore?.let { handler?.removeCallbacks(it) }
            pendingRestore = null
            return
        }

        if (isPaneChannelSteal(channel)) {
            if (stealSeenAtMs == 0L) stealSeenAtMs = SystemClock.elapsedRealtime()
            scheduleChannelRestore()
            return
        }

        // Switching from a stock source to the third party channel silently pauses the player
        // that caused the switch. Reproduced in every capture: "youtube status: 1" -> "MCU
        // channel 8 -> 10" -> "youtube status: 0" ~80 ms later, while a second press with the
        // channel already on 10 plays normally.
        // Only one thing happens on a stock -> third party switch: the player that caused it gets
        // put back up once, because com.syu.ms pauses it while completing the switch.
        //
        // restoreIdleSteal() used to sit here too, sending the stock channel back whenever nothing
        // appeared to be playing. It raced with com.syu.ms sending 10 again, and that ping-pong is
        // what made com.syu.music grab playback back at random.
        if (channel == MCU_CH_THIRD_PARTY && isStockChannel(previous)) {
            if (isAnyExternalSessionPlaying()) {
                // A real handover: undo only the pause com.syu.ms performs while switching.
                scheduleResumeAfterSourceSwitch()
            } else {
                // Nothing is playing, so the channel was taken just because an app reached the
                // top, which is com.syu.ms reacting to a pane activity resuming.
                scheduleIdleStealRecovery(previous)
            }
        }

        when (channel) {
            MCU_CH_RADIO -> { stealSeenAtMs = 0L; takeSourceForMcu("com.syu.radio") }
            // The 7870 has com.syu.media here, with its own token (see handleStockSourceUpdate())
            MCU_CH_FYT_MUSIC -> {
                stealSeenAtMs = 0L
                takeSourceForMcu(if (StockSources.isSyuMediaUnit()) MusicService.MEDIA_PKG else MusicService.MUSIC_PKG)
            }
            MCU_CH_BTAV -> { stealSeenAtMs = 0L; takeSourceForMcu("com.syu.bt") }
            MCU_CH_ONLINE -> if (isOnlineChannel(channel)) { stealSeenAtMs = 0L; takeSourceForMcu(MusicService.MEDIA_PKG) }
        }
    }

    /**
     * The ROM switches the source when a recognised media app is LAUNCHED, not when it plays,
     * so a pane rebuild produces a burst of switches that ends only once the last app has
     * started. Answering each one loses the race and burns MAX_CHANNEL_RESTORES; one restore
     * after the burst goes quiet sticks.
     */
    private fun scheduleChannelRestore() {
        val h = handler ?: return

        // Already on its way -- do not push it further out. Restarting the timer on every flip is
        // what made a burst take a second instead of a quarter of one.
        if (pendingRestore != null) return

        // Anything arriving right after our own restore is com.syu.ms answering it, not a new
        // steal; the same rule the idle-steal path uses.
        if (SystemClock.elapsedRealtime() - lastIdleStealRestoreMs < IDLE_STEAL_COOLDOWN_MS) {
            Log.d("NotificationListener", "Pane steal within cooldown - leaving it alone")
            return
        }

        // No settle delay on this path. The settle exists only to tell a steal apart from the
        // user pressing play, and during a pane rebuild nobody is pressing anything -- the whole
        // branch is gated on isPaneChannelSteal(), which already requires the rebuild window and
        // no external session playing.
        val r = Runnable {
            pendingRestore = null
            lastIdleStealRestoreMs = SystemClock.elapsedRealtime()
            restoreChannelNow("Pane rebuild steal")
        }
        pendingRestore = r
        h.post(r)
    }

    private fun isStockChannel(channel: Int): Boolean =
        channel == MCU_CH_RADIO || channel == MCU_CH_BTAV || channel == MCU_CH_FYT_MUSIC
                || isOnlineChannel(channel)


    /**
     * Undoes the pause com.syu.ms performs while switching from a stock source to channel 10.
     *
     * Only the session that was playing at the moment of the switch is considered, only while the
     * channel is still on 10, and only once per transition -- so a deliberate pause a second later
     * is never overridden.
     */
    /**
     * Puts a stock channel back the moment it is taken with nothing playing.
     *
     * Anything arriving inside IDLE_STEAL_COOLDOWN_MS of our own restore is com.syu.ms answering
     * it, not a fresh steal; fighting that is what produced the audible ping-pong. At most two
     * sends leave this method per steal: one now, one verification.
     */
    private fun scheduleIdleStealRecovery(stockChannel: Int) {
        val now = SystemClock.elapsedRealtime()
        if (stealSeenAtMs == 0L) stealSeenAtMs = now

        // An echo of our own restore carries no sound. A player that has started is a new steal:
        // Spotify resuming by itself 1 s after the restore was left alone here, and the radio
        // never came back.
        if (now - lastIdleStealRestoreMs < IDLE_STEAL_COOLDOWN_MS && !isThirdPartyAudioStarted()) {
            Log.d("NotificationListener", "Channel taken again within cooldown - leaving it alone")
            return
        }

        idleStealGeneration++
        val gen = idleStealGeneration

        val userTouched = userActedRecently()
        // "No touch" proves nothing unless every touch is seen; see UserTouches.
        val autoStart = !userTouched && com.syu.util.UserTouches.isMonitoring() && isInAutoStartWindow()
        // A tap: give the tapped player time to start. An app that came up by itself right after
        // the panes: no ambiguity, so no settle, which would only be added silence.
        val settle = when {
            userTouched -> USER_PLAY_SETTLE_MS
            autoStart -> 0L
            else -> IDLE_STEAL_SETTLE_MS
        }

        postDelayedIfAlive(settle) {
            if (gen != idleStealGeneration) return@postDelayedIfAlive
            if (mcuChannel() != MCU_CH_THIRD_PARTY) return@postDelayedIfAlive

            if (autoStart) {
                // Not the user: whatever this app plays, the stock source keeps the channel.
                lastIdleStealRestoreMs = SystemClock.elapsedRealtime()
                sendStockChannel(stockChannel, "app came up by itself, restoring")
                pauseSoundingExternalPlayers("came up by itself after the panes")
                return@postDelayedIfAlive
            }

            // By now the playback signal has caught up with the channel change. Any of these means
            // the switch was legitimate and the channel belongs where it is.
            if (isAnyExternalSessionPlaying()) return@postDelayedIfAlive
            // The session catches up later than the sound itself: YouTube's AudioTrack started
            // (and com.syu.ms switched to 10 for it) 290 ms before its session said PLAYING, so
            // the restore came first and com.syu.music took the sound back from it.
            if (isThirdPartyAudioStarted()) {
                Log.d("NotificationListener", "Channel 10 taken by a player that is already sounding - leaving it")
                return@postDelayedIfAlive
            }
            if (SystemClock.elapsedRealtime() - lastExternalPlayAtMs < 1000L) return@postDelayedIfAlive
            if (SystemClock.elapsedRealtime() - handoverAtMs < 1000L) return@postDelayedIfAlive

            lastIdleStealRestoreMs = SystemClock.elapsedRealtime()
            restoreStockChannel(stockChannel, if (userTouched) "tapped app did not play, restoring" else "restoring")
        }
    }

    /**
     * The user touched the screen just now; see UserTouches. Not a touch from before the current
     * pane rebuild: pressing home on the screen is what starts the rebuild, and the panes' apps
     * then come up by themselves within the same few seconds.
     */
    private fun userActedRecently(): Boolean {
        val since = com.syu.util.UserTouches.sinceLastTouchMs()
        if (since >= USER_TOUCH_INTENT_MS) return false
        val touchAt = SystemClock.elapsedRealtime() - since
        return touchAt > com.syu.util.WindowUtil.lastPaneLaunchSetAtMs() + 200L
    }

    /** The panes have just come up, the launcher still in front, with a stock source playing. */
    private fun isInAutoStartWindow(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now < paneRestartUntil && channelToRestore != MCU_CH_ANDROID) return true
        return rebuildSettledAtMs > 0L && rebuildStockChannel != MCU_CH_ANDROID
                && now - rebuildSettledAtMs < AUTO_START_WINDOW_MS
    }

    /** The stock channel to keep through an auto-start, MCU_CH_ANDROID for none. */
    private fun autoStartStockChannel(): Int =
        if (channelToRestore != MCU_CH_ANDROID) channelToRestore else rebuildStockChannel

    /** Pauses every app player that plays or is about to; the stock sources are left alone. */
    private fun pauseSoundingExternalPlayers(reason: String) {
        val sessions = try {
            mediaSessionManager?.getActiveSessions(componentName)
        } catch (e: SecurityException) {
            null
        } ?: return
        for (c in sessions) {
            val pkg = c.packageName ?: continue
            if (pkg in ownSourcePackages) continue
            val state = c.playbackState?.state ?: continue
            if (state != PlaybackState.STATE_PLAYING && state != PlaybackState.STATE_BUFFERING
                    && state != PlaybackState.STATE_CONNECTING) continue
            Log.d("NotificationListener", "Pausing $pkg - $reason")
            try {
                c.transportControls.pause()
            } catch (e: Exception) {
                Log.w("NotificationListener", "Failed to pause $pkg: ${e.message}")
            }
        }
        invalidateExternalPlayingCache()
    }

    private fun restoreStockChannel(stockChannel: Int, reason: String) {
        if (isAnyExternalSessionPlaying()) return
        if (mcuChannel() == stockChannel) return
        sendStockChannel(stockChannel, reason)
    }

    private fun sendStockChannel(stockChannel: Int, reason: String) {
        // Every path that wants the stock channel back funnels through here, so this is the one
        // place a rate limit actually holds: scheduleIdleStealRecovery, scheduleChannelRestore and
        // paneRebuildSettled each have their own guard, and none of them sees the others.
        val now = SystemClock.elapsedRealtime()
        if (now - lastStockSendMs < STOCK_SEND_MIN_INTERVAL_MS) return
        lastStockSendMs = now

        val ourDelay = if (stealSeenAtMs > 0L) now - stealSeenAtMs else -1L
        Log.d("NotificationListener", "Channel taken with nothing playing - $reason $stockChannel"
                + " (our delay ${ourDelay}ms; com.syu.music then needs ~370ms of its own)")

        // Cleared here rather than in the when(channel) branches: with the channel flapping those
        // branches are never reached, and "our delay" grew to 33 seconds of nonsense.
        stealSeenAtMs = 0L

        try {
            mcuTools()?.sendInt(0, 0, stockChannel)
            lastMcuChannel = stockChannel
            // com.syu.media pauses for every focus the panes' apps took, and the channel alone
            // does not start it again (7870 only; com.syu.music needs nothing more)
            StockSources.onStockChannelRestored(stockChannel)
        } catch (t: Throwable) {
            Log.w("NotificationListener", "Idle steal recovery failed: ${t.message}")
        }
    }

    private fun scheduleResumeAfterSourceSwitch() {
        // The player that caused this switch, fixed now. Resolved at check time instead, it was
        // whichever player announced itself last: Spotify, woken for a moment by the focus the
        // radio gave back, was "resumed" over the YouTube the user had just started.
        val token = lastExternalPlayToken ?: return
        val playAt = lastExternalPlayAtMs
        postDelayedIfAlive(RESUME_ONCE_DELAY_MS) {
            if (mcuChannel() != MCU_CH_THIRD_PARTY) return@postDelayedIfAlive
            if (lastExternalPlayToken != token) return@postDelayedIfAlive
            if (SystemClock.elapsedRealtime() - playAt > STOCK_TO_THIRD_PARTY_RESUME_WINDOW_MS) {
                return@postDelayedIfAlive
            }
            // Something is playing on 10 already, so nothing was left paused by the switch.
            invalidateExternalPlayingCache()
            if (isAnyExternalSessionPlaying()) return@postDelayedIfAlive

            val c = controllerFor(token) ?: return@postDelayedIfAlive
            if (c.packageName in ownSourcePackages) return@postDelayedIfAlive
            if (c.playbackState?.state == PlaybackState.STATE_PLAYING) return@postDelayedIfAlive

            Log.d("NotificationListener", "Resuming ${c.packageName} - paused by the switch to channel $MCU_CH_THIRD_PARTY")
            try {
                c.transportControls.play()
            } catch (e: Exception) {
                Log.w("NotificationListener", "Failed to resume ${c.packageName}: ${e.message}")
            }
        }
    }

    private fun controllerFor(token: MediaSession.Token): MediaController? {
        mediaController?.let { if (it.sessionToken == token) return it }
        return try {
            mediaSessionManager?.getActiveSessions(componentName)?.firstOrNull { it.sessionToken == token }
        } catch (e: SecurityException) {
            null
        }
    }

    /**
     * Whether an app (not a system one: com.syu.music runs as uid 1000) has a media player
     * actually started -- what com.syu.ms itself reacts to ("audio status pkg: ..., status: 1"),
     * and some 250 ms before the app's session reports PLAYING. The player state and uid are
     * hidden getters; without them (no system privileges) this answers false and only the
     * sessions count, as before.
     */
    private fun isThirdPartyAudioStarted(): Boolean {
        val context = contextRef.get() ?: return false
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
            val configs = am.activePlaybackConfigurations
            if (configs.isEmpty()) return false
            val stateGetter = AudioPlaybackConfiguration::class.java.getMethod("getPlayerState")
            val uidGetter = AudioPlaybackConfiguration::class.java.getMethod("getClientUid")
            // com.syu.media (7870) is a stock player with an ordinary uid, not a third party
            val mediaUid = StockSources.syuMediaUid()
            configs.any { config ->
                val state = stateGetter.invoke(config) as Int
                val uid = uidGetter.invoke(config) as Int
                val usage = config.audioAttributes.usage
                state == PLAYER_STATE_STARTED
                        && uid >= Process.FIRST_APPLICATION_UID
                        && uid != mediaUid
                        && (usage == AudioAttributes.USAGE_MEDIA
                            || usage == AudioAttributes.USAGE_GAME
                            || usage == AudioAttributes.USAGE_UNKNOWN)
            }
        } catch (t: Throwable) {
            false
        }
    }

    /**
     * Puts the channel the panes stole back, then stops whatever started playing meanwhile.
     */
    private fun restoreChannelNow(reason: String) {
        val target = channelToRestore
        if (target == MCU_CH_ANDROID) return
        if (mcuChannel() == target) return
        // The user tapped a player while the panes were still coming up: the channel is theirs.
        // Without this the end of the rebuild took it back from a Spotify tapped 1 s earlier
        // (capture 06-10 17:07:49).
        if (userActedRecently()) {
            Log.d("NotificationListener", "Not restoring $target ($reason) - the user just tapped something")
            return
        }

        channelRestores++
        restoreStockChannel(target, reason)

        postDelayedIfAlive(250L) {
            if (mcuChannel() == target && isAnyExternalSessionPlaying()) {
                pauseCurrentController("channel restored to $target after pane rebuild")
            }
        }
    }

    /**
     * The stock channel went to none right as the panes' rebuild began, i.e. as the launcher came
     * back to the front: the stock player leaving with its own screen. A pane's app takes the
     * channel only once it has been launched, later than this.
     */
    private fun isStockPlayerLeaving(previous: Int, channel: Int): Boolean =
        channel == MCU_CH_ANDROID && isStockChannel(previous) && previous == channelToRestore
                && SystemClock.elapsedRealtime() - rebuildStartedAtMs < STOCK_LEAVE_WINDOW_MS

    /**
     * Relaunching a media app into a pane makes the framework hand the sound channel to
     * the third party player within a few hundred ms, with nothing playing there. All
     * three conditions have to hold, and a real source switch fails at least one of them:
     * switching to radio or the stock player lands on channel 1 / 8, and switching to a
     * MediaSession player leaves that player PLAYING.
     */
    private fun isPaneChannelSteal(channel: Int): Boolean {
        if (channelToRestore == MCU_CH_ANDROID) return false
        // A tap on a pane while it comes up is the user choosing it.
        if (userActedRecently()) return false
        if (channel != MCU_CH_THIRD_PARTY && channel != MCU_CH_ANDROID) return false
        if (SystemClock.elapsedRealtime() >= paneRestartUntil) return false
        if (channelRestores >= MAX_CHANNEL_RESTORES) return false
        return !isAnyExternalSessionPlaying()
    }


    private fun isAnyExternalSessionPlaying(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - externalPlayingCachedAt < EXTERNAL_PLAYING_TTL_MS) return externalPlayingCached

        val sessions = try {
            mediaSessionManager?.getActiveSessions(componentName)
        } catch (e: SecurityException) {
            null
        }
        val playing = sessions?.any { isRealExternalPlayback(it) } ?: false
        externalPlayingCached = playing
        externalPlayingCachedAt = now
        return playing
    }

    /** Forces the next isAnyExternalSessionPlaying() to ask MediaSessionService again. */
    private fun invalidateExternalPlayingCache() {
        externalPlayingCachedAt = 0L
    }

    private fun isRealExternalPlayback(controller: MediaController?): Boolean {
        val c = controller ?: return false
        val pkg = c.packageName ?: return false
        if (pkg in ownSourcePackages) return false
        val st = c.playbackState ?: return false
        if (st.state != PlaybackState.STATE_PLAYING) return false
        // a session reporting PLAYING with speed 0 is not producing audio
        if (st.playbackSpeed == 0f) return false
        return true
    }

    /** Called by the launcher right before it rebuilds the PIP panes. */
    fun suppressAutoSourceSwitch() {
        val now = SystemClock.elapsedRealtime()
        val rearming = now >= paneRestartUntil
        paneRestartUntil = now + PANE_RESTART_GRACE_MS
        if (rearming) {
            channelRestores = 0
            rebuildStartedAtMs = now
        }
        if (!isMcuChannelPlaying()) return
        channelToRestore = mcuChannel()
        if (rearming) {
            Log.d("NotificationListener", "Pane rebuild starting - channel $channelToRestore")
            startPaneWatchdog()
        }
    }

    /**
     * Launching an app into a pane makes it ask for audio focus, and the MCU answers by
     * handing the sound channel to the third party player 50-300 ms later. Watching the
     * channel at the normal 250 ms cadence would leave an audible hole, so for the length
     * of the rebuild it is checked every PANE_WATCH_INTERVAL_MS. Reading CarStates.mAppID
     * is an in process field read, so the tick costs nothing.
     */
    private fun startPaneWatchdog() {
        val h = handler ?: return
        paneWatchdog?.let { h.removeCallbacks(it) }
        val watchdog = object : Runnable {
            override fun run() {
                if (destroyed.get() || isCleanedUp) return
                if (SystemClock.elapsedRealtime() >= paneRestartUntil) return
                val channel = mcuChannel()
                if (channel != lastMcuChannel) onMcuChannelChanged(channel)
                handler?.postDelayed(this, PANE_WATCH_INTERVAL_MS)
            }
        }
        paneWatchdog = watchdog
        h.post(watchdog)
    }

    /**
     * The launcher going to the background ends the rebuild. Anything the MCU does from
     * here on is the user opening a source app, and must not be second guessed.
     */
    fun endPaneRestart() {
        // The launcher left the screen: from here on an app taking the channel is the user's.
        rebuildSettledAtMs = 0L
        rebuildStockChannel = MCU_CH_ANDROID
        finishPaneRestart()
    }

    private fun finishPaneRestart() {
        paneRebuildEndedAtMs = SystemClock.elapsedRealtime()
        paneRestartUntil = 0L
        channelToRestore = MCU_CH_ANDROID
        pendingRestore?.let { handler?.removeCallbacks(it) }
        pendingRestore = null
        paneWatchdog?.let { handler?.removeCallbacks(it) }
        paneWatchdog = null
    }

    /** Runs once per transition into PLAYING, not on every repeat of the same state. */
    private fun maybeStopOtherSources() {
        val controller = mediaController ?: return
        if (!isRealExternalPlayback(controller)) return

        // Recorded before the edge filter below, so it is set even on the paths that return early.
        lastExternalPlayToken = controller.sessionToken
        lastExternalPlayAtMs = SystemClock.elapsedRealtime()

        val pkg = controller.packageName ?: return
        if (!playingTokens.add(controller.sessionToken)) return
        if (pkg == currentSourcePackage) return

        // A player announcing playback right after the launcher rebuilt its panes is the
        // launcher restarting it, not the user picking a new source. Its playback is left
        // running; onMcuChannelChanged() puts the sound channel back.
        val userTouched = userActedRecently()
        if (!userTouched && SystemClock.elapsedRealtime() < paneRestartUntil && channelToRestore != MCU_CH_ANDROID) {
            Log.d("NotificationListener", "Ignoring $pkg - pane rebuild, not a source switch")
            return
        }

        // Started by itself right after the panes came up (Spotify resuming once it is on the
        // screen again), with no touch: the stock source keeps the channel and the app is paused.
        if (!userTouched && com.syu.util.UserTouches.isMonitoring() && isInAutoStartWindow()) {
            val stock = autoStartStockChannel()
            Log.d("NotificationListener", "Ignoring $pkg - started by itself after the panes, keeping channel $stock")
            pauseSoundingExternalPlayers("started by itself after the panes")
            if (mcuChannel() != stock) {
                lastIdleStealRestoreMs = SystemClock.elapsedRealtime()
                sendStockChannel(stock, "app started by itself, restoring")
            }
            return
        }

        Log.d("NotificationListener", "Playback started by $pkg - handing the sound channel over")
        currentSourcePackage = pkg
        channelToRestore = MCU_CH_ANDROID
        handoverAtMs = SystemClock.elapsedRealtime()
        handOverToThirdPartyPlayer()
    }

    private fun markNotPlaying(controller: MediaController?) {
        val token = controller?.sessionToken ?: return
        playingTokens.remove(token)
    }

    private val runTask = RunTaskRunnable(this)
    private val updateControllerTime = UpdateControllerTimeRunnable(this)
    private val updateFytTime = UpdateFytTimeRunnable(this)

    private class RunTaskRunnable(service: NotificationListener) : Runnable {
        private val serviceRef = WeakReference(service)
        override fun run() {
            val service = serviceRef.get() ?: return
            if (service.destroyed.get()) return
            // CarStates.mAppID is maintained in the process, so reading it costs nothing. The MCU's
            // channel: an FYT unit's only.
            if (LauncherApplication.isFytDevice()) {
                service.onMcuChannelChanged(CarStates.mAppID)
            }
            val context = service.contextRef.get() ?: return
            // Not AudioManager.isMusicActive(): that waits for the audioserver, which hangs at boot
            // on this ROM, and from here it froze the whole launcher for ~10 s. AudioStateCache
            // answers with the probe started on the previous tick, so at most one poll late.
            if (AudioStateCache.isMusicActive(context)) {
                service.checkActiveSessions()
            }
            service.handler?.postDelayed(this, ACTIVE_SESSION_POLL_MS)
        }
    }

    private class UpdateControllerTimeRunnable(service: NotificationListener) : Runnable {
        private val serviceRef = WeakReference(service)
        override fun run() {
            val service = serviceRef.get() ?: return
            if (service.destroyed.get()) return
            val context = service.contextRef.get() ?: return
            // Same as in RunTaskRunnable: never wait for the audioserver on the main thread.
            if (AudioStateCache.isMusicActive(context) && service.musicState == "true") {
                if (service.curMinutes != service.prevMinutes) {
                    service.prevMinutes = service.curMinutes
                    service.setStatus(2)
                }
            }
            service.handlerControllerTime?.postDelayed(this, 1000)
        }
    }

    private class UpdateFytTimeRunnable(service: NotificationListener) : Runnable {
        private val serviceRef = WeakReference(service)
        override fun run() {
            val service = serviceRef.get() ?: return
            if (service.destroyed.get()) return
            if (service.fytLoopPlaying()) {
                if (service.fytCurMinutes != service.prevCurFyt) {
                    service.prevCurFyt = service.fytCurMinutes
                    service.setStatus(1)
                }
            }
            service.handlerFytTime?.postDelayed(this, 500)
        }
    }

    class StaticMediaControllerCallback(listenerRef: WeakReference<NotificationListener>) : MediaController.Callback() {
        private val serviceRef = listenerRef
        
        override fun onSessionDestroyed() {
            super.onSessionDestroyed()
            val service = serviceRef.get() ?: return
            service.markNotPlaying(service.mediaController)
            // Gone while playing, it left the widget's button on pause for good.
            service.updateExternalMediaWidgetState(false)
            service.sendBroadcastAsync(Intent("pause.button"))
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            val service = serviceRef.get() ?: return
            if (service.destroyed.get()) return
            super.onMetadataChanged(metadata)
            service.prevMinutes = 0
            service.helpers.setCounter(0)
            service.meta = metadata
            set()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            val service = serviceRef.get() ?: return
            if (service.destroyed.get()) return
            super.onPlaybackStateChanged(state)
            service.currentState = state?.state
            service.prevMinutes = 0
            // A real transition just happened, so the cached session answer is stale by definition.
            service.invalidateExternalPlayingCache()
            // Buffering is not a pause: YouTube Music goes PAUSED, BUFFERING, PLAYING on a play, and
            // a stream buffers while it plays (see MediaWidgetState.isPlaybackActive()).
            if (service.currentState == PlaybackState.STATE_PAUSED
                || service.currentState == PlaybackState.STATE_STOPPED) {
                service.markNotPlaying(service.mediaController)
                // Closed out here rather than relying on set() being reached
                // through a re-attach: while musicState stays "true" the
                // updateControllerTime tick keeps pushing a playing state and
                // the widget flips back to the pause icon.
                service.musicState = "false"
                service.handlerControllerTime?.removeCallbacks(service.updateControllerTime)
                service.helpers.updateControllerTimeBool(false)
                val intent = Intent("pause.button")
                service.sendBroadcastAsync(intent)
                service.settings?.edit {
                    this.putInt("prevState", service.currentState!!)
                }
                service.helpers.setCounter(0)
                service.updateExternalMediaWidgetState(false)
            } else {
                set()
            }
        }

        fun set() {  
            val service = serviceRef.get() ?: return
            service.maybeStopOtherSources()
            service.handlerFytTime?.removeCallbacks(service.updateFytTime)

            if (service.currentState == PlaybackState.STATE_PAUSED || service.currentState == PlaybackState.STATE_STOPPED) {  
                service.helpers.setCounter(0)
                service.handlerControllerTime?.removeCallbacks(service.updateControllerTime)
                service.helpers.updateControllerTimeBool(false)
                service.musicState = "false"
            } else if (service.currentState == PlaybackState.STATE_PLAYING) {
                // The button at once, whatever the checks below make of the rest: they skip a song
                // already seen playing (songPrev/prevState, kept in the preferences), and a PAUSED
                // missed in a long sleep left the button on play while the music played again.
                service.updateExternalMediaWidgetState(true)
                service.sendBroadcastAsync(Intent("pause.button"))
                // YoutubeMusic or Spotify (and probably some other music apps) need some delay to load the album art
                service.postDelayedIfAlive(700) {
                    // playback may have stopped during the delay; this write
                    // would then report it as still playing
                    if (service.currentState != PlaybackState.STATE_PLAYING) return@postDelayedIfAlive
                    // prevents youtube live to add view every ~second
                    var dur = service.meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)
                    // prevents flickering on adding view
                    var songTest = service.meta?.getString(MediaMetadata.METADATA_KEY_TITLE) 
                    if (songTest != null) {
                        if (songTest.isNotEmpty()) {
                            service.songCur = service.meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
                        }
                    }
                    // prevState: 1 - STOPPED, 2 - PAUSED, 3 - PLAYING
                    if (!service.songCur.equals(service.settings?.getString("songPrev", "prev")) 
                        || service.settings!!.getInt("prevState", PlaybackState.STATE_STOPPED) == PlaybackState.STATE_STOPPED 
                        || service.settings!!.getInt("prevState", PlaybackState.STATE_STOPPED) == PlaybackState.STATE_PAUSED
                        || service.settings!!.getInt("prevState", PlaybackState.STATE_STOPPED) == PlaybackState.STATE_BUFFERING) {
                        service.settings?.edit {
                            this.putString("songPrev", service.songCur)
                            this.putInt("prevState", service.currentState!!)
                        }
                        if (dur != 0.toLong()) { // not live
                            service.musicState = "true"
                            service.setStatus(2)   
                            if (!service.helpers.returnControllerTimeBool()) {
                                service.helpers.updateControllerTimeBool(true)
                                service.handlerControllerTime?.post(service.updateControllerTime)
                            }  
                        } else { // live
                            if (service.helpers.returnCounter() == service.count) {
                                service.helpers.setCounter(service.counter++)
                                service.musicState = "true"
                                service.curMinutes = 0
                                service.setStatus(2)   
                                if (!service.helpers.returnControllerTimeBool()) {
                                    service.helpers.updateControllerTimeBool(true)
                                    service.handlerControllerTime?.post(service.updateControllerTime)
                                }             
                            }
                        }
                    }
                }
            }
        }
    }

    val callback = StaticMediaControllerCallback(WeakReference(this))

    // mediaSource: 1 - com.syu.music, 2 - other players that use media controller
    fun setStatus(mediaSource: Int) {
        if (mediaSource == 2) {
            fytState = false
            fytSet = true
        }

        if (songFyt != null && fytState && helpers.isFytMusicAllowed() && mediaSource == 1) {
            fytStatus()
        } 

        if (song != null && !fytState && mediaSource == 2)  {
            helpers.setFytMusicAllowed(false)
            postDelayedIfAlive(1800) {
                helpers.setFytMusicAllowed(true)
            }
            activeControllerPackage = (mediaController?.packageName).toString()
            mediaControllerStatus()
        }  
    }

    fun fytStatus() {
        fytData = settings?.getBoolean("fyt_data", true) != false

        // A stock source other than com.syu.music has the widget (handleStockSourceUpdate()): its
        // track is no file of ours to name it by when it is a stream or the radio, and its cover
        // comes with it. com.syu.music's updates leave fytMusicPath at its own file, so none of
        // this applies to them.
        val stock = stockTrack?.takeIf { it.key == fytMusicPath }
        if (stock == null && StockSources.shownOverlay() != null) {
            // The radio (or BT) has the widget; this is com.syu.music's last word as it lost the channel
            return
        }

        if (fytData || (stock != null && !stock.localFile)) { // from metadata
            songFyt = musicName
            artist = authorName
            if (!TitleTag.isValue(artist)) {
                artist = fytAlbum
            }
            if (!TitleTag.isValue(artist)) {
                artist = "\u0020"
            }       
        } else if (!fytData) { // from file title
            val file = File(fytMusicPath)
            val filename = file.name
            // substringBeforeLast: a name without a dot made substring(0, -1) throw.
            songFyt = filename.substringBeforeLast('.')
            artist = null
        }
        activeControllerPackage = ""
        source = "fyt" 
        MediaWidgetState.clearExternal()
        
        LauncherNotify.NOTIFIER_MUSIC.set(
            null,
            longArrayOf(fytTotalMinutes, fytCurMinutes),
            null,
            arrayOf((songFyt).toString(), (artist).toString(), (fytState).toString(), fytAlbum, fytMusicPath, activeControllerPackage),
            if (stock != null) stock.cover else fytAlbumCover,
            source
        )
    }

    fun mediaControllerStatus() {
        val controller = mediaController ?: run {
            Log.e("NotificationListener", "mediaController is null in mediaControllerStatus")
            return
        }
        val currentMeta = meta ?: run {
            Log.e("NotificationListener", "meta is null in mediaControllerStatus")
            return
        }

        totalMinutes = currentMeta.getLong(MediaMetadata.METADATA_KEY_DURATION)

        controller.playbackState?.let { state ->
            curMinutes = if (totalMinutes == 0L) 0L else state.position
        } ?: run { curMinutes = 0 }

        song = currentMeta.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
        if (song.isNullOrEmpty()) {
            // Some apps fill only the display fields and leave TITLE / ARTIST empty
            song = currentMeta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
        }
        artist = currentMeta.getString(MediaMetadata.METADATA_KEY_ARTIST)
        if (artist == null || artist!!.isEmpty()) {
            artist = currentMeta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        }
        if (artist == null || artist!!.isEmpty()) {
            artist = currentMeta.getString(MediaMetadata.METADATA_KEY_AUTHOR)
        }
        if (artist == null || artist!!.isEmpty()) {
            artist = currentMeta.getString(MediaMetadata.METADATA_KEY_WRITER)
        }
        if (artist == null || artist!!.isEmpty()) {
            artist = currentMeta.getString(MediaMetadata.METADATA_KEY_COMPOSER)
        }
        if (artist == null || artist!!.isEmpty()) {
            artist = currentMeta.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
        }
        if (artist == null || artist!!.isEmpty()) {
            artist = "\u0020"
        }
        musicState = "true"
        album = currentMeta.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        musicPath = ""
        activeControllerPackage = controller.packageName ?: ""

        var bitmap: Bitmap? = currentMeta.getBitmap(MediaMetadata.METADATA_KEY_ART)
        if (bitmap == null) {
            bitmap = currentMeta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
        }
        if (bitmap == null) {
            bitmap = currentMeta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        }
        if (bitmap == null) {
            // No cover of its own: the player's icon, for every player (YouTube's only before),
            // so the widget shows and keeps that rather than the previous track's cover.
            bitmap = appIconFor(activeControllerPackage)
        }

        // PNG-encoding a full-size cover costs tens of ms and a fresh ByteArray each time,
        // and mediaControllerStatus() can run several times a second. Identity comparison,
        // held weakly so the cache never extends the bitmap's life.
        val cachedBitmap = lastArtBitmapRef?.get()
        val cachedBytes = lastArtBytes
        if (bitmap != null && cachedBitmap === bitmap && cachedBytes != null) {
            albumCover = cachedBytes
        } else {
            val stream = ByteArrayOutputStream()
            bitmap?.compress(Bitmap.CompressFormat.PNG, 90, stream)
            albumCover = stream.toByteArray()
            lastArtBitmapRef = if (bitmap != null) WeakReference(bitmap) else null
            lastArtBytes = albumCover
        }

        source = "mediaController"

        LauncherNotify.NOTIFIER_MUSIC.set(
            null,
            longArrayOf(totalMinutes, curMinutes),
            null,
            arrayOf(song, artist, musicState, album, musicPath, activeControllerPackage),
            albumCover,
            source
        )
        updateExternalMediaWidgetState(true)
        paused = false

        if (totalMinutes == 0.toLong() && !verifyIfLive) {
            verifyIfLive = true
            postDelayedIfAlive(500) {
                mediaControllerStatus()
            }
            postDelayedIfAlive(700) {
                verifyIfLive = false
            }
        }
    }

    private fun updateExternalMediaWidgetState(isPlaying: Boolean) {
        val controller = mediaController ?: return
        val currentMeta = meta ?: controller.metadata ?: return

        val metaTitle = currentMeta.getString(MediaMetadata.METADATA_KEY_TITLE)
        val displayTitle = if (metaTitle.isNullOrEmpty()) {
            currentMeta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        } else {
            null
        }
        val title = if (!displayTitle.isNullOrEmpty()) displayTitle else metaTitle ?: song ?: ""
        var resolvedArtist = currentMeta.getString(MediaMetadata.METADATA_KEY_ARTIST)
        if (resolvedArtist.isNullOrEmpty()) {
            resolvedArtist = currentMeta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        }
        if (resolvedArtist.isNullOrEmpty()) {
            resolvedArtist = currentMeta.getString(MediaMetadata.METADATA_KEY_AUTHOR)
        }
        if (resolvedArtist.isNullOrEmpty()) {
            resolvedArtist = currentMeta.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
        }
        if (resolvedArtist.isNullOrEmpty()) {
            resolvedArtist = artist ?: ""
        }

        val resolvedAlbum = currentMeta.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: album ?: ""
        val duration = currentMeta.getLong(MediaMetadata.METADATA_KEY_DURATION)
        val position = if (duration == 0L) 0L else controller.playbackState?.position ?: curMinutes
        val packageName = controller.packageName ?: activeControllerPackage

        MediaWidgetState.updateExternal(
            title,
            resolvedArtist,
            resolvedAlbum,
            packageName,
            isPlaying,
            duration,
            position,
            albumCover
        )
    }

    private var appIconPackage: String? = null
    private var appIconBitmap: Bitmap? = null

    /**
     * The player's icon as a cover, kept per package: the same bitmap each time, so the PNG cache
     * in mediaControllerStatus() holds (it runs several times a second).
     */
    private fun appIconFor(packageName: String): Bitmap? {
        if (packageName.isEmpty()) return null
        if (packageName == appIconPackage) return appIconBitmap
        val context = contextRef.get() ?: return null
        appIconBitmap = getHighResAppIcon(context, packageName)
        appIconPackage = packageName
        return appIconBitmap
    }

    fun getHighResAppIcon(context: Context, packageName: String): Bitmap? {
        return try {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            var iconDrawable: Drawable? = null

            if (appInfo.icon != 0) {
                try {
                    val resources = pm.getResourcesForApplication(appInfo)
                    val densities = intArrayOf(640, 480, 320, 240, 160)

                    for (density in densities) {
                        iconDrawable = try {
                            resources.getDrawableForDensity(appInfo.icon, density, context.theme)
                        } catch (e: Resources.NotFoundException) {
                            null
                        }
                        if (iconDrawable != null) break
                    }
                } catch (e: Exception) {
                    Log.e("NotificationListener", "Error getting high res icon: ${e.message}")
                }
            }
            iconDrawable = iconDrawable ?: pm.getApplicationIcon(packageName)
            drawableToBitmap(iconDrawable)
        } catch (e: PackageManager.NameNotFoundException) {
            Log.w("NotificationListener", "Application not found: $packageName")
            null
        } catch (e: Exception) {
            Log.e("NotificationListener", "Error retrieving app icon for $packageName: ${e.message}")
            null
        }
    }
    
    fun drawableToBitmap(drawable: Drawable?): Bitmap? {
        if (drawable == null || drawable.intrinsicWidth <= 0 || drawable.intrinsicHeight <= 0) {
            return null
        }
        val bitmap = createBitmap(drawable.intrinsicWidth, drawable.intrinsicHeight)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    fun checkActiveSessions() {
        // onListenerDisconnected() can arrive before onListenerConnected(), in which case
        // the lateinit sessionListener throws UninitializedPropertyAccessException.
        if (destroyed.get() || isCleanedUp || !::sessionListener.isInitialized) return
        val ctrlrs: MutableList<MediaController>? = try {
            mediaSessionManager?.getActiveSessions(componentName)
        } catch (e: SecurityException) {
            Log.w("NotificationListener", "getActiveSessions denied: ${e.message}")
            null
        }
        sessionListener.onActiveSessionsChanged(ctrlrs)
    }

    private fun pickController(controllers: MutableList<MediaController>?): MediaController? {
        if (controllers == null) return null
        // com.syu.media's session has a play state but no metadata, and the stock player shows
        // through MusicService: picked, its PLAYING would stop the stock time loop (set()).
        val candidates = controllers.filter { it.packageName != MusicService.MEDIA_PKG }
        for (mc in candidates) {
            if (mc.playbackState != null && mc.playbackState?.state == PlaybackState.STATE_PLAYING) {
                return mc
            }
        }
        return if (candidates.isNotEmpty()) candidates[0] else null
    }

    class SessionListener(service: NotificationListener) : MediaSessionManager.OnActiveSessionsChangedListener {
        private val serviceRef = WeakReference(service)

        override fun onActiveSessionsChanged(controllers: MutableList<MediaController>?) {
            val service = serviceRef.get() ?: return
            if (service.destroyed.get() || service.isCleanedUp) return
            service.invalidateExternalPlayingCache()
            if (!controllers.isNullOrEmpty()) {
                // keep the PLAYING bookkeeping in sync so a later play is seen as a new transition
                val liveTokens = controllers.map { it.sessionToken }.toSet()
                service.playingTokens.retainAll { it in liveTokens }
                controllers.forEach { c ->
                    if (c.playbackState?.state != PlaybackState.STATE_PLAYING) {
                        service.playingTokens.remove(c.sessionToken)
                    }
                }

                // Compare against the controller we would actually pick (pickController
                // prefers a PLAYING session), not controllers[0]. When the playing session
                // was not first in the list the tokens never matched, so every 250 ms
                // (ACTIVE_SESSION_POLL_MS) brought an unregisterCallback + registerCallback
                // pair, the metadata/playback callbacks behind it, and a full
                // mediaControllerStatus() pass including album art compression.
                val desired = service.pickController(controllers)
                if (service.mediaController != null && desired?.sessionToken != service.mediaController?.sessionToken) {
                    // Detach current controller
                    service.mediaController?.unregisterCallback(service.callback)
                    service.mediaController = null
                }

                if (service.mediaController == null) {
                    // Attach new controller
                    service.mediaController = desired
                    service.mediaController?.registerCallback(service.callback)
                    service.mediaController?.metadata?.let { service.callback.onMetadataChanged(it) }
                    service.mediaController?.playbackState?.let { service.callback.onPlaybackStateChanged(it) }
                }
            }
        }
    }

    /**
     * Ends the pane rebuild window as soon as the panes are genuinely up.
     *
     * PANE_RESTART_GRACE_MS is a fixed timer, and whether an auto-resume gets suppressed came
     * down to landing inside it: in one capture a user press arrived 64 ms after the window
     * closed and was handled correctly, in another an auto-resume arrived just inside it and was
     * suppressed correctly -- both by luck. What actually separates the two is whether the
     * rebuild is still running, which WindowHost.areAllPanesRendering() answers exactly.
     */
    private fun paneRebuildSettled() {
        if (destroyed.get() || isCleanedUp) return
        if (paneRestartUntil == 0L) return
        Log.d("NotificationListener", "Panes settled - ending rebuild window early")
        pendingRestore?.let { handler?.removeCallbacks(it) }
        pendingRestore = null
        restoreChannelNow("Panes settled")
        val stock = channelToRestore
        finishPaneRestart()
        // The panes are up, but an app in one of them can still take the channel or start playing
        // by itself in the next moments; see isInAutoStartWindow().
        rebuildSettledAtMs = SystemClock.elapsedRealtime()
        rebuildStockChannel = stock
    }

    /** sendBroadcast() off the main thread; see the companion's broadcaster. */
    private fun sendBroadcastAsync(intent: Intent) {
        val app = applicationContext
        broadcaster.execute {
            try {
                SysCalls.sendBroadcast(app, intent)
            } catch (e: RuntimeException) {
                Log.w("NotificationListener", "sendBroadcast(${intent.action}) failed", e)
            }
        }
    }

    companion object {
        @Volatile
        @JvmStatic
        var instance: NotificationListener? = null
            private set

        /**
         * Broadcasts leave from their own thread. sendBroadcast() is a synchronous call into
         * ActivityManager: sent from the media callback on the main thread, "pause.button" once
         * held the launcher for 2.6 s while system_server was busy with the pane apps' cold starts
         * (capture 01-10-2026 23:57). A single thread keeps them in order.
         */
        private val broadcaster: ExecutorService = Executors.newSingleThreadExecutor { r ->
            Thread(r, "NotificationListenerBroadcast").apply { isDaemon = true }
        }

        /**
         * The stock player's state from MusicService, every second while it plays. Called directly:
         * both live in this process, and as a "titlesInternal" broadcast each update was a round
         * trip through ActivityManager (and an exported receiver anyone could feed a path to).
         */
        @JvmStatic
        fun onFytUpdate(state: Boolean, path: String, source: String, curMinutes: Long) {
            val listener = instance ?: return
            listener.mainHandler.post { listener.handleFytUpdate(state, path, source, curMinutes) }
        }

        /**
         * A stock source other than com.syu.music that plays (a com.syu.media player, the radio, BT),
         * with its track whole: nothing is read from a file for it (see handleStockSourceUpdate()).
         */
        @JvmStatic
        fun onStockSourceUpdate(track: StockTrack) {
            val listener = instance ?: return
            listener.mainHandler.post { listener.handleStockSourceUpdate(track) }
        }

        /** The stock source stopped (handleStockSourcePaused()). */
        @JvmStatic
        fun onStockSourcePaused(track: StockTrack) {
            val listener = instance ?: return
            listener.mainHandler.post { listener.handleStockSourcePaused(track) }
        }

        /** The radio gave the widget back to com.syu.music (7862; handleStockOverlayHidden()). */
        @JvmStatic
        fun onStockOverlayHidden() {
            val listener = instance ?: return
            listener.mainHandler.post { listener.handleStockOverlayHidden() }
        }

        /** Called by WindowUtil once every pane has produced a frame. */
        @JvmStatic
        fun onPaneRebuildSettled() {
            val listener = instance ?: return
            listener.mainHandler.post { listener.paneRebuildSettled() }
        }
    }
}
