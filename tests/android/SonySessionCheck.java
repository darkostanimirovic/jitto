package dev.jitto.camera;

import android.content.ContextWrapper;
import android.content.Intent;
import java.io.IOException;

/** Intercept every broadcast here. An emulator cannot exercise the Sony power manager. */
final class SonySessionCheck extends ContextWrapper {
    private final StringBuilder calls = new StringBuilder();
    private boolean decline;

    private SonySessionCheck() { super(null); }

    public void sendBroadcast(Intent intent) {
        if (decline) throw new SecurityException("No Sony service");
        if (!"com.android.server.DAConnectionManagerService.apo".equals(intent.getAction()))
            calls.append("unexpected action");
        calls.append(intent.getStringExtra("apo_info")).append(' ');
    }

    static void run() throws IOException {
        SonySessionCheck camera = new SonySessionCheck();
        SonySession session = new SonySession();
        session.hold(camera, false);
        camera.decline = true;
        session.hold(camera, true);
        camera.decline = false;
        for (int i = 0; i < 2; i++) {
            session.hold(camera, true);
            session.hold(camera, true);
            session.hold(camera, false);
            session.hold(camera, false);
        }
        if (!"APO/NO APO/NORMAL APO/NO APO/NORMAL ".equals(camera.calls.toString()))
            throw new IOException("Auto power-off sequence: " + camera.calls);
    }
}
