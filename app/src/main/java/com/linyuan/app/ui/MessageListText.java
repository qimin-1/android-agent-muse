package com.linyuan.app.ui;

/**
 * 消息列表的空对话提示与「展开更早」按钮（r603 收口）。
 *
 * <p>未知模型名复用 {@link com.linyuan.app.core.ModelLabel#unknownModel()}。
 */
public final class MessageListText {

    private MessageListText() {
    }

    public static String newChat() {
        return "新对话已开启";
    }

    public static String expandEarlier(int count) {
        return "↑ 展开更早的消息（还有 " + count + " 条）";
    }
}