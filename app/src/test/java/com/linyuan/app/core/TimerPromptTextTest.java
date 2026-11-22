package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Behavior tests for the fixed self-scheduling prompt header. */
public class TimerPromptTextTest {

    @Test
    public void headerStartsAndEndsWithNewlines() {
        String text = TimerPromptText.header();
        assertTrue(text.startsWith("\n【定时激活】"));
        assertTrue(text.endsWith("\n"));
    }

    @Test
    public void headerExplainsBothScheduleFormsAndTheRange() {
        String text = TimerPromptText.header();
        assertTrue(text.contains("schedule_self"));
        assertTrue(text.contains("delay_minutes"));
        assertTrue(text.contains("5 到 21600＝15 天"));
        assertTrue(text.contains("date（YYYY-MM-DD）"));
        assertTrue(text.contains("time（HH:mm）"));
    }

    @Test
    public void headerExplainsOneShotAndFollowUp() {
        String text = TimerPromptText.header();
        assertTrue(text.contains("**每次排的时间只响一次**"));
        assertTrue(text.contains("再排下一次"));
        assertTrue(text.contains("不是定一个死循环"));
    }

    @Test
    public void headerExplainsListRemoveAndUserOwnedTimers() {
        String text = TimerPromptText.header();
        assertTrue(text.contains("list / remove"));
        assertTrue(text.contains("**用户手动设的那些周期时间点不属于你**"));
    }

    @Test
    public void headerIsStableAcrossCalls() {
        assertEquals(TimerPromptText.header(), TimerPromptText.header());
    }
}