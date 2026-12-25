package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import java.io.File;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceViewHolder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class, shadows = LauncherStrictMode.Screens.class)
public class ShortcutEditorTest {
    @org.junit.Rule public final LauncherStrictMode strictMode = new LauncherStrictMode();

    @Test @Config(shadows = IconThemesTest.TestPack.class)
    public void packSuggestionsAndRowsLoadWhenBoundAndCanBeSelected() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        Intent edit = new Intent(app, ShortcutEditor.class).putExtra("id", 42L)
                .putExtra("component", new ComponentName("example.app", "example.app.Main")).putExtra("title", "Test");
        ActivityController<ShortcutEditor> controller = Robolectric.buildActivity(ShortcutEditor.class, edit).setup();
        try {
            ShortcutEditor host = controller.get();
            org.robolectric.util.ReflectionHelpers.callInstanceMethod(host, "navigate",
                    org.robolectric.util.ReflectionHelpers.ClassParameter.from(String.class, "pack"),
                    org.robolectric.util.ReflectionHelpers.ClassParameter.from(String.class, app.getPackageName()));
            shadowOf(Looper.getMainLooper()).idle();
            IconThemesTest.drainIconLoader();
            ShortcutEditor.Page page = (ShortcutEditor.Page) host.getSupportFragmentManager()
                    .findFragmentById(android.R.id.content);
            PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) page.getListView().getAdapter();
            int found = 0;
            for (int i = 0; i < adapter.getItemCount(); i++) {
                androidx.preference.Preference row = adapter.getItem(i);
                if (!String.valueOf(row.getTitle()).endsWith("mm_settings")) continue;
                PreferenceViewHolder holder = adapter.onCreateViewHolder(page.getListView(), adapter.getItemViewType(i));
                adapter.onBindViewHolder(holder, i);
                android.widget.ImageView picture = (android.widget.ImageView) holder.findViewById(android.R.id.icon);
                IconThemesTest.drainIconLoader();
                // A row that was visible before rebinding can already have its cached picture.
                assertTrue(picture.getDrawable() instanceof android.graphics.drawable.VectorDrawable);
                assertNotSame(row.getIcon(), picture.getDrawable());
                found++;
            }
            assertEquals(2, found);
            adapter.getItem(adapter.getItemCount() - 1).performClick();
            IconThemesTest.drainIconLoader();
            assertNotSame(page, host.getSupportFragmentManager().findFragmentById(android.R.id.content));
        } finally {
            controller.pause().stop().destroy();
        }
    }

    @Test public void shortcutNameSurvivesRebindingThePreferenceRow() {
        Context app = RuntimeEnvironment.getApplication();
        Intent edit = new Intent(app, ShortcutEditor.class).putExtra("id", 42L)
                .putExtra("component", new ComponentName(app, Launcher.class)).putExtra("title", "Maps");
        ActivityController<ShortcutEditor> controller = Robolectric.buildActivity(ShortcutEditor.class, edit).setup();
        try {
            shadowOf(Looper.getMainLooper()).idle();
            ShortcutEditor.Page page = (ShortcutEditor.Page) controller.get().getSupportFragmentManager()
                    .findFragmentById(android.R.id.content);
            PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) page.getListView().getAdapter();
            for (int i = 0; i < adapter.getItemCount(); i++) {
                if (adapter.getItem(i).getLayoutResource() != R.layout.shortcut_name_field) continue;
                PreferenceViewHolder holder = adapter.onCreateViewHolder(page.getListView(), adapter.getItemViewType(i));
                adapter.onBindViewHolder(holder, i);
                EditText name = holder.itemView.findViewById(R.id.shortcut_name);
                assertTrue(name.isFocusable());
                assertEquals("Maps", name.getText().toString());
                name.setText("Navigation");
                PreferenceViewHolder recycled = adapter.onCreateViewHolder(page.getListView(), adapter.getItemViewType(i));
                adapter.onBindViewHolder(recycled, i);
                EditText restored = recycled.itemView.findViewById(R.id.shortcut_name);
                assertEquals("Navigation", restored.getText().toString());
                return;
            }
            fail("Missing shortcut name");
        } finally {
            controller.pause().stop().destroy();
        }
    }

    /**
     * "Notification badges" starts where the rows above it do and is in the colour of "Set global theme color", and
     * "Done" is a button filled with it (the owner, 2026-12-14).
     */
    @Test public void badgesAndDoneFollowTheGlobalThemeColor() {
        Context app = RuntimeEnvironment.getApplication();
        int red = 0xffe53935;
        PreferenceManager.getDefaultSharedPreferences(app).edit().putBoolean(
                com.android.launcher66.settings.Keys.USER_LAYOUT, true).putInt(ThemeAccent.KEY, red).apply();
        Intent edit = new Intent(app, ShortcutEditor.class).putExtra("id", 42L)
                .putExtra("component", new ComponentName(app, Launcher.class)).putExtra("title", "Maps");
        ActivityController<ShortcutEditor> controller = Robolectric.buildActivity(ShortcutEditor.class, edit).setup();
        try {
            shadowOf(Looper.getMainLooper()).idle();
            ShortcutEditor.Page page = (ShortcutEditor.Page) controller.get().getSupportFragmentManager()
                    .findFragmentById(android.R.id.content);
            androidx.recyclerview.widget.RecyclerView list = page.getListView();
            list.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.AT_MOST));
            list.layout(0, 0, 800, list.getMeasuredHeight());
            shadowOf(Looper.getMainLooper()).idle();
            TextView heading = null;
            View done = null;
            for (int i = 0; i < list.getChildCount(); i++) {
                View row = list.getChildAt(i);
                TextView title = row.findViewById(android.R.id.title);
                if (title != null && app.getString(R.string.notification_badges).contentEquals(title.getText())) {
                    heading = title;
                    assertEquals("no room for an icon before the heading", View.GONE,
                            row.findViewById(android.R.id.icon_frame) == null ? View.GONE
                                    : row.findViewById(android.R.id.icon_frame).getVisibility());
                }
                if (row.findViewById(R.id.shortcut_done) != null) done = row.findViewById(R.id.shortcut_done);
            }
            assertNotNull(heading);
            assertEquals(red, heading.getCurrentTextColor());
            assertNotNull(done);
            RippleDrawable ripple = (RippleDrawable) done.getBackground();
            GradientDrawable fill = (GradientDrawable) ripple.getDrawable(0);
            assertEquals(red, fill.getColor().getDefaultColor());
            done.performClick();
            assertTrue(controller.get().isFinishing());
        } finally {
            controller.pause().stop().destroy();
        }
    }

    /** The editor's page, laid out 800 pixels wide, and the row of its buttons. */
    private static View buttons(ActivityController<ShortcutEditor> controller) {
        shadowOf(Looper.getMainLooper()).idle();
        ShortcutEditor.Page page = (ShortcutEditor.Page) controller.get().getSupportFragmentManager()
                .findFragmentById(android.R.id.content);
        androidx.recyclerview.widget.RecyclerView list = page.getListView();
        list.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(4000, View.MeasureSpec.AT_MOST));
        list.layout(0, 0, 800, list.getMeasuredHeight());
        shadowOf(Looper.getMainLooper()).idle();
        for (int i = 0; i < list.getChildCount(); i++) {
            if (list.getChildAt(i).findViewById(R.id.shortcut_default) != null) return list.getChildAt(i);
        }
        throw new AssertionError("no row with Default and Done");
    }

    /** The items' styles are the creator's keys (CreatorKeys): they count only with "Stock layout" off. */
    private static void creatorOn(Context app) {
        PreferenceManager.getDefaultSharedPreferences(app).edit()
                .putBoolean(com.android.launcher66.settings.Keys.USER_LAYOUT, true).apply();
    }

    private static Intent shortcut(Context app) {
        return new Intent(app, ShortcutEditor.class).putExtra("id", 42L)
                .putExtra("component", new ComponentName(app, Launcher.class)).putExtra("title", "Maps");
    }

    /** "Default" stands at the start, away from "Done" at the end (the owner, 2026-12-19), and is off with nothing saved. */
    @Test public void defaultStandsAtTheStartAwayFromDoneAndIsOffWithNothingSaved() {
        Context app = RuntimeEnvironment.getApplication();
        creatorOn(app);
        HomePrefs.of(app).edit().remove("shortcut_style_42_label").remove("shortcut_style_42_mode").apply();
        ActivityController<ShortcutEditor> controller = Robolectric.buildActivity(ShortcutEditor.class, shortcut(app)).setup();
        try {
            View row = buttons(controller);
            View reset = row.findViewById(R.id.shortcut_default);
            View done = row.findViewById(R.id.shortcut_done);
            assertEquals(android.view.Gravity.START, ((android.widget.FrameLayout.LayoutParams) reset.getLayoutParams()).gravity
                    & android.view.Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK);
            assertTrue("Default before Done", reset.getRight() < done.getLeft());
            assertTrue("Default in the left half", reset.getLeft() < row.getWidth() / 2);
            assertTrue("Done in the right half", done.getRight() > row.getWidth() / 2);
            assertEquals(app.getString(R.string.shortcut_default), ((TextView) reset).getText().toString());
            assertFalse(reset.isEnabled());
            reset.performClick();
            shadowOf(Looper.getMainLooper()).idle();
            assertNull(org.robolectric.shadows.ShadowDialog.getLatestDialog());
            assertFalse(controller.get().isFinishing());
        } finally {
            controller.pause().stop().destroy();
        }
    }

    /** "Default" says first what it does; confirmed, it leaves no key of the item and closes the editor. */
    @Test public void defaultAsksFirstThenTakesBackTheSavedNameAndPicture() {
        Context app = RuntimeEnvironment.getApplication();
        creatorOn(app);
        HomePrefs.of(app).edit().putString("shortcut_style_42_label", "Mine")
                .putString("shortcut_style_42_mode", "original").apply();
        ActivityController<ShortcutEditor> controller = Robolectric.buildActivity(ShortcutEditor.class, shortcut(app)).setup();
        try {
            View reset = buttons(controller).findViewById(R.id.shortcut_default);
            assertTrue(reset.isEnabled());
            reset.performClick();
            shadowOf(Looper.getMainLooper()).idle();
            androidx.appcompat.app.AlertDialog dialog =
                    (androidx.appcompat.app.AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog();
            assertNotNull(dialog);
            assertTrue(dialog.isShowing());
            assertEquals(app.getString(R.string.shortcut_default_message),
                    ((TextView) dialog.findViewById(android.R.id.message)).getText().toString());
            assertTrue("nothing changes before the user confirms",
                    HomePrefs.of(app).contains("shortcut_style_42_mode"));
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            assertFalse(HomePrefs.of(app).contains("shortcut_style_42_label"));
            assertFalse(HomePrefs.of(app).contains("shortcut_style_42_mode"));
            assertTrue(controller.get().isFinishing());
        } finally {
            controller.pause().stop().destroy();
        }
    }

    /** Cancel in the dialog changes nothing and keeps the editor open. */
    @Test public void cancellingDefaultKeepsTheSavedStyleAndTheEditor() {
        Context app = RuntimeEnvironment.getApplication();
        creatorOn(app);
        HomePrefs.of(app).edit().putString("shortcut_style_42_label", "Mine")
                .putString("shortcut_style_42_mode", "original").apply();
        ActivityController<ShortcutEditor> controller = Robolectric.buildActivity(ShortcutEditor.class, shortcut(app)).setup();
        try {
            buttons(controller).findViewById(R.id.shortcut_default).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            androidx.appcompat.app.AlertDialog dialog =
                    (androidx.appcompat.app.AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog();
            dialog.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals("Mine", HomePrefs.of(app).getString("shortcut_style_42_label", null));
            assertEquals("original", HomePrefs.of(app).getString("shortcut_style_42_mode", null));
            assertFalse(controller.get().isFinishing());
        } finally {
            controller.pause().stop().destroy();
            HomePrefs.of(app).edit().remove("shortcut_style_42_label").remove("shortcut_style_42_mode").apply();
        }
    }

    /** An app of the drawer: its own keys and its picture's file go, and the editor closes. */
    @Test public void defaultTakesBackADrawerAppsStyleAndItsPicture() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        ComponentName maps = new ComponentName(app, Launcher.class);
        String prefix = ShortcutEditor.key(maps);
        File picture = new File(app.getFilesDir(), "icon-default-test.png");
        // The test's thread is the main thread, which must not write a file (StrictMode).
        Thread writer = new Thread(() -> {
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(picture)) {
                out.write(1);
            } catch (java.io.IOException e) {
                throw new AssertionError(e);
            }
        });
        writer.start();
        writer.join();
        creatorOn(app);
        HomePrefs.of(app).edit().putString(prefix + "label", "Mine")
                .putString(prefix + "mode", "icon-default-test.png").apply();
        Intent edit = new Intent(app, ShortcutEditor.class).putExtra("app", true)
                .putExtra("component", maps).putExtra("title", "Maps");
        ActivityController<ShortcutEditor> controller = Robolectric.buildActivity(ShortcutEditor.class, edit).setup();
        try {
            buttons(controller).findViewById(R.id.shortcut_default).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            androidx.appcompat.app.AlertDialog dialog =
                    (androidx.appcompat.app.AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog();
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            assertFalse(HomePrefs.of(app).contains(prefix + "label"));
            assertFalse(HomePrefs.of(app).contains(prefix + "mode"));
            assertTrue(controller.get().isFinishing());
            java.util.concurrent.CountDownLatch drained = new java.util.concurrent.CountDownLatch(1);
            ShortcutEditor.later(drained::countDown);
            assertTrue(drained.await(5, java.util.concurrent.TimeUnit.SECONDS));
            Boolean[] exists = new Boolean[1];
            Thread check = new Thread(() -> exists[0] = picture.exists());
            check.start();
            check.join();
            assertFalse("the picture's file is deleted", exists[0]);
        } finally {
            controller.pause().stop().destroy();
        }
    }

    /** "Custom colors" (the owner, 2026-12-25): the pair chosen in the picker is this item's look, saved by "Done". */
    @Test @Config(qualifiers = "w1080dp-h2340dp-port-mdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void customColorsAreChosenInThePickerAndSavedAsThePair() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        creatorOn(app);
        ComponentName other = new ComponentName("other.app", "other.app.Main");
        shadowOf(app.getPackageManager()).addActivityIcon(other, new android.graphics.drawable.AdaptiveIconDrawable(
                new android.graphics.drawable.ColorDrawable(0xff206040), new android.graphics.drawable.InsetDrawable(
                new android.graphics.drawable.ColorDrawable(0xffffffff), .36f)));
        Intent edit = new Intent(app, ShortcutEditor.class).putExtra("app", true).putExtra("component", other)
                .putExtra("title", "Other");
        ActivityController<ShortcutEditor> controller = Robolectric.buildActivity(ShortcutEditor.class, edit).setup();
        try {
            ShortcutEditor host = controller.get();
            org.robolectric.util.ReflectionHelpers.callInstanceMethod(host, "navigate",
                    org.robolectric.util.ReflectionHelpers.ClassParameter.from(String.class, "sources"),
                    org.robolectric.util.ReflectionHelpers.ClassParameter.from(String.class, null));
            shadowOf(Looper.getMainLooper()).idle();
            IconThemesTest.drainIconLoader();
            ShortcutEditor.Page page = (ShortcutEditor.Page) host.getSupportFragmentManager()
                    .findFragmentById(android.R.id.content);
            androidx.preference.Preference row = page.findPreference("own_colors");
            assertTrue(row.isEnabled());
            assertNotNull(row.getIcon());
            row.performClick();
            shadowOf(Looper.getMainLooper()).idle();
            IconThemesTest.drainIconLoader();
            com.android.launcher66.settings.IconColorPicker picker = (com.android.launcher66.settings.IconColorPicker)
                    page.getChildFragmentManager().findFragmentByTag(com.android.launcher66.settings.IconColorPicker.TAG);
            android.widget.LinearLayout samples = picker.requireView().findViewById(R.id.icon_pack_samples);
            assertEquals(1, samples.getChildCount());

            IconColors pair = new IconColors(0xff102030, 0xffe0d0c0);
            page.saveIconColors(picker.storeKey(), pair);
            picker.dismiss();
            shadowOf(Looper.getMainLooper()).idle();
            IconThemesTest.drainIconLoader();
            ShortcutEditor.Page first = (ShortcutEditor.Page) host.getSupportFragmentManager()
                    .findFragmentById(android.R.id.content);
            assertNotSame("back on the first page", page, first);
            String key = ShortcutEditor.key(other) + "mode";
            assertFalse("nothing before Done", HomePrefs.of(app).contains(key));
            org.robolectric.util.ReflectionHelpers.callInstanceMethod(host, "save");
            assertEquals(pair.mode(), HomePrefs.of(app).getString(key, ""));
        } finally {
            controller.pause().stop().destroy();
        }
    }
}
