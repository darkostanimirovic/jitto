package dev.jitto.camera;

import android.hardware.Camera;
import com.sony.scalar.hardware.CameraEx;
import com.sony.scalar.sysutil.ScalarProperties;

/** The preview flag is separate from exposure, shutter simulation and display gain. */
final class SonyLiveView implements LiveViewEffect.Control {
    private final CameraEx ex;
    private final Camera camera;

    SonyLiveView(CameraEx ex, Camera camera) {
        this.ex = ex;
        this.camera = camera;
    }

    public boolean supported() {
        return LiveViewEffect.knownPlatform(ScalarProperties.getString("model.name"),
                ScalarProperties.getString("version.platform"))
                && ex.createParametersModifier(ex.getSupportedParameters()).isSupportedOVFPreviewMode();
    }

    public boolean getOVF() {
        return ex.createParametersModifier(camera.getParameters()).getOVFPreviewMode();
    }

    public void setOVF(boolean value) {
        // Use current parameters on exit so the photographer's other changes survive.
        Camera.Parameters current = camera.getParameters();
        ex.createParametersModifier(current).setOVFPreviewMode(value);
        camera.setParameters(current);
    }
}
