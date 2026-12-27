package dev.jitto.camera;

import android.graphics.*;
import android.os.Environment;
import android.os.SystemClock;
import java.io.*;

/** A stale preview or a late display callback must never uncover a locked finder. */
final class FinderLockCheck {
    private static final int SCENE = 0xff16db85;

    static void run(Panel p) throws IOException {
        p.finder = p.live = true;
        p.aspect = 4f / 3;
        p.roll = new Roll();
        p.roll.taken = 3;
        p.roll.wind = true;
        p.layout(0, 0, 640, 480);
        Bitmap b = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888);
        java.util.HashSet<Integer> views = new java.util.HashSet<Integer>();
        for (int i = 0; i < Roll.CLICKS; i++) {
            p.turns = i;
            int dial = opaque(p, b, "wind");
            if (!views.add(dial)) throw new IOException("wind dial stuck " + i);
            if (i == 4) save(b, "finder-wind");
        }
        p.turns = 0;
        p.roll.taken = 10;
        p.seconds = 72;
        int time = opaque(p, b, "cooldown");
        save(b, "finder-rest");
        p.seconds--;
        if (time == opaque(p, b, "cooldown")) throw new IOException("frozen countdown");
        p.seconds = 0;
        p.working = true;
        opaque(p, b, "starting new roll");
        p.roll = new Roll();
        p.roll.ticket = 1;
        p.windingDuringSave = p.saving = true;
        if (!views.contains(opaque(p, b, "wind while saving"))) throw new IOException("wrong saving dial");
        p.turns = Roll.CLICKS;
        opaque(p, b, "saving");
        p.working = p.saving = p.windingDuringSave = false;
        p.roll = new Roll();
        p.timer.enabled = true;
        p.timer.start(SystemClock.elapsedRealtime(), p.roll, true);
        opaque(p, b, "self-timer");
        p.timer.cancel();
        b.eraseColor(SCENE);
        p.draw(new Canvas(b));
        if (b.getPixel(320, 240) != SCENE) throw new IOException("ready finder stayed closed");
        b.recycle();
    }

    private static int opaque(Panel p, Bitmap b, String state) throws IOException {
        b.eraseColor(SCENE);
        p.draw(new Canvas(b));
        int[] row = new int[640];
        int hash = 0;
        for (int y = 0; y < 480; y++) {
            b.getPixels(row, 0, 640, 0, y, 640, 1);
            for (int pixel : row) {
                if (pixel == SCENE) throw new IOException("visible scene during " + state);
                hash = 31 * hash + pixel;
            }
        }
        return hash;
    }

    private static void save(Bitmap b, String name) throws IOException {
        FileOutputStream out = new FileOutputStream(new File(Environment.getExternalStorageDirectory(), name + ".png"));
        try { b.compress(Bitmap.CompressFormat.PNG, 100, out); } finally { out.close(); }
    }
}
