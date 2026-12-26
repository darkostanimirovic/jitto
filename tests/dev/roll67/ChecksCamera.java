package dev.roll67;

import java.io.File;
import java.io.IOException;
import static dev.roll67.Checks.check;

/** Regression cases for shared immutable readings and card inventories on host and Dalvik. */
final class ChecksCamera {
    static void readings() {
        ExposureLabel label = new ExposureLabel();
        String text = label.format(1, 250, 560, 400, -2f / 3, false, true);
        check(text.equals("1/250  F5.6  ISO 400  -0.7 EV  SPOT"), "exposure values");
        check(text == label.format(1, 250, 560, 400, -2f / 3, false, true), "reuse same readout");
        text = label.format(1, 250, 560, 400, -2f / 3, false, false);
        check(text.equals("1/250  F5.6  ISO 400  -0.7 EV"), "only spot changed");
        text = label.format(3, 2, 800, 0, Float.NaN, true, false);
        check(text.equals("1.5s  F8.0  ISO A  M"), "manual readout");
        check(text == label.format(3, 2, 800, 0, Float.NaN, true, false), "stable unavailable EV");
        check(label.format(0, 0, 0, 100, 0, false, false).equals("  ISO 100  0 EV"), "readout reset");

        short[] bins = new short[128];
        bins[64] = 500;
        Meter first = Meter.read(bins);
        bins[64] = 600;
        check(first == Meter.read(bins, first), "reuse identical needle");
        bins[127] = 5;
        Meter high = Meter.read(bins, first);
        check(first != high && high.high && !first.high, "changed clipping");
        check(Meter.read(null, high) == null, "missing reading clears flags");
    }

    private static long legacyHash(String path) {
        long h = 0xcbf29ce484222325L;
        for (int i = 0; i < path.length(); i++) h = (h ^ path.charAt(i)) * 1099511628211L;
        return h;
    }

    static void inventory(File card) throws IOException {
        File dcim = new File(card, "DCIM");
        File a = new File(dcim, "100MSDCF");
        File b = new File(dcim, "109XY0_x");
        File other = new File(dcim, "notADCF1");
        check(a.mkdirs() && b.mkdir() && other.mkdir(), "mixed camera folders");
        for (String name : new String[]{"DSC00001.JPG", "DSC00001.ARW", "DSC00001.JPEG",
                "DSC0-002.JPG", "DSC0001.JPG", "MISC.XMP", "_old0002.jpg"}) {
            if (!new File(a, name).createNewFile()) throw new IOException("duplicate fixture");
        }
        if (!new File(other, "DSC00003.JPG").createNewFile()) throw new IOException("fixture");
        Photos raw = new Photos(card, true, null);
        check(raw.count == 1 && raw.hash == legacyHash("100MSDCF/DSC00001.ARW"), "RAW inventory");
        long expected = legacyHash("100MSDCF/DSC00001.JPG") ^ legacyHash("100MSDCF/_old0002.jpg");
        Roll pending = new Roll().reserve(20270112, false, 2, expected);
        Photos first = new Photos(card, false, pending);
        check(first.count == 2 && first.hash == expected && first.added == null, "legacy ticket");
        File image = new File(b, "DSC00003.JPG");
        check(image.createNewFile(), "new DCF source");
        Photos next = new Photos(card, false, pending);
        check(next.count == 3 && image.equals(next.added), "new source across directories");
        check(new File(a, "DSC00004.JPG").createNewFile(), "second DCF source");
        try {
            new Photos(card, false, pending);
            throw new AssertionError("accepted two additions");
        } catch (IOException expectedError) { check(true, "ambiguous DCF change"); }
    }
}
