package com.fyt.car;

import com.android.launcher66.HomePrefs;
import com.android.launcher66.settings.FytCompat;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;

import com.android.launcher66.R;
import com.android.launcher66.settings.Keys;

import com.fyt.car.StockKindArbiter.Kind;

import java.util.Objects;

/**
 * The binding to one of com.syu.media's two playback services: the 7870's stock player, which
 * never starts MusicService, reports its track to com.syu.ms only. Both services are exported
 * without a permission (an intent-filter, targetSdk 26) and speak AIDL com.syu.media.IPlayer,
 * with the same codes; MediaSource carries the track, so no file has to be readable here.
 *
 * <pre>
 *   MEDIA_MUSIC   action com.syu.media.music.MusicService          channel 8, library "song"
 *   MEDIA_ONLINE  action com.syu.media.online.OnlineRadioService   channel 7, library "radio"
 * </pre>
 *
 * The protocol, from the decompiled com.syu.media (no AIDL files: the codes are fixed by it):
 * <pre>
 *   IPlayer   1 play() 5 playLast() 6 playNext() 7 pause() 8 isPlaying() -> int
 *             9 getProgress() -> int (ms) 10 getPlayingSong() -> MediaSource
 *             15 registerCallback(ICallback)
 *   ICallback 1 onSongChanged(MediaSource) 2 onPlayStatusChanged(int) 3 onPlayModeChanged(int)
 *   MediaSource: int id, String title, displayName, artist, album, path, folder,
 *             int duration (ms), byte favorite (an int in the parcel), int length;
 *             RadioSource adds String type, country, local, freqTitle, icon
 * </pre>
 * Without a track getPlayingSong() answers a placeholder (id -1, every text "unknown"), which is
 * no track.
 *
 * Without BIND_AUTO_CREATE: the launcher only listens, it does not bring a player up (created,
 * it resumes the last track by itself). The connection comes as soon as the service runs, and
 * again after each restart. The online service lives only while a page of com.syu.media binds it,
 * so it comes and goes: a service that is destroyed gives onServiceDisconnected and
 * onBindingDied, and the binding is made again after REBIND_MS (while the package cannot be bound, as in
 * the middle of its update, every REBIND_RETRY_MS a few times).
 *
 * A call that failed says nothing about the player: a play state that could not be read is no "not
 * playing". The state shown stays then, the next second's read follows, and no command is chosen from it.
 *
 * Binder calls go out on "SyuMediaClient", never the main thread; the fields of MusicService are
 * written on the main thread, like onStartCommand() writes them.
 */
final class SyuMediaClient implements ServiceConnection {

    private static final String TAG = "SyuMedia";

    private static final String IPLAYER = "com.syu.media.IPlayer";
    private static final String ICALLBACK = "com.syu.media.ICallback";
    private static final int TX_PLAY = 1;
    private static final int TX_PLAY_LAST = 5;
    private static final int TX_PLAY_NEXT = 6;
    private static final int TX_PAUSE = 7;
    private static final int TX_IS_PLAYING = 8;
    private static final int TX_GET_PROGRESS = 9;
    private static final int TX_GET_PLAYING_SONG = 10;
    /** IPlayer.seekTo(int ms), returning a boolean (com.syu.media's IPlayer.Stub, case 12). */
    private static final int TX_SEEK_TO = 12;
    private static final int TX_REGISTER_CALLBACK = 15;
    private static final int CB_SONG_CHANGED = 1;
    private static final int CB_PLAY_STATUS_CHANGED = 2;
    private static final int CB_PLAY_MODE_CHANGED = 3;

    /** com.syu.music sent an update every second while playing; this keeps that pace. */
    private static final long TICK_MS = 1000;
    /**
     * Until the binding that ended is made again. A service destroyed with its last page may be back with the
     * next one within a second, and its first track waits for this; a binding costs nothing while it is away.
     */
    private static final long REBIND_MS = 500;
    /** A package that is just being replaced cannot be bound: asked again after this, this many times. */
    private static final long REBIND_RETRY_MS = 5000;
    private static final int REBIND_TRIES = 12;
    /** requestRefresh() comes with every heart drawn: one lookup per second is enough. */
    private static final long REQUESTED_REFRESH_MIN_MS = 1000;
    /** The library is asked for the flag on a new track, after a write, on a request, and this often. */
    private static final int FAVORITE_EVERY_TICKS = 5;

    private static final String COLUMN_FAVORITE = "favorite";

