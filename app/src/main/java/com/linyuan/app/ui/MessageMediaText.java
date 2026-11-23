package com.linyuan.app.ui;

/**
 * 消息气泡里图片/文档折叠按钮的文案（r598 收口）：查看/收起图片、文档标题带字数、
 * 展开态标题。
 */
public final class MessageMediaText {

    private MessageMediaText() {
    }

    public static String imageView() {
        return "📷 查看图片";
    }

    public static String imageCollapse() {
        return "📷 收起图片";
    }

    public static String docTitle(String title, int chars) {
        return "📄 " + title + "（" + chars + " 字）";
    }

    public static String docCollapsed(String title) {
        return "📄 " + title + "（收起）";
    }
}