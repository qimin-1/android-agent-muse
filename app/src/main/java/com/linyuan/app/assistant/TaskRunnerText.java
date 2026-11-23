package com.linyuan.app.assistant;

/**
 * 定时任务执行器的日志、会话回写头、通知渠道与失败文案（r563 收口）。
 *
 * <p>「任务 N …」六条运行日志、连续失败自动停用、判定失败/通知失败、
 * 会话里的「⏰ 【定时任务】」头与通知渠道名都在这里；改字只改一处。
 */
public final class TaskRunnerText {

    private TaskRunnerText() {
    }

    public static String runFailed(Object error) {
        return "任务执行异常: " + error;
    }

    public static String recentlyRanSkipped(long taskId) {
        return "任务 " + taskId + " 刚跑过，跳过";
    }

    public static String assistantMissing(long taskId) {
        return "任务 " + taskId + " 主助手不在，拉起它";
    }

    public static String assistantUnavailable() {
        return "主助手起不来（后台拉 Activity 被拦），这一轮没跑";
    }

    public static String fullToolsRun(long taskId, int toolCount, long conversationId) {
        return "任务 " + taskId + " 走主助手完整工具集（" + toolCount + " 个工具）→ 写回会话 " + conversationId;
    }

    public static String emptyReply(long taskId) {
        return "任务 " + taskId + " 没有产出内容";
    }

    public static String autoDisabled(long taskId) {
        return "任务 " + taskId + " 连续失败，已自动停用";
    }

    public static String replyHead(String title) {
        return "⏰ 【定时任务】" + (title == null || title.isEmpty() ? "" : title + "：");
    }

    public static String judgeFailed(Object error) {
        return "判定失败，默认通知: " + error;
    }

    public static String channelName() {
        return "定时任务";
    }

    public static String channelDescription() {
        return "定时任务执行结果";
    }

    public static String doneFallbackTitle() {
        return "定时任务完成";
    }

    public static String notifyFailed(Object error) {
        return "通知失败: " + error;
    }

    public static String alarmTriggered(long taskId) {
        return "定时任务触发 id=" + taskId;
    }

    public static String foregroundFallback(String message) {
        return "startForegroundService 失败，退回 goAsync: " + message;
    }

    public static String execFailed(String message) {
        return "执行失败: " + message;
    }
}