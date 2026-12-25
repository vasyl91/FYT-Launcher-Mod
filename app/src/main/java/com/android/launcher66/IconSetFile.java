package com.android.launcher66;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.CRC32;

/**
 * The file in which a set of finished icons outlives the launcher (the owner, 2026-12-26: the form that is restored the
 * fastest after a reboot; IconSet).
 *
 * <p>The rules:
 * <ul>
 *   <li><b>One file for the whole set.</b> It is opened once and mapped into memory, with a table of the pictures at its
 *       beginning: only the pictures that are asked for are read, and none of the apps nor the icon pack is opened.</li>
 *   <li><b>The pixels are kept as a bitmap has them in memory</b>, so that nothing is decoded or converted. Only a pixel that
 *       repeats is written once with its count, which is what most of an icon in two colours is: it takes a third of the
 *       space or less, and to fill the run is faster than to read it. Read back like this an icon was there three to four
 *       times as fast as from a PNG, and eight times as fast as it was made.</li>
 *   <li>A file is replaced as a whole or not at all, also when the power goes away meanwhile, as it does in a car. The table
 *       and every picture have their checksum. What is damaged is not there, and the icon is made again.</li>
 * </ul>
 * Plain Java, never on the main thread.
 */
final class IconSetFile {
    /** To be changed with the form of the file. The pictures of another build of the launcher are not used anyway (IconSet). */
    private static final int FORMAT = 0x49435301;
    private static final int HEADER = 16;
    /** Fewer equal pixels in a row are cheaper to write out. */
    private static final int LEAST_RUN = 3;
    private static final int MOST_PIXELS = 512 * 512;

    /** A picture as it is in the file, and what it was made from. */
    record Packed(String stamp, int pixels, int crc, ByteBuffer data) {}

    private IconSetFile() {
    }

    /**
     * Runs and pixels as they are, each behind a count: a positive one says how often the next pixel comes, a negative one
     * how many different pixels follow.
     */
    static Packed pack(String stamp, int[] pixels) {
        int[] out = new int[pixels.length + pixels.length / LEAST_RUN + 2];
        int end = 0, plain = 0, at = 0;
        while (at < pixels.length) {
            int next = at + 1;
            while (next < pixels.length && pixels[next] == pixels[at]) next++;
            if (next - at >= LEAST_RUN) {
                end = copy(pixels, plain, at, out, end);
                out[end++] = next - at;
                out[end++] = pixels[at];
                plain = next;
            }
            at = next;
        }
        end = copy(pixels, plain, at, out, end);
        ByteBuffer data = ByteBuffer.allocate(4 * end).order(ByteOrder.LITTLE_ENDIAN);
        data.asIntBuffer().put(out, 0, end);
        return new Packed(stamp, pixels.length, crc(data), data);
    }

    private static int copy(int[] pixels, int from, int to, int[] out, int end) {
        if (from == to) return end;
        out[end++] = from - to;
        System.arraycopy(pixels, from, out, end, to - from);
        return end + to - from;
    }

    /** The pixels, or null when the file is damaged there. */
    static int[] unpack(Packed picture) {
        try {
            if (crc(picture.data) != picture.crc) return null;
            IntBuffer words = picture.data.duplicate().order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
            int[] in = new int[words.remaining()], pixels = new int[picture.pixels];
            words.get(in);
            int at = 0;
            for (int i = 0; i < in.length; ) {
                int count = in[i++];
                if (count > 0) {
                    Arrays.fill(pixels, at, at += count, in[i++]);
                } else if (count < 0) {
                    System.arraycopy(in, i, pixels, at, -count);
                    i -= count;
                    at -= count;
                } else {
                    return null;
                }
            }
            return at == pixels.length ? pixels : null;
        } catch (RuntimeException damaged) {
            return null;
        }
    }

    private static int crc(ByteBuffer data) {
        CRC32 crc = new CRC32();
        crc.update(data.duplicate());
        return (int) crc.getValue();
    }

    /** The pictures of the file by their keys, the one used longest ago first; none when it is another set's or not there. */
    static Map<String, Packed> read(File file, String stamp) {
        Map<String, Packed> pictures = new LinkedHashMap<>();
        try (FileChannel channel = FileChannel.open(file.toPath(), StandardOpenOption.READ)) {
            ByteBuffer all = channel.map(FileChannel.MapMode.READ_ONLY, 0, channel.size()).order(ByteOrder.LITTLE_ENDIAN);
            int table = all.getInt(4);
            if (all.getInt(0) != FORMAT || table <= 0 || table > all.capacity() - HEADER) return pictures;
            byte[] bytes = new byte[table];
            part(all, HEADER, table).get(bytes);
            CRC32 crc = new CRC32();
            crc.update(bytes);
            if ((int) crc.getValue() != all.getInt(8)) return pictures;
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
            if (!stamp.equals(in.readUTF())) return pictures;
            int start = start(table);
            for (int left = in.readInt(); left > 0; left--) {
                String key = in.readUTF(), made = in.readUTF();
                int pixels = in.readInt(), check = in.readInt(), length = in.readInt();
                if (pixels < 0 || pixels > MOST_PIXELS || length < 0) throw new IOException("a damaged table");
                pictures.put(key, new Packed(made, pixels, check, part(all, start, length)));
                start += length;
            }
        } catch (IOException | RuntimeException unavailable) {
            // No file yet, or a damaged one: every picture is made again
            pictures.clear();
        }
        return pictures;
    }

    /** As a Buffer: the methods that give back a ByteBuffer are missing in Android 8. */
    private static ByteBuffer part(ByteBuffer all, int from, int length) {
        Buffer view = all.duplicate();
        view.limit(from + length);
        view.position(from);
        return ((ByteBuffer) view).slice();
    }

    /** Replaces the file. The pictures may be from the one that is there now. */
    static void write(File file, String stamp, Map<String, Packed> pictures) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeUTF(stamp);
        out.writeInt(pictures.size());
        for (Map.Entry<String, Packed> entry : pictures.entrySet()) {
            Packed picture = entry.getValue();
            out.writeUTF(entry.getKey());
            out.writeUTF(picture.stamp);
            out.writeInt(picture.pixels);
            out.writeInt(picture.crc);
            out.writeInt(picture.data.remaining());
        }
        int table = bytes.size();
        CRC32 crc = new CRC32();
        crc.update(bytes.toByteArray());
        ByteBuffer front = ByteBuffer.allocate(start(table)).order(ByteOrder.LITTLE_ENDIAN);
        front.putInt(FORMAT).putInt(table).putInt((int) crc.getValue()).putInt(0).put(bytes.toByteArray());
        ((Buffer) front).rewind();
        File temp = new File(file.getPath() + ".tmp");
        try (FileChannel channel = FileChannel.open(temp.toPath(), StandardOpenOption.WRITE, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING)) {
            write(channel, front);
            for (Packed picture : pictures.values()) write(channel, picture.data.duplicate());
            // Before it takes the place of the old one: a new name must not come to the flash before what it stands for
            channel.force(true);
        } catch (IOException | RuntimeException failed) {
            Files.deleteIfExists(temp.toPath());
            throw failed;
        }
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    private static void write(FileChannel channel, ByteBuffer data) throws IOException {
        while (data.hasRemaining()) channel.write(data);
    }

    /** The pictures begin on a whole word, as it is their words that are read. */
    private static int start(int table) {
        return HEADER + table + 3 & ~3;
    }
}
