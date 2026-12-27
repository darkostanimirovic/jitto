package dev.jitto.camera;

/** Read Sony's labels and current still dimensions from one camera parameter snapshot. */
final class StillFrame {
    final String aspect, size, pixels;

    StillFrame(String aspect, String size, String pixels) {
        this.aspect = clean(aspect);
        this.size = clean(size);
        this.pixels = clean(pixels);
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    boolean otherAspect() {
        return aspect.equals("16:9") || aspect.equals("4:3") || aspect.equals("1:1");
    }

    boolean smaller() {
        // Sony spells the medium tier "midium" in the Scalar API.
        return size.equals("midium") || size.equals("medium") || size.equals("small")
                || size.equals("vga") || size.equals("M") || size.equals("S");
    }

    boolean conflicts() {
        return pixels.equals("6000x4000") && (otherAspect() || smaller());
    }

    String problem() {
        if (conflicts()) return "Conflicting image settings";
        if (otherAspect() || pixels.equals("6000x3376") || pixels.equals("4240x2400")
                || pixels.equals("3008x1688")) return "Set Aspect Ratio to 3:2";
        if (smaller() || pixels.equals("4240x2832") || pixels.equals("3008x2000")) return "Set Image Size to L (24M)";
        if (pixels.equals("6000x4000")) return null;
        if (pixels.length() == 0 && aspect.equals("3:2") && size.equals("large")) return null;
        return "Cannot verify 3:2 L (24M)";
    }

    String readout() {
        return "Camera   " + label(aspect) + "   " + label(size) + "   " + label(pixels);
    }

    private static String label(String value) {
        if (value.length() == 0) return "?";
        return value.substring(0, Math.min(12, value.length()));
    }
}
