package dev.jitto.camera;

import java.io.*;

/** Check the A6300's compressed full-sensor strip in the TIFF SubIFD. Never modify it. */
final class Raw {
    private static int u16(byte[] b, int i) {
        return (b[i] & 255) | ((b[i + 1] & 255) << 8);
    }

    private static long u32(byte[] b, int i) {
        return u16(b, i) + 65536L * u16(b, i + 2);
    }

    private static byte[] entries(RandomAccessFile in, long pos) throws IOException {
        if (pos < 8 || pos > in.length() - 2) return new byte[0];
        in.seek(pos);
        int count = in.readUnsignedByte() + 256 * in.readUnsignedByte();
        if (count > 256 || pos + 2 + count * 12 > in.length()) return new byte[0];
        byte[] bytes = new byte[count * 12];
        in.readFully(bytes);
        return bytes;
    }

    private static long tag(byte[] entries, int tag) {
        for (int i = 0; i < entries.length; i += 12) {
            if (u16(entries, i) != tag || u32(entries, i + 4) != 1) continue;
            int type = u16(entries, i + 2);
            if (type == 3) return u16(entries, i + 8);
            if (type == 4) return u32(entries, i + 8);
        }
        return -1;
    }

    static File companion(File jpeg) {
        String path = jpeg.getPath();
        return new File(path.substring(0, path.length() - 3) + "ARW");
    }

    static boolean completeFile(File raw) throws IOException {
        if (raw.length() < 6048L * 4024) return false;
        // FAT can report the final length while the last ARW2 blocks are still zero-filled.
        RandomAccessFile in = new RandomAccessFile(raw, "r");
        try {
            long start = strip(in);
            if (start <= 0) return false;
            byte[] tail = new byte[4096];
            in.seek(start + 6048L * 4024 - tail.length);
            in.readFully(tail);
            for (byte b : tail) if (b != 0) return true;
            return false;
        } finally { in.close(); }
    }

    static long strip(File raw) throws IOException {
        if (raw.length() < 6048L * 4024) return -1;
        RandomAccessFile in = new RandomAccessFile(raw, "r");
        try { return strip(in); } finally { in.close(); }
    }

    static long strip(RandomAccessFile in) throws IOException {
        if (in.length() < 6048L * 4024) return -1;
        byte[] header = new byte[8];
        in.readFully(header);
        if (u32(header, 0) != 0x002a4949) return -1;
        byte[] root = entries(in, u32(header, 4));
        byte[] sensor = entries(in, tag(root, 330));
        long offset = tag(sensor, 273), bytes = tag(sensor, 279);
        return tag(sensor, 256) == 6048 && tag(sensor, 257) == 4024
            && tag(sensor, 262) == 32803 && offset >= 8
            && bytes == 6048L * 4024 && offset <= in.length() - bytes ? offset : -1;
    }
}
