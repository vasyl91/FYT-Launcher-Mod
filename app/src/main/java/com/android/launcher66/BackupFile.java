package com.android.launcher66;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * The file of "Back up settings and layout": a zip with a header, the preference files, the tables of the home screen and
 * the user's pictures. Plain Java, so that it has a test; what belongs in it says {@link BackupScope}, and
 * {@link LauncherBackup} collects it and puts it back.
 *
 * <p>The rules:
 * <ul>
 *   <li>Every value keeps its type, so a preference comes back as what the launcher reads it as.</li>
 *   <li>The header stands first and says the format, so that a file of a newer launcher is known before anything of it is
 *       read ({@link NewerException}), and how many parts follow: a file that was cut short is damaged, never half a
 *       backup.</li>
 *   <li>A file chosen by the user can be anything. Nothing is taken from it by a path of its own: a name must be one that
 *       the caller knows, and the parts are counted and measured while they are read.</li>
 * </ul>
 */
public final class BackupFile {

    /** Raised only when an older launcher could not read the file any more. New parts are skipped by it instead. */
    static final int FORMAT = 1;
    static final int MAX_PARTS = 4000;
    static final long MAX_BYTES = 128L << 20;
    private static final String HEADER = "backup", TEXT = ".properties";
    private static final String PREFS = "prefs/", TABLES = "tables/", FILES = "files/";

    /** The file is of a launcher newer than this one. */
    static final class NewerException extends IOException {
    }

    /** Where and when the backup was made; the sides are pixels of the screen, whichever way it is held. */
    public record Header(String version, long made, String device, int shortSide, int longSide, int density) {
        /** Whether what is stored in pixels fits this other screen as it is. */
        public boolean sameScreen(Header other) {
            return shortSide == other.shortSide && longSide == other.longSide && density == other.density;
        }
    }

    public final Header header;
    /** Preferences by the name of their file. */
    final Map<String, Map<String, Object>> prefs = new TreeMap<>();
    /** Rows by the name of their table; a column that is null is not there. */
    final Map<String, List<Map<String, Object>>> tables = new TreeMap<>();
    /** Files by their name in the launcher's folder. */
    final Map<String, File> files = new TreeMap<>();

    BackupFile(Header header) {
        this.header = header;
    }

