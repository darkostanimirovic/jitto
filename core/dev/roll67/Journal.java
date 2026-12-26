package dev.roll67;

import java.io.*;
import java.util.Arrays;
import java.util.zip.CRC32;

/** Alternate short, checksummed records on the same SD card as the photos. */
final class Journal {
    private static final int MAGIC = 0x52363701;
    private final File dir;
    Journal(File dir) { this.dir = dir; }

    private File slot(long version) { return new File(dir, "STATE" + (version & 1) + ".BIN"); }

    Roll load() throws IOException {
        Roll a = read(slot(0)), b = read(slot(1));
        if (a != null || b != null) return b == null || (a != null && a.revision > b.revision) ? a : b;
        String[] contents = dir.list();
        if (contents == null || contents.length != 0) throw new IOException("Check roll records");
        Roll first = new Roll();
        save(first);
        return first;
    }

    void save(Roll r) throws IOException {
        if (!r.valid()) throw new IOException("Invalid roll");
        File target = slot(r.revision);
        byte[] bytes = encode(r);
        FileOutputStream out = new FileOutputStream(target);
        try {
            out.write(bytes);
            out.flush();
        } finally { out.close(); }
        Crop.flush(target);
        Roll saved = read(target);
        if (saved == null || !Arrays.equals(bytes, encode(saved))) throw new IOException("Roll write failed");
    }

    private static byte[] encode(Roll r) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(bytes);
        d.writeInt(MAGIC);
        d.writeLong(r.revision);
        d.writeInt(r.number); d.writeInt(r.taken);
        d.writeInt(r.day); d.writeInt(r.daily);
        d.writeBoolean(r.wind); d.writeLong(r.until); d.writeByte(r.format.ordinal());
        d.writeLong(r.ticket); d.writeInt(r.shotDay);
        // 0..2 are legacy / single output, 3..5 are import, 6 is a pair of crops.
        int kind = r.rawOnly ? 2 : r.raw ? 1 : 0;
        d.writeByte(r.pair ? 6 : r.deferred ? 3 + kind : kind);
        d.writeInt(r.beforeCount); d.writeLong(r.beforeHash);
        d.writeLong(r.cropLength); d.writeLong(r.cropCrc);
        if (r.pair) { d.writeLong(r.pairLength); d.writeLong(r.pairCrc); }
        CRC32 crc = new CRC32();
        crc.update(bytes.toByteArray());
        d.writeInt((int)crc.getValue());
        return bytes.toByteArray();
    }

    private static Roll read(File file) throws IOException {
        if (!file.exists() || file.length() < 8 || file.length() > 128) return null;
        byte[] bytes = new byte[(int)file.length()];
        DataInputStream in = new DataInputStream(new FileInputStream(file));
        try { in.readFully(bytes); } finally { in.close(); }
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, bytes.length - 4);
        DataInputStream d = new DataInputStream(new ByteArrayInputStream(bytes));
        try {
            if (d.readInt() != MAGIC) return null;
            Roll r = new Roll();
            r.revision = d.readLong();
            r.number = d.readInt(); r.taken = d.readInt();
            r.day = d.readInt(); r.daily = d.readInt();
            r.wind = d.readBoolean(); r.until = d.readLong();
            int f = d.readUnsignedByte();
            if (f >= Roll.Format.values().length) return null;
            r.format = Roll.Format.values()[f];
            r.ticket = d.readLong(); r.shotDay = d.readInt();
            int storage = d.readUnsignedByte();
            if (storage > 6) return null;
            r.pair = storage == 6;
            r.deferred = storage >= 3 && !r.pair;
            storage = r.pair ? 1 : storage % 3;
            r.rawOnly = storage == 2;
            r.raw = storage == 1;
            r.beforeCount = d.readInt(); r.beforeHash = d.readLong();
            r.cropLength = d.readLong(); r.cropCrc = d.readLong();
            if (r.pair) { r.pairLength = d.readLong(); r.pairCrc = d.readLong(); }
            return d.readInt() == (int)crc.getValue() && d.available() == 0 && r.valid() ? r : null;
        } catch (EOFException partial) { return null; }
    }
}
