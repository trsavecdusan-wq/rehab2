package com.rehab2.aac;

/** An encoded generation rate is applied once. Unknown originals get an explicitly relative rate. */
public final class SpeechPlaybackRate {
    private SpeechPlaybackRate() {}
    public static double factor(double requested, Double encoded) {
        if (!Double.isFinite(requested) || requested < .25 || requested > 4) throw new IllegalArgumentException("speech_rate");
        if (encoded == null) return requested;
        if (!Double.isFinite(encoded) || encoded < .25 || encoded > 4) throw new IllegalArgumentException("source_rate");
        double result = requested / encoded;
        if (result < .25 || result > 4) throw new IllegalArgumentException("playback_rate");
        return result;
    }
}
