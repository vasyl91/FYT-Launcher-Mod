package com.android.recycler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.widget.ImageView;
import androidx.preference.PreferenceManager;
import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.settings.Keys;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** "Apply for horizontal/vertical bar" under Icon shape: each bar's icons take the shape only with its switch. */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class BarIconShapeTest {

    private static SharedPreferences prefs() {
        return PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
    }

    @Test public void eachBarFollowsItsOwnSwitch() {
        SharedPreferences p = prefs();
        p.edit().putString("icon_shape", "Teardrop").commit();
        assertNull(BarIconImage.shape(p, true));
        assertNull(BarIconImage.shape(p, false));

        p.edit().putBoolean(Keys.ICON_SHAPE_HORIZONTAL_BAR, true).commit();
        assertEquals("Teardrop", BarIconImage.shape(p, true));
        assertNull(BarIconImage.shape(p, false));

        p.edit().putBoolean(Keys.ICON_SHAPE_VERTICAL_BAR, true).commit();
        assertEquals("Teardrop", BarIconImage.shape(p, false));
    }

    @Test public void theDefaultShapeLeavesTheIconsAsTheyAre() {
        SharedPreferences p = prefs();
        p.edit().putBoolean(Keys.ICON_SHAPE_HORIZONTAL_BAR, true).putString("icon_shape", "Default").commit();
        assertNull(BarIconImage.shape(p, true));
    }

    @Test public void aShapedIconIsANewPictureOfTheSameSizeAndKeptForTheNextBind() {
        Bitmap icon = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
        ImageView view = new ImageView(RuntimeEnvironment.getApplication());

        BarIconImage.show(view, icon, null);
        assertSame(icon, ((BitmapDrawable) view.getDrawable()).getBitmap());

        BarIconImage.show(view, icon, "Round");
        Bitmap shaped = ((BitmapDrawable) view.getDrawable()).getBitmap();
        assertNotSame(icon, shaped);
        assertEquals(48, shaped.getWidth());
        BarIconImage.show(view, icon, "Round");
        assertSame(shaped, ((BitmapDrawable) view.getDrawable()).getBitmap());

        BarIconImage.show(view, null, "Round");
        assertNull(view.getDrawable());
    }
}
