package dev.jitto.camera;

/** Keep the manual instructions and the optional, reversible session changes in sync. */
final class Setup {
    final StillFrame frame;
    final String storage;
    final boolean drive, aspect, size, quality, unknown;

    Setup(StillFrame frame, String driveMode, String storage) {
        this.frame = frame;
        this.storage = storage;
        drive = !"single".equals(driveMode);
        quality = !"raw".equals(storage) && !"rawjpeg".equals(storage) && !"jpeg".equals(storage);
        aspect = frame.otherAspect();
        size = frame.smaller();
        unknown = frame.problem() != null && ((!aspect && !size) || frame.conflicts());
    }

    boolean ready() { return !drive && !quality && !aspect && !size && !unknown; }

    boolean canApply() {
        return !ready() && !unknown && !drive && !quality
            && (!size || "midium".equals(frame.size) || "small".equals(frame.size))
            && (!aspect || "16:9".equals(frame.aspect));
    }


    String[] directions() {
        java.util.ArrayList<String> lines = new java.util.ArrayList<String>();
        if (aspect || unknown) lines.add(aspect ? "Aspect Ratio     " + frame.aspect + "  →  3:2" : "Aspect Ratio   →   3:2");
        if (size || unknown) lines.add("Image Size   →   L (24M)");
        if (quality) lines.add("Quality   →   RAW, RAW & JPEG or JPEG");
        else if ("raw".equals(storage) && !ready()) lines.add("Quality     RAW   ·   ARW only");
        if (drive) lines.add("Drive Mode   →   Single Shooting");
        return lines.toArray(new String[lines.size()]);
    }
}
