package com.android.launcher66.settings;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.launcher66.AccentPainter;
import com.android.launcher66.AppSearchBar;
import com.android.launcher66.GestureChoice;
import com.android.launcher66.R;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * "Shortcuts": the apps that have some, with their number, and under the open app its shortcuts ({@link ShortcutTree}). The
 * search is that of "Apps", for the names of the apps and of the shortcuts.
 *
 * <p>The rules: the list is read when the page is shown for the first time, off the UI thread ({@link ShortcutCatalog}), and
 * the icons of an app's shortcuts when these are to be seen: they are put into the rows that are there, as an update of the
 * list would end the movement with which it opens (GestureRowsAnimator). The app of the current choice stands out and is
 * open at first. While this is not the default launcher the system hides what the apps publish, and a line says so.
 */
final class GestureShortcutsPage extends RecyclerView.Adapter<GestureAppRow> {

    private static final String QUERY = "shortcuts_query";
    private static final String OPEN = "shortcuts_open";
    private static final int APP = 0;
    private static final int SHORTCUT = 1;

    final AppSearchBar search;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Context app;
    private final View waiting;
    private final TextView note;
    private final RecyclerView list;
    private final GestureChoice current;
    private final BiConsumer<ShortcutTree.App, ShortcutTree.Shortcut> chosen;
    private final boolean restored;
    private final Set<ShortcutTree.App> iconsAsked = new HashSet<>();
    private final Map<ShortcutTree.Shortcut, Drawable> icons = new HashMap<>();
    /** Every row made for a shortcut, those that are not on the screen now too. */
    private final List<GestureAppRow> shortcutRows = new ArrayList<>();
    private Map<String, Drawable> appIcons = Map.of();
    private boolean shown;
    private String open;
    private ShortcutTree tree;
    private List<ShortcutTree.Row> rows = List.of();

    GestureShortcutsPage(View page, GestureChoice current, Bundle state,
                         BiConsumer<ShortcutTree.App, ShortcutTree.Shortcut> chosen) {
        this.current = current;
        this.chosen = chosen;
        app = page.getContext().getApplicationContext();
        search = page.findViewById(R.id.gesture_shortcuts_search);
        waiting = page.findViewById(R.id.gesture_shortcuts_wait);
        note = page.findViewById(R.id.gesture_shortcuts_note);
        list = page.findViewById(R.id.gesture_shortcuts);
        AccentPainter.paint(waiting);
        restored = state != null;
        open = restored ? state.getString(OPEN) : current.owner;
        search.applySettingsTheme();
        search.setHint(R.string.search_shortcuts_hint);
        if (restored) search.type(state.getString(QUERY, ""));
        search.setListener(query -> {
            update();
            list.scrollToPosition(0);
        });
        list.setLayoutManager(new LinearLayoutManager(page.getContext()));
        list.setItemAnimator(new GestureRowsAnimator());
        list.setAdapter(this);
    }

    void save(Bundle state) {
        state.putString(QUERY, search.query());
        state.putString(OPEN, tree == null ? open : tree.open());
    }

    /** The page is in front: its list is read, once. */
    void shown() {
        if (shown) return;
        shown = true;
        LayoutSettings.catalogs.execute(() -> {
            ShortcutCatalog.Found found = ShortcutCatalog.read(app);
            main.post(() -> show(found));
        });
    }

    private void show(ShortcutCatalog.Found found) {
        appIcons = found.icons();
        tree = new ShortcutTree(found.apps(), open);
        waiting.setVisibility(View.GONE);
        if (!found.published()) note.setText(R.string.gesture_shortcuts_default_only);
        else if (found.apps().isEmpty()) note.setText(app.getResources().getQuantityString(R.plurals.shortcut_count, 0, 0));
        note.setVisibility(found.published() && !found.apps().isEmpty() ? View.GONE : View.VISIBLE);
        update();
        for (int i = 0; !restored && i < rows.size(); i++) if (rows.get(i).app().pkg.equals(current.owner)) {
            list.scrollToPosition(i);
            return;
        }
    }

    /** The rows after a tap on an app or a change of the search. Those that stay keep their place on the screen. */
    private void update() {
        if (tree == null) return;
        if (list.getItemAnimator() != null) list.getItemAnimator().endAnimations();
        List<ShortcutTree.Row> before = rows;
        tree.search(search.query());
        rows = tree.rows();
        DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return before.size();
            }

            @Override
            public int getNewListSize() {
                return rows.size();
            }

            @Override
            public boolean areItemsTheSame(int old, int now) {
                return before.get(old).app() == rows.get(now).app() && before.get(old).shortcut() == rows.get(now).shortcut();
            }

            @Override
            public boolean areContentsTheSame(int old, int now) {
                return before.get(old).equals(rows.get(now));
            }

            /** The app opens or closes: its arrow turns. */
            @Override
            public Object getChangePayload(int old, int now) {
                return before.get(old).open() != rows.get(now).open() ? Boolean.TRUE : null;
            }
        }).dispatchUpdatesTo(this);
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).shortcut() == null ? APP : SHORTCUT;
    }

    @NonNull
    @Override
    public GestureAppRow onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        GestureAppRow row = new GestureAppRow(parent, type == SHORTCUT);
        if (type == SHORTCUT) shortcutRows.add(row);
        return row;
    }

    @Override
    public void onBindViewHolder(@NonNull GestureAppRow holder, int position) {
        onBindViewHolder(holder, position, List.of());
    }

    @Override
    public void onBindViewHolder(@NonNull GestureAppRow holder, int position, @NonNull List<Object> turns) {
        ShortcutTree.Row row = rows.get(position);
        ShortcutTree.App of = row.app();
        ShortcutTree.Shortcut shortcut = row.shortcut();
        holder.owner = of.pkg;
        holder.shortcut = shortcut;
        if (shortcut == null) {
            holder.icon.setImageDrawable(appIcons.get(of.pkg));
            holder.title.setText(of.name);
            holder.summary(holder.itemView.getResources().getQuantityString(R.plurals.shortcut_count, row.count(), row.count()));
            holder.arrow(row.open(), !turns.isEmpty());
            GestureActionList.mark(holder.app, holder.title, of.pkg.equals(current.owner));
            holder.app.setOnClickListener(view -> {
                tree.toggle(of);
                update();
            });
            return;
        }
        holder.icon.setImageDrawable(icons.get(shortcut));
        holder.title.setText(shortcut.name);
        holder.summary(null);
        GestureActionList.mark(holder.app, holder.title, isCurrent(shortcut));
        holder.app.setOnClickListener(view -> chosen.accept(of, shortcut));
        if (iconsAsked.add(of)) readIcons(of);
    }

    /** The name of a published shortcut can change; its app and its id do not. */
    private boolean isCurrent(ShortcutTree.Shortcut shortcut) {
        return shortcut.choice != null && shortcut.choice.kind == current.kind
                && shortcut.choice.owner.equals(current.owner) && shortcut.choice.target.equals(current.target);
    }

    private void readIcons(ShortcutTree.App of) {
        LayoutSettings.catalogs.execute(() -> {
            Map<ShortcutTree.Shortcut, Drawable> read = ShortcutCatalog.icons(app, of);
            main.post(() -> {
                icons.putAll(read);
                for (GestureAppRow row : shortcutRows) {
                    Drawable icon = row.shortcut == null ? null : read.get(row.shortcut);
                    if (icon != null) row.icon.setImageDrawable(icon);
                }
            });
        });
    }
}
