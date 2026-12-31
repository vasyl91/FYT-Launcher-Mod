package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.shadows.ShadowLooper.idleMainLooper;

import android.content.ClipboardManager;
import android.graphics.Color;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.CheckBox;
import android.view.MotionEvent;
import android.os.SystemClock;
import androidx.preference.ListPreference;
import com.android.launcher66.HomeMusicLayout;
import com.android.launcher66.HomeMusicLayout.Part;
import org.robolectric.shadows.ShadowDialog;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.HomePrefs;
import com.android.launcher66.LauncherApplication;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "w1200dp-h800dp-land-mdpi")
public class MusicWidgetFragmentViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();
    private ActivityController<SettingsActivity> controller;

    @After public void close() {
        if (controller != null) controller.pause().stop().destroy();
    }

    private Fragment shown() {
        idleMainLooper();
        return controller.get().getSupportFragmentManager().findFragmentById(android.R.id.content);
    }

    private Fragment back() {
        controller.get().getOnBackPressedDispatcher().onBackPressed();
        return shown();
    }

    private View visibleRow(RecyclerView list, String key) {
        int position = ((PreferenceGroup.PreferencePositionCallback) list.getAdapter())
                .getPreferenceAdapterPosition(key);
        list.scrollToPosition(position);
        idleMainLooper();
        return list.findViewHolderForAdapterPosition(position).itemView;
    }

    private MusicWidgetFragment open() {
        PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication()).edit()
                .putBoolean(Keys.USER_LAYOUT, true).putBoolean(Keys.USER_MUSIC, false)
                .putInt(Keys.MUSIC_SCREEN, 3).apply();
        controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsFragmentFirst first = (SettingsFragmentFirst) shown();
        assertNull(first.findPreference("music_widget_category"));
        assertNull(first.findPreference(Keys.FAVORITE_CACHE));
        assertNull(first.findPreference(Keys.SPOTIFY_CLIENT_ID));
        assertNull(first.findPreference(Keys.OAUTH_FOR_YOUTUBE_REVANCED));
        first.findPreference(Keys.CREATOR_FIRST).performClick();
        SettingsFragmentSecond second = (SettingsFragmentSecond) shown();
        CustomWidgetSwitchPreference row = second.findPreference(Keys.USER_MUSIC);
        assertEquals(second.getString(R.string.music_widget_summary), row.getSummary());
        View item = visibleRow(second.getListView(), Keys.USER_MUSIC);
        TextView summary = item.findViewById(android.R.id.summary);
        assertTrue(summary.isShown());
        assertEquals(row.getSummary(), summary.getText());
        item.performClick();
        assertFalse(row.isChecked());
        assertEquals(3, HomePrefs.of(controller.get()).getInt(Keys.MUSIC_SCREEN, 1));
        return (MusicWidgetFragment) shown();
    }

    @Config(qualifiers = "pl-w400dp-h800dp-port-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test public void longPolishTitlesWrapAndTheSwitchStillTogglesIndependently() {
        MusicWidgetFragment music = open();
        assertEquals("Widget muzyczny", music.getString(R.string.music_widget));
        View youtube = visibleRow(music.getListView(), Keys.OAUTH_FOR_YOUTUBE_REVANCED);
        TextView title = youtube.findViewById(android.R.id.title);
        assertTrue(title.getLineCount() > 1);
        assertEquals(0, title.getLayout().getEllipsisCount(title.getLineCount() - 1));
        SettingsFragmentSecond second = (SettingsFragmentSecond) back();
        View item = visibleRow(second.getListView(), Keys.USER_MUSIC);
        TextView summary = item.findViewById(android.R.id.summary);
        assertTrue(summary.getText().toString().contains("dopasowanie tekstu"));
        assertTrue(summary.getLineCount() > 1);
        assertEquals(0, summary.getLayout().getEllipsisCount(summary.getLineCount() - 1));
        assertEquals(summary.length(), summary.getLayout().getLineEnd(summary.getLineCount() - 1));
        item.findViewById(androidx.preference.R.id.switchWidget).performClick();
        assertSame(second, shown());
        assertTrue(HomePrefs.of(controller.get()).getBoolean(Keys.USER_MUSIC, false));
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test public void opensStandardSectionsAndReturnsThroughTheGuide() {
        MusicWidgetFragment music = open();
        TextView heading = music.requireView().findViewById(R.id.layout_settings_title);
        assertEquals(music.getString(R.string.music_widget), heading.getText());
        assertEquals(Color.WHITE, heading.getCurrentTextColor());
        assertTrue(heading.getTypeface().isBold());
        assertNull(music.findPreference("music_widget_category"));
        PreferenceGroup players = music.findPreference("music_players_category");
        assertEquals(music.getString(R.string.music_players), players.getTitle());
        assertSame(music.getPreferenceScreen(), players.getParent());
        assertEquals(R.layout.preference_separator_within, players.getPreference(1).getLayoutResource());
        assertEquals(R.layout.preference_separator_within, players.getPreference(3).getLayoutResource());
        for (String key : new String[]{"youtube_category", "spotify_category", "music_misc_category"}) {
            PreferenceGroup group = music.findPreference(key);
            assertSame(players, group.getParent());
            assertEquals(androidx.preference.PreferenceCategory.class, group.getClass());
            assertEquals(music.getPreferenceScreen().getPreference(0).getLayoutResource(), group.getLayoutResource());
            assertEquals(players.getLayoutResource(), group.getLayoutResource());
        }
        for (String key : new String[]{Keys.FYT_DATA, Keys.MUSIC_RADIO_PTY, Keys.MUSIC_RADIO_STATION}) {
            assertEquals(LauncherApplication.showsFytOptions(), music.findPreference(key).isVisible());
        }
        music.findPreference(Keys.SPOTIFY_INSTRUCTION).performClick();
        assertTrue(shown() instanceof SpotifyGuide);
        assertSame(music, back());
        assertTrue(back() instanceof SettingsFragmentSecond);
    }

    @Test public void stockKeepsOnlyYouTubeSpotifyAndOtherAndPreservesTheEntireEditorForTheReturn() {
        MusicWidgetFragment music = open();
        HomePrefs home = HomePrefs.of(controller.get());
        music.findPreference(Keys.MUSIC_ONLY_KNOWN_TEXT).performClick();
        LinearLayout checks = music.requireView().findViewById(R.id.home_date_checks);
        checks.getChildAt(Part.COVER.ordinal()).performClick();
        PreferenceGroup margins = (PreferenceGroup) music.getPreferenceScreen().getPreference(0);
        margins.getPreference(3).performClick();
        String layout = home.getString(Keys.HOME_MUSIC_LAYOUT, null);
        assertFalse(new HomeMusicLayout(layout).shown(Part.COVER));
        home.edit().putString(Keys.HOME_MUSIC_LINE_MODE, "artist_title")
                .putString(Keys.HOME_MUSIC_CLICK, "none").putString(Keys.HOME_MUSIC_LONG_CLICK, "last")
                .putBoolean(Keys.HOME_MUSIC_FIT_TITLE, false).putBoolean(Keys.HOME_MUSIC_FIT_ARTIST, false)
                .putBoolean(Keys.FYT_DATA, true).putBoolean(Keys.MUSIC_RADIO_PTY, true)
                .putBoolean(Keys.YOUTUBE_REVANCED_KIDS, true).putString(Keys.SPOTIFY_CLIENT_ID, "client").apply();
        assertTrue(back() instanceof SettingsFragmentSecond);
        SettingsFragmentFirst first = (SettingsFragmentFirst) back();
        home.edit().putInt(Keys.HOME_MUSIC_OUTER_X, 3).putInt(Keys.HOME_MUSIC_OUTER_Y, 5)
                .putBoolean(Keys.HOME_MUSIC_SPLIT_MARGINS, true)
                .putInt(Keys.HOME_MUSIC_OUTER_LEFT, 1).putInt(Keys.HOME_MUSIC_OUTER_RIGHT, 2)
                .putInt(Keys.HOME_MUSIC_OUTER_TOP, 3).putInt(Keys.HOME_MUSIC_OUTER_BOTTOM, 4)
                .putInt(Keys.HOME_MUSIC_INNER, 7).apply();
        first.findPreference(Keys.USER_LAYOUT).performClick();
        idleMainLooper();
        assertFalse(home.creatorOn());
        assertTrue(home.getBoolean(Keys.MUSIC_ONLY_KNOWN_TEXT, false));
        assertTrue(home.getBoolean(Keys.FYT_DATA, false));
        assertTrue(home.getBoolean(Keys.MUSIC_RADIO_PTY, false));
        assertTrue(home.getBoolean(Keys.YOUTUBE_REVANCED_KIDS, false));
        assertEquals("client", home.getString(Keys.SPOTIFY_CLIENT_ID, ""));
        assertTrue(home.getBoolean(Keys.USER_MUSIC, true));
        assertEquals(1, home.getInt(Keys.MUSIC_SCREEN, 1));
        assertNull(home.getString(Keys.HOME_MUSIC_LAYOUT, null));
        assertEquals(0, home.getInt(Keys.HOME_MUSIC_OUTER_X, 0));
        assertEquals(0, home.getInt(Keys.HOME_MUSIC_OUTER_Y, 0));
        assertEquals(0, home.getInt(Keys.HOME_MUSIC_INNER, 0));
        assertFalse(home.getBoolean(Keys.HOME_MUSIC_SPLIT_MARGINS, false));
        for (String key : new String[]{Keys.HOME_MUSIC_OUTER_LEFT, Keys.HOME_MUSIC_OUTER_RIGHT,
                Keys.HOME_MUSIC_OUTER_TOP, Keys.HOME_MUSIC_OUTER_BOTTOM}) assertFalse(home.contains(key));
        assertEquals("two", HomeMusicLayout.lines(home).value);
        assertNull(home.getString(Keys.HOME_MUSIC_CLICK, null));
        assertNull(home.getString(Keys.HOME_MUSIC_LONG_CLICK, null));
        assertTrue(home.getBoolean(Keys.HOME_MUSIC_FIT_TITLE, true));
        assertTrue(home.getBoolean(Keys.HOME_MUSIC_FIT_ARTIST, true));
        first.findPreference(Keys.USER_LAYOUT).performClick();
        assertEquals(layout, home.getString(Keys.HOME_MUSIC_LAYOUT, null));
        assertEquals(3, home.getInt(Keys.HOME_MUSIC_OUTER_X, 0));
        assertEquals(5, home.getInt(Keys.HOME_MUSIC_OUTER_Y, 0));
        assertEquals(7, home.getInt(Keys.HOME_MUSIC_INNER, 0));
        assertTrue(home.getBoolean(Keys.HOME_MUSIC_SPLIT_MARGINS, false));
        assertEquals(1, home.getInt(Keys.HOME_MUSIC_OUTER_LEFT, 0));
        assertEquals(2, home.getInt(Keys.HOME_MUSIC_OUTER_RIGHT, 0));
        assertEquals(3, home.getInt(Keys.HOME_MUSIC_OUTER_TOP, 0));
        assertEquals(4, home.getInt(Keys.HOME_MUSIC_OUTER_BOTTOM, 0));
        assertEquals("artist_title", HomeMusicLayout.lines(home).value);
        assertEquals("none", home.getString(Keys.HOME_MUSIC_CLICK, null));
        assertEquals("last", home.getString(Keys.HOME_MUSIC_LONG_CLICK, null));
        assertFalse(home.getBoolean(Keys.HOME_MUSIC_FIT_TITLE, true));
        assertFalse(home.getBoolean(Keys.HOME_MUSIC_FIT_ARTIST, true));
        assertFalse(home.getBoolean(Keys.USER_MUSIC, true));
        assertEquals(3, home.getInt(Keys.MUSIC_SCREEN, 1));
    }

    @Test public void cachePickerAndCopyActionsWorkOnTheSubpage() {
        MusicWidgetFragment music = open();
        music.findPreference(Keys.FAVORITE_CACHE).performClick();
        idleMainLooper();
        AppListCacheDialogFragment cache = (AppListCacheDialogFragment) music.getChildFragmentManager()
                .findFragmentByTag(AppListCacheDialogFragment.TAG);
        assertTrue(cache.requireDialog().isShowing());
        cache.dismiss();
        idleMainLooper();
        ClipboardManager clipboard = music.requireContext().getSystemService(ClipboardManager.class);
        music.findPreference(Keys.COPY_PATCH_URL).performClick();
        assertTrue(clipboard.getPrimaryClip().getItemAt(0).getText().toString().endsWith("/patches-bundle.json"));
        music.findPreference(Keys.SPOTIFY_COPY_URI).performClick();
        assertEquals("launcher66://spotify-callback", clipboard.getPrimaryClip().getItemAt(0).getText());
    }

    private AlertDialog editor() {
        MusicWidgetFragment.ClientIdDialog dialog = (MusicWidgetFragment.ClientIdDialog)
                shown().getChildFragmentManager().findFragmentByTag(Keys.SPOTIFY_CLIENT_ID);
        return (AlertDialog) dialog.requireDialog();
    }

    @Test public void clientIdSurvivesRotationAndUpdatesBothSummaries() {
        open().findPreference(Keys.SPOTIFY_CLIENT_ID).performClick();
        EditText field = editor().findViewById(android.R.id.edit);
        field.setText("1234abcdefgh5678");
        RuntimeEnvironment.setQualifiers("w800dp-h1200dp-port-mdpi");
        controller.recreate();
        AlertDialog restored = editor();
        assertEquals("1234abcdefgh5678", ((EditText) restored.findViewById(android.R.id.edit)).getText().toString());
        restored.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        MusicWidgetFragment music = (MusicWidgetFragment) shown();
        Preference id = music.findPreference(Keys.SPOTIFY_CLIENT_ID);
        assertEquals("1234…5678", id.getSummary());
        assertEquals(music.getString(R.string.spotify_state_not_logged_in),
                music.findPreference(Keys.OAUTH_FOR_SPOTIFY).getSummary());
    }

    @Test public void homeEditorComesBeforeSharedPlaybackAndResetsOnlyTheHomeWidget() {
        MusicWidgetFragment music = open();
        HomePrefs prefs = HomePrefs.of(controller.get());
        prefs.edit().putString(Keys.WIDGET_BAR_LINE_MODE, "artist_title")
                .putBoolean(Keys.MUSIC_ONLY_KNOWN_TEXT, true).apply();
        PreferenceGroup screen = music.getPreferenceScreen();
        PreferenceGroup margins = (PreferenceGroup) screen.getPreference(0);
        assertEquals(R.layout.home_date_fit, margins.getPreference(3).getLayoutResource());
        assertEquals(R.layout.preference_separator_within, screen.getPreference(1).getLayoutResource());
        ListPreference arrangement = music.findPreference(Keys.HOME_MUSIC_LINE_MODE);
        assertSame(screen.getPreference(2), arrangement.getParent());
        assertEquals(4, arrangement.getEntries().length);
        assertEquals("two", arrangement.getValue());
        assertNull(music.findPreference(Keys.HOME_DATE_FORMAT));
        assertSame(screen.getPreference(3), music.findPreference(Keys.HOME_MUSIC_CLICK).getParent());
        assertSame(screen.getPreference(4), music.findPreference(Keys.HOME_MUSIC_FIT_ARTIST).getParent());
        assertEquals(R.layout.preference_separator_within, screen.getPreference(5).getLayoutResource());
        assertEquals(R.layout.bar_order_footer, screen.getPreference(6).getLayoutResource());
        assertEquals(R.layout.preference_separator, screen.getPreference(7).getLayoutResource());
        assertSame(screen.getPreference(8), music.findPreference("music_players_category"));

        HomeMusicPreview preview = music.requireView().findViewById(R.id.home_music_preview);
        TextView title = preview.findViewById(R.id.tv_musicName);
        TextView artist = preview.findViewById(R.id.tv_artist);
        assertTrue(title.getTop() < artist.getTop());
        arrangement.setValue("two_artist_first");
        idleMainLooper();
        assertTrue(title.getTop() > artist.getTop());
        arrangement.setValue("artist_title");
        idleMainLooper();
        assertEquals(View.GONE, artist.getVisibility());
        assertEquals("Artist – Song", title.getText().toString());
        assertFalse(music.findPreference(Keys.HOME_MUSIC_FIT_ARTIST).isVisible());
        assertEquals("Title and artist", music.findPreference(Keys.HOME_MUSIC_FIT_TITLE).getTitle());
        arrangement.setValue("title_artist");
        music.findPreference(Keys.HOME_MUSIC_SPLIT_MARGINS).performClick();
        music.findPreference(Keys.HOME_MUSIC_FIT_TITLE).performClick();
        LinearLayout checks = music.requireView().findViewById(R.id.home_date_checks);
        checks.getChildAt(Part.COVER.ordinal()).performClick();
        margins.getPreference(3).performClick();
        idleMainLooper();
        assertEquals("Song – Artist", title.getText().toString());
        assertEquals(View.GONE, preview.findViewById(R.id.iv_album_bg).getVisibility());
        assertFalse(prefs.getBoolean(Keys.HOME_MUSIC_FIT_TITLE, true));
        assertTrue(prefs.contains(Keys.HOME_MUSIC_LAYOUT));
        TextView restore = music.requireView().findViewById(R.id.bar_order_default);
        assertEquals("RESTORE DEFAULT", restore.getText().toString());
        restore.performClick();
        idleMainLooper();
        AlertDialog confirm = (AlertDialog) ShadowDialog.getLatestDialog();
        confirm.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idleMainLooper();
        assertEquals("two", arrangement.getValue());
        assertTrue(((CheckBox) checks.getChildAt(Part.COVER.ordinal())).isChecked());
        assertFalse(prefs.contains(Keys.HOME_MUSIC_LAYOUT));
        assertFalse(prefs.contains(Keys.HOME_MUSIC_LINE_MODE));
        assertFalse(prefs.contains(Keys.HOME_MUSIC_FIT_TITLE));
        assertFalse(prefs.contains(Keys.HOME_MUSIC_SPLIT_MARGINS));
        assertFalse(prefs.contains(Keys.HOME_MUSIC_OUTER_LEFT));
        assertTrue(music.findPreference(Keys.HOME_MUSIC_FIT_ARTIST).isVisible());
        assertEquals("artist_title", prefs.getString(Keys.WIDGET_BAR_LINE_MODE, null));
        assertTrue(prefs.getBoolean(Keys.MUSIC_ONLY_KNOWN_TEXT, false));
    }

    @Test public void discardRestoresTheEntryValuesAfterResetGuideAndRotationButKeepsPlayers() {
        HomeMusicLayout saved = new HomeMusicLayout(null);
        saved.show(Part.COVER, false);
        saved.fit(3, 4, 2);
        HomePrefs prefs = HomePrefs.of(RuntimeEnvironment.getApplication());
        prefs.edit().putBoolean(Keys.USER_LAYOUT, true)
                .putString(Keys.HOME_MUSIC_LAYOUT, saved.encode())
                .putInt(Keys.HOME_MUSIC_OUTER_X, 3).putInt(Keys.HOME_MUSIC_OUTER_Y, 4)
                .putInt(Keys.HOME_MUSIC_INNER, 2)
                .putBoolean(Keys.HOME_MUSIC_FIT_TITLE, false)
                .putBoolean(Keys.HOME_MUSIC_FIT_ARTIST, false)
                .putString(Keys.HOME_MUSIC_LINE_MODE, "two_artist_first")
                .putString(Keys.HOME_MUSIC_CLICK, "app:test.player")
                .putString(Keys.HOME_MUSIC_LONG_CLICK, "none").apply();
        MusicWidgetFragment music = open();
        music.requireView().findViewById(R.id.bar_order_default).performClick();
        idleMainLooper();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idleMainLooper();
        assertFalse(prefs.contains(Keys.HOME_MUSIC_LAYOUT));
        assertTrue(prefs.getBoolean(Keys.HOME_MUSIC_FIT_TITLE, true));
        music.findPreference(Keys.MUSIC_ONLY_KNOWN_TEXT).performClick();
        prefs.edit().putBoolean(Keys.YOUTUBE_REVANCED_KIDS, true)
                .putString(Keys.SPOTIFY_CLIENT_ID, "player").apply();
        music.findPreference(Keys.SPOTIFY_INSTRUCTION).performClick();
        assertTrue(shown() instanceof SpotifyGuide);
        assertSame(music, back());
        ((ListPreference) music.findPreference(Keys.HOME_MUSIC_LINE_MODE)).setValue("title_artist");
        step(visibleRow(music.getListView(), Keys.HOME_MUSIC_INNER).findViewById(R.id.grid_value_bar));
        controller.recreate();
        music = (MusicWidgetFragment) shown();
        assertSame(music, back());
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        assertTrue(shown() instanceof SettingsFragmentSecond);
        assertEquals(saved.encode(), prefs.getString(Keys.HOME_MUSIC_LAYOUT, null));
        assertEquals(3, prefs.getInt(Keys.HOME_MUSIC_OUTER_X, 0));
        assertEquals(4, prefs.getInt(Keys.HOME_MUSIC_OUTER_Y, 0));
        assertEquals(2, prefs.getInt(Keys.HOME_MUSIC_INNER, 0));
        assertFalse(prefs.getBoolean(Keys.HOME_MUSIC_FIT_TITLE, true));
        assertFalse(prefs.getBoolean(Keys.HOME_MUSIC_FIT_ARTIST, true));
        assertEquals("two_artist_first", prefs.getString(Keys.HOME_MUSIC_LINE_MODE, null));
        assertEquals("app:test.player", prefs.getString(Keys.HOME_MUSIC_CLICK, null));
        assertEquals("none", prefs.getString(Keys.HOME_MUSIC_LONG_CLICK, null));
        assertTrue(prefs.getBoolean(Keys.YOUTUBE_REVANCED_KIDS, false));
        assertTrue(prefs.getBoolean(Keys.MUSIC_ONLY_KNOWN_TEXT, false));
        assertEquals("player", prefs.getString(Keys.SPOTIFY_CLIENT_ID, null));
    }

    @Test public void discardClearsMusicSlidersWithoutChangingDateOrPlayback() {
        MusicWidgetFragment music = open();
        HomePrefs prefs = HomePrefs.of(controller.get());
        prefs.edit().putInt(Keys.HOME_DATE_OUTER_LEFT, 5).putString(Keys.SPOTIFY_CLIENT_ID, "player").apply();
        music.findPreference(Keys.HOME_MUSIC_FIT_TITLE).performClick();
        music.findPreference(Keys.HOME_MUSIC_FIT_ARTIST).performClick();
        assertFalse(prefs.getBoolean(Keys.HOME_MUSIC_FIT_TITLE, true));
        assertFalse(prefs.getBoolean(Keys.HOME_MUSIC_FIT_ARTIST, true));
        androidx.preference.SwitchPreferenceCompat split = music.findPreference(Keys.HOME_MUSIC_SPLIT_MARGINS);
        assertFalse(split.isChecked());
        split.performClick();
        idleMainLooper();
        View row = visibleRow(music.getListView(), Keys.HOME_MUSIC_OUTER_X);
        for (int id : new int[]{R.id.home_date_first_slider, R.id.home_date_second_slider,
                R.id.home_date_third_slider, R.id.home_date_fourth_slider}) {
            GridValueBar bar = row.findViewById(id).findViewById(R.id.grid_value_bar);
            assertTrue(bar.isShown());
            step(bar);
        }
        step(visibleRow(music.getListView(), Keys.HOME_MUSIC_INNER).findViewById(R.id.grid_value_bar));
        idleMainLooper();
        String[] keys = {Keys.HOME_MUSIC_OUTER_LEFT, Keys.HOME_MUSIC_OUTER_RIGHT, Keys.HOME_MUSIC_OUTER_TOP,
                Keys.HOME_MUSIC_OUTER_BOTTOM, Keys.HOME_MUSIC_INNER};
        for (String key : keys) assertEquals(key, 1, prefs.getInt(key, 0));
        assertSame(music, back());
        AlertDialog confirm = (AlertDialog) ShadowDialog.getLatestDialog();
        assertEquals(music.getString(R.string.home_music_warning),
                ((TextView) confirm.findViewById(android.R.id.message)).getText().toString());
        confirm.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        assertTrue(shown() instanceof SettingsFragmentSecond);
        for (String key : keys) assertEquals(key, 0, prefs.getInt(key, 0));
        assertFalse(prefs.contains(Keys.HOME_MUSIC_SPLIT_MARGINS));
        assertFalse(prefs.contains(Keys.HOME_MUSIC_FIT_TITLE));
        assertFalse(prefs.contains(Keys.HOME_MUSIC_FIT_ARTIST));
        assertEquals(5, prefs.getInt(Keys.HOME_DATE_OUTER_LEFT, 0));
        assertEquals("player", prefs.getString(Keys.SPOTIFY_CLIENT_ID, null));
    }

    private void step(GridValueBar bar) {
        bar.onKeyDown(android.view.KeyEvent.KEYCODE_DPAD_RIGHT,
                new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DPAD_RIGHT));
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void draggingTheSliderEditsItsBoxAndBackCanFitTheConflict() {
        MusicWidgetFragment music = open();
        HomePrefs prefs = HomePrefs.of(controller.get());
        HomeMusicPreview preview = music.requireView().findViewById(R.id.home_music_preview);
        long now = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action,
                    preview.getWidth() * .5f, preview.getHeight() * (action == MotionEvent.ACTION_DOWN ? .705f : .52f), 0);
            preview.dispatchTouchEvent(event);
            event.recycle();
            idleMainLooper();
        }
        TextView title = preview.findViewById(R.id.tv_musicName);
        assertEquals(Color.BLACK, title.getCurrentTextColor());
        assertEquals(Color.RED, ((android.graphics.drawable.ColorDrawable) title.getBackground()).getColor());
        android.graphics.Bitmap image = android.graphics.Bitmap.createBitmap(preview.getWidth(), preview.getHeight(),
                android.graphics.Bitmap.Config.ARGB_8888);
        preview.draw(new android.graphics.Canvas(image));
        assertEquals(Color.RED, image.getPixel(12, Math.round(preview.getHeight() * .52f)));
        assertSame(music, back());
        assertFalse(prefs.contains(Keys.HOME_MUSIC_LAYOUT));
        AlertDialog confirm = (AlertDialog) ShadowDialog.getLatestDialog();
        confirm.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
        assertTrue(shown() instanceof SettingsFragmentSecond);
        assertTrue(prefs.contains(Keys.HOME_MUSIC_LAYOUT));
        assertTrue(new HomeMusicLayout(prefs.getString(Keys.HOME_MUSIC_LAYOUT, null)).valid(0, 0, 0));
    }

    @Test public void theStationRowTurnsOnFirstAndThenOpensTheOrder() {
        MusicWidgetFragment music = open();
        HomePrefs home = HomePrefs.of(controller.get());
        SwitchDialogPreference row = music.findPreference(Keys.MUSIC_RADIO_STATION);
        assertFalse("off until it is asked for", row.isChecked());
        assertEquals(music.getString(R.string.music_radio_station_summary), row.getSummary());
        row.performClick();
        idleMainLooper();
        assertTrue(home.getBoolean(Keys.MUSIC_RADIO_STATION, false));
        assertNull("the first tap only turns it on", music.dialog);
        assertEquals("Track details - Station name", row.getSummaryOn());

        row.performClick();
        idleMainLooper();
        assertTrue(row.isChecked());
        AlertDialog order = music.dialog;
        assertTrue(order.isShowing());
        assertEquals(3, order.getListView().getCount());
        assertEquals("Station name - Track details", order.getListView().getItemAtPosition(1));
        assertEquals(0, order.getListView().getCheckedItemPosition());
        order.getListView().performItemClick(null, 2, 2);
        idleMainLooper();
        assertFalse(order.isShowing());
        assertEquals("brackets", home.getString(Keys.MUSIC_RADIO_STATION_PLACE, null));
        assertEquals("Track details (Station name)", row.getSummaryOn());
    }
}
