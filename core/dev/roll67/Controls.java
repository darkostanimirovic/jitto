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

    boolean turn(boolean clockwise, long eventTime, Roll r, long now, boolean saving) {
        boolean bank = saving && r != null && r.ticket != 0 && r.taken < Roll.FRAMES - 1;
        if (bank && clicks == Roll.CLICKS) return false;
        if (held || r == null || (!r.wind && !bank) || now < r.deadline() || !clockwise) {
            clicks = 0;
            return false;
        }
        if (eventTime <= lastClick) return false;
        lastClick = eventTime;
        if (++clicks < Roll.CLICKS || bank) return false;
        clicks = 0;
        return true;
    }

    boolean saved(Roll r) {
        if (!r.wind || r.taken == Roll.FRAMES || clicks != Roll.CLICKS) return false;
        clicks = 0;
        return true;
    }
}
