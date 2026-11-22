package com.linyuan.app.core;

/** 设置页提示音按钮与设置结果文案。 */
public final class SoundLabelText {

    private SoundLabelText() { }

    public static String group(String toneName) {
        return "群聊提示音：" + toneName + " ▶";
    }

    public static String chat(String toneName) {
        return "单聊提示音：" + toneName + " ▶";
    }

    public static String picked(boolean group, String name) {
        return "已设置" + (group ? "群聊" : "单聊") + "提示音：" + name;
    }
}