package com.android.launcher66.settings;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.launcher66.HomePrefs;
import com.android.launcher66.HomeMusicLayout;
import com.android.launcher66.HomeMusicLayout.Part;
import com.android.launcher66.LauncherApplication;
import com.android.launcher66.MediaFavoriteController;
import com.android.launcher66.R;
import com.android.launcher66.WidgetBarLines;
import com.android.launcher66.WidgetGestures;
import com.fyt.car.RadioLines;
import com.fyt.car.StockSources;

/** Home-only layout settings followed by the shared playback preferences. */
public class MusicWidgetFragment extends HomeWidgetFragment<Part> {

    private final SharedPreferences.OnSharedPreferenceChangeListener preferenceChanges = (prefs, key) -> {
        if (Keys.SPOTIFY_REFRESH_TOKEN.equals(key) || Keys.SPOTIFY_ACCESS_TOKEN.equals(key)
                || Keys.SPOTIFY_TOKEN_EXPIRY.equals(key) || Keys.SPOTIFY_CLIENT_ID.equals(key)) {
            syncSpotify();
        } else if (Keys.HOME_MUSIC_LINE_MODE.equals(key)) {
            syncFitRows();
        } else if (Keys.MUSIC_RADIO_PTY.equals(key) || Keys.MUSIC_RADIO_STATION.equals(key)
                || Keys.MUSIC_RADIO_STATION_PLACE.equals(key)) {
            syncStation();
            StockSources.onRadioSettingsChanged();
        }
    };

    @Override KeysForLayout layoutKeys() {
        return new KeysForLayout(Keys.HOME_MUSIC_LAYOUT, Keys.HOME_MUSIC_OUTER_X,
                Keys.HOME_MUSIC_OUTER_Y, Keys.HOME_MUSIC_INNER, Keys.HOME_MUSIC_SPLIT_MARGINS,
                Keys.HOME_MUSIC_OUTER_LEFT, Keys.HOME_MUSIC_OUTER_RIGHT,
                Keys.HOME_MUSIC_OUTER_TOP, Keys.HOME_MUSIC_OUTER_BOTTOM);
    }

    @Override Part[] parts() { return Part.values(); }
    @Override int label(Part part) {
        return switch (part) {
            case COVER -> R.string.home_music_cover;
            case TRACK -> R.string.home_music_track;
            case POSITION -> R.string.home_music_position;
            case BUTTONS -> R.string.home_music_buttons;
        };
    }

    @Override HomeMusicLayout decode(String value) { return new HomeMusicLayout(value); }
    @Override HomeMusicPreview newPreview(Context context) { return new HomeMusicPreview(context); }
    @Override WidgetGestures gestures() { return WidgetGestures.MUSIC; }
    @Override int exitWarning() { return R.string.home_music_warning; }
    @Override int widgetName() { return R.string.music_widget; }
    @Override int title() { return R.string.music_widget; }

    @Override void addDisplayPreferences(PreferenceScreen screen) {
        PreferenceCategory info = new PreferenceCategory(screen.getContext());
        info.setIconSpaceReserved(false);
        info.setTitle(R.string.home_music_info);
        screen.addPreference(info);
        info.addPreference(listRow(screen.getContext(), Keys.HOME_MUSIC_LINE_MODE, R.string.widget_bar_line_mode,
                getResources().getStringArray(R.array.widget_bar_line_mode_entries),
                getResources().getStringArray(R.array.widget_bar_line_mode_values),
                HomeMusicLayout.lines(prefs).value, WidgetBarLines.Text.TWO_LINES.value));
    }

    @Override void addFitPreferences(PreferenceCategory sizes) {
        addFit(sizes, Keys.HOME_MUSIC_FIT_TITLE, R.string.home_music_title);
        addFit(sizes, Keys.HOME_MUSIC_FIT_ARTIST, R.string.music_author);
    }

