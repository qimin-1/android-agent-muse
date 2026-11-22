package com.linyuan.app.core;

import java.util.List;

/**
 * Membership rule for a model name inside a provider's model list.
 *
 * <p>Both sides are trimmed and compared case-insensitively; null entries and
 * blank names never match. This mirrors how the provider pickers compare the
 * currently selected model with the configured list.
 */
public final class ModelMatch {

    private ModelMatch() { }

    public static boolean contains(List<String> models, String wanted) {
        if (models == null || wanted == null || wanted.trim().isEmpty()) {
            return false;
        }
        for (String model : models) {
            if (model != null && model.trim().equalsIgnoreCase(wanted.trim())) {
                return true;
            }
        }
        return false;
    }
}