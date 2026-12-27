package dev.jitto.camera;

/** A single delayed shutter request. The switch persists, the countdown never does. */
final class SelfTimer {
    private static final int DELAY = 3000;
    private long due = -1;
    private boolean releasing;
    boolean enabled;

    boolean active() { return due >= 0; }

    boolean start(long now, Roll roll, boolean liveFinder) {
        if (!enabled || active() || !liveFinder || roll == null || !roll.ready()) return false;
        due = now + DELAY;
        return true;
    }

    int seconds(long now) {
        if (!active() || now >= due) return 0;
        return (int)((due - now + 999) / 1000);
    }

    // Schedule only the next visible change. A late callback never restarts a full second.
    long next(long now) {
        int left = seconds(now);
        return left == 0 ? 0 : due - now - (left - 1) * 1000;
    }

    boolean beginRelease(long now, Roll roll) {
        if (!active() || releasing || now < due || roll == null || !roll.ready()) return false;
        releasing = true;
        return true;
    }

    // Only a shot already requested in the finder can finish on the rear panel.
    boolean permits(String output, boolean delayed) {
        if (delayed && !releasing) return false;
        return "DEVICE_ID_FINDER".equals(output) || (delayed && "DEVICE_ID_PANEL".equals(output));
    }

    void cancel() {
        due = -1;
        releasing = false;
    }
}
