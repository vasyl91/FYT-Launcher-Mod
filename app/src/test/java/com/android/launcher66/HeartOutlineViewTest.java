package com.android.launcher66;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;

import androidx.core.content.ContextCompat;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * The music widget's heart in the buttons' colour (HeartTint, the owner, 2026-12-03): a liked heart's outline takes
 * the colour and its red inside does not; a heart not liked is tinted whole, as before.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class HeartOutlineViewTest {

    private static final int GREEN = 0xFF00FF00;

    private static View button(int drawable) {
        Context context = RuntimeEnvironment.getApplication();
        View button = new View(context);
        button.setBackground(ContextCompat.getDrawable(context, drawable));
        return button;
    }

    @Test
    public void aLikedHeartsOutlineTakesTheColourAndItsInsideStaysRed() {
        View button = button(R.drawable.music_favorite_p);
        LauncherMusicWidget.tintHeart(button, true, GREEN);
        assertNull("the view's tint would colour the inside too", button.getBackgroundTintList());
        LayerDrawable heart = (LayerDrawable) button.getBackground();
        Drawable outline = heart.findDrawableByLayerId(R.id.heart_outline);
        Drawable fill = heart.findDrawableByLayerId(R.id.heart_fill);
        assertNotNull(outline);
        assertNotNull(fill);
        assertEquals(new PorterDuffColorFilter(GREEN, PorterDuff.Mode.SRC_IN), outline.getColorFilter());
        assertNull(fill.getColorFilter());

        // The colour set back to none: the outline's own white again
        LauncherMusicWidget.tintHeart(button, true, ViewTint.NONE);
        assertNull(outline.getColorFilter());
    }

    @Test
    public void theOutlineOfOneButtonIsNotColouredOnAnother() {
        View bar = button(R.drawable.music_favorite_p);
        View widget = button(R.drawable.music_favorite_p);
        LauncherMusicWidget.tintHeart(bar, true, GREEN);
        LauncherMusicWidget.tintHeart(widget, true, ViewTint.NONE);
        assertNull(((LayerDrawable) widget.getBackground()).findDrawableByLayerId(R.id.heart_outline).getColorFilter());
        assertNotNull(((LayerDrawable) bar.getBackground()).findDrawableByLayerId(R.id.heart_outline).getColorFilter());
        assertNull(((LayerDrawable) button(R.drawable.music_favorite_p).getBackground())
                .findDrawableByLayerId(R.id.heart_outline).getColorFilter());
    }

    @Test
    public void aHeartNotLikedIsTintedWhole() {
        View button = button(R.drawable.btn_ic_favorite);
        LauncherMusicWidget.tintHeart(button, false, GREEN);
        assertNotNull(button.getBackgroundTintList());
        assertEquals(GREEN, button.getBackgroundTintList().getDefaultColor());
        assertFalse("a selector, no layer", ViewTint.tintBackgroundLayer(button, R.id.heart_outline, GREEN));
        assertTrue(ViewTint.tintBackgroundLayer(button(R.drawable.music_favorite_p), R.id.heart_outline, GREEN));
    }
}
