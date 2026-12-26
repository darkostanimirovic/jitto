package dev.roll67;

import java.io.*;
import java.util.zip.CRC32;

final class Crop {
    static { System.loadLibrary("roll67"); }
    static void checkLibrary() { /* Force library loading before the shutter is available. */ }
    private static native long encode(String source, String temporary, int x, int y, boolean film);
    static native int preview(byte[] header, int offset, int length, boolean thumb, boolean landscape);

    static long write(File jpeg, File tmp, Roll.Format format) throws IOException {
        long crc = encode(jpeg.getPath(), tmp.getPath(), format.x, format.y,
                format == Roll.Format.FILM || format == Roll.Format.SENSOR);
        if (crc < 0) throw new IOException("Check JPEG and free space");
        flush(tmp);
        RandomAccessFile out = new RandomAccessFile(tmp, "r");
        try {
            if (out.length() < 4 || out.readUnsignedShort() != 0xffd8) throw new IOException("Invalid crop");
            out.seek(out.length() - 2);
            if (out.readUnsignedShort() != 0xffd9) throw new IOException("Short crop");
        } finally { out.close(); }
        return crc;
    }

    static long checksum(File f) throws IOException {
        CRC32 crc = new CRC32();
        FileInputStream in = new FileInputStream(f);
        try {
            // Import receipts are only tens of bytes. Keep the large read size for images.
            byte[] buf = new byte[(int)Math.max(1, Math.min(f.length(), 131072))];
            int n;
            while ((n = in.read(buf)) != -1) crc.update(buf, 0, n);
        } finally { in.close(); }
        return crc.getValue();
    }

    private static native boolean flushFile(String path);

    static void flush(File file) throws IOException {
        if (!flushFile(file.getPath())) throw new IOException("SD write failed");
    }
}
