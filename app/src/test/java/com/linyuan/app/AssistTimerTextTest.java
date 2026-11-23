package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r597：锁定主助手定时激活服务的日志与通知文案。 */
public class AssistTimerTextTest {

    @Test
    public void failureLogs() {
        assertEquals("申请唤醒锁失败: boom", AssistTimerText.wakeFailed() + "boom");
        assertEquals("startForeground 失败，直接跑: boom", AssistTimerText.foregroundFailed() + "boom");
        assertEquals("定时激活执行失败: boom", AssistTimerText.runFailed() + "boom");
    }

    @Test
    public void channelTexts() {
        assertEquals("主助手定时激活", AssistTimerText.channelName());
        assertEquals("定时激活主助手期间的临时通知，跑完自动消失", AssistTimerText.channelDescription());
    }

    @Test
    public void notificationTexts() {
        assertEquals("正在激活主助手", AssistTimerText.notificationTitle());
        assertEquals("它正在自己处理这一步，跑完会自动结束", AssistTimerText.notificationText());
    }

    @Test
    public void failurePrefixesEndWithSeparator() {
        assertTrue(AssistTimerText.wakeFailed().endsWith(": "));
        assertTrue(AssistTimerText.runFailed().endsWith(": "));
    }

    @Test
    public void scheduleLogs() {
        assertEquals("没有待触发的定时激活，闹钟已撤", AssistTimerText.noPendingAlarm());
        assertEquals("下次定时激活：2026-11-24 10:00 起 5 分钟后",
                AssistTimerText.nextAt("2026-11-24 10:00", 5));
        assertEquals("排定时激活失败: boom", AssistTimerText.scheduleFailed("boom"));
        assertEquals("定时激活到点", AssistTimerText.receiverFired());
        assertEquals("起前台服务失败，退回 goAsync: boom",
                AssistTimerText.foregroundFallback("boom"));
        assertEquals("执行失败: boom", AssistTimerText.execFailed("boom"));
    }
}