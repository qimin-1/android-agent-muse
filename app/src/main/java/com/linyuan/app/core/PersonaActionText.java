package com.linyuan.app.core;

/** 人格蒸馏与档案入口的用户提示。 */
public final class PersonaActionText {

    private PersonaActionText() { }

    public static String distilling() {
        return "正在蒸馏中…";
    }

    public static String start() {
        return "开始蒸馏（分析你的所有对话）…";
    }

    public static String tooFew() {
        return "对话太少（少于 5 条），暂时无法判断你是什么样的人";
    }

    public static String done(int privateCount, int groupCount) {
        return "蒸馏完成（分析了 " + privateCount + " 条单聊 + " + groupCount + " 条群聊）";
    }

    public static String failed(String err) {
        return "蒸馏失败：" + err;
    }

    public static String noProfilePrompt() {
        return "还没有人格档案，先点「立即蒸馏」";
    }

    public static String profileTitle() {
        return "我的人格档案（四层结构）";
    }

    public static String copyAllButton() {
        return "复制全文";
    }

    public static String copiedToClipboard() {
        return "已复制到剪贴板";
    }

    public static String noProfile() {
        return "还没有档案";
    }

    public static String profileCleared() {
        return "档案已清除";
    }

    public static String autoDistill(boolean enabled) {
        return enabled ? "已开启自动蒸馏" : "已关闭自动蒸馏";
    }
}