package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r602：锁定定时任务调度的三条日志。 */
public class TaskSchedulerTextTest {

    @Test
    public void scheduleFailureCarriesCause() {
        assertEquals("排闹钟失败: boom", TaskSchedulerText.scheduleFailed("boom"));
        assertEquals("重排失败: boom", TaskSchedulerText.rescheduleFailed("boom"));
    }

    @Test
    public void rescheduledCarriesCount() {
        assertEquals("已重排 3 个定时任务", TaskSchedulerText.rescheduled(3));
    }

    @Test
    public void bootRestartLogCarriesAction() {
        assertEquals("收到 android.intent.action.BOOT_COMPLETED，重排定时任务",
                TaskSchedulerText.received("android.intent.action.BOOT_COMPLETED"));
    }
}