package dev.jitto.camera;

/** One preview-only loupe request. Sony level IDs and magnification ratios are separate. */
final class Loupe {
    private int bestLevel, fallback, bestRatio;
    private long deadline;
    private boolean requested, confirmed;

    // Fixed levels only. Prefer the lowest actual enlargement. An older body
    // without ratio lookup still has to confirm the result via its listener.
    void consider(int id, int ratio) {
        if (id <= 0) return;
        if (ratio <= 0) fallback = Math.max(id, fallback);
        else if (ratio > 100 && (bestRatio == 0 || ratio < bestRatio)) {
            bestRatio = ratio;
            bestLevel = id;
        }
    }

    int level() { return bestLevel == 0 ? fallback : bestLevel; }

    synchronized void start(long now) {
        deadline = now + 1000;
        requested = true;
    }

    synchronized boolean requested() { return requested; }
    synchronized boolean active() { return confirmed; }
    synchronized boolean expired(long now) { return requested && !confirmed && now >= deadline; }
    synchronized void cancel() { requested = confirmed = false; }

    synchronized void changed(boolean enabled, int ratio, int id) {
        if (!requested) return;
        // Sony can send an initial off notification when the listener attaches.
        if (!enabled) {
            if (confirmed) cancel();
        } else if (id == level()) {
            confirmed = ratio > 100;
        }
    }
}
