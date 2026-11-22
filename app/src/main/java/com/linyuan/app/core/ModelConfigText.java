package com.linyuan.app.core;

/** 辅助模型配置保存与任务模型选择的用户提示。 */
public final class ModelConfigText {

    private ModelConfigText() { }

    public static String personaSaved() {
        return "蒸馏模型配置已保存";
    }

    public static String compactSaved() {
        return "压缩模型配置已保存";
    }

    public static String memorySaved() {
        return "记忆整理模型已保存";
    }

    public static String noModelsHint() {
        return "这个服务商还没有填模型列表，先去「服务商管理」里补上";
    }

    public static String taskWillUse(String model) {
        return "这个任务将使用：" + model;
    }
}