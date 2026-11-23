package com.linyuan.app.data;

/**
 * 感知树仓库（PerceptionTreeStore）的读写日志（r601 收口）。
 */
public final class PerceptionTreeStoreText {

    private PerceptionTreeStoreText() {
    }

    public static String nodeWriteFailed(String message) {
        return "写感知树节点失败: " + message;
    }

    public static String readFailed(String message) {
        return "读感知树失败: " + message;
    }

    public static String updateFailed(String message) {
        return "改感知树失败: " + message;
    }

    public static String archiveWriteFailed(String message) {
        return "写感知树归档失败: " + message;
    }

    public static String archiveReadFailed(String message) {
        return "读感知树归档失败: " + message;
    }
}