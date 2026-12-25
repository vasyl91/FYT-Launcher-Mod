package com.android.launcher66;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

/**
 * The file in which a set of finished icons outlives the launcher (the owner, 2026-12-25: the form that is restored the
 * fastest after a reboot; IconSet).
 *
 * <p>The rules:
 * <ul>
 *   <li><b>One file for the whole set.</b> It is opened once and mapped into memory, and only its table is read then. Of the
 *       pictures only those that are asked for are read, and none of the apps nor the icon pack is opened.</li>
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
            if (all.getInt(0) != FORMAT) return pictures;
            byte[] table = new byte[Math.min(all.getInt(8), all.capacity())];
            part(all, all.getInt(4), table.length).get(table);
            CRC32 crc = new CRC32();
            crc.update(table);
            if ((int) crc.getValue() != all.getInt(12)) return pictures;
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(table));
            if (!stamp.equals(in.readUTF())) return pictures;
            for (int left = in.readInt(); left > 0; left--) {
                String key = in.readUTF(), made = in.readUTF();
                int pixels = in.readInt(), check = in.readInt(), start = in.readInt(), length = in.readInt();
                if (pixels < 0 || pixels > MOST_PIXELS) throw new IOException("a damaged table");
                pictures.put(key, new Packed(made, pixels, check, part(all, start, length)));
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

    /**
     * Writes a new file beside the one that is there, a picture at a time so that they never are in memory together, and puts
     * it in its place at the end. The pictures may be from the old one.
     */
    static final class Writer implements Closeable {
        private final File file, temp;
        private final String stamp;
        private final FileChannel channel;
        private final List<byte[]> entries = new ArrayList<>();
        private int end = HEADER;
        private boolean finished;

        Writer(File file, String stamp) throws IOException {
            this.file = file;
            this.stamp = stamp;
            temp = new File(file.getPath() + ".tmp");
            channel = FileChannel.open(temp.toPath(), StandardOpenOption.WRITE, StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING);
            write(ByteBuffer.allocate(HEADER));
        }

        /** The one that was used last comes first. */
        void add(String key, Packed picture) throws IOException {
            ByteArrayOutputStream entry = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(entry);
            out.writeUTF(key);
            out.writeUTF(picture.stamp);
            out.writeInt(picture.pixels);
            out.writeInt(picture.crc);
            out.writeInt(end);
            out.writeInt(picture.data.remaining());
            entries.add(entry.toByteArray());
            // Whole words only, so every picture begins on one
            end += picture.data.remaining();
            write(picture.data.duplicate());
        }

        void finish() throws IOException {
            ByteArrayOutputStream table = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(table);
            out.writeUTF(stamp);
            out.writeInt(entries.size());
            for (int i = entries.size() - 1; i >= 0; i--) out.write(entries.get(i));
            CRC32 crc = new CRC32();
            crc.update(table.toByteArray());
            write(ByteBuffer.wrap(table.toByteArray()));
            ByteBuffer header = ByteBuffer.allocate(HEADER).order(ByteOrder.LITTLE_ENDIAN);
            header.asIntBuffer().put(new int[] {FORMAT, end, table.size(), (int) crc.getValue()});
            channel.position(0);
            write(header);
            // Before it takes the place of the old one: a new name must not come to the flash before what it stands for
            channel.force(true);
            channel.close();
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            finished = true;
        }

        int size() {
            return entries.size();
        }

        private void write(ByteBuffer data) throws IOException {
            while (data.hasRemaining()) channel.write(data);
        }

        /** Without {@link #finish} the old file stays. */
        @Override
        public void close() throws IOException {
            if (finished) return;
            channel.close();
            Files.deleteIfExists(temp.toPath());
        }
    }
}
