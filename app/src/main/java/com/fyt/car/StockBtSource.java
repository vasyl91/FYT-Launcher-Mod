package com.fyt.car;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import com.android.launcher66.R;
import com.fyt.car.StockKindArbiter.Kind;
import com.syu.car.CarStates;
import com.syu.remote.Callback;
import com.syu.remote.RemoteTools;

import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * BT audio as a source of the music widget, on the 7870: the song of the phone, read from
 * com.syu.ms (module 2, as BluetoothObserver of com.syu.media reads it) and held apart from
 * MusicService's fields, see {@link Kind#overlay}.
 *
 * <pre>
 *   code 0  title (strs)      code 13 state, ints[0] == 1 when it plays
 *   code 1  artist (strs)     code 26 album (strs)
 *   code 2  total time, ms    code 28 position, ms
 *   code 51 path of the cover (strs), on the 7870 only
 * </pre>
 * The cover is a file the Bluetooth app (blink) writes, /data/blink/Id3_CoverArt.JPEG, a little after the
 * song changes, and one file for every song: it is read at once when the path is reported, again 1.5 s
 * after the title changed (the time BluetoothObserver of com.syu.media waits) and, if it is still the
 * previous song's, after 3 and 6 s (StockBtCover). A file older than the change of the song is not taken; the
 * first song after a start, and a title that comes back after a moment without one, are no change (StockBtCover).
 * Nothing in strs means the field was cleared (BluetoothObserver posts an empty text then).
 *
 * The song's texts and its length come one after another, and a title is cleared for a moment between two songs:
 * a change of them is published BURST_MS after the first one, so that the new title is not shown with the old
 * artist. Before anything was published nothing waits, and whatever comes during a burst (the position, the play
 * state, the cover) goes out with the song.
 * Launcher.refreshBtInfo reads the same codes for the BT page of the home screen and is left as
 * it is.
 *
 * Callbacks come on the main thread, so everything here is on it.
 */
final class StockBtSource {

    private static final String TAG = "StockSources";

    /** The texts of a song arrive in separate updates; one publication follows a burst of them. */
    private static final long BURST_MS = 300L;

    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable burst = this::publishBurst;

