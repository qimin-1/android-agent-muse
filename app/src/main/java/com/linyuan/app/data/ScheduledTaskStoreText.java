package com.linyuan.app.data;

/**
 * 定时任务运行回写（ScheduledTaskStore）的失败日志（r605 收口）。
 */
public final class ScheduledTaskStoreText {

    private ScheduledTaskStoreText() {
    }

    public static String markRunFailed(String message) {
        return "markScheduledTaskRun 失败: " + message;
    }
}