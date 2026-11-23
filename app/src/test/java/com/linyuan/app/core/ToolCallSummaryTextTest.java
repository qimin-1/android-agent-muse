package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r606：锁定工具日志折叠标题的三个部件。 */
public class ToolCallSummaryTextTest {

    @Test
    public void prefixIsExact() {
        assertEquals("🔧 工具调用", ToolCallSummaryText.prefix());
    }

    @Test
    public void partsCarryCounts() {
        assertEquals(" · 🔍 搜索 2 次", ToolCallSummaryText.searchPart(2));
        assertEquals(" · 📄 抓取 3 次", ToolCallSummaryText.fetchPart(3));
    }
}