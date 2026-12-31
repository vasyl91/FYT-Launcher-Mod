package com.fyt.car;

/**
 * The radio's two lines in the music widget (the owner's choice, 2026-11-28: the station's RDS name above, its RDS text
 * below).
 *
 * <p>The rules:
 * <ul>
 *   <li>The first line names the station: its RDS PS; else the name the unit keeps for it (the 7862's files of
 *       com.syu.radio; on the 7870 the name the user gave it in com.syu.media, else that of its logo); else the frequency; with no frequency yet, the radio's own
 *       title.</li>
 *   <li>The second line is the station's RDS text (RT) whenever there is one. Without it, a named station shows its
 *       frequency with the unit and a station without a name its band, as before.</li>
 *   <li>With "Station name next to the track" on (the owner, 2026-12-31) and an RDS text there, the first line is both:
 *       the text and the station (its name, else its frequency), in the order of {@link StationPlace}. The second line
 *       is then what it is without a text: the frequency of a named station, the band of one without a name. A text
 *       that only repeats the station's name is not joined to it.</li>
 *   <li>With "Programme type of the radio" on, the station's programme type (RdsPty), when it sends one, comes first on
 *       the second line: "Rock M · " and the line as above, or the type alone when the line is empty.</li>
 * </ul>
 * The 7862 and the 7870 read PS and RT the same way (com.syu.ms, module 1, codes 26 and 13). Pure Java, so that it has a
 * test.
 */
public final class RadioLines {

    static final String STATION_JOIN = " - ";

    /** Where the station stands beside the track; {@link #value} is what the preference keeps. */
    public enum StationPlace {
        AFTER("after"), BEFORE("before"), IN_BRACKETS("brackets");

        public final String value;

        StationPlace(String value) {
            this.value = value;
        }

        /** The place of a stored value; the station after the track for one that is not known. */
        public static StationPlace of(String value) {
            for (StationPlace place : values()) {
                if (place.value.equals(value)) {
                    return place;
                }
            }
            return AFTER;
        }

        /** The track and the station as one text; also what the settings show the places with. */
        public String join(String track, String station) {
            switch (this) {
                case BEFORE:
                    return station + STATION_JOIN + track;
                case IN_BRACKETS:
                    return track + " (" + station + ")";
                default:
                    return track + STATION_JOIN + station;
            }
        }
    }

    /**
     * The two lines.
     *
     * @param pty   the programme type's name, or null when it is not shown or the station sends none
     * @param place where the station stands beside the track, null with the option off
     */
    static String[] lines(int freq, String ps, String keptName, String noFrequency, String rt, String pty,
            StationPlace place) {
        String station = first(freq, ps, keptName, noFrequency);
        boolean named = named(freq, ps, keptName);
        if (place == null || freq <= 0 || blank(rt) || rt.trim().equalsIgnoreCase(station)) {
            return new String[]{station, second(freq, named, rt, pty)};
        }
        return new String[]{place.join(rt.trim(), station), second(freq, named, "", pty)};
    }

    private RadioLines() {
    }

    /** Whether the first line is a name, not the frequency. */
    static boolean named(int freq, String ps, String keptName) {
        return freq > 0 && (!blank(ps) || !blank(keptName));
    }

    static String first(int freq, String ps, String keptName, String noFrequency) {
        if (freq <= 0) {
            return noFrequency;
        }
        if (!blank(ps)) {
            return ps.trim();
        }
        if (!blank(keptName)) {
            return keptName;
        }
        return StockFreq.title(freq);
    }

    static final String PTY_JOIN = " · ";

    /** @param pty the programme type's name, or null when it is not shown or the station sends none */
    static String second(int freq, boolean named, String rt, String pty) {
        String line = second(freq, named, rt);
        if (blank(pty)) {
            return line;
        }
        return line.isEmpty() ? pty : pty + PTY_JOIN + line;
    }

    static String second(int freq, boolean named, String rt) {
        if (!blank(rt)) {
            return rt.trim();
        }
        if (freq <= 0) {
            return "";
        }
        return named ? StockFreq.titleWithUnit(freq) : StockFreq.band(freq);
    }

    private static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
