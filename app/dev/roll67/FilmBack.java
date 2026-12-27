package dev.roll67;

import android.content.Context;
import android.graphics.*;
import java.io.IOException;
import java.io.InputStream;

/** Draw the rear plate and its lamps using one sampled bitmap and reusable source rectangles. */
final class FilmBack {
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF arc = new RectF();
    private final Bitmap plate, badge;
    private final Path arrow = new Path();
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
        badge = nameplate(context);
        arrow.moveTo(6.4f, -1);
        arrow.lineTo(13.4f, -2.6f);
        arrow.lineTo(11.6f, 4.6f);
        arrow.close();
    }

    // Bake the bevel, brushed face and recessed wordmark once. The source is the
    // approved Jitto Silver signature rasterized from docs/identity/silver/jitto.svg.
    private Bitmap nameplate(Context context) {
        Bitmap mark;
        try {
            InputStream stream = context.getAssets().open("signature.png");
            try { mark = BitmapFactory.decodeStream(stream); }
            finally { stream.close(); }
        } catch (IOException unavailable) { return null; }
        if (mark == null) return null;
        Bitmap result = Bitmap.createBitmap(168, 56, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(result);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        arc.set(0, 0, 168, 56);
        p.setColor(0xff050504);
        c.drawRoundRect(arc, 7, 7, p);
        arc.inset(2, 2);
        p.setShader(new LinearGradient(0, 2, 0, 54, 0xffa19e91, 0xff282724, Shader.TileMode.CLAMP));
        c.drawRoundRect(arc, 6, 6, p);
        arc.inset(2, 2);
        p.setShader(new LinearGradient(7, 2, 141, 72,
                new int[]{0xff3f3e39, 0xff54534d, 0xff373733}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(arc, 4, 4, p);
        p.setShader(null);
        for (int i = 0; i < 140; i++) {
            int x = 6 + (37 * i) % 108, y = 6 + (17 * i) % 44;
            p.setColor(i % 3 == 0 ? 0x09ffffff : 0x16000000);
            c.drawRect(x, y, x + 8 + (i * 29) % 40, y + 1, p);
        }
        p.setColor(Color.WHITE); // Reset the translucent brush before stamping the mark.
        arc.set(23, 15, 145, 44);
        p.setColorFilter(new PorterDuffColorFilter(0xff858276, PorterDuff.Mode.SRC_IN));
        c.drawBitmap(mark, null, arc, p);
        arc.offset(0, -1.5f);
        p.setColorFilter(new PorterDuffColorFilter(0xff10100e, PorterDuff.Mode.SRC_IN));
        c.drawBitmap(mark, null, arc, p);
        mark.recycle();
        return result;
    }

    // A slotted take-up spool turns with each click. The arrow gives the direction
    // and the traveling brass index below the lamps shows the remaining distance.
    void spool(Canvas c, float x, float y, int turns) {
        c.save();
        c.translate(x, y);
        pen.setColor(0xffec9e42);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(2);
        arc.set(-10, -10, 10, 10);
        c.drawArc(arc, 171, 181, false, pen);
        pen.setStyle(Paint.Style.FILL);
        c.drawPath(arrow, pen);
        pen.setColor(0xffb97c37);
        c.drawCircle(0, 0, 6.4f, pen);
        pen.setColor(0xff392914);
        c.drawCircle(0, 0, 5.1f, pen);
        c.rotate(-55 + 300f * turns / Roll.CLICKS);
        pen.setColor(0xffffbd60);
        c.drawRect(-4.5f, -1, 4.5f, 1, pen);
        c.drawCircle(3.3f, 0, 1.8f, pen);
        c.restore();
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

    boolean draw(Canvas c, float w, int taken, boolean winding, float fraction) {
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
        // Cover the old artwork even when the wind cue is lit.
        patch(c, 436, 444, 32, 46, 1152, 444);
        patch(c, 436, 444, 32, 46, 1184, 444);
        c.restore();
        if (badge != null) {
            arc.set(w / 2 - 42, 300, w / 2 + 42, 328);
            c.drawBitmap(badge, null, arc, pen);
        }
        return true;
    }
}
