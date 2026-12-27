package dev.jitto.camera;

import java.io.*;

/** Two consecutive RAW releases with a real Sony card layout, including interrupted saves. */
final class ChecksRecovery {
    private static final Session.Clock CLOCK = new Session.Clock() {
        public long now() { return 1800000000000L; }
        public int day() { return 20270112; }
    };

    private static void copy(File source, File target) throws IOException {
        InputStream in = new FileInputStream(source);
        try {
            OutputStream out = new FileOutputStream(target);
            try {
                byte[] b = new byte[131072];
                int n;
                while ((n = in.read(b)) > 0) out.write(b, 0, n);
            } finally { out.close(); }
        } finally { in.close(); }
    }

    public static void main(String[] args) throws Exception {
        File root = new File(args[0]);
        File card = new File(root, "consecutive");
        File dir = new File(card, "DCIM/100MSDCF");
        if (!dir.mkdirs()) throw new IOException("fresh card required");
        Session s = new Session(card, CLOCK, 0, true);
        for (int frame = 1; frame <= 2; frame++) {
            long id = s.reserve(false, true);
            File shot = new File(dir, "DSC0000" + frame + ".ARW");
            copy(new File(root, frame == 1 ? "783.ARW" : "979.ARW"), shot);
            File record = s.target();
            if (!s.finish(id) || s.finish(id) || s.state().taken != frame || !s.state().wind
                    || !Receipt.read(record, card).sources[0].equals(shot)) throw new AssertionError("RAW " + frame);
            s.advance(Roll.CLICKS);
        }
        System.out.println("PASS consecutive RAW shots");
        interrupted(root, true);
        interrupted(root, false);
    }

    private static void interrupted(File root, boolean deferred) throws Exception {
        File card = new File(root, deferred ? "reopen-later" : "reopen-camera");
        File dir = new File(card, "DCIM/100MSDCF");
        if (!dir.mkdirs()) throw new IOException("fresh card required");
        Session s = new Session(card, CLOCK, 0, true);
        File unrelated = new File(dir, "DSC00001.ARW");
        if (!unrelated.createNewFile()) throw new AssertionError("fixture");
        long first = s.reserve(false, deferred);
        Photos original = new Photos(card, true, null);
        File one = new File(dir, "DSC00002.ARW");
        copy(new File(root, "783.ARW"), one);
        if (!s.finish(first)) throw new AssertionError("first RAW save");
        s.advance(Roll.CLICKS);
        long second = s.reserve(false, true);
        File record = s.target();
        // Reproduce the stale list written by 0.6.0 after the first RAW-only commit.
        Roll pending = s.state();
        pending.beforeCount = original.count;
        pending.beforeHash = original.hash;
        new Journal(new File(card, "JITTO")).save(pending);
        s = new Session(card, CLOCK, 0, true);
        if (s.finish(second) || record.exists()) throw new AssertionError("counted previous RAW twice");
        File two = new File(dir, "DSC00003.ARW");
        copy(new File(root, "979.ARW"), two);
        if (s.skipUnmatched(second)) throw new AssertionError("skipped recoverable RAW");
        // The user can reopen with JPEG selected. Recover the saved RAW ticket first.
        s = new Session(card, CLOCK, 0, false);
        if (!s.finish(second) || s.finish(second) || !Receipt.read(record, card).sources[0].equals(two))
            throw new AssertionError("wrong RAW selected after restart");
        s = new Session(card, CLOCK, 0, true);
        if (!s.state().wind || s.state().taken != 2 || s.state().daily != 2 || s.state().ticket != 0)
            throw new AssertionError("lost roll state");
        System.out.println("PASS interrupted RAW after " + (deferred ? "deferred" : "camera") + " crop");
    }

    static void ambiguous(File card, Session current, long id, Session.Clock time) throws Exception {
        if (current.skipUnmatched(id)) throw new AssertionError("live shot dismissed");
        Session reopened = new Session(card, time);
        File out = reopened.target();
        if (!out.createNewFile() || reopened.skipUnmatched(id) || !out.delete())
            throw new AssertionError("skip must preserve any existing output");
        if (reopened.skipUnmatched(id + 1) || !reopened.skipUnmatched(id) || reopened.skipUnmatched(id))
            throw new AssertionError("wrong ticket cleared");
        Session ready = new Session(card, time);
        if (!ready.state().ready() || ready.state().taken != 0 || ready.state().daily != 0
                || new Photos(card, false, null).count != 2) throw new AssertionError("unsafe recovery");
        long next = ready.reserve(false);
        ready.cancelEmpty(next);
        if (!ready.state().ready()) throw new AssertionError("failed to rearm");
    }
}
