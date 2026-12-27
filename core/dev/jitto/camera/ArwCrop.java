package dev.jitto.camera;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.zip.CRC32;

/** A single compressed Sony ARW2 strip. Each 32-column pair of blocks is independent. */
final class ArwCrop {
    // The viewfinder turns with the body. Keep the crop in native sensor coordinates.
    static final int X = 768, Y = 92, WIDTH = 4480, HEIGHT = 3840;
    private static final int STRIDE = 6048, ROWS = 4024;
    private final ByteBuffer data;

    private static void require(boolean ok) throws IOException {
        if (!ok) throw new IOException("Unsupported Sony ARW layout");
    }

    private int u16(int pos) throws IOException {
        require(pos >= 0 && pos <= data.limit() - 2);
        return data.getShort(pos) & 65535;
    }

    private int offset(int pos, int bytes) throws IOException {
        int at = data.getInt(pos);
        require(at >= 8 && bytes >= 0 && at <= data.limit() - bytes);
        return at;
    }

    private int end(int dir) throws IOException {
        int n = u16(dir);
        require(n > 0 && n <= 256 && dir + 2 + n * 12 <= data.limit() - 4);
        return dir + 2 + n * 12;
    }

    private int tag(int dir, int id, int type, int count) throws IOException {
        int end = end(dir);
        for (int p = dir + 2; p < end; p += 12) {
            if (u16(p) != id) continue;
            require(u16(p + 2) == type && (count < 0 || data.getInt(p + 4) == count));
            return p + 8;
        }
        throw new IOException("Missing Sony ARW tag " + id);
    }

    private String text(int dir, int id) throws IOException {
        int field = tag(dir, id, 2, -1);
        int count = data.getInt(field - 4);
        // The supported Sony make and model strings all live outside the four-byte field.
        require(count > 4 && count <= 32);
        int start = offset(field, count);
        require(data.get(start + count - 1) == 0);
        return new String(data.array(), start, count - 1, "US-ASCII");
    }

    // Only combinations verified against originals in tests/sony_raw.py.
    private static boolean supported(String model, int bits) {
        if ("ILCE-6300".equals(model) || "ILCE-6500".equals(model)) return bits == 12 || bits == 14;
        return ("ILCE-6000".equals(model) && bits == 12) || ("ILCE-7".equals(model) && bits == 14);
    }

    private void preview(int dir, boolean thumb) throws IOException {
        int sizeTag = tag(dir, 514, 4, 1);
        int size = data.getInt(sizeTag);
        int start = offset(tag(dir, 513, 4, 1), size);
        require(size > 32 && start > end(dir) && u16(start) == 0xd8ff);
        int length = Crop.preview(data.array(), start, size, thumb);
        require(length > 0 && length <= size);
        Arrays.fill(data.array(), start + length, start + size, (byte)0);
        data.putInt(sizeTag, length);
    }

    private ArwCrop(byte[] header) throws IOException {
        data = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
        int main = offset(4, 2);
        int sensor = offset(tag(main, 330, 4, 1), 2);
        int bits = u16(tag(sensor, 258, 3, 1));
        if (!"SONY".equals(text(main, 271)) || !supported(text(main, 272), bits))
            throw new IOException("Unsupported Sony camera or RAW bit depth");
        require(u16(tag(sensor, 259, 3, 1)) == 32767 && u16(tag(sensor, 277, 3, 1)) == 1
                && u16(tag(sensor, 262, 3, 1)) == 32803 && data.getInt(tag(sensor, 279, 4, 1)) == STRIDE * ROWS
                && u16(tag(sensor, 256, 3, 1)) == STRIDE && u16(tag(sensor, 257, 3, 1)) == ROWS
                && data.getInt(tag(sensor, 33421, 3, 2)) == 0x00020002
                && u16(tag(sensor, 278, 3, 1)) == ROWS && data.getInt(tag(sensor, 33422, 1, 4)) == 0x02010100);
        data.putShort(tag(sensor, 256, 3, 1), (short)WIDTH);
        data.putShort(tag(sensor, 257, 3, 1), (short)HEIGHT);
        data.putShort(tag(sensor, 278, 3, 1), (short)HEIGHT);
        data.putInt(tag(sensor, 279, 4, 1), WIDTH * HEIGHT);
        int exif = offset(tag(main, 34665, 4, 1), 2);
        data.putInt(tag(exif, 40962, 4, 1), WIDTH);
        data.putInt(tag(exif, 40963, 4, 1), HEIGHT);
        int sony = offset(tag(exif, 37500, 7, -1), 2);
        int full = offset(tag(sony, 0xb02b, 4, 2), 8);
        int small = offset(tag(sony, 0xb02c, 4, 2), 8);
        require(data.getInt(full) == 4000 && data.getInt(full + 4) == 6000);
        data.putInt(full, HEIGHT).putInt(full + 4, WIDTH);
        data.putInt(small, 1032).putInt(small + 4, 1204);
        preview(main, false);
        preview(offset(end(main), 2), true);
    }

    static long write(File source, File tmp) throws IOException {
        CRC32 crc = new CRC32();
        RandomAccessFile in = new RandomAccessFile(source, "r");
        try {
            long strip = Raw.strip(in);
            require(strip >= 8 && strip <= 4 * 1024 * 1024);
            in.seek(0);
            byte[] header = new byte[(int)strip];
            in.readFully(header);
            new ArwCrop(header);
            in.seek(strip + Y * STRIDE);
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                crc.update(header);
                out.write(header);
                byte[] rows = new byte[32 * STRIDE];
                for (int row = 0; row < HEIGHT; row += 32) {
                    int n = Math.min(32, HEIGHT - row);
                    in.readFully(rows, 0, n * STRIDE);
                    for (int i = 0; i < n; i++)
                        System.arraycopy(rows, i * STRIDE + X, rows, i * WIDTH, WIDTH);
                    crc.update(rows, 0, n * WIDTH);
                    out.write(rows, 0, n * WIDTH);
                }
            } finally { out.close(); }
            require(tmp.length() == strip + WIDTH * HEIGHT);
        } finally { in.close(); }
        Crop.flush(tmp);
        return crc.getValue();
    }
}
