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

    public static String switchedModel(String model) {
        return "已切换到：" + model;
    }

    public static String emptyProviders() {
        return "还没有服务商。服务商 = 请求地址 + 一组模型，先在「设置 → 🏢 服务商（全局）」里添加。";
    }

    public static String providerRow(String providerName, boolean current) {
        return "🏢 " + providerName + (current ? "（当前）" : "");
    }

    public static String appliedEmpty(String providerName) {
        return "已切到服务商：" + providerName
                + "（它的模型列表是空的，去「服务商（全局）」里补上）";
    }

    public static String appliedWithModel(String providerName, String nextModel) {
        return "已切到服务商：" + providerName + " · " + nextModel;
    }

    public static String thinkApplied(String levelName) {
        return "思考：" + levelName + "（已生效）";
    }

    public static String plainSubtitle(String baseUrl, int modelCount) {
        return baseUrl + " · " + modelCount + " 个模型";
    }

    public static String genericName() {
        return "服务商";
    }

    public static String defaultCurrent() {
        return "默认（当前在用）";
    }
}