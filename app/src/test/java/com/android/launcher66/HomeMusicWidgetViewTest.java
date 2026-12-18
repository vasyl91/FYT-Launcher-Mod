package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.shadows.ShadowLooper.idleMainLooper;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.android.launcher66.HomeMusicLayout.Part;
import com.android.launcher66.settings.Keys;
import com.android.launcher66.settings.WidgetMetrics;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "en-w1200dp-h800dp-land-mdpi")
public class HomeMusicWidgetViewTest {
    @Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Test public void stockUsesItsOriginalMusicViewAndOnlyTheSharedPlaybackChoices() {
        var host = Robolectric.buildActivity(Activity.class).setup();
        int previousSize = Launcher.textSizeTitle;
        try {
            Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
            // The stock sizer reads the display metrics normally initialized by Launcher.onCreate.
            Launcher.textSizeTitle = WidgetMetrics.compute(1200, 800).textSizeTitle;
            HomePrefs prefs = HomePrefs.of(launcher);
            HomeMusicLayout layout = new HomeMusicLayout(null);
            layout.show(Part.COVER, false);
            prefs.edit().putBoolean(Keys.USER_LAYOUT, false)
                    .putString(Keys.HOME_MUSIC_LAYOUT, layout.encode())
                    .putString(Keys.HOME_MUSIC_LINE_MODE, "artist_title")
                    .putString(Keys.HOME_MUSIC_LONG_CLICK, "edit")
                    .putBoolean(Keys.MUSIC_ONLY_KNOWN_TEXT, true).apply();
            launcher.mPrefs = prefs;
            LauncherMusicWidget player = new LauncherMusicWidget(launcher);
            View page = host.get().getLayoutInflater().inflate(R.layout.custom_layout_one, null);
            ViewGroup stock = page.findViewById(R.id.rl_music);
            ((ViewGroup) stock.getParent()).removeView(stock);
            host.get().addContentView(stock, new ViewGroup.LayoutParams(400, 500));
            player.initMusicWidgetView(stock);
            player.setTrack("Blue", "River");
            idleMainLooper();
            assertFalse(stock instanceof HomeMusicWidget);
            assertFalse(stock.isLongClickable());
            assertEquals(View.VISIBLE, stock.findViewById(R.id.iv_album_bg).getVisibility());
            assertEquals("Blue", player.tvMusicName.getText().toString());
            assertEquals("River", player.tvAritst.getText().toString());
            player.setTrack("Blue", "");
            idleMainLooper();
            assertEquals(View.GONE, player.tvAritst.getVisibility());
        } finally {
            Launcher.textSizeTitle = previousSize;
            host.pause().stop().destroy();
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void actualTrackUsesTheHomeOrderAndRefitsWhenMetadataChanges() {
        var host = Robolectric.buildActivity(Activity.class).setup();
        try {
            Launcher launcher = Robolectric.buildActivity(Launcher.class).get();
            HomePrefs prefs = HomePrefs.of(launcher);
            prefs.edit().putBoolean(Keys.USER_LAYOUT, true)
                    .putString(Keys.WIDGET_BAR_LINE_MODE, "artist_title").apply();
            launcher.mPrefs = prefs;
            LauncherMusicWidget player = new LauncherMusicWidget(launcher);
            View root = host.get().getLayoutInflater().inflate(R.layout.absolute_music, null);
            host.get().addContentView(root, new ViewGroup.LayoutParams(400, 500));
            player.initMusicWidgetView(root);
            player.bindMusicWidgetOnclickListener(root);
            player.setTrack("Blue", "River");
            idleMainLooper();
            TextView title = root.findViewById(R.id.tv_musicName);
            TextView artist = root.findViewById(R.id.tv_artist);
            assertEquals("Blue", title.getText().toString());
            assertEquals("River", artist.getText().toString());
            assertTrue(title.getTop() < artist.getTop());
            assertTrue(root.findViewById(R.id.music_playpause).getWidth() > 0);
            assertTrue(root.findViewById(R.id.music_playpause).hasOnClickListeners());
            float shortSize = title.getTextSize();
            player.setTrack("A very long title that must fit within this box", "River");
            idleMainLooper();
            assertTrue(title.getTextSize() < shortSize);
            prefs.edit().putString(Keys.HOME_MUSIC_LINE_MODE, "two_artist_first")
                    .putBoolean(Keys.HOME_MUSIC_FIT_ARTIST, false).apply();
            idleMainLooper();
            assertTrue(artist.getTop() < title.getTop());
            assertEquals(18f, artist.getTextSize(), .1f);
            player.setTrack("Blue", "River");
            prefs.edit().putString(Keys.HOME_MUSIC_LINE_MODE, "title_artist").apply();
            idleMainLooper();
            assertEquals("Blue – River", title.getText().toString());
            assertEquals(View.GONE, artist.getVisibility());
            prefs.edit().putString(Keys.HOME_MUSIC_LINE_MODE, "artist_title").apply();
            idleMainLooper();
            assertEquals("River – Blue", title.getText().toString());
            HomeMusicLayout layout = new HomeMusicLayout(null);
            layout.show(Part.COVER, false);
            layout.fit(5, 4, 3);
            prefs.edit().putString(Keys.HOME_MUSIC_LAYOUT, layout.encode()).apply();
            idleMainLooper();
            assertEquals(View.GONE, root.findViewById(R.id.iv_album_bg).getVisibility());
            assertEquals(20, title.getLeft());
            assertEquals(20, title.getTop());
            assertEquals(360, title.getWidth());
        } finally {
            host.pause().stop().destroy();
        }
    }
}
