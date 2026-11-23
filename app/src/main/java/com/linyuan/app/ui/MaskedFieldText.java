package com.linyuan.app.ui;

/**
 * 密码框眼睛、粘贴按钮与选择菜单的文案（r592 收口）：显示/隐藏、剪贴板空、
 * 粘贴字符数、复制/粘贴/全选三项与两条回执。
 */
public final class MaskedFieldText {

    private MaskedFieldText() {
    }

    public static String toggleVisibility() {
        return "显示/隐藏密钥";
    }

    public static String clipboardEmpty() {
        return "剪贴板是空的";
    }

    public static String pasted(int chars) {
        return "已粘贴 " + chars + " 个字符";
    }

    public static String paste() {
        return "粘贴";
    }

    public static String pasteDescription() {
        return "粘贴剪贴板内容";
    }

    public static String copy() {
        return "复制";
    }

    public static String selectAll() {
        return "全选";
    }

    public static String copiedAll() {
        return "已复制完整内容";
    }
}