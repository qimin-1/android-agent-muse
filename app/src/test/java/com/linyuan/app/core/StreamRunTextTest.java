package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 流式失败/限流文案的行为测试。 */
public class StreamRunTextTest {

    @Test
    public void requestFailedKeepsError() {
        assertEquals("对话请求失败: boom", StreamRunText.requestFailed("boom"));
    }

    @Test
    public void requestFailedKeepsNullAsText() {
        assertEquals("对话请求失败: null", StreamRunText.requestFailed(null));
    }

    @Test
    public void pausedDiscardIsExact() {
        assertEquals("用户暂停 → 丢弃这次请求，按暂停处理", StreamRunText.pausedDiscard());
    }

    @Test
    public void rateLimitedRetryKeepsMessage() {
        assertEquals("流式被限流，3 秒后重试一次: slow",
                StreamRunText.rateLimitedRetry("slow"));
    }

    @Test
    public void rateLimitedRetryKeepsEmptyAsIs() {
        assertEquals("流式被限流，3 秒后重试一次: ", StreamRunText.rateLimitedRetry(""));
    }

    @Test
    public void pausedDuringRateLimitIsExact() {
        assertEquals("限流等待期间用户已暂停，不再重试", StreamRunText.pausedDuringRateLimit());
    }

    @Test
    public void retryDowngradedKeepsMessage() {
        assertEquals("重试仍失败，降级非流式: boom", StreamRunText.retryDowngraded("boom"));
    }

    @Test
    public void retryDowngradedKeepsNullAsText() {
        assertEquals("重试仍失败，降级非流式: null", StreamRunText.retryDowngraded(null));
    }

    @Test
    public void continueNoticeIncludesRound() {
        assertEquals("上一段被上游掐断了，正在接着写…（第 1 次）",
                StreamRunText.continueNotice(1));
        assertEquals("上一段被上游掐断了，正在接着写…（第 3 次）",
                StreamRunText.continueNotice(3));
    }
}