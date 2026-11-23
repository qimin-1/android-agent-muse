package com.linyuan.app.data;

/**
 * 网页收藏库（WebLinkStore）的默认标题与读写日志（r601 收口）。
 */
public final class WebLinkStoreText {

    private WebLinkStoreText() {
    }

    public static String untitled() {
        return "未命名网页";
    }

    public static String listFailed(String message) {
        return "列网页失败: " + message;
    }

    public static String saveFailed(String message) {
        return "存网页失败: " + message;
    }

    public static String updateFailed(String message) {
        return "改网页失败: " + message;
    }

    public static String deleteFailed(String message) {
        return "删网页失败: " + message;
    }
}