package com.linyuan.app.chat;

/**
 * 发送链路的读取状态、兜底名与两条附件日志（r598 收口）。
 *
 * <p>「【文档：」「请看这些附件」「文档过长已截断」是写给模型的协议/提示词，不在此处。
 */
public final class ChatSendText {

    private ChatSendText() {
    }

    public static String readingDoc() {
        return "正在读取文档…";
    }

    public static String readDocFailed() {
        return "文档读取失败";
    }

    public static String readDocFailed(String cause) {
        return "文档读取失败：" + cause;
    }

    public static String imageFallback() {
        return "图片";
    }

    public static String docFallback() {
        return "文档";
    }

    public static String attachmentFallback() {
        return "附件";
    }

    public static String docReadLog() {
        return "文档读取失败: ";
    }

    public static String imageReadLog() {
        return "图片读取失败: ";
    }
}