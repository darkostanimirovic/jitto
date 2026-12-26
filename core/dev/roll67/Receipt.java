package dev.roll67;

import java.io.*;
import java.util.zip.CRC32;

/** A small, checksummed link to one Sony exposure, shared with the desktop importer. */
final class Receipt {
    private static final int PORTRAIT = 0x52364901, SENSOR = 0x52364902;
    final Roll.Format format;
    final File[] sources;

    private Receipt(Roll.Format format, File[] sources) {
        this.format = format;
        this.sources = sources;
    }

    // Follow segment lengths to the baseline frame header. Never decode 24 MP on the camera.
    static boolean completeJpeg(File source) throws IOException {
        if (source.length() < 16) return false;
        RandomAccessFile f = new RandomAccessFile(source, "r");
        try {
            // Sony can pad a JPEG to a sector boundary after the end marker.
            byte[] tail = new byte[(int)Math.min(f.length(), 65538)];
            f.seek(f.length() - tail.length);
            f.readFully(tail);
            int end = tail.length - 1;
            while (end > 0 && tail[end] == 0) end--;
            if (end < 1 || (tail[end] & 255) != 0xd9 || (tail[end - 1] & 255) != 0xff) return false;
            f.seek(0);
            if (f.readUnsignedShort() != 0xffd8) return false;
            for (int i = 0; i < 128; i++) {
                if (f.readUnsignedByte() != 255) return false;
                int type = f.readUnsignedByte();
                while (type == 255) type = f.readUnsignedByte();
                int n = f.readUnsignedShort();
                if (n < 2 || f.getFilePointer() + n - 2 > f.length()) return false;
                if (type == 192) return n == 17 && f.readUnsignedByte() == 8
                    && f.readUnsignedShort() == 4000 && f.readUnsignedShort() == 6000
                    && f.readUnsignedByte() == 3;
                if (type == 218 || type == 217) return false;
                f.seek(f.getFilePointer() + n - 2);
            }
            return false;
        } catch (EOFException e) { return false; }
        finally { f.close(); }
    }

    // Catch renamed/reused DCF files without rereading 25 MB. A sample is not a full integrity check.
    private static int sample(File file) throws IOException {
        RandomAccessFile in = new RandomAccessFile(file, "r");
        try {
            CRC32 crc = new CRC32();
            byte[] b = new byte[4096];
            for (int i = 0; i < 3; i++) {
                in.seek((in.length() - b.length) * i / 2);
                in.readFully(b);
                crc.update(b);
            }
            return (int)crc.getValue();
        } finally { in.close(); }
    }

    static long write(File source, File raw, File temp, Roll.Format format) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream data = new DataOutputStream(bytes);
        data.writeInt(format == Roll.Format.SENSOR ? SENSOR : PORTRAIT);
        data.writeBoolean(raw != null);
        data.writeUTF(source.getParentFile().getName() + "/" + source.getName());
        data.writeLong(source.length());
        data.writeInt(sample(source));
        if (raw != null) {
            data.writeLong(raw.length());
            data.writeInt(sample(raw));
        }
        CRC32 crc = new CRC32();
        crc.update(bytes.toByteArray());
        data.writeInt((int)crc.getValue());
        byte[] record = bytes.toByteArray();
        FileOutputStream out = new FileOutputStream(temp);
        try { out.write(record); } finally { out.close(); }
        Crop.flush(temp);
        crc.reset();
        crc.update(record);
        return crc.getValue();
    }

    static Receipt read(File record, File card) throws IOException {
        if (record.length() < 4 || record.length() > 128) throw new IOException("Invalid receipt");
        byte[] bytes = new byte[(int)record.length()];
        DataInputStream in = new DataInputStream(new FileInputStream(record));
        try { in.readFully(bytes); } finally { in.close(); }
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, bytes.length - 4);
        DataInputStream data = new DataInputStream(new ByteArrayInputStream(bytes));
        int version = data.readInt();
        if (version != PORTRAIT && version != SENSOR) throw new IOException("Unknown receipt");
        boolean pair = data.readBoolean();
        String name = data.readUTF();
        if (!name.matches("(?i)[0-9]{3}[a-z0-9_]{5}/[a-z0-9_]{8}[.](JPG|ARW)")
                || (pair && !name.toUpperCase(java.util.Locale.US).endsWith(".JPG")))
            throw new IOException("Invalid Sony path");
        File first = new File(new File(card, "DCIM"), name);
        File[] sources = pair ? new File[]{first, Raw.companion(first)} : new File[]{first};
        File folder = new File(new File(card.getCanonicalFile(), "DCIM"), first.getParentFile().getName());
        for (File source : sources) {
            if (!source.getCanonicalFile().equals(new File(folder, source.getName())) || !source.isFile()
                    || source.length() != data.readLong() || sample(source) != data.readInt())
                throw new IOException("Missing or changed Sony original " + source);
        }
        if (data.readInt() != (int)crc.getValue() || data.available() != 0)
            throw new IOException("Damaged receipt");
        return new Receipt(version == SENSOR ? Roll.Format.SENSOR : Roll.Format.FILM, sources);
    }
}
