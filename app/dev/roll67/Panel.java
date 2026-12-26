package dev.roll67;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.os.SystemClock;
import java.io.IOException;
import java.io.InputStream;

/** One transparent finder mask or one completely opaque film back. */
final class Panel extends View {
    static final int PAPER = 0xfff5efda, SILVER = 0xffbab9ae, AMBER = 0xffffb460;
    private static final int INDEX = 0xffec933b;
    private static final Paint.Align CENTER = Paint.Align.CENTER;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path index = new Path();
    private final RectF arc = new RectF();
    private final Bitmap plate;
    private final Rect sample = new Rect();
    private static final int[] LAMPS = {504, 570, 636, 703, 770, 836, 902, 969, 1035, 1102};
    private long blinkUntil, unavailableUntil;
    boolean loupe;
    Roll roll;
    Setup setup;
    boolean finder, live, working, saving, applyFailed;
    float aspect = 16f / 9;
    String meter = "", problem, message;
    int seconds, turns, elapsed, progress = -1, compensation = Integer.MIN_VALUE;

    Panel(Context context) {
        super(context);
        Bitmap texture = null;
        try {
            InputStream stream = context.getAssets().open("back.png");
            try {
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = 2;
                texture = BitmapFactory.decodeStream(stream, null, options);
            } finally { stream.close(); }
        } catch (IOException ignored) { /* Opaque black remains a usable film back. */ }
        plate = texture;
    }

