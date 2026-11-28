package com.fyt.car;

/**
 * The radio's two lines in the music widget (the owner's choice, 2026-11-28: the station's RDS name above, its RDS text
 * below).
 *
 * <p>The rules:
 * <ul>
 *   <li>The first line names the station: its RDS PS; else the name the unit keeps for it (the 7862's files of
 *       com.syu.radio, the 7870's list of com.syu.media); else the frequency; with no frequency yet, the radio's own
 *       title.</li>
 *   <li>The second line is the station's RDS text (RT) whenever there is one. Without it, a named station shows its
 *       frequency with the unit and a station without a name its band, as before.</li>
 *   <li>With "Programme type of the radio" on, the station's programme type (RdsPty), when it sends one, comes first on
 *       the second line: "Rock M · " and the line as above, or the type alone when the line is empty.</li>
 * </ul>
 * The 7862 and the 7870 read PS and RT the same way (com.syu.ms, module 1, codes 26 and 13). Pure Java, so that it has a
 * test.
 */
final class RadioLines {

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
