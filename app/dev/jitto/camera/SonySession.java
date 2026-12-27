package dev.jitto.camera;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** Requests to Sony's foreground app manager. Never register for power-on or write camera settings. */
final class SonySession {
    private static final String MANAGER = "com.android.server.DAConnectionManagerService.";
    private boolean requested;

    void announce(Activity activity) {
        Intent info = new Intent(MANAGER + "AppInfoReceive");
        info.putExtra("package_name", activity.getPackageName());
        info.putExtra("class_name", activity.getComponentName().getClassName());
        activity.sendBroadcast(info);
    }

    // This broadcast has no acknowledgement. A completed send is not proof the body honored it.
    void hold(Context context, boolean open) {
        if (requested == open) return;
        try {
            Intent intent = new Intent(MANAGER + "apo");
            intent.putExtra("apo_info", open ? "APO/NO" : "APO/NORMAL");
            context.sendBroadcast(intent);
            requested = open;
        } catch (RuntimeException refused) {
            Log.w("JittoCamera", "Sony auto power-off request refused", refused);
        }
    }
}