    void write(OutputStream target) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(target);
        Properties head = new Properties();
        head.setProperty("format", String.valueOf(FORMAT));
        head.setProperty("parts", String.valueOf(prefs.size() + tables.size() + files.size()));
        head.setProperty("version", header.version);
        head.setProperty("made", String.valueOf(header.made));
        head.setProperty("device", header.device);
        head.setProperty("short_side", String.valueOf(header.shortSide));
        head.setProperty("long_side", String.valueOf(header.longSide));
        head.setProperty("density", String.valueOf(header.density));
        text(zip, HEADER, head);
        for (Map.Entry<String, Map<String, Object>> part : prefs.entrySet()) {
            Properties values = new Properties();
            part.getValue().forEach((key, value) -> values.setProperty(key, encode(value)));
            text(zip, PREFS + part.getKey(), values);
        }
        for (Map.Entry<String, List<Map<String, Object>>> part : tables.entrySet()) {
            Properties cells = new Properties();
            List<Map<String, Object>> rows = part.getValue();
            for (int i = 0; i < rows.size(); i++) {
                String row = i + ".";
                rows.get(i).forEach((column, value) -> cells.setProperty(row + column, encode(value)));
            }
            text(zip, TABLES + part.getKey(), cells);
        }
        for (Map.Entry<String, File> part : files.entrySet()) {
            zip.putNextEntry(new ZipEntry(FILES + part.getKey()));
            try (InputStream in = new FileInputStream(part.getValue())) {
                byte[] block = new byte[65536];
                for (int n; (n = in.read(block)) != -1; ) zip.write(block, 0, n);
            }
            zip.closeEntry();
        }
        zip.finish();
        zip.flush();
    }

    private static void text(ZipOutputStream zip, String name, Properties values) throws IOException {
        zip.putNextEntry(new ZipEntry(name + TEXT));
        values.store(zip, null);
        zip.closeEntry();
    }

    /**
     * Reads a backup. Its files are written to {@code staging}, a folder the caller made for this one backup.
     *
     * @param known the names of files that belong in a backup; any other is skipped
     * @throws NewerException if a newer launcher made it
     * @throws IOException    if it is no backup, or damaged
     */
    static BackupFile read(InputStream source, File staging, Predicate<String> known) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(source))) {
            long[] left = {MAX_BYTES};
            ZipEntry entry = zip.getNextEntry();
            if (entry == null || !(HEADER + TEXT).equals(entry.getName())) throw new IOException("no backup");
            Properties head = properties(zip, left);
            if (number(head, "format") > FORMAT) throw new NewerException();
            BackupFile result = new BackupFile(new Header(head.getProperty("version", ""), number(head, "made"),
                    head.getProperty("device", ""), (int) number(head, "short_side"), (int) number(head, "long_side"),
                    (int) number(head, "density")));
            long parts = 0;
            while ((entry = zip.getNextEntry()) != null) {
                if (++parts > MAX_PARTS) throw new IOException("too many parts");
                result.part(entry.getName(), zip, left, staging, known);
            }
            if (parts != number(head, "parts")) throw new IOException("cut short after " + parts + " parts");
            return result;
        } catch (IllegalArgumentException damaged) {
            // Also a name or an escape that is not valid text
            throw new IOException(damaged);
        }
    }

    private void part(String name, ZipInputStream zip, long[] left, File staging, Predicate<String> known)
            throws IOException {
        if (name.startsWith(PREFS) && name.endsWith(TEXT)) {
            Map<String, Object> values = new LinkedHashMap<>();
            Properties stored = properties(zip, left);
            for (String key : stored.stringPropertyNames()) values.put(key, decode(stored.getProperty(key)));
            prefs.put(name.substring(PREFS.length(), name.length() - TEXT.length()), values);
        } else if (name.startsWith(TABLES) && name.endsWith(TEXT)) {
            Map<Integer, Map<String, Object>> rows = new TreeMap<>();
            Properties stored = properties(zip, left);
            for (String key : stored.stringPropertyNames()) {
                int dot = key.indexOf('.');
                if (dot < 0) throw new IOException("no cell: " + key);
                rows.computeIfAbsent(Integer.parseInt(key.substring(0, dot)), row -> new LinkedHashMap<>())
                        .put(key.substring(dot + 1), decode(stored.getProperty(key)));
            }
            tables.put(name.substring(TABLES.length(), name.length() - TEXT.length()), new ArrayList<>(rows.values()));
        } else if (name.startsWith(FILES) && known.test(name.substring(FILES.length()))) {
            // Numbered, so that not even a known name is a path here
            File file = new File(staging, String.valueOf(files.size()));
            try (OutputStream out = new FileOutputStream(file)) {
                copy(zip, out, left);
            }
            files.put(name.substring(FILES.length()), file);
        } else {
            copy(zip, null, left);
        }
    }

    private static Properties properties(InputStream in, long[] left) throws IOException {
        ByteArrayOutputStream text = new ByteArrayOutputStream();
        copy(in, text, left);
        Properties values = new Properties();
        values.load(new ByteArrayInputStream(text.toByteArray()));
        return values;
    }

    private static void copy(InputStream in, OutputStream out, long[] left) throws IOException {
        byte[] block = new byte[65536];
        for (int n; (n = in.read(block)) != -1; ) {
            left[0] -= n;
            if (left[0] < 0) throw new IOException("too large");
            if (out != null) out.write(block, 0, n);
        }
    }

    private static long number(Properties head, String key) throws IOException {
        String value = head.getProperty(key);
        if (value == null) throw new IOException("no " + key);
        return Long.parseLong(value);
    }

    /** A letter for the type, a colon and the value. In a set each text stands behind its length. */
    static String encode(Object value) {
        if (value instanceof Boolean) return "b:" + value;
        if (value instanceof Integer) return "i:" + value;
        if (value instanceof Long) return "l:" + value;
        if (value instanceof Float) return "f:" + value;
        if (value instanceof Double) return "d:" + value;
        if (value instanceof String) return "s:" + value;
        if (value instanceof byte[]) return "x:" + Base64.getEncoder().encodeToString((byte[]) value);
        if (value instanceof Set) {
            StringBuilder text = new StringBuilder("t:");
            for (Object item : (Set<?>) value) {
                String s = String.valueOf(item);
                text.append(s.length()).append(':').append(s);
            }
            return text.toString();
        }
        throw new IllegalArgumentException("no type for " + value);
    }

    static Object decode(String text) {
        if (text.length() < 2 || text.charAt(1) != ':') throw new IllegalArgumentException("no value: " + text);
        String value = text.substring(2);
        switch (text.charAt(0)) {
            case 'b': return Boolean.valueOf(value);
            case 'i': return Integer.valueOf(value);
            case 'l': return Long.valueOf(value);
            case 'f': return Float.valueOf(value);
            case 'd': return Double.valueOf(value);
            case 's': return value;
            case 'x': return Base64.getDecoder().decode(value);
            case 't':
                Set<String> items = new LinkedHashSet<>();
                for (int at = 0; at < value.length(); ) {
                    int colon = value.indexOf(':', at);
                    int end = colon < 0 ? -1 : colon + 1 + Integer.parseInt(value.substring(at, colon));
                    if (end <= colon || end > value.length()) throw new IllegalArgumentException("no set: " + text);
                    items.add(value.substring(colon + 1, end));
                    at = end;
                }
                return items;
            default: throw new IllegalArgumentException("no type: " + text);
        }
    }
}
