package dev.roll67;

import java.io.*;
import java.util.Locale;

/** Also runs on API 10 against the installed ARM library. No mocks of the card or codec. */
public final class Checks {
    private static int checks;
    private static final class Time implements Session.Clock {
        int day = 20270112;
        long ms = 1800000000000L;
        public long now() { return ms; }
        public int day() { return day; }
    }
    static void check(boolean result, String label) {
        if (!result) throw new AssertionError(label);
        checks++;
    }
    private static void copy(File from, File to, int limit) throws IOException {
        FileInputStream in = new FileInputStream(from);
        try {
            FileOutputStream out = new FileOutputStream(to);
            try {
                byte[] b = new byte[65536];
                int n;
                while (limit > 0 && (n = in.read(b, 0, Math.min(limit, b.length))) != -1) {
                    out.write(b, 0, n);
                    limit -= n;
                }
            } finally { out.close(); }
        } finally { in.close(); }
    }
    private static File card(File root, String name) {
        File card = new File(root, name);
        check(new File(card, "DCIM/100MSDCF").mkdirs(), "fresh card " + name);
        return card;
    }
    private static File photo(File card, int n) {
        return new File(card, String.format(Locale.US, "DCIM/100MSDCF/DSC%05d.JPG", n));
    }
    private static void entry(RandomAccessFile f, int tag, int value) throws IOException {
        f.writeShort(Short.reverseBytes((short)tag));
        f.writeShort(Short.reverseBytes((short)4));
        f.writeInt(Integer.reverseBytes(1));
        f.writeInt(Integer.reverseBytes(value));
    }
    private static void controls() {
        check(Controls.loupeLevel(null) == 0, "no advertised loupe");
        check(Controls.loupeLevel(java.util.Arrays.asList(-1, 0, null)) == 0, "invalid loupe IDs");
        check(Controls.loupeLevel(java.util.Arrays.asList(0, 200, 100)) == 100, "first fixed magnification");
        Controls c = new Controls();
        check(c.shutter(true, false, true), "press");
        check(!c.shutter(true, false, true), "held");
        check(!c.shutter(false, false, true), "release");
        check(!c.shutter(true, true, true), "repeat");
        Roll r = new Roll().reserve(20270112, false, 0, 0);
        check(r.commit(r.ticket, 0) == r && !r.ready(), "cannot count a press");
        r = r.prepared(r.ticket, 123, 44).commit(r.ticket, 0);
        check(!c.turn(true, 1, r, 0, false) && c.clicks == 0, "held dial");
        c.shutter(false, false, false);
        check(!c.turn(true, 2, r, 0, false), "first click");
        check(!c.turn(true, 2, r, 0, false) && c.clicks == 1, "duplicate dial event");
        check(!c.turn(false, 3, r, 0, false) && c.clicks == 0, "reverse");
        check(Roll.CLICKS == 12, "twelve clockwise clicks per wind");
        for (int i = 1; i < Roll.CLICKS; i++)
            check(!c.turn(true, i + 3, r, 0, false) && c.clicks == i, "locked through notch " + i);
        check(c.turn(true, Roll.CLICKS + 3, r, 0, false) && c.clicks == 0, "last click advances once");
        Roll pending = new Roll().reserve(20270112, false, 0, 0);
        for (int n = 1; n <= Roll.CLICKS + 1; n++)
            check(!c.turn(true, 30 + n, pending, 0, true), "dial cannot arm during save");
        check(c.clicks == Roll.CLICKS && !pending.ready(), "bank one full wind while saving");
        check(c.saved(pending.prepared(pending.ticket, 1, 2).commit(pending.ticket, 0)) && c.clicks == 0, "use banked wind once");
        c.turn(true, 59, pending, 0, true);
        check(!c.saved(pending.prepared(pending.ticket, 1, 2).commit(pending.ticket, 0)) && c.clicks == 1, "partial survives commit");
        pending.taken = 9;
        c.turn(true, 60, pending, 0, true);
        check(c.clicks == 0, "no early wind on frame ten");
        check(Meter.read(null) == null && Meter.read(new short[256]) == null, "no invented reading");
        short[] bins = new short[256];
        bins[128] = (short)40000;
        Meter normal = Meter.read(bins);
        check(!normal.high && !normal.low && normal.position == 128, "unsigned histogram");
        bins[255] = 400;
        check(Meter.read(bins).high && !Meter.read(bins).low, "bright warning");
        bins[0] = 500;
        check(Meter.read(bins).low && Meter.read(bins).high, "both extremes");
    }
    private static void frames() {
        StillFrame wideLarge = new StillFrame("16:9", "large", "6000x3376");
        Setup setup = new Setup(wideLarge, "single", "raw");
        String[] changes = setup.directions();
        check(changes.length == 2 && changes[0].contains("16:9") && changes[0].contains("3:2")
              && changes[1].contains("ARW only"),
              "show both 16:9 and RAW on one screen");
        check(!setup.ready() && setup.canApply() && setup.storage.equals("raw"), "keep RAW");
        check(!new Setup(wideLarge, "burst", "raw").canApply(), "manual drive selection");
        check(!new Setup(wideLarge, "single", null).canApply(), "unknown storage");
        check(new Setup(wideLarge, "single", "jpeg").canApply(), "keep JPEG");
        check(new Setup(new StillFrame("3:2", "large", "6000x4000"), "single", "rawjpeg").ready(), "confirmed setup");
        check(!new Setup(new StillFrame("3:2", "large", "6000x3376"), "single", "rawjpeg").ready(), "reject stale labels");
        check(!new Setup(new StillFrame(null, null, null), "single", "raw").canApply(), "avoid blind write");
        check(new StillFrame(null, "large", "6000x4000").problem() == null, "3:2 from full dimensions");
        check(new StillFrame(null, null, "6000x4000").problem() == null, "dimensions alone");
        check(new StillFrame("3:2", "large", null).problem() == null, "Sony labels alone");
        check(new StillFrame("3:2", "large", "6000x4000").problem() == null, "matching fields");
        check(new StillFrame("3:2 ", "L", "6000x4000").problem() == null, "alternate size label");
        check(new StillFrame(null, "large", null).problem() != null, "unconfirmed aspect");
        check(new StillFrame("3:2", null, null).problem() != null, "unconfirmed size");
        check(new StillFrame(null, null, null).problem() != null, "no settings");
        check(new StillFrame("16:9", "large", "6000x4000").problem() != null, "conflicting aspect");
        check(new StillFrame("3:2", "small", "6000x4000").problem() != null, "conflicting size");
        for (String pixels : new String[]{"6000x3376", "4240x2400", "3008x1688"}) {
            StillFrame wide = new StillFrame(null, null, pixels);
            check(wide.problem().contains("3:2") && wide.readout().contains(pixels), "wide " + pixels);
        }
        for (String pixels : new String[]{"4240x2832", "3008x2000"}) {
            check(new StillFrame("3:2", "large", pixels).problem().contains("24M"), "smaller " + pixels);
        }
        check(new StillFrame("3:2", "large", "640x480").problem() != null, "unexpected dimensions");
        check(new StillFrame(null, null, "6000x4000,6000x3376").problem() != null, "list is not current size");
    }
    public static void main(String[] args) throws Exception {
        File root = new File(args[0]), fixture = new File(root, "small.jpg");
        frames();
        controls();
        ChecksCamera.tripod();
        ChecksCamera.readings();
        ChecksCamera.inventory(new File(root, "INVENTORY"));
        Time time = new Time();
        File card = card(root, "ROLL");
        copy(fixture, photo(card, 0), Integer.MAX_VALUE);
        Session s = new Session(card, time);
        check(s.state().ready() && s.state().taken == 0, "initial");
        long stale = s.reserve(false);
        check(!s.finish(stale), "missing image");
        s.cancelEmpty(stale);
        check(s.state().ready() && s.state().taken == 0, "failed capture");
        for (int n = 1; n <= 10; n++) {
            check(s.state().format.x == 7 && s.state().format.y == 6, "landscape sensor mask");
            long id = s.reserve(false);
            check(id > stale && s.reserve(false) == 0, "one ticket");
            check(!s.finish(stale) && s.state().ticket == id, "stale callback");
            File target = s.target();
            copy(fixture, photo(card, n), Integer.MAX_VALUE);
            if (n == 3) s = new Session(card, time);
            if (n == 5) time.day++;
            check(s.finish(id) && target.isFile(), "stored " + n);
            File link = new File(target.getParentFile(), String.format(Locale.US, "F%02d.SRC", n));
            check(Receipt.read(link, card).sources[0].equals(photo(card, n)), "selective backup " + n);
            check(!s.finish(id) && s.state().taken == n, "duplicate " + n);
            check(s.state().today(time.day) == (n < 5 ? n : n - 5), "local day " + n);
            s = new Session(card, time);
            check(s.reserve(false) == 0 && s.state().wind, "restart locked");
            check(!s.advance(Roll.CLICKS - 1).ready(), "partial wind");
            if (n < 10) check(s.advance(Roll.CLICKS).ready(), "advance");
            stale = id;
        }
        Controls c = new Controls();
        time.ms += 119999;
        s = new Session(card, time);
        check(!c.turn(true, 1, s.state(), time.ms, false) && c.clicks == 0, "no pre-wind");
        check(!s.advance(Roll.CLICKS).ready() && s.reserve(false) == 0, "119.999 s");
        time.ms++;
        check(s.reserve(false) == 0 && !s.advance(Roll.CLICKS - 1).ready(), "120 s still locked");
        Session coarse = new Session(card, time, 1000);
        check(!coarse.advance(Roll.CLICKS).ready(), "coarse RTC cannot shorten cooldown");
        check(s.advance(Roll.CLICKS).ready() && s.state().number == 2 && s.state().taken == 0, "next roll");
        check(s.state().today(time.day) == 5, "daily carries");
        s = new Session(card, time, 0, false);
        long id = s.reserve(true, true);
        copy(new File(root, "large.jpg"), photo(card, 11), Integer.MAX_VALUE);
        check(!s.finish(id) && s.state().taken == 0, "absent ARW");
        File raw = new File(card, "DCIM/100MSDCF/DSC00011.ARW");
        RandomAccessFile rf = new RandomAccessFile(raw, "rw");
        rf.writeInt(0x49492a00);
        rf.writeInt(Integer.reverseBytes(8));
        rf.writeShort(Short.reverseBytes((short)1));
        entry(rf, 330, 26);
        rf.writeInt(0);
        rf.writeShort(Short.reverseBytes((short)5));
        entry(rf, 256, 6048);
        entry(rf, 257, 4024);
        entry(rf, 262, 32803);
        entry(rf, 273, 128);
        entry(rf, 279, 6048 * 4024);
        rf.setLength(6048L * 4024 + 127);
        rf.close();
        check(!s.finish(id) && s.state().taken == 0, "truncated RAW strip");
        rf = new RandomAccessFile(raw, "rw");
        rf.setLength(6048L * 4024 + 128);
        rf.close();
        check(!s.finish(id), "empty preallocated sensor tail");
        rf = new RandomAccessFile(raw, "rw");
        rf.seek(rf.length() - 16);
        rf.write(123);
        rf.close();
        check(s.finish(id) && raw.length() == 6048L * 4024 + 128, "RAW sidecar retained");

        File receipt = new File(card, "ROLL67/R0000002/F01.R67");
        check(receipt.length() > 0 && receipt.length() < 128 && Receipt.read(receipt, card).sources.length == 2, "pair deferred");
        rf = new RandomAccessFile(raw, "rw");
        rf.seek(4096);
        rf.writeInt(2);
        rf.seek(raw.length() - 10);
        rf.write(1);
        rf.close();
        try { Receipt.read(receipt, card); throw new AssertionError("replaced source"); }
        catch (IOException expected) { check(true, "changed original refused"); }
        card = card(root, "LATER");
        s = new Session(card, time);
        id = s.reserve(false, true);
        File large = new File(root, "large.jpg");
        copy(large, photo(card, 1), (int)large.length() - 10);
        check(!s.finish(id), "short JPEG not counted in import mode");
        copy(large, photo(card, 1), Integer.MAX_VALUE);
        FileOutputStream padded = new FileOutputStream(photo(card, 1), true);
        padded.write(new byte[512]);
        padded.close();
        check(Receipt.completeJpeg(photo(card, 1)), "padded JPEG");
        s = new Session(card, time, 0, true);
        receipt = s.target();
        check(s.finish(id) && !s.finish(id) && receipt.getName().equals("F01.R67"), "deferred across restart");
        check(Receipt.read(receipt, card).sources[0].equals(photo(card, 1)), "receipt links to original");
        rf = new RandomAccessFile(receipt, "rw");
        rf.seek(4);
        rf.writeByte(1);
        rf.close();
        try { Receipt.read(receipt, card); throw new AssertionError("corrupt link accepted"); }
        catch (IOException expected) { check(true, "receipt CRC"); }
        card = card(root, "SHORT");
        s = new Session(card, time);
        id = s.reserve(false);
        copy(fixture, photo(card, 1), (int)fixture.length() - 20);
        try { s.finish(id); throw new AssertionError("short input accepted"); }
        catch (IOException expected) { check(s.state().taken == 0 && !s.target().exists(), "truncated"); }
        copy(fixture, photo(card, 1), Integer.MAX_VALUE);
        check(s.target().mkdir(), "simulate destination clash");
        try { s.finish(id); throw new AssertionError("overwrote destination"); }
        catch (IOException expected) { check(s.state().taken == 0 && s.target().isDirectory(), "collision"); }
        check(s.target().delete(), "clear clash");
        File temp = new File(s.target().getParentFile(), "CROP.TMP");
        long crc = Crop.write(photo(card, 1), temp, s.state().format);
        check(crc == Crop.checksum(temp), "streaming CRC and completion");
        Journal journal = new Journal(new File(card, "ROLL67"));
        journal.save(s.state().prepared(id, temp.length(), Crop.checksum(temp)));
        check(temp.renameTo(s.target()), "power cut after rename");
        s = new Session(card, time);
        check(s.finish(id) && !s.finish(id) && s.state().taken == 1, "reconcile once");

        card = card(root, "AMBIG");
        s = new Session(card, time);
        id = s.reserve(false);
        copy(fixture, photo(card, 1), Integer.MAX_VALUE);
        copy(fixture, photo(card, 2), Integer.MAX_VALUE);
        try { s.finish(id); throw new AssertionError("ambiguous files accepted"); }
        catch (IOException expected) { check(s.state().taken == 0 && !s.state().ready(), "ambiguous"); }

        card = card(root, "WRITE");
        s = new Session(card, time);
        File blocked = new File(card, "ROLL67/STATE1.BIN");
        check(blocked.mkdir(), "make next slot unwritable");
        try { s.reserve(false); throw new AssertionError("armed without journal"); }
        catch (IOException expected) { check(s.state().ticket == 0 && s.state().taken == 0, "reservation failed"); }
        check(blocked.delete(), "allow journal");
        id = s.reserve(false);
        copy(fixture, photo(card, 1), Integer.MAX_VALUE);
        blocked = new File(card, "ROLL67/STATE0.BIN");
        check(blocked.delete() && blocked.mkdir(), "block prepared state");
        try { s.finish(id); throw new AssertionError("counted without journal"); }
        catch (IOException expected) {
            check(s.state().ticket == id && s.state().taken == 0 && !s.target().exists(), "failed write locked");
        }
        check(blocked.delete(), "restore journal");
        s = new Session(card, time);
        check(s.finish(id) && s.state().taken == 1, "restart after failed write");

        card = card(root, "BROKEN");
        s = new Session(card, time);
        Roll old = new Roll();
        old.revision = 1;
        old.format = Roll.Format.SQUARE;
        new Journal(new File(card, "ROLL67")).save(old);
        File slot = new File(card, "ROLL67/STATE0.BIN");
        new FileOutputStream(slot).close();
        Roll surviving = new Session(card, time).state();
        check(surviving.revision == 1 && surviving.format == Roll.Format.SENSOR, "upgrade idle legacy record");
        new FileOutputStream(new File(card, "ROLL67/STATE1.BIN")).close();
        try { new Session(card, time); throw new AssertionError("silent reset"); }
        catch (IOException expected) { check(true, "corrupt records"); }
        System.out.println("PASS " + checks + " roll, input, recovery and file checks");
        for (Roll.Format f : Roll.Format.values()) {
            long start = System.nanoTime();
            File file = new File(root, f.name() + ".JPG");
            long encoded = Crop.write(new File(root, "large.jpg"), file, f);
            if (encoded != Crop.checksum(file)) throw new AssertionError("full-size CRC");
            System.out.println("Cropped " + f + " in " + (System.nanoTime() - start) / 1000000 + " ms");
        }
    }
}
