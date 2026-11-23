package com.linyuan.app.ui;

/**
 * 实时气泡的文案（r585 收口）：状态两态、三段标题、重建日志与工具两行。
 *
 * <p>思考/工具/回答三段标题同时被「是否展开」的判断依赖，改字只改这里；
 * 工具行的「新搜索服务」标记由调用方传入的 viaNew 决定，不在类里做判断。
 */
public final class LiveProcessBubbleText {

    private LiveProcessBubbleText() {
    }

    public static String preparing() {
        return "⏳ 正在准备…";
    }

    public static String restarted(String reason) {
        return "⏳ " + (reason == null ? "正在重新生成…" : reason);
    }

    public static String thinkingHeader() {
        return "💭 思考";
    }

    public static String toolHeader() {
        return "🔧 工具调用";
    }

    public static String answerHeader() {
        return "💬 回答";
    }

    public static String detachedRebuild(long reasoningChars, long contentChars) {
        return "实时气泡被摘掉 → 重建（reasoning=" + reasoningChars
                + " content=" + contentChars + "）";
    }

    public static String toolStart(String name, String argSummary) {
        return "🔧 调用工具：" + name
                + (argSummary == null || argSummary.isEmpty() ? "" : "（" + argSummary + "）");
    }

    public static String toolDone(String name, String argSummary, boolean viaNew) {
        return "✅ " + name + " 返回"
                + (argSummary == null || argSummary.isEmpty() ? "" : "：" + argSummary)
                + (viaNew ? "  🟠 新搜索服务" : "");
    }
}