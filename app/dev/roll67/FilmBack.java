package dev.roll67;

import android.content.Context;
import android.graphics.*;
import java.io.IOException;
import java.io.InputStream;

/** Draw the rear plate and its lamps using one sampled bitmap and reusable source rectangles. */
final class FilmBack {
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF arc = new RectF();
    private final Bitmap plate;
    private final Rect sample = new Rect();
    private static final int[] LAMPS = {504, 570, 636, 703, 770, 836, 902, 969, 1035, 1102};

    FilmBack(Context context) {
        Bitmap texture = null;
        try {
            InputStream stream = context.getAssets().open("back.png");
            try {
                BitmapFactory.Options options = new BitmapFactory.Options();
                // The plate is opaque. Keep it at half resolution and two bytes per pixel.
                options.inSampleSize = 2;
                options.inPreferredConfig = Bitmap.Config.RGB_565;
                texture = BitmapFactory.decodeStream(stream, null, options);
            } finally { stream.close(); }
        } catch (IOException ignored) { /* Opaque black remains a usable film back. */ }
        plate = texture;
    }

    // Source coordinates refer to the original 1672 x 941 plate. Reuse its lit and
    // unlit glass, clean enamel and brass pointer as sprites on the sampled bitmap.
    private void patch(Canvas c, int sx, int sy, int width, int height, float dx, float dy) {
        sample.set(sx / 2, sy / 2, (sx + width) / 2, (sy + height) / 2);
        arc.set(dx, dy, dx + width, dy + height);
        c.drawBitmap(plate, sample, arc, pen);
    }

    void texture(Canvas c, float w) {
        if (plate != null) {
            arc.set(0, 0, w, 360);
            sample.set(0, 0, plate.getWidth(), plate.getHeight() / 3);
            pen.setColor(Color.WHITE);
            c.drawBitmap(plate, sample, arc, pen);
        }
    }

    // Small mechanical self-timer mark. Count down outside the finder aperture.
    void timer(Canvas c, float x, float y, int seconds, boolean finder) {
        boolean running = seconds > 0;
        c.save();
        c.translate(x, y);
        if (finder) c.scale(.74f, .74f);
        pen.setColor(running ? Panel.AMBER : 0xffdaa562);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.6f);
        pen.setStrokeCap(Paint.Cap.ROUND);
        float dial = running ? -10 : -13;
        c.drawCircle(dial, 0, 8, pen);
        c.drawLine(dial - 2, -11, dial + 2, -11, pen);
        c.drawLine(dial + 6, -6, dial + 7.5f, -7.5f, pen);
        c.save();
        c.rotate(running ? (3 - seconds) * 120 : 42, dial, 0);
        c.drawLine(dial, 0, dial, -5, pen);
        c.restore();
        pen.setStrokeCap(Paint.Cap.BUTT);
        pen.setStyle(Paint.Style.FILL);
        pen.setTypeface(Typeface.MONOSPACE);
        pen.setTextSize(running ? 21 : 15);
        c.drawText(running ? String.valueOf(seconds) : "3s", running ? 4 : 1, running ? 7 : 5, pen);
        c.restore();
    }

    boolean draw(Canvas c, float w, int taken, boolean winding, float fraction, boolean icon) {
        if (plate == null) return false;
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
            int source = i < taken ? 570 : 902;
            patch(c, source - 32, 438, 64, 44, LAMPS[i] - 32, 438);
        }
        if (winding) {
            float position = LAMPS[0] + (LAMPS[9] - LAMPS[0]) * fraction;
            patch(c, 688, 482, 28, 24, position - 14, 482);
        }
        if (!icon) {
            patch(c, 436, 444, 32, 46, 1152, 444);
            patch(c, 436, 444, 32, 46, 1184, 444);
        }
        c.restore();
        return true;
    }
}
