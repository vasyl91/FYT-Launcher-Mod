package com.android.launcher66;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.widget.EditText;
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
}
