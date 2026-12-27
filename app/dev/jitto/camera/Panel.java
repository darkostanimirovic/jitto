package dev.jitto.camera;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.os.SystemClock;

/** One transparent finder mask or one completely opaque film back. */
final class Panel extends View {
    static final int PAPER = 0xfff5efda, SILVER = 0xffbab9ae, AMBER = 0xffffb460;
    private static final Paint.Align CENTER = Paint.Align.CENTER;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path index = new Path();
    private final RectF arc = new RectF();
    private final FilmBack back;
    private final FinderLamps lamps = new FinderLamps();
    private long blinkUntil, unavailableUntil;
    final SelfTimer timer = new SelfTimer();
    final FinderOptions options = new FinderOptions();
    boolean loupe, firstWind, unmatched, confirmSkip;
    Roll roll;
    Setup setup;
    boolean finder, live, working, saving, applyFailed;
    float aspect = 16f / 9;
    String meter = "", problem, message;
    int seconds, turns;
    Meter reading;
    boolean windingDuringSave, advanced, chooseImport;
    private String hint;
    private boolean finderHint;
    private long hintUntil;

    void hint(String text) {
        hint = text;
        finderHint = finder;
        hintUntil = SystemClock.uptimeMillis() + 2200;
        postInvalidateDelayed(2250);
        invalidate();
    }

    Panel(Context context) {
        super(context);
        back = new FilmBack(context);
    }

    void loupeUnavailable() {
        unavailableUntil = SystemClock.uptimeMillis() + 1500;
        postInvalidateDelayed(1550);
        invalidate();
    }

    void blink() {
        blinkUntil = SystemClock.uptimeMillis() + 800;
        invalidate();
    }

    private boolean visible() {
        long remaining = blinkUntil - SystemClock.uptimeMillis();
        if (remaining <= 0) return true;
        postInvalidateDelayed(100);
        return ((remaining - 1) / 200) % 2 == 0;
    }

    private void text(Canvas c, String s, float x, float y, float size, int color, Paint.Align align) {
        pen.setColor(color);
        pen.setTextAlign(align);
        pen.setTextSize(size);
        c.drawText(s, x, y, pen);
    }

    private void fit(Canvas c, String s, float w, float y, float size, int color) {
        pen.setTextSize(size);
        text(c, s, w / 2, y, size * Math.min(1, (w - 32) / Math.max(1, pen.measureText(s))), color, CENTER);
    }

    private static final String[] SINGLE_DIGITS = {"00","01","02","03","04","05","06","07","08","09","10"};
    private static String two(int n) { return n < SINGLE_DIGITS.length ? SINGLE_DIGITS[n] : String.valueOf(n); }

    @Override protected void onDraw(Canvas c) {
        float h = 360, w = h * aspect;
        c.scale(getWidth() / w, getHeight() / h);
        pen.setTypeface(Typeface.DEFAULT);
        if (finder) {
            if (problem != null || unmatched || message != null || setup != null) {
                c.drawColor(Color.BLACK);
                fit(c, "Check monitor", w, 186, 16, AMBER);
            } else if (live && roll != null && roll.ready() && !working && !saving && !timer.active()) {
                finder(c, w, h);
            } else {
                // Mask the surface even if Sony delivers one more preview frame after the shutter.
                c.drawColor(Color.BLACK);
                if (timer.active()) {
                    back.timer(c, w / 2, h / 2, timer.seconds(SystemClock.elapsedRealtime()), false);
                } else if (roll != null && winding()) {
                    c.save();
                    c.translate(w / 2, 157);
                    c.scale(1.25f, 1.25f);
                    back.dial.draw(c, 0, 0, turns, true, saving, firstWind, visible());
                    c.restore();
                    fit(c, "WIND ON", w, 250, 17, SILVER);
                } else if (seconds > 0) {
                    pen.setTypeface(Typeface.MONOSPACE);
                    fit(c, remaining(), w, 179, 32, AMBER);
                    fit(c, "NEXT ROLL", w, 212, 14, SILVER);
                } else if (saving) back.dial.lamp(c, w - 34, h - 34);
            }
            return;
        }
        c.drawColor(Color.BLACK);
        if (problem != null && roll == null) {
            fit(c, problem, w, 169, 24, PAPER);
            fit(c, "MENU to exit", w, 213, 18, SILVER);
        } else if (setup != null) settings(c, w);
        else if (roll == null) fit(c, "Reading roll", w, 176, 24, PAPER);
        else if (unmatched && problem == null) {
            fit(c, confirmSkip ? "Leave this shot off the roll?" : "Cannot match one photo to this shot", w, 140, 22, PAPER);
            fit(c, "All originals stay in DCIM", w, 178, 17, SILVER);
            fit(c, confirmSkip ? "OK   Skip shot       ↓   Back" : "OK   Rescan       ↓   Skip options", w, 230, 18, AMBER);
        } else if (advanced) cropSwitch(c, w);
        else back(c, w);
    }

