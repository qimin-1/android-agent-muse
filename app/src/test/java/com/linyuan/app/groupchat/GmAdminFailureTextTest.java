package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 管理员异常与接管失败文案的行为测试。 */
public class GmAdminFailureTextTest {

    @Test
    public void turnFailedPrefixesRawError() {
        assertEquals("❌ 出错了：HTTP 500",
                GmAdminFailureText.turnFailed("HTTP 500"));
    }

    @Test
    public void turnFailedKeepsEmptyAndMultilineError() {
        assertEquals("❌ 出错了：", GmAdminFailureText.turnFailed(""));
        assertEquals("❌ 出错了：第一行\n第二行",
                GmAdminFailureText.turnFailed("第一行\n第二行"));
    }

    @Test
    public void phantomReviewedWrapsAnswerWithBlankLine() {
        assertEquals("⚠️ 「小明」生成循环，我已核验：\n\n已核对记录，结论成立。",
                GmAdminFailureText.phantomReviewed("小明", "已核对记录，结论成立。"));
    }

    @Test
    public void takeoverReviewedReportsAttemptCount() {
        assertEquals("⚠️ 「小明」反复请求失败（已试 3 次），我的判断：\n\n建议换人重试。",
                GmAdminFailureText.takeoverReviewed("小明", 3, "建议换人重试。"));
        assertEquals("⚠️ 「甲」反复请求失败（已试 1 次），我的判断：\n\n",
                GmAdminFailureText.takeoverReviewed("甲", 1, ""));
    }

    @Test
    public void analysisFailedFallsBackToUnknownError() {
        assertEquals("⚠️ 有角色反复请求失败，但我在尝试分析时也出错了：未知错误",
                GmAdminFailureText.takeoverAnalysisFailed(null));
        assertEquals("⚠️ 有角色反复请求失败，但我在尝试分析时也出错了：连接中断",
                GmAdminFailureText.takeoverAnalysisFailed("连接中断"));
    }
}