    /** The combined line uses the title view. Keep the artist setting for the next two-line layout. */
    private void syncFitRows() {
        boolean combined = HomeMusicLayout.lines(prefs).oneLine();
        findPreference(Keys.HOME_MUSIC_FIT_TITLE).setTitle(combined ? R.string.home_music_track : R.string.home_music_title);
        findPreference(Keys.HOME_MUSIC_FIT_ARTIST).setVisible(!combined);
    }

    @Override void addFooter(PreferenceScreen screen) {
        addRestoreRow(screen);
        separator(screen, R.layout.preference_separator);
        addPreferencesFromResource(R.xml.music_widget_preferences);
        if (!LauncherApplication.showsFytOptions()) {
            findPreference(Keys.FYT_DATA).setVisible(false);
            findPreference(Keys.MUSIC_RADIO_PTY).setVisible(false);
            findPreference(Keys.MUSIC_RADIO_STATION).setVisible(false);
        }
        SwitchDialogPreference station = findPreference(Keys.MUSIC_RADIO_STATION);
        station.opens(this::chooseStationPlace);
        syncStation();
    }

    /** While it is on, the row says how the two are put together, in the words of the dialog. */
    private void syncStation() {
        SwitchDialogPreference station = findPreference(Keys.MUSIC_RADIO_STATION);
        station.setSummaryOn(placeName(stationPlace()));
    }

    private RadioLines.StationPlace stationPlace() {
        return RadioLines.StationPlace.of(prefs.getString(Keys.MUSIC_RADIO_STATION_PLACE, null));
    }

    private String placeName(RadioLines.StationPlace place) {
        return place.join(getString(R.string.music_radio_station_track), getString(R.string.music_radio_station_name));
    }

    private void chooseStationPlace() {
        if (dialog != null && dialog.isShowing()) return;
        RadioLines.StationPlace[] places = RadioLines.StationPlace.values();
        String[] names = new String[places.length];
        for (int i = 0; i < places.length; i++) names[i] = placeName(places[i]);
        dialog = SettingsDialogs.builder(requireContext()).setTitle(R.string.music_radio_station)
                .setSingleChoiceItems(names, stationPlace().ordinal(), (window, index) -> {
                    prefs.edit().putString(Keys.MUSIC_RADIO_STATION_PLACE, places[index].value).apply();
                    window.dismiss();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        view.findViewById(R.id.bar_order_title).setId(R.id.layout_settings_title);
    }

    @Override void leaveEditor() {
        if (getParentFragmentManager().getBackStackEntryCount() > 0) getParentFragmentManager().popBackStack();
        else requireActivity().finish();
    }

    @Override
    public void onResume() {
        super.onResume();
        syncFitRows();
        FytRating.setStateListener(this::syncYoutube);
        syncYoutube();
        if (FytRating.consumeOpenedFromSettings()) {
            FytRatingBridgeStarter.start(requireContext(), "settings");
        }
        // The browser can return before the token exchange finishes.
        SpotifyRating.setStateListener(this::syncSpotify);
        getPreferenceManager().getSharedPreferences().registerOnSharedPreferenceChangeListener(preferenceChanges);
        syncSpotify();
    }

    @Override
    public void onPause() {
        getPreferenceManager().getSharedPreferences().unregisterOnSharedPreferenceChangeListener(preferenceChanges);
        SpotifyRating.setStateListener(null);
        FytRating.setStateListener(null);
        super.onPause();
    }

    private void syncYoutube() {
        FytRating.syncPreference(requireContext(), findPreference(Keys.OAUTH_FOR_YOUTUBE_REVANCED),
                findPreference(Keys.YOUTUBE_REVANCED_KIDS));
    }

    private void syncSpotify() {
        SpotifyRating.syncPreference(requireContext(), findPreference(Keys.SPOTIFY_CLIENT_ID),
                findPreference(Keys.OAUTH_FOR_SPOTIFY));
    }

    @Override
    public boolean onPreferenceTreeClick(@NonNull Preference row) {
        if (row.getKey() == null) return super.onPreferenceTreeClick(row);
        switch (row.getKey()) {
            case Keys.OAUTH_FOR_YOUTUBE_REVANCED:
                FytRating.handlePreferenceClick(requireActivity());
                break;
            case Keys.YOUTUBE_REVANCED_KIDS:
                MediaFavoriteController.refreshWidget(requireContext());
                break;
            case Keys.COPY_PATCH_URL:
                copy("URL", "https://raw.githubusercontent.com/vasyl91/Expose-like-status-in-MediaSession/main/patches-bundle.json",
                        R.string.url_copied);
                break;
            case Keys.SPOTIFY_CLIENT_ID:
                new ClientIdDialog().show(getChildFragmentManager(), Keys.SPOTIFY_CLIENT_ID);
                break;
            case Keys.OAUTH_FOR_SPOTIFY:
                SpotifyRating.handlePreferenceClick(requireContext());
                break;
            case Keys.SPOTIFY_LOGOUT:
                SpotifyRating.logout(requireContext());
                syncSpotify();
                MediaFavoriteController.refreshWidget(requireContext());
                Toast.makeText(requireContext(), R.string.spotify_logged_out, Toast.LENGTH_SHORT).show();
                break;
            case Keys.SPOTIFY_COPY_URI:
                copy("Spotify callback URI", "launcher66://spotify-callback", R.string.uri_copied);
                break;
            case Keys.SPOTIFY_INSTRUCTION:
                openingSubpage = true;
                getParentFragmentManager().beginTransaction()
                        .replace(android.R.id.content, new SpotifyGuide())
                        .addToBackStack(Keys.SPOTIFY_INSTRUCTION).commit();
                break;
            case Keys.FAVORITE_CACHE:
                new AppListCacheDialogFragment().show(getChildFragmentManager(), AppListCacheDialogFragment.TAG);
                break;
            default:
                return super.onPreferenceTreeClick(row);
        }
        return true;
    }

    private void copy(String label, String value, int message) {
        ClipboardManager clipboard = requireContext().getSystemService(ClipboardManager.class);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText(label, value));
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        }
    }

