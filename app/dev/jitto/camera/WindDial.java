package dev.jitto.camera;

import android.graphics.*;

/** One jewel rides on the knurled dial. Its position is the winding progress. */
final class WindDial {
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF bounds = new RectF();
    private final Path head = new Path();
    private final Bitmap wheel = Bitmap.createBitmap(172, 172, Bitmap.Config.ARGB_8888);
    private final Shader amber = lens(0xffffe3a3, 0xffe08a2f, 0xff693811);
    private final Shader red = lens(0xffffae83, 0xffdd4423, 0xff781902);
    private final Shader dark = lens(0xff4b443f, 0xff282420, 0xff100e0d);

    WindDial() {
        Canvas c = new Canvas(wheel);
        c.translate(86, 86);
        c.scale(2, 2);
        disc(c, 40, 0xff141411);
        for (int i = 0; i < 40; i++) {
            bounds.set(-2.4f, -42, 2.4f, -32);
            pen.setColor(0xff575650);
            c.drawRoundRect(bounds, 1, 1, pen);
            pen.setColor(0xffa29e92);
            c.drawRect(-2, -41.6f, -1.2f, -35, pen);
            pen.setColor(0xff252421);
            c.drawRect(.6f, -41.5f, 2.4f, -34, pen);
            c.rotate(9);
        }
        disc(c, 35, 0xff151412);
        disc(c, 34, 0xff817e76);
        disc(c, 33, 0xff292825);
        disc(c, 31, 0xff171715);
        pen.setShader(new RadialGradient(-10, -7, 41, 0xff4b4a46, 0xff2a2926, Shader.TileMode.CLAMP));
        c.drawCircle(0, 0, 30, pen);
        pen.setShader(null);
        // A shallow thumb grip gives the face an orientation even with the lamp out.
        for (int i = -3; i <= 3; i++) {
            float y = i * 3.8f + 5, span = i == 3 ? 14 : 18;
            pen.setColor(0xff64625c);
            c.drawRect(-span, y, span, y + 1.2f, pen);
            pen.setColor(0xff171613);
            c.drawRect(-span, y - 1, span, y + .4f, pen);
        }
        head.moveTo(33, -36);
        head.lineTo(46, -34);
        head.lineTo(43, -47);
        head.close();
    }

    private static Shader lens(int hot, int center, int edge) {
        return new RadialGradient(-1, -1, 8, new int[]{hot, center, edge},
                new float[]{0, .65f, 1}, Shader.TileMode.CLAMP);
    }

    private void disc(Canvas c, float r, int color) {
        pen.setColor(color);
        c.drawCircle(0, 0, r, pen);
    }

    void lamp(Canvas c, float x, float y) {
        pen.setColor(0xff494138);
        c.drawCircle(x, y, 5.5f, pen);
        pen.setColor(0xff160e09);
        c.drawCircle(x, y + .4f, 4.6f, pen);
        pen.setColor(0xffc64822);
        c.drawCircle(x, y, 3.9f, pen);
        pen.setColor(0xffff9d50);
        c.drawCircle(x - .5f, y - .7f, 2.7f, pen);
        pen.setColor(0xffffde9b);
        c.drawCircle(x - 1, y - 1.4f, 1, pen);
    }

    void draw(Canvas c, float x, float y, int clicks, boolean winding, boolean saving,
              boolean hint, boolean visible) {
        c.save();
        c.translate(x, y);
        c.translate(0, 2);
        disc(c, 47, 0xff383732);
        c.translate(0, -2);
        disc(c, 48, 0xff060605);
        disc(c, 46, 0xff141411);
        disc(c, 44, 0xff000000);
        if (hint && winding) {
            bounds.set(-56, -56, 56, 56);
            pen.setColor(Panel.AMBER);
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(2.2f);
            c.drawArc(bounds, 212, 104, false, pen);
            pen.setStyle(Paint.Style.FILL);
            c.drawPath(head, pen);
        }
        if (winding) c.rotate(-270 + 270f * clicks / Roll.CLICKS);
        bounds.set(-43, -43, 43, 43);
        pen.setColor(Color.WHITE);
        c.drawBitmap(wheel, null, bounds, pen);
        c.translate(0, -18);
        disc(c, 9.5f, 0xff77746b);
        disc(c, 8.5f, 0xff060604);
        pen.setColor(Color.WHITE);
        pen.setShader(winding ? (visible ? amber : dark) : saving ? red : dark);
        c.drawCircle(0, 0, 7, pen);
        pen.setShader(null);
        pen.setColor(0x8ffffcda);
        c.drawCircle(-2, -2.5f, 1.3f, pen);
        c.restore();
    }
}
