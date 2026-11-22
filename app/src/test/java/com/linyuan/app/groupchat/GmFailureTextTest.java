package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 失败提示与异常摘要文案的行为测试。 */
public class GmFailureTextTest {

    @Test
    public void systemNoticePrefixesRoleAndReason() {
        assertEquals("⚠️ 小明 请求失败：HTTP 429",
                GmFailureText.systemNotice("小明", "HTTP 429"));
    }

    @Test
    public void systemNoticeKeepsReasonVerbatim() {
        assertEquals("⚠️ 甲 请求失败：第一行\n第二行",
                GmFailureText.systemNotice("甲", "第一行\n第二行"));
        assertEquals("⚠️ 乙 请求失败：",
                GmFailureText.systemNotice("乙", ""));
    }

    @Test
    public void rateLimitedWithAutoRetrySaysWillRetry() {
        assertEquals("请求失败（限流，冷却 30s），第 1 次失败，将自动重试",
                GmFailureText.anomalySummary(true, 30, 0, true));
    }

    @Test
    public void rateLimitedWithoutAutoRetryHandsOverToAdmin() {
        assertEquals("请求失败（限流，冷却 60s），第 2 次失败，自动重试已用完，转管理员",
                GmFailureText.anomalySummary(true, 60, 1, false));
    }

    @Test
    public void plainFailureWithAutoRetrySaysNonRateLimited() {
        assertEquals("请求失败（非限流），第 3 次失败，将自动重试",
                GmFailureText.anomalySummary(false, 0, 2, true));
    }

    @Test
    public void plainFailureWithoutAutoRetryHandsOverToAdmin() {
        assertEquals("请求失败（非限流），第 4 次失败，自动重试已用完，转管理员",
                GmFailureText.anomalySummary(false, 0, 3, false));
    }

    @Test
    public void cooldownIsOnlyShownWhenRateLimited() {
        assertEquals("请求失败（非限流），第 1 次失败，将自动重试",
                GmFailureText.anomalySummary(false, 15, 0, true));
    }

    @Test
    public void retryCountZeroIsReportedAsFirstFailure() {
        assertEquals("请求失败（非限流），第 1 次失败，自动重试已用完，转管理员",
                GmFailureText.anomalySummary(false, 0, 0, false));
    }
}