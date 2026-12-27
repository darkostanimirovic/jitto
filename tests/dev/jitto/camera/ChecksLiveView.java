package dev.jitto.camera;

import static dev.jitto.camera.Checks.check;

/** A fake camera that can apply a change before reporting an error. */
final class ChecksLiveView implements LiveViewEffect.Control {
    private boolean supported = true, ovf = true, ignore, throwAfterWrite, missing;
    private int reads, writes, failOnRead;

    public boolean supported() {
        if (missing) throw new NoSuchMethodError();
        return supported;
    }

    public boolean getOVF() {
        if (++reads == failOnRead) throw new IllegalStateException();
        return ovf;
    }

    public void setOVF(boolean value) {
        writes++;
        if (!ignore) ovf = value;
        if (throwAfterWrite) {
            throwAfterWrite = false;
            throw new IllegalArgumentException();
        }
    }

    static void run() {
        check(LiveViewEffect.knownPlatform("ILCE-6300", "2.15"), "known Sony platform");
        check(!LiveViewEffect.knownPlatform("ILCE-6300", "2.1")
                        && !LiveViewEffect.knownPlatform("ILCE-6300", null)
                        && !LiveViewEffect.knownPlatform(null, "2.15")
                        && !LiveViewEffect.knownPlatform("Other", "2.15"), "unknown OVF mapping");

        ChecksLiveView camera = new ChecksLiveView();
        LiveViewEffect session = new LiveViewEffect(camera);
        check(session.enable() && !camera.ovf && camera.writes == 1, "effect ON disables OVF");
        check(session.restore() && camera.ovf && camera.writes == 2, "restore initial OFF");
        check(session.restore() && camera.writes == 2, "repeat close is inert");

        camera.ovf = false;
        session = new LiveViewEffect(camera);
        check(session.enable() && session.restore() && !camera.ovf && camera.writes == 2, "leave ON alone");

        camera = new ChecksLiveView();
        session = new LiveViewEffect(camera);
        camera.supported = false;
        check(!session.enable() && session.restore() && camera.reads == 0 && camera.writes == 0,
                "unsupported camera stays untouched");
        camera.missing = true;
        check(!session.enable() && session.restore() && camera.writes == 0, "optional API missing");

        camera = new ChecksLiveView();
        session = new LiveViewEffect(camera);
        camera.failOnRead = 1;
        check(!session.enable() && session.restore() && camera.writes == 0, "cannot snapshot, skip write");
        camera.ignore = true;
        check(!session.enable() && session.restore() && camera.ovf && camera.writes == 1, "declined write");
        camera.ignore = false;
        camera.throwAfterWrite = true;
        check(!session.enable() && camera.ovf && camera.writes == 3, "roll back a partial write");
        camera.failOnRead = camera.reads + 2;
        check(!session.enable() && camera.ovf && camera.writes == 5, "roll back unreadable result");
        check(session.enable(), "begin another session");
        camera.ignore = true;
        check(!session.restore() && !camera.ovf, "detect ignored restore");
        camera.ignore = false;
        check(session.restore() && camera.ovf, "retry original value");
    }
}
