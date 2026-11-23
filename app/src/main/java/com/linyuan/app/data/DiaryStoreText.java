package com.linyuan.app.data;

/**
 * 日记仓库（DiaryStore）的默认标题与四条日志（r602 收口）。
 */
public final class DiaryStoreText {

    private DiaryStoreText() {
    }

    public static String untitled() {
        return "未命名日记";
    }

    public static String listFailed(String message) {
        return "列日记失败: " + message;
    }

    public static String saveFailed(String message) {
        return "写日记失败: " + message;
    }

    public static String appendFailed(String message) {
        return "追加日记失败: " + message;
    }

    public static String deleteFailed(String message) {
        return "删日记失败: " + message;
    }
}