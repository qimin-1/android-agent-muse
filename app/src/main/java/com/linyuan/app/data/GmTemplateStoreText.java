package com.linyuan.app.data;

/**
 * 群聊自定义模板建表（GmTemplateStore）的失败日志（r605 收口）。
 */
public final class GmTemplateStoreText {

    private GmTemplateStoreText() {
    }

    public static String ensureTableFailed(String message) {
        return "ensureCustomTemplateTable 失败: " + message;
    }
}