package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ToolCallSummaryTest {

    @Test
    public void countsExactToolCalls() {
        String log = "[WS] 🔧 web_search(天气) → 3 条\n[WS] 🔧 web_search(新闻) → 5 条";
        assertEquals(2, ToolCallSummary.count(log, "web_search"));
        assertEquals(0, ToolCallSummary.count(log, "fetch_url"));
    }

    @Test
    public void doesNotCountMentionsInsideResultText() {
        // 「资料内容」正文里出现 web_search 字样不该被算成一次调用
        String log = "[WS] 🔧 web_search(q) → ok\n   └ 资料内容：关于 web_search 的说明";
        assertEquals(1, ToolCallSummary.count(log, "web_search"));
    }

    @Test
    public void doesNotCountSubstringNames() {
        String log = "🔧 web_search_v2(x)";
        assertEquals(0, ToolCallSummary.count(log, "web_search"));
    }

    @Test
    public void countsBothKindsIndependently() {
        String log = "🔧 web_search(a)\n🔧 fetch_url(b)\n🔧 web_search(c)";
        assertEquals(2, ToolCallSummary.count(log, "web_search"));
        assertEquals(1, ToolCallSummary.count(log, "fetch_url"));
    }

    @Test
    public void emptyOrNullLogCountsZero() {
        assertEquals(0, ToolCallSummary.count(null, "web_search"));
        assertEquals(0, ToolCallSummary.count("", "web_search"));
        assertEquals(0, ToolCallSummary.count("🔧 web_search(x)", null));
        assertEquals(0, ToolCallSummary.count("🔧 web_search(x)", ""));
    }

    @Test
    public void titleHasNoCountsWhenNoSearchOrFetch() {
        assertEquals("🔧 工具调用", ToolCallSummary.title("🔧 screenshot()"));
        assertEquals("🔧 工具调用", ToolCallSummary.title(null));
    }

    @Test
    public void titleShowsSearchOnly() {
        assertEquals("🔧 工具调用 · 🔍 搜索 2 次",
                ToolCallSummary.title("🔧 web_search(a)\n🔧 web_search(b)"));
    }

    @Test
    public void titleShowsBothCounts() {
        String log = "🔧 web_search(a)\n🔧 fetch_url(b)\n🔧 fetch_url(c)";
        assertEquals("🔧 工具调用 · 🔍 搜索 1 次 · 📄 抓取 2 次", ToolCallSummary.title(log));
    }

    @Test
    public void titleIsStableAcrossRepeatedCalls() {
        String log = "🔧 web_search(a)";
        assertEquals(ToolCallSummary.title(log), ToolCallSummary.title(log));
        assertFalse(ToolCallSummary.title(log).contains("抓取"));
        assertTrue(ToolCallSummary.title(log).startsWith("🔧 工具调用"));
    }
}
