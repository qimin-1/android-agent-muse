package com.linyuan.app.data;

/**
 * 用户文档库（UserDocStore）的读写日志（r601 收口）。
 */
public final class UserDocStoreText {

    private UserDocStoreText() {
    }

    public static String getFailed(String message) {
        return "getUserDoc 失败: " + message;
    }

    public static String listFailed(String message) {
        return "listUserDocs 失败: " + message;
    }

    public static String contentChunkFailed(long off, String message) {
        return "getUserDocContent 分块读取失败 off=" + off + ": " + message;
    }

    public static String deleteFailed(String message) {
        return "deleteUserDoc 失败: " + message;
    }

    public static String updateFailed(String message) {
        return "updateUserDoc 失败: " + message;
    }

    public static String findByTitleFailed(String message) {
        return "findUserDocsByTitle 失败: " + message;
    }
}