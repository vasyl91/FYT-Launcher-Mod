package com.fyt.car;

import java.util.List;

/**
 * What com.syu.media's list of FM stations says of the station tuned in, free of android.* so that it can be
 * tested on the JVM. The list is content://com.syu.radio/city_station, a table of the stations the user keeps
 * or edited, per city ("DEF" or the city chosen in the app). The launcher does not know which city is chosen
 * (that is in the app's private preferences), so a row of the frequency in any city counts: the station is a
 * favorite if one of them is.
 */
final class RadioStationState {

    /** A row of the table, the columns the launcher asks for. */
    static final class Row {
        final int favorite;
        final String coverPath;
        final String title;
        /** "DEF" for a station kept without a city; null when it could not be read. */
        final String city;

        Row(int favorite, String coverPath, String title, String city) {
            this.favorite = favorite;
            this.coverPath = coverPath;
            this.title = title;
            this.city = city;
        }
    }

    /** com.syu.media's "no city" (Radio.DEF_STR): its rows count whichever city is chosen there. */
    private static final String NO_CITY = "DEF";

    /** The state could not be read (another firmware, the app not running ...): the heart stays grey. */
    static final RadioStationState UNKNOWN = new RadioStationState(null, null, null);

    /** true / false once the table was read; null when it could not be. */
    final Boolean favorite;
    /** The cover_path of a row of the station (a favorite's first), null if none has one. */
    final String coverPath;
    /**
     * The name the user gave the station in the app, null for none. The same frequency is another station in another
     * city, and the city chosen is not known here: a name counts from a row without a city, else from a favorite's.
     */
    final String title;

    private RadioStationState(Boolean favorite, String coverPath, String title) {
        this.favorite = favorite;
        this.coverPath = coverPath;
        this.title = title;
    }

    /** The state of a frequency from the rows of the table that have it (none: not a favorite). */
    static RadioStationState of(List<Row> rows) {
        if (rows == null) {
            return UNKNOWN;
        }
        boolean favorite = false;
        String cover = null;
        String title = null;
        String favoriteTitle = null;
        for (Row row : rows) {
            boolean isFavorite = row.favorite == 1;
            favorite |= isFavorite;
            boolean hasCover = row.coverPath != null && !row.coverPath.trim().isEmpty();
            if (hasCover && (cover == null || isFavorite)) {
                cover = row.coverPath.trim();
            }
            boolean hasTitle = row.title != null && !row.title.trim().isEmpty();
            if (hasTitle && NO_CITY.equals(row.city) && title == null) {
                title = row.title.trim();
            }
            if (hasTitle && isFavorite && favoriteTitle == null) {
                favoriteTitle = row.title.trim();
            }
        }
        return new RadioStationState(favorite, cover, title != null ? title : favoriteTitle);
    }
}
