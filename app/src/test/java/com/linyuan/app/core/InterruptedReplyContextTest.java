package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class InterruptedReplyContextTest {

    @Test
    public void nullReplyGivesNull() {
        assertNull(InterruptedReplyContext.build(null, 0.5f));
    }

    @Test
    public void blankReplyGivesNull() {
        assertNull(InterruptedReplyContext.build("   \n  ", 0.5f));
    }

    @Test
    public void halfPlayedReportsHeardChars() {
        String body = repeat("字", 100);
        String s = InterruptedReplyContext.build(body, 0.5f);
        assertTrue(s.startsWith(body));
        assertTrue(s.contains("朗读到第 50 个字"));
        assertTrue(s.contains("约 50%"));
        assertTrue(s.contains("用户没有听到后面的内容"));
        assertTrue(s.endsWith("请接着这个思路继续回答）"));
    }

    @Test
    public void almostFinishedSaysNoNeedToRepeat() {
        String s = InterruptedReplyContext.build("完整回复", 1f);
        assertTrue(s.contains("几乎朗读完了才被打断，不用重复"));
        assertFalse(s.contains("朗读到第"));
    }

    @Test
    public void barelyStartedHasNoHeardNote() {
        String s = InterruptedReplyContext.build("完整回复", 0.01f);
        assertFalse(s.contains("朗读到第"));
        assertFalse(s.contains("不用重复"));
        // 仍然要接续，只是不报已听字数
        assertTrue(s.endsWith("请接着这个思路继续回答）"));
    }

    @Test
    public void boundariesUseInclusiveUpperBand() {
        // 0.02 不算"听了一点"，0.98 算"几乎听完"
        assertFalse(InterruptedReplyContext.build("abc", 0.02f).contains("朗读到第"));
        assertTrue(InterruptedReplyContext.build("abc", 0.98f).contains("不用重复"));
    }

    @Test
    public void ratioIsClampedToValidRange() {
        String over = InterruptedReplyContext.build("完整回复", 3f);
        assertTrue(over.contains("不用重复"));
        String under = InterruptedReplyContext.build("完整回复", -1f);
        assertFalse(under.contains("朗读到第"));
    }

    @Test
    public void replyTextIsTrimmed() {
        String s = InterruptedReplyContext.build("  正文  ", 0.5f);
        assertTrue(s.startsWith("正文\n"));
    }

    private static String repeat(String s, int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) sb.append(s);
        return sb.toString();
    }
}
