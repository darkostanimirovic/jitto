package dev.jitto.camera;

/** A transition always makes a new snapshot. Only a persisted snapshot may arm the shutter. */
final class Roll implements Cloneable {
    static final int FRAMES = 10, CLICKS = 12;
    static final long REST = 120000L;

    long revision;
    int number = 1, taken, day, daily;
    boolean wind;
    long until;
    // Applied on reload only. Sony's RTC returns whole seconds.
    long uncertainty;
    long deadline() { return until == 0 ? 0 : until + uncertainty; }
    // A ticket spans the shutter request, Sony's save and publication of our JPEG.
    long ticket;
    int shotDay, beforeCount;
    long beforeHash, cropLength, cropCrc;
    boolean raw, rawOnly, deferred;
    long pairLength, pairCrc;

    private Roll next() {
        try {
            Roll r = (Roll) clone();
            r.revision++;
            return r;
        } catch (CloneNotSupportedException impossible) {
            throw new AssertionError(impossible);
        }
    }

    boolean paired() { return ticket != 0 && raw && !deferred; }
    boolean ready() { return !wind && ticket == 0 && taken < FRAMES; }
    // Existing journals use the same shutter lock for winding and a finished roll.
    boolean needsWind() { return wind && taken < FRAMES; }
    int today(int date) { return date == day ? daily : 0; }

    Roll reserve(int date, boolean withRaw, int count, long hash) {
        if (!ready()) return this;
        Roll r = next();
        r.ticket = r.revision;
        r.shotDay = date;
        r.raw = withRaw;
        r.beforeCount = count;
        r.beforeHash = hash;
        return r;
    }

    Roll abort(long id) {
        if (id == 0 || id != ticket || cropLength != 0) return this;
        Roll r = next();
        r.ticket = 0;
        r.raw = r.rawOnly = r.deferred = false;
        return r;
    }

    Roll prepared(long id, long length, long crc) {
        if (id == 0 || id != ticket || length <= 0) return this;
        Roll r = next();
        r.cropLength = length;
        r.cropCrc = crc;
        return r;
    }

    Roll commit(long id, long now) {
        if (id == 0 || id != ticket || cropLength <= 0) return this;
        Roll r = next();
        r.ticket = r.cropLength = r.cropCrc = 0;
        r.pairLength = r.pairCrc = 0;
        r.raw = r.rawOnly = r.deferred = false;
        r.taken++;
        r.wind = true;
        r.daily = today(shotDay) + 1;
        r.day = shotDay;
        if (r.taken == FRAMES) r.until = now + REST;
        return r;
    }

    Roll advance(int clicks) {
        if (!needsWind() || clicks < CLICKS) return this;
        Roll r = next();
        r.wind = false;
        return r;
    }

    Roll afterCooldown(long now) {
        if (taken != FRAMES || now < deadline()) return this;
        Roll r = next();
        r.number++;
        r.taken = 0;
        r.until = r.uncertainty = 0;
        r.wind = false;
        return r;
    }

    boolean valid() {
        return revision >= 0 && number > 0 && taken >= 0 && taken <= FRAMES && daily >= 0
            && (!wind || (ticket == 0 && taken > 0)) && ticket >= 0 && ticket <= revision
            && (taken == FRAMES ? wind && until > 0 : until == 0)
            && !(raw && rawOnly) && (ticket != 0 || (!raw && !rawOnly && !deferred && cropLength == 0))
            && cropLength >= 0 && (paired() && cropLength > 0 ? pairLength > 0 : pairLength == 0);
    }
}
