package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r572：锁定工具摘要的计数行、收敛/弃权回执与失败兜底。 */
public class ToolSummaryTextTest {

    @Test
    public void countLines() {
        assertEquals("检索到 3 条历史", ToolSummaryText.searchSessions(3));
        assertEquals("搜到 4 条网页结果", ToolSummaryText.webSearch(4));
        assertEquals("抓取 120 字", ToolSummaryText.fetchUrl(120));
        assertEquals("查到 2 行需求清单", ToolSummaryText.searchArchive(2));
        assertEquals("取回 56 字历史问答", ToolSummaryText.fetchArchive(56));
    }

    @Test
    public void convergence() {
        assertEquals("已确认收敛", ToolSummaryText.convergenceConfirmed());
        assertEquals("确认被拒：证据不足", ToolSummaryText.convergenceRejected("证据不足"));
    }

    @Test
    public void passRound() {
        assertEquals("本轮不发言", ToolSummaryText.passRound());
        assertEquals("未记为沉默：参数不合法", ToolSummaryText.passRoundRejected("参数不合法"));
    }

    @Test
    public void failureFallbacks() {
        assertEquals("成功", ToolSummaryText.success());
        assertEquals("失败：超时", ToolSummaryText.failurePrefix("超时"));
        assertEquals("失败", ToolSummaryText.failureOrPlain(""));
        assertEquals("失败：超时", ToolSummaryText.failureOrPlain("超时"));
    }
}