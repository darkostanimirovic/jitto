package dev.roll67;

import android.hardware.Camera;
import android.util.Pair;
import android.view.SurfaceHolder;
import com.sony.scalar.hardware.CameraEx;
import com.sony.scalar.hardware.avio.DisplayManager;
import com.sony.scalar.sysutil.didep.Gpelibrary;
import java.io.IOException;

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
    private Exposure exposure;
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
                reading = data == null || data.hist == null ? null : Meter.read(data.hist.Y, reading);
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
        exposure = new Exposure(ex, camera);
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
        if (original != null) android.util.Log.w("JittoCamera", "Check Sony settings after exit");
    }

    String output() { return display == null ? null : display.getActiveDevice(); }
    boolean finder() { return "DEVICE_ID_FINDER".equals(output()); }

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

    void adjust(boolean up) { if (live) exposure.adjust(up); }
    boolean bias(boolean right) { return exposure.bias(right); }
    boolean spot() { return exposure.spot(); }
    String exposure() { return exposure.readout(); }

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
            if (exposure != null) exposure.restore();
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