    static volatile SyuMediaClient music;
    static volatile SyuMediaClient online;

    /** Whether "not available" has been logged: once for both services. */
    private static boolean sMissingLogged;

    private static HandlerThread sThread;

    /** Starts following com.syu.media, once per process. Any thread. */
    static synchronized void start(Context context) {
        if (music != null) {
            return;
        }
        Context app = context.getApplicationContext();
        sThread = new HandlerThread("SyuMediaClient");
        sThread.start();
        music = new SyuMediaClient(app, Kind.MEDIA_MUSIC, "com.syu.media.music.MusicService",
                Uri.parse("content://com.syu.media/song"), sThread.getLooper());
        online = new SyuMediaClient(app, Kind.MEDIA_ONLINE, "com.syu.media.online.OnlineRadioService",
                Uri.parse("content://com.syu.media/radio"), sThread.getLooper());
        music.worker.post(music::bind);
        online.worker.post(online::bind);
    }

    /** The client of a com.syu.media player; null before start() and for any other kind. */
    static SyuMediaClient of(Kind kind) {
        if (kind == Kind.MEDIA_MUSIC) {
            return music;
        }
        if (kind == Kind.MEDIA_ONLINE) {
            return online;
        }
        return null;
    }

    final Kind kind;
    private final Context app;
    private final String action;
    private final Uri library;
    private final Handler worker;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Binder callback = new CallbackStub();
    private final Runnable tick = this::tickRefresh;

    // worker thread only
    private IBinder player;
    private State last;
    private int ticks;
    /** The play state of the last read since the player connected; null before the first one. */
    private Boolean lastReadPlaying;

    /** Whether player is set, for control() on another thread. */
    private volatile boolean connected;
    private volatile long lastRequestedRefreshAtMs;
    /** When a read last said it plays; 0 if it never did. See StockResumePolicy. */
    private volatile long lastPlayingAtMs;

    private SyuMediaClient(Context app, Kind kind, String action, Uri library, Looper looper) {
        this.app = app;
        this.kind = kind;
        this.action = action;
        this.library = library;
        this.worker = new Handler(looper);
    }

    boolean isConnected() {
        return connected;
    }

    long lastPlayingAtMs() {
        return lastPlayingAtMs;
    }

    /** What the client knows, for the diagnostics. */
    String dump() {
        State s = last;
        return kind + ": " + (connected ? "connected" : "not connected") + ", lastPlayingAt="
                + lastPlayingAtMs + (s != null ? ", last=" + s.describe() : ", no track");
    }

    // ---------------------------------------------------------------------------------------------
    // Binding
    // ---------------------------------------------------------------------------------------------

    private void bind() {
        if (tryBind()) {
            return;
        }
        // Not a 7870 (no com.syu.media): nothing to follow.
        synchronized (SyuMediaClient.class) {
            if (!sMissingLogged) {
                sMissingLogged = true;
                Log.d(TAG, MusicService.MEDIA_PKG + " not available");
            }
        }
    }

    /** Binds again after a binding that ended; the package was there, so it is asked for a while. */
    private void rebind(int triesLeft) {
        if (!tryBind() && triesLeft > 0) {
            worker.postDelayed(() -> rebind(triesLeft - 1), REBIND_RETRY_MS);
        }
    }

    /** Worker thread. */
    private boolean tryBind() {
        Intent intent = new Intent(action).setPackage(MusicService.MEDIA_PKG);
        boolean bound;
        try {
            bound = app.bindService(intent, this, 0);
        } catch (RuntimeException e) {
            Log.w(TAG, kind + " bindService failed", e);
            FytCompat.report("syumedia.bind", e);
            bound = false;
        }
        if (!bound) {
            try {
                app.unbindService(this);
            } catch (RuntimeException ignored) {
            }
            return false;
        }
        Log.d(TAG, kind + " bind " + action);
        return true;
    }

    @Override
    public void onServiceConnected(ComponentName name, IBinder service) {
        worker.post(() -> {
            player = service;
            connected = true;
            Log.d(TAG, kind + " connected");
            Parcel reply = callPlayer(TX_REGISTER_CALLBACK, callback);
            if (reply != null) {
                reply.recycle();
            }
            last = null;
            lastReadPlaying = null;
            refresh(true);
        });
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
        // The service stopped or its process died; the binding stays and connects again when it
        // is back. Until then it is not playing.
        Log.d(TAG, kind + " disconnected");
        worker.post(this::dropPlayer);
    }

