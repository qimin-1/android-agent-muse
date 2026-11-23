package com.linyuan.app.ui;

/**
 * 助手「历史对话」弹窗的文案（r592 收口）：标题、空态、读取失败、忙碌切换提示与
 * 切换回执。条目标题/预览兜底/备注按钮复用 {@link HistoryPanelText}。
 */
public final class AsstHistoryText {

    private AsstHistoryText() {
    }

    public static String readFailed(String cause) {
        return "读取历史失败：" + cause;
    }

    public static String title() {
        return "历史对话";
    }

    public static String empty() {
        return "还没有历史对话";
    }

    public static String busySwitch() {
        return "正在生成回复，稍后再切对话";
    }

    public static String switched(int no) {
        return "已切换到对话 " + no;
    }
}