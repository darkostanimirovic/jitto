package dev.jitto.camera;

import android.os.SystemClock;
import com.sony.scalar.sysutil.*;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.SimpleTimeZone;

/** Use the camera's date and zone at launch, then elapsed time (including sleep). */
final class BodyClock implements Session.Clock {
    private final Calendar local;
    private final long base;

    BodyClock() {
        PlainCalendar t = TimeUtil.getCurrentCalendar();
        PlainTimeZone z = TimeUtil.getCurrentTimeZone();
        if (t.year < 2016 || t.year > 2100) throw new IllegalStateException("Set camera clock");
        local = new GregorianCalendar(new SimpleTimeZone((z.gmtDiff + z.summerTimeDiff) * 60000, "camera"));
        local.setLenient(false);
        local.clear();
        local.set(t.year, t.month - 1, t.day, t.hour, t.minute, t.second);
        base = local.getTimeInMillis() - SystemClock.elapsedRealtime();
    }

    public long now() { return base + SystemClock.elapsedRealtime(); }
    public synchronized int day() {
        local.setTimeInMillis(now());
        return local.get(Calendar.YEAR) * 10000 + (local.get(Calendar.MONTH) + 1) * 100
             + local.get(Calendar.DAY_OF_MONTH);
    }
}
