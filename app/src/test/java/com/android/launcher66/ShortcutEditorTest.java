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
@Config(application = TestLauncherApplication.class)
public class ShortcutEditorTest {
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
                com.android.launcher66.settings.Keys.USER_LAYOUT, true).putInt(ThemeAccent.KEY, red).commit();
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
}
