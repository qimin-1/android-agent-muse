package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r595：锁定定时任务服务的日志前缀与通知文案。 */
public class TaskRunnerTextTest {

    @Test
    public void wakeLockLogs() {
        assertEquals("已申请唤醒锁（熄屏也把任务跑完）", TaskRunnerText.wakeLockHeld());
        assertEquals("申请唤醒锁失败: boom", TaskRunnerText.wakeLockFailed() + "boom");
    }

    @Test
    public void foregroundAndTaskFailures() {
        assertEquals("startForeground 失败，直接执行: boom", TaskRunnerText.foregroundFailed() + "boom");
        assertEquals("任务 42 执行失败: boom", TaskRunnerText.taskFailed(42) + "boom");
        assertTrue(TaskRunnerText.taskFailed(7).contains("7"));
    }

    @Test
    public void channelTexts() {
        assertEquals("定时任务执行中", TaskRunnerText.channelName());
        assertEquals("定时任务运行期间的临时通知，跑完自动消失", TaskRunnerText.channelDescription());
    }

    @Test
    public void notificationTexts() {
        assertEquals("正在执行定时任务", TaskRunnerText.notificationTitle());
        assertEquals("跑完会自动结束", TaskRunnerText.notificationText());
    }
}