package dev.jitto.camera;

import java.util.Locale;

/** Format only the fields that changed since the previous camera reading. */
final class ExposureLabel {
    private int lastNumerator, lastDenominator, lastAperture, lastISO;
    private float lastBias;
    private boolean lastManual, lastSpot;
    private String text, time, aperture, iso, bias;

    String format(int numerator, int denominator, int f, int sensitivity, float ev, boolean manual, boolean spot) {
        boolean changed = text == null || spot != lastSpot;
        if (text == null || numerator != lastNumerator || denominator != lastDenominator) {
            time = "";
            if (numerator > 0 && denominator > 0) {
                float seconds = (float)numerator / denominator;
                time = seconds < .5f ? "1/" + Math.round(1f / seconds)
                        : String.format(Locale.US, "%.1fs", seconds);
            }
            lastNumerator = numerator;
            lastDenominator = denominator;
            changed = true;
        }
        if (text == null || f != lastAperture) {
            aperture = f > 0 ? String.format(Locale.US, "  F%.1f", f / 100f) : "";
            lastAperture = f;
            changed = true;
        }
        if (text == null || sensitivity != lastISO) {
            iso = sensitivity > 0 ? "  ISO " + sensitivity : "  ISO A";
            lastISO = sensitivity;
            changed = true;
        }
        if (text == null || Float.compare(ev, lastBias) != 0 || manual != lastManual) {
            if (Float.isNaN(ev)) bias = manual ? "  M" : "";
            else bias = ev == 0 ? "  0 EV" : String.format(Locale.US, "  %+.1f EV", ev);
            lastBias = ev;
            lastManual = manual;
            changed = true;
        }
        if (changed) {
            lastSpot = spot;
            text = time + aperture + iso + bias + (spot ? "  SPOT" : "");
        }
        return text;
    }
}
