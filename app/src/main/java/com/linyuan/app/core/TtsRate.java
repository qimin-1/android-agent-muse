package com.linyuan.app.core;

/**
 * Pure speaking-rate rule for TextToSpeech.
 *
 * <p>The settings value is free text, so unparsable input falls back to the
 * normal rate and parsed values are clamped to the supported 0.5x-2.0x range.
 */
public final class TtsRate {

    static final float MIN = 0.5f;
    static final float MAX = 2.0f;
    static final float DEFAULT = 1.0f;

    private TtsRate() { }

    public static float of(String raw) {
        try {
            float rate = Float.parseFloat(raw);
            return Math.max(MIN, Math.min(MAX, rate));
        } catch (Exception ignored) {
            // Fall back to the normal speaking rate.
            return DEFAULT;
        }
    }
}