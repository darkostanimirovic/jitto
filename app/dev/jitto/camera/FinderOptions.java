package dev.jitto.camera;

import android.content.SharedPreferences;

/** Independent finder controls. Sony ScalarInput.ISV_KEY_FN is scan code 520. */
final class FinderOptions {
    static final int FN = 520;
    int grid;
    boolean histogram;

    void load(SharedPreferences settings) {
        grid = settings.getInt("guidePattern", 0);
        histogram = settings.getBoolean("histogram", false);
    }

    boolean change(int code, SharedPreferences settings) {
        if (code == FN) {
            if (!settings.edit().putBoolean("histogram", !histogram).commit()) return false;
            histogram = !histogram;
        } else {
            int next = (grid + 1) % 3;
            if (!settings.edit().putInt("guidePattern", next).commit()) return false;
            grid = next;
        }
        return true;
    }
}
