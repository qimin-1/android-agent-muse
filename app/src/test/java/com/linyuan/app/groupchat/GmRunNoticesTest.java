package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.core.DurationText;

import org.junit.Test;

/** 群聊运行期通知文案的行为测试。 */
public class GmRunNoticesTest {

    @Test
    public void orderNoticeNamesTheExperts() {
        assertEquals("本轮有 2 位专家对发言顺序提出了建议（甲、乙），已交给管理员评估。",
                GmRunNotices.orderNotice(2, "甲、乙"));
    }

    @Test
    public void orderNoticeKeepsEmptyNames() {
        assertEquals("本轮有 0 位专家对发言顺序提出了建议（），已交给管理员评估。",
                GmRunNotices.orderNotice(0, ""));
    }

    @Test
    public void retryToastWithoutFailureSaysContinue() {
        assertEquals("已重试：继续讨论", GmRunNotices.retryToast(null, 0L));
    }

    @Test
    public void retryToastNamesTheFailedRole() {
        assertEquals("已重试：接着 甲 继续", GmRunNotices.retryToast("甲", 0L));
    }

    @Test
    public void retryToastShowsRemainingCooldownAboveFiveSeconds() {
        String text = GmRunNotices.retryToast("甲", 61000L);
        assertEquals("已重试：接着 甲 继续（原冷却还剩 " + DurationText.cooldown(61) + "）", text);
    }

    @Test
    public void retryToastHidesCooldownAtExactlyFiveSeconds() {
        assertEquals("已重试：接着 甲 继续", GmRunNotices.retryToast("甲", 5000L));
        assertFalse(GmRunNotices.retryToast("甲", 5001L).isEmpty());
        assertTrue(GmRunNotices.retryToast("甲", 5001L).endsWith("）"));
    }

    @Test
    public void callSkippedKeepsRoleAndReason() {
        assertEquals("甲 调用失败，已按「停止」跳过：timeout",
                GmRunNotices.callSkipped("甲", "timeout"));
    }

    @Test
    public void repeatSummaryKeepsTheCount() {
        assertEquals("生成退化重复：同一片段重复约 7 次", GmRunNotices.repeatSummary(7));
    }

    @Test
    public void repeatRetryShowsProgress() {
        assertEquals("第 1/3 次重跑（参数不变）", GmRunNotices.repeatRetry(1, 3));
        assertEquals("第 3/3 次重跑（参数不变）", GmRunNotices.repeatRetry(3, 3));
    }

    @Test
    public void callSkippedKeepsEmptyReason() {
        assertEquals("乙 调用失败，已按「停止」跳过：", GmRunNotices.callSkipped("乙", ""));
    }
}