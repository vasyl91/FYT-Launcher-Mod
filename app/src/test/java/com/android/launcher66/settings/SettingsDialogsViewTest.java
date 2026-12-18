package com.android.launcher66.settings;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.widget.BaseAdapter;
import android.widget.CheckedTextView;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceManager;

import com.android.launcher66.AppInfo;
import com.android.launcher66.LauncherStrictMode;
import com.android.launcher66.R;
import com.android.launcher66.TestLauncherApplication;
import com.android.launcher66.ThemeAccent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;

/**
 * A dialog of the settings has the colours of the settings (the owner, 2026-11-20): their dark surface, white
 * text, the settings' blue for the buttons, and a field with white text and a grey hint.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class,
        qualifiers = "w2000dp-h1200dp-land-mdpi")
public class SettingsDialogsViewTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Test
    public void wallpaperResultUsesTheCurrentAccentAndReadableText() {
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity activity = controller.get();
        PreferenceManager.getDefaultSharedPreferences(activity).edit()
                .putBoolean(Keys.USER_LAYOUT, true).putInt(ThemeAccent.KEY, Color.WHITE).apply();
        SettingsDialogs.showToast(activity.getApplicationContext(), "Wallpaper saved");
        View toast = ShadowToast.getLatestToast().getView();
        assertEquals(Color.WHITE, ((GradientDrawable) toast.getBackground()).getColor().getDefaultColor());
        assertEquals(Color.BLACK, ((TextView) toast.findViewById(R.id.toast_text)).getCurrentTextColor());
        controller.pause().stop().destroy();
    }

    @Test
    public void appSelectionsUseTheAccentAndClearItOnRecycledTiles() {
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        GridView grid = new GridView(controller.get());
        ArrayList<AppInfo> apps = new ArrayList<>();
        for (String id : new String[]{"maps", "music"}) {
            AppInfo app = ReflectionHelpers.callConstructor(AppInfo.class);
            app.intent = new Intent().setPackage(id);
            apps.add(app);
        }
        Set<String> selected = Collections.singleton("maps");
        for (boolean custom : new boolean[]{true, false}) {
            PreferenceManager.getDefaultSharedPreferences(controller.get()).edit()
                    .putBoolean(Keys.USER_LAYOUT, custom).putInt(ThemeAccent.KEY, 0xff52a893).apply();
            for (BaseAdapter adapter : new BaseAdapter[]{
                    new AppListStatsDialogFragment.AppSelectAdapter(apps, selected),
                    new AppListPipDialogFragment.AppSelectAdapter(apps, selected),
                    new AppListCacheDialogFragment.AppSelectAdapter(apps, selected),
                    new AppListAutostartDialogFragment.AppSelectAdapter(apps, Collections.singletonList("maps"))}) {
                View tile = adapter.getView(0, null, grid);
                assertEquals(ThemeAccent.withAlpha(custom ? 0xff52a893 : ThemeAccent.DEFAULT, 90),
                        ((ColorDrawable) tile.getBackground()).getColor());
                tile = adapter.getView(1, tile, grid);
                assertEquals(Color.TRANSPARENT, ((ColorDrawable) tile.getBackground()).getColor());
            }
        }
        controller.pause().stop().destroy();
    }

    @Test
    public void choiceMarksKeepTheAccentAtBothEndsOfALongList() {
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity activity = controller.get();
        int accent = 0xff52a893;
        PreferenceManager.getDefaultSharedPreferences(activity).edit()
                .putBoolean(Keys.USER_LAYOUT, true).putInt(ThemeAccent.KEY, accent).apply();
        String[] items = new String[100];
        for (int i = 0; i < items.length; i++) items[i] = "Item " + i;
        AlertDialog dialog = SettingsDialogs.builder(activity).setSingleChoiceItems(items, 0, null).show();
        ListView list = dialog.getListView();
        for (int index : new int[]{0, items.length - 1}) {
            list.setItemChecked(index, true);
            list.setSelection(index);
            shadowOf(Looper.getMainLooper()).idle();
            CheckedTextView item = (CheckedTextView) list.getChildAt(index - list.getFirstVisiblePosition());
            assertEquals(items[index], item.getText().toString());
            assertEquals(accent, item.getCheckMarkTintList().getColorForState(item.getDrawableState(), 0));
        }
        dialog.dismiss();
        controller.pause().stop().destroy();
    }

    @Test
    public void aDialogOfTheSettingsIsDarkWithWhiteTextAndBlueButtons() {
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity activity = controller.get();
        AlertDialog dialog = SettingsDialogs.builder(activity)
                .setTitle("Margins")
                .setMessage("The margin of the elements")
                .setPositiveButton(android.R.string.ok, null)
                .create();
        dialog.show();
        shadowOf(Looper.getMainLooper()).idle();

        TypedValue surface = new TypedValue();
        dialog.getContext().getTheme().resolveAttribute(android.R.attr.colorBackgroundFloating, surface, true);
        assertEquals(ContextCompat.getColor(activity, R.color.dark_surface), surface.data);

        TextView message = dialog.findViewById(android.R.id.message);
        assertEquals(ContextCompat.getColor(activity, R.color.white), message.getCurrentTextColor());
        assertEquals(ContextCompat.getColor(activity, R.color.colorAccent),
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).getCurrentTextColor());

        EditText field = new EditText(activity);
        SettingsDialogs.styleField(field);
        assertEquals(ContextCompat.getColor(activity, R.color.white), field.getCurrentTextColor());
        assertEquals(ContextCompat.getColor(activity, R.color.gray_medium), field.getCurrentHintTextColor());

        dialog.dismiss();
        controller.pause().stop().destroy();
    }
}
