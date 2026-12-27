package dev.jitto.camera;

import android.graphics.*;

/** Frosted cells under one diffuser. Only the visual spill crosses into neighboring wells. */
final class FinderLamps {
    private static final int PITCH = 5, ROW = 4;
    private static final int WIDTH = PITCH * Meter.BARS, HEIGHT = ROW * Meter.PEAK;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF box = new RectF();
    private final Bitmap[] light = new Bitmap[Meter.PEAK + 1], warning = new Bitmap[Meter.PEAK + 1];
    private final Bitmap wells = Bitmap.createBitmap(2 * WIDTH, 2 * HEIGHT, Bitmap.Config.ARGB_8888);

    FinderLamps() {
        Canvas c = new Canvas(wells);
        c.scale(2, 2);
        pen.setColor(0xff24231f);
        for (int i = 0; i < Meter.BARS; i++) {
            for (int j = 0; j < Meter.PEAK; j++) {
                float x = PITCH * (i + .5f), y = ROW * (j + .5f);
                box.set(x - 1.8f, y - 1.3f, x + 1.8f, y + 1.3f);
                c.drawRoundRect(box, 1.2f, 1.2f, pen);
            }
        }
        // Precompute the five possible stacks. No live blur or per-update bitmap allocation.
        for (int n = 1; n <= Meter.PEAK; n++) {
            light[n] = stack(n, false);
            warning[n] = stack(n, true);
        }
    }

    private Bitmap stack(int n, boolean edge) {
        Bitmap image = Bitmap.createBitmap(56, 4 * (HEIGHT + 8), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(image);
        c.scale(4, 4);
        c.translate(7, HEIGHT + 4 - ROW / 2f);
        Shader halo = new RadialGradient(0, 0, 6.6f,
                edge ? 0x74ff812a : 0x42ffc270, 0x00ffae50, Shader.TileMode.CLAMP);
        Shader lamp = new RadialGradient(0, -.2f, 2.2f,
                edge ? 0xffffca6d : 0xfff5e8c8, edge ? 0xffce5e18 : 0xffb39d7b, Shader.TileMode.CLAMP);
        pen.setColor(Color.WHITE);
        for (int i = 0; i < n; i++) {
            c.save();
            c.scale(1, .78f);
            pen.setShader(halo);
            c.drawCircle(0, 0, 6.6f, pen);
            pen.setShader(lamp);
            box.set(-1.85f, -1.7f, 1.85f, 1.7f);
            c.drawRoundRect(box, 1.35f, 1.35f, pen);
            c.restore();
            c.translate(0, -ROW);
        }
        pen.setShader(null);
        return image;
    }

    void draw(Canvas c, Meter reading) {
        box.set(-WIDTH / 2, -HEIGHT / 2, WIDTH / 2, HEIGHT / 2);
        c.drawBitmap(wells, null, box, pen);
        for (int i = 0; i < Meter.BARS; i++) {
            int level = reading.height(i);
            if (level == 0) continue;
            boolean edge = (i == 0 && reading.black > 0) || (i == Meter.BARS - 1 && reading.white > 0);
            float x = -WIDTH / 2 + PITCH * (i + .5f);
            box.set(x - 7, -HEIGHT / 2 - 4, x + 7, HEIGHT / 2 + 4);
            c.drawBitmap(edge ? warning[level] : light[level], null, box, pen);
        }
    }
}