    @Override
    public void onBindingDied(ComponentName name) {
        // com.syu.media was updated or reinstalled, or the service was destroyed with its last
        // page: this binding is over, a new one is needed.
        Log.d(TAG, kind + " bindingDied, binding again in " + REBIND_MS + " ms");
        worker.post(() -> {
            dropPlayer();
            try {
                app.unbindService(this);
            } catch (RuntimeException ignored) {
            }
            worker.postDelayed(() -> rebind(REBIND_TRIES), REBIND_MS);
        });
    }

    /** Worker thread. */
    private void dropPlayer() {
        worker.removeCallbacks(tick);
        if (player == null) {
            return;
        }
        player = null;
        connected = false;
        lastReadPlaying = null;
        if (last != null && last.playing) {
            // Keep the track, only the play state changes.
            publish(last.withPlaying(false));
        }
    }

    // ---------------------------------------------------------------------------------------------
    // What the player reports
    // ---------------------------------------------------------------------------------------------

    /** See MusicService.requestSyuMediaRefresh(). Any thread. */
    void requestRefresh() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastRequestedRefreshAtMs < REQUESTED_REFRESH_MIN_MS) {
            return;
        }
        lastRequestedRefreshAtMs = now;
        worker.post(() -> refresh(true));
    }

    /**
     * Reads the player again and publishes it whatever it says, for a source that has just
     * become the one shown. Any thread.
     */
    void republish() {
        worker.post(() -> {
            if (player != null) {
                last = null;
                refresh(true);
            } else if (last != null) {
                publish(last);
            }
        });
    }

    private void tickRefresh() {
        ticks++;
        refresh(ticks % FAVORITE_EVERY_TICKS == 0);
    }

    /**
     * Reads the player's state and publishes it. Worker thread.
     *
     * @param forceFavorite read the library's flag even though the track is the same one
     */
    private void refresh(boolean forceFavorite) {
        worker.removeCallbacks(tick);
        if (player == null) {
            return;
        }
        long sampledAt = SystemClock.elapsedRealtime();
        Parcel reply = callPlayer(TX_GET_PLAYING_SONG, null);
        Song song = null;
        if (reply != null) {
            try {
                song = Song.read(reply);
            } catch (RuntimeException e) {
                Log.w(TAG, kind + ": unreadable song", e);
                FytCompat.report("syumedia.song", e);
            } finally {
                reply.recycle();
            }
        }
        Boolean playState = readPlaying();
        long progress = readInt(TX_GET_PROGRESS, 0);
        if (player == null) {
            return; // died during the calls
        }
        if (playState == null) {
            // No answer is not "not playing": what is shown stays, and a player that played is read again
            if (Boolean.TRUE.equals(lastReadPlaying)) {
                worker.postDelayed(tick, TICK_MS);
            }
            return;
        }
        boolean playing = playState;
        boolean started = playing && Boolean.FALSE.equals(lastReadPlaying);
        lastReadPlaying = playing;
        if (playing) {
            lastPlayingAtMs = sampledAt;
        }
        if (song == null || song.isPlaceholder()) {
            // No track: the one before stays, only its play state can have changed.
            if (last != null && (playing != last.playing)) {
                publish(last.withPlaying(playing, started, progress, sampledAt));
            }
        } else {
            boolean sameTrack = last != null && last.isSameTrack(song);
            Boolean favorite = last != null && sameTrack ? last.favorite : null;
            if (!sameTrack || forceFavorite) {
                favorite = readFavorite(song);
            }
            State s = new State(kind, playing, started, progress, song, favorite, sampledAt);
            // While playing every second, like com.syu.music; otherwise only what changed.
            if (playing || !s.sameAs(last)) {
                publish(s);
            }
        }
        if (playing) {
            worker.postDelayed(tick, TICK_MS);
        }
    }

    private void publish(State s) {
        last = s;
        main.post(() -> MusicService.onSyuMediaState(app, s));
    }

    // ---------------------------------------------------------------------------------------------
    // Control
    // ---------------------------------------------------------------------------------------------

    /** See MusicService.controlSyuMedia(). Any thread. */
    boolean control(int command) {
        if (!connected) {
            return false;
        }
        worker.post(() -> {
            int code;
            String what;
            Boolean playState = command == MusicService.SYU_MEDIA_PLAY_PAUSE ? readPlaying() : Boolean.FALSE;
            if (playState == null) {
                Log.d(TAG, "control " + kind + " play/pause ignored: the player does not say whether it plays");
                return;
            }
            if (command == MusicService.SYU_MEDIA_NEXT) {
                code = TX_PLAY_NEXT;
                what = "next";
            } else if (command == MusicService.SYU_MEDIA_PREVIOUS) {
                code = TX_PLAY_LAST;
                what = "previous";
            } else {
                // No toggle in IPlayer, and TX_PLAY on a track that plays starts it again: the
                // state decides, read in this very task.
                boolean playing = playState;
                code = playing ? TX_PAUSE : TX_PLAY;
                what = playing ? "pause" : "play";
                if (playing) {
                    main.post(() -> StockSources.onUserPaused(kind));
                }
            }
            Log.d(TAG, "control " + kind + " " + what + " -> TX " + code);
            Parcel reply = callPlayer(code, null);
            if (reply != null) {
                reply.recycle();
            }
            // Its callbacks follow too; this one does not wait for them
            refresh(false);
        });
        return true;
    }

    /**
     * Moves the track to {@code ms} (the home widget's position slider, PositionSlider: the caller keeps it short
     * of the end, where the player would go to the next track). Any thread; the call is on the worker.
     */
    boolean seekTo(long ms) {
        if (!connected) {
            return false;
        }
        worker.post(() -> {
            IBinder p = player;
            if (p == null) {
                return;
            }
            Parcel data = Parcel.obtain();
            Parcel reply = Parcel.obtain();
            try {
                data.writeInterfaceToken(IPLAYER);
                data.writeInt((int) Math.max(0, Math.min(Integer.MAX_VALUE, ms)));
                p.transact(TX_SEEK_TO, data, reply, 0);
                reply.readException();
                Log.d(TAG, "seek " + kind + " to " + ms + " ms -> " + (reply.readInt() != 0));
            } catch (RemoteException | RuntimeException e) {
                Log.w(TAG, kind + " seek failed: " + e);
            } finally {
                reply.recycle();
                data.recycle();
            }
            // The new position at once, not at the next second
            refresh(false);
        });
        return true;
    }

    /**
     * Starts the player again if it is stopped, once the launcher has put its channel back
     * (StockResumePolicy). Any thread.
     */
    void resumeIfStopped(int channel) {
        worker.post(() -> {
            if (player == null) {
                Log.d(TAG, "resume " + kind + " skipped: not connected");
                return;
            }
            Boolean playing = readPlaying();
            if (playing == null || playing) {
                // TX_PLAY on a track that plays starts it again: not sent without knowing
                Log.d(TAG, "resume " + kind + (playing == null ? " skipped: no answer" : " not needed: it plays"));
                return;
            }
            Log.d(TAG, "resume " + kind + " after channel restore " + channel);
            Parcel reply = callPlayer(TX_PLAY, null);
            if (reply != null) {
                reply.recycle();
            }
            refresh(false);
        });
    }

    /** See MusicService.setSyuMediaFavorite(). */
    void writeFavorite(State track, boolean favorite) {
        worker.post(() -> {
            ContentValues values = new ContentValues();
            values.put(COLUMN_FAVORITE, favorite);
            int rows = 0;
            try {
                rows = app.getContentResolver().update(library, values,
                        trackSelection(track), trackSelectionArgs(track));
            } catch (RuntimeException e) {
                Log.w(TAG, kind + ": favorite not written", e);
                FytCompat.report("syumedia.favorite", e);
            }
            Log.d(TAG, "favorite " + kind + " id=" + track.id + " =" + favorite + " written to " + rows + " row(s)");
            if (rows > 0 && !sFavoriteNoteShown && !favoriteNoteShownBefore()) {
                // com.syu.media has no way to be told: it reads the flag from its library when it loads it,
                // and keeps its lists in memory. Said once, ever: the launcher's process lives from one
                // start of the car to the next, so a flag of the process alone brought the note back
                // every time. The static flag stays, so that two writes in a row do not show it twice.
                sFavoriteNoteShown = true;
                markFavoriteNoteShown();
                new Handler(Looper.getMainLooper()).post(() ->
                        Toast.makeText(app, R.string.syu_media_favorite_note, Toast.LENGTH_LONG).show());
            }
            // Read back whatever the library now holds, and publish it even when it is what
            // was last published: the flag shown was changed ahead of the write.
            last = null;
            refresh(true);
        });
    }

    /** The note about the app's screen has been shown in this process. */
    private static volatile boolean sFavoriteNoteShown;

    /** Worker thread. Whether an earlier run of the launcher showed the note. */
    private boolean favoriteNoteShownBefore() {
        return HomePrefs.of(app)
                .getBoolean(Keys.SYU_MEDIA_FAVORITE_NOTE_SHOWN, false);
    }

    private void markFavoriteNoteShown() {
        HomePrefs.of(app).edit()
                .putBoolean(Keys.SYU_MEDIA_FAVORITE_NOTE_SHOWN, true).apply();
    }

    /** The track's favorite flag in com.syu.media's library; null if it cannot be read. */
    private Boolean readFavorite(Song song) {
        if (song == null || song.path.isEmpty()) {
            return null;
        }
        State track = new State(kind, false, false, 0, song, null, 0);
        try (Cursor c = app.getContentResolver().query(library,
                new String[]{COLUMN_FAVORITE}, trackSelection(track),
                trackSelectionArgs(track), null)) {
            if (c != null && c.moveToFirst()) {
                return c.getInt(0) != 0;
            }
        } catch (RuntimeException e) {
            Log.w(TAG, kind + ": favorite not readable: " + e);
        }
        return null; // not in its library (yet)
    }

    /** As com.syu.media's own MediaProviderUtils.update(); by path alone without an id. */
    private static String trackSelection(State track) {
        return track.id >= 0 ? "_id=? AND path=?" : "path=?";
    }

    private static String[] trackSelectionArgs(State track) {
        return track.id >= 0
                ? new String[]{String.valueOf(track.id), track.path}
                : new String[]{track.path};
    }

    /** Whether the player plays; null when it did not answer. Worker thread. */
    private Boolean readPlaying() {
        Parcel reply = callPlayer(TX_IS_PLAYING, null);
        if (reply == null) {
            return null;
        }
        try {
            return reply.readInt() != 0;
        } finally {
            reply.recycle();
        }
    }

    private int readInt(int code, int fallback) {
        Parcel reply = callPlayer(code, null);
        if (reply == null) {
            return fallback;
        }
        try {
            return reply.readInt();
        } finally {
            reply.recycle();
        }
    }

    /**
     * One IPlayer call; the reply past its exception header, or null when the call failed (the
     * caller recycles it). Worker thread.
     */
    private Parcel callPlayer(int code, IBinder arg) {
        IBinder p = player;
        if (p == null) {
            return null;
        }
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(IPLAYER);
            if (arg != null) {
                data.writeStrongBinder(arg);
            }
            p.transact(code, data, reply, 0);
            reply.readException();
            return reply;
        } catch (RemoteException | RuntimeException e) {
            // DeadObjectException: onServiceDisconnected() follows. A RuntimeException is
            // thrown by the player itself (getPlayingSong() with a song without an id).
            Log.w(TAG, kind + " call " + code + " failed: " + e);
            reply.recycle();
            return null;
        } finally {
            data.recycle();
        }
    }

    /** ICallback, implemented by hand like IPlayer. Binder threads: hands over to the worker. */
    private final class CallbackStub extends Binder {
        CallbackStub() {
            attachInterface(null, ICALLBACK);
        }

        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags)
                throws RemoteException {
            if (code == INTERFACE_TRANSACTION) {
                reply.writeString(ICALLBACK);
                return true;
            }
            if (code != CB_SONG_CHANGED && code != CB_PLAY_STATUS_CHANGED
                    && code != CB_PLAY_MODE_CHANGED) {
                return super.onTransact(code, data, reply, flags);
            }
            data.enforceInterface(ICALLBACK);
            if (code != CB_PLAY_MODE_CHANGED) {
                // The arguments are not needed: refresh() reads song, state and position
                // together, so they always belong to each other.
                worker.post(() -> refresh(false));
            }
            // The player calls this synchronously, inside a lock of its own: answer at once
            if (reply != null) {
                reply.writeNoException();
            }
            return true;
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Values
    // ---------------------------------------------------------------------------------------------

    /** A MediaSource as read from its parcel. */
    static final class Song {
        int id;
        String title = "";
        String artist = "";
        String album = "";
        String path = "";
        int duration;
        /** RadioSource: the kind of station (Pop, News ...), "" for a track. */
        String type = "";
        /**
         * RadioSource: the icon of the station, the file name of a drawable in /odm/app/cabinet.data
         * (com.syu.media/entities/RadioSource: type, country, local, freqTitle, icon, in this order); "" for a track.
         */
        String icon = "";

        /** Reads a MediaSource written with its "non-null" int in front, as IPlayer sends it. */
        static Song read(Parcel p) {
            if (p.readInt() == 0) {
                return null;
            }
            Song s = new Song();
            s.id = p.readInt();
            String title = p.readString();
            String displayName = p.readString();
            // Untagged files: the file name, as com.syu.media shows them. "unknown" is no tag either (TitleTag):
            // taken as one, the track had no title and never reached the widget.
            s.title = nonNull(StockTitles.titleOrFileName(title, displayName));
            s.artist = nonNull(p.readString());
            s.album = nonNull(p.readString());
            s.path = nonNull(p.readString());
            p.readString(); // folder
            s.duration = p.readInt();
            // favorite (the library's is used, it is the in-memory copy here) and length
            p.readInt();
            p.readInt();
            if (p.dataAvail() > 0) {
                try {
                    s.type = nonNull(p.readString());
                    // country, local, freqTitle, then the icon; each only if there is more to read
                    String[] rest = new String[4];
                    for (int i = 0; i < rest.length && p.dataAvail() > 0; i++) {
                        rest[i] = p.readString();
                    }
                    s.icon = nonNull(rest[3]);
                } catch (RuntimeException e) {
                    // not a RadioSource after all
                }
            }
            return s;
        }

        /** What getPlayingSong() answers without a track: id -1, every text "unknown". */
        boolean isPlaceholder() {
            return id < 0 || "unknown".equals(path);
        }
    }

    /** What a player reports, read on the client's thread and applied on the main one. */
    static final class State {
        final Kind kind;
        final boolean playing;
        /** The read before this one, of the same connection, said "not playing" (StockKindArbiter). */
        final boolean started;
        final long progress;
        final long duration;
        final int id;
        final String title;
        final String artist;
        final String album;
        final String path;
        /** An online station's icon (a drawable of the icon pack), "" for a track. */
        final String icon;
        /** From its library; null when it could not be read. */
        final Boolean favorite;
        /** When the player was read (SystemClock.elapsedRealtime()). */
        final long sampledAtMs;

        State(Kind kind, boolean playing, boolean started, long progress, Song song, Boolean favorite,
                long sampledAtMs) {
            this.kind = kind;
            this.playing = playing;
            this.started = started;
            this.progress = Math.max(progress, 0);
            this.duration = Math.max(song.duration, 0);
            this.id = song.id;
            this.title = song.title;
            // A station has no artist: its kind of music says what it is
            this.artist = song.artist.isEmpty() || "unknown".equals(song.artist) ? song.type : song.artist;
            this.album = song.album;
            this.path = song.path;
            this.icon = song.icon;
            this.favorite = favorite;
            this.sampledAtMs = sampledAtMs;
        }

        private State(State o, boolean playing, boolean started, long progress, Boolean favorite,
                long sampledAtMs) {
            this.kind = o.kind;
            this.playing = playing;
            this.started = started;
            this.progress = Math.max(progress, 0);
            this.duration = o.duration;
            this.id = o.id;
            this.title = o.title;
            this.artist = o.artist;
            this.album = o.album;
            this.path = o.path;
            this.icon = o.icon;
            this.favorite = favorite;
            this.sampledAtMs = sampledAtMs;
        }

        State withPlaying(boolean playing) {
            return new State(this, playing, false, progress, favorite, sampledAtMs);
        }

        State withPlaying(boolean playing, boolean started, long progress, long sampledAtMs) {
            return new State(this, playing, started, progress, favorite, sampledAtMs);
        }

        State withFavorite(Boolean favorite) {
            return new State(this, playing, started, progress, favorite, sampledAtMs);
        }

        boolean isSameTrack(Song song) {
            return id == song.id && path.equals(song.path);
        }

        /** Same track, play state and favorite; the position is left out, it moves every second. */
        boolean sameAs(State o) {
            return o != null && playing == o.playing && duration == o.duration && id == o.id
                    && title.equals(o.title) && artist.equals(o.artist)
                    && album.equals(o.album) && path.equals(o.path)
                    && Objects.equals(favorite, o.favorite);
        }

        String describe() {
            return (playing ? "playing" : "paused") + " '" + title + "' " + progress + "/"
                    + duration + "ms favorite=" + favorite + " " + path;
        }
    }

    private static String nonNull(String s) {
        return s != null ? s : "";
    }
}
