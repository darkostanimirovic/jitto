package dev.jitto.camera;

import java.io.File;
import java.io.IOException;
import static dev.jitto.camera.Checks.check;

/** Regression cases for shared immutable readings and card inventories on host and Dalvik. */
final class ChecksCamera {
    static void tripod() {
        SelfTimer timer = new SelfTimer();
        Roll r = new Roll();
        long press = 123456;
        String finder = "DEVICE_ID_FINDER", rear = "DEVICE_ID_PANEL";
        check(!timer.enabled && !timer.start(press, r, true), "timer off by default");
        check(timer.permits(finder, false) && !timer.permits(rear, false), "ordinary EVF gate");
        timer.enabled = true;
        check(!timer.start(press, r, false), "cannot start away from finder");
        check(!timer.start(press, null, true), "no card");
        check(timer.start(press, r, true) && timer.active(), "single pending shot");
        check(!timer.start(press + 500, r, true), "second press cannot restart");
        check(!timer.permits(rear, true) && !timer.permits(finder, true), "no premature shutter");
        check(timer.seconds(press) == 3 && timer.next(press) == 1000, "three seconds");
        check(timer.seconds(press + 999) == 3 && timer.next(press + 999) == 1, "first boundary");
        check(timer.seconds(press + 1000) == 2 && timer.next(press + 1400) == 600, "late tick");
        check(timer.seconds(press + 2000) == 1, "one second");
        check(!timer.beginRelease(press + 2999, r) && r.ticket == 0, "no early reservation");
        check(timer.beginRelease(press + 3000, r) && timer.seconds(press + 3000) == 0, "release at three");
        check(!timer.beginRelease(press + 3100, r), "one callback only");
        check(timer.permits(rear, true) && timer.permits(finder, true), "can step away");
        check(!timer.permits(null, true) && !timer.permits("DEVICE_ID_HDMI", true), "only built-in displays");
        timer.cancel();
        check(!timer.permits(rear, true) && !timer.permits(finder, true), "cancel during reservation");
        check(timer.enabled && !timer.active() && r.ready(), "cancel leaves timer enabled and roll ready");
        timer.start(press, r, true);
        timer.cancel();
        check(!timer.beginRelease(press + 4000, r), "cancelled callback ignored");
        timer.start(press + 1500, r, true);
        check(!timer.beginRelease(press + 3000, r), "old deadline cannot fire new countdown");
        Roll pending = r.reserve(20270112, false, 0, 0);
        check(!timer.beginRelease(press + 4500, pending), "recheck roll at deadline");
        timer.cancel();
        check(!timer.start(press, pending, true), "pending blocks timer");
        Roll saved = pending.prepared(pending.ticket, 1, 5).commit(pending.ticket, press);
        check(!timer.start(press, saved, true), "winding required");
        saved.taken = 10;
        saved.until = press + Roll.REST;
        check(!timer.start(press, saved, true), "cooldown blocks timer");
        check(saved.advance(Roll.CLICKS) == saved, "dial cannot change rolls");
        check(saved.afterCooldown(saved.until - 1) == saved, "no early change");
        Roll next = saved.afterCooldown(saved.until);
        check(next.ready() && next.taken == 0 && next.number == 2, "automatic roll at 120 seconds");
        check(next.afterCooldown(saved.until + 1) == next, "late ticks leave the new roll alone");
        check(timer.start(saved.until, next, true), "timer available without winding the new roll");
    }

    static void cooldown(File card, Checks.Time time) throws IOException {
        Controls c = new Controls();
        time.ms += 119999;
        Session s = new Session(card, time);
        check(!c.turn(true, 1, s.state(), time.ms, false) && c.clicks == 0, "no pre-wind");
        check(!s.advance(Roll.CLICKS).ready() && s.reserve(false) == 0, "119.999 s");
        time.ms++;
        Session coarse = new Session(card, time, 1000);
        check(!coarse.startNextRoll().ready(), "coarse RTC cannot shorten cooldown");
        check(!s.advance(Roll.CLICKS).ready(), "dial ignored even after expiry");
        s = new Session(card, time);
        check(s.state().ready() && s.state().number == 2 && s.state().taken == 0, "still locked after 120 s without winding");
        long nextRevision = s.state().revision;
        s = new Session(card, time);
        check(s.state().revision == nextRevision && s.state().number == 2, "automatic roll persisted once");
        check(s.state().today(time.day) == 5, "daily carries");
    }

    static void rollWrite(File card) throws IOException {
        Checks.Time t = new Checks.Time();
        Roll full = new Roll();
        full.taken = Roll.FRAMES;
        full.wind = true;
        full.until = t.ms + Roll.REST;
        File root = new File(card, "JITTO");
        check(root.mkdir(), "roll test card");
        new Journal(root).save(full);
        Session session = new Session(card, t, 1000);
        t.ms = full.until + 999;
        check(!session.startNextRoll().ready(), "restored clock waits the final millisecond");
        t.ms++;
        File blocked = new File(root, "STATE1.BIN");
        check(blocked.mkdir(), "prevent automatic roll write");
        try { session.startNextRoll(); throw new AssertionError("armed before journal write"); }
        catch (IOException expected) {
            check(session.state().number == 1 && session.reserve(false) == 0, "failed roll change stays locked");
        }
        check(blocked.delete(), "allow automatic roll write");
        Roll loaded = session.startNextRoll();
        check(loaded.ready() && loaded.number == 2 && loaded.taken == 0, "timer starts roll without dial");
        check(session.startNextRoll() == loaded, "duplicate expiry event");
        check(new Session(card, t).state().number == 2, "saved next roll");
    }

