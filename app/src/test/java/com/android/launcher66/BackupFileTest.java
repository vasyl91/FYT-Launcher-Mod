package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

class BackupFileTest {
    private static final BackupFile.Header HEADER =
            new BackupFile.Header("1.2", 1_790_000_000_000L, "Maker Model 7", 720, 1280, 240);
    private static final String HEAD = "format=1\nparts=%d\nversion=1.2\nmade=5\ndevice=x\nshort_side=1\nlong_side=2\ndensity=3\n";

    @TempDir File folder;

    private byte[] written(BackupFile backup) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        backup.write(out);
        return out.toByteArray();
    }

    private BackupFile read(byte[] zip) throws IOException {
        File staging = new File(folder, "staging");
        staging.mkdir();
        return BackupFile.read(new ByteArrayInputStream(zip), staging, BackupScope::file);
    }

    private static byte[] zip(String... namesAndTexts) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (int i = 0; i < namesAndTexts.length; i += 2) {
                zip.putNextEntry(new ZipEntry(namesAndTexts[i]));
                zip.write(namesAndTexts[i + 1].getBytes(StandardCharsets.ISO_8859_1));
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }

    @Test void everyValueComesBackAsItWas() throws IOException {
        File picture = new File(folder, "picture");
        byte[] pixels = new byte[200_000];
        new java.util.Random(4).nextBytes(pixels);
        Files.write(picture.toPath(), pixels);
        Map<String, Object> settings = Map.of("switch", true, "count", -7, "color", 0xff00000000L, "scale", 1.25f,
                "name=with: signs", "Zażółć\n\"gęślą\" = 日本 😀", "empty", "", "apps", Set.of("a.b", "", "1:2:", "ż"),
                "none", Set.of());
        List<Map<String, Object>> rows = List.of(
                Map.of("_id", 12L, "cellX", 1.5, "title", "Mapa.x", "icon", new byte[] {0, -1, 7}), Map.of("_id", 3L));
        BackupFile backup = new BackupFile(HEADER);
        backup.prefs.put("settings", settings);
        backup.prefs.put("AppStatsPrefs", Map.of());
        backup.tables.put("favorites", rows);
        backup.tables.put("workspaceScreens", List.of());
        backup.files.put("wallpaper_img/Day.webp", picture);

        BackupFile back = read(written(backup));
        assertEquals(HEADER, back.header);
        assertEquals(Set.of("settings", "AppStatsPrefs"), back.prefs.keySet());
        assertEquals(settings, back.prefs.get("settings"));
        assertEquals(Map.of(), back.prefs.get("AppStatsPrefs"));
        assertEquals(List.of(), back.tables.get("workspaceScreens"));
        List<Map<String, Object>> favorites = back.tables.get("favorites");
        assertEquals(2, favorites.size());
        assertEquals(12L, favorites.get(0).get("_id"));
        assertEquals(1.5, favorites.get(0).get("cellX"));
        assertEquals("Mapa.x", favorites.get(0).get("title"));
        assertArrayEquals(new byte[] {0, -1, 7}, (byte[]) favorites.get(0).get("icon"));
        assertEquals(Map.of("_id", 3L), favorites.get(1));
        assertArrayEquals(pixels, Files.readAllBytes(back.files.get("wallpaper_img/Day.webp").toPath()));
    }

    @Test void anyOtherFileAndOneCutShortIsNoBackup() throws IOException {
        BackupFile backup = new BackupFile(HEADER);
        backup.prefs.put("settings", Map.of("a", "b"));
        backup.tables.put("favorites", List.of(Map.of("_id", 1L)));
        byte[] whole = written(backup);
        for (int length : new int[] {0, 1, 40, whole.length / 3, whole.length / 2}) {
            byte[] part = java.util.Arrays.copyOf(whole, length);
            assertThrows(IOException.class, () -> read(part), "the first " + length + " bytes");
        }
        assertThrows(IOException.class, () -> read("some text, longer than a header".getBytes(StandardCharsets.UTF_8)));
        assertThrows(IOException.class, () -> read(zip("photo.jpg", "x")));
        assertThrows(IOException.class, () -> read(zip("prefs/settings.properties", "a=s:b")), "no header");
        assertThrows(IOException.class, () -> read(zip("backup.properties", "format=1")));
        assertThrows(IOException.class, () -> read(zip("backup.properties", String.format(HEAD, 2),
                "prefs/settings.properties", "a=s:b")), "a part is missing");
        for (String value : new String[] {"", "b", "q:1", "i:x", "x:*", "t:5:abc", "t:-9:abc", "t:abc", "\\u00zz"}) {
            assertThrows(IOException.class, () -> read(zip("backup.properties", String.format(HEAD, 1),
                    "prefs/settings.properties", "a=" + value)), value);
        }
        assertThrows(IOException.class, () -> read(zip("backup.properties", String.format(HEAD, 1),
                "tables/favorites.properties", "title=s:x")));
    }

    @Test void aNewerFormatIsKnownBeforeAnythingElseIsRead() throws IOException {
        byte[] newer = zip("backup.properties", "format=2", "prefs/settings.properties", "a=?:unknown");
        assertThrows(BackupFile.NewerException.class, () -> read(newer));
    }

    @Test void namesAreNoPathsAndUnknownPartsAreSkipped() throws IOException {
        BackupFile backup = read(zip("backup.properties", String.format(HEAD, 5),
                "files/../../outside.png", "x", "files/icon-../a.png", "x", "/etc/passwd", "x", "sounds/a.ogg", "x",
                "files/icon-1a.png", "picture"));
        assertEquals(Set.of("icon-1a.png"), backup.files.keySet());
        File staged = backup.files.get("icon-1a.png");
        assertEquals(new File(folder, "staging"), staged.getParentFile());
        assertEquals("picture", Files.readString(staged.toPath()));
        assertEquals(List.of("staging"), List.of(folder.list()));
        assertEquals(1, new File(folder, "staging").list().length);
    }

    @Test void theSizeIsMeasuredWhileItIsRead() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("backup.properties"));
            zip.write(String.format(HEAD, 1).getBytes(StandardCharsets.ISO_8859_1));
            zip.putNextEntry(new ZipEntry("unknown"));
            byte[] zeros = new byte[1 << 20];
            for (long size = 0; size <= BackupFile.MAX_BYTES; size += zeros.length) zip.write(zeros);
        }
        assertTrue(out.size() < 1 << 20, "a small file");
        assertThrows(IOException.class, () -> read(out.toByteArray()));
    }

    @Test void theScreenIsTheSameWhicheverWayItIsHeld() {
        assertTrue(HEADER.sameScreen(new BackupFile.Header("9", 0, "other", 720, 1280, 240)));
        assertFalse(HEADER.sameScreen(new BackupFile.Header("1.2", 0, "", 720, 1280, 320)));
        assertFalse(HEADER.sameScreen(new BackupFile.Header("1.2", 0, "", 1080, 2340, 240)));
    }
}
