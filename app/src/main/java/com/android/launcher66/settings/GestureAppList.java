package com.android.launcher66.settings;

import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.AppInfo;
import com.android.launcher66.AppSearch;
import com.android.launcher66.GestureChoice;

import java.util.List;
import java.util.function.Consumer;

/**
 * "Apps": the list of "Select apps" ({@link DrawerAppsFragment}) with the icons, for a gesture or the Home button to open one.
 *
 * <p>The rules: every icon has its row, as one app can have several. The apps hidden in the drawer are on the list too: a
 * gesture is a way to open them. The current choice stands out as among the actions.
 */
final class GestureAppList extends RecyclerView.Adapter<GestureAppRow> {

    private final List<AppInfo> apps = DrawerAppsFragment.sortedApps();
    private final GestureChoice current;
    private final Consumer<GestureChoice> chosen;
    private List<AppInfo> shown = apps;

    GestureAppList(GestureChoice current, Consumer<GestureChoice> chosen) {
        this.current = current;
        this.chosen = chosen;
    }

    static GestureChoice choice(AppInfo app) {
        return GestureChoice.app(app.intent.getComponent().flattenToString());
    }

    private static String name(AppInfo app) {
        return app.title.toString();
    }

    /** Where the current choice stands, -1 when it is no app of the list. */
    int position() {
        for (int i = 0; i < shown.size(); i++) if (current.equals(choice(shown.get(i)))) return i;
        return -1;
    }

    @SuppressWarnings("NotifyDataSetChanged")
    void search(String query) {
        shown = AppSearch.filter(apps, GestureAppList::name, query);
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return shown.size();
    }

    @NonNull
    @Override
    public GestureAppRow onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new GestureAppRow(parent, false);
    }

    @Override
    public void onBindViewHolder(@NonNull GestureAppRow row, int position) {
        AppInfo app = shown.get(position);
        GestureChoice choice = choice(app);
        row.letter(name(app), position == 0 ? null : name(shown.get(position - 1)));
        row.icon.setImageBitmap(app.iconBitmap);
        row.title.setText(app.title);
        row.summary(null);
        GestureActionList.mark(row.app, row.title, current.equals(choice));
        row.app.setOnClickListener(view -> chosen.accept(choice));
    }
}
