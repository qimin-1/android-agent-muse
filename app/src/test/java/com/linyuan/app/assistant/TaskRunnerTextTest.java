package com.linyuan.app.assistant;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r563：锁定定时任务执行器的运行日志、回写头与通知文案。 */
public class TaskRunnerTextTest {

    @Test
    public void runLogs() {
        assertEquals("任务执行异常: boom", TaskRunnerText.runFailed("boom"));
        assertEquals("任务 7 刚跑过，跳过", TaskRunnerText.recentlyRanSkipped(7));
        assertEquals("任务 7 主助手不在，拉起它", TaskRunnerText.assistantMissing(7));
        assertEquals("任务 7 没有产出内容", TaskRunnerText.emptyReply(7));
        assertEquals("任务 7 连续失败，已自动停用", TaskRunnerText.autoDisabled(7));
    }

    @Test
    public void assistantFallbacks() {
        assertEquals("主助手起不来（后台拉 Activity 被拦），这一轮没跑",
                TaskRunnerText.assistantUnavailable());
        assertEquals("任务 9 走主助手完整工具集（12 个工具）→ 写回会话 34",
                TaskRunnerText.fullToolsRun(9, 12, 34));
    }

    @Test
    public void replyHead() {
        assertEquals("⏰ 【定时任务】早报：", TaskRunnerText.replyHead("早报"));
        assertEquals("⏰ 【定时任务】", TaskRunnerText.replyHead(""));
        assertEquals("⏰ 【定时任务】", TaskRunnerText.replyHead(null));
    }

    @Test
    public void failureLogs() {
        assertEquals("判定失败，默认通知: nope", TaskRunnerText.judgeFailed("nope"));
        assertEquals("通知失败: denied", TaskRunnerText.notifyFailed("denied"));
    }

    @Test
    public void notificationChannel() {
        assertEquals("定时任务", TaskRunnerText.channelName());
        assertEquals("定时任务执行结果", TaskRunnerText.channelDescription());
        assertEquals("定时任务完成", TaskRunnerText.doneFallbackTitle());
    }

    @Test
    public void alarmReceiverLogs() {
        assertEquals("定时任务触发 id=42", TaskRunnerText.alarmTriggered(42));
        assertEquals("startForegroundService 失败，退回 goAsync: boom",
                TaskRunnerText.foregroundFallback("boom"));
        assertEquals("执行失败: boom", TaskRunnerText.execFailed("boom"));
    }
}