package dev.roll67;

/** Only physical down edges count. Partial winding is deliberately lost on exit. */
final class Controls {
    private boolean held;
    private long lastClick = -1;
    int clicks;

    boolean held() { return held; }

    // Scalar exposes opaque level IDs. Zero requests arbitrary magnification.
    static int loupeLevel(java.util.List<Integer> supported) {
        int level = 0;
        if (supported != null) for (Integer id : supported) {
            if (id != null && id > 0 && (level == 0 || id < level)) level = id;
        }
        return level;
    }

    boolean shutter(boolean down, boolean repeat, boolean allowed) {
        boolean press = down && !held && !repeat && allowed;
        held = down;
        return press;
    }

    boolean turn(boolean clockwise, long eventTime, Roll r, long now, boolean busy) {
        if (busy || held || r == null || !r.wind || now < r.deadline() || !clockwise) {
            clicks = 0;
            return false;
        }
        if (eventTime <= lastClick) return false;
        lastClick = eventTime;
        if (++clicks < Roll.CLICKS) return false;
        clicks = 0;
        return true;
    }
}
