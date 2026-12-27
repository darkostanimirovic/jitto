package dev.jitto.camera;

import android.os.Environment;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** One resumed camera session. All state transitions and card writes share a serial worker. */
final class Capture {
    private static final ExecutorService CARD = Executors.newSingleThreadExecutor();
    private final MainActivity activity;
    private final Handler ui;
    private final Panel panel;
    private final SonyBody body;
    private final Session.Clock clock;
    private final Controls controls;
    private Session session;
    private boolean paused, checking, buttonOwned;
    private long waitStart;
    boolean issued, recoverEmpty;

    Capture(MainActivity activity, Handler handler, Panel panel, SonyBody body, Session.Clock clock, Controls controls) {
        this.activity = activity;
        this.ui = handler;
        this.panel = panel;
        this.body = body;
        this.clock = clock;
        this.controls = controls;
    }

    void pause() { paused = true; stopTimer(); }
    boolean busy() { return paused || panel.unmatched || panel.timer.active() || panel.problem != null || panel.working || session == null || recoverEmpty; }
    void stored() { if (issued) checkPhoto(); }

    void release() {
        if (buttonOwned) {
            buttonOwned = false;
            body.releaseButton();
        }
    }

    // All SD work runs in order, including work across activity restarts.
    private abstract static class Work {
        abstract Roll run() throws IOException;
        void done(Roll r) {}
    }

    private void job(final Work work) {
        panel.working = true;
        panel.invalidate();
        CARD.execute(new Runnable() {
            public void run() {
                try {
                    final Roll result = work.run();
                    ui.post(new Runnable() {
                        public void run() {
                            if (paused) return;
                            panel.roll = result;
                            panel.working = false;
                            work.done(result);
                            activity.display();
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        public void run() {
                            if (paused) return;
                            String why = e.getMessage();
                            activity.error(why != null && why.length() <= 32 ? why : "Check SD card. Reopen", e);
                        }
                    });
                }
            }
        });
    }

    void loadCard() {
        panel.setup = null;
        final Session.Clock timer = clock;
        final boolean rawOnly = body.rawOnly;
        final File card = Environment.getExternalStorageDirectory();
        job(new Work() {
            Roll run() throws IOException {
                if (!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState()))
                    throw new IOException("Insert writable SD card");
                loaded = new Session(card, timer, 1000, rawOnly);
                return loaded.state();
            }
            private Session loaded;
            void done(Roll r) {
                session = loaded;
                panel.working = r.ticket != 0;
                if (!panel.working) activity.showWorkflow();
                if (panel.working) {
                    panel.saving = true;
                    waitStart = SystemClock.elapsedRealtime();
                    checkPhoto();
                }
            }
        });
    }

    void take(boolean later) {
        if (!panel.timer.enabled) {
            reserve(later, false);
            return;
        }
        if (panel.timer.start(SystemClock.elapsedRealtime(), panel.roll, panel.live && body.finder())) {
            deferred = later;
            panel.setKeepScreenOn(true);
            countdown.run();
        }
    }

    private boolean deferred;
    private final Runnable countdown = new Runnable() {
        public void run() {
            if (!panel.timer.active()) return;
            if (paused || activity.isFinishing() || !activity.hasSurface() || panel.problem != null || !body.live) {
                stopTimer();
                return;
            }
            long now = SystemClock.elapsedRealtime();
            long next = panel.timer.next(now);
            panel.invalidate();
            if (next > 0) ui.postDelayed(this, next);
            else if (panel.timer.beginRelease(now, panel.roll)) reserve(deferred, true);
            else stopTimer();
        }
    };

    void stopTimer() {
        if (!panel.timer.active()) return;
        panel.timer.cancel();
        ui.removeCallbacks(countdown);
        panel.setKeepScreenOn(false);
        panel.invalidate();
    }

    void cancelTimer() {
        stopTimer();
        if (body.live) body.focus(false);
        panel.hint(panel.finder ? "STOP" : "Timer cancelled");
        activity.display();
    }

