package com.linyuan.app.core;

/**
 * Display text for a provider row in the task provider picker.
 *
 * <p>A provider without a name falls back to its id; the subtitle always shows
 * the base URL (possibly empty) and the number of configured models.
 */
public final class ProviderChoiceText {

    private ProviderChoiceText() { }

    public static String name(String name, long id) {
        return name == null || name.isEmpty() ? "服务商 " + id : name;
    }

    public static String subtitle(String baseUrl, int modelCount) {
        return (baseUrl == null ? "" : baseUrl) + "　·　" + modelCount + " 个模型";
    }
}