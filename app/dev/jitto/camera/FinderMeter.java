package dev.jitto.camera;

import android.os.Handler;
import android.os.SystemClock;

/** Keep preview callbacks independent of Sony's more expensive camera parameter reads. */
final class FinderMeter implements Runnable {
    private final Handler ui;
    private final SonyBody body;
    private final Panel panel;
    private long nextExposure;
    private boolean closed, queued;

    FinderMeter(Handler ui, SonyBody body, Panel panel) {
        this.ui = ui;
        this.body = body;
        this.panel = panel;
    }

    // A delayed Sony callback can outlive a preview. Only read the current session on the UI thread.
    public synchronized void run() {
        if (!closed && !queued) queued = ui.post(paintReading);
    }

    synchronized void close() { closed = true; }

    private final Runnable paintReading = new Runnable() {
        public void run() {
            synchronized (FinderMeter.this) { queued = false; }
            if (!closed && panel.live && readDistribution()) panel.invalidate();
        }
    };

    private boolean readDistribution() {
        Meter reading = panel.options.histogram ? body.reading() : null;
        if (reading == panel.reading) return false;
        panel.reading = reading;
        return true;
    }

    // Also called by the display poll so stale readings expire if callbacks stop.
    boolean update(boolean force) {
        boolean changed = readDistribution();
        long now = SystemClock.elapsedRealtime();
        if (force || now >= nextExposure) {
            String value;
            try { value = body.exposure(); }
            catch (RuntimeException e) { value = ""; }
            catch (LinkageError e) { value = ""; }
            changed |= !value.equals(panel.meter);
            panel.meter = value;
            nextExposure = now + 600;
        }
        return changed;
    }

    void adjusted() {
        body.meterAdjusted();
        // Read the requested settings now and recheck once after Sony's auto-exposure settles.
        if (update(true)) panel.invalidate();
        ui.removeCallbacks(settled);
        ui.postDelayed(settled, 160);
    }

    private final Runnable settled = new Runnable() {
        public void run() {
            if (!closed && panel.live && update(true)) panel.invalidate();
        }
    };
}