    static void loupe() {
        Loupe loupe = new Loupe();
        check(loupe.level() == 0, "no advertised loupe");
        loupe.consider(-1, 500);
        loupe.consider(0, 1000);
        loupe.consider(50, 100);
        check(loupe.level() == 0, "ignore invalid IDs and unmagnified preview");
        loupe.consider(100, 0);
        loupe.consider(200, 0);
        check(loupe.level() == 200, "unrated fallback still needs confirmation");
        loupe.consider(1, 1100);
        loupe.consider(2, 590);
        check(loupe.level() == 2, "use lowest real enlargement, not lowest ID");
        loupe.start(1000);
        check(loupe.requested() && !loupe.active(), "no lit loupe until Sony confirms magnification");
        loupe.changed(false, 0, 0);
        check(!loupe.active(), "inactive preview cannot light the loupe");
        loupe.changed(true, 590, 1);
        check(!loupe.active(), "wrong level cannot confirm");
        loupe.changed(true, 100, 2);
        check(!loupe.active(), "1x cannot light loupe");
        check(!loupe.expired(1999) && loupe.expired(2000), "one second to confirm");
        loupe.cancel();
        loupe.changed(true, 590, 2);
        check(!loupe.requested() && !loupe.active(), "late callback after cancel");
        loupe.start(3000);
        loupe.changed(true, 590, 2);
        check(loupe.active() && !loupe.expired(9000), "enlargement confirmed");
        loupe.changed(false, 0, 0);
        check(!loupe.requested() && !loupe.active(), "native exit clears loupe");
    }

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
        check(first == Meter.read(bins, first), "reuse identical distribution");
        bins[127] = 5;
        Meter high = Meter.read(bins, first);
        check(first != high && high.white == 1 && first.white == 0, "changed clipping");
        check(Meter.read(null, high) == null, "missing reading clears flags");

        short[] extremes = new short[256];
        extremes[0] = 20;
        extremes[1] = 5;
        extremes[128] = 50;
        extremes[254] = 25;
        Meter split = Meter.read(extremes, first);
        check(split.black == 25 && split.white == 25 && split.height(16) == Meter.PEAK, "two tails");
        extremes[0] = extremes[1] = extremes[254] = 0;
        extremes[42] = extremes[222] = 25;
        Meter broad = Meter.read(extremes, first);
        check(broad != first && broad.height(5) > 0 && broad.height(27) > 0, "same median, different spread");
        check(first.height(5) == 0 && split.height(0) > 0, "immutable meter snapshots");
        short[] full = new short[4096];
        java.util.Arrays.fill(full, (short)-1);
        Meter flat = Meter.read(full);
        check(flat.black == 1 && flat.white == 1 && flat.height(31) == Meter.PEAK, "unsigned maximum counts");
        short[] odd = new short[129];
        odd[128] = (short)-1;
        check(Meter.read(odd).white == 100 && Meter.read(odd).height(31) == Meter.PEAK, "last partial bin");
        check(Meter.read(new short[31]) == null && Meter.read(new short[4097]) == null, "invalid bin count");

        MeterFeed feed = new MeterFeed();
        check(feed.accept(bins, 0) && feed.current(0).white > 0, "first reading");
        bins[127] = 0;
        check(!feed.accept(bins, 40) && feed.current(40).white > 0, "idle limit");
        feed.adjusted(41);
        check(feed.current(41).white > 0, "never guess the effect of a control");
        check(feed.accept(bins, 42) && feed.current(42).white == 0, "first post-adjustment callback");
        bins[64] = 0;
        bins[28] = 100;
        check(!feed.accept(bins, 70) && feed.accept(bins, 92), "bounded fast refresh");
        check(!feed.accept(bins, 142), "identical reading needs no repaint");
        feed.adjusted(143);
        bins[28] = 0;
        bins[90] = 100;
        check(feed.accept(bins, 144), "each adjustment opens a fresh sample");
        check(!feed.accept(bins, 900), "settled reading");
        check(feed.current(1899) != null && feed.current(1900) == null, "expire after one second");
        check(feed.accept(bins, 1901), "same value after expiry repaints");
        check(!feed.accept(null, 2100) && feed.current(2100) != null, "idle rate restored");
        check(feed.accept(null, 2101) && feed.current(2101) == null, "unavailable preview clears immediately");
    }

    private static long referenceHash(String path) {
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
        check(raw.count == 1 && raw.hash == referenceHash("100MSDCF/DSC00001.ARW"), "RAW inventory");
        long expected = referenceHash("100MSDCF/DSC00001.JPG") ^ referenceHash("100MSDCF/_old0002.jpg");
        Roll pending = new Roll().reserve(20270112, false, 2, expected);
        Photos first = new Photos(card, false, pending);
        check(first.count == 2 && first.hash == expected && first.added == null, "capture inventory");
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
