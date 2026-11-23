package com.linyuan.app.data;

/**
 * 数据库（AppDatabase）的版本降级与建表日志（r602 收口）。
 */
public final class AppDatabaseText {

    private AppDatabaseText() {
    }

    public static String downgrade(int oldVersion, int newVersion) {
        return "库版本降级 " + oldVersion + " → " + newVersion + "：放行（旧代码忽略多余的表/列）";
    }

    public static String ensurePendingQuestionsFailed(String message) {
        return "ensureGmPendingQuestionsTable 失败: " + message;
    }

    public static String ensureFeedbackFailed(String message) {
        return "ensureGmFeedbackTable 失败: " + message;
    }

    public static String ensureAdminFailed(String message) {
        return "ensureAdminTables 失败: " + message;
    }
}