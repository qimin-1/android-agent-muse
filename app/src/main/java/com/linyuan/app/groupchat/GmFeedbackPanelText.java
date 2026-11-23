package com.linyuan.app.groupchat;

/**
 * 「角色反馈」面板的文案（r596 收口）：带未读数的标题、空态、成员兜底、
 * 复制按钮与复制回执。标题里的「群聊」复用房间页兜底标题。
 */
public final class GmFeedbackPanelText {

    private GmFeedbackPanelText() {
    }

    public static String title(String roomTitle, int unread) {
        return "💬 角色反馈 · " + (roomTitle == null ? GmRoomPagePanelText.fallbackTitle() : roomTitle)
                + (unread > 0 ? "（" + unread + " 条未读）" : "");
    }

    public static String empty() {
        return "还没有反馈。";
    }

    public static String memberFallback() {
        return "成员";
    }

    public static String copyButton() {
        return "复制";
    }

    public static String copied() {
        return "已复制";
    }
}