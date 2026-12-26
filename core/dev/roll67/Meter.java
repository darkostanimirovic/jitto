package dev.roll67;

/** Luma from Sony's whole live preview. This is neither a RAW measurement nor an EV reading. */
final class Meter {
    final int position;
    final boolean low, high;

    private Meter(int position, boolean low, boolean high) {
        this.position = position;
        this.low = low;
        this.high = high;
    }

    static Meter read(short[] bins) { return read(bins, null); }

    static Meter read(short[] bins, Meter previous) {
        if (bins == null || bins.length < 32 || bins.length > 4096) return null;
        long total = 0, bottom = 0, top = 0;
        int edge = Math.max(1, bins.length / 128);
        for (int i = 0; i < bins.length; i++) {
            int n = bins[i] & 65535;
            total += n;
            if (i < edge) bottom += n;
            if (i >= bins.length - edge) top += n;
        }
        if (total == 0) return null;
        long sum = 0;
        for (int i = 0; i < bins.length; i++) {
            sum += bins[i] & 65535;
            if (sum * 2 >= total) {
                int position = i * 255 / (bins.length - 1);
                boolean low = bottom * 200 >= total, high = top * 200 >= total;
                if (previous != null && position == previous.position && low == previous.low && high == previous.high)
                    return previous;
                return new Meter(position, low, high);
            }
        }
        return null;
    }
}