    /** A child dialog keeps the unfinished Client ID across rotation along with its parent page. */
    public static class ClientIdDialog extends DialogFragment {
        @NonNull
        @Override
        public Dialog onCreateDialog(@Nullable Bundle state) {
            SharedPreferences prefs = HomePrefs.of(requireContext());
            AlertDialog.Builder builder = SettingsDialogs.builder(requireContext());
            EditText field = new EditText(builder.getContext());
            field.setId(android.R.id.edit);
            field.setInputType(InputType.TYPE_CLASS_TEXT);
            field.setImeOptions(EditorInfo.IME_ACTION_DONE);
            field.setText(prefs.getString(Keys.SPOTIFY_CLIENT_ID, ""));
            SettingsDialogs.styleField(field);
            int gap = SettingsActivity.dialogPadding;
            LinearLayout content = new LinearLayout(builder.getContext());
            content.setPadding(gap, gap, gap, gap);
            content.addView(field, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            AlertDialog dialog = builder.setTitle(R.string.spotify_client_id)
                    .setMessage(R.string.spotify_client_id_dialog)
                    .setView(content)
                    .setPositiveButton(R.string.set_btn, (d, which) -> {
                        String value = field.getText().toString();
                        if (!value.equals(prefs.getString(Keys.SPOTIFY_CLIENT_ID, ""))) {
                            SpotifyRating.logout(requireContext());
                            prefs.edit().putString(Keys.SPOTIFY_CLIENT_ID, value).apply();
                        }
                    })
                    .setNegativeButton(R.string.cancel_btn, null)
                    .create();
            field.setOnEditorActionListener((v, action, event) -> {
                if (action != EditorInfo.IME_ACTION_DONE) return false;
                return dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            });
            DialogKeyboard.openFor(dialog, field);
            return dialog;
        }
    }
}
