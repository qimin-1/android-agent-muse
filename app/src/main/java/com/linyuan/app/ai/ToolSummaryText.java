package com.linyuan.app.ai;

/**
 * 工具调用一行摘要的文案（r572 收口）：检索/搜索/抓取/需求清单/历史问答的计数、收敛与弃权回执、成功兜底。
 *
 * <p>计数前缀与量词分居两段，这里整行输出；「失败」按有无 error 分两种写法。
 */
public final class ToolSummaryText {

    private ToolSummaryText() {
    }

    public static String searchSessions(int count) {
        return "检索到 " + count + " 条历史";
    }

    public static String webSearch(int count) {
        return "搜到 " + count + " 条网页结果";
    }

    public static String fetchUrl(int chars) {
        return "抓取 " + chars + " 字";
    }

    public static String searchArchive(int lines) {
        return "查到 " + lines + " 行需求清单";
    }

    public static String fetchArchive(int chars) {
        return "取回 " + chars + " 字历史问答";
    }

    public static String convergenceConfirmed() {
        return "已确认收敛";
    }

    public static String convergenceRejected(String error) {
        return "确认被拒：" + error;
    }

    public static String passRound() {
        return "本轮不发言";
    }

    public static String passRoundRejected(String error) {
        return "未记为沉默：" + error;
    }

    public static String success() {
        return "成功";
    }

    public static String failurePrefix(String error) {
        return "失败：" + error;
    }

    public static String failureOrPlain(String error) {
        return error.isEmpty() ? "失败" : failurePrefix(error);
    }
}