    void loupeUnavailable() {
        unavailableUntil = SystemClock.uptimeMillis() + 1500;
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

    private static String two(int n) { return n < 10 ? "0" + n : String.valueOf(n); }

    @Override protected void onDraw(Canvas c) {
        float h = 360, w = h * aspect;
        c.scale(getWidth() / w, getHeight() / h);
        pen.setTypeface(Typeface.DEFAULT);
        if (finder) {
            if (live && roll != null && problem == null) finder(c, w, h);
            else {
                c.drawColor(Color.BLACK);
                if (saving && problem == null) saveIndicator(c, w / 2, h / 2);
                else if (problem != null && roll != null) fit(c, "Check monitor", w, 186, 16, AMBER);
            }
            return;
        }
        c.drawColor(Color.BLACK);
        if (problem != null && roll == null) {
            fit(c, problem, w, 169, 24, PAPER);
            fit(c, "MENU to exit", w, 213, 18, SILVER);
        } else if (setup != null) settings(c, w);
        else if (roll == null) fit(c, "Reading roll", w, 176, 24, PAPER);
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
        fit(c, "MENU  ·  Exit Roll67", w, 315, 17, SILVER);
    }

    private String stage() {
        if (progress < 0) return "Saving";
        if (progress >= 100) return "Verifying";
        return "Cropping";
    }

    private void saveIndicator(Canvas c, float x, float y) {
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(2);
        pen.setColor(0xff43423b);
        c.drawCircle(x, y - 10, 32, pen);
        if (progress >= 0) {
            pen.setColor(AMBER);
            arc.set(x - 32, y - 42, x + 32, y + 22);
            c.drawArc(arc, -90, progress * 3.6f, false, pen);
        }
        pen.setStyle(Paint.Style.FILL);
        pen.setTypeface(Typeface.MONOSPACE);
        text(c, progress >= 0 && progress < 100 ? progress + "%" : elapsed + "s",
                x, y - 4, 17, PAPER, CENTER);
        pen.setTypeface(Typeface.DEFAULT);
        text(c, stage(), x, y + 50, 17, SILVER, CENTER);
    }

    private void finder(Canvas c, float w, float h) {
        // Fit the same 3360 x 3920 window used by both encoders.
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
        surround(c, left, right, top, height);
        // Fine framing marks with a dark keyline remain readable on light and dark subjects.
        float x = (left + right) / 2, y = h / 2, r = height * .073f;
        pen.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 2; i++) {
            pen.setStrokeWidth(i == 0 ? 2.2f : .9f);
            pen.setColor(i == 0 ? 0x77000000 : 0xbbfffbea);
            c.drawCircle(x, y, r, pen);
            for (int side = -1; side <= 1; side += 2) {
                c.drawLine(x + side * (r - 4), y, x + side * (r + 6), y, pen);
                c.drawLine(x, y + side * (r - 4), x, y + side * (r + 6), pen);
                float edge = side == -1 ? left : right;
                c.drawLine(edge, y, edge - side * 8, y, pen);
            }
        }
        pen.setStyle(Paint.Style.FILL);
        pen.setTypeface(Typeface.MONOSPACE);
        int tint = roll.wind || working ? AMBER : PAPER;
        if (roll.wind && blinkUntil > SystemClock.uptimeMillis() && visible())
            windIcon(c, (w + right) / 2, h / 2);
        if (top >= 15) {
            float baseline = h - top / 2 + 4;
            text(c, meter, left + 1, baseline, 12, PAPER, Paint.Align.LEFT);
            float start = right - 113;
            if (compensation != Integer.MIN_VALUE && start > left + pen.measureText(meter) + 9)
                scale(c, start, baseline - 4);
            text(c, two(roll.taken), right - 1, baseline, 13, tint, Paint.Align.RIGHT);
        } else {
            c.save();
            c.rotate(-90, left / 2, h / 2);
            text(c, meter, left / 2, h / 2 + 5, 13, PAPER, CENTER);
            c.restore();
            text(c, two(roll.taken), w - left / 2, h - 16, 15, tint, CENTER);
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

    // Exposure compensation in third stops. Do not substitute a made-up meter reading.
    private void scale(Canvas c, float left, float y) {
        text(c, "−", left, y + 3, 11, SILVER, CENTER);
        text(c, "+", left + 84, y + 3, 11, SILVER, CENTER);
        for (int i = -6; i <= 6; i++) {
            float x = left + 42 + 5 * i;
            boolean selected = i == Math.max(-6, Math.min(6, compensation));
            pen.setColor(selected ? PAPER : 0xff868980);
            float h = selected ? 5 : i % 3 == 0 ? 3 : 1.5f;
            c.drawRect(x - 1, y - h, x + 1, y + h, pen);
        }
    }

    private void windIcon(Canvas c, float x, float y) {
        pen.setColor(INDEX);
        index.reset();
        for (int i = 0; i < 2; i++) {
            float start = x - 14 + i * 15;
            index.moveTo(start, y - 9);
            index.lineTo(start + 13, y);
            index.lineTo(start, y + 9);
            index.close();
        }
        c.drawPath(index, pen);
    }

    // Source coordinates refer to the original 1672 x 941 plate. Reuse its lit and
    // unlit glass, clean enamel and brass pointer as sprites on the sampled bitmap.
    private void patch(Canvas c, int sx, int sy, int width, int height, float dx, float dy) {
        sample.set(sx / 2, sy / 2, (sx + width) / 2, (sy + height) / 2);
        arc.set(dx, dy, dx + width, dy + height);
        c.drawBitmap(plate, sample, arc, pen);
    }

    private void back(Canvas c, float w) {
        boolean winding = roll.wind && seconds == 0;
        float fraction = working ? 1 : (float)turns / Roll.CLICKS;
        if (plate != null) {
            c.save();
            c.translate(w / 2, 180);
            float scale = 360f / 940;
            c.scale(scale, scale);
            c.translate(-836, -470);
            arc.set(0, 0, 1672, 940);
            pen.setColor(Color.WHITE);
            c.drawBitmap(plate, null, arc, pen);
            patch(c, 728, 482, 36, 26, 684, 482);
            for (int i = 0; i < Roll.FRAMES; i++) {
                int source = i < roll.taken ? 570 : 902;
                patch(c, source - 32, 438, 64, 44, LAMPS[i] - 32, 438);
            }
            if (winding) {
                float position = LAMPS[0] + (LAMPS[9] - LAMPS[0]) * fraction;
                patch(c, 688, 482, 28, 24, position - 14, 482);
            }
            if (!winding || !visible()) {
                patch(c, 436, 444, 32, 46, 1152, 444);
                patch(c, 436, 444, 32, 46, 1184, 444);
            }
            c.restore();
        } else {
            // If the texture cannot be loaded, retain a functional exposure counter.
            fit(c, two(roll.taken) + " / 10", w, 185, 20, PAPER);
            if (winding && visible()) windIcon(c, w / 2 + 86, 180);
        }
        String note = problem != null ? problem : message;
        if (note != null) fit(c, note, w, 254, 20, AMBER);
        else if (saving) saveIndicator(c, w / 2, 83);
        else if (seconds > 0)
            fit(c, two(seconds / 60) + ":" + two(seconds % 60), w, 243, 18, AMBER);
    }
}
