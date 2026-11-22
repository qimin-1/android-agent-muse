package com.linyuan.app.core;

/** 发送按钮三态的无障碍描述，以及加号面板展开时「更多」图标的旋转角。 */
public final class SendButtonMode {

    private SendButtonMode() { }

    public static String pauseDescription() {
        return "暂停生成";
    }

    public static String sendDescription() {
        return "发送";
    }

    public static String moreDescription() {
        return "更多";
    }

    public static float moreRotation(boolean plusPanelOpen) {
        return plusPanelOpen ? 45f : 0f;
    }
}