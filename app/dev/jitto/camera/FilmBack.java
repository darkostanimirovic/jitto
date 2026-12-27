package dev.jitto.camera;

import android.content.Context;
import android.graphics.*;
import java.io.IOException;
import java.io.InputStream;

/** Static machined surfaces are rasterized once. Only the dial and glass change on a click. */
final class FilmBack {
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF arc = new RectF();
    private final Bitmap rubber, badge, window, on, off;
    private final WindDial dial = new WindDial();
    FilmBack(Context context) {
        Bitmap texture = null;
        try {
            InputStream stream = context.getAssets().open("back.png");
            try {
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = 2;
                options.inPreferredConfig = Bitmap.Config.RGB_565;
                texture = BitmapFactory.decodeStream(stream, null, options);
            } finally { stream.close(); }
        } catch (IOException ignored) { /* The cutouts and controls work on plain black too. */ }
        rubber = texture == null ? null : backing(texture);
        badge = recess(66, 54, true);
        window = recess(308, 46, false);
        on = glass(true);
        off = glass(false);
    }

    // The shared Lab texture includes an older counter. Replace only its footprint
    // with adjacent rubber. Feather the edges once so the grain has no mirrored seams.
    private Bitmap backing(Bitmap source) {
        int w = source.getWidth(), h = source.getHeight();
        Bitmap result = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
        Canvas c = new Canvas(result);
        float[] gray = { .46f,.82f,.22f,0,1, .46f,.82f,.22f,0,1, .46f,.82f,.22f,0,1, 0,0,0,1,0 };
        pen.setColorFilter(new ColorMatrixColorFilter(gray));
        c.drawBitmap(source, 0, 0, pen);
        c.translate(0, h / 4);
        for (int i = 8; i >= 0; i--) {
            c.save();
            c.clipRect(w / 5 - 2*i, h / 6 - 2*i, w * 4 / 5 + 2*i, h / 3 + 2*i);
            pen.setAlpha(255 / (i + 1));
            c.drawBitmap(source, 0, 0, pen);
            c.restore();
        }
        pen.setColorFilter(null);
        source.recycle();
        return result;
    }

    private void bevel(Canvas c, float radius, int top, int bottom) {
        pen.setShader(new LinearGradient(0, arc.top, 0, arc.bottom, top, bottom, Shader.TileMode.CLAMP));
        c.drawRoundRect(arc, radius, radius, pen);
        pen.setShader(null);
    }

    private Bitmap recess(int width, int height, boolean logo) {
        Bitmap image = Bitmap.createBitmap(width * 2, height * 2, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(image);
        c.scale(2, 2);
        // The lower lip catches the light. The upper edge shades the plate underneath.
        pen.setColor(Color.WHITE);
        arc.set(0, 0, width, height);
        bevel(c, 10, 0xff040403, 0xff54524d);
        arc.inset(1, 1);
        bevel(c, 9, 0xff000000, 0xff070706);
        arc.inset(2, 2);
        pen.setShader(new LinearGradient(0, 3, 0, height-3, logo
                ? new int[]{0xff0d0d0c, 0xff4e4d49, 0xff76756e, 0xff56554f}
                : new int[]{0xff020202, 0xff232320, 0xff373733, 0xff252522},
                new float[]{0,.18f,.72f,1}, Shader.TileMode.CLAMP));
        c.drawRoundRect(arc, 7, 7, pen);
        pen.setShader(null);
        for (int i = 0; i < width * 3; i++) {
            float x = 6 + (37 * i) % (width - 24), y = 7 + ((47 * i) % (height * 2 - 26)) / 2f;
            pen.setColor(i % 3 == 0 ? 0x07ffffff : 0x0d000000);
            c.drawRect(x, y, Math.min(width - 6, x + 5 + i % 36), y + .5f, pen);
        }
        if (logo) {
            // Same two touching semicircles and 20% offset as the Jitto Silver mark.
            c.translate(width / 2, height / 2);
            Path mark = new Path();
            arc.set(-12, -15, 18, 15);
            mark.arcTo(arc, 180, 180);
            arc.offset(-6, 0);
            mark.arcTo(arc, 0, 180);
            mark.close();
            c.translate(0, 1);
            pen.setColor(0xffafaea4);
            c.drawPath(mark, pen);
            c.translate(0, -1);
            pen.setColor(0xff10100e);
            c.drawPath(mark, pen);
        }
        return image;
    }

    private Bitmap glass(boolean lit) {
        Bitmap image = Bitmap.createBitmap(48, 26, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(image);
        pen.setColor(Color.WHITE);
        arc.set(0, 0, 48, 26);
        bevel(c, 5, 0xff050504, 0xff706d64);
        arc.inset(1.5f, 2);
        bevel(c, 4, 0xff060604, 0xff100f0c);
        arc.inset(2, 3);
        bevel(c, 3, lit ? 0xff935f2b : 0xff4a4945, lit ? 0xffca8a41 : 0xff1b1a18);
        arc.inset(1, 1);
        if (lit) {
            c.translate(24, 13);
            c.scale(1, .38f);
            pen.setShader(new RadialGradient(0, 0, 21, 0xffffdf9b, 0x00ef9d50, Shader.TileMode.CLAMP));
            c.drawCircle(0, 0, 21, pen);
            pen.setShader(null);
        }
        return image;
    }

    void texture(Canvas c, float w) {
        if (rubber == null) return;
        arc.set(0, 0, w, 360);
        pen.setColor(Color.WHITE);
        c.drawBitmap(rubber, null, arc, pen);
    }

    private void place(Canvas c, Bitmap image, float x, float y) {
        float halfW = image.getWidth() / 4f, halfH = image.getHeight() / 4f;
        arc.set(x - halfW, y - halfH, x + halfW, y + halfH);
        c.drawBitmap(image, null, arc, pen);
    }

    void draw(Canvas c, float w, int taken) {
        texture(c, w);
        pen.setColor(Color.WHITE);
        place(c, badge, 64, 60);
        place(c, window, w / 2, 216);
        for (int i = 0; i < Roll.FRAMES; i++)
            place(c, i < taken ? on : off, w / 2 + (i - 4.5f) * 28, 216);
    }

    void wind(Canvas c, float w, int clicks, boolean winding, boolean saving, boolean hint, boolean visible) {
        dial.draw(c, w - 70, 68, clicks, winding, saving, hint, visible);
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

}
