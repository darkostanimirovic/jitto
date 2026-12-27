package dev.jitto.camera;

import java.io.*;
import java.util.Locale;

/** One writer, on the card worker. The UI only sees snapshots after a successful save. */
final class Session {
    interface Clock { long now(); int day(); }
    private final Clock clock;
    private final File card, root;
    private final Journal log;
    private final long interrupted;
    private final boolean rawOnly;
    private Roll state;

    Session(File card, Clock clock) throws IOException {
        this(card, clock, 0);
    }

    Session(File card, Clock clock, long clockResolution) throws IOException {
        this(card, clock, clockResolution, false);
    }

    Session(File card, Clock clock, long clockResolution, boolean rawOnly) throws IOException {
        this.rawOnly = rawOnly;
        this.clock = clock;
        this.card = card;
        root = new File(card, "JITTO");
        if (!card.isDirectory() || (!root.isDirectory() && !root.mkdir())) throw new IOException("Check SD card");
        log = new Journal(root);
        state = log.load();
        if (state.until > 0) {
            state.uncertainty = clockResolution;
            if (state.until - clock.now() > Roll.REST + clockResolution)
                throw new IOException("Check camera clock");
            startNextRoll();
        }
        interrupted = state.ticket;
    }

    Roll state() { return state; }

    private Roll persist(Roll next) throws IOException {
        if (next != state) {
            log.save(next);
            state = next;
        }
        return state;
    }

    Roll advance(int clicks) throws IOException { return persist(state.advance(clicks)); }
    Roll startNextRoll() throws IOException { return persist(state.afterCooldown(clock.now())); }

    private File frame(String extension) {
        File roll = new File(root, String.format(Locale.US, "R%07d", state.number));
        return new File(roll, String.format(Locale.US, "F%02d.", state.taken + 1) + extension);
    }

    File target() {
        boolean arw = state.ticket != 0 ? state.rawOnly : rawOnly;
        return frame(state.deferred ? "JTO" : arw ? "ARW" : "JPG");
    }

    long reserve(boolean raw) throws IOException { return reserve(raw, false); }

    long reserve(boolean raw, boolean deferred) throws IOException {
        if (!state.ready()) return 0;
        File dir = target().getParentFile();
        if (!dir.isDirectory() && !dir.mkdir()) throw new IOException("Check card space");
        if (frame("JPG").exists() || frame("ARW").exists() || frame("JTO").exists() || frame("SRC").exists())
            throw new IOException("Frame already exists");
        // Snapshot the selected file type immediately before the shutter request.
        Photos baseline = new Photos(card, rawOnly, null);
        Roll next = state.reserve(clock.day(), raw && !rawOnly, baseline.count, baseline.hash);
        next.rawOnly = rawOnly;
        next.deferred = deferred;
        return persist(next).ticket;
    }

    boolean pending(long id) { return id != 0 && id == state.ticket; }

    // A RAW ticket saved with a stale inventory can include the preceding exposure.
    // Only a verified, single-RAW receipt identifies that file. Never guess by date.
    private Photos pendingPhotos() throws IOException {
        File prior = null;
        if (state.ticket == interrupted && state.rawOnly && state.cropLength == 0) {
            int roll = state.number, frame = state.taken;
            if (frame == 0) { roll--; frame = Roll.FRAMES; }
            if (roll > 0) {
                String stem = String.format(Locale.US, "R%07d/F%02d.", roll, frame);
                File record = new File(root, stem + "JTO");
                if (!record.exists()) record = new File(root, stem + "SRC");
                if (record.isFile()) {
                    File[] files = Receipt.read(record, card).sources;
                    if (files.length == 1 && files[0].getName().toUpperCase(Locale.US).endsWith(".ARW"))
                        prior = files[0];
                }
            }
        }
        return new Photos(card, state.rawOnly, state, prior);
    }

    /** Cancel only a known unissued request, or an unchanged directory after closing the camera. */
    void cancelEmpty(long id) throws IOException {
        if (!pending(id)) return;
        Photos photos = pendingPhotos();
        if (photos.added != null || state.cropLength != 0 || target().exists() || (state.paired() && frame("ARW").exists()))
            throw new IOException("Recover saved photo first");
        persist(state.abort(id));
    }

    // Recheck after explicit confirmation. Never drop a prepared or published frame.
    boolean skipUnmatched(long id) throws IOException {
        if (!pending(id) || id != interrupted || state.cropLength != 0) return false;
        for (String ext : new String[]{"JTO", "SRC", "ARW", "JPG"})
            if (frame(ext).exists()) return false;
        for (String name : new String[]{"CROP.TMP", "PAIR.TMP", "LINK.TMP"})
            if (new File(target().getParentFile(), name).exists()) return false;
        try { pendingPhotos(); }
        catch (Photos.Unmatched stillAmbiguous) {
            persist(state.abort(id));
            return true;
        }
        return false;
    }

    /** May be called repeatedly after a store signal, on a timer, or on restart. */
    boolean finish(long id) throws IOException {
        if (!pending(id)) return false;
        Photos after = pendingPhotos();
        File source = after.added;
        if (source == null || source.length() == 0) return false;
        File raw = state.raw ? Raw.companion(source) : null;
        if (raw != null && !Raw.completeFile(raw)) return false;
        if (state.rawOnly && !Raw.completeFile(source)) return false;
        if (state.deferred && !state.rawOnly && !Receipt.completeJpeg(source)) return false;

        File out = target(), second = frame("ARW");
        File tmp = new File(out.getParentFile(), "CROP.TMP");
        File pairTmp = new File(out.getParentFile(), "PAIR.TMP");
        if (state.cropLength == 0) {
            if (out.exists() || (state.paired() && second.exists())) throw new IOException("Frame already exists");
            long bytes = source.length(), rawBytes = raw == null ? 0 : raw.length();
            long crc = encode(source, raw, tmp);
            Roll next = state.prepared(id, tmp.length(), crc);
            if (state.paired()) {
                next.pairCrc = ArwCrop.write(raw, pairTmp);
                next.pairLength = pairTmp.length();
            }
            if (source.length() != bytes || (raw != null && raw.length() != rawBytes)) return false;
            persist(next);
        }
        // Recovery may find zero, one or both renames complete. Only publish a matching temp.
        if (!out.exists() && !tmp.exists()) encode(source, raw, tmp);
        publish(tmp, out, state.cropLength, state.cropCrc);
        if (state.paired()) {
            if (!second.exists() && !pairTmp.exists()) ArwCrop.write(raw, pairTmp);
            publish(pairTmp, second, state.pairLength, state.pairCrc);
        }
        // Link on-camera crops to their exact originals for selective desktop backups.
        if (!state.deferred) {
            File link = frame("SRC");
            File note = new File(out.getParentFile(), "LINK.TMP");
            long crc = Receipt.write(source, raw, note);
            publish(note, link, note.length(), crc);
            if (note.exists() && !note.delete()) throw new IOException("Check link temp");
        }
        persist(state.commit(id, clock.now()));
        return true;
    }

    private long encode(File source, File raw, File tmp) throws IOException {
        if (state.deferred) return Receipt.write(source, raw, tmp);
        return state.rawOnly ? ArwCrop.write(source, tmp) : Crop.write(source, tmp);
    }

    private static void publish(File tmp, File out, long length, long crc) throws IOException {
        File written = out.exists() ? out : tmp;
        if (length <= 0 || written.length() != length || Crop.checksum(written) != crc)
            throw new IOException("Frame verification failed");
        if (written == tmp && (out.exists() || !tmp.renameTo(out) || out.length() != length))
            throw new IOException("Cannot publish frame");
    }
}
