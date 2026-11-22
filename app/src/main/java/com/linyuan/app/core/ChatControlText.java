package com.linyuan.app.core;

/** 新对话、停止生成与编辑重发的用户提示。 */
public final class ChatControlText {

    private ChatControlText() { }

    public static String stoppedGenerating() {
        return "已暂停生成";
    }

    public static String busyNewChat() {
        return "正在生成回复，请稍后再开新对话";
    }

    public static String newChatStatus() {
        return "新对话";
    }

    public static String newChatStarted() {
        return "已开启新对话";
    }

    public static String busyEdit() {
        return "正在生成回复，请先停止再编辑";
    }

    public static String deleteOldFailed(String message) {
        return "删除旧消息失败：" + message;
    }
}