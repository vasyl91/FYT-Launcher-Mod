package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;
import androidx.preference.PreferenceManager;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The launcher's preferences as the home screen reads them: with "Stock layout" on, every key of the layout creator
 * ({@link CreatorKeys}) gives the default the caller passes, whatever is stored (D-85, D-131).
 *
 * <p>The rule (the owner, 2026-12-09: "no setting of the creator may touch the standard screen"): the code of the home
 * screen, its bars, PiPs, widgets, wake and services that draw on it, takes the preferences only here
 * ({@link #of(Context)}), never from PreferenceManager; {@code HomePrefsSitesTest} fails on any other place, but for
 * the screens that edit the settings, which must see what is stored. Until round 36 the gate ({@link CreatorPrefs}) had
 * to be asked at each read, and reads that did not ask let the creator in: an auto-hide left on there hid the stock
 * bar's apps.
 *
 * <p>Everything else is the stored preferences': other keys, {@link #edit()}, {@link #getAll()} (a copy of what is
 * stored, for whoever copies the settings). A listener gets these preferences, gated, in its callback. With the
 * creator on nothing differs from the stored preferences. The stored values are never changed here.
 */
public final class HomePrefs implements SharedPreferences {

    /**
     * The gated listeners by the listener registered. SharedPreferences keeps its listeners weakly, so the gated one
     * must be held as long as the caller's is: a weak key here, and a gated listener that holds the caller's weakly,
     * so that neither keeps the other alive. Shared by every instance: one may register and another unregister.
     */
    private static final Map<OnSharedPreferenceChangeListener, GatedListener> LISTENERS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private final SharedPreferences mPrefs;
    private final CreatorPrefs mCreator;

    private HomePrefs(SharedPreferences prefs) {
        mPrefs = prefs;
        mCreator = CreatorPrefs.of(prefs);
    }

    /** The launcher's default preferences, gated. */
    public static HomePrefs of(Context context) {
        return wrap(PreferenceManager.getDefaultSharedPreferences(context));
    }

    /** These preferences, gated; the same object when they are already. */
    public static HomePrefs wrap(SharedPreferences prefs) {
        return prefs instanceof HomePrefs ? (HomePrefs) prefs : new HomePrefs(prefs);
    }

    /** Whether the creator's settings apply now ("Stock layout" off). */
    public boolean creatorOn() {
        return mCreator.creatorOn();
    }

    @Override
    public Map<String, ?> getAll() {
        return mPrefs.getAll();
    }

    @Nullable
    @Override
    public String getString(String key, @Nullable String defValue) {
        return mCreator.getString(key, defValue);
    }

    @Nullable
    @Override
    public Set<String> getStringSet(String key, @Nullable Set<String> defValues) {
        return mCreator.ignores(key) ? defValues : mPrefs.getStringSet(key, defValues);
    }

    @Override
    public int getInt(String key, int defValue) {
        return mCreator.getInt(key, defValue);
    }

    @Override
    public long getLong(String key, long defValue) {
        return mCreator.getLong(key, defValue);
    }

    @Override
    public float getFloat(String key, float defValue) {
        return mCreator.getFloat(key, defValue);
    }

    @Override
    public boolean getBoolean(String key, boolean defValue) {
        return mCreator.getBoolean(key, defValue);
    }

    @Override
    public boolean contains(String key) {
        return mCreator.contains(key);
    }

    @Override
    public Editor edit() {
        return mPrefs.edit();
    }

    @Override
    public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        GatedListener gated;
        synchronized (LISTENERS) {
            gated = LISTENERS.get(listener);
            if (gated == null) {
                gated = new GatedListener(listener);
                LISTENERS.put(listener, gated);
            }
        }
        mPrefs.registerOnSharedPreferenceChangeListener(gated);
    }

    @Override
    public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        GatedListener gated = LISTENERS.remove(listener);
        if (gated != null) {
            mPrefs.unregisterOnSharedPreferenceChangeListener(gated);
        }
    }

    /** Gives the caller's listener these preferences gated, and reaches it only while something else holds it. */
    private static final class GatedListener implements OnSharedPreferenceChangeListener {
        private final WeakReference<OnSharedPreferenceChangeListener> mTarget;

        GatedListener(OnSharedPreferenceChangeListener target) {
            mTarget = new WeakReference<>(target);
        }

        @Override
        public void onSharedPreferenceChanged(SharedPreferences prefs, @Nullable String key) {
            OnSharedPreferenceChangeListener target = mTarget.get();
            if (target != null) {
                target.onSharedPreferenceChanged(wrap(prefs), key);
            }
        }
    }
}
