package dev.roll67;

import java.io.*;
import java.util.Locale;

/** One writer, on the card worker. The UI only sees snapshots after a successful save. */
final class Session {
    interface Clock { long now(); int day(); }
    private final Clock clock;
    private final File card, root;
    private final Journal log;
    private Photos baseline;
    private Roll state;

    Session(File card, Clock clock) throws IOException {
        this(card, clock, 0);
    }

    Session(File card, Clock clock, long clockResolution) throws IOException {
        this.clock = clock;
        this.card = card;
        root = new File(card, "ROLL67");
        if (!card.isDirectory() || (!root.isDirectory() && !root.mkdir())) throw new IOException("Check SD card");
        log = new Journal(root);
        state = log.load();
        if (state.until > 0) {
            state.uncertainty = clockResolution;
            if (state.until - clock.now() > Roll.REST + clockResolution)
                throw new IOException("Check camera clock");
        }
        baseline = new Photos(card);
    }

    Roll state() { return state; }

    private Roll persist(Roll next) throws IOException {
        if (next != state) {
            log.save(next);
            state = next;
        }
        return state;
    }

    Roll format(int step) throws IOException { return persist(state.change(step)); }
    Roll advance(int clicks) throws IOException { return persist(state.advance(clock.now(), clicks)); }

    File target() {
        File roll = new File(root, String.format(Locale.US, "R%07d", state.number));
        return new File(roll, String.format(Locale.US, "F%02d.JPG", state.taken + 1));
    }

    long reserve(boolean raw) throws IOException {
        if (!state.ready()) return 0;
        File dir = target().getParentFile();
        if (!dir.isDirectory() && !dir.mkdir()) throw new IOException("Check card space");
        if (target().exists()) throw new IOException("Crop already exists");
        return persist(state.reserve(clock.day(), raw, baseline.count(), baseline.hash)).ticket;
    }

    boolean pending(long id) { return id != 0 && id == state.ticket; }

    /** Cancel only a known unissued request, or an unchanged directory after closing the camera. */
    void cancelEmpty(long id) throws IOException {
        if (!pending(id)) return;
        Photos photos = new Photos(card);
        if (photos.added(state) != null || state.cropLength != 0 || target().exists())
            throw new IOException("Recover saved photo first");
        persist(state.abort(id));
        baseline = photos;
    }

    /** May be called repeatedly after a store signal, on a timer, or on restart. */
    boolean finish(long id) throws IOException {
        if (!pending(id)) return false;
        File out = target();
        File tmp = new File(out.getParentFile(), "CROP.TMP");
        Photos after = new Photos(card);
        File jpeg = after.added(state);
        if (jpeg == null || jpeg.length() == 0 || (state.raw && !Raw.complete(jpeg))) return false;
        if (!out.exists()) {
            // A partial temp can always be recreated from the untouched Sony original.
            long bytes = jpeg.length();
            Crop.write(jpeg, tmp, state.format);
            if (bytes != jpeg.length()) return false;
            persist(state.prepared(id, tmp.length(), Crop.checksum(tmp)));
            if (out.exists() || !tmp.renameTo(out)) throw new IOException("Cannot publish crop");
        }
        // A battery removal between rename and commit arrives here with a prepared record.
        if (state.cropLength == 0 || out.length() != state.cropLength || Crop.checksum(out) != state.cropCrc)
            throw new IOException("Crop verification failed");
        persist(state.commit(id, clock.now()));
        baseline = after;
        return true;
    }
}
