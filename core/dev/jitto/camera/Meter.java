package dev.jitto.camera;

/** Whole-preview luma. Group Sony's unsigned counts without retaining the camera's buffer. */
final class Meter {
    static final int BARS = 32, PEAK = 5;
    private final byte[] levels;
    final int black, white;
    final String left, right;

    private Meter(byte[] levels, int black, int white) {
        this.levels = levels;
        this.black = black;
        this.white = white;
        left = black + "%";
        right = white + "%";
    }

    int height(int bar) { return levels[bar]; }

    static Meter read(short[] bins) { return read(bins, null); }

    static Meter read(short[] bins, Meter previous) {
        return read(bins, previous, new int[BARS]);
    }

    static Meter read(short[] bins, Meter previous, int[] counts) {
        if (bins == null || bins.length < BARS || bins.length > 4096) return null;
        // Even 4096 * 65535 fits in an int. Use long for percentage multiplication.
        int total = 0, peak = 0, i = 0, edge = bins.length / 128;
        for (int bar = 0; bar < BARS; bar++) {
            int end = (bar + 1) * bins.length / BARS;
            int n = 0;
            while (i < end) n += bins[i++] & 65535;
            counts[bar] = n;
            total += n;
            peak = Math.max(peak, n);
        }
        if (total == 0) return null;
        int bottom = 0, top = 0;
        for (i = 0; i < Math.max(1, edge); i++) {
            bottom += bins[i] & 65535;
            top += bins[bins.length - 1 - i] & 65535;
        }
        int black = (int)((100L * bottom + total / 2) / total);
        int white = (int)((100L * top + total / 2) / total);
        boolean same = previous != null && previous.black == black && previous.white == white;
        // A square-root scale keeps small populations visible beside a dominant peak.
        for (i = 0; i < BARS; i++) {
            int n = counts[i];
            counts[i] = n == 0 ? 0 : Math.max(1, (int)(PEAK * Math.sqrt((double)n / peak) + .5));
            if (same && counts[i] != previous.height(i)) same = false;
        }
        if (same) return previous;
        byte[] levels = new byte[BARS];
        for (i = 0; i < BARS; i++) levels[i] = (byte)counts[i];
        return new Meter(levels, black, white);
    }
}
