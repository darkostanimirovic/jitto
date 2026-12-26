package dev.roll67;

import android.hardware.Camera;
import android.util.Pair;
import android.view.SurfaceHolder;
import com.sony.scalar.hardware.CameraEx;
import com.sony.scalar.hardware.avio.DisplayManager;
import com.sony.scalar.sysutil.didep.Gpelibrary;
import java.io.IOException;
import java.util.Locale;

final class SonyBody {
    private DisplayManager display;
    private CameraEx ex;
    private Camera camera;
    private CameraEx.AutoPictureReviewControl review;
    private int oldReview = -1;
    boolean live, raw, rawOnly;
    private Setup original;
    private boolean listening;
    private volatile boolean magnifying, confirmed;
    private Integer initialBias;
    private String initialMetering;
    private Analysis analysis;
    private boolean noAnalysis;

    // Isolate the optional Sony interface so older firmware can still open the camera.
    private static final class Analysis implements CameraEx.PreviewAnalizeListener {
        private final CameraEx camera;
        private volatile long last = -1000;
        private volatile Meter reading;
        Analysis(CameraEx owner) { camera = owner; }

        public void onAnalizedData(CameraEx.AnalizedData data, CameraEx source) {
            long now = android.os.SystemClock.elapsedRealtime();
            if (source != camera || now - last < 200) return;
            try {
                reading = data == null || data.hist == null ? null : Meter.read(data.hist.Y);
            } catch (LinkageError unavailable) { reading = null; }
            last = now;
        }

        Meter current() {
            return android.os.SystemClock.elapsedRealtime() - last < 1000 ? reading : null;
        }
    }

    Meter reading() { return analysis == null || magnifying ? null : analysis.current(); }

    private void analyze(boolean enable) {
        if (enable ? noAnalysis || analysis != null : analysis == null) return;
        try {
            analysis = enable ? new Analysis(ex) : null;
            ex.setPreviewAnalizeListener(analysis);
            return;
        } catch (RuntimeException ignored) {}
        catch (LinkageError ignored) {}
        analysis = null;
        noAnalysis = true;
    }

    Setup open(final Runnable switched, final Runnable stored) throws IOException {
        display = new DisplayManager();
        display.setDisplayStatusListener(new DisplayManager.DisplayEventListener() {
            public void onDeviceStatusChanged(int event) { switched.run(); }
        });
        Gpelibrary.changeFrameBufferPixel(Gpelibrary.GS_FRAMEBUFFER_TYPE.RGBA4444);
        ex = CameraEx.open(0, null);
        camera = ex.getNormalCamera();
        review = new CameraEx.AutoPictureReviewControl();
        ex.setAutoPictureReviewControl(review);
        oldReview = review.getPictureReviewTime();
        review.setPictureReviewTime(0);
        if (review.getPictureReviewTime() != 0) throw new IOException("Turn Auto Review off");
        ex.setStoreImageCompleteListener(new CameraEx.StoreImageCompleteListener() {
            public void onDone(int id, CameraEx.StoreImageInfo info, CameraEx source) {
                // A receipt is a wake-up signal only. It cannot independently commit a shot.
                if (source == ex && info != null) stored.run();
            }
        });
        Setup current = readSetup();
        raw = "rawjpeg".equals(current.storage);
        rawOnly = "raw".equals(current.storage);
        return current;
    }

    private Setup readSetup() {
        Camera.Parameters settings = camera.getParameters();
        CameraEx.ParametersModifier p = ex.createParametersModifier(settings);
        return new Setup(new StillFrame(p.getImageAspectRatio(), p.getImageSize(), settings.get("picture-size")),
                p.getDriveMode(), p.getPictureStorageFormat());
    }

    private void change(Setup before, boolean restore) {
        Camera.Parameters settings = camera.getParameters();
        CameraEx.ParametersModifier p = ex.createParametersModifier(settings);
        if (before.aspect) p.setImageAspectRatio(restore ? before.frame.aspect : "3:2");
        if (before.size) p.setImageSize(restore ? before.frame.size : "large");
        camera.setParameters(settings);
    }

    // Only the center button can request changes. Refuse a partial readback.
    boolean useForSession() {
        try {
            Setup before = readSetup();
            if (!before.canApply()) return false;
            original = before;
            change(before, false);
            Setup current = readSetup();
            if (current.ready() && before.storage.equals(current.storage)) {
                raw = "rawjpeg".equals(current.storage);
                rawOnly = "raw".equals(current.storage);
                return true;
            }
        } catch (RuntimeException ignored) { /* Fall back to Sony's menus. */ }
        catch (LinkageError ignored) {}
        restoreSettings();
        return false;
    }

