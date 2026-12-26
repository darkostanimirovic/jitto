package dev.roll67;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;
import java.util.Locale;

/** One transparent finder mask or one completely opaque film back. */
final class Panel extends View {
    static final int PAPER = 0xfff4f1e7, SILVER = 0xffb8bbb4, AMBER = 0xffffba58;
    final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    Roll roll;
    boolean finder, live, working;
    float aspect = 16f / 9;
    String meter = "", problem, message;
    int seconds, today, turns;

    Panel(Context context) { super(context); }

    private void text(Canvas c, String s, float x, float y, float size, int color, Paint.Align align) {
        pen.setColor(color);
        pen.setTextAlign(align);
        pen.setTextSize(size);
        c.drawText(s, x, y, pen);
    }

    private static String two(int n) { return n < 10 ? "0" + n : String.valueOf(n); }

    @Override protected void onDraw(Canvas c) {
        float h = 360, w = h * aspect;
        c.scale(getWidth() / w, getHeight() / h);
        if (finder) {
            if (!live || roll == null || problem != null) { c.drawColor(Color.BLACK); return; }
            // Sony fits a 3:2 still in the display. Correct for non-square framebuffer pixels.
            float height = Math.min(h, w / 1.5f);
            float left = (w - height * roll.format.x / roll.format.y) / 2;
            float top = (h - height) / 2;
            pen.setColor(Color.BLACK);
            c.drawRect(0, 0, w, top, pen);
            c.drawRect(0, h - top, w, h, pen);
            c.drawRect(0, top, left, h - top, pen);
            c.drawRect(w - left, top, w, h - top, pen);
            pen.setTypeface(Typeface.MONOSPACE);
            String count = two(roll.taken);
            int tint = roll.wind || working ? AMBER : PAPER;
            if (top >= 15) {
                float y = h - top / 2 + 4;
                text(c, meter, left + 1, y, 13, PAPER, Paint.Align.LEFT);
                text(c, count, w - left - 1, y, 13, tint, Paint.Align.RIGHT);
            } else {
                c.save();
                c.rotate(-90, left / 2, h / 2);
                text(c, meter, left / 2, h / 2 + 5, 14, PAPER, Paint.Align.CENTER);
                c.restore();
                text(c, count, w - left / 2, h - 16, 15, tint, Paint.Align.CENTER);
            }
            return;
        }

        c.drawColor(Color.BLACK);
        if (roll == null) {
            pen.setTypeface(Typeface.DEFAULT);
            text(c, problem == null ? "Reading roll" : problem, w / 2, 176, 24, PAPER, Paint.Align.CENTER);
            if (problem != null) text(c, "MENU to exit", w / 2, 217, 18, SILVER, Paint.Align.CENTER);
            return;
        }
        float margin = w * .075f;
        pen.setTypeface(Typeface.MONOSPACE);
        text(c, "ROLL " + String.format(Locale.US, "%03d", roll.number), margin, 55, 23, PAPER, Paint.Align.LEFT);
        text(c, roll.format.toString(), w - margin, 55, 23, PAPER, Paint.Align.RIGHT);
        String[] values = {two(roll.taken), two(Roll.FRAMES - roll.taken), two(today)};
        String[] labels = {"TAKEN", "LEFT", "TODAY"};
        for (int i = 0; i < 3; i++) {
            float x = w * (.19f + .31f * i);
            pen.setTypeface(Typeface.DEFAULT);
            text(c, values[i], x, 164, values[i].length() > 3 ? 48 : 72, PAPER, Paint.Align.CENTER);
            pen.setTypeface(Typeface.MONOSPACE);
            text(c, labels[i], x, 197, 18, SILVER, Paint.Align.CENTER);
        }
        float pitch = (w - 2 * margin + 5) / Roll.FRAMES;
        for (int i = 0; i < Roll.FRAMES; i++) {
            pen.setColor(i < roll.taken ? PAPER : 0xff353735);
            c.drawRect(margin + i * pitch, 230, margin + (i + 1) * pitch - 5, 238, pen);
        }
        String action = "Ready";
        if (problem != null) action = problem;
        else if (message != null) action = message;
        else if (working) action = "Saving";
        else if (seconds > 0) action = "Next roll in " + two(seconds / 60) + ":" + two(seconds % 60);
        else if (roll.wind) action = (roll.taken == Roll.FRAMES ? "Load next roll" : "Wind forward")
                                   + "   " + turns + "/" + Roll.CLICKS;
        pen.setTypeface(Typeface.DEFAULT_BOLD);
        text(c, action, w / 2, 303, Math.min(26, w * 1.52f / action.length()),
             roll.ready() && !working && problem == null ? PAPER : AMBER, Paint.Align.CENTER);
    }
}
