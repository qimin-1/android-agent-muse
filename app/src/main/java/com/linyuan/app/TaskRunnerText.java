package com.linyuan.app;

/**
 * 定时任务前台服务的日志、失败与通知文案（r595 收口）。
 *
 * <p>日志前缀以「: 」结尾，调用方直接拼异常消息或对象。
 */
public final class TaskRunnerText {

    private TaskRunnerText() {
    }

    public static String wakeLockHeld() {
        return "已申请唤醒锁（熄屏也把任务跑完）";
    }

    public static String wakeLockFailed() {
        return "申请唤醒锁失败: ";
    }

    public static String foregroundFailed() {
        return "startForeground 失败，直接执行: ";
    }

    public static String taskFailed(long taskId) {
        return "任务 " + taskId + " 执行失败: ";
    }

    public static String channelName() {
        return "定时任务执行中";
    }

    public static String channelDescription() {
        return "定时任务运行期间的临时通知，跑完自动消失";
    }

    public static String notificationTitle() {
        return "正在执行定时任务";
    }

    public static String notificationText() {
        return "跑完会自动结束";
    }
}