    private void restoreSettings() {
        if (original == null) return;
        try {
            change(original, true);
            Setup restored = readSetup();
            if (original.storage.equals(restored.storage) && original.frame.aspect.equals(restored.frame.aspect)
                    && original.frame.size.equals(restored.frame.size)) original = null;
        } catch (RuntimeException ignored) { /* Always release the camera. */ }
        catch (LinkageError ignored) {}
        if (original != null) android.util.Log.w("Roll67", "Check Sony settings after exit");
    }

    boolean finder() {
        return display != null && "DEVICE_ID_FINDER".equals(display.getActiveDevice());
    }

    float aspect(boolean eye) {
        try {
            switch (display.getDeviceInfo(eye ? "DEVICE_ID_FINDER" : "DEVICE_ID_PANEL").aspect) {
                case 1: return 1.5f;
                case 2: return 16f / 9;
                case 3: return 4f / 3;
                case 4: return 5f / 3;
                case 5: return 11f / 9;
            }
        } catch (RuntimeException ignored) { /* Use the A6300 panel geometry below. */ }
        return eye ? 4f / 3 : 16f / 9;
    }

    void preview(SurfaceHolder holder) throws IOException {
        if (live || camera == null) return;
        camera.setPreviewDisplay(holder);
        camera.startPreview();
        live = true;
        analyze(true);
    }

    boolean magnifying() { return magnifying; }

    boolean toggleLoupe() {
        if (!live) return false;
        if (magnifying) { closeLoupe(); return true; }
        try {
            java.util.List<Integer> levels = ex.createParametersModifier(ex.getSupportedParameters())
                    .getSupportedPreviewMagnification();
            int level = Controls.loupeLevel(levels);
            if (level == 0) return false;
            if (!listening) {
                ex.setPreviewMagnificationListener(new CameraEx.PreviewMagnificationListener() {
                    public void onChanged(boolean active, int ratio, int step, Pair<Integer,Integer> center,
                                          CameraEx source) {
                        if (source != ex || !magnifying) return;
                        if (active) confirmed = true;
                        else if (confirmed) magnifying = false;
                    }
                    public void onInfoUpdated(boolean moving, Pair<Integer,Integer> center, CameraEx source) {}
                });
                listening = true;
            }
            confirmed = false;
            magnifying = true;
            ex.setPreviewMagnification(level, Pair.create(0, 0));
            return true;
        } catch (RuntimeException ignored) { /* Optional on some Sony bodies. */ }
        catch (LinkageError ignored) {}
        closeLoupe();
        return false;
    }

    void closeLoupe() {
        if (!magnifying) return;
        ex.stopPreviewMagnification();
        magnifying = false;
    }

    void stop() {
        closeLoupe();
        if (live) {
            live = false;
            analyze(false);
            camera.stopPreview();
        }
    }

    void focus(boolean down) {
        if (!live) return;
        if (down) camera.autoFocus(null);
        else camera.cancelAutoFocus();
    }

    void shoot() {
        closeLoupe();
        analyze(false);
        camera.takePicture(null, null, null);
        live = false;
    }

    void releaseButton() { if (ex != null) ex.cancelTakePicture(); }

    void adjust(boolean up) {
        if (!live) return;
        String mode = camera.getParameters().getSceneMode();
        if ("aperture-priority".equals(mode)) {
            if (up) ex.incrementAperture(); else ex.decrementAperture();
        } else if ("shutter-speed".equals(mode) || "manual-exposure".equals(mode)) {
            if (up) ex.incrementShutterSpeed(); else ex.decrementShutterSpeed();
        }
    }

    private static boolean automatic(String mode) {
        return "program-auto".equals(mode) || "aperture-priority".equals(mode) || "shutter-speed".equals(mode);
    }

    boolean bias(boolean right) {
        Camera.Parameters current = camera.getParameters();
        String mode = current.getSceneMode();
        if ("manual-exposure".equals(mode)) {
            if (right) ex.decrementAperture(); else ex.incrementAperture();
            return true;
        }
        if (!automatic(mode) || current.get("exposure-compensation") == null) return false;
        Camera.Parameters limits = current;
        if (limits.getExposureCompensationStep() <= 0 || limits.getMaxExposureCompensation() == 0)
            limits = ex.getSupportedParameters();
        if (limits == null || limits.getExposureCompensationStep() <= 0) return false;
        int old = current.getExposureCompensation(), value = old + (right ? 1 : -1);
        if (value < limits.getMinExposureCompensation() || value > limits.getMaxExposureCompensation())
            return false;
        if (initialBias == null) initialBias = old;
        current.setExposureCompensation(value);
        camera.setParameters(current);
        return camera.getParameters().getExposureCompensation() == value;
    }

