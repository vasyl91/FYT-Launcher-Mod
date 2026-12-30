package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** The file of finished icons (IconSetFile): every pixel comes back, and what is damaged does not. */
class IconSetFileTest {
    @TempDir
    File dir;
    private File file;

    @BeforeEach
    void place() {
        file = new File(dir, "icons");
    }

    @Test
    void measuredReadOfDirectBuffersPreservesPixelsOpacityAndCorruptionChecks() {
        IconSetFile.DecodeTimes total = new IconSetFile.DecodeTimes();
        for (boolean opaque : List.of(true, false)) {
            int[] pixels = icon(96, opaque ? 0xffabcdef : 0x00000000, 0xff000001);
            IconSetFile.Packed packed = IconSetFile.pack("stamp", pixels, opaque);
            java.nio.ByteBuffer direct = java.nio.ByteBuffer.allocateDirect(4 + packed.data().remaining());
            direct.putInt(123).put(packed.data().duplicate()).flip();
            direct.position(4);
            var data = direct.asReadOnlyBuffer();
            var mapped = new IconSetFile.Packed("stamp", pixels.length, packed.crc(), data);
            java.util.concurrent.atomic.AtomicLong cpu = new java.util.concurrent.atomic.AtomicLong();
            IconSetFile.DecodeTimes times = new IconSetFile.DecodeTimes(() -> cpu.addAndGet(53));
            assertTrue(IconSetFile.show(mapped, (words, full) -> {
                assertEquals(opaque, full);
                int[] actual = new int[words.remaining()];
                words.get(actual);
                assertArrayEquals(pixels, actual);
            }, times));
            assertEquals(4, data.position());
            assertEquals(1, times.directReads);
            assertEquals(53, times.readCpuNs);
            assertEquals(packed.data().remaining(), times.packedBytes);
            assertEquals(0, times.failedCrc);
            assertTrue(times.verifyNs <= times.readNs);
            assertEquals(times.readNs, times.maxReadNs);
            long peak = total.maxReadNs;
            long previous = total.unpackNs;
            total.add(times);
            assertEquals(Math.max(peak, times.readNs), total.maxReadNs);
            assertEquals(previous + times.unpackNs, total.unpackNs);
            direct.put(4, (byte) (direct.get(4) ^ 1));
            long copied = times.copyNs;
            assertFalse(IconSetFile.show(mapped, (words, full) -> fail("damaged"), times));
            assertEquals(copied, times.copyNs);
            assertEquals(1, times.failedCrc);
            assertEquals(4, data.position());
            assertEquals(106, times.readCpuNs);
            direct.put(4, (byte) (direct.get(4) ^ 1));
            assertTrue(IconSetFile.show(mapped, (words, full) -> assertEquals(opaque, full)));
        }
        assertEquals(2, total.directReads);
        assertEquals(106, total.readCpuNs);
    }

    /** A disc with soft edges in two colours, as the icons made for a pack are. */
    static int[] icon(int side, int ink, int paper) {
        int[] pixels = new int[side * side];
        for (int i = 0; i < pixels.length; i++) {
            double away = Math.hypot(i % side - side / 2.0, i / side - side / 2.0);
            pixels[i] = away > side / 2.0 ? 0 : away > side / 2.0 - 1 ? paper & 0x7fffffff
                    : Math.abs(away - side / 4.0) < 4 ? ink : paper;
        }
        return pixels;
    }

    private static int[] round(int[] pixels) {
        return IconSetFile.unpack(IconSetFile.pack("", pixels));
    }

    @Test
    void everyPixelComesBack() {
        Random random = new Random(7);
        List<int[]> pictures = new java.util.ArrayList<>(List.of(new int[0], new int[] {5}, new int[] {5, 5}, new int[] {5, 5, 5},
                new int[] {1, 5, 5, 5}, new int[] {5, 5, 5, 1}, new int[] {1, 1, 2, 2, 3, 3}, new int[40_000],
                icon(192, 0xffffffff, 0xff102030)));
        for (int colors : new int[] {1, 2, 3, 1 << 30}) {
            for (int size : new int[] {7, 1000, 36_864}) pictures.add(random.ints(size, 0, colors).toArray());
        }
        for (int[] pixels : pictures) assertArrayEquals(pixels, round(pixels));
    }

    /** For a bitmap: the pixels lie in an array that is used again, and say whether there is a clear one. */
    @Test
    void aPictureIsShownWithoutAnArrayOfItsOwn() {
        int[] icon = icon(96, 0xffffffff, 0xff102030), small = icon(48, -1, 0xff000003), photo = new Random(1).ints(9_216).toArray();
        List<IntBuffer> shown = new java.util.ArrayList<>();
        for (int[] pixels : List.of(icon, photo, small, new int[] {7})) for (boolean full : new boolean[] {false, true}) {
            IconSetFile.Packed picture = IconSetFile.pack("", pixels, full);
            assertTrue(IconSetFile.show(picture, (buffer, opaque) -> {
                int[] back = new int[buffer.remaining()];
                buffer.duplicate().get(back);
                assertArrayEquals(pixels, back);
                assertEquals(full, opaque);
                shown.add(buffer);
            }));
            assertArrayEquals(pixels, IconSetFile.unpack(picture));
            assertFalse(IconSetFile.show(new IconSetFile.Packed("", pixels.length, picture.crc() + 1, picture.data()),
                    (buffer, opaque) -> fail("damaged")));
            assertFalse(IconSetFile.show(new IconSetFile.Packed("", pixels.length + 1, picture.crc(), picture.data()),
                    (buffer, opaque) -> fail("of another size")));
        }
        assertSame(shown.get(4).array(), shown.get(6).array());
    }