    private void reserve(final boolean later, final boolean delayed) {
        final Session s = session;
        final boolean raw = body.raw;
        job(new Work() {
            long id;
            Roll run() throws IOException { id = s.reserve(raw, later); return s.state(); }
            void done(Roll r) {
                if (id == 0) { stopTimer(); return; }
                panel.working = true;
                waitStart = SystemClock.elapsedRealtime();
                boolean permitted = false;
                try { permitted = panel.timer.permits(body.output(), delayed); }
                catch (RuntimeException failure) { Log.w("JittoCamera", "Unknown display", failure); }
                stopTimer();
                if (!permitted || activity.isFinishing() || !activity.hasSurface() || !body.live || panel.problem != null) {
                    cancel();
                    return;
                }
                try {
                    issued = panel.saving = true;
                    panel.reading = null;
                    panel.live = false;
                    body.shoot();
                    buttonOwned = !delayed && controls.held();
                    if (!buttonOwned) body.releaseButton();
                } catch (RuntimeException e) {
                    Log.w("JittoCamera", "Uncertain shutter result", e);
                }
                ui.postDelayed(poll, 2000);
            }
        });
    }

    private final Runnable poll = new Runnable() { public void run() { checkPhoto(); } };

    private void checkPhoto() {
        if (checking || session == null || panel.roll == null || panel.roll.ticket == 0 || panel.problem != null) return;
        checking = true;
        ui.removeCallbacks(poll);
        final long id = panel.roll.ticket;
        final Session s = session;
        job(new Work() {
            boolean unmatched;
            Roll run() throws IOException {
                try { s.finish(id); }
                catch (Photos.Unmatched changed) { unmatched = true; }
                return s.state();
            }
            void done(Roll r) {
                checking = false;
                if (unmatched) {
                    if (issued) activity.error("Photo mismatch. MENU then reopen", new Photos.Unmatched());
                    else if (r.cropLength != 0) activity.error("Restore matching DCIM files", new Photos.Unmatched());
                    else { panel.saving = false; panel.unmatched = true; }
                    return;
                }
                if (r.ticket == 0) {
                    if (!issued) panel.hint("Jitto 0.6.2   ·   Shot recovered");
                    issued = false;
                    panel.message = null;
                    if (controls.saved(r)) advance();
                    else panel.saving = false;
                } else if (SystemClock.elapsedRealtime() - waitStart < (issued ? 65000L : 4000L)) {
                    panel.working = true;
                    ui.postDelayed(poll, 1200);
                } else if (issued) {
                    activity.error("No save. MENU then reopen", new IOException("Capture timeout"));
                } else {
                    panel.saving = false;
                    recoverEmpty = true;
                    panel.message = r.raw ? "Check JPG + ARW. Press center" : "Check card. Press center";
                }
            }
        });
    }

    void resolve(boolean center) {
        if (!center) {
            panel.confirmSkip = !panel.confirmSkip;
            panel.invalidate();
            return;
        }
        final boolean skip = panel.confirmSkip;
        panel.unmatched = panel.confirmSkip = false;
        panel.saving = true;
        waitStart = SystemClock.elapsedRealtime();
        if (!skip) { checkPhoto(); return; }
        final Session s = session;
        final long id = panel.roll.ticket;
        job(new Work() {
            Roll run() throws IOException { s.skipUnmatched(id); return s.state(); }
            void done(Roll r) {
                if (r.ticket != 0) checkPhoto();
                else {
                    panel.saving = false;
                    panel.hint("Shot skipped   ·   Originals kept");
                }
            }
        });
    }

    // Called by the display tick. job() marks us busy before releasing the UI thread.
    void cooldownExpired() {
        if (busy()) return;
        final Session current = session;
        job(new Work() {
            Roll run() throws IOException { return current.startNextRoll(); }
        });
    }

    void advance() {
        final Session current = session;
        job(new Work() {
            Roll run() throws IOException { return current.advance(Roll.CLICKS); }
            void done(Roll r) {
                panel.saving = false;
                if (panel.firstWind && r.ready()) {
                    panel.firstWind = false;
                    activity.getPreferences(MainActivity.MODE_PRIVATE).edit().putBoolean("woundOnce", true).apply();
                }
            }
        });
    }

    void cancel() {
        final Session s = session;
        final long id = panel.roll.ticket;
        job(new Work() {
            Roll run() throws IOException { s.cancelEmpty(id); return s.state(); }
            void done(Roll r) { recoverEmpty = false; panel.message = null; }
        });
    }
}
