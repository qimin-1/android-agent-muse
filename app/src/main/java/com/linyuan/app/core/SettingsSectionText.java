package com.linyuan.app.core;

/** 设置页折叠段标题，以及基础功能整段隐藏时的首尾段名。 */
public final class SettingsSectionText {

    private SettingsSectionText() { }

    public static String switchSection() {
        return "开关";
    }

    public static String modelSection() {
        return "模型与 API";
    }

    public static String parameterSection() {
        return "参数";
    }

    public static String personaSection() {
        return "自我蒸馏";
    }

    public static String voiceprintSection() {
        return "声纹";
    }

    public static String searchApiTitle() {
        return "搜索 API 地址（可选）";
    }

    public static String backgroundTitle() {
        return "🌀 后台运行";
    }

    /** 折叠段的「标题 + 容器键」配对，顺序与设置页一致。 */
    public static String[][] sections() {
        return new String[][]{
                {switchSection(), "switch"},
                {modelSection(), "model"},
                {parameterSection(), "param"},
                {personaSection(), "persona"},
                {voiceprintSection(), "voiceprint"}
        };
    }

    public static String[] titles() {
        return new String[]{switchSection(), modelSection(), parameterSection(),
                personaSection(), voiceprintSection()};
    }
}