    private String metering() {
        try { return ex.createParametersModifier(camera.getParameters()).getMeteringMode(); }
        catch (RuntimeException ignored) { return null; }
        catch (LinkageError ignored) { return null; }
    }

    boolean spot() {
        String current = metering();
        if (current == null) return false;
        if (initialMetering == null) initialMetering = current;
        String next = "center-spot".equals(current)
            ? ("center-spot".equals(initialMetering) ? "multi" : initialMetering) : "center-spot";
        java.util.List<String> modes = ex.createParametersModifier(ex.getSupportedParameters()).getSupportedMeteringModes();
        if (modes == null || !modes.contains(next) || !modes.contains(current)) return false;
        Camera.Parameters settings = camera.getParameters();
        ex.createParametersModifier(settings).setMeteringMode(next);
        camera.setParameters(settings);
        return next.equals(metering());
    }

    private void restoreExposure() {
        if (initialMetering != null && !initialMetering.equals(metering())) {
            try {
                Camera.Parameters settings = camera.getParameters();
                ex.createParametersModifier(settings).setMeteringMode(initialMetering);
                camera.setParameters(settings);
            } catch (RuntimeException ignored) {}
            catch (LinkageError ignored) {}
        }
        if (initialBias != null) {
            try {
                Camera.Parameters settings = camera.getParameters();
                settings.setExposureCompensation(initialBias);
                camera.setParameters(settings);
            } catch (RuntimeException ignored) {}
        }
    }

    String exposure() {
        Camera.Parameters current = camera.getParameters();
        float step = current.getExposureCompensationStep();
        if (step <= 0) {
            try { step = ex.getSupportedParameters().getExposureCompensationStep(); }
            catch (RuntimeException ignored) {}
            catch (LinkageError ignored) {}
        }
        String mode = current.getSceneMode();
        String bias = "manual-exposure".equals(mode) ? "  M" : "";
        if (automatic(mode) && step > 0 && current.get("exposure-compensation") != null) {
            float value = current.getExposureCompensation() * step;
            bias = value == 0 ? "  0 EV" : String.format(Locale.US, "  %+.1f EV", value);
        }
        CameraEx.ParametersModifier p = ex.createParametersModifier(current);
        Pair<Integer, Integer> time = p.getShutterSpeed();
        String speed = "";
        if (time != null && time.first > 0 && time.second > 0) {
            float seconds = (float)time.first / time.second;
            speed = seconds < .5f ? "1/" + Math.round(1f / seconds)
                                  : String.format(Locale.US, "%.1fs", seconds);
        }
        int f = p.getAperture(), iso = p.getISOSensitivity();
        String aperture = f > 0 ? String.format(Locale.US, "  F%.1f", f / 100f) : "";
        String spot = "";
        try { if ("center-spot".equals(p.getMeteringMode())) spot = "  SPOT"; }
        catch (RuntimeException ignored) {}
        catch (LinkageError ignored) {}
        return speed + aperture + (iso > 0 ? "  ISO " + iso : "  ISO A") + bias + spot;
    }

    void close() {
        // Keep teardown independent: a missing optional method must never prevent release.
        if (ex != null) {
            try { ex.setStoreImageCompleteListener(null); } catch (RuntimeException ignored) {}
            catch (LinkageError ignored) {}
            try { if (oldReview >= 0) review.setPictureReviewTime(oldReview); } catch (RuntimeException ignored) {}
            try { ex.setAutoPictureReviewControl(null); } catch (RuntimeException ignored) {}
            catch (LinkageError ignored) {}
            try { stop(); } catch (RuntimeException ignored) {}
            catch (LinkageError ignored) {}
            try { if (listening) ex.setPreviewMagnificationListener(null); } catch (RuntimeException ignored) {}
            catch (LinkageError ignored) {}
            restoreExposure();
            restoreSettings();
            try { ex.release(); } catch (RuntimeException ignored) {}
            ex = null;
        }
        if (display != null) {
            try { display.releaseDisplayStatusListener(); } catch (RuntimeException ignored) {}
            try { display.finish(); } catch (RuntimeException ignored) {}
            display = null;
            try { Gpelibrary.changeFrameBufferPixel(Gpelibrary.GS_FRAMEBUFFER_TYPE.ABGR8888); }
            catch (RuntimeException ignored) {}
            catch (LinkageError ignored) {}
        }
    }
}
