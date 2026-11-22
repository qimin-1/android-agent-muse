package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 后台运行提示文案的行为测试。 */
public class BackgroundRunTextTest {

    @Test
    public void wakeLockAcquiredIsExact() {
        assertEquals("已申请唤醒锁（熄屏/退后台时主对话继续生成）", BackgroundRunText.wakeLockAcquired());
    }

    @Test
    public void wakeLockFailedKeepsMessage() {
        assertEquals("申请唤醒锁失败: boom", BackgroundRunText.wakeLockFailed("boom"));
    }

    @Test
    public void wakeLockFailedKeepsNullAsText() {
        assertEquals("申请唤醒锁失败: null", BackgroundRunText.wakeLockFailed(null));
    }

    @Test
    public void wakeLockReleasedIsExact() {
        assertEquals("已释放唤醒锁", BackgroundRunText.wakeLockReleased());
    }

    @Test
    public void taskDroppedKeepsMessage() {
        assertEquals("后台任务在 Activity 销毁后到达，已丢弃: boom",
                BackgroundRunText.taskDropped("boom"));
    }

    @Test
    public void taskDroppedKeepsNullAsText() {
        assertEquals("后台任务在 Activity 销毁后到达，已丢弃: null",
                BackgroundRunText.taskDropped(null));
    }

    @Test
    public void prewarmDoneFormatsMillis() {
        assertEquals("模型预热完成 42ms", BackgroundRunText.prewarmDone(42L));
    }

    @Test
    public void prewarmFailedKeepsError() {
        assertEquals("模型预热失败（不影响功能，届时再加载）: java.lang.IllegalStateException: boom",
                BackgroundRunText.prewarmFailed(new IllegalStateException("boom")));
    }
}