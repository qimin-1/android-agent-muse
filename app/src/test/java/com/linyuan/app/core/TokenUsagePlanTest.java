package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TokenUsagePlanTest {

    private static TokenUsagePlan.Input input(int sys, int aware, int tools, int hist, int user,
                                             int lt, int self, int limit, boolean kw) {
        TokenUsagePlan.Input in = new TokenUsagePlan.Input();
        in.sysTokens = sys;
        in.awarenessTokens = aware;
        in.toolsTokens = tools;
        in.historyTokens = hist;
        in.userTokens = user;
        in.longTermBlock = lt;
        in.selfBlock = self;
        in.contextLimit = limit;
        in.keywordOnlyKnowledge = kw;
        return in;
    }

    @Test
    public void totalIsSumOfMeasuredFourOnly() {
        TokenUsagePlan.Result r = TokenUsagePlan.build(input(1000, 200, 500, 3000, 40, 300, 100, 0, false));
        assertEquals(4540, r.total);
        assertEquals(1000000, r.limit);
        assertEquals(1000000 - 4540, r.remaining);
    }

    @Test
    public void zeroLimitFallsBackToOneMillion() {
        TokenUsagePlan.Result r = TokenUsagePlan.build(input(10, 0, 0, 0, 0, 0, 0, 0, false));
        assertEquals(1000000, r.limit);
    }

    @Test
    public void remainingNeverNegative() {
        TokenUsagePlan.Result r = TokenUsagePlan.build(input(900, 0, 0, 900, 900, 0, 0, 100, false));
        assertEquals(0, r.remaining);
        assertTrue(r.total > r.limit);
    }

    @Test
    public void stackAlwaysHasFourMainItems() {
        TokenUsagePlan.Result r = TokenUsagePlan.build(input(100, 0, 0, 0, 0, 0, 0, 1000, false));
        assertEquals(4, r.stack.size());
        assertEquals("系统提示词", r.stack.get(0).name);
        assertEquals(TokenUsagePlan.SYS, r.stack.get(0).role);
        assertEquals("工具定义", r.stack.get(1).name);
        assertEquals("对话历史", r.stack.get(2).name);
        assertEquals("本条消息", r.stack.get(3).name);
    }

    @Test
    public void subRowsOnlyWhenNonZero() {
        // 系统提示词本身算作「基础提示词」子项（没有记忆块/感知时 otherSys == sys）
        TokenUsagePlan.Result r = TokenUsagePlan.build(input(100, 0, 0, 0, 0, 0, 0, 1000, false));
        int subCount = 0;
        for (TokenUsagePlan.Row row : r.rows) {
            if (row.sub) {
                subCount++;
                assertEquals("基础提示词 / 知识库 / 规则", row.name);
                assertEquals(100, row.tokens);
            }
        }
        assertEquals(1, subCount);
        assertEquals(5, r.rows.size());
    }

    @Test
    public void subRowsAppearForEachMeasuredBlock() {
        TokenUsagePlan.Result r = TokenUsagePlan.build(input(1000, 200, 0, 0, 0, 300, 100, 1000, false));
        boolean hasLt = false, hasSelf = false, hasAware = false, hasOther = false;
        for (TokenUsagePlan.Row row : r.rows) {
            if (!row.sub) continue;
            if ("长期记忆块".equals(row.name)) { hasLt = true; assertEquals(300, row.tokens); }
            if ("自述块".equals(row.name)) { hasSelf = true; assertEquals(100, row.tokens); }
            if ("手机感知".equals(row.name)) { hasAware = true; assertEquals(200, row.tokens); }
            if (row.name.startsWith("基础提示词")) { hasOther = true; assertEquals(400, row.tokens); }
        }
        assertTrue(hasLt);
        assertTrue(hasSelf);
        assertTrue(hasAware);
        assertTrue(hasOther);
    }

    @Test
    public void otherSysIsClampedAtZeroWhenBlocksExceedSys() {
        // 子块之和比 sys 还大（理论上不该发生，但别出现负数行）
        TokenUsagePlan.Result r = TokenUsagePlan.build(input(100, 500, 0, 0, 0, 300, 100, 1000, false));
        for (TokenUsagePlan.Row row : r.rows) {
            assertFalse(row.name.startsWith("基础提示词"));
            assertTrue(row.tokens >= 0);
        }
    }

    @Test
    public void keywordOnlyNoteIsLastRowAndHasNoTokens() {
        TokenUsagePlan.Result r = TokenUsagePlan.build(input(100, 0, 0, 0, 0, 0, 0, 1000, true));
        TokenUsagePlan.Row last = r.rows.get(r.rows.size() - 1);
        assertTrue(last.note);
        assertEquals(0, last.tokens);
        assertTrue(last.name.contains("关键词检索"));
    }

    @Test
    public void noKeywordNoteWhenNotKeywordOnly() {
        TokenUsagePlan.Result r = TokenUsagePlan.build(input(100, 0, 0, 0, 0, 0, 0, 1000, false));
        for (TokenUsagePlan.Row row : r.rows) {
            assertFalse(row.note);
        }
    }

    @Test
    public void nullInputGivesEmptyResult() {
        TokenUsagePlan.Result r = TokenUsagePlan.build(null);
        assertEquals(0, r.total);
        assertEquals(0, r.limit);
        assertTrue(r.stack.isEmpty());
        assertTrue(r.rows.isEmpty());
    }
}
