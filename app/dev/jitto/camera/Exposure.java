package dev.jitto.camera;

import android.hardware.Camera;
import android.util.Pair;
import com.sony.scalar.hardware.CameraEx;

/** Temporary exposure controls and readback for one Sony camera session. */
final class Exposure {
    private final CameraEx ex;
    private final Camera camera;
    private final ExposureLabel label = new ExposureLabel();
    private Integer initialBias;
    private String initialMetering;
    private float fallbackStep;

    Exposure(CameraEx ex, Camera camera) {
        this.ex = ex;
        this.camera = camera;
    }

    void adjust(boolean up) {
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

    void restore() {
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

    String readout() {
        Camera.Parameters current = camera.getParameters();
        String mode = current.getSceneMode();
        float bias = Float.NaN;
        if (automatic(mode) && current.get("exposure-compensation") != null) {
            float step = current.getExposureCompensationStep();
            if (step <= 0) {
                if (fallbackStep == 0) {
                    try { fallbackStep = ex.getSupportedParameters().getExposureCompensationStep(); }
                    catch (RuntimeException ignored) { fallbackStep = -1; }
                    catch (LinkageError ignored) { fallbackStep = -1; }
                }
                step = fallbackStep;
            }
            if (step > 0) bias = current.getExposureCompensation() * step;
        }
        CameraEx.ParametersModifier p = ex.createParametersModifier(current);
        Pair<Integer, Integer> time = p.getShutterSpeed();
        int numerator = time == null ? 0 : time.first;
        int denominator = time == null ? 0 : time.second;
        boolean spot = false;
        try { spot = "center-spot".equals(p.getMeteringMode()); }
        catch (RuntimeException ignored) {}
        catch (LinkageError ignored) {}
        return label.format(numerator, denominator, p.getAperture(), p.getISOSensitivity(),
                bias, "manual-exposure".equals(mode), spot);
    }
}
