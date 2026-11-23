package com.linyuan.app.groupchat;

/**
 * 群聊房间页的控件文案（r591 收口）：导出/上传/拍照/全屏编辑、输入提示、
 * 「加载更早」计数行、标题兜底与终稿兜底。
 */
public final class GmRoomPagePanelText {

    private GmRoomPagePanelText() {
    }

    public static String exportButton() {
        return "📄 导出";
    }

    public static String inputHint() {
        return "说点什么，让群里的 AI 讨论…";
    }

    public static String attachDoc() {
        return "上传文件";
    }

    public static String attachImage() {
        return "拍照/图片";
    }

    public static String expand() {
        return "全屏编辑";
    }

    public static String loadEarlier(int remaining) {
        return "⬆ 加载更早的消息（还有 " + remaining + " 条）";
    }

    public static String fallbackTitle() {
        return "群聊";
    }

    public static String planFallbackTitle() {
        return "实施方案";
    }
}