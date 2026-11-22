package com.linyuan.app.core;

import java.util.Locale;

/**
 * Display label for the currently selected model.
 *
 * <p>Provider prefixes up to the last slash are removed, surrounding spaces are
 * trimmed, and the result is lowercased. An empty selection shows a placeholder
 * instead of an empty button.
 */
public final class ModelLabel {

    private static final String EMPTY = "选模型";

    private ModelLabel() { }

    public static String shortName(String model) {
        String text = model == null ? "" : model.trim();
        if (text.isEmpty()) {
            return EMPTY;
        }
        int slash = text.lastIndexOf('/');
        if (slash >= 0 && slash < text.length() - 1) {
            text = text.substring(slash + 1);
        }
        return text.toLowerCase(Locale.ROOT);
    }

    public static String unknownModel() {
        return "未知模型";
    }
}