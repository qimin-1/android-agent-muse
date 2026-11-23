package com.linyuan.app.core;

/**
 * Masking for secret values shown in tool output and diagnostics.
 *
 * <p>Short values are hidden completely; long values keep only a six-character
 * prefix and a four-character suffix. The full value is never returned, so the
 * rule can be asserted on the JVM without touching any real credential.
 */
public final class SecretMaskText {

    private SecretMaskText() { }

    public static String mask(String key) {
        if (key == null || key.isEmpty()) {
            return "";
        }
        if (key.length() <= 10) {
            return "****";
        }
        return key.substring(0, 6) + "****" + key.substring(key.length() - 4);
    }

    public static String empty() {
        return "(空)";
    }
}