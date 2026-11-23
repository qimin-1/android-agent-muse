package com.linyuan.app.core;

/**
 * 定时任务闹钟调度（TaskScheduler）的三条日志（r602 收口）。
 */
public final class TaskSchedulerText {

    private TaskSchedulerText() {
    }

    public static String scheduleFailed(String message) {
        return "排闹钟失败: " + message;
    }

    public static String rescheduled(int tasks) {
        return "已重排 " + tasks + " 个定时任务";
    }

    public static String rescheduleFailed(String message) {
        return "重排失败: " + message;
    }

    public static String received(String action) {
        return "收到 " + action + "，重排定时任务";
    }
}