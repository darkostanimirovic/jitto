package dev.roll67;

import java.io.*;
import java.util.Arrays;

/** Supply a disposable directory with the two CC0 A6300 fixtures. Works on Dalvik and the host. */
public final class ArwChecks {
    private static final Session.Clock CLOCK = new Session.Clock() {
        public long now() { return 1800000000000L; }
        public int day() { return 20270112; }
    };

    public static void main(String[] args) throws Exception {
        File root = new File(args[0]);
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
            if (target.length() != strip + 3360L * 3920 || Crop.checksum(input) != original)
                throw new AssertionError("unexpected RAW size or changed original");
            RandomAccessFile src = new RandomAccessFile(input, "r");
            RandomAccessFile dst = new RandomAccessFile(target, "r");
            byte[] rows = new byte[6048], expected = new byte[3360], actual = new byte[3360];
            src.seek(strip + 52 * 6048);
            dst.seek(strip);
            for (int y = 0; y < 3920; y++) {
                src.readFully(rows);
                System.arraycopy(rows, 1344, expected, 0, 3360);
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
