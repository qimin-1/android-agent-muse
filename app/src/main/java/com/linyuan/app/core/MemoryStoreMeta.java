package com.linyuan.app.core;

/**
 * Pure metadata for the long-term memory block in the system prompt.
 *
 * <p>The title lists the configured user dimensions; the budget falls back to
 * 350000 tokens when the setting is missing or non-positive.
 */
public final class MemoryStoreMeta {

    private static final int DEFAULT_LONG_TERM_BUDGET = 350000;

    private MemoryStoreMeta() { }

    public static String title(String[] dims) {
        if (dims == null || dims.length == 0) {
            return "Long-term memory (about the user: )";
        }
        StringBuilder title = new StringBuilder("Long-term memory (about the user: " + dims[0]);
        for (int i = 1; i < dims.length; i++) {
            title.append(" / ").append(dims[i]);
        }
        return title.append(")").toString();
    }

    public static int longTermBudget(int configuredBudget) {
        return configuredBudget > 0 ? configuredBudget : DEFAULT_LONG_TERM_BUDGET;
    }
}