package com.linyuan.app.groupchat;

/**
 * 管理员「模型 / 思考档位」弹窗的文案（r554 收口）。
 *
 * <p>跟随主对话的两种展示、服务商详情、思考档位六个说明与选择器标题、
 * 无服务商/无模型提示、保存回执都在这里；弹窗标题复用「管理员设置」。
 */
public final class GmAdminModelText {

    private GmAdminModelText() {
    }

    public static String modelSection() {
        return "🤖 模型";
    }

    public static String followMainModel(String model) {
        return "跟随主对话：" + (model == null ? "-" : model);
    }

    public static String followMainModelShort() {
        return "跟随主对话";
    }

    public static String providerFollowMain() {
        return "服务商：跟随主对话配置";
    }

    public static String providerDetail(String name, String baseUrl) {
        return "服务商：" + name + "\n" + baseUrl;
    }

    public static String pickProviderButton() {
        return "🏢 选择服务商 + 模型";
    }

    public static String thinkSection() {
        return "🧠 思考档位";
    }

    public static String thinkExpanded(String name) {
        return "🧠 " + name + "  ▾";
    }

    public static String thinkFollowMainDetail(String currentName) {
        return "跟随主对话（当前 " + currentName + "）";
    }

    public static String[] thinkDescriptions() {
        return new String[]{"直接回答，最快", "思考少一点，快一些", "先思考再回答",
                "思考更深入（深度思考）", "思考很深、慢一些", "思考最深入，最慢"};
    }

    public static String thinkPickerTitle() {
        return "管理员的思考档位";
    }

    public static String noProvidersToast() {
        return "还没有服务商，先到「设置 → 🏢 服务商（全局）」添加";
    }

    public static String providerItem(String name) {
        return "🏢 " + name;
    }

    public static String providerSub(String baseUrl, int modelCount) {
        return baseUrl + " · " + modelCount + " 个模型";
    }

    public static String providerPickerTitle() {
        return "选择服务商";
    }

    public static String noModelsToast() {
        return "该服务商还没有模型，可到「服务商（全局）」一键获取，或先只定服务商";
    }

    public static String modelPickerTitle(String providerName) {
        return "选择模型（" + providerName + "）";
    }

    public static String savedToast() {
        return "已保存";
    }
}