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
    boolean live, raw;

    void open(final Runnable switched, final Runnable stored) throws IOException {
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
        CameraEx.ParametersModifier p = parameters();
        if (!"single".equals(p.getDriveMode())) throw new IOException("Set Single Shooting");
        if (!"3:2".equals(p.getImageAspectRatio())) throw new IOException("Set 3:2 in Sony menu");
        if (!"large".equals(p.getImageSize())) throw new IOException("Set image size to L");
        String fmt = p.getPictureStorageFormat();
        raw = "rawjpeg".equals(fmt);
        if (!raw && !"jpeg".equals(fmt)) throw new IOException("Set RAW & JPEG or JPEG");
        ex.setStoreImageCompleteListener(new CameraEx.StoreImageCompleteListener() {
            public void onDone(int id, CameraEx.StoreImageInfo info, CameraEx source) {
                // A receipt is a wake-up signal only. It cannot independently commit a shot.
                if (source == ex && info != null) stored.run();
            }
        });
    }

    private CameraEx.ParametersModifier parameters() {
        return ex.createParametersModifier(camera.getParameters());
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
    }

    void stop() {
        if (live) {
            live = false;
            camera.stopPreview();
        }
    }

    void focus(boolean down) {
        if (!live) return;
        if (down) camera.autoFocus(null);
        else camera.cancelAutoFocus();
    }

    void shoot() {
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

    String exposure() {
        CameraEx.ParametersModifier p = parameters();
        Pair<Integer, Integer> time = p.getShutterSpeed();
        String speed = "";
        if (time != null && time.first > 0 && time.second > 0) {
            float seconds = (float)time.first / time.second;
            speed = seconds < .5f ? "1/" + Math.round(1f / seconds)
                                  : String.format(Locale.US, "%.1fs", seconds);
        }
        int f = p.getAperture(), iso = p.getISOSensitivity();
        String aperture = f > 0 ? String.format(Locale.US, "  F%.1f", f / 100f) : "";
        return speed + aperture + (iso > 0 ? "  ISO " + iso : "  ISO A");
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
