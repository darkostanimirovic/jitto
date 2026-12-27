package dev.jitto.camera;

import android.app.Activity;
import android.os.*;
import android.util.Log;
import android.view.*;
import android.widget.FrameLayout;
import java.io.IOException;

public final class MainActivity extends Activity implements SurfaceHolder.Callback {
    private final SonySession sony = new SonySession();
    private final Handler ui = new Handler();
    private Panel panel;
    private SurfaceHolder holder;
    private SonyBody body;
    private Session.Clock clock;
    private Capture capture;
    private Controls controls;
    private boolean resumed, surface;
    private boolean deferred;
    private int generation;
    private FinderMeter meter;
    private boolean aspectKnown;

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
        aspectKnown = false;
        controls = new Controls();
        panel.timer.cancel();
        panel.firstWind = !getPreferences(MODE_PRIVATE).getBoolean("woundOnce", false);
        panel.options.load(getPreferences(MODE_PRIVATE));
        panel.unmatched = panel.confirmSkip = false;
        panel.timer.enabled = getPreferences(MODE_PRIVATE).getBoolean("timer3s", false);
        deferred = getPreferences(MODE_PRIVATE).getBoolean("cropOnImport", true);
        panel.advanced = panel.windingDuringSave = false;
        panel.reading = null;
        panel.meter = "";
        panel.roll = null;
        panel.seconds = panel.turns = 0;
        panel.setup = null;
        panel.applyFailed = panel.saving = false;
        panel.working = true;
        panel.problem = panel.message = null;
        panel.finder = panel.live = false;
        panel.invalidate();
        try {
            Class.forName("com.sony.scalar.hardware.CameraEx");
            Crop.checkLibrary();
            sony.announce(this);
            clock = new BodyClock();
            body = new SonyBody();
            meter = new FinderMeter(ui, body, panel);
            capture = new Capture(this, ui, panel, body, clock, controls);
            Setup setup = body.open(new Runnable() {
                public void run() { ui.post(new Runnable() {
                    public void run() { if (generation == life) display(); }
                }); }
            }, new Runnable() {
                public void run() { ui.post(new Runnable() {
                    public void run() { if (generation == life) capture.stored(); }
                }); }
            }, meter);
            sony.hold(this, true);
            if (setup.ready()) capture.loadCard();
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

    @Override protected void onPause() {
        resumed = false;
        sony.hold(this, false);
        generation++;
        if (capture != null) capture.pause();
        if (meter != null) meter.close();
        ui.removeCallbacksAndMessages(null);
        panel.live = false;
        panel.invalidate();
        try { if (body != null) body.close(); }
        catch (LinkageError failure) { Log.w("JittoCamera", "Camera teardown", failure); }
        body = null;
        capture = null;
        super.onPause();
    }

    void error(String message, Throwable cause) {
        Log.e("JittoCamera", message, cause);
        sony.hold(this, false);
        if (capture != null) capture.stopTimer();
        panel.advanced = false;
        panel.problem = message;
        panel.windingDuringSave = false;
        panel.working = panel.live = panel.saving = false;
        panel.invalidate();
    }

    void showWorkflow() {
        panel.hint("Jitto 0.6.2   ·   ↓   Crop on " + (deferred ? "import" : "camera"));
    }

    boolean hasSurface() { return surface; }
    void display() { display(true); }

    private void display(boolean redraw) {
        if (!resumed || body == null || capture == null) return;
        try {
            boolean eye = body.finder();
            if (!aspectKnown || eye != panel.finder) {
                panel.aspect = body.aspect(eye);
                aspectKnown = true;
                redraw = true;
            }
            panel.finder = eye;
            if (eye) panel.advanced = false;
            boolean wasLive = panel.live;
            if (!eye || !surface || panel.problem != null || capture.recoverEmpty || panel.unmatched
                    || (panel.roll != null && panel.roll.wind)) {
                panel.live = false;
                panel.reading = null;
                // An already-armed tripod shot still needs the preview running behind the opaque back.
                if (!capture.issued && body.live && !panel.timer.active()) body.stop();
            } else if (!capture.issued && !panel.saving && !panel.working && panel.roll != null && panel.roll.ready()) {
                if (!body.live) body.preview(holder, panel.options.histogram);
                panel.live = body.live;
            }
            if (panel.roll != null) {
                long deadline = panel.roll.deadline();
                int seconds = deadline == 0 ? 0 : (int)Math.max(0, (deadline - clock.now() + 999) / 1000);
                if (body.loupeTimedOut() && eye) panel.loupeUnavailable();
                boolean loupe = body.loupeActive();
                if (deadline != 0 && seconds == 0) capture.cooldownExpired();
                redraw |= seconds != panel.seconds || loupe != panel.loupe;
                panel.seconds = seconds;
                panel.turns = controls.clicks;
                panel.loupe = loupe;
                panel.windingDuringSave = capture.issued && panel.saving && panel.roll.taken < Roll.FRAMES - 1;
            }
            // Sony paints the live surface independently. Redraw our mask only when its contents change.
            if (panel.live) redraw |= meter.update(!wasLive);
            if (redraw || wasLive != panel.live) panel.invalidate();
        } catch (Exception e) { error("Check finder. Reopen app", e); }
        catch (LinkageError e) { error("Display API unavailable", e); }
    }

    // Sony notifies display switches. Keep a fallback poll if a notification is missed.
    private final Runnable tick = new Runnable() {
        public void run() {
            display(false);
            if (resumed) ui.postDelayed(this, panel.finder ? 200 : 500);
        }
    };

    public void surfaceCreated(SurfaceHolder h) { surface = true; display(); }
    public void surfaceChanged(SurfaceHolder h, int format, int width, int height) { display(); }
    public void surfaceDestroyed(SurfaceHolder h) {
        surface = false;
        if (capture != null) capture.stopTimer();
        display();
    }

    private void toggleTimer() {
        boolean value = !panel.timer.enabled;
        if (getPreferences(MODE_PRIVATE).edit().putBoolean("timer3s", value).commit()) {
            panel.timer.enabled = value;
            panel.hint(value ? "Self-timer   3s" : "Self-timer   off");
        } else panel.hint("Setting unavailable");
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int key = e.getKeyCode(), scan = e.getScanCode();
        final int code = scan >= 512 ? scan : key >= 512 ? key : scan;
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN, repeat = e.getRepeatCount() != 0;
        if (code == 514 || code == 229 || code == 595 || key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_MENU) {
            if (capture != null) capture.stopTimer();
            if (!down) finish();
            return true;
        }
        boolean busy = !resumed || capture == null || capture.busy();
        try {
            boolean center = code == 232 || key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER;
            boolean left = code == 105 || key == KeyEvent.KEYCODE_DPAD_LEFT;
            boolean right = code == 106 || key == KeyEvent.KEYCODE_DPAD_RIGHT;
            boolean settings = code == 108 || key == KeyEvent.KEYCODE_DPAD_DOWN;
            if (center && panel.timer.active()) {
                if (down && !repeat) capture.cancelTimer();
                return true;
            }
            if (panel.unmatched && (center || settings)) {
                if (down && !repeat && !panel.finder && !panel.working) capture.resolve(center);
                return true;
            }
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
            if (settings || code == FinderOptions.FN) {
                if (busy || controls.held() || !down || repeat) return true;
                if (panel.live && !body.magnifying()) {
                    if (!panel.options.change(code, getPreferences(MODE_PRIVATE))) panel.hint("Setting unavailable");
                    else if (code == FinderOptions.FN) {
                        panel.reading = null;
                        body.analyze(panel.options.histogram);
                    }
                    panel.invalidate();
                } else if (settings && !panel.finder) {
                    panel.chooseImport = deferred;
                    panel.advanced = true;
                    panel.invalidate();
                }
                return true;
            }
            if (code == 518 || key == KeyEvent.KEYCODE_CAMERA) {
                if (down && !repeat && ((!busy && panel.roll.needsWind()) || panel.windingDuringSave)) panel.blink();
                boolean inspecting = body != null && body.magnifying();
                if (down && inspecting) { body.closeLoupe(); display(); }
                if (controls != null && controls.shutter(down, repeat,
                        !busy && !inspecting && panel.live && panel.roll.ready())) capture.take(deferred);
                if (!down && capture != null) capture.release();
            } else if (code == 516 || key == KeyEvent.KEYCODE_FOCUS) {
                if (down && !busy && body.magnifying()) { body.closeLoupe(); display(); }
                if (!repeat && !busy && panel.roll.ready()) body.focus(down);
            } else if (code == 517 || code == 207 || key == 207) {
                return true; // Second focus contact and playback never launch a review.
            } else if (code == 525 || code == 526) {
                if (down && !repeat && (!busy || panel.windingDuringSave)) {
                    if (controls.turn(code == 525, e.getEventTime(), panel.roll, clock.now(),
                                      panel.windingDuringSave)) capture.advance();
                    display();
                }
            } else if (code == 528 || code == 529) {
                if (!busy && down && panel.live) {
                    body.adjust(code == 528);
                    meter.adjusted();
                }
            } else if (left || right) {
                if (!busy && down && !repeat && !controls.held() && panel.live && !body.magnifying()) {
                    try { if (body.bias(right)) meter.adjusted(); else panel.hint("LOCK"); }
                    catch (RuntimeException refused) { panel.hint("LOCK"); }
                    catch (LinkageError refused) { panel.hint("LOCK"); }
                }
            } else if (code == 103 || key == KeyEvent.KEYCODE_DPAD_UP) {
                if (!busy && down && !repeat && !controls.held() && !panel.finder
                        && "DEVICE_ID_PANEL".equals(body.output())) toggleTimer();
                else if (!busy && down && !repeat && panel.live && !controls.held() && !body.magnifying()) {
                    try { if (body.spot()) meter.adjusted(); else panel.hint("LOCK"); }
                    catch (RuntimeException refused) { panel.hint("LOCK"); }
                    catch (LinkageError refused) { panel.hint("LOCK"); }
                }
            } else if (center) {
                if (panel.finder && panel.live && !busy && down && !repeat && !controls.held() && panel.roll.ready()) {
                    if (!body.toggleLoupe()) panel.loupeUnavailable();
                    display();
                } else if (!panel.finder && !panel.working && down && !repeat && resumed && panel.problem == null) {
                    if (panel.setup != null && panel.setup.canApply() && !panel.applyFailed) {
                        if (body.useForSession()) capture.loadCard();
                        else { panel.applyFailed = true; panel.invalidate(); }
                    } else if (capture != null && capture.recoverEmpty) capture.cancel();
                }
            } else if (code == 572 || code == 624 || (code >= 534 && code <= 551)) {
                return true;
            } else return super.dispatchKeyEvent(e);
        } catch (RuntimeException failure) { Log.w("JittoCamera", "Control refused", failure); }
        catch (LinkageError failure) { error("Control API unavailable", failure); }
        return true;
    }
}
