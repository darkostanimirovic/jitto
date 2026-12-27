package dev.jitto.camera;

/** Shared by Sony's histogram listener and the UI thread. Times are elapsed milliseconds. */
final class MeterFeed {
    private long last = -1000, next, fastUntil;
    private final int[] counts = new int[Meter.BARS];
    private Meter reading;

    synchronized void adjusted(long now) {
        // Let the next real sample through even when the previous one just arrived.
        next = now;
        fastUntil = now + 750;
    }

    synchronized boolean accept(short[] bins, long now) {
        if (now < next) return false;
        Meter before = current(now);
        reading = Meter.read(bins, reading, counts);
        last = now;
        next = now + (now < fastUntil ? 50 : 200);
        return before != reading;
    }

    synchronized Meter current(long now) {
        return now - last < 1000 ? reading : null;
    }
}
