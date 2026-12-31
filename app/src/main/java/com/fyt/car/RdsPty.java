package com.fyt.car;

/**
 * The programme type (PTY) a station sends by RDS, as com.syu.ms reports it (module 1, code 5, FinalRadio.U_PTY_ID: the
 * type's number in the first int).
 *
 * <p>The rule: the names are those com.syu.radio shows for the same numbers (RadioM.PTY_Display, without its padding), so
 * the widget says what the unit's radio app says; they are RDS's short names and are not translated, like the app's.
 * 0 is no type, and a number outside 1..31 (the app's table goes on with states of its own, "TA ON", "AF SEEK") is none
 * either. Pure Java, so that it has a test.
 */
final class RdsPty {

    private static final String[] NAMES = {
            null, "News", "Affairs", "Info", "Sport", "Educate", "Drama", "Culture", "Science", "Varied", "Pop M",
            "Rock M", "Easy M", "Light M", "Classics", "Other M", "Weather", "Finance", "Children", "Social",
            "Religion", "Phone In", "Travel", "Leisure", "Jazz", "Country", "Nation M", "Oldies", "Folk M",
            "Document", "Test", "Alarm"};

    /** What the app's table goes on with after the types: states of the radio, never a station's text. */
    private static final String[] STATES = {
            "No Pty", "PTY Seek", "TA ON", "TA OFF", "TA Seek", "AF ON", "AF OFF", "AF Seek"};

    private RdsPty() {
    }

    /** Whether the text is only one of the names of the app's table, in any case. */
    static boolean isLabel(String text) {
        for (String[] table : new String[][]{NAMES, STATES}) {
            for (String name : table) {
                if (name != null && name.equalsIgnoreCase(text)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The type's name, or null for none. */
    static String name(int id) {
        return id > 0 && id < NAMES.length ? NAMES[id] : null;
    }
}
