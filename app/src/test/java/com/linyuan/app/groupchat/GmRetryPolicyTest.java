package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 请求失败后的重试判定：限流冷却、普通失败等待、重试用尽后交管理员。 */
public class GmRetryPolicyTest {

    @Test
    public void rateLimitedRetriesUpToAutoCap() {
        GmRetryPolicy.Decision d0 = GmRetryPolicy.decide(0, "429 约 20 秒后再试", "甲");
        assertTrue(d0.rateLimited);
        assertTrue(d0.canAutoRetry);
        assertEquals(20, d0.cooldownSec);
        assertEquals(20 * 1000L + 5000L, d0.waitMs);

        assertTrue(GmRetryPolicy.decide(2, "约 20 秒后再试", "甲").canAutoRetry);

        GmRetryPolicy.Decision last = GmRetryPolicy.decide(3, "约 20 秒后再试", "甲");
        assertFalse(last.canAutoRetry);
        assertEquals(0L, last.waitMs);
        assertTrue(last.tip.contains("自动重试已用完"));
    }

    @Test
    public void plainFailureUsesFixedWaitAndLowerCap() {
        GmRetryPolicy.Decision d = GmRetryPolicy.decide(0, "HTTP 500 boom", "乙");
        assertFalse(d.rateLimited);
        assertTrue(d.canAutoRetry);
        assertEquals(GmRetryPolicy.PLAIN_RETRY_WAIT_MS, d.waitMs);
        assertTrue(d.tip.contains("30秒"));

        assertTrue(GmRetryPolicy.decide(1, "HTTP 500 boom", "乙").canAutoRetry);

        GmRetryPolicy.Decision used = GmRetryPolicy.decide(2, "HTTP 500 boom", "乙");
        assertFalse(used.canAutoRetry);
        assertEquals(0L, used.waitMs);
        assertTrue(used.tip.contains("乙"));
    }

    @Test
    public void cooldownMarkerWinsOverErrorText() {
        assertEquals(42, GmRetryPolicy.parseCooldownFromError("@@CD:42 上游限流"));
        assertEquals(42, GmRetryPolicy.parseCooldownFromError("@@CD:42"));
        assertEquals("上游限流", GmRetryPolicy.stripCooldownMarker("@@CD:42 上游限流"));
        assertEquals("", GmRetryPolicy.stripCooldownMarker(null));
        assertEquals(0, GmRetryPolicy.parseCooldownFromError(null));
        assertEquals(0, GmRetryPolicy.parseCooldownFromError("没有冷却信息"));
    }

    @Test
    public void durationFormattingCoversAllRanges() {
        assertEquals("0秒", GmRetryPolicy.fmtDuration(0));
        assertEquals("0秒", GmRetryPolicy.fmtDuration(-5));
        assertEquals("45秒", GmRetryPolicy.fmtDuration(45));
        assertEquals("2分", GmRetryPolicy.fmtDuration(120));
        assertEquals("2分30秒", GmRetryPolicy.fmtDuration(150));
        assertEquals("1小时", GmRetryPolicy.fmtDuration(3600));
        assertEquals("1小时5分", GmRetryPolicy.fmtDuration(3900));
    }

    @Test
    public void missingNameFallsBackToGenericWording() {
        GmRetryPolicy.Decision d = GmRetryPolicy.decide(0, "boom", null);
        assertTrue(d.tip.contains("该角色"));
        GmRetryPolicy.Decision exhausted = GmRetryPolicy.decide(5, "boom", "");
        assertTrue(exhausted.tip.contains("该角色"));
        assertFalse(exhausted.canAutoRetry);
    }
}
