package com.linyuan.app.data;

/**
 * 点击脚本仓库（TapScriptStore）的两条失败日志（r605 收口）。
 */
public final class TapScriptStoreText {

    private TapScriptStoreText() {
    }

    public static String insertFailed(String message) {
        return "insertTapScript 失败: " + message;
    }

    public static String listFailed(String message) {
        return "listTapScripts 失败: " + message;
    }
}