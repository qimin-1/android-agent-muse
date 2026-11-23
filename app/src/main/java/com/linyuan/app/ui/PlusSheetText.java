package com.linyuan.app.ui;

/**
 * 输入框「＋」两个面板共用的入口名（r583 收口）：十格网格、三段对话按钮、
 * 用量/历史变体、工具轮数一行与两三条提示。
 *
 * <p>两个面板共用「拍照/相册/文件/新建对话/历史对话」这套词；带图标的形式单独给方法，
 * 免得在 AsstPlusSheet 里手工拼 emoji 前缀。
 */
public final class PlusSheetText {

    private PlusSheetText() {
    }

    public static String photo() {
        return "拍照";
    }

    public static String album() {
        return "相册";
    }

    public static String file() {
        return "文件";
    }

    public static String newConversation() {
        return "新建对话";
    }

    public static String history() {
        return "历史对话";
    }

    public static String tokenUsage() {
        return "上下文用量";
    }

    public static String perceptionTree() {
        return "感知树";
    }

    public static String gallery() {
        return "画廊";
    }

    public static String scheduledTasks() {
        return "定时任务";
    }

    public static String provider() {
        return "服务商";
    }

    public static String connectPc() {
        return "💻 连电脑";
    }

    public static String newConversationIcon() {
        return "＋ " + newConversation();
    }

    public static String historyIcon() {
        return "🕘 " + history();
    }

    public static String historyWithCount(int count) {
        return historyIcon() + "（" + count + "）";
    }

    public static String usageIcon() {
        return "📊 用量";
    }

    public static String busyHint() {
        return "正在生成回复，稍后再开新对话";
    }

    public static String asstHub() {
        return "主助手";
    }

    public static String toolIterLabel() {
        return "工具轮数";
    }

    public static String numberRequired() {
        return "填个数字";
    }

    public static String toolIterSaved(int value) {
        return "工具轮数已设为 " + value + "（主对话、助手、定时激活、子智能体都按这个来）";
    }
}