    // main thread
    private boolean burstPending;
    private String title = "";
    private String artist = "";
    private String album = "";
    private long totalMs;
    private long positionMs;
    private boolean btPlaying;
    private StockTrack lastPublished;
    /** The path code 51 reported ("" = none) and the cover read from it for the song shown. */
    private String coverPath = "";
    private byte[] cover;
    /** The title of the song shown (null: none since the start) and when it changed (elapsed time; 0: unknown). */
    private String lastSongTitle;
    private long songChangedElapsedMs;
    private int coverGeneration;
    private int coverHash;
    private final ExecutorService coverWorker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "StockBtCover");
        t.setPriority(Thread.MIN_PRIORITY);
        t.setDaemon(true);
        return t;
    });

    private volatile StockTrack current;
    /** When it was last seen playing; 0 if it never was. See StockResumePolicy. */
    private volatile long lastPlayingAtMs;

    StockBtSource(Context app) {
        this.app = app;
    }

    void start(RemoteTools tools) {
        Callback.OnRefreshLisenter listener = this::onBtUpdate;
        tools.addRefreshLisenter(2, listener, 0, 1, 2, 13, 26, 28, 51);
    }

    StockTrack current() {
        return current;
    }

    long lastPlayingAtMs() {
        return lastPlayingAtMs;
    }

    /** Whether the phone's player reports that it plays (code 13). */
    boolean isPhonePlaying() {
        return btPlaying;
    }

    /** BT just became the source shown: read what is there and publish it. */
    void onActivated() {
        main.removeCallbacks(burst);
        burstPending = false;
        lastPublished = null; // published again whatever it was: another source had the widget
        RemoteTools tools = StockSources.tools();
        if (tools != null) {
            // Registering again makes com.syu.ms report the current values
            tools.notify(2, 0, 1, 26, 2, 28, 13, 51);
        }
        publishNow();
    }

    /** The sound channel moved: BT plays only while it is the channel. */
    void onChannelChanged() {
        if (StockSources.isBtShown()) {
            publishUnlessBurst();
        }
    }

    private void onBtUpdate(int code, int[] ints, float[] flts, String[] strs) {
        boolean songChanged = false;
        switch (code) {
            case 0:
                String newTitle = firstString(strs);
                onTitle(newTitle);
                songChanged = !newTitle.equals(title);
                title = newTitle;
                break;
            case 51:
                if (StockSources.isSyuMediaUnit()) {
                    onCoverPath(firstString(strs));
                }
                return;
            case 1:
                songChanged = !firstString(strs).equals(artist);
                artist = firstString(strs);
                break;
            case 26:
                songChanged = !firstString(strs).equals(album);
                album = firstString(strs);
                break;
            case 2:
                songChanged = firstInt(ints) != totalMs;
                totalMs = firstInt(ints);
                break;
            case 28:
                positionMs = firstInt(ints);
                break;
            case 13:
                boolean nowPlaying = ints != null && ints.length > 0 && ints[0] == 1;
                if (nowPlaying != btPlaying) {
                    Log.i(TAG, "bt play state " + (nowPlaying ? 1 : 0) + " (channel " + CarStates.mAppID + ")");
                }
                btPlaying = nowPlaying;
                break;
            default:
                return;
        }
        if (btPlaying && CarStates.mAppID == Kind.MEDIA_BT.channel) {
            lastPlayingAtMs = SystemClock.elapsedRealtime();
        }
        if (!StockSources.isBtShown()) {
            return;
        }
        if (songChanged && lastPublished != null) {
            // Not restarted by every code: a phone that keeps changing its texts is still shown
            if (!burstPending) {
                burstPending = true;
                main.postDelayed(burst, BURST_MS);
            }
        } else {
            // The position arrives every second: the widget follows it
            publishUnlessBurst();
        }
    }

    private void publishUnlessBurst() {
        if (!burstPending) {
            publishNow();
        }
    }

    private void publishBurst() {
        burstPending = false;
        if (StockSources.isBtShown()) {
            publishNow();
        }
    }

    /** A title from code 0: a new song, the first since the start, the same one back, or a cleared field. */
    private void onTitle(String newTitle) {
        switch (StockBtCover.titleChange(lastSongTitle, newTitle)) {
            case CLEARED:
                return; // for a moment: the song and its cover stay
            case SAME:
                if (title.trim().isEmpty() && cover == null && StockSources.isSyuMediaUnit()) {
                    // The same song back after a moment without a title: its file, at its own time
                    readCover(coverGeneration);
                }
                return;
            case FIRST:
                // Begun before the launcher started: its file may be of any age
                songChangedElapsedMs = 0;
                break;
            default:
                songChangedElapsedMs = SystemClock.elapsedRealtime();
                break;
        }
        lastSongTitle = newTitle.trim();
        onTitleChanged();
    }

    /** A new song: the cover of the one before is gone, the new one is looked for at the times of StockBtCover. */
    private void onTitleChanged() {
        coverHashBeforeChange = coverHash;
        cover = null;
        final int generation = ++coverGeneration;
        main.removeCallbacksAndMessages(COVER_TOKEN);
        if (!StockSources.isSyuMediaUnit()) {
            return;
        }
        for (long delay : StockBtCover.readDelaysAfterTitleChange()) {
            main.postAtTime(() -> readCover(generation), COVER_TOKEN, android.os.SystemClock.uptimeMillis() + delay);
        }
    }

    private static final Object COVER_TOKEN = new Object();

    /** Code 51: the path of the cover; read at once if there is one. */
    private void onCoverPath(String path) {
        if (!path.equals(coverPath)) {
            coverPath = path;
            if (!path.isEmpty()) {
                Log.i(TAG, "bt cover: code 51 reports " + path);
            }
        }
        if (!path.isEmpty()) {
            readCover(coverGeneration);
        }
    }

    /** Reads the cover file in the background and, if it is this song's, shows it. Main thread. */
    private void readCover(int generation) {
        final String path = coverPath;
        if (path.isEmpty() || generation != coverGeneration) {
            return;
        }
        // On the wall clock of the file's time as it is now (a jump since the change moves it along)
        final long changedAt = StockBtCover.changedAtNow(System.currentTimeMillis(), SystemClock.elapsedRealtime(),
                songChangedElapsedMs);
        final String changedText = changedAt == StockBtCover.UNKNOWN ? "before the start" : String.valueOf(changedAt);
        coverWorker.execute(() -> {
            SyuMediaFiles.Data data = SyuMediaFiles.read(SyuMediaFiles.FAMILY_BT_COVER, path);
            if (data == null) {
                Log.i(TAG, "bt cover " + path + ": modified - song changed " + changedText + " -> missing");
                return;
            }
            int hash = Arrays.hashCode(data.bytes);
            // A way that cannot tell the time of the file: it counts if it is not the picture taken before
            boolean fresh = data.lastModifiedMs > 0
                    ? StockBtCover.isFresh(data.lastModifiedMs, changedAt)
                    : hash != coverHashBeforeChange;
            byte[] png = fresh ? StockCoverLoader.toPng(data.bytes) : null;
            Log.i(TAG, "bt cover " + path + ": modified " + data.lastModifiedMs + " song changed " + changedText
                    + " -> " + (!fresh ? "stale" : png == null ? "unreadable" : "fresh"));
            if (png == null) {
                return;
            }
            main.post(() -> {
                if (generation != coverGeneration || Arrays.equals(png, cover)) {
                    if (generation == coverGeneration) {
                        Log.i(TAG, "bt cover " + path + ": same as shown");
                    }
                    return;
                }
                cover = png;
                coverHash = hash;
                if (StockSources.isBtShown()) {
                    publishUnlessBurst();
                }
            });
        });
    }

    private volatile int coverHashBeforeChange;

    private void publishNow() {
        StockTrack t = buildTrack();
        current = t;
        if (t.playing) {
            lastPlayingAtMs = SystemClock.elapsedRealtime();
        }
        if (t.sameShown(lastPublished) && t.positionMs == lastPublished.positionMs) {
            return;
        }
        boolean trackChanged = !t.sameShown(lastPublished);
        if (!StockSources.publish(t)) {
            return; // the widget's listener is not connected yet; the next second's update retries
        }
        lastPublished = t;
        if (trackChanged) {
            Log.d(TAG, "bt " + t);
        }
    }

    private StockTrack buildTrack() {
        String shownTitle = title.trim().isEmpty() ? app.getString(R.string.car_bt_music) : title.trim();
        String key = "stock-bt:/" + Integer.toHexString(Objects.hash(title, artist, album));
        boolean playing = btPlaying && CarStates.mAppID == Kind.MEDIA_BT.channel;
        return new StockTrack(Kind.MEDIA_BT, key, shownTitle, artist.trim(), album.trim(),
                totalMs, positionMs, playing, false, cover, null);
    }

    private static String firstString(String[] strs) {
        return strs != null && strs.length > 0 && strs[0] != null ? strs[0] : "";
    }

    private static long firstInt(int[] ints) {
        return ints != null && ints.length > 0 ? ints[0] : 0;
    }

    String dump() {
        StockTrack t = current;
        return "MEDIA_BT: phonePlaying=" + btPlaying + " lastPlayingAt=" + lastPlayingAtMs + " "
                + (t != null ? t : "no track");
    }
}