    private void settings(Canvas c, float w) {
        fit(c, "MENU  →  Camera Settings", w, 48, 22, AMBER);
        String[] lines = setup.directions();
        float y = 145 - 18 * (lines.length - 1);
        pen.setTypeface(Typeface.DEFAULT_BOLD);
        for (String line : lines) {
            fit(c, line, w, y, 23, PAPER);
            y += 36;
        }
        pen.setTypeface(Typeface.DEFAULT);
        if (setup.unknown) fit(c, setup.frame.readout(), w, 236, 16, SILVER);
        if (applyFailed) fit(c, "Use the Sony menu to change settings", w, 280, 19, AMBER);
        else if (setup.canApply()) fit(c, "Center  ·  Apply for this session", w, 280, 20, PAPER);
        fit(c, "MENU  ·  Exit Jitto Camera", w, 315, 17, SILVER);
    }

    private String remaining() { return two(seconds / 60) + ":" + two(seconds % 60); }

    private void finder(Canvas c, float w, float h) {
        // Fit the same 4480 x 3840 window used by both encoders.
        float unit = Math.min(w / 6000, h / 4000);
        float height = ArwCrop.HEIGHT * unit;
        float left = w / 2 + (ArwCrop.X - 12 - 3000) * unit;
        float right = left + ArwCrop.WIDTH * unit;
        float top = (h - height) / 2;
        pen.setColor(Color.BLACK);
        c.drawRect(0, 0, w, top, pen);
        c.drawRect(0, h - top, w, h, pen);
        c.drawRect(0, top, left, h - top, pen);
        c.drawRect(right, top, w, h - top, pen);
        if (options.grid != 0 && !loupe) guides(c, left, right, top, height);
        surround(c, left, right, top, height);
        pen.setTypeface(Typeface.MONOSPACE);
        if (options.histogram && !loupe) {
            c.save();
            if (top >= 15) {
                c.translate(w / 2, h - top / 2);
                c.clipRect(-w / 2, -top / 2, w / 2, top / 2);
                c.scale(1, Math.min(1, (top - 2) / 24));
            } else {
                // A wide output has no usable bottom band. Keep the aperture clear.
                c.translate((w + right) / 2, h / 2 + 12);
                c.rotate(-90);
            }
            distribution(c);
            c.restore();
        }
        if (timer.enabled) back.timer(c, (w + right) / 2, 58, timer.seconds(SystemClock.elapsedRealtime()), true);
        if (hintUntil > SystemClock.uptimeMillis() && finderHint)
            text(c, hint, left / 2, h / 2 + 40, 11, AMBER, CENTER);
        if (top >= 15) {
            float baseline = top / 2 + 4;
            pen.setTextSize(12);
            float size = 12 * Math.min(1, (right - left - 25) / Math.max(1, pen.measureText(meter)));
            text(c, meter, left + 1, baseline, size, PAPER, Paint.Align.LEFT);
            text(c, two(roll.taken), right - 1, baseline, 13, PAPER, Paint.Align.RIGHT);
        } else {
            c.save();
            c.rotate(-90, left / 2, h / 2);
            text(c, meter, left / 2, h / 2 + 5, 13, PAPER, CENTER);
            c.restore();
            text(c, two(roll.taken), w - left / 2, h - 16, 15, PAPER, CENTER);
        }
    }

    private void surround(Canvas c, float left, float right, float top, float height) {
        // A fine raised lip in the black mask, thirds graduations and a brass center index.
        for (int side = -1; side <= 1; side += 2) {
            c.save();
            c.translate(side < 0 ? left : right, top);
            c.scale(side, 1);
            pen.setColor(0xff373633);
            c.drawRect(2, 0, 3, height, pen);
            pen.setColor(0xff171716);
            c.drawRect(3, 0, 5, height, pen);
            for (int i = 0; i <= 6; i++) {
                float y = height * i / 6;
                if (i == 3) continue;
                boolean end = i == 0 || i == 6;
                pen.setColor(i % 2 == 0 ? 0xffaaa18d : 0xff625d51);
                c.drawRect(3, y - .65f, end ? 16 : i % 2 == 0 ? 12 : 7, y + .65f, pen);
            }
            index.reset();
            index.moveTo(3, height / 2);
            index.lineTo(10, height / 2 - 3);
            index.lineTo(10, height / 2 + 3);
            index.close();
            pen.setColor(0xffc39758);
            c.drawPath(index, pen);
            c.restore();
        }
        if (loupe || unavailableUntil > SystemClock.uptimeMillis()) {
            float x = left / 2, y = top + height / 2;
            pen.setStyle(Paint.Style.STROKE);
            pen.setColor(loupe ? AMBER : SILVER);
            pen.setStrokeWidth(2);
            c.drawCircle(x, y, 8, pen);
            c.drawLine(x + 6, y + 6, x + 13, y + 13, pen);
            if (!loupe) c.drawLine(x - 10, y + 10, x + 10, y - 10, pen);
            pen.setStyle(Paint.Style.FILL);
        }
    }

