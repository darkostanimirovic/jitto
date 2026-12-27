package dev.jitto.camera;

import java.io.*;
import java.util.Arrays;

/** Supply a disposable directory with the two CC0 A6300 fixtures. Works on Dalvik and the host. */
public final class ArwChecks {
    private static final Session.Clock CLOCK = new Session.Clock() {
        public long now() { return 1800000000000L; }
        public int day() { return 20270112; }
    };

    private static void workflow(File root, boolean rawOnly, boolean later) throws Exception {
        String mode = (rawOnly ? "RAW" : "PAIR") + (later ? "-import" : "-camera");
        File card = new File(root, mode);
        File dir = new File(card, "DCIM/100MSDCF");
        if (!dir.mkdirs()) throw new IOException("fresh directory required");
        Session s = new Session(card, CLOCK, 0, rawOnly);
        long id = s.reserve(!rawOnly, later);
        File raw = new File(root, "979.ARW"), jpeg = new File(root, "large.jpg");
        File target = s.target(), parent = target.getParentFile();
        File arw = new File(dir, "DSC00001.ARW"), jpg = new File(dir, "DSC00001.JPG");
        if (!raw.renameTo(arw) || (!rawOnly && !jpeg.renameTo(jpg))) throw new IOException("move");
        s = new Session(card, CLOCK, 0, !rawOnly);
        long start = System.nanoTime();
        if (!s.finish(id) || s.finish(id) || !s.state().wind || s.state().taken != 1)
            throw new AssertionError("workflow commit");
        long elapsed = System.nanoTime() - start;
        long bytes = target.length();
        if (later) {
            if (bytes >= 128 || Receipt.read(target, card).sources.length != (rawOnly ? 1 : 2))
                throw new AssertionError("invalid receipt");
        } else {
            File second = new File(parent, "F01.ARW");
            if (!rawOnly) bytes += second.length();
            if (!second.isFile() || second.length() != Raw.strip(arw) + 4480 * 3840)
                throw new AssertionError("missing raw");
            if (!rawOnly) {
                // Simulate power loss after JPEG rename, before RAW publication.
                File last = new File(card, "JITTO/STATE1.BIN");
                if (!last.delete() || !second.renameTo(new File(parent, "PAIR.TMP"))) throw new IOException("simulate");
                s = new Session(card, CLOCK);
                if (!s.finish(id) || s.finish(id) || s.state().taken != 1 || !second.isFile())
                    throw new AssertionError("pair recovery");
            }
        }
        System.out.println("BENCH " + mode + " finish " + elapsed / 1000000 + " ms, " + bytes + " bytes");
        if (!arw.renameTo(raw) || (!rawOnly && !jpg.renameTo(jpeg))) throw new IOException("restore");
    }

    public static void main(String[] args) throws Exception {
        File root = new File(args[0]);
        ChecksRecovery.main(args);
        for (boolean rawOnly : new boolean[]{true, false}) {
            workflow(root, rawOnly, false);
            workflow(root, rawOnly, true);
        }
        for (String sample : new String[]{"783", "979"}) {
            File card = new File(root, "card" + sample);
            File dir = new File(card, "DCIM/100MSDCF");
            if (!dir.mkdirs()) throw new IOException("fresh directory required");
            Session session = new Session(card, CLOCK, 0, true);
            long id = session.reserve(false);
            if (session.finish(id) || session.state().taken != 0) throw new AssertionError("missing ARW");
            File input = new File(dir, "DSC00001.ARW");
            File source = new File(root, sample + ".ARW");
            long original = Crop.checksum(source);
            if (!source.renameTo(input)) throw new IOException("move test fixture");
            // Test recovery when the user has switched back to JPEG.
            if ("979".equals(sample)) session = new Session(card, CLOCK, 0, false);
            File target = session.target();
            if (!target.getName().equals("F01.ARW")) throw new AssertionError("lost RAW ticket");
            long start = System.nanoTime();
            if (!session.finish(id) || session.finish(id) || session.state().taken != 1 || !session.state().wind)
                throw new AssertionError("commit once");
            long ms = (System.nanoTime() - start) / 1000000;
            long strip = Raw.strip(input);
            if (target.length() != strip + 4480L * 3840 || Crop.checksum(input) != original)
                throw new AssertionError("unexpected RAW size or changed original");
            RandomAccessFile src = new RandomAccessFile(input, "r");
            RandomAccessFile dst = new RandomAccessFile(target, "r");
            byte[] rows = new byte[6048], expected = new byte[4480], actual = new byte[4480];
            src.seek(strip + 92 * 6048);
            dst.seek(strip);
            for (int y = 0; y < 3840; y++) {
                src.readFully(rows);
                System.arraycopy(rows, 768, expected, 0, 4480);
                dst.readFully(actual);
                if (!Arrays.equals(expected, actual)) throw new AssertionError("sensor strip row " + y);
            }
            src.close();
            dst.close();
            if (!input.renameTo(source)) throw new IOException("restore test fixture");
            System.out.println("PASS RAW " + sample + " crop and verify in " + ms + " ms");
        }
    }
}
