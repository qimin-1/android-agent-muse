package com.linyuan.app.ui;

/**
 * 「已记住的登录账号」弹窗文案（r592 收口）：标题、说明、空态、用户名兜底、
 * 使用次数、删除确认与回执。
 */
public final class SavedLoginsText {

    private SavedLoginsText() {
    }

    public static String title() {
        return "🔑 已记住的登录账号";
    }

    public static String subtitle() {
        return "密码用本机密钥加密保存，不上传、不进备份文件。";
    }

    public static String empty() {
        return "还没有。在网页里登录一次就会自动记住。";
    }

    public static String unknownUser() {
        return "(没记用户名)";
    }

    public static String usedCount(int count) {
        return " · 用过 " + count + " 次";
    }

    public static String deleteTitle() {
        return "忘掉这个网站的登录账号？";
    }

    public static String deleteBody(String host) {
        return host + "\n\n删掉之后，这个网站下次就要重新输一次密码。";
    }

    public static String deleted(String host) {
        return "已删除 " + host + " 的登录账号";
    }
}