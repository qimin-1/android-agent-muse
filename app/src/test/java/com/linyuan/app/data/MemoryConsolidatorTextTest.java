package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r565：锁定记忆整理器的运行日志、失败提示与协议标记。 */
public class MemoryConsolidatorTextTest {

    @Test
    public void queueLogs() {
        assertEquals("记一次活动，将在 30 秒空闲后整理对话 12",
                MemoryConsolidatorText.activityLogged(30, 12));
        assertEquals("自动重试扫描：入队 3 个未整理对话", MemoryConsolidatorText.retryQueued(3));
    }

    @Test
    public void perConversationLogs() {
        assertEquals("整理对话 12 失败：boom", MemoryConsolidatorText.consolidateFailed(12, "boom"));
        assertEquals("对话 12 整理异常：boom", MemoryConsolidatorText.consolidateException(12, "boom"));
        assertEquals("对话 12 整理完成：8 条消息 → 新增 2、更新 1、实体 3",
                MemoryConsolidatorText.consolidateDone(12, 8, 2, 1, 3));
    }

    @Test
    public void failureMessages() {
        assertEquals("对话 12 整理失败（保持未处理，下次重扫）：timeout",
                MemoryConsolidatorText.failureKept(12, "timeout"));
        assertEquals("对话 12 整理失败：timeout", MemoryConsolidatorText.failureRemembered(12, "timeout"));
        assertEquals("执行 add 失败：bad", MemoryConsolidatorText.opFailed("add", "bad"));
        assertEquals("写实体失败：bad", MemoryConsolidatorText.entityWriteFailed("bad"));
    }

    @Test
    public void importantCategory() {
        assertEquals("重要", MemoryConsolidatorText.importantCategory());
    }

    @Test
    public void callSummaryPrefix() {
        assertEquals("📞 本次通话", MemoryConsolidatorText.callSummaryPrefix());
        assertEquals(true, "📞 本次通话 1分20秒".startsWith(MemoryConsolidatorText.callSummaryPrefix()));
    }
}