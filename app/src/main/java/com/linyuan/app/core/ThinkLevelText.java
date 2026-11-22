package com.linyuan.app.core;

/** 辅助模型「思考档位」按钮、选择器标题与生效提示。 */
public final class ThinkLevelText {

    private ThinkLevelText() { }

    public static String button(String levelName) {
        return "🧠 思考档位：" + levelName;
    }

    public static String pickerTitle(String label) {
        return label + " · 思考档位";
    }

    public static String applied(String label, String levelName) {
        return label + "思考档位：" + levelName + "（已生效）";
    }

    public static String personaLabel() {
        return "蒸馏";
    }

    public static String compactLabel() {
        return "压缩";
    }

    public static String memoryLabel() {
        return "记忆整理";
    }
}