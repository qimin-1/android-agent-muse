package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Behavior tests for the administrator escalation notices that used to be
 * assembled inline inside GroupChatManager.
 */
public class GmAdminNoticesTest {

    @Test
    public void repeatPausedBodyFlattensSampleAndCount() {
        assertEquals("架构师 连续 3 次出现生成循环（重复片段：重复 片段），已暂停等管理员核验。",
                GmAdminNotices.repeatPausedBody("架构师", 3, "重复\n片段"));
    }

    @Test
    public void repeatPausedBodyHandlesNullSampleAndZeroCount() {
        assertEquals("成员 连续 0 次出现生成循环（重复片段：—），已暂停等管理员核验。",
                GmAdminNotices.repeatPausedBody("成员", 0, null));
    }

    @Test
    public void repeatAlertUsesTitleAndFlattenedBody() {
        assertEquals("⚠️ 架构师 生成循环，讨论已暂停等你判断",
                GmAdminNotices.repeatAlertTitle("架构师"));
        assertEquals("重复内容：重复 片段", GmAdminNotices.repeatAlertBody("重复\n片段"));
        assertEquals("重复内容：—", GmAdminNotices.repeatAlertBody(null));
    }

    @Test
    public void failurePausedBodyMarksRateLimit() {
        assertEquals("成员 连续 4 次请求失败（上游限流），已交给管理员判断下一步。",
                GmAdminNotices.failurePausedBody("成员", 4, true));
        assertEquals("成员 连续 2 次请求失败，已交给管理员判断下一步。",
                GmAdminNotices.failurePausedBody("成员", 2, false));
    }

    @Test
    public void failureAlertBodyHandlesNullError() {
        assertEquals("\n（管理员会给你发消息说明情况）",
                GmAdminNotices.failureAlertBody(null));
        assertEquals("429 too many\n（管理员会给你发消息说明情况）",
                GmAdminNotices.failureAlertBody("429 too many"));
    }

    @Test
    public void failureFallbackNamesRoleAndError() {
        assertEquals("我收到了「架构师」反复请求失败的通知，但这次我没能给出判断"
                        + "（我的模型请求可能也受到了同一问题影响）。\n"
                        + "错误信息：—",
                GmAdminNotices.failureAnswerFallback("架构师", null));
    }
}