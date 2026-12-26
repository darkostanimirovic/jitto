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
                    StillFrame wide = new StillFrame("16:9", "large", "6000x3376");
                    p.setup = new Setup(wide, "single", "raw");
                    render(p, "settings");
                    p.setup = null;
                    Roll r = new Roll();
                    r.number = 4;
                    p.roll = r;
                    render(p, "empty");
                    r.taken = 6;
                    r.wind = true;
                    p.turns = 0;
                    int start = render(p, "start");
                    p.turns = 12;
                    int moving = render(p, "wind");
                    p.turns = 26;
                    int end = render(p, "last");
                    r.wind = false;
                    render(p, "ready");
                    if (!(start < moving && moving < end)) throw new IOException("film index");
                    r.wind = true;
                    r.taken = 10;
                    p.turns = 0;
                    p.seconds = 74;
                    render(p, "cooldown");
                    r.taken = 6;
                    r.wind = false;
                    p.finder = p.live = true;
                    p.aspect = 4f / 3;
                    p.saving = true;
                    p.live = false;
                    p.progress = 61;
                    render(p, "saving");
                    p.saving = false;
                    p.live = true;
                    p.compensation = 2;
                    p.meter = "1/250  F5.6  ISO 400";
                    render(p, "FILM");
                    p.loupe = true;
                    render(p, "loupe");
                    result.putString("status", "PASS");
                } catch (Exception failure) {
                    result.putString("error", failure.toString());
                }
            }
        });
        finish(-1, result);
    }

    private static int render(Panel p, String name) throws IOException {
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
        if (p.finder && b.getPixel(0, height / 2) != Color.BLACK) throw new IOException("uncovered margin");
        if (!p.finder && b.getPixel(width / 2, height / 2 + 30) == 0xff748380)
            throw new IOException("uncovered monitor");
        if (p.setup != null) {
            for (int baseline : new int[]{48, 127, 163, 280, 315}) {
                int lit = 0;
                for (int y = baseline * height / 360 - 18; y < baseline * height / 360; y++)
                    for (int x = 0; x < width; x++)
                        if (b.getPixel(x, y) != Color.BLACK) lit++;
                if (lit == 0) throw new IOException("missing setup line " + baseline);
            }
        }
        if (p.saving && b.getPixel(width / 2, 183) == Color.BLACK)
            throw new IOException("no save indicator");
        if (p.finder && p.live) {
            // Ignore the engraved marks in the black surround when measuring the aperture.
            int n = 0;
            for (int x = 0; x < width; x++)
                if (Color.green(b.getPixel(x, 100)) - Color.red(b.getPixel(x, 100)) > 8) n++;
            if (Math.abs(n - width * 3360.0 / 6000) > 2)
                throw new IOException("finder width " + n);
            if (b.getPixel(132, 240) == Color.BLACK) throw new IOException("missing index");
            if (p.loupe && b.getPixel(82, 240) == Color.BLACK) throw new IOException("missing loupe");
        }
        FileOutputStream out = new FileOutputStream(new File(Environment.getExternalStorageDirectory(), name + ".png"));
        try { b.compress(Bitmap.CompressFormat.PNG, 100, out); } finally { out.close(); }
        int position = -1;
        if (!p.finder && p.roll != null) {
            for (int i = 0; i < 10; i++) {
                int x = Math.round(241 + i * 31.8f);
                int sample = b.getPixel(x, 223);
                if ((Color.red(sample) > 140) != (i < p.roll.taken))
                    throw new IOException("wrong lamp " + i + " on " + name);
            }
            boolean winding = p.roll.wind && p.seconds == 0;
            if ((Color.red(b.getPixel(561, 223)) > 110) != winding)
                throw new IOException("fast forward " + name);
            for (int x = 224; x < 538; x++)
                if (Color.red(b.getPixel(x, 237)) > 100) position = x;
            if ((position >= 0) != winding) throw new IOException("film index " + name);
        }
        b.recycle();
        return position;
    }
}
