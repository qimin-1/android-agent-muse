package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 管理员回合正文文案规则的行为测试。 */
public class GmAdminAnswerTextTest {

    @Test
    public void contentIsPreferredAndTrimmed() {
        assertEquals("hello", GmAdminAnswerText.choose("  hello  ", "streamed", false));
    }

    @Test
    public void streamedIsTheFallbackWhenContentIsBlank() {
        assertEquals("streamed", GmAdminAnswerText.choose(null, "  streamed  ", false));
        assertEquals("streamed", GmAdminAnswerText.choose("   ", "streamed", false));
    }

    @Test
    public void bothEmptyUsesTheAdminFallback() {
        assertEquals("（管理员没有返回内容）", GmAdminAnswerText.choose(null, "", false));
        assertEquals("（管理员没有返回内容）", GmAdminAnswerText.choose("   ", "   ", false));
    }

    @Test
    public void bothEmptyAndPausedUsesThePausedFallback() {
        assertEquals("（已暂停：本轮只生成了思考，还没有正文）",
                GmAdminAnswerText.choose(null, "", true));
    }

    @Test
    public void pausedAnswerGetsTheSuffix() {
        assertEquals("partial\n\n⏸ （已暂停，内容未生成完）",
                GmAdminAnswerText.choose("partial", "", true));
    }

    @Test
    public void existingPausedPrefixIsNotDoubled() {
        String already = "（已暂停：本轮只生成了思考，还没有正文）";
        assertEquals(already, GmAdminAnswerText.choose(already, "", true));
    }

    @Test
    public void unpausedAnswerHasNoSuffix() {
        assertEquals("partial", GmAdminAnswerText.choose("partial", "", false));
    }

    @Test
    public void nullStreamedIsSafe() {
        assertEquals("content", GmAdminAnswerText.choose("content", null, false));
        assertEquals("（管理员没有返回内容）", GmAdminAnswerText.choose(null, null, false));
    }
}