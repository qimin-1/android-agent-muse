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

    @Test
    public void basicInfoEmptyClearsTheNotice() {
        assertEquals("管理员已清空本群的基础信息公告。",
                GmAdminNotices.basicInfoNote(0, 0, "", 0, 0));
        assertEquals("管理员已清空本群的基础信息公告。",
                GmAdminNotices.basicInfoNote(0, 0, "", 5, 5));
    }

    @Test
    public void basicInfoNormalListsNames() {
        assertEquals("管理员把 2 条基础信息设为本群公告（产品定位、目标用户）。",
                GmAdminNotices.basicInfoNote(2, 2, "产品定位、目标用户", 0, 0));
    }

    @Test
    public void basicInfoReportsAddedAndRemoved() {
        assertEquals("管理员把 2 条基础信息设为本群公告（A、B）；本次新增 1 条、移除 2 条。",
                GmAdminNotices.basicInfoNote(2, 2, "A、B", 1, 2));
    }

    @Test
    public void basicInfoReportsUnknownIds() {
        assertEquals("管理员把 2 条基础信息设为本群公告（A、B）。"
                        + "（其中 2 个 id 在基础信息库里不存在，已忽略，请用 read_basic_info 核对后重传）",
                GmAdminNotices.basicInfoNote(4, 2, "A、B", 0, 0));
    }

    @Test
    public void basicInfoKeepsUnknownSuffixAfterChanges() {
        assertEquals("管理员把 2 条基础信息设为本群公告（A、B）；本次新增 1 条、移除 0 条。"
                        + "（其中 2 个 id 在基础信息库里不存在，已忽略，请用 read_basic_info 核对后重传）",
                GmAdminNotices.basicInfoNote(4, 2, "A、B", 1, 0));
    }

    @Test
    public void orderReviewTextKeepsRoundAndFallback() {
        assertEquals("（管理员分析了顺序建议，但没有给出结论）",
                GmAdminNotices.orderReviewFallback());
        assertEquals("【第 3 轮顺序评估】\n已确认", GmAdminNotices.orderReviewMessage(3, "已确认"));
    }

    @Test
    public void alertPreviewCapsAtEightyChars() {
        String shortText = "短结论";
        assertEquals(shortText, GmAdminNotices.alertPreview(shortText));
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 90; i++) longText.append('a');
        assertEquals(81, GmAdminNotices.alertPreview(longText.toString()).length());
        assertEquals("…", GmAdminNotices.alertPreview(longText.toString()).substring(80));
    }

    @Test
    public void adminAlertChromeIsExact() {
        assertEquals("🧑‍✈️ 管理员有话要说", GmAdminNotices.adminAlertTitle());
        assertEquals("\n（点群聊卡片的「🧑‍✈️」查看）", GmAdminNotices.adminAlertOpenHint());
    }

}
