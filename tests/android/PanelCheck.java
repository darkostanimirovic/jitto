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
                    p.advanced = p.chooseImport = true;
                    render(p, "advanced");
                    p.advanced = false;
                    r.taken = 6;
                    r.wind = true;
                    p.turns = 0;
                    int start = render(p, "start", true);
                    p.turns = Roll.CLICKS / 2;
                    int moving = render(p, "wind", true);
                    p.turns = Roll.CLICKS - 1;
                    int end = render(p, "last", true);
                    r.wind = false;
                    render(p, "ready");
                    p.timer.enabled = true;
                    render(p, "timer");
                    p.timer.start(SystemClock.elapsedRealtime() - 1100, r, true);
                    render(p, "timer-running");
                    p.timer.cancel();
                    p.timer.enabled = false;
                    // On the 800 px panel the pointer moves between lamp centers x=241 and x=527.
                    if (Math.abs(start - 241) > 8 || Math.abs(moving - 384) > 8 || Math.abs(end - 503) > 8)
                        throw new IOException("film index " + start + ", " + moving + ", " + end);
                    r.wind = true;
                    r.taken = 10;
                    p.turns = 0;
                    p.seconds = 74;
                    render(p, "cooldown");
                    r.taken = 6;
                    r.wind = false;
                    p.seconds = 0;
                    p.saving = p.windingDuringSave = true;
                    p.turns = Roll.CLICKS / 2;
                    render(p, "process", true);
                    p.turns = Roll.CLICKS;
                    render(p, "wound");
                    p.saving = p.windingDuringSave = false;
                    p.finder = p.live = true;
                    p.aspect = 4f / 3;
                    p.saving = true;
                    p.live = false;
                    render(p, "saving");
                    p.saving = false;
                    p.live = true;
                    short[] bins = new short[128];
                    bins[68] = 1000;
                    bins[127] = 20;
                    p.reading = Meter.read(bins);
                    p.meter = "1/250  F5.6  ISO 400  -0.7 EV";
                    render(p, "FILM");
                    p.timer.enabled = true;
                    render(p, "timer-finder");
                    p.timer.enabled = false;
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

    private static void render(Panel p, String name) throws IOException {
        render(p, name, false);
    }

    private static int render(Panel p, String name, boolean winding) throws IOException {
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
            c.translate(-width / 2, -height / 2);
        }
        int[] before = new int[140 * 140];
        b.getPixels(before, 0, 140, 250, 170, 140, 140);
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
        if (p.timer.enabled || name.equals("ready") || name.equals("FILM")) {
            int x0 = p.finder ? 575 : 368, y0 = p.finder ? 62 : 145, brass = 0;
            for (int y = y0; y < y0 + 35; y++) for (int x = x0; x < x0 + (p.finder ? 41 : 64); x++) {
                int pixel = b.getPixel(x,y);
                if (Color.red(pixel) > 135 && Color.red(pixel) - Color.blue(pixel) > 50) brass++;
            }
            if ((brass > 25) != p.timer.enabled) throw new IOException("timer indicator " + name + " " + brass);
        }
        if (p.saving && p.finder) {
            int lit = 0;
            for (int y = 0; y < height; y++) for (int x = 0; x < width; x++)
                if (b.getPixel(x, y) != Color.BLACK) lit++;
            if (lit < 30 || lit > 220) throw new IOException("expected one processing lamp " + lit);
        }
        if (p.finder && p.live) {
            int[] after = new int[before.length];
            b.getPixels(after, 0, 140, 250, 170, 140, 140);
            if (!java.util.Arrays.equals(before, after)) throw new IOException("center covered");
            if (!p.loupe && Color.red(b.getPixel(598, 153)) < 140) throw new IOException("missing HI");
            // Ignore the engraved marks in the black surround when measuring the aperture.
            int n = 0;
            for (int x = 0; x < width; x++)
                if (Color.green(b.getPixel(x, 100)) - Color.red(b.getPixel(x, 100)) > 8) n++;
            if (Math.abs(n - width * 4480.0 / 6000) > 2)
                throw new IOException("finder width " + n);
            if (b.getPixel(72, 240) == Color.BLACK) throw new IOException("missing index");
            if (p.loupe && b.getPixel(51, 240) == Color.BLACK) throw new IOException("missing loupe");
        }
        FileOutputStream out = new FileOutputStream(new File(Environment.getExternalStorageDirectory(), name + ".png"));
        try { b.compress(Bitmap.CompressFormat.PNG, 100, out); } finally { out.close(); }
        int position = -1;
        if (!p.finder && p.roll != null && !p.advanced) {
            for (int i = 0; i < 10; i++) {
                int x = Math.round(241 + i * 31.8f);
                int sample = b.getPixel(x, 223);
                if ((Color.red(sample) > 140) != (i < p.roll.taken))
                    throw new IOException("wrong lamp " + i + " on " + name);
            }
            if (p.saving && Color.red(b.getPixel(217, 222)) < 160)
                throw new IOException("missing processing lamp " + name);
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
