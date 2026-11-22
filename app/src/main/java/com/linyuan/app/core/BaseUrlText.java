package com.linyuan.app.core;

/**
 * Normalization for provider base URLs typed by the user.
 *
 * <p>Only surrounding whitespace and trailing slashes are removed; the scheme,
 * host casing, port and path are preserved exactly as entered.
 */
public final class BaseUrlText {

    private BaseUrlText() { }

    public static String normalize(String url) {
        if (url == null) {
            return "";
        }
        String trimmed = url.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}