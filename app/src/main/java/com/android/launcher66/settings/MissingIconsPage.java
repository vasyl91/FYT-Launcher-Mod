package com.android.launcher66.settings;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;

import androidx.preference.PreferenceCategory;

import com.android.launcher66.IconColors;
import com.android.launcher66.IconStyle;
import com.android.launcher66.IconTarget;
import com.android.launcher66.IconThemes;
import com.android.launcher66.R;

import java.util.ArrayList;
import java.util.List;

/**
 * The apps that the chosen icon pack does not have, for "Custom colors for selected apps" (the owner, 2026-12-25; the
 * icons are those of MissingIcons). Each row shows the icon as it will look: a checked app has the user's own pair of
 * colours, the others those of the chosen style. A tap stores the choice at once.
 *
 * <p>The apps are asked for and their icons made on the settings' worker, in the order of their names. The rows come in a
 * few at a time, so a phone full of apps does not keep the page empty, and leaving the page ends the work.
 */
final class MissingIconsPage {
    /** So many icons are made before their rows are added. */
    private static final int BATCH = 8;
    private static final int PICKER_SAMPLES = 3;

    /** @param sample the icon in any two colours, from which every shown one is a tinted copy */
    private record App(String id, Drawable sample, InlineChoice row) {}

    private final Context context;
    private final IconTarget target;
    private final SharedPreferences prefs;
    private final PreferenceCategory list;
    private final Runnable loaded;
    private final List<App> apps = new ArrayList<>();
    private volatile boolean closed;
    /** The colours of the chosen style; there before the first row is. */
    private volatile IconColors style;

    /** @param loaded runs on the main thread once there are icons the colours can be tried on */
    MissingIconsPage(Context context, IconTarget target, SharedPreferences prefs, PreferenceCategory list, Runnable loaded) {
        this.context = context;
        this.target = target;
        this.prefs = prefs;
        this.list = list;
        this.loaded = loaded;
    }

    void load() {
        Context app = context.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        LayoutSettings.catalogs.execute(() -> {
            style = IconThemes.missingStyle(app, target);
            PackageManager pm = app.getPackageManager();
            List<ResolveInfo> all = pm.queryIntentActivities(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
            all.sort(new ResolveInfo.DisplayNameComparator(pm));
            List<ComponentName> ids = new ArrayList<>();
            List<CharSequence> names = new ArrayList<>();
            List<Drawable> samples = new ArrayList<>();
            for (int i = 0; i < all.size() && !closed; i++) {
                ComponentName id = new ComponentName(all.get(i).activityInfo.packageName, all.get(i).activityInfo.name);
                Drawable sample = IconThemes.missingSample(app, id, target);
                if (sample != null) {
                    ids.add(id);
                    names.add(all.get(i).loadLabel(pm));
                    samples.add(sample);
                }
                if (samples.size() == BATCH || i == all.size() - 1) {
                    List<ComponentName> batch = List.copyOf(ids);
                    List<CharSequence> labels = List.copyOf(names);
                    List<Drawable> pictures = List.copyOf(samples);
                    main.post(() -> add(batch, labels, pictures));
                    ids.clear();
                    names.clear();
                    samples.clear();
                }
            }
            main.post(this::finished);
        });
    }

    private void add(List<ComponentName> ids, List<CharSequence> labels, List<Drawable> samples) {
        if (closed || ids.isEmpty()) return;
        boolean first = apps.isEmpty();
        for (int i = 0; i < ids.size(); i++) {
            ComponentName id = ids.get(i);
            String key = id.flattenToShortString();
            InlineChoice row = new InlineChoice(context, labels.get(i), () -> chosen(key), () -> {
                target.ownColors(prefs, id, !chosen(key));
                for (App app : apps) if (app.id.equals(key)) show(app);
            });
            row.setKey(target.missingAppsKey + ":" + key);
            App app = new App(key, samples.get(i), row);
            apps.add(app);
            show(app);
            list.addPreference(row);
        }
        if (first) loaded.run();
    }

    private void finished() {
        if (closed || !apps.isEmpty()) return;
        InlineChoice none = new InlineChoice(context, context.getString(R.string.missing_icons_none), null, () -> { });
        none.setSelectable(false);
        list.addPreference(none);
    }

    private boolean chosen(String id) {
        return target.ownColorApps(prefs).contains(id);
    }

    private void show(App app) {
        // The launcher's own context, as where the icons are shown
        Context home = context.getApplicationContext();
        IconColors colors = chosen(app.id) ? target.missingColors(home, prefs) : style;
        List<Drawable> copy = colors.samples(List.of(app.sample));
        List<Drawable> shown = new ArrayList<>(1);
        for (Drawable icon : copy) shown.add(IconStyle.liveSample(icon, target.shape(prefs)));
        app.row.samples(shown);
    }

    /** The user's own pair is another one now. */
    void recolor() {
        for (App app : apps) if (chosen(app.id)) show(app);
    }

    /** What the colours are tried on in the picker: the checked apps first. */
    List<Drawable> samples() {
        List<Drawable> samples = new ArrayList<>(PICKER_SAMPLES);
        for (boolean checked : new boolean[] {true, false}) {
            for (App app : apps) {
                if (samples.size() < PICKER_SAMPLES && chosen(app.id) == checked) samples.add(app.sample);
            }
        }
        return samples;
    }

    void close() {
        closed = true;
    }
}