    @Test
    void anIconInTwoColorsTakesLittleSpaceAndAPhotoNoMoreThanItIs() {
        int[] icon = icon(192, 0xffffffff, 0xff102030);
        assertTrue(IconSetFile.pack("", icon).data().remaining() < icon.length * 4 / 2);
        int[] photo = new Random(1).ints(36_864).toArray();
        assertEquals(photo.length * 4 + 4, IconSetFile.pack("", photo).data().remaining());
    }

    private Map<String, IconSetFile.Packed> three() {
        Map<String, IconSetFile.Packed> set = new LinkedHashMap<>();
        set.put("ząb", IconSetFile.pack("one", icon(96, -1, 0xff000001)));
        set.put("b", IconSetFile.pack("two", new int[0]));
        set.put("c", IconSetFile.pack("three", icon(144, 0xff00ff00, 0xff000003)));
        return set;
    }

    /** As the set is written: the picture used last comes first. */
    private void write(Map<String, IconSetFile.Packed> set) throws IOException {
        List<String> keys = new java.util.ArrayList<>(set.keySet());
        java.util.Collections.reverse(keys);
        try (IconSetFile.Writer writer = new IconSetFile.Writer(file, "launcher 1")) {
            for (String key : keys) writer.add(key, set.get(key));
            assertEquals(set.size(), writer.size());
            writer.finish();
        }
    }

    @Test
    void aFileThatIsNotFinishedLeavesTheOldOne() throws IOException {
        write(three());
        try (IconSetFile.Writer writer = new IconSetFile.Writer(file, "launcher 1")) {
            writer.add("d", IconSetFile.pack("four", new int[] {1}));
        }
        assertEquals(three().keySet(), IconSetFile.read(file, "launcher 1").keySet());
        assertEquals(1, dir.list().length);
    }

    @Test
    void theSetIsReadBackInItsOrderAndCanBeWrittenFromTheFileItself() throws IOException {
        write(three());
        Map<String, IconSetFile.Packed> read = IconSetFile.read(file, "launcher 1");
        assertEquals(List.of("ząb", "b", "c"), List.copyOf(read.keySet()));
        assertEquals("three", read.get("c").stamp());
        assertArrayEquals(icon(96, -1, 0xff000001), IconSetFile.unpack(read.get("ząb")));
        assertEquals(0, IconSetFile.unpack(read.get("b")).length);

        // Written again from what is mapped from the file that is replaced
        read.remove("b");
        read.put("d", IconSetFile.pack("four", new int[] {1, 2, 3}));
        write(read);
        Map<String, IconSetFile.Packed> again = IconSetFile.read(file, "launcher 1");
        assertEquals(List.of("ząb", "c", "d"), List.copyOf(again.keySet()));
        assertArrayEquals(icon(144, 0xff00ff00, 0xff000003), IconSetFile.unpack(again.get("c")));
        assertArrayEquals(icon(144, 0xff00ff00, 0xff000003), IconSetFile.unpack(read.get("c")));
        assertArrayEquals(new int[] {1, 2, 3}, IconSetFile.unpack(again.get("d")));
        assertEquals(1, dir.list().length, "nothing else is left behind");
    }

    @Test
    void anotherLaunchersSetAndNoFileAreEmpty() throws IOException {
        assertTrue(IconSetFile.read(file, "").isEmpty());
        write(three());
        assertTrue(IconSetFile.read(file, "launcher 2").isEmpty());
    }

    /** The power goes away in a car: whatever is on the flash then, no icon with a hole in it is shown. */
    @Test
    void whatIsDamagedIsNotThere() throws IOException {
        write(three());
        byte[] whole = Files.readAllBytes(file.toPath());
        Map<String, int[]> right = new LinkedHashMap<>();
        three().forEach((key, picture) -> right.put(key, IconSetFile.unpack(picture)));
        Random random = new Random(3);
        for (int i = 0; i < 300; i++) {
            byte[] damaged = whole.clone();
            int from = i < 60 ? i : random.nextInt(whole.length);
            for (int k = from; k < Math.min(whole.length, from + 1 + random.nextInt(64)); k++) damaged[k] = 0;
            if (i % 3 == 0) damaged = java.util.Arrays.copyOf(damaged, random.nextInt(whole.length));
            Files.write(file.toPath(), damaged);
            IconSetFile.read(file, "launcher 1").forEach((key, picture) -> {
                int[] pixels = IconSetFile.unpack(picture);
                if (pixels != null) assertArrayEquals(right.get(key), pixels);
            });
        }
        try (RandomAccessFile bytes = new RandomAccessFile(file, "rw")) {
            bytes.setLength(0);
            bytes.write(whole, 0, whole.length - 4);
        }
        Map<String, IconSetFile.Packed> cut = IconSetFile.read(file, "launcher 1");
        assertTrue(cut.isEmpty() || IconSetFile.unpack(cut.get("c")) == null);
        assertNull(IconSetFile.unpack(new IconSetFile.Packed("", 9, 0, java.nio.ByteBuffer.allocate(8))));
    }
}
