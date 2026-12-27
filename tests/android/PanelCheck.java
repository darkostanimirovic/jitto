package dev.jitto.camera;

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
                    SonySessionCheck.run();
                    FinderLockCheck.run(new Panel(getTargetContext()));
                    StillFrame wide = new StillFrame("16:9", "large", "6000x3376");
                    p.setup = new Setup(wide, "single", "raw");
                    render(p, "settings");
                    p.setup = null;
                    Roll r = new Roll();
                    r.number = 4;
                    p.roll = r;
                    render(p, "empty");
                    p.unmatched = true;
                    render(p, "unmatched");
                    p.confirmSkip = true;
                    render(p, "confirm");
                    p.unmatched = p.confirmSkip = false;
                    p.advanced = p.chooseImport = true;
                    render(p, "advanced");
                    p.advanced = false;
                    r.taken = 6;
                    r.wind = true;
                    p.turns = 0;
                    windSequence(p);
                    p.firstWind = true;
                    render(p, "start", true);
                    p.firstWind = false;
                    p.turns = Roll.CLICKS / 2;
                    render(p, "wind", true);
                    p.turns = Roll.CLICKS - 1;
                    render(p, "last", true);
                    p.working = true;
                    p.turns = 0;
                    render(p, "advancing");
                    p.working = r.wind = false;
                    render(p, "ready");
                    p.timer.enabled = true;
                    render(p, "timer");
                    p.timer.start(SystemClock.elapsedRealtime() - 1100, r, true);
                    render(p, "timer-running");
                    p.timer.cancel();
                    p.timer.enabled = false;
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
                    for (int i = 1; i < 127; i++) bins[i] = (short)(4 + (i * 11) % 35);
                    bins[0] = 50;
                    bins[68] = 230;
                    bins[127] = 325;
                    p.reading = Meter.read(bins);
                    p.meter = "1/250  F5.6  ISO 400  -0.7 EV";
                    android.content.SharedPreferences prefs = getTargetContext().getSharedPreferences("panel-test", 0);
                    prefs.edit().clear().commit();
                    p.options.load(prefs);
                    if (p.options.grid != 0 || p.options.histogram) throw new IOException("expected clear finder");
                    render(p, "plain");
                    p.options.change(108, prefs);
                    render(p, "thirds");
                    finderPhoto(p);
                    p.options.change(520, prefs);
                    p.options.load(prefs);
                    if (p.options.grid != 1 || !p.options.histogram) throw new IOException("Fn changed the guides");
                    render(p, "thirds-meter");
                    p.options.change(108, prefs);
                    render(p, "grid");
                    finderPhoto(p);
                    p.options.change(108, prefs);
                    if (p.options.grid != 0 || !p.options.histogram) throw new IOException("Down changed the meter");
                    render(p, "FILM");
                    checkDiffuser(p);
                    finderPhoto(p);
                    p.options.change(520, prefs);
                    p.options.load(prefs);
                    if (p.options.histogram || p.options.grid != 0) throw new IOException("persisted overlays");
                    render(p, "hidden");
                    p.options.change(520, prefs);
                    p.timer.enabled = true;
                    render(p, "timer-finder");
                    p.timer.enabled = false;
                    p.options.grid = 2;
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

    // Exercise the real view at LCD size. A click must change only the knob.
    private static void windSequence(Panel p) throws IOException {
        Bitmap b = Bitmap.createBitmap(800, 450, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        int[] face = new int[110 * 110], strip = new int[410 * 86];
        java.util.HashSet<Integer> angles = new java.util.HashSet<Integer>();
        int initial = 0;
        for (int i = 0; i < Roll.CLICKS; i++) {
            p.turns = i;
            c.save();
            p.draw(c);
            c.restore();
            b.getPixels(face, 0, 110, 658, 30, 110, 110);
            b.getPixels(strip, 0, 410, 195, 227, 410, 86);
            if (i == 0) initial = java.util.Arrays.hashCode(strip);
            if (initial != java.util.Arrays.hashCode(strip)) throw new IOException("second wind indicator");
            if (!angles.add(java.util.Arrays.hashCode(face))) throw new IOException("dial stuck at " + i);
            double angle = Math.toRadians(22.5 * i);
            int jewel = b.getPixel((int)(712.5 + 22.5 * Math.cos(angle)), (int)(85 + 22.5 * Math.sin(angle)));
            if (Color.red(jewel) < 180 || Color.green(jewel) < 105) throw new IOException("dial angle " + i);
        }
        p.turns = 0;
        b.recycle();
    }

    private static void checkDiffuser(Panel p) throws IOException {
        Meter before = p.reading;
        short[] single = new short[128];
        single[64] = 800;
        p.reading = Meter.read(single);
        Bitmap b = Bitmap.createBitmap(960, 720, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        p.layout(0, 0, 960, 720);
        c.drawColor(0xff748380);
        p.draw(c);
        // One lit column. The gap is warmer than empty glass, but the next well stays dark.
        int lit = Color.red(b.getPixel(485, 710)), gap = Color.red(b.getPixel(490, 710));
        int next = Color.red(b.getPixel(495, 710)), distant = Color.red(b.getPixel(515, 710));
        if (lit < 160 || gap < 12 || gap >= lit || next < distant || next > 85)
            throw new IOException("diffuser " + lit + " " + gap + " " + next + " " + distant);
        if (b.getPixel(485, 665) != 0xff748380 || p.reading.height(17) != 0)
            throw new IOException("light leaked into the picture or counts");
        b.recycle();
        p.reading = before;
    }

    private static void checkGuides(Bitmap b, boolean vertical, int expected) throws IOException {
        int lines = 0;
        boolean on = false;
        for (int i = vertical ? 83 : 38; i < (vertical ? 556 : 442); i++) {
            int pixel = vertical ? b.getPixel(i, 100) : b.getPixel(100, i);
            boolean marked = pixel != 0xff748380;
            if (marked && !on) lines++;
            on = marked;
        }
        if (lines != expected) throw new IOException("expected " + expected + " guides, saw " + lines);
    }

    // Reuse the public test scene behind the Android overlay for a like-for-like comparison.
    private static void finderPhoto(Panel p) throws IOException {
        File dir = Environment.getExternalStorageDirectory();
        Bitmap scene = BitmapFactory.decodeFile(new File(dir, "finder-scene.png").getPath());
        if (scene == null) throw new IOException("missing finder scene");
        Bitmap result = Bitmap.createBitmap(scene.getWidth(), scene.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        canvas.drawBitmap(scene, 0, 0, null);
        p.layout(0, 0, result.getWidth(), result.getHeight());
        Meter previous = p.reading;
        short[] bins = new short[128];
        // Illustrate the distribution from the scene, excluding the black surround.
        for (int y = 58; y < 662; y += 4) for (int x = 126; x < 832; x += 4) {
            int pixel = scene.getPixel(x, y);
            bins[(54 * Color.red(pixel) + 183 * Color.green(pixel) + 19 * Color.blue(pixel)) >> 9]++;
        }
        p.reading = Meter.read(bins);
        p.draw(canvas);
        p.reading = previous;
        FileOutputStream out = new FileOutputStream(new File(dir, p.options.grid == 1 ? "finder-thirds.png" : p.options.grid == 2 ? "finder-grid.png" : "finder-clear.png"));
        try { result.compress(Bitmap.CompressFormat.PNG, 100, out); } finally { out.close(); }
        result.recycle();
        scene.recycle();
    }

    private static void render(Panel p, String name) throws IOException {
        render(p, name, false);
    }

    private static void render(Panel p, String name, boolean winding) throws IOException {
        int width = p.finder ? 640 : 800, height = p.finder ? 480 : 450;
        Bitmap b = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        // The fixture is flat so every visible line must come from the real finder.
        c.drawColor(0xff748380);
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
            if (p.options.grid != 0 && !p.loupe) {
                checkGuides(b, true, p.options.grid == 1 ? 2 : 7);
                checkGuides(b, false, p.options.grid == 1 ? 2 : 5);
            } else if (!java.util.Arrays.equals(before, after)) throw new IOException("center covered");
            int bars = 0, edges = 0;
            for (int i = 0; i < 32; i++) {
                int pixel = b.getPixel((int)((162.5 + 5 * i) * 4 / 3), 473);
                if (Color.red(pixel) > 120) bars++;
                if (Color.red(pixel) - Color.blue(pixel) > 100) edges++;
            }
            boolean visible = !p.loupe && p.options.histogram;
            if (bars != (visible ? 32 : 0) || edges != (visible ? 2 : 0))
                throw new IOException("distribution " + name + " " + bars + " " + edges);
            // Ignore the engraved marks in the black surround when measuring the aperture.
            int n = 0;
            for (int x = 0; x < width; x++)
                if (Color.green(b.getPixel(x, 100)) > 60) n++;
            if (Math.abs(n - width * 4480.0 / 6000) > 2)
                throw new IOException("finder width " + n);
            if (b.getPixel(72, 240) == Color.BLACK) throw new IOException("missing index");
            if (p.loupe && b.getPixel(51, 240) == Color.BLACK) throw new IOException("missing loupe");
        }
        FileOutputStream out = new FileOutputStream(new File(Environment.getExternalStorageDirectory(), name + ".png"));
        try { b.compress(Bitmap.CompressFormat.PNG, 100, out); } finally { out.close(); }
        if (!p.finder && p.roll != null && !p.advanced && !p.unmatched) {
            for (int i = 0; i < 10; i++) {
                int x = Math.round(242.5f + i * 35);
                int sample = b.getPixel(x, 270);
                if ((Color.red(sample) > 140) != (i < p.roll.taken))
                    throw new IOException("wrong lamp " + i + " on " + name);
            }
            int amber = 0, red = 0, arrow = 0, engraved = 0;
            for (int x = 640; x < 785; x++) for (int y = 10; y < 160; y++) {
                int rgb = b.getPixel(x, y);
                if (Color.red(rgb) < 160 || Color.red(rgb) - Color.blue(rgb) < 70) continue;
                if (y < 31) arrow++;
                else if (Color.green(rgb) < 110) red++;
                else amber++;
            }
            if ((arrow > 20) != (winding && p.firstWind)) throw new IOException("first wind arrow " + name);
            if ((amber > 100) != winding) throw new IOException("wind lamp " + name + " " + amber);
            if ((red > 60) != (p.saving && !winding)) throw new IOException("save lamp " + name + " " + red);
            for (int x = 55; x < 105; x++) for (int y = 52; y < 98; y++)
                if (Color.red(b.getPixel(x, y)) < 37) engraved++;
            if (engraved < 930 || engraved > 1300) throw new IOException("missing mark " + engraved);
        }
        b.recycle();
    }
}