    private void distribution(Canvas c) {
        if (reading == null) {
            text(c, "Y —", 0, 4, 11, SILVER, CENTER);
            return;
        }
        text(c, reading.left, -88, 4, 12, reading.black > 0 ? AMBER : SILVER, Paint.Align.RIGHT);
        text(c, reading.right, 88, 4, 12, reading.white > 0 ? AMBER : SILVER, Paint.Align.LEFT);
        lamps.draw(c, reading);
    }

    // Two hairlines keep the guides visible against both skies and deep shadows.
    private void guides(Canvas c, float left, float right, float top, float height) {
        int cols = options.grid == 1 ? 3 : 8, rows = options.grid == 1 ? 3 : 6;
        pen.setStrokeWidth(0);
        for (int pass = 0; pass < 2; pass++) {
            pen.setColor(pass == 0 ? 0x50000000 : 0x50ffffff);
            float dx = pass * (360 * aspect) / getWidth(), dy = pass * 360f / getHeight();
            for (int i = 1; i < cols; i++) {
                float x = left + i * (right - left) / cols + dx;
                c.drawLine(x, top, x, top + height, pen);
            }
            for (int i = 1; i < rows; i++) {
                float y = top + i * height / rows + dy;
                c.drawLine(left, y, right, y, pen);
            }
        }
    }

    // Only visible after pressing Down on the rear display. Left/right move the switch, OK saves.
    private void cropSwitch(Canvas c, float w) {
        float x = w / 2;
        back.texture(c, w);
        pen.setTypeface(Typeface.MONOSPACE);
        fit(c, "C R O P", w, 125, 14, SILVER);
        text(c, "CAMERA", x - 74, 185, 17, chooseImport ? SILVER : AMBER, Paint.Align.RIGHT);
        text(c, "IMPORT", x + 74, 185, 17, chooseImport ? AMBER : SILVER, Paint.Align.LEFT);
        arc.set(x - 54, 165, x + 54, 196);
        pen.setColor(0xff6a5b47);
        c.drawRoundRect(arc, 8, 8, pen);
        arc.inset(2, 2);
        pen.setColor(0xff090907);
        c.drawRoundRect(arc, 7, 7, pen);
        float knob = x + (chooseImport ? 26 : -26);
        arc.set(knob - 23, 168, knob + 23, 192);
        pen.setColor(0xff524d43);
        c.drawRoundRect(arc, 5, 5, pen);
        pen.setColor(0xffaca28b);
        c.drawRect(knob - 18, 168, knob + 18, 169, pen);
        for (int i = -3; i <= 3; i++) {
            pen.setColor(i == 0 ? AMBER : 0xff241f1a);
            c.drawRect(knob + i * 5 - 1, 172, knob + i * 5 + 1, 189, pen);
        }
        fit(c, "←  →   Select     OK   Save     ↓   Cancel", w, 250, 14, SILVER);
    }

    private boolean winding() {
        return (!working && roll.needsWind()) || (windingDuringSave && turns < Roll.CLICKS);
    }

    private void back(Canvas c, float w) {
        boolean winding = winding();
        back.draw(c, w, roll.taken);
        back.dial.draw(c, w - 70, 68, turns, winding, saving, firstWind, !winding || visible());
        if (timer.enabled && problem == null)
            back.timer(c, w / 2, 132, timer.seconds(SystemClock.elapsedRealtime()), false);
        String note = problem != null ? problem : message;
        if (note != null) fit(c, note, w, 279, 20, AMBER);
        else if (seconds > 0)
            fit(c, remaining(), w, 278, 18, AMBER);
        else if (hintUntil > SystemClock.uptimeMillis() && !finderHint)
            fit(c, hint, w, 278, 16, SILVER);
    }
}
