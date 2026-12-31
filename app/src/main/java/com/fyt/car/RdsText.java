package com.fyt.car;

/**
 * The texts a station sends by RDS, as com.syu.ms hands them on (module 1): its name, PS (code 26), and its radio text,
 * RT (code 13).
 *
 * <p>The rules:
 * <ul>
 *   <li>The tuner inside com.syu.ms (the 7862, NativeRadio.setPsName) puts "PS:" in front of the name, for its own
 *       radio screen; the MCU's tuner sends the bare name. The mark is no part of the name.</li>
 *   <li>The text comes from a fixed buffer of the tuner: it ends at the first zero character.</li>
 *   <li>A text that is only the name of a programme type is none: com.syu.media writes code 13 and code 5 into one field
 *       of its screen, so on some firmware the type arrives here too. It has a switch and a place of its own
 *       (RadioLines).</li>
 *   <li>A text of dashes is none: com.syu.ms sends "----" for "no text".</li>
 * </ul>
 * The same rules as StockRds of Display-Media-Titles. Pure Java, so that it has a test.
 */
final class RdsText {

    private static final String PS_MARK = "PS:";

    private RdsText() {
    }

    /** The station's name, "" for none. */
    static String name(String raw) {
        String s = clean(raw);
        if (s.regionMatches(true, 0, PS_MARK, 0, PS_MARK.length())) {
            s = s.substring(PS_MARK.length()).trim();
        }
        return onlyDashes(s) ? "" : s;
    }

    /** The station's text, "" for none. */
    static String text(String raw) {
        String s = clean(raw);
        return onlyDashes(s) || RdsPty.isLabel(s) ? "" : s;
    }

    private static String clean(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.trim();      // zeros in front and at the end go with it
        int end = s.indexOf('\0');
        return (end < 0 ? s : s.substring(0, end)).trim();
    }

    private static boolean onlyDashes(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) != '-') {
                return false;
            }
        }
        return true;
    }
}
