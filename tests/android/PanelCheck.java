package dev.roll67;

import android.app.Instrumentation;
import android.graphics.*;
import android.os.*;
import java.io.*;

/** Draw the shipping View over a calibration target. Never bundled in the camera APK. */
public class PanelCheck extends Instrumentation {
    public void onCreate(Bundle args) { super.onCreate(args); start(); }
    public void onStart() {
        final Bundle result = new Bundle();
        runOnMainSync(new Runnable() {
            public void run() {
                try {
                    Panel p = new Panel(getTargetContext());
                    Roll r = new Roll();
                    r.number = 4;
                    r.taken = 6;
                    r.wind = true;
                    p.roll = r;
                    p.today = 36;
                    p.turns = 1;
                    render(p, "wind");
                    r.taken = 10;
                    p.today = 40;
                    p.seconds = 74;
                    render(p, "cooldown");
                    r.taken = 6;
                    r.wind = false;
                    p.finder = p.live = true;
                    p.aspect = 4f / 3;
                    p.meter = "1/250  F5.6  ISO 400";
                    for (Roll.Format f : Roll.Format.values()) {
                        r.format = f;
                        render(p, f.name());
                    }
                    result.putString("status", "PASS");
                } catch (Exception failure) {
                    result.putString("error", failure.toString());
                }
            }
        });
        finish(-1, result);
    }

    private static void render(Panel p, String name) throws IOException {
        int width = p.finder ? 640 : 800, height = p.finder ? 480 : 450;
        Bitmap b = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint pen = new Paint();
        c.drawColor(0xff748380);
        if (p.finder) {
            c.translate(width / 2, height / 2);
            pen.setColor(0xff8e9c97);
            for (int n = -9; n < 10; n++) {
                c.drawLine(n * 40, -240, n * 40, 240, pen);
                c.drawLine(-320, n * 40, 320, n * 40, pen);
            }
            pen.setColor(0xfff5f0de);
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(2);
            c.drawCircle(0, 0, 80, pen);
            c.drawLine(-28, 0, 28, 0, pen);
            c.drawLine(0, -28, 0, 28, pen);
            c.translate(-width / 2, -height / 2);
        }
        p.layout(0, 0, width, height);
        p.draw(c);
        if (b.getPixel(0, height / 2) != Color.BLACK) throw new IOException("uncovered margin");
        if (!p.finder && b.getPixel(width / 2, height / 2 + 30) != Color.BLACK)
            throw new IOException("uncovered monitor");
        if (p.finder) {
            int n = 0;
            for (int x = 0; x < width; x++) if (b.getPixel(x, height / 2) != Color.BLACK) n++;
            if (Math.abs(n - width / 1.5 * p.roll.format.x / p.roll.format.y) > 2)
                throw new IOException("finder width " + n);
        }
        FileOutputStream out = new FileOutputStream(new File(Environment.getExternalStorageDirectory(), name + ".png"));
        try { b.compress(Bitmap.CompressFormat.PNG, 100, out); } finally { out.close(); }
        b.recycle();
    }
}
