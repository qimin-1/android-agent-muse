package com.linyuan.app.core;

/** 任务模型选择与服务商前置检查的文案。 */
public final class TaskModelPickerText {

    private TaskModelPickerText() { }

    public static String notConfiguredTitle() {
        return "还没有配置服务商";
    }

    public static String notConfiguredBody() {
        return "去「设置 → 群聊 → 服务商管理」里加一个服务商（地址 + 密钥 + 模型列表），"
                + "回来就能给每个任务单独选模型了。\n\n"
                + "现在这个任务会继续使用全局的模型设置。";
    }

    public static String acknowledgeButton() {
        return "知道了";
    }

    public static String providerPickerTitle() {
        return "选择服务商";
    }

    public static String followGlobal() {
        return "跟随全局设置";
    }

    public static String followGlobalSubtitle() {
        return "用设置页里那个全局模型（默认）";
    }

    public static String modelPickerTitle(String providerName) {
        return "选择模型（" + providerName + "）";
    }

    public static String filled(String model) {
        return "已填入：" + model;
    }

    public static String noProviderTitle() {
        return "还没有服务商";
    }

    public static String noProviderBody() {
        return "服务商 = 请求地址 + 一组模型。\n先到「设置 → 🏢 服务商（全局）」里添加，"
                + "之后所有需要填模型的地方都能直接选。\n\n现在去添加吗？";
    }

    public static String addProviderButton() {
        return "去添加";
    }

    public static String missingModelsHint() {
        return "该服务商还没有模型，请到「服务商（全局）」里一键获取";
    }

    public static String providerModelPickerBody() {
        return "去「设置 → 🏢 服务商」里加一个服务商（地址 + 密钥 + 模型列表），"
                + "回来就能给这个助手选模型了。";
    }

    public static String providerMissingModels() {
        return "这个服务商还没填模型列表，先去「设置 → 🏢 服务商」补上";
    }

    public static String subagentNotConfiguredTitle() {
        return "还没有子智能体服务商";
    }

    public static String subagentNotConfiguredBody() {
        return "子智能体只能用「主动式助手 → 设置 → 🏢 子智能体服务商」里的服务商，"
                + "跟设置里的全局那套是分开的。先去那里加一个（地址 + 密钥 + 模型列表）。";
    }

    public static String subagentProviderPickerTitle() {
        return "选择服务商（子智能体专用）";
    }

    public static String subagentMissingModels() {
        return "这个服务商还没填模型列表，先去「子智能体服务商」补上";
    }

    public static String goAddProviderButton() {
        return "去添加服务商";
    }
}