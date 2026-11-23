package com.linyuan.app.data;

/**
 * 浏览器登录记录仓库（WebLoginStore）的四条日志（r602 收口）。
 */
public final class WebLoginStoreText {

    private WebLoginStoreText() {
    }

    public static String readFailed(String message) {
        return "读登录记录失败: " + message;
    }

    public static String listFailed(String message) {
        return "列登录记录失败: " + message;
    }

    public static String saveFailed(String message) {
        return "存登录记录失败: " + message;
    }

    public static String deleteFailed(String message) {
        return "删登录记录失败: " + message;
    }
}