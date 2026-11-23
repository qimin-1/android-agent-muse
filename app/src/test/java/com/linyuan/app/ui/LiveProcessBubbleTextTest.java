package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r585：锁定实时气泡的两态、三段标题、重建日志与工具两行。 */
public class LiveProcessBubbleTextTest {

    @Test
    public void status() {
        assertEquals("⏳ 正在准备…", LiveProcessBubbleText.preparing());
        assertEquals("⏳ 正在重新生成…", LiveProcessBubbleText.restarted(null));
        assertEquals("⏳ 手动重试", LiveProcessBubbleText.restarted("手动重试"));
    }

    @Test
    public void headers() {
        assertEquals("💭 思考", LiveProcessBubbleText.thinkingHeader());
        assertEquals("🔧 工具调用", LiveProcessBubbleText.toolHeader());
        assertEquals("💬 回答", LiveProcessBubbleText.answerHeader());
    }

    @Test
    public void rebuildLog() {
        assertEquals("实时气泡被摘掉 → 重建（reasoning=12 content=34）",
                LiveProcessBubbleText.detachedRebuild(12, 34));
    }

    @Test
    public void toolLines() {
        assertEquals("🔧 调用工具：web_search", LiveProcessBubbleText.toolStart("web_search", null));
        assertEquals("🔧 调用工具：web_search（天气）", LiveProcessBubbleText.toolStart("web_search", "天气"));
        assertEquals("✅ web_search 返回", LiveProcessBubbleText.toolDone("web_search", "", false));
        assertEquals("✅ web_search 返回：3 条  🟠 新搜索服务",
                LiveProcessBubbleText.toolDone("web_search", "3 条", true));
    }
}