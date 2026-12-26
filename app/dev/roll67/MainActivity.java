package dev.roll67;

import android.app.Activity;
import android.content.Intent;
import android.os.*;
import android.util.Log;
import android.view.*;
import android.widget.FrameLayout;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity implements SurfaceHolder.Callback {
    private static final ExecutorService CARD = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler();
    private Panel panel;
    private SurfaceHolder holder;
    private SonyBody body;
    private Session.Clock clock;
    private Session session;
    private Controls controls;
    private boolean resumed, surface, issued, checking, recoverEmpty, buttonOwned;
    private boolean deferred;
    private int generation;
    private long waitStart;
    private int ticks;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        FrameLayout root = new FrameLayout(this);
        SurfaceView preview = new SurfaceView(this);
        holder = preview.getHolder();
        holder.setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS);
        holder.addCallback(this);
        root.addView(preview);
        panel = new Panel(this);
        root.addView(panel);
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        final int life = ++generation;
        ticks = 0;
        controls = new Controls();
        deferred = getPreferences(MODE_PRIVATE).getBoolean("cropOnImport", true);
        panel.advanced = panel.windingDuringSave = false;
        panel.reading = null;
        panel.meter = "";
        issued = checking = recoverEmpty = buttonOwned = false;
        panel.roll = null;
        panel.setup = null;
        panel.applyFailed = panel.saving = false;
        panel.working = true;
        panel.problem = panel.message = null;
        panel.finder = panel.live = false;
        panel.invalidate();
        try {
            Class.forName("com.sony.scalar.hardware.CameraEx");
            Crop.checkLibrary();
            Intent info = new Intent("com.android.server.DAConnectionManagerService.AppInfoReceive");
            info.putExtra("package_name", getPackageName());
            info.putExtra("class_name", getComponentName().getClassName());
            sendBroadcast(info);
            clock = new BodyClock();
            body = new SonyBody();
            Setup setup = body.open(new Runnable() {
                public void run() { ui.post(new Runnable() {
                    public void run() { if (generation == life) display(); }
                }); }
            }, new Runnable() {
                public void run() { ui.post(new Runnable() {
                    public void run() { if (generation == life && issued) checkPhoto(); }
                }); }
            });
            if (setup.ready()) loadCard();
            else {
                panel.working = false;
                panel.setup = setup;
            }
            ui.post(tick);
        } catch (ClassNotFoundException e) { error("Sony A6300 required", e); }
        catch (IOException e) { error(e.getMessage(), e); }
        catch (RuntimeException e) { error("Check camera and clock", e); }
        catch (LinkageError e) { error("Camera API unavailable", e); }
    }

    private void loadCard() {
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
                if (!panel.working) showWorkflow();
                if (panel.working) {
                    panel.saving = true;
                    waitStart = SystemClock.elapsedRealtime();
                    checkPhoto();
                }
            }
        });
    }

    @Override protected void onPause() {
        resumed = false;
        generation++;
        ui.removeCallbacksAndMessages(null);
        panel.live = false;
        panel.invalidate();
        try { if (body != null) body.close(); }
        catch (LinkageError failure) { Log.w("Roll67", "Camera teardown", failure); }
        body = null;
        session = null;
        super.onPause();
    }

    private void error(String message, Throwable cause) {
        Log.e("Roll67", message, cause);
        panel.advanced = false;
        panel.problem = message;
        panel.windingDuringSave = false;
        panel.working = panel.live = panel.saving = false;
        panel.invalidate();
    }

    // All SD work runs in order, including work across activity restarts.
    private abstract static class Work {
        abstract Roll run() throws IOException;
        void done(Roll r) {}
    }

    private void job(final Work work) {
        final int life = generation;
        panel.working = true;
        panel.invalidate();
        CARD.execute(new Runnable() {
            public void run() {
                try {
                    final Roll result = work.run();
                    ui.post(new Runnable() {
                        public void run() {
                            if (life != generation) return;
                            panel.roll = result;
                            panel.working = false;
                            work.done(result);
                            display();
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        public void run() {
                            if (life != generation) return;
                            String why = e.getMessage();
                            error(why != null && why.length() <= 32 ? why : "Check SD card. Reopen", e);
                        }
                    });
                }
            }
        });
    }

    private void showWorkflow() {
        panel.hint(deferred ? "↓   Crop on import" : "↓   Crop on camera");
    }

    private void display() { display(true); }

    private void display(boolean redraw) {
        if (!resumed || body == null) return;
        try {
            boolean eye = body.finder();
            boolean previousLive = panel.live;
            int previousSeconds = panel.seconds;
            redraw |= eye != panel.finder;
            if (eye != panel.finder || ticks == 0) panel.aspect = body.aspect(eye);
            panel.finder = eye;
            if (eye) panel.advanced = false;
            if (!eye || !surface || panel.problem != null || recoverEmpty) {
                panel.live = false;
                panel.reading = null;
                if (!issued) body.stop();
            } else if (!issued && !panel.saving && panel.roll != null && panel.roll.ticket == 0) {
                body.preview(holder);
                panel.live = body.live;
            }
            if (panel.roll != null) {
                panel.seconds = (int)Math.max(0, (panel.roll.deadline() - clock.now() + 999) / 1000);
                panel.turns = controls.clicks;
                panel.loupe = body.magnifying();
                panel.windingDuringSave = issued && panel.saving && panel.roll.taken < Roll.FRAMES - 1;
            }
            if (redraw || previousLive != panel.live || previousSeconds != panel.seconds || panel.live)
                panel.invalidate();
        } catch (Exception e) { error("Check finder. Reopen app", e); }
        catch (LinkageError e) { error("Display API unavailable", e); }
    }

    private final Runnable tick = new Runnable() {
        public void run() {
            display(false);
            if (panel.live) panel.reading = body.reading();
            if (panel.live && ticks % 3 == 0) {
                try { panel.meter = body.exposure(); }
                catch (RuntimeException e) { panel.meter = ""; }
                catch (LinkageError e) { panel.meter = ""; }
            }
            ticks++;
            if (resumed) ui.postDelayed(this, 200);
        }
    };

    public void surfaceCreated(SurfaceHolder h) { surface = true; display(); }
    public void surfaceChanged(SurfaceHolder h, int format, int width, int height) { display(); }
    public void surfaceDestroyed(SurfaceHolder h) { surface = false; display(); }

    private void take() {
        final Session s = session;
        final boolean raw = body.raw, later = deferred;
        job(new Work() {
            long id;
            Roll run() throws IOException { id = s.reserve(raw, later); return s.state(); }
            void done(Roll r) {
                if (id == 0) return;
                panel.working = true;
                waitStart = SystemClock.elapsedRealtime();
                try {
                    if (!body.finder() || !surface || !body.live || panel.problem != null) {
                        cancel();
                        return;
                    }
                    issued = panel.saving = true;
                    panel.reading = null;
                    panel.live = false;
                    body.shoot();
                    buttonOwned = controls.held();
                    if (!buttonOwned) body.releaseButton();
                } catch (RuntimeException e) {
                    Log.w("Roll67", "Uncertain shutter result", e);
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
            Roll run() throws IOException { s.finish(id); return s.state(); }
            void done(Roll r) {
                checking = false;
                if (r.ticket == 0) {
                    issued = false;
                    panel.message = null;
                    if (controls.saved(r)) advance();
                    else panel.saving = false;
                } else if (SystemClock.elapsedRealtime() - waitStart < (issued ? 65000L : 4000L)) {
                    panel.working = true;
                    ui.postDelayed(poll, 1200);
                } else if (issued) {
                    error("No save. MENU then reopen", new IOException("Capture timeout"));
                } else {
                    panel.saving = false;
                    recoverEmpty = true;
                    panel.message = r.raw ? "Check JPG + ARW. Press center" : "Check card. Press center";
                }
            }
        });
    }

    private void advance() {
        final Session current = session;
        job(new Work() {
            Roll run() throws IOException { return current.advance(Roll.CLICKS); }
            void done(Roll r) { panel.saving = false; }
        });
    }

    private void cancel() {
        final Session s = session;
        final long id = panel.roll.ticket;
        job(new Work() {
            Roll run() throws IOException { s.cancelEmpty(id); return s.state(); }
            void done(Roll r) { recoverEmpty = false; panel.message = null; }
        });
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int key = e.getKeyCode(), scan = e.getScanCode();
        final int code = scan >= 512 ? scan : key >= 512 ? key : scan;
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN, repeat = e.getRepeatCount() != 0;
        if (code == 514 || code == 229 || code == 595 || key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_MENU) {
            if (!down) finish();
            return true;
        }
        boolean busy = !resumed || panel.problem != null || panel.working || session == null || recoverEmpty;
        try {
            boolean center = code == 232 || key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER;
            boolean left = code == 105 || key == KeyEvent.KEYCODE_DPAD_LEFT;
            boolean right = code == 106 || key == KeyEvent.KEYCODE_DPAD_RIGHT;
            boolean settings = code == 108 || key == KeyEvent.KEYCODE_DPAD_DOWN;
            if (panel.advanced) {
                if (down && !repeat && !busy) {
                    if (settings) panel.advanced = false;
                    else if (left || right) panel.chooseImport = right;
                    else if (center) {
                        panel.advanced = false;
                        if (getPreferences(MODE_PRIVATE).edit().putBoolean("cropOnImport", panel.chooseImport).commit()) {
                            deferred = panel.chooseImport;
                            showWorkflow();
                        } else panel.hint("Setting unavailable");
                    }
                    panel.invalidate();
                }
                return true;
            }
            if (settings) {
                if (!busy && !panel.finder && !controls.held() && down && !repeat) {
                    panel.chooseImport = deferred;
                    panel.advanced = true;
                    panel.invalidate();
                }
                return true;
            }
            if (code == 518 || key == KeyEvent.KEYCODE_CAMERA) {
                if (down && !repeat && ((!busy && panel.roll.wind) || panel.windingDuringSave)) panel.blink();
                boolean inspecting = body != null && body.magnifying();
                if (down && inspecting) { body.closeLoupe(); display(); }
                if (controls != null && controls.shutter(down, repeat,
                        !busy && !inspecting && panel.live && panel.roll.ready())) take();
                if (!down && buttonOwned && body != null) {
                    buttonOwned = false;
                    body.releaseButton();
                }
            } else if (code == 516 || key == KeyEvent.KEYCODE_FOCUS) {
                if (down && !busy && body.magnifying()) { body.closeLoupe(); display(); }
                if (!repeat && !busy && panel.roll.ready()) body.focus(down);
            } else if (code == 517 || code == 207 || key == 207) {
                return true; // Second focus contact and playback never launch a review.
            } else if (code == 525 || code == 526) {
                if (down && !repeat && (!busy || panel.windingDuringSave)) {
                    if (controls.turn(code == 525, e.getEventTime(), panel.roll, clock.now(),
                                      panel.windingDuringSave)) advance();
                    display();
                }
            } else if (code == 528 || code == 529) {
                if (!busy && down && panel.live) body.adjust(code == 528);
            } else if (left || right) {
                if (!busy && down && !repeat && !controls.held() && panel.live && !body.magnifying()) {
                    try { if (!body.bias(right)) panel.hint("LOCK"); }
                    catch (RuntimeException refused) { panel.hint("LOCK"); }
                    catch (LinkageError refused) { panel.hint("LOCK"); }
                    ticks = 0;
                }
            } else if (code == 103 || key == KeyEvent.KEYCODE_DPAD_UP) {
                if (!busy && down && !repeat && panel.live && !controls.held() && !body.magnifying()) {
                    try { if (!body.spot()) panel.hint("LOCK"); }
                    catch (RuntimeException refused) { panel.hint("LOCK"); }
                    catch (LinkageError refused) { panel.hint("LOCK"); }
                    ticks = 0;
                }
            } else if (center) {
                if (panel.finder && panel.live && !busy && down && !repeat && !controls.held() && panel.roll.ready()) {
                    if (!body.toggleLoupe()) panel.loupeUnavailable();
                    display();
                } else if (!panel.finder && !panel.working && down && !repeat && resumed && panel.problem == null) {
                    if (panel.setup != null && panel.setup.canApply() && !panel.applyFailed) {
                        if (body.useForSession()) loadCard();
                        else { panel.applyFailed = true; panel.invalidate(); }
                    } else if (recoverEmpty) cancel();
                }
            } else if (code == 572 || code == 624 || (code >= 534 && code <= 551)) {
                return true;
            } else return super.dispatchKeyEvent(e);
        } catch (RuntimeException failure) { Log.w("Roll67", "Control refused", failure); }
        catch (LinkageError failure) { error("Control API unavailable", failure); }
        return true;
    }
}
