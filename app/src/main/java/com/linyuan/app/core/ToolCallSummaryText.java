package com.linyuan.app.core;

/**
 * 工具日志折叠标题的部件文案（r606 收口）。
 */
public final class ToolCallSummaryText {

    private ToolCallSummaryText() {
    }

    public static String prefix() {
        return "🔧 工具调用";
    }

    public static String searchPart(int count) {
        return " · 🔍 搜索 " + count + " 次";
    }

    public static String fetchPart(int count) {
        return " · 📄 抓取 " + count + " 次";
    }
}