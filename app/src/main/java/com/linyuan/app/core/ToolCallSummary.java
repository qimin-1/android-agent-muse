package com.linyuan.app.core;

/**
 * 工具日志的调用次数与标题文案。
 *
 * 以前主对话用精确匹配 `🔧 名称(`，助手面板用 `contains("搜索")` 模糊匹配——
 * 后者会把「资料内容」正文里出现"搜索"的行也数进去，同一个气泡两处显示的数字对不上。
 * 这里统一成一份精确计数，标题也只用一种写法。
 */
public final class ToolCallSummary {

    private static final String SEARCH = "web_search";
    private static final String FETCH = "fetch_url";

    private ToolCallSummary() {
    }

    /** 精确统计某个工具被调用的次数（按 `🔧 名称(` 计）。 */
    public static int count(String toolLog, String toolName) {
        if (toolLog == null || toolLog.isEmpty() || toolName == null || toolName.isEmpty()) return 0;
        String needle = "🔧 " + toolName + "(";
        int n = 0;
        int i = 0;
        while ((i = toolLog.indexOf(needle, i)) >= 0) {
            n++;
            i += needle.length();
        }
        return n;
    }

    /** 折叠区标题：`🔧 工具调用 · 🔍 搜索 N 次 · 📄 抓取 M 次`；无搜索/抓取时只留前缀。 */
    public static String title(String toolLog) {
        int search = count(toolLog, SEARCH);
        int fetch = count(toolLog, FETCH);
        StringBuilder sb = new StringBuilder(ToolCallSummaryText.prefix());
        if (search > 0) sb.append(ToolCallSummaryText.searchPart(search));
        if (fetch > 0) sb.append(ToolCallSummaryText.fetchPart(fetch));
        return sb.toString();
    }
}
