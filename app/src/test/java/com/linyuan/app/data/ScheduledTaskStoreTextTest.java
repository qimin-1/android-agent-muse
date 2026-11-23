package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r605：锁定定时任务运行回写的失败日志。 */
public class ScheduledTaskStoreTextTest {

    @Test
    public void markRunFailureCarriesCause() {
        assertEquals("markScheduledTaskRun 失败: boom",
                ScheduledTaskStoreText.markRunFailed("boom"));
    }
}