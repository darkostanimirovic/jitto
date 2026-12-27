package dev.jitto.camera;

/** One camera-open session. On the α6300, OVF preview means Setting Effect OFF. */
final class LiveViewEffect {
    interface Control {
        boolean supported();
        boolean getOVF();
        void setOVF(boolean value);
    }

    private final Control control;
    private boolean restoreOVF;

    LiveViewEffect(Control control) { this.control = control; }

    static boolean knownPlatform(String model, String platform) {
        // Earlier Sony platform versions use the opposite polarity. Limit this
        // override to the target body and its documented Scalar platform.
        return "ILCE-6300".equals(model) && "2.15".equals(platform);
    }

    boolean enable() {
        if (restoreOVF) return false;
        try {
            if (!control.supported()) return false;
            if (!control.getOVF()) return true;
            // Only an original true value requires a write. Remember it before
            // calling the driver, which may throw after applying the change.
            restoreOVF = true;
            control.setOVF(false);
            if (!control.getOVF()) return true;
            restoreOVF = false; // Readback confirmed that the original is still in place.
        } catch (RuntimeException refused) {
            restore();
        } catch (LinkageError unavailable) {
            restore();
        }
        return false;
    }

    boolean restore() {
        if (!restoreOVF) return true;
        try {
            control.setOVF(true);
            if (control.getOVF()) restoreOVF = false;
        } catch (RuntimeException refused) { /* Keep the original for a retry. */ }
        catch (LinkageError unavailable) {}
        return !restoreOVF;
    }
}
