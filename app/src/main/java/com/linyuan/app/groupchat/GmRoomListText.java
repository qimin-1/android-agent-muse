package com.linyuan.app.groupchat;

/**
 * 群聊列表页的顶栏、入口按钮、空态、房间卡副标题与操作行文案（r558 收口）。
 *
 * <p>成员/消息/提问/消耗四段副标题、四种讨论状态、引用与反馈的未读角标、
 * 删除后三个操作按钮（删除复用 GmShellText）都在这里；改字只改一处。
 */
public final class GmRoomListText {

    private GmRoomListText() {
    }

    public static String pageStep() {
        return "群聊列表";
    }

    public static String pageTitle() {
        return "群聊";
    }

    public static String newRoomButton() {
        return "＋ 空白群聊";
    }

    public static String templateButton() {
        return "📋 模板";
    }

    public static String basicInfoButton() {
        return "📌 基础信息";
    }

    public static String emptyList() {
        return "还没有群聊。";
    }

    public static String roomFallback() {
        return "群聊";
    }

    public static String subMembers(int count) {
        return "👥 " + count + " 位成员";
    }

    public static String subMessages(int count) {
        return "💬 " + count + " 条消息";
    }

    public static String subSeparator() {
        return " · ";
    }

    public static String subQuestions(int count) {
        return "❓ 提问 " + count;
    }

    public static String subTokens(String formatted) {
        return "🔥 消耗 " + formatted;
    }

    public static String statusDelivered() {
        return "已交付";
    }

    public static String statusNeedAnswer() {
        return "需提问...";
    }

    public static String statusAllSubmitted() {
        return "已确认...";
    }

    public static String statusDiscussing() {
        return "讨论中...";
    }

    public static String citeButton(int unread) {
        return unread > 0 ? "📎 引用 " + unread : "📎 引用";
    }

    public static String feedbackButton(int unread) {
        return unread > 0 ? "💬 反馈 " + unread : "💬 反馈";
    }

    public static String duplicateButton() {
        return "复制";
    }

    public static String enterButton() {
        return "进入";